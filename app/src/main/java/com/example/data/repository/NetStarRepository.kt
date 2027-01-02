package com.example.data.repository

import android.content.Context
import com.example.data.local.ContinueWatchingEntity
import com.example.data.local.CustomMediaEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.local.NetStarDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.WatchlistEntity
import com.example.data.model.AppSettings
import com.example.data.model.CatalogPageDescriptor
import com.example.data.model.EpisodeItem
import com.example.data.model.ExtensionType
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.StreamFormat
import com.example.data.model.StreamSource
import com.example.data.network.DownloadEngine
import com.example.data.network.ExtensionManifestFetcher
import com.example.data.network.M3uParser
import com.example.data.network.ResolvedMetadata
import com.example.data.seed.SeedCatalog
import android.database.sqlite.SQLiteBlobTooBigException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class NetStarRepository(context: Context) {

    private val appContext = context.applicationContext
    private val database = NetStarDatabase.getInstance(context)
    private val dao = database.netStarDao()
    val settingsStore = SettingsDataStore(context)
    private val fetcher = ExtensionManifestFetcher()
    val downloadEngine = DownloadEngine(context, dao)
    private val catalogPrefs = context.applicationContext.getSharedPreferences("netstar_catalog_pages", Context.MODE_PRIVATE)
    private val hiddenChannelsPrefs = context.applicationContext.getSharedPreferences("netstar_hidden_channels", Context.MODE_PRIVATE)
    private val _catalogDescriptors = MutableStateFlow(loadCatalogDescriptors())
    val catalogDescriptors: StateFlow<Map<String, CatalogPageDescriptor>> = _catalogDescriptors.asStateFlow()

    private val liveChannelsWriteMutex = Mutex()

    val continueWatching: Flow<List<ContinueWatchingEntity>> = dao.observeContinueWatching()
    val watchlistIds: Flow<Set<String>> = dao.observeWatchlistIds().map { it.toSet() }
    @OptIn(ExperimentalCoroutinesApi::class)
    val liveChannels: Flow<List<LiveChannelEntity>> = database.invalidationTracker
        .createFlow("live_channels", emitInitialState = true)
        .conflate()
        .mapLatest { loadAllLiveChannelsSafely() }
        .flowOn(Dispatchers.IO)
    val extensions: Flow<List<ExtensionEntity>> = dao.observeExtensions()
    val downloads: Flow<List<DownloadEntity>> = dao.observeDownloads()
    val customMedia: Flow<List<CustomMediaEntity>> = dao.observeCustomMedia()
    val settings: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        // Purge legacy hardcoded packs, retired Cinemeta default, and removed TorrServer bridge
        dao.deleteExtension("ext_builtin_open_cinema")
        dao.deleteExtension("ext_builtin_iptv_starter")
        dao.deleteExtension("ext_db_cinemeta")
        dao.deleteExtension("ext_builtin_torrserver")
        dao.deleteExtension("ext_m3u_kids")
        dao.deleteAddonCatalogByProvider("Cinemeta Movie Database")
        // Keep CNCVerse Bridge strictly for stream URLs & Live TV (never rely on it for movie/series metadata)
        dao.deleteAddonCatalogByProvider("CNCVerse Bridge")
        dao.deleteLegacyBuiltinChannels()
        dao.deleteNonFavoriteChannelsByPlaylist("Kids Live TV")
        runCatching { dao.pruneOversizedLiveChannels() }
        runCatching {
            val existing = loadAllLiveChannelsSafely()
            val religiousM3uIds = existing
                .filter { !isBridgeLiveChannel(it) && M3uParser.isReligiousChannel(it.name, it.category, it.streamUrl) }
                .map { it.id }
            if (religiousM3uIds.isNotEmpty()) {
                liveChannelsWriteMutex.withLock {
                    religiousM3uIds.chunked(200).forEach { chunk ->
                        dao.deleteLiveChannelsByIds(chunk)
                    }
                }
            }
            val bridgeUpdates = existing
                .filter { isBridgeLiveChannel(it) }
                .mapNotNull { ch ->
                    val srcCatalog = ch.sourcePlaylist.substringAfter("·", missingDelimiterValue = "")
                        .trim()
                        .ifBlank { null }
                    val srcAddon = ch.sourcePlaylist.substringBefore("·").trim().ifBlank { null }
                    val expectedCatalog = M3uParser.resolveBridgeCatalog(
                        rawGroup = ch.category,
                        sourceCatalogName = srcCatalog ?: ch.catalogName,
                        addonOrPlaylistName = srcAddon
                    )
                    if (!ch.catalogName.equals(expectedCatalog, ignoreCase = false)) {
                        ch.copy(catalogName = expectedCatalog, country = ch.country.ifBlank { "BRIDGE" })
                    } else null
                }
            if (bridgeUpdates.isNotEmpty()) {
                liveChannelsWriteMutex.withLock {
                    bridgeUpdates.chunked(200).forEach { chunk ->
                        dao.upsertLiveChannels(chunk)
                    }
                }
            }
        }

        SeedCatalog.seedExtensions().forEach { ext ->
            if (dao.countExtensionById(ext.id) == 0) {
                dao.upsertExtension(ext)
            }
        }
        // Keep existing installs synced with the configured default AIOStreams metadata instance
        dao.updateExtensionEndpoint(
            id = "ext_db_aiometadata",
            endpointUrl = SeedCatalog.MOVIE_DB_AIOMETADATA_URL
        )
    }

    private fun isBridgeLiveChannel(ch: LiveChannelEntity): Boolean {
        return ch.country.equals("BRIDGE", ignoreCase = true) ||
            ch.sourcePlaylist.contains("·") ||
            ch.sourcePlaylist.contains("bridge", ignoreCase = true) ||
            ch.streamUrl.startsWith("netstar-stream://") ||
            ch.catalogName.equals("Bridge", ignoreCase = true) ||
            M3uParser.isJioTvPlusLabel(ch.sourcePlaylist) ||
            M3uParser.isJioTvPlusLabel(ch.catalogName)
    }

    private fun normalizeBridgeChannels(
        channels: List<LiveChannelEntity>,
        addonName: String
    ): List<LiveChannelEntity> = channels.map { ch ->
        val srcCatalog = ch.sourcePlaylist.substringAfter("·", missingDelimiterValue = "")
            .trim()
            .ifBlank { null }
        val resolvedBucket = M3uParser.resolveBridgeCatalog(
            rawGroup = ch.category,
            sourceCatalogName = srcCatalog ?: ch.catalogName,
            addonOrPlaylistName = addonName
        )
        ch.copy(
            catalogName = resolvedBucket,
            country = ch.country.ifBlank { "BRIDGE" }
        )
    }

    private suspend fun loadAllLiveChannelsSafely(): List<LiveChannelEntity> {
        return try {
            dao.getAllLiveChannelsSafely(pageSize = 200)
        } catch (_: SQLiteBlobTooBigException) {
            runCatching { dao.pruneOversizedLiveChannels() }
            runCatching { dao.getAllLiveChannelsSafely(pageSize = 100) }.getOrDefault(emptyList())
        }
    }

    private fun sanitizeLiveChannelForDb(channel: LiveChannelEntity): LiveChannelEntity? {
        val cleanUrl = channel.streamUrl.trim()
        if (cleanUrl.isEmpty() || cleanUrl.length > 4096) return null
        val cleanLogo = channel.logoUrl
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.startsWith("data:", ignoreCase = true) && it.length <= 2048 }
        val cleanHeaders = channel.headersJson
            ?.takeIf { it.isNotBlank() && it.length <= 8192 }
        val cleanDrmKey = channel.drmLicenseKey
            ?.takeIf { it.isNotBlank() && it.length <= 2048 }
        val cleanDrmType = channel.drmLicenseType
            ?.takeIf { it.isNotBlank() && it.length <= 128 }
        return channel.copy(
            name = channel.name.take(256),
            category = channel.category.take(128),
            catalogName = channel.catalogName.take(128),
            streamUrl = cleanUrl,
            logoUrl = cleanLogo,
            sourcePlaylist = channel.sourcePlaylist.take(160),
            drmLicenseType = cleanDrmType,
            drmLicenseKey = cleanDrmKey,
            headersJson = cleanHeaders
        )
    }

    /**
     * Auto-fetch live catalogs from enabled Stremio addons, channels from enabled M3U playlists,
     * and auto-update/check health of enabled repos and HTTP bridges.
     */
    suspend fun syncAllEnabledSources(includeBridges: Boolean = true): String = withContext(Dispatchers.IO) {
        val enabled = dao.getEnabledExtensions()
        val favChannelIds = dao.getFavoriteLiveChannelIds().toSet()
        var syncedPlaylists = 0
        var syncedAddons = 0
        var checkedBridges = 0

        coroutineScope {
            val jobs = enabled.filter { ext ->
                ext.typeName == ExtensionType.M3U_PLAYLIST.name ||
                    ext.typeName == ExtensionType.STREMIO_ADDON.name ||
                    (includeBridges && (ext.typeName == ExtensionType.CLOUDSTREAM_REPO.name || ext.typeName == ExtensionType.WEB_PROVIDER.name))
            }.filter { ext ->
                ext.endpointUrl.startsWith("http://", true) || ext.endpointUrl.startsWith("https://", true)
            }.map { ext ->
                async {
                    val type = runCatching { ExtensionType.valueOf(ext.typeName) }
                        .getOrDefault(ExtensionType.STREMIO_ADDON)
                    val isCncBridge = ExtensionManifestFetcher.isCncVerseBridge("${ext.id} ${ext.name} ${ext.endpointUrl}")
                    fetcher.fetchAndParse(
                        rawUrl = ext.endpointUrl,
                        preferredType = type,
                        customName = ext.name,
                        catalogName = ext.catalogName.ifBlank { null },
                        favoriteChannelIds = favChannelIds,
                        existingExtensionId = ext.id,
                        skipSeriesCatalogs = isCncBridge
                    ).onSuccess { sync ->
                        dao.upsertExtension(sync.extension)
                        if (sync.liveChannels.isNotEmpty()) {
                            val hiddenIds = getHiddenLiveChannelIds()
                            val targetChannels = (if (type != ExtensionType.M3U_PLAYLIST) {
                                normalizeBridgeChannels(sync.liveChannels, sync.extension.name)
                            } else {
                                sync.liveChannels.filterNot {
                                    M3uParser.isReligiousChannel(it.name, it.category, it.streamUrl)
                                }
                            })
                                .filterNot { it.id in hiddenIds }
                                .mapNotNull { sanitizeLiveChannelForDb(it) }
                            val playlists = targetChannels.map { it.sourcePlaylist }.distinct()
                            liveChannelsWriteMutex.withLock {
                                dao.replaceChannelsForPlaylists(playlists, targetChannels)
                            }
                            syncedPlaylists++
                        }
                        if (sync.catalogItems.isNotEmpty()) {
                            dao.deleteAddonCatalogByProvider(sync.extension.name)
                            dao.upsertCustomMediaList(sync.catalogItems)
                            saveCatalogDescriptors(sync.catalogDescriptors)
                            syncedAddons++
                        } else if (isCncBridge) {
                            dao.deleteAddonCatalogByProvider(sync.extension.name)
                        }
                    }.onFailure { err ->
                        dao.upsertExtension(
                            ext.copy(statusMessage = "Sync failed: ${err.message?.take(48) ?: "Network error"}")
                        )
                    }
                }
            }
            jobs.awaitAll()
        }

        buildString {
            append("Updated ")
            append(syncedPlaylists)
            append(" M3U, ")
            append(syncedAddons)
            append(" catalog")
            if (syncedAddons != 1) append("s")
            if (checkedBridges > 0) {
                append(", ")
                append(checkedBridges)
                append(" bridge")
            }
        }
    }

    suspend fun loadMoreForCatalog(
        catalogName: String,
        currentRowCount: Int
    ): Result<Pair<Int, Boolean>> = withContext(Dispatchers.IO) {
        val key = catalogName.trim().lowercase()
        val descriptor = _catalogDescriptors.value[key]
            ?: _catalogDescriptors.value.values.firstOrNull {
                it.catalogName.equals(catalogName, ignoreCase = true)
            }
            ?: return@withContext Result.success(0 to false)

        val requestSkip = maxOf(descriptor.nextSkip, currentRowCount)
        val pageRes = fetcher.fetchCatalogPage(descriptor, requestSkip)
        pageRes.map { page ->
            val existing = dao.observeCustomMedia().first()
            val existingIds = existing.map { it.id }.toSet()
            val existingStremioKeys = existing.mapNotNull { e ->
                e.stremioId?.takeIf { it.isNotBlank() }?.let { "${e.catalogName.lowercase()}|${it.lowercase()}" }
            }.toSet()
            val existingTitleKeys = existing.map { "${it.catalogName.lowercase()}|${it.title.trim().lowercase()}" }.toSet()

            val uniqueNew = page.items.filter { item ->
                val stKey = item.stremioId?.takeIf { it.isNotBlank() }?.let { "${item.catalogName.lowercase()}|${it.lowercase()}" }
                val titleKey = "${item.catalogName.lowercase()}|${item.title.trim().lowercase()}"
                item.id !in existingIds &&
                    (stKey == null || stKey !in existingStremioKeys) &&
                    titleKey !in existingTitleKeys
            }

            if (uniqueNew.isNotEmpty()) {
                dao.upsertCustomMediaList(uniqueNew)
            }
            val updatedHasMore = page.hasMore && uniqueNew.isNotEmpty()
            saveCatalogDescriptors(
                listOf(
                    descriptor.copy(
                        nextSkip = maxOf(page.nextSkip, requestSkip + page.items.size),
                        hasMore = updatedHasMore
                    )
                )
            )
            uniqueNew.size to updatedHasMore
        }
    }

    suspend fun loadMoreForSmartRow(): Result<Pair<Int, Boolean>> = withContext(Dispatchers.IO) {
        val candidates = _catalogDescriptors.value.values
            .filter { it.hasMore }
            .sortedByDescending { d ->
                val l = d.catalogName.lowercase()
                when {
                    l.contains("tamil") || l.contains("malayalam") -> 3
                    l.contains("movie") || l.contains("series") -> 2
                    else -> 1
                }
            }
            .take(2)
        if (candidates.isEmpty()) {
            return@withContext Result.success(0 to false)
        }
        var addedTotal = 0
        var anyMore = false
        for (desc in candidates) {
            val res = loadMoreForCatalog(desc.catalogName, desc.nextSkip)
            res.onSuccess { (added, more) ->
                addedTotal += added
                if (more) anyMore = true
            }
        }
        Result.success(addedTotal to anyMore)
    }

    private fun loadCatalogDescriptors(): Map<String, CatalogPageDescriptor> {
        val raw = catalogPrefs.getString("descriptors_json", null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("catalogName").takeIf { it.isNotBlank() } ?: continue
                    put(
                        name.lowercase(),
                        CatalogPageDescriptor(
                            catalogName = name,
                            addonBaseUrl = o.optString("addonBaseUrl"),
                            providerName = o.optString("providerName"),
                            catType = o.optString("catType"),
                            catId = o.optString("catId"),
                            nextSkip = o.optInt("nextSkip", 0),
                            hasMore = o.optBoolean("hasMore", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveCatalogDescriptors(updates: List<CatalogPageDescriptor>) {
        if (updates.isEmpty()) return
        val merged = _catalogDescriptors.value.toMutableMap()
        updates.forEach { merged[it.catalogName.lowercase()] = it }
        _catalogDescriptors.value = merged
        val arr = JSONArray()
        merged.values.forEach { d ->
            arr.put(
                JSONObject()
                    .put("catalogName", d.catalogName)
                    .put("addonBaseUrl", d.addonBaseUrl)
                    .put("providerName", d.providerName)
                    .put("catType", d.catType)
                    .put("catId", d.catId)
                    .put("nextSkip", d.nextSkip)
                    .put("hasMore", d.hasMore)
            )
        }
        catalogPrefs.edit().putString("descriptors_json", arr.toString()).apply()
    }

    suspend fun resolveStremioStreams(
        stremioType: String,
        stremioId: String,
        preferredBaseUrl: String? = null,
        titleHint: String? = null,
        season: Int? = null,
        episode: Int? = null,
        yearHint: String? = null,
        fallbackIds: List<String> = emptyList()
    ): List<StreamSource> {
        val enabled = dao.getEnabledExtensions()
        return fetcher.resolveStremioStreams(
            addons = enabled,
            stremioType = stremioType,
            stremioId = stremioId,
            preferredBaseUrl = preferredBaseUrl,
            titleHint = titleHint,
            season = season,
            episode = episode,
            yearHint = yearHint,
            fallbackIds = fallbackIds
        )
    }

    suspend fun fetchMetadataFromAio(
        stremioType: String,
        stremioId: String?,
        titleHint: String,
        yearHint: String? = null,
        isSeries: Boolean = false
    ): ResolvedMetadata {
        val enabled = dao.getEnabledExtensions()
        return fetcher.fetchMetadataFromAio(
            addons = enabled,
            stremioType = stremioType,
            stremioId = stremioId,
            titleHint = titleHint,
            yearHint = yearHint,
            isSeries = isSeries
        )
    }

    suspend fun searchGlobalCatalogs(query: String): com.example.data.network.GlobalSearchResult {
        val enabled = dao.getEnabledExtensions()
        return fetcher.searchAcrossAllAddons(enabled, query)
    }

    fun getCatalogDescriptors(): Map<String, CatalogPageDescriptor> = _catalogDescriptors.value

    suspend fun fetchSeriesMeta(
        preferredBaseUrl: String?,
        stremioType: String,
        stremioId: String,
        titleHint: String = "",
        yearHint: String? = null
    ): Pair<String?, List<EpisodeItem>> {
        val enabled = dao.getEnabledExtensions()
        return fetcher.fetchSeriesMeta(
            addons = enabled,
            preferredBaseUrl = preferredBaseUrl,
            stremioType = stremioType,
            stremioId = stremioId,
            titleHint = titleHint,
            yearHint = yearHint
        )
    }

    suspend fun saveContinueWatching(entry: ContinueWatchingEntity) {
        if (entry.isLive) return
        dao.upsertContinueWatching(entry)
    }

    suspend fun removeContinueWatching(mediaId: String) {
        dao.deleteContinueWatchingById(mediaId)
    }

    suspend fun restoreContinueWatching(entry: ContinueWatchingEntity) {
        dao.upsertContinueWatching(entry)
    }

    suspend fun clearContinueWatching() {
        dao.clearContinueWatching()
    }

    suspend fun toggleWatchlist(mediaId: String, currentlySaved: Boolean) {
        if (currentlySaved) {
            dao.removeFromWatchlist(mediaId)
        } else {
            dao.addToWatchlist(WatchlistEntity(mediaId = mediaId))
        }
    }

    suspend fun toggleLiveChannelFavorite(id: String, isFavorite: Boolean) {
        dao.setLiveChannelFavorite(id, isFavorite)
    }

    suspend fun importRawM3u(
        rawText: String,
        playlistName: String,
        catalogName: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        val favIds = dao.getFavoriteLiveChannelIds().toSet()
        val resolvedName = playlistName.ifBlank { "Custom M3U" }
        val resolvedCatalog = catalogName.ifBlank { M3uParser.normalizeCatalogBucket(resolvedName, resolvedName) }
        val channels = M3uParser.parse(
            rawContent = rawText,
            sourcePlaylist = resolvedName,
            catalogName = resolvedCatalog,
            favoriteIds = favIds
        )
        val sanitized = channels.mapNotNull { sanitizeLiveChannelForDb(it) }
        if (sanitized.isEmpty()) {
            Result.failure(IllegalArgumentException("No valid stream URLs found in M3U content"))
        } else {
            liveChannelsWriteMutex.withLock {
                dao.upsertLiveChannels(sanitized)
            }
            Result.success(sanitized.size)
        }
    }

    suspend fun deleteLiveChannel(id: String) {
        addHiddenLiveChannelId(id)
        liveChannelsWriteMutex.withLock {
            dao.deleteLiveChannel(id)
        }
    }

    suspend fun restoreLiveChannel(channel: LiveChannelEntity) {
        removeHiddenLiveChannelId(channel.id)
        sanitizeLiveChannelForDb(channel)?.let { safe ->
            liveChannelsWriteMutex.withLock {
                dao.upsertLiveChannels(listOf(safe))
            }
        }
    }

    private fun getHiddenLiveChannelIds(): Set<String> {
        return hiddenChannelsPrefs.getStringSet("hidden_ids", emptySet())?.toSet() ?: emptySet()
    }

    private fun addHiddenLiveChannelId(id: String) {
        val updated = getHiddenLiveChannelIds().toMutableSet().apply { add(id) }
        hiddenChannelsPrefs.edit().putStringSet("hidden_ids", updated).apply()
    }

    private fun removeHiddenLiveChannelId(id: String) {
        val updated = getHiddenLiveChannelIds().toMutableSet().apply { remove(id) }
        hiddenChannelsPrefs.edit().putStringSet("hidden_ids", updated).apply()
    }

    suspend fun addOrSyncExtension(
        url: String,
        type: ExtensionType,
        customName: String?,
        catalogName: String? = null
    ): Result<String> {
        val favIds = dao.getFavoriteLiveChannelIds().toSet()
        val isCncBridge = ExtensionManifestFetcher.isCncVerseBridge("${customName.orEmpty()} $url")
        val result = fetcher.fetchAndParse(
            rawUrl = url,
            preferredType = type,
            customName = customName,
            catalogName = catalogName,
            favoriteChannelIds = favIds,
            skipMediaCatalogs = isCncBridge
        )
        return result.map { sync ->
            dao.upsertExtension(sync.extension)
            if (sync.liveChannels.isNotEmpty()) {
                val hiddenIds = getHiddenLiveChannelIds()
                val targetChannels = (if (type != ExtensionType.M3U_PLAYLIST) {
                    normalizeBridgeChannels(sync.liveChannels, sync.extension.name)
                } else {
                    sync.liveChannels.filterNot {
                        M3uParser.isReligiousChannel(it.name, it.category, it.streamUrl)
                    }
                })
                    .filterNot { it.id in hiddenIds }
                    .mapNotNull { sanitizeLiveChannelForDb(it) }
                val playlists = targetChannels.map { it.sourcePlaylist }.distinct()
                liveChannelsWriteMutex.withLock {
                    dao.replaceChannelsForPlaylists(playlists, targetChannels)
                }
            }
            if (isCncBridge) {
                dao.deleteAddonCatalogByProvider(sync.extension.name)
            } else if (sync.catalogItems.isNotEmpty()) {
                dao.deleteAddonCatalogByProvider(sync.extension.name)
                dao.upsertCustomMediaList(sync.catalogItems)
                saveCatalogDescriptors(sync.catalogDescriptors)
            }
            sync.message
        }
    }

    suspend fun resolveLiveChannelStream(streamUrl: String): Result<StreamSource> {
        return fetcher.resolveSingleChannelStream(streamUrl)
    }

    suspend fun setExtensionEnabled(id: String, enabled: Boolean) {
        dao.setExtensionEnabled(id, enabled)
    }

    suspend fun deleteExtension(id: String) {
        dao.deleteExtension(id)
    }

    suspend fun testTorrentBridge(url: String): Result<String> = fetcher.pingBridge(url)

    suspend fun saveCustomStream(
        title: String,
        url: String,
        subtitle: String = "Direct Link",
        provider: String = "Quick Play",
        catalogName: String = "Custom Streams"
    ) {
        val entity = CustomMediaEntity(
            id = "cm_${url.hashCode().toUInt().toString(16)}",
            title = title.ifBlank { url.substringAfterLast('/').substringBefore('?').ifBlank { "Custom Stream" } },
            subtitle = subtitle,
            description = url,
            streamUrl = url.trim(),
            formatName = StreamFormat.detect(url).name,
            mediaTypeName = if (url.trim().startsWith("magnet:", true)) MediaType.TORRENT.name else MediaType.WEB_STREAM.name,
            catalogName = catalogName,
            providerName = provider
        )
        dao.upsertCustomMedia(entity)
    }

    suspend fun deleteCustomMedia(id: String) {
        dao.deleteCustomMedia(id)
    }

    fun customMediaToDomain(entity: CustomMediaEntity): MediaItem {
        val format = runCatching { StreamFormat.valueOf(entity.formatName) }.getOrDefault(StreamFormat.AUTO)
        val mediaType = runCatching { MediaType.valueOf(entity.mediaTypeName) }.getOrDefault(MediaType.WEB_STREAM)
        val initialSources = if (entity.streamUrl.isNotBlank()) {
            listOf(
                StreamSource(
                    id = "${entity.id}_src",
                    label = "${format.badge} Source",
                    url = entity.streamUrl,
                    quality = format.badge,
                    format = format,
                    provider = entity.providerName
                )
            )
        } else emptyList()

        val regionalTags = com.example.data.model.RegionalPriority.detectTags(
            entity.title,
            entity.subtitle,
            entity.description,
            entity.catalogName
        )

        return MediaItem(
            id = entity.id,
            title = entity.title,
            subtitle = entity.subtitle,
            description = entity.description,
            type = mediaType,
            year = entity.year.ifBlank { format.badge },
            rating = entity.rating.ifBlank { "EXT" },
            durationLabel = entity.catalogName.ifBlank { entity.providerName },
            genres = (regionalTags + listOfNotNull(
                entity.catalogName.takeIf { it.isNotBlank() },
                entity.providerName.takeIf { it.isNotBlank() }
            )).distinct(),
            qualityBadge = if (entity.streamUrl.isNotBlank()) format.badge else "ADDON",
            posterUrl = entity.posterUrl,
            backdropUrl = entity.backdropUrl ?: entity.posterUrl,
            providerName = entity.providerName,
            catalogName = entity.catalogName.ifBlank { entity.providerName },
            addonBaseUrl = entity.addonBaseUrl,
            stremioType = entity.stremioType,
            stremioId = entity.stremioId,
            sources = initialSources
        )
    }

    fun startOfflineDownload(
        mediaId: String,
        title: String,
        subtitle: String,
        sourceUrl: String,
        artworkRes: Int? = null,
        artworkUrl: String? = null
    ): String {
        return downloadEngine.startDownload(mediaId, title, subtitle, sourceUrl, artworkRes, artworkUrl)
    }

    fun cancelDownload(id: String) {
        downloadEngine.cancelDownload(id)
    }

    suspend fun deleteDownload(id: String) {
        downloadEngine.deleteDownload(id)
    }

    fun getDownloadsStorageBytes(): Long = downloadEngine.getStorageUsedBytes()

    fun getOfflineFileUri(path: String): String = downloadEngine.fileUriFor(path)

    suspend fun getAccountBackupSummary(): com.example.data.local.AccountBackupSummary {
        return com.example.data.local.AccountBackupManager.getLiveSummary(
            context = appContext,
            dao = dao,
            settingsStore = settingsStore,
            hiddenChannelsPrefs = hiddenChannelsPrefs
        )
    }

    suspend fun exportAccountBackupJson(): String {
        return com.example.data.local.AccountBackupManager.exportToJson(
            context = appContext,
            dao = dao,
            settingsStore = settingsStore,
            hiddenChannelsPrefs = hiddenChannelsPrefs
        )
    }

    suspend fun restoreAccountBackupJson(rawJson: String): Result<com.example.data.local.AccountBackupCounts> {
        return com.example.data.local.AccountBackupManager.restoreFromJson(
            context = appContext,
            rawJson = rawJson,
            dao = dao,
            settingsStore = settingsStore,
            hiddenChannelsPrefs = hiddenChannelsPrefs
        )
    }

    suspend fun saveQuickLocalBackup(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = exportAccountBackupJson()
            val file = com.example.data.local.AccountBackupManager.quickBackupFile(appContext)
            file.writeText(json, Charsets.UTF_8)
            file.absolutePath
        }
    }

    suspend fun restoreQuickLocalBackup(): Result<com.example.data.local.AccountBackupCounts> = withContext(Dispatchers.IO) {
        val file = com.example.data.local.AccountBackupManager.quickBackupFile(appContext)
        if (!file.exists()) {
            return@withContext Result.failure(IllegalStateException("No local backup file found"))
        }
        val json = runCatching { file.readText(Charsets.UTF_8) }
            .getOrElse { return@withContext Result.failure(it) }
        restoreAccountBackupJson(json)
    }
}
