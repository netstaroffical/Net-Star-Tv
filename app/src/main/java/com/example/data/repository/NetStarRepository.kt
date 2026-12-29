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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class NetStarRepository(context: Context) {

    private val database = NetStarDatabase.getInstance(context)
    private val dao = database.netStarDao()
    val settingsStore = SettingsDataStore(context)
    private val fetcher = ExtensionManifestFetcher()
    val downloadEngine = DownloadEngine(context, dao)

    val continueWatching: Flow<List<ContinueWatchingEntity>> = dao.observeContinueWatching()
    val watchlistIds: Flow<Set<String>> = dao.observeWatchlistIds().map { it.toSet() }
    val liveChannels: Flow<List<LiveChannelEntity>> = dao.observeLiveChannels()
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
        dao.deleteAddonCatalogByProvider("Cinemeta Movie Database")
        // Keep CNCVerse Bridge strictly for stream URLs & Live TV (never rely on it for movie/series metadata)
        dao.deleteAddonCatalogByProvider("CNCVerse Bridge")
        dao.deleteLegacyBuiltinChannels()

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

    private fun normalizeBridgeChannels(
        channels: List<LiveChannelEntity>,
        addonName: String
    ): List<LiveChannelEntity> = channels.map { ch ->
        val srcCatalog = ch.sourcePlaylist.substringAfter("·", missingDelimiterValue = "")
            .trim()
            .ifBlank { null }
        val separatedBucket = M3uParser.resolveBridgeCatalog(
            rawGroup = ch.category,
            sourceCatalogName = srcCatalog ?: ch.catalogName,
            addonOrPlaylistName = addonName
        )
        ch.copy(
            catalogName = separatedBucket,
            country = ch.country.ifBlank { "BRIDGE" }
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
                        skipMediaCatalogs = isCncBridge
                    ).onSuccess { sync ->
                        dao.upsertExtension(sync.extension)
                        if (sync.liveChannels.isNotEmpty()) {
                            val targetChannels = if (type != ExtensionType.M3U_PLAYLIST) {
                                normalizeBridgeChannels(sync.liveChannels, sync.extension.name)
                            } else {
                                sync.liveChannels
                            }
                            targetChannels.map { it.sourcePlaylist }.distinct().forEach { pl ->
                                dao.deleteNonFavoriteChannelsByPlaylist(pl)
                            }
                            dao.upsertLiveChannels(targetChannels)
                            syncedPlaylists++
                        }
                        if (isCncBridge) {
                            dao.deleteAddonCatalogByProvider(sync.extension.name)
                        } else if (sync.catalogItems.isNotEmpty()) {
                            dao.deleteAddonCatalogByProvider(sync.extension.name)
                            dao.upsertCustomMediaList(sync.catalogItems)
                            syncedAddons++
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
        if (channels.isEmpty()) {
            Result.failure(IllegalArgumentException("No valid stream URLs found in M3U content"))
        } else {
            dao.upsertLiveChannels(channels)
            Result.success(channels.size)
        }
    }

    suspend fun deleteLiveChannel(id: String) {
        dao.deleteLiveChannel(id)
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
                val targetChannels = if (type != ExtensionType.M3U_PLAYLIST) {
                    normalizeBridgeChannels(sync.liveChannels, sync.extension.name)
                } else {
                    sync.liveChannels
                }
                targetChannels.map { it.sourcePlaylist }.distinct().forEach { pl ->
                    dao.deleteNonFavoriteChannelsByPlaylist(pl)
                }
                dao.upsertLiveChannels(targetChannels)
            }
            if (isCncBridge) {
                dao.deleteAddonCatalogByProvider(sync.extension.name)
            } else if (sync.catalogItems.isNotEmpty()) {
                dao.deleteAddonCatalogByProvider(sync.extension.name)
                dao.upsertCustomMediaList(sync.catalogItems)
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
}
