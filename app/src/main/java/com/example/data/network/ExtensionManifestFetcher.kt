package com.example.data.network

import android.util.Log
import com.example.data.local.CustomMediaEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.AudioLanguageBadge
import com.example.data.model.CatalogPageDescriptor
import com.example.data.model.ClearKeyUtils
import com.example.data.model.EpisodeItem
import com.example.data.model.ExtensionType
import com.example.data.model.MediaType
import com.example.data.model.RegionalPriority
import com.example.data.model.StreamFormat
import com.example.data.model.StreamHeaderUtils
import com.example.data.model.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder

data class ExtensionSyncResult(
    val extension: ExtensionEntity,
    val liveChannels: List<LiveChannelEntity> = emptyList(),
    val catalogItems: List<CustomMediaEntity> = emptyList(),
    val catalogDescriptors: List<CatalogPageDescriptor> = emptyList(),
    val message: String
)

data class CatalogPageResult(
    val items: List<CustomMediaEntity>,
    val nextSkip: Int,
    val hasMore: Boolean
)

data class ResolvedMetadata(
    val title: String? = null,
    val description: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val year: String? = null,
    val rating: String? = null,
    val matchedMetaId: String? = null,
    val matchedMetaType: String? = null,
    val matchedMetaBaseUrl: String? = null,
    val episodes: List<EpisodeItem> = emptyList()
)

data class GlobalSearchResult(
    val items: List<CustomMediaEntity> = emptyList(),
    val failedSourceCount: Int = 0,
    val searchedSourceCount: Int = 0
)

class ExtensionManifestFetcher {

    companion object {
        private const val TAG = "NetStarCatalog"
        const val RESOLVE_SCHEME = "netstar-stream://"

        fun buildResolveMarker(addonBaseUrl: String, stremioType: String, stremioId: String): String {
            val encBase = URLEncoder.encode(addonBaseUrl.trimEnd('/'), "UTF-8")
            val encType = URLEncoder.encode(stremioType, "UTF-8")
            val encId = URLEncoder.encode(stremioId, "UTF-8")
            return "$RESOLVE_SCHEME$encBase|$encType|$encId"
        }

        fun isResolveMarker(url: String): Boolean = url.startsWith(RESOLVE_SCHEME)

        fun isCncVerseBridge(nameOrUrl: String): Boolean {
            val lower = nameOrUrl.lowercase()
            return lower.contains("cncverse") || lower.contains("cncverse.dpdns.org")
        }

        fun isMetadataAddon(ext: ExtensionEntity): Boolean {
            val combined = "${ext.id} ${ext.name} ${ext.endpointUrl}".lowercase()
            return !isCncVerseBridge(combined) && (
                ext.id == "ext_db_aiometadata" ||
                    combined.contains("aiometadata") ||
                    combined.contains("aiostreams") ||
                    combined.contains("cinemeta") ||
                    combined.contains("tmdb") ||
                    combined.contains("metadata")
                )
        }

        private val noiseRegex = Regex(
            """(\[[^\]]*\]|\([^)]*\)|\b(4k|2160p|1080p|720p|480p|360p|hdr|hdr10|dv|dolby|atmos|web-?dl|webrip|hdrip|bluray|brrip|x264|x265|hevc|aac|esub|msub|dual\s*audio|multi\s*audio|hindi|tamil|malayalam|telugu|english|dubbed|subbed|season\s*\d+|s\d{1,2}\s*e?\d{0,2}|complete|uncut|extended)\b)""",
            RegexOption.IGNORE_CASE
        )

        fun normalizeMatchTitle(raw: String): String {
            val cleaned = raw
                .replace(noiseRegex, " ")
                .replace(Regex("[^a-zA-Z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .lowercase()
            return cleaned.ifBlank {
                raw.replace(Regex("[^a-zA-Z0-9\\s]"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .lowercase()
            }
        }

        fun cleanSearchQuery(raw: String): String {
            return raw
                .replace(noiseRegex, " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { raw.trim() }
        }

        fun scoreTitleMatch(
            queryRaw: String,
            candidateRaw: String,
            yearHint: String? = null,
            candidateYear: String? = null
        ): Int {
            val q = normalizeMatchTitle(queryRaw)
            val c = normalizeMatchTitle(candidateRaw)
            if (q.isBlank() || c.isBlank()) return 0

            val baseScore = when {
                q == c -> 1000
                c.startsWith(q) || q.startsWith(c) -> 760
                c.contains(q) || q.contains(c) -> 620
                else -> {
                    val qTokens = q.split(" ").filter { it.length > 1 }.toSet()
                    val cTokens = c.split(" ").filter { it.length > 1 }.toSet()
                    if (qTokens.isEmpty() || cTokens.isEmpty()) 0
                    else {
                        val overlap = qTokens.intersect(cTokens).size
                        val union = qTokens.union(cTokens).size
                        ((overlap.toDouble() / union.toDouble()) * 550.0).toInt()
                    }
                }
            }
            if (baseScore == 0) return 0
            val yHint = Regex("\\b(19|20)\\d{2}\\b").find(yearHint.orEmpty())?.value
            val yCand = Regex("\\b(19|20)\\d{2}\\b").find(candidateYear.orEmpty())?.value
            val yearBonus = when {
                yHint != null && yCand != null && yHint == yCand -> 120
                yHint != null && yCand != null && yHint != yCand -> -80
                else -> 0
            }
            return (baseScore + yearBonus).coerceAtLeast(0)
        }

        private val promoKeywords = listOf(
            "support the pr",
            "support the project",
            "support us",
            "december goal",
            "monthly goal",
            "goal:",
            "$",
            "donate",
            "donation",
            "patreon",
            "ko-fi",
            "kofi",
            "buymeacoffee",
            "buy me a coffee",
            "paypal",
            "upi",
            "telegram",
            "join our",
            "discord.gg"
        )

        fun isPromoOrInvalidStream(title: String, description: String = "", url: String = ""): Boolean {
            val combined = "$title $description".lowercase()
            if (promoKeywords.any { combined.contains(it) }) return true
            val cleanUrl = url.trim().lowercase()
            if (cleanUrl.isNotEmpty() &&
                !cleanUrl.startsWith("http://") &&
                !cleanUrl.startsWith("https://") &&
                !cleanUrl.startsWith("rtsp://") &&
                !cleanUrl.startsWith("rtmp://") &&
                !cleanUrl.startsWith("magnet:")
            ) {
                return true
            }
            if (cleanUrl.contains("ko-fi.com") ||
                cleanUrl.contains("patreon.com") ||
                cleanUrl.contains("buymeacoffee.com") ||
                cleanUrl.contains("paypal.com") ||
                cleanUrl.contains("paypal.me") ||
                cleanUrl.contains("t.me/")
            ) {
                return true
            }
            return false
        }
    }

    private val client get() = NetStarHttpClient.sharedClient
    private val searchCatalogCache = mutableMapOf<String, List<Pair<String, String>>>()

    suspend fun fetchAndParse(
        rawUrl: String,
        preferredType: ExtensionType,
        customName: String? = null,
        catalogName: String? = null,
        favoriteChannelIds: Set<String> = emptySet(),
        existingExtensionId: String? = null,
        skipMediaCatalogs: Boolean = false,
        skipSeriesCatalogs: Boolean = false
    ): Result<ExtensionSyncResult> = withContext(Dispatchers.IO) {
        val cleanUrl = NetStarHttpClient.normalizeStreamOrAddonUrl(rawUrl)
        if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// URL"))
        }
        if (cleanUrl.substringBefore('?').endsWith(".cs3", ignoreCase = true)) {
            return@withContext Result.failure(
                UnsupportedOperationException(
                    "External .cs3 executable plugins (DexClassLoader) are blocked for Android/Play security. Use Stremio JSON addons, M3U playlists, or Web Bridge instead."
                )
            )
        }

        runCatching {
            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Manifest/endpoint HTTP ${response.code} (${response.message}) for $cleanUrl")
                    throw IllegalStateException("HTTP ${response.code}: ${response.message}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    Log.w(TAG, "Empty body returned from $cleanUrl (HTTP ${response.code})")
                    throw IllegalStateException("Empty response from endpoint")
                }

                val resolvedId = existingExtensionId ?: "ext_${cleanUrl.hashCode().toUInt().toString(16)}"

                when {
                    preferredType == ExtensionType.M3U_PLAYLIST || body.trimStart().startsWith("#EXTM3U", true) -> {
                        val playlistName = customName?.takeIf { it.isNotBlank() }
                            ?: cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "M3U Playlist" }
                        val resolvedCatalog = catalogName?.takeIf { it.isNotBlank() }
                            ?: M3uParser.normalizeCatalogBucket(playlistName, playlistName)
                        val channels = M3uParser.parse(
                            rawContent = body,
                            sourcePlaylist = playlistName,
                            catalogName = resolvedCatalog,
                            favoriteIds = favoriteChannelIds
                        )
                        val ext = ExtensionEntity(
                            id = resolvedId,
                            name = playlistName,
                            catalogName = resolvedCatalog,
                            version = "M3U",
                            typeName = ExtensionType.M3U_PLAYLIST.name,
                            endpointUrl = cleanUrl,
                            description = "Live TV playlist ($resolvedCatalog) · ${channels.size} channels",
                            isEnabled = true,
                            itemCount = channels.size,
                            lastSyncedAt = System.currentTimeMillis(),
                            statusMessage = "Synced ${channels.size} channels"
                        )
                        ExtensionSyncResult(
                            extension = ext,
                            liveChannels = channels,
                            message = "Imported ${channels.size} $resolvedCatalog channels"
                        )
                    }

                    preferredType == ExtensionType.TORRENT_BRIDGE -> {
                        val bridgeName = customName?.takeIf { it.isNotBlank() } ?: "Torrent HTTP Bridge"
                        val bridgeBase = cleanUrl.trimEnd('/')
                        val liveFromBridge = mutableListOf<LiveChannelEntity>()
                        val mediaFromBridge = mutableListOf<CustomMediaEntity>()
                        val trimmed = body.trimStart()
                        when {
                            trimmed.startsWith("#EXTM3U", ignoreCase = true) -> {
                                liveFromBridge.addAll(
                                    M3uParser.parse(
                                        rawContent = body,
                                        sourcePlaylist = bridgeName,
                                        catalogName = catalogName?.takeIf { it.isNotBlank() } ?: bridgeName,
                                        favoriteIds = favoriteChannelIds
                                    )
                                )
                            }
                            trimmed.startsWith("{") -> {
                                val parsed = parseStremioOrJsonManifest(
                                    jsonText = body,
                                    url = cleanUrl,
                                    preferredType = ExtensionType.TORRENT_BRIDGE,
                                    customName = bridgeName,
                                    overrideCatalogName = catalogName,
                                    extensionId = resolvedId,
                                    favoriteChannelIds = favoriteChannelIds,
                                    routeLiveToOthers = true
                                )
                                liveFromBridge.addAll(parsed.liveChannels)
                                mediaFromBridge.addAll(parsed.catalogItems)
                            }
                            trimmed.startsWith("[") -> {
                                val parsed = parseJsonArrayCatalog(
                                    array = JSONArray(body),
                                    url = cleanUrl,
                                    preferredType = ExtensionType.TORRENT_BRIDGE,
                                    customName = bridgeName,
                                    overrideCatalogName = catalogName,
                                    extensionId = resolvedId,
                                    favoriteChannelIds = favoriteChannelIds,
                                    routeLiveToOthers = true
                                )
                                liveFromBridge.addAll(parsed.liveChannels)
                                mediaFromBridge.addAll(parsed.catalogItems)
                            }
                        }
                        val statusSummary = buildString {
                            append("Online (${response.code})")
                            if (mediaFromBridge.isNotEmpty()) append(" · ${mediaFromBridge.size} videos")
                            if (liveFromBridge.isNotEmpty()) append(" · ${liveFromBridge.size} Live → Bridge")
                        }
                        val ext = ExtensionEntity(
                            id = resolvedId,
                            name = bridgeName,
                            catalogName = catalogName?.takeIf { it.isNotBlank() } ?: "Bridge",
                            version = "HTTP",
                            typeName = ExtensionType.TORRENT_BRIDGE.name,
                            endpointUrl = bridgeBase,
                            description = "Bridge supports MP4/MKV/AVI/MOV/Torrent & Live TV → Bridge",
                            isEnabled = true,
                            itemCount = (mediaFromBridge.size + liveFromBridge.size).coerceAtLeast(1),
                            lastSyncedAt = System.currentTimeMillis(),
                            statusMessage = statusSummary
                        )
                        ExtensionSyncResult(
                            extension = ext,
                            liveChannels = liveFromBridge,
                            catalogItems = sortPrioritizingRegional(mediaFromBridge),
                            message = "Bridge $statusSummary"
                        )
                    }

                    body.trimStart().startsWith("{") -> {
                        parseStremioOrJsonManifest(
                            jsonText = body,
                            url = cleanUrl,
                            preferredType = preferredType,
                            customName = customName,
                            overrideCatalogName = catalogName,
                            extensionId = resolvedId,
                            favoriteChannelIds = favoriteChannelIds,
                            routeLiveToOthers = preferredType != ExtensionType.M3U_PLAYLIST,
                            skipMediaCatalogs = skipMediaCatalogs,
                            skipSeriesCatalogs = skipSeriesCatalogs
                        )
                    }

                    body.trimStart().startsWith("[") -> {
                        parseJsonArrayCatalog(
                            array = JSONArray(body),
                            url = cleanUrl,
                            preferredType = preferredType,
                            customName = customName,
                            overrideCatalogName = catalogName,
                            extensionId = resolvedId,
                            favoriteChannelIds = favoriteChannelIds,
                            routeLiveToOthers = preferredType != ExtensionType.M3U_PLAYLIST
                        )
                    }

                    else -> {
                        val ext = ExtensionEntity(
                            id = resolvedId,
                            name = customName?.takeIf { it.isNotBlank() } ?: "Web Bridge",
                            catalogName = catalogName?.takeIf { it.isNotBlank() } ?: "Web",
                            version = "1.0",
                            typeName = ExtensionType.WEB_PROVIDER.name,
                            endpointUrl = cleanUrl,
                            description = "Custom web provider bridge ready for Ad-Free Web Extractor",
                            isEnabled = true,
                            itemCount = 1,
                            lastSyncedAt = System.currentTimeMillis(),
                            statusMessage = "Reachable"
                        )
                        ExtensionSyncResult(
                            extension = ext,
                            message = "Added as Web Bridge provider"
                        )
                    }
                }
            }
        }
    }

    private fun parseStremioOrJsonManifest(
        jsonText: String,
        url: String,
        preferredType: ExtensionType,
        customName: String?,
        overrideCatalogName: String?,
        extensionId: String,
        favoriteChannelIds: Set<String> = emptySet(),
        routeLiveToOthers: Boolean = true,
        skipMediaCatalogs: Boolean = false,
        skipSeriesCatalogs: Boolean = false
    ): ExtensionSyncResult {
        val json = JSONObject(jsonText)
        val name = customName?.takeIf { it.isNotBlank() }
            ?: json.optString("name").takeIf { it.isNotBlank() }
            ?: json.optString("id").takeIf { it.isNotBlank() }
            ?: "Custom Extension"
        val version = json.optString("version", "1.0.0").ifBlank { "1.0.0" }
        val desc = json.optString("description", "Custom media extension manifest").ifBlank { "Custom media extension" }
        val addonBaseUrl = url.substringBefore("/manifest.json").trimEnd('/')

        // Cache search-capable catalogs so both AIOMetadata title-match fallback and CNCVerse stream search are instant
        cacheSearchCatalogs(addonBaseUrl, json.optJSONArray("catalogs"))

        val catalogItems = mutableListOf<CustomMediaEntity>()
        val catalogDescriptors = mutableListOf<CatalogPageDescriptor>()
        val bridgeLiveChannels = mutableListOf<LiveChannelEntity>()

        // 0) Extract any live TV channels declared inside bridge JSON payloads
        val liveArr = json.optJSONArray("liveChannels") ?: json.optJSONArray("channels")
        if (liveArr != null) {
            bridgeLiveChannels.addAll(
                extractLiveChannelsFromJson(
                    array = liveArr,
                    sourceName = name,
                    addonBaseUrl = addonBaseUrl,
                    defaultType = "tv",
                    favoriteChannelIds = favoriteChannelIds,
                    onlyLiveEntries = false,
                    catalogLabel = overrideCatalogName
                )
            )
        }

        // 1) Parse inline metas/items/streams/torrents if present (skip movie/series metadata for CNCVerse Bridge)
        val inlineMetas = json.optJSONArray("metas")
            ?: json.optJSONArray("items")
            ?: json.optJSONArray("streams")
            ?: json.optJSONArray("torrents")
        if (inlineMetas != null) {
            if (!skipMediaCatalogs) {
                val inlineCatalog = overrideCatalogName?.takeIf { it.isNotBlank() } ?: name
                val parsedInline = parseMetaArray(inlineMetas, name, inlineCatalog, addonBaseUrl, "movie")
                val filteredInline = if (skipSeriesCatalogs) {
                    parsedInline.filterNot { isSeriesType(it.stremioType ?: it.mediaTypeName) }
                } else {
                    parsedInline
                }
                catalogItems.addAll(filteredInline)
            }
            if (routeLiveToOthers) {
                bridgeLiveChannels.addAll(
                    extractLiveChannelsFromJson(
                        array = inlineMetas,
                        sourceName = name,
                        addonBaseUrl = addonBaseUrl,
                        defaultType = "tv",
                        favoriteChannelIds = favoriteChannelIds,
                        onlyLiveEntries = true,
                        catalogLabel = overrideCatalogName
                    )
                )
            }
        }

        // 2) Load ALL catalogs in manifest.json (NO strict movie/series filter, NO artificial cap!)
        val catalogsArr = json.optJSONArray("catalogs")
        var fetchedCatalogCount = 0
        var failedCatalogCount = 0
        if (catalogsArr != null && url.contains("manifest.json", ignoreCase = true)) {
            val totalDeclared = catalogsArr.length()
            Log.d(TAG, "Parsing $totalDeclared declared catalog(s) from $name ($url)")

            for (i in 0 until totalDeclared) {
                val catObj = catalogsArr.optJSONObject(i) ?: continue
                val catType = catObj.optString("type").trim()
                val catId = catObj.optString("id").trim()
                // Accept ALL catalogs as long as both id and type are non-empty!
                if (catId.isEmpty() || catType.isEmpty()) {
                    Log.w(TAG, "Skipping catalog[$i] in $name: empty type='$catType' or id='$catId'")
                    continue
                }

                val catNameRaw = catObj.optString("name").trim()
                    .ifBlank { catId }
                val isLiveCatalog = isLiveTvCatalog(catType, catId, catNameRaw)
                val isSeriesCat = isSeriesCatalog(catType, catId, catNameRaw)

                // CNCVerse Bridge: keep Movie catalogs + Live TV, strictly skip Series catalogs (AIOMetadata only)
                if (skipMediaCatalogs && !isLiveCatalog) {
                    continue
                }
                if (skipSeriesCatalogs && !isLiveCatalog && isSeriesCat) {
                    continue
                }

                val finalCatalogName = when {
                    isLiveCatalog && routeLiveToOthers -> "Bridge"
                    !overrideCatalogName.isNullOrBlank() &&
                        overrideCatalogName != "Movies & Series" &&
                        !overrideCatalogName.equals(name, ignoreCase = true) -> overrideCatalogName
                    else -> catNameRaw
                }

                val encodedType = URLEncoder.encode(catType, "UTF-8")
                val encodedId = URLEncoder.encode(catId, "UTF-8")
                val catalogUrl = "$addonBaseUrl/catalog/$encodedType/$encodedId.json"

                // Isolate errors PER catalog so one failing catalog never blocks others (e.g. Castle TV / Jio Tv +)!
                try {
                    val catReq = Request.Builder()
                        .url(catalogUrl)
                        .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                        .build()

                    client.newCall(catReq).execute().use { catRes ->
                        if (!catRes.isSuccessful) {
                            failedCatalogCount++
                            Log.w(
                                TAG,
                                "Catalog '$catNameRaw' (type=$catType, id=$catId) FAILED: HTTP ${catRes.code} ${catRes.message} -> $catalogUrl"
                            )
                            return@use
                        }
                        val catBody = catRes.body?.string().orEmpty()
                        if (catBody.isBlank()) {
                            failedCatalogCount++
                            Log.w(
                                TAG,
                                "Catalog '$catNameRaw' (type=$catType, id=$catId) returned EMPTY body (HTTP ${catRes.code}) -> $catalogUrl"
                            )
                            return@use
                        }
                        val trimmed = catBody.trimStart()
                        val metas: JSONArray? = when {
                            trimmed.startsWith("{") -> {
                                val catJson = JSONObject(catBody)
                                catJson.optJSONArray("metas")
                                    ?: catJson.optJSONArray("items")
                                    ?: catJson.optJSONArray("channels")
                                    ?: catJson.optJSONArray("streams")
                            }
                            trimmed.startsWith("[") -> JSONArray(catBody)
                            else -> null
                        }

                        if (metas == null || metas.length() == 0) {
                            Log.w(
                                TAG,
                                "Catalog '$catNameRaw' (type=$catType, id=$catId) returned 0 items (HTTP ${catRes.code}) -> $catalogUrl"
                            )
                            return@use
                        }

                        if (isLiveCatalog && routeLiveToOthers) {
                            val liveParsed = extractLiveChannelsFromJson(
                                array = metas,
                                sourceName = "$name · $catNameRaw",
                                addonBaseUrl = addonBaseUrl,
                                defaultType = catType,
                                favoriteChannelIds = favoriteChannelIds,
                                onlyLiveEntries = false,
                                catalogLabel = catNameRaw,
                                addonName = name
                            )
                            bridgeLiveChannels.addAll(liveParsed)
                            Log.d(
                                TAG,
                                "Catalog '$catNameRaw' (type=$catType, id=$catId) routed ${liveParsed.size} Live TV channels → $catNameRaw"
                            )
                        } else {
                            val rawParsed = parseMetaArray(
                                metas = metas,
                                providerName = name,
                                catalogName = finalCatalogName,
                                addonBaseUrl = addonBaseUrl,
                                defaultType = catType,
                                maxItems = 40
                            )
                            val parsedMedia = when {
                                skipSeriesCatalogs -> rawParsed.filterNot { isSeriesType(it.stremioType ?: it.mediaTypeName) }
                                isSeriesCat -> rawParsed.filterNot { isDailySerialEntity(it) }
                                else -> rawParsed
                            }
                            catalogItems.addAll(parsedMedia)
                            catalogDescriptors.add(
                                CatalogPageDescriptor(
                                    catalogName = finalCatalogName,
                                    addonBaseUrl = addonBaseUrl,
                                    providerName = name,
                                    catType = catType,
                                    catId = catId,
                                    nextSkip = minOf(metas.length(), 40),
                                    hasMore = metas.length() >= 10
                                )
                            )

                            // Also capture any individual live/tv streams nested inside mixed catalogs
                            if (routeLiveToOthers) {
                                val nestedLive = extractLiveChannelsFromJson(
                                    array = metas,
                                    sourceName = "$name · $catNameRaw",
                                    addonBaseUrl = addonBaseUrl,
                                    defaultType = catType,
                                    favoriteChannelIds = favoriteChannelIds,
                                    onlyLiveEntries = true,
                                    catalogLabel = catNameRaw,
                                    addonName = name
                                )
                                if (nestedLive.isNotEmpty()) {
                                    bridgeLiveChannels.addAll(nestedLive)
                                    Log.d(TAG, "Extracted ${nestedLive.size} nested Live TV channels from '$catNameRaw'")
                                }
                            }
                            Log.d(
                                TAG,
                                "Catalog '$catNameRaw' (type=$catType, id=$catId) loaded ${parsedMedia.size} items"
                            )
                        }
                        fetchedCatalogCount++
                    }
                } catch (e: Exception) {
                    failedCatalogCount++
                    Log.e(
                        TAG,
                        "Catalog '$catNameRaw' (type=$catType, id=$catId) EXCEPTION: ${e.javaClass.simpleName}: ${e.message} -> $catalogUrl",
                        e
                    )
                }
            }
        }

        val resolvedType = when {
            preferredType == ExtensionType.TORRENT_BRIDGE -> ExtensionType.TORRENT_BRIDGE
            json.has("pluginLists") || json.has("manifestVersion") -> ExtensionType.CLOUDSTREAM_REPO
            json.has("catalogs") || json.has("resources") -> ExtensionType.STREMIO_ADDON
            else -> preferredType
        }

        val sortedMedia = sortPrioritizingRegional(catalogItems.distinctBy { it.id })
        val distinctLive = bridgeLiveChannels.distinctBy { it.id }
        val totalItems = sortedMedia.size

        val statusMsg = buildString {
            when {
                skipMediaCatalogs -> append("Stream bridge ready (metadata via AIOMetadata)")
                skipSeriesCatalogs && fetchedCatalogCount > 0 -> append("Synced $totalItems movie titles · Series via AIOMetadata")
                fetchedCatalogCount > 0 -> append("Synced $totalItems titles from $fetchedCatalogCount catalog(s)")
                resolvedType == ExtensionType.CLOUDSTREAM_REPO -> append("Metadata only (.cs3 runtime execution disabled)")
                else -> append("Manifest verified (${resolvedType.label})")
            }
            if (distinctLive.isNotEmpty()) {
                append(" · ${distinctLive.size} Live TV")
            }
            if (failedCatalogCount > 0) {
                append(" · $failedCatalogCount failed")
            }
        }

        val ext = ExtensionEntity(
            id = extensionId,
            name = name,
            catalogName = overrideCatalogName?.takeIf { it.isNotBlank() } ?: name,
            version = version,
            typeName = resolvedType.name,
            endpointUrl = url,
            description = if (skipMediaCatalogs) {
                "Playable stream URL bridge (movie & series metadata fetched from AIOMetadata)."
            } else desc,
            isEnabled = true,
            itemCount = (totalItems + distinctLive.size).coerceAtLeast(json.optJSONArray("catalogs")?.length() ?: 0),
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = statusMsg
        )
        return ExtensionSyncResult(
            extension = ext,
            liveChannels = distinctLive,
            catalogItems = sortedMedia,
            catalogDescriptors = catalogDescriptors.distinctBy { it.catalogName.lowercase() },
            message = if (skipMediaCatalogs) {
                "$name ready for streams${if (distinctLive.isNotEmpty()) " (${distinctLive.size} live TV)" else ""}"
            } else {
                "Loaded $name ($totalItems titles${if (distinctLive.isNotEmpty()) ", ${distinctLive.size} live TV" else ""}${if (failedCatalogCount > 0) ", $failedCatalogCount failed" else ""})"
            }
        )
    }

    suspend fun fetchCatalogPage(
        descriptor: CatalogPageDescriptor,
        skip: Int
    ): Result<CatalogPageResult> = withContext(Dispatchers.IO) {
        val cleanBase = descriptor.addonBaseUrl.trimEnd('/')
        if (!cleanBase.startsWith("http", true)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid addon base URL"))
        }
        val encodedType = URLEncoder.encode(descriptor.catType, "UTF-8")
        val encodedId = URLEncoder.encode(descriptor.catId, "UTF-8")
        val nextPage = (skip / 20) + 1
        val candidateUrls = listOf(
            "$cleanBase/catalog/$encodedType/$encodedId/skip=$skip.json",
            "$cleanBase/catalog/$encodedType/$encodedId.json?skip=$skip&page=$nextPage"
        )

        runCatching {
            var bestMetas: JSONArray? = null
            var lastError: String? = null
            for (pageUrl in candidateUrls) {
                try {
                    val req = Request.Builder()
                        .url(pageUrl)
                        .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                        .build()
                    client.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) {
                            lastError = "HTTP ${res.code}"
                            return@use
                        }
                        val body = res.body?.string().orEmpty().trimStart()
                        val metas = when {
                            body.startsWith("{") -> {
                                val obj = JSONObject(body)
                                obj.optJSONArray("metas")
                                    ?: obj.optJSONArray("items")
                                    ?: obj.optJSONArray("results")
                            }
                            body.startsWith("[") -> JSONArray(body)
                            else -> null
                        }
                        if (metas != null && metas.length() > 0) {
                            bestMetas = metas
                        }
                    }
                    if (bestMetas != null) break
                } catch (e: Exception) {
                    lastError = e.message
                    Log.w(TAG, "Pagination fetch failed for $pageUrl: ${e.message}")
                }
            }

            val metas = bestMetas
                ?: return@runCatching CatalogPageResult(
                    items = emptyList(),
                    nextSkip = skip,
                    hasMore = false
                )

            val parsed = parseMetaArray(
                metas = metas,
                providerName = descriptor.providerName,
                catalogName = descriptor.catalogName,
                addonBaseUrl = cleanBase,
                defaultType = descriptor.catType,
                maxItems = 50
            )
            Log.d(TAG, "Loaded page skip=$skip (${parsed.size} items) for '${descriptor.catalogName}' (lastErr=$lastError)")
            CatalogPageResult(
                items = parsed,
                nextSkip = skip + metas.length(),
                hasMore = metas.length() >= 10 && parsed.isNotEmpty()
            )
        }
    }

    private fun cacheSearchCatalogs(addonBaseUrl: String, catalogsArr: JSONArray?) {
        if (catalogsArr == null || !addonBaseUrl.startsWith("http", true)) return
        val searchCats = mutableListOf<Pair<String, String>>()
        for (i in 0 until catalogsArr.length()) {
            val cat = catalogsArr.optJSONObject(i) ?: continue
            val type = cat.optString("type").trim()
            val id = cat.optString("id").trim()
            if (type.isEmpty() || id.isEmpty()) continue
            val extras = cat.optJSONArray("extra")
            var supportsSearch = false
            if (extras != null) {
                for (j in 0 until extras.length()) {
                    if (extras.optJSONObject(j)?.optString("name").equals("search", true)) {
                        supportsSearch = true
                        break
                    }
                }
            }
            if (supportsSearch || id.contains("search", true)) {
                searchCats.add(type to id)
            }
        }
        if (searchCats.isNotEmpty()) {
            synchronized(searchCatalogCache) {
                searchCatalogCache[addonBaseUrl.trimEnd('/')] = searchCats.distinct()
            }
        }
    }

    private fun getSearchCatalogsForAddon(addonBaseUrl: String, targetType: String): List<Pair<String, String>> {
        val cleanBase = addonBaseUrl.trimEnd('/')
        val cached = synchronized(searchCatalogCache) { searchCatalogCache[cleanBase] }
        if (cached != null && cached.isNotEmpty()) {
            val sameType = cached.filter { it.first.equals(targetType, true) }
            val otherTypes = cached.filterNot { it.first.equals(targetType, true) }
            return (sameType + otherTypes).distinct()
        }
        // Fetch manifest lazily once to discover exact search-capable catalogs
        try {
            val manifestReq = Request.Builder()
                .url("$cleanBase/manifest.json")
                .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                .build()
            client.newCall(manifestReq).execute().use { res ->
                if (res.isSuccessful) {
                    val body = res.body?.string().orEmpty()
                    if (body.trimStart().startsWith("{")) {
                        cacheSearchCatalogs(cleanBase, JSONObject(body).optJSONArray("catalogs"))
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Lazy manifest search discovery failed for $cleanBase: ${e.message}")
        }
        val refreshed = synchronized(searchCatalogCache) { searchCatalogCache[cleanBase] }
        if (!refreshed.isNullOrEmpty()) {
            val sameType = refreshed.filter { it.first.equals(targetType, true) }
            val otherTypes = refreshed.filterNot { it.first.equals(targetType, true) }
            return (sameType + otherTypes).distinct()
        }
        return listOf(targetType to "top", targetType to "search", targetType to "popular")
    }

    private fun isLiveTvCatalog(catType: String, catId: String, catName: String): Boolean {
        val t = catType.lowercase()
        val combined = "$catType $catId $catName".lowercase()
        return t == "tv" || t == "live" || t == "channel" || t == "channels" || t == "iptv" ||
            combined.contains("jio tv") || combined.contains("jiotv") ||
            combined.contains("live tv") || combined.contains("iptv")
    }

    private fun extractLiveChannelsFromJson(
        array: JSONArray,
        sourceName: String,
        addonBaseUrl: String,
        defaultType: String,
        favoriteChannelIds: Set<String>,
        onlyLiveEntries: Boolean = false,
        catalogLabel: String? = null,
        addonName: String? = null
    ): List<LiveChannelEntity> {
        val out = mutableListOf<LiveChannelEntity>()
        val resolvedAddonName = M3uParser.cleanLabelOrNull(addonName)
            ?: M3uParser.cleanLabelOrNull(sourceName.substringBefore("·").trim())
        val resolvedSourceCatalog = M3uParser.cleanLabelOrNull(catalogLabel)
            ?: M3uParser.cleanLabelOrNull(
                if (sourceName.contains("·")) sourceName.substringAfter("·").trim() else null
            )

        for (i in 0 until minOf(array.length(), 250)) {
            val obj = array.optJSONObject(i) ?: continue
            val type = obj.optString("type").ifBlank { defaultType }.lowercase()
            val stremioId = obj.optString("id").takeIf { it.isNotBlank() }
            val directStreamUrl = obj.optString("streamUrl")
                .ifBlank { obj.optString("url") }
                .ifBlank { obj.optString("link") }
                .ifBlank { obj.optString("externalUrl") }
                .trim()

            val hasDirectHttp = directStreamUrl.startsWith("http://", true) ||
                directStreamUrl.startsWith("https://", true) ||
                directStreamUrl.startsWith("rtsp://", true) ||
                directStreamUrl.startsWith("rtmp://", true)

            val looksLive = type == "tv" || type == "live" || type == "channel" || type == "iptv" ||
                obj.optBoolean("isLive", false) ||
                directStreamUrl.contains(".m3u8", true) ||
                directStreamUrl.startsWith("rtsp://", true) ||
                directStreamUrl.startsWith("rtmp://", true)

            if (onlyLiveEntries && !looksLive) continue

            val finalStreamUrl = when {
                hasDirectHttp -> directStreamUrl
                stremioId != null && addonBaseUrl.startsWith("http", true) ->
                    buildResolveMarker(addonBaseUrl, type.ifBlank { "tv" }, stremioId)
                else -> continue
            }

            val chName = obj.optString("name")
                .ifBlank { obj.optString("title") }
                .ifBlank { "Bridge Live ${i + 1}" }
            val logo = obj.optString("logo")
                .ifBlank { obj.optString("poster") }
                .takeIf { it.startsWith("http") }

            // Check category / group / genre (first item if JSON array), rejecting empty/blank/"null"
            val rawGenre = obj.optJSONArray("genres")?.optString(0)?.takeIf { M3uParser.cleanLabelOrNull(it) != null }
                ?: obj.optString("genre")
            val rawGroup = M3uParser.cleanLabelOrNull(obj.optString("category"))
                ?: M3uParser.cleanLabelOrNull(obj.optString("group"))
                ?: M3uParser.cleanLabelOrNull(obj.optString("group-title"))
                ?: M3uParser.cleanLabelOrNull(rawGenre)

            val resolvedBucket = M3uParser.resolveBridgeCatalog(
                rawGroup = rawGroup,
                sourceCatalogName = resolvedSourceCatalog,
                addonOrPlaylistName = resolvedAddonName
            )
            val displayCategory = rawGroup
                ?: resolvedSourceCatalog
                ?: resolvedAddonName
                ?: "Bridge Live TV"

            val stableKey = "$sourceName|$resolvedBucket|$chName|${stremioId ?: finalStreamUrl}"
            val stableId = "ch_${stableKey.hashCode().toUInt().toString(16)}"

            val qualityLabel = if (isResolveMarker(finalStreamUrl)) "LIVE"
            else StreamFormat.detect(finalStreamUrl).badge
            val parsedHeaders = parseStreamHeaders(obj)
            val (drmType, drmKey) = parseStreamDrm(obj)
            val finalQuality = if (ClearKeyUtils.isClearKeyDrm(drmType, drmKey)) "DRM" else qualityLabel

            out.add(
                LiveChannelEntity(
                    id = stableId,
                    name = chName,
                    category = displayCategory,
                    catalogName = resolvedBucket,
                    streamUrl = finalStreamUrl,
                    logoUrl = logo,
                    quality = finalQuality,
                    country = obj.optString("country").ifBlank { "BRIDGE" }.uppercase(),
                    sourcePlaylist = sourceName,
                    isFavorite = favoriteChannelIds.contains(stableId),
                    drmLicenseType = drmType,
                    drmLicenseKey = drmKey,
                    headersJson = StreamHeaderUtils.encodeHeaders(parsedHeaders)
                )
            )
        }
        return out
    }

    private fun parseMetaArray(
        metas: JSONArray,
        providerName: String,
        catalogName: String,
        addonBaseUrl: String,
        defaultType: String,
        maxItems: Int = 40
    ): List<CustomMediaEntity> {
        val result = mutableListOf<CustomMediaEntity>()
        val limit = minOf(metas.length(), maxItems)
        for (i in 0 until limit) {
            val obj = metas.optJSONObject(i) ?: continue
            val stremioId = obj.optString("id").takeIf { it.isNotBlank() }
            val metaType = obj.optString("type").ifBlank { defaultType }
            val streamUrl = obj.optString("url")
                .ifBlank { obj.optString("streamUrl") }
                .ifBlank { obj.optString("externalUrl") }
                .ifBlank {
                    val infoHash = obj.optString("infoHash")
                    if (infoHash.isNotBlank()) "magnet:?xt=urn:btih:$infoHash" else ""
                }
            if (streamUrl.isBlank() && stremioId.isNullOrBlank()) continue

            val title = obj.optString("name")
                .ifBlank { obj.optString("title") }
                .ifBlank { "Item ${i + 1}" }
            val poster = obj.optString("poster").takeIf { it.startsWith("http") }
            val bg = obj.optString("background").takeIf { it.startsWith("http") } ?: poster

            val releasedIso = obj.optString("released").trim().substringBefore("T")
                .takeIf { Regex("""^\d{4}-\d{2}-\d{2}$""").matches(it) }
            val year = releasedIso
                ?: obj.optString("releaseInfo").ifBlank { obj.optString("year") }
            val rating = obj.optString("imdbRating")

            // IMPORTANT: Keep description BLANK if missing so Smart Click Behavior can direct-play items like Castle TV!
            val desc = obj.optString("description").trim()
                .ifBlank { obj.optString("overview").trim() }
                .ifBlank { obj.optString("plot").trim() }

            if (isPromoOrInvalidStream(title, desc, streamUrl)) continue

            // Parse genres, audioLanguages & original_language for clean ORIGINAL / DUAL / MULTI card badges
            val rawGenres = obj.optJSONArray("genres")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }.joinToString(" ")
            }.orEmpty()
            val explicitAudioLangs = buildList {
                listOf("audioLanguages", "audio_languages", "languages", "availableLanguages").forEach { key ->
                    val arr = obj.optJSONArray(key)
                    if (arr != null) {
                        for (j in 0 until arr.length()) {
                            arr.optString(j).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    } else {
                        val s = obj.optString(key)
                        if (s.isNotBlank()) {
                            s.split(",", "/", "|").map { it.trim() }.filter { it.isNotBlank() }.forEach { add(it) }
                        }
                    }
                }
            }
            val origLang = obj.optString("original_language")
                .ifBlank { obj.optString("originalLanguage") }
                .ifBlank { obj.optString("language") }
                .ifBlank { obj.optString("lang") }
                .takeIf { it.isNotBlank() }
            val extraAudioTags = obj.optString("audio") + " " + obj.optString("subtitles") + " " + obj.optString("tags")

            val audioBadge = AudioLanguageBadge.detectFromMetadata(
                explicitAudioLanguages = explicitAudioLangs,
                originalLanguage = origLang,
                title,
                desc,
                catalogName,
                rawGenres,
                extraAudioTags
            )

            val subtitleText = buildString {
                append(audioBadge.badgeText)
                append(" · ")
                append(catalogName)
                append(" · ")
                append(metaType.replaceFirstChar { it.uppercase() })
            }

            val idSeed = "$providerName|$catalogName|${stremioId ?: streamUrl}|$title"
            val itemId = "st_${idSeed.hashCode().toUInt().toString(16)}"

            val mediaType = when {
                streamUrl.startsWith("magnet:", true) -> MediaType.TORRENT
                metaType.equals("series", true) -> MediaType.SERIES
                metaType.equals("tv", true) || metaType.equals("live", true) -> MediaType.LIVE_TV
                metaType.equals("movie", true) -> MediaType.MOVIE
                else -> MediaType.MOVIE
            }

            result.add(
                CustomMediaEntity(
                    id = itemId,
                    title = title,
                    subtitle = subtitleText,
                    description = desc,
                    streamUrl = streamUrl,
                    formatName = if (streamUrl.isNotBlank()) StreamFormat.detect(streamUrl).name else StreamFormat.AUTO.name,
                    mediaTypeName = mediaType.name,
                    catalogName = catalogName,
                    posterUrl = poster,
                    backdropUrl = bg,
                    year = year,
                    rating = rating,
                    providerName = providerName,
                    addonBaseUrl = addonBaseUrl.takeIf { it.startsWith("http") },
                    stremioType = metaType,
                    stremioId = stremioId
                )
            )
        }
        return sortPrioritizingRegional(result)
    }

    private fun sortPrioritizingRegional(items: List<CustomMediaEntity>): List<CustomMediaEntity> {
        return items.sortedWith(
            compareBy<CustomMediaEntity> {
                RegionalPriority.score(it.title, it.subtitle, it.description, it.catalogName)
            }
        )
    }

    private fun parseJsonArrayCatalog(
        array: JSONArray,
        url: String,
        preferredType: ExtensionType,
        customName: String?,
        overrideCatalogName: String?,
        extensionId: String,
        favoriteChannelIds: Set<String> = emptySet(),
        routeLiveToOthers: Boolean = true
    ): ExtensionSyncResult {
        val name = customName?.takeIf { it.isNotBlank() } ?: "JSON Feed"
        val catalogName = overrideCatalogName?.takeIf { it.isNotBlank() } ?: name
        val addonBaseUrl = url.substringBeforeLast('/')
        val items = parseMetaArray(array, name, catalogName, addonBaseUrl, "movie")
        val liveChannels = if (routeLiveToOthers) {
            extractLiveChannelsFromJson(
                array = array,
                sourceName = name,
                addonBaseUrl = addonBaseUrl,
                defaultType = "tv",
                favoriteChannelIds = favoriteChannelIds,
                onlyLiveEntries = true
            )
        } else emptyList()
        val ext = ExtensionEntity(
            id = extensionId,
            name = name,
            catalogName = catalogName,
            version = "JSON",
            typeName = preferredType.name,
            endpointUrl = url,
            description = "Loaded ${items.size} items${if (liveChannels.isNotEmpty()) ", ${liveChannels.size} live → Bridge" else ""} from JSON feed",
            isEnabled = true,
            itemCount = items.size + liveChannels.size,
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = "${items.size} items loaded"
        )
        return ExtensionSyncResult(
            extension = ext,
            liveChannels = liveChannels,
            catalogItems = items,
            message = "Loaded ${items.size} feed items${if (liveChannels.isNotEmpty()) " & ${liveChannels.size} live → Bridge" else ""}"
        )
    }

    suspend fun resolveSingleChannelStream(markerUri: String): Result<StreamSource> = withContext(Dispatchers.IO) {
        if (!isResolveMarker(markerUri)) {
            return@withContext Result.failure(IllegalArgumentException("Not a bridge resolve URI"))
        }
        val payload = markerUri.removePrefix(RESOLVE_SCHEME)
        val parts = payload.split("|")
        if (parts.size < 3) {
            return@withContext Result.failure(IllegalArgumentException("Malformed bridge channel URI"))
        }
        val baseUrl = URLDecoder.decode(parts[0], "UTF-8").trimEnd('/')
        val stremioType = URLDecoder.decode(parts[1], "UTF-8")
        val stremioId = URLDecoder.decode(parts[2], "UTF-8")
        val encodedType = URLEncoder.encode(stremioType, "UTF-8")
        val encodedId = URLEncoder.encode(stremioId, "UTF-8")
        val streamEndpoint = "$baseUrl/stream/$encodedType/$encodedId.json"

        runCatching {
            val req = Request.Builder()
                .url(streamEndpoint)
                .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    Log.w(TAG, "Bridge Live TV stream resolve HTTP ${res.code}: $streamEndpoint")
                    throw IllegalStateException("Channel stream HTTP ${res.code}")
                }
                val body = res.body?.string().orEmpty()
                if (!body.trimStart().startsWith("{")) {
                    throw IllegalStateException("Invalid stream response")
                }
                val streamsArr = JSONObject(body).optJSONArray("streams")
                    ?: throw IllegalStateException("No streams returned for channel")
                for (i in 0 until streamsArr.length()) {
                    val s = streamsArr.optJSONObject(i) ?: continue
                    val directUrl = s.optString("url")
                        .ifBlank { s.optString("externalUrl") }
                        .takeIf { it.startsWith("http", true) || it.startsWith("rtsp", true) || it.startsWith("rtmp", true) }
                        ?: continue
                    val rawTitle = s.optString("title").ifBlank { s.optString("name").ifBlank { "Live Stream" } }
                    val rawDesc = s.optString("description")
                    if (isPromoOrInvalidStream(rawTitle, rawDesc, directUrl)) {
                        Log.d(TAG, "Filtered promo/non-video live stream: $rawTitle")
                        continue
                    }
                    val label = rawTitle
                    val quality = s.optString("name").ifBlank { StreamFormat.detect(directUrl).badge }
                    val headers = parseStreamHeaders(s)
                    val (drmType, drmKey) = parseStreamDrm(s)
                    val cleanQuality = if (ClearKeyUtils.isClearKeyDrm(drmType, drmKey)) "DRM · ${quality.take(12)}" else quality.take(18)
                    return@runCatching StreamSource(
                        id = "live_${stremioId}_$i",
                        label = label.lineSequence().firstOrNull() ?: label,
                        url = directUrl,
                        quality = cleanQuality,
                        format = StreamFormat.detect(directUrl),
                        provider = "Bridge Live",
                        headers = headers,
                        drmLicenseType = drmType,
                        drmLicenseKey = drmKey
                    )
                }
                throw IllegalStateException("No playable stream URL in channel response")
            }
        }
    }

    /**
     * Fetch movie or web series metadata (title, poster, banner, description, year, rating,
     * seasons & full episode list) STRICTLY from AIOMetadata / non-CNCVerse metadata addons.
     *
     * Fallback: if direct ID lookup fails or returns no episodes for a series (e.g., a single
     * item coming from CNCVerse with a custom ID and no episodes), searches AIOMetadata by title
     * to match the show/movie and pull its proper metadata and Season & Episode list.
     */
    suspend fun fetchMetadataFromAio(
        addons: List<ExtensionEntity>,
        stremioType: String,
        stremioId: String?,
        titleHint: String,
        yearHint: String? = null,
        isSeries: Boolean = false
    ): ResolvedMetadata = withContext(Dispatchers.IO) {
        val targetType = if (isSeries || stremioType.equals("series", true)) "series" else "movie"

        // Strictly exclude CNCVerse Bridge from ALL metadata lookups!
        val metaAddons = addons.filter {
            it.isEnabled &&
                (it.typeName == ExtensionType.STREMIO_ADDON.name || it.typeName == ExtensionType.TORRENT_BRIDGE.name) &&
                it.endpointUrl.contains("manifest.json", true) &&
                !isCncVerseBridge("${it.id} ${it.name} ${it.endpointUrl}")
        }.sortedByDescending { if (isMetadataAddon(it)) 1 else 0 }

        val metaBases = metaAddons
            .map { it.endpointUrl.substringBefore("/manifest.json").trimEnd('/') }
            .filter { it.startsWith("http", true) }
            .distinct()

        var bestPartial = ResolvedMetadata()

        // 1) Direct ID lookup against AIOMetadata (if ID is present)
        val cleanId = stremioId?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanId != null) {
            val encodedType = URLEncoder.encode(targetType, "UTF-8")
            val encodedId = URLEncoder.encode(cleanId, "UTF-8")
            for (base in metaBases) {
                val parsed = fetchMetaObject(base, encodedType, encodedId, cleanId) ?: continue
                if (parsed.episodes.isNotEmpty() || (!isSeries && !parsed.description.isNullOrBlank())) {
                    Log.d(TAG, "AIOMetadata direct hit for $cleanId ($targetType) from $base: ${parsed.episodes.size} eps")
                    return@withContext parsed
                }
                if (bestPartial.description.isNullOrBlank() && !parsed.description.isNullOrBlank()) {
                    bestPartial = parsed
                }
            }
        }

        // 2) Fallback: Title-match against AIOMetadata search catalogs (handles CNCVerse single items w/o episodes!)
        val cleanQuery = cleanSearchQuery(titleHint)
        if (cleanQuery.isNotBlank()) {
            for (base in metaBases) {
                val match = searchBestCatalogMatch(
                    addonBaseUrl = base,
                    targetType = targetType,
                    queryTitle = cleanQuery,
                    yearHint = yearHint,
                    minScore = 380
                ) ?: continue

                val (matchedType, matchedId) = match
                val encodedType = URLEncoder.encode(matchedType, "UTF-8")
                val encodedId = URLEncoder.encode(matchedId, "UTF-8")
                val parsed = fetchMetaObject(base, encodedType, encodedId, matchedId)
                if (parsed != null) {
                    Log.d(
                        TAG,
                        "AIOMetadata title-match fallback '$cleanQuery' -> $matchedId ($matchedType) from $base: ${parsed.episodes.size} eps"
                    )
                    if (parsed.episodes.isNotEmpty() || !isSeries || !parsed.description.isNullOrBlank()) {
                        return@withContext parsed
                    }
                    if (bestPartial.matchedMetaId == null) {
                        bestPartial = parsed
                    }
                }
            }
        }

        bestPartial
    }

    private fun fetchMetaObject(
        base: String,
        encodedType: String,
        encodedId: String,
        rawId: String
    ): ResolvedMetadata? {
        val metaEndpoint = "$base/meta/$encodedType/$encodedId.json"
        return try {
            val req = Request.Builder()
                .url(metaEndpoint)
                .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    Log.w(TAG, "AIOMetadata HTTP ${res.code} from $metaEndpoint")
                    return@use null
                }
                val body = res.body?.string().orEmpty()
                if (!body.trimStart().startsWith("{")) return@use null
                val metaObj = JSONObject(body).optJSONObject("meta") ?: return@use null

                val title = metaObj.optString("name")
                    .ifBlank { metaObj.optString("title") }
                    .trim()
                    .takeIf { it.isNotBlank() }
                val desc = metaObj.optString("description")
                    .ifBlank { metaObj.optString("overview") }
                    .trim()
                    .takeIf { it.isNotBlank() }
                val poster = metaObj.optString("poster").takeIf { it.startsWith("http") }
                val backdrop = metaObj.optString("background")
                    .ifBlank { metaObj.optString("backdrop") }
                    .takeIf { it.startsWith("http") }
                    ?: poster
                val year = metaObj.optString("releaseInfo")
                    .ifBlank { metaObj.optString("year") }
                    .trim()
                    .takeIf { it.isNotBlank() }
                val rating = metaObj.optString("imdbRating").trim().takeIf { it.isNotBlank() }
                val metaType = metaObj.optString("type").trim().ifBlank { URLDecoder.decode(encodedType, "UTF-8") }

                val episodes = mutableListOf<EpisodeItem>()
                val videosArr = metaObj.optJSONArray("videos")
                if (videosArr != null) {
                    parseEpisodesFromJsonArray(videosArr, rawId, 1, episodes)
                }
                val flatEpisodesArr = metaObj.optJSONArray("episodes")
                if (flatEpisodesArr != null) {
                    parseEpisodesFromJsonArray(flatEpisodesArr, rawId, 1, episodes)
                }
                val seasonsArr = metaObj.optJSONArray("seasons")
                if (seasonsArr != null) {
                    for (sIdx in 0 until seasonsArr.length()) {
                        val seasonObj = seasonsArr.optJSONObject(sIdx) ?: continue
                        val seasonNum = seasonObj.optInt("season", seasonObj.optInt("number", sIdx + 1)).coerceAtLeast(1)
                        val nestedEps = seasonObj.optJSONArray("episodes")
                            ?: seasonObj.optJSONArray("videos")
                            ?: continue
                        parseEpisodesFromJsonArray(nestedEps, rawId, seasonNum, episodes)
                    }
                }

                val sortedEpisodes = episodes
                    .distinctBy { "${it.season}_${it.number}_${it.id}" }
                    .sortedWith(compareBy({ it.season }, { it.number }))

                ResolvedMetadata(
                    title = title,
                    description = desc,
                    posterUrl = poster,
                    backdropUrl = backdrop,
                    year = year,
                    rating = rating,
                    matchedMetaId = metaObj.optString("id").ifBlank { rawId },
                    matchedMetaType = metaType,
                    matchedMetaBaseUrl = base,
                    episodes = sortedEpisodes
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "AIOMetadata fetch failed for $metaEndpoint: ${e.message}", e)
            null
        }
    }

    private fun searchBestCatalogMatch(
        addonBaseUrl: String,
        targetType: String,
        queryTitle: String,
        yearHint: String? = null,
        minScore: Int = 380
    ): Pair<String, String>? {
        val searchCatalogs = getSearchCatalogsForAddon(addonBaseUrl, targetType)
        val encodedQuery = URLEncoder.encode(queryTitle, "UTF-8")
        var bestScore = 0
        var bestPair: Pair<String, String>? = null

        for ((catType, catId) in searchCatalogs.take(6)) {
            val encodedType = URLEncoder.encode(catType, "UTF-8")
            val encodedCatId = URLEncoder.encode(catId, "UTF-8")
            val searchUrl = "$addonBaseUrl/catalog/$encodedType/$encodedCatId/search=$encodedQuery.json"
            try {
                val req = Request.Builder()
                    .url(searchUrl)
                    .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use
                    val body = res.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use
                    val metas = JSONObject(body).optJSONArray("metas") ?: return@use
                    for (i in 0 until minOf(metas.length(), 20)) {
                        val m = metas.optJSONObject(i) ?: continue
                        val id = m.optString("id").trim().ifBlank { continue }
                        val candTitle = m.optString("name").ifBlank { m.optString("title") }.trim()
                        val candType = m.optString("type").trim().ifBlank { catType }
                        val candYear = m.optString("releaseInfo").ifBlank { m.optString("year") }
                        val score = scoreTitleMatch(queryTitle, candTitle, yearHint, candYear)
                        if (score > bestScore) {
                            bestScore = score
                            bestPair = candType to id
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Search catalog failed ($searchUrl): ${e.message}")
            }
            if (bestScore >= 980) break
        }

        return if (bestScore >= minScore) bestPair else null
    }

    suspend fun fetchSeriesMeta(
        addons: List<ExtensionEntity>,
        @Suppress("UNUSED_PARAMETER") preferredBaseUrl: String?,
        stremioType: String,
        stremioId: String,
        titleHint: String = "",
        yearHint: String? = null
    ): Pair<String?, List<EpisodeItem>> {
        val resolved = fetchMetadataFromAio(
            addons = addons,
            stremioType = stremioType,
            stremioId = stremioId,
            titleHint = titleHint,
            yearHint = yearHint,
            isSeries = true
        )
        return resolved.description to resolved.episodes
    }

    private fun parseEpisodesFromJsonArray(
        arr: JSONArray,
        stremioId: String,
        defaultSeason: Int,
        out: MutableList<EpisodeItem>
    ) {
        for (i in 0 until arr.length()) {
            val v = arr.optJSONObject(i) ?: continue
            val seasonNum = v.optInt("season", defaultSeason).coerceAtLeast(1)
            val epNum = v.optInt("episode", v.optInt("number", i + 1)).coerceAtLeast(1)
            val epId = v.optString("id").ifBlank { "$stremioId:$seasonNum:$epNum" }
            val epTitle = v.optString("title")
                .ifBlank { v.optString("name") }
                .ifBlank { "Episode $epNum" }
            val epOverview = v.optString("overview")
                .ifBlank { v.optString("description") }
                .trim()
            val released = v.optString("released")
                .substringBefore("T")
                .ifBlank { v.optString("firstAired").substringBefore("T") }
            val thumb = v.optString("thumbnail")
                .ifBlank { v.optString("poster") }
                .ifBlank { v.optString("still") }
                .takeIf { it.startsWith("http") }

            val inlineSources = mutableListOf<StreamSource>()
            val inlineUrl = v.optString("streamUrl").ifBlank { v.optString("url") }
            if ((inlineUrl.startsWith("http", true) || inlineUrl.startsWith("magnet:", true)) &&
                !isPromoOrInvalidStream(epTitle, epOverview, inlineUrl)
            ) {
                val (drmType, drmKey) = parseStreamDrm(v)
                inlineSources.add(
                    StreamSource(
                        id = "${epId}_inline",
                        label = epTitle,
                        url = inlineUrl,
                        quality = StreamFormat.detect(inlineUrl).badge,
                        format = StreamFormat.detect(inlineUrl),
                        provider = "Bridge",
                        headers = parseStreamHeaders(v),
                        drmLicenseType = drmType,
                        drmLicenseKey = drmKey
                    )
                )
            }
            val epStreamsArr = v.optJSONArray("streams")
            if (epStreamsArr != null) {
                for (j in 0 until epStreamsArr.length()) {
                    val sObj = epStreamsArr.optJSONObject(j) ?: continue
                    parseStreamJsonObject(sObj, "${epId}_s_$j", "Bridge")?.let {
                        inlineSources.add(it)
                    }
                }
            }

            out.add(
                EpisodeItem(
                    id = epId,
                    season = seasonNum,
                    number = epNum,
                    title = epTitle,
                    durationLabel = released.ifBlank { "S${seasonNum} · E${epNum}" },
                    synopsis = epOverview,
                    sources = inlineSources,
                    thumbnailUrl = thumb
                )
            )
        }
    }

    /**
     * Resolve playable stream URLs by querying CNCVerse Bridge FIRST (strictly for streams!),
     * including fallback title search against CNCVerse Bridge when AIOMetadata uses a different ID
     * (e.g., IMDb `tt...` vs CNCVerse internal ID). Falls back to other enabled addons if CNCVerse
     * returns no playable URLs.
     */
    suspend fun resolveStremioStreams(
        addons: List<ExtensionEntity>,
        stremioType: String,
        stremioId: String,
        preferredBaseUrl: String? = null,
        titleHint: String? = null,
        season: Int? = null,
        episode: Int? = null,
        yearHint: String? = null,
        fallbackIds: List<String> = emptyList()
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val results = mutableListOf<StreamSource>()

        val streamAddons = addons.filter {
            it.isEnabled &&
                (it.typeName == ExtensionType.STREMIO_ADDON.name || it.typeName == ExtensionType.TORRENT_BRIDGE.name) &&
                it.endpointUrl.contains("manifest.json", true)
        }

        val cncBases = streamAddons
            .filter { isCncVerseBridge("${it.id} ${it.name} ${it.endpointUrl}") }
            .map { it.endpointUrl.substringBefore("/manifest.json").trimEnd('/') to it.name }
            .distinctBy { it.first }

        val otherBases = buildList<Pair<String, String>> {
            streamAddons
                .filterNot { isCncVerseBridge("${it.id} ${it.name} ${it.endpointUrl}") }
                .forEach { addon ->
                    val base = addon.endpointUrl.substringBefore("/manifest.json").trimEnd('/')
                    if (base.startsWith("http", true) && none { it.first == base }) {
                        add(base to addon.name)
                    }
                }
            preferredBaseUrl?.trim()?.trimEnd('/')?.takeIf { it.startsWith("http", true) }?.let { base ->
                if (cncBases.none { it.first == base } && none { it.first == base }) {
                    add(base to "Addon")
                }
            }
        }

        val candidateIds = buildList {
            if (stremioId.isNotBlank()) add(stremioId.trim())
            fallbackIds.map { it.trim() }.filter { it.isNotEmpty() }.forEach {
                if (it !in this) add(it)
            }
        }

        // 1) Query CNCVerse Bridge strictly for playable stream URLs FIRST
        for ((base, providerName) in cncBases) {
            for (cid in candidateIds) {
                val streams = fetchStreamsFromEndpoint(base, providerName, stremioType, cid)
                if (streams.isNotEmpty()) {
                    results.addAll(streams)
                }
            }

            // If CNCVerse didn't match the AIOMetadata ID directly, match by title in CNCVerse's catalogs
            if (results.isEmpty() && !titleHint.isNullOrBlank()) {
                val cleanTitle = cleanSearchQuery(titleHint)
                val cncMatch = searchBestCatalogMatch(
                    addonBaseUrl = base,
                    targetType = stremioType,
                    queryTitle = cleanTitle,
                    yearHint = yearHint,
                    minScore = 420
                )
                if (cncMatch != null) {
                    val (matchedType, matchedCncId) = cncMatch
                    if (season != null && episode != null) {
                        val directEpId = "$matchedCncId:$season:$episode"
                        results.addAll(fetchStreamsFromEndpoint(base, providerName, matchedType, directEpId))
                        if (results.isEmpty()) {
                            // Try CNCVerse /meta strictly to look up the internal episode ID for streaming
                            val cncMeta = fetchMetaObject(
                                base = base,
                                encodedType = URLEncoder.encode(matchedType, "UTF-8"),
                                encodedId = URLEncoder.encode(matchedCncId, "UTF-8"),
                                rawId = matchedCncId
                            )
                            val matchingEp = cncMeta?.episodes?.firstOrNull {
                                it.season == season && it.number == episode
                            }
                            if (matchingEp != null) {
                                if (matchingEp.sources.isNotEmpty()) {
                                    results.addAll(matchingEp.sources.map { it.copy(provider = providerName) })
                                } else {
                                    results.addAll(fetchStreamsFromEndpoint(base, providerName, matchedType, matchingEp.id))
                                }
                            }
                        }
                    } else {
                        results.addAll(fetchStreamsFromEndpoint(base, providerName, matchedType, matchedCncId))
                    }
                    Log.d(TAG, "CNCVerse title-matched stream search '$cleanTitle' -> $matchedCncId: ${results.size} stream(s)")
                }
            }
        }

        // 2) Secondary fallback: query other enabled stream addons if CNCVerse returned nothing
        if (results.isEmpty()) {
            for ((base, providerName) in otherBases) {
                for (cid in candidateIds) {
                    val streams = fetchStreamsFromEndpoint(base, providerName, stremioType, cid)
                    if (streams.isNotEmpty()) {
                        results.addAll(streams)
                    }
                }
            }
        }

        results.distinctBy { it.url }
    }

    private fun fetchStreamsFromEndpoint(
        base: String,
        providerName: String,
        stremioType: String,
        stremioId: String
    ): List<StreamSource> {
        val out = mutableListOf<StreamSource>()
        val encodedType = URLEncoder.encode(stremioType, "UTF-8")
        val encodedId = URLEncoder.encode(stremioId, "UTF-8")
        val streamEndpoint = "$base/stream/$encodedType/$encodedId.json"
        try {
            val req = Request.Builder()
                .url(streamEndpoint)
                .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    Log.w(TAG, "Stream resolve HTTP ${res.code} from $providerName: $streamEndpoint")
                    return@use
                }
                val body = res.body?.string().orEmpty()
                if (!body.trimStart().startsWith("{")) return@use
                val streamsArr = JSONObject(body).optJSONArray("streams") ?: return@use
                for (i in 0 until minOf(streamsArr.length(), 25)) {
                    val s = streamsArr.optJSONObject(i) ?: continue
                    parseStreamJsonObject(s, "${providerName.hashCode()}_${stremioId.hashCode()}_s_$i", providerName)?.let {
                        out.add(it)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Stream resolve error from $providerName ($streamEndpoint): ${e.message}", e)
        }
        return out
    }

    private fun parseStreamJsonObject(
        s: JSONObject,
        id: String,
        providerName: String
    ): StreamSource? {
        val directUrl = s.optString("url")
            .ifBlank { s.optString("externalUrl") }
            .takeIf { it.startsWith("http", true) || it.startsWith("rtsp", true) || it.startsWith("rtmp", true) }
        val infoHash = s.optString("infoHash").takeIf { it.isNotBlank() }
        val finalUrl = directUrl ?: infoHash?.let { "magnet:?xt=urn:btih:$it" } ?: return null
        val rawTitle = s.optString("title")
        val rawName = s.optString("name")
        val rawDesc = s.optString("description")
        val title = rawTitle.ifBlank { rawName.ifBlank { "Stream" } }
        if (isPromoOrInvalidStream("$rawName $rawTitle", rawDesc, finalUrl)) {
            Log.d(TAG, "Filtered promo/non-video stream source from $providerName: $title")
            return null
        }
        val quality = rawName.ifBlank { StreamFormat.detect(finalUrl).badge }
        val headers = parseStreamHeaders(s)
        val (drmType, drmKey) = parseStreamDrm(s)
        val qualityBadge = if (ClearKeyUtils.isClearKeyDrm(drmType, drmKey)) "DRM · ${quality.take(12)}" else quality.take(18)
        return StreamSource(
            id = id,
            label = title.lineSequence().firstOrNull() ?: title,
            url = finalUrl,
            quality = qualityBadge,
            format = StreamFormat.detect(finalUrl),
            provider = providerName,
            headers = headers,
            drmLicenseType = drmType,
            drmLicenseKey = drmKey
        )
    }

    private fun parseStreamHeaders(obj: JSONObject): Map<String, String> {
        val map = linkedMapOf<String, String>()
        // Standard Stremio behaviorHints.proxyHeaders.request
        obj.optJSONObject("behaviorHints")
            ?.optJSONObject("proxyHeaders")
            ?.optJSONObject("request")
            ?.let { copyJsonObjectStrings(it, map) }
        // Direct headers object
        obj.optJSONObject("headers")?.let { copyJsonObjectStrings(it, map) }
        obj.optString("userAgent").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("User-Agent", it) }
        obj.optString("user-agent").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("User-Agent", it) }
        obj.optString("referer").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Referer", it) }
        obj.optString("referrer").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Referer", it) }
        obj.optString("origin").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Origin", it) }
        obj.optString("cookie").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Cookie", it) }
        obj.optString("authorization").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Authorization", it) }
        return StreamHeaderUtils.sanitizeHeaders(map)
    }

    private fun parseStreamDrm(obj: JSONObject): Pair<String?, String?> {
        val drmObj = obj.optJSONObject("drm")
        var licenseType = drmObj?.optString("licenseType")
            ?.ifBlank { drmObj.optString("type") }
            ?.ifBlank { null }
            ?: obj.optString("licenseType").ifBlank { obj.optString("license_type") }.ifBlank { null }

        var licenseKey = drmObj?.optString("licenseKey")
            ?.ifBlank { drmObj.optString("license_key") }
            ?.ifBlank { null }
            ?: obj.optString("licenseKey").ifBlank { obj.optString("license_key") }.ifBlank { null }

        // Support keyId + key fields (common in JioTV+ APIs)
        if (licenseKey.isNullOrBlank()) {
            val kid = drmObj?.optString("keyId")?.ifBlank { drmObj.optString("kid") }
                ?.takeIf { it.isNotBlank() }
                ?: obj.optString("keyId").ifBlank { obj.optString("kid") }.takeIf { it.isNotBlank() }
            val key = drmObj?.optString("key")?.takeIf { it.isNotBlank() }
                ?: obj.optString("key").takeIf { it.isNotBlank() }
            if (kid != null && key != null) {
                licenseType = licenseType ?: "clearkey"
                licenseKey = "$kid:$key"
            }
        }

        // Support clearKeys JSON map {"kid":"key"}
        if (licenseKey.isNullOrBlank()) {
            val clearKeysObj = drmObj?.optJSONObject("clearKeys") ?: obj.optJSONObject("clearKeys")
            if (clearKeysObj != null && clearKeysObj.length() > 0) {
                val pairs = mutableListOf<String>()
                val keys = clearKeysObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = clearKeysObj.optString(k)
                    if (k.isNotBlank() && v.isNotBlank()) pairs.add("$k:$v")
                }
                if (pairs.isNotEmpty()) {
                    licenseType = "clearkey"
                    licenseKey = pairs.joinToString(",")
                }
            }
        }

        return licenseType?.lowercase()?.let { if (it.contains("clearkey")) "clearkey" else licenseType } to licenseKey
    }

    private fun copyJsonObjectStrings(src: JSONObject, dst: MutableMap<String, String>) {
        val keys = src.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = src.optString(k)
            if (k.isNotBlank() && v.isNotBlank()) {
                dst[k] = v
            }
        }
    }

    suspend fun searchAcrossAllAddons(
        addons: List<ExtensionEntity>,
        query: String
    ): GlobalSearchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return@withContext GlobalSearchResult()

        val searchableAddons = addons.filter {
            it.isEnabled &&
                it.typeName == ExtensionType.STREMIO_ADDON.name &&
                it.endpointUrl.contains("manifest.json", ignoreCase = true)
        }
        if (searchableAddons.isEmpty()) return@withContext GlobalSearchResult()

        val encodedQuery = URLEncoder.encode(cleanQuery, "UTF-8")
        val perAddonResults = coroutineScope {
            searchableAddons.map { addon ->
                async {
                    val base = addon.endpointUrl.substringBefore("/manifest.json").trimEnd('/')
                    val isCnc = isCncVerseBridge("${addon.id} ${addon.name} ${addon.endpointUrl}")
                    val res = withTimeoutOrNull(5_500L) {
                        val found = mutableListOf<CustomMediaEntity>()
                        var anyRequestOk = false
                        val movieCats = getSearchCatalogsForAddon(base, "movie").take(3)
                        val seriesCats = if (isCnc) emptyList() else getSearchCatalogsForAddon(base, "series").take(3)
                        val cats = (movieCats + seriesCats).distinctBy { "${it.first}:${it.second}" }
                        for ((catType, catId) in cats) {
                            val encType = URLEncoder.encode(catType, "UTF-8")
                            val encId = URLEncoder.encode(catId, "UTF-8")
                            val url = "$base/catalog/$encType/$encId/search=$encodedQuery.json"
                            runCatching {
                                val req = Request.Builder()
                                    .url(url)
                                    .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                                    .build()
                                client.newCall(req).execute().use { resp ->
                                    if (!resp.isSuccessful) return@use
                                    anyRequestOk = true
                                    val body = resp.body?.string().orEmpty()
                                    if (!body.trimStart().startsWith("{")) return@use
                                    val metas = JSONObject(body).optJSONArray("metas") ?: return@use
                                    val parsed = parseMetaArray(
                                        metas = metas,
                                        providerName = addon.name,
                                        catalogName = addon.name,
                                        addonBaseUrl = base,
                                        defaultType = catType,
                                        maxItems = 25
                                    )
                                    val filtered = if (isSeriesType(catType)) {
                                        parsed.filterNot { isDailySerialEntity(it) }
                                    } else {
                                        parsed
                                    }
                                    found.addAll(filtered)
                                }
                            }
                        }
                        if (!anyRequestOk && cats.isNotEmpty()) null else found
                    }
                    res
                }
            }.awaitAll()
        }

        val failedCount = perAddonResults.count { it == null }
        val merged = mutableListOf<CustomMediaEntity>()
        val seenIds = mutableSetOf<String>()
        val seenTitleYear = mutableSetOf<String>()

        perAddonResults.filterNotNull().flatten().forEach { item ->
            val stIdKey = item.stremioId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val normTitle = normalizeMatchTitle(item.title)
            val yearDigits = Regex("\\b(19|20)\\d{2}\\b").find(item.year).let { it?.value.orEmpty() }
            val titleKey = "$normTitle|$yearDigits|${item.mediaTypeName.lowercase()}"
            if ((stIdKey == null || seenIds.add(stIdKey)) && seenTitleYear.add(titleKey)) {
                merged.add(item)
            }
        }

        val ranked = merged.sortedByDescending {
            scoreTitleMatch(cleanQuery, it.title, candidateYear = it.year)
        }
        GlobalSearchResult(
            items = ranked,
            failedSourceCount = failedCount,
            searchedSourceCount = searchableAddons.size
        )
    }

    private fun isSeriesType(raw: String): Boolean {
        val l = raw.trim().lowercase()
        return l == "series" || l == "tv" || l == "show" || l == "shows" || l == "anime"
    }

    private fun isSeriesCatalog(catType: String, catId: String, catName: String): Boolean {
        if (isLiveTvCatalog(catType, catId, catName)) return false
        if (isSeriesType(catType)) return true
        val combined = "$catId $catName".lowercase()
        return combined.contains("series") || combined.contains("web series") || combined.contains("tv show")
    }

    private fun isDailySerialEntity(entity: CustomMediaEntity): Boolean {
        val combined = "${entity.title} ${entity.subtitle} ${entity.catalogName} ${entity.description}"
        val catLower = entity.catalogName.lowercase()
        if (catLower.contains("serial") || catLower.contains("daily soap")) return true
        return Regex(
            """\b(serial|daily\s*soap|episode\s*\d{3,}|ep\s*\d{3,}|mega\s*serial|promo|full\s*episode)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(combined)
    }

    suspend fun pingBridge(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = baseUrl.trim().trimEnd('/')
        if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalArgumentException("Bridge URL must start with http:// or https://"))
        }
        runCatching {
            val req = Request.Builder()
                .url("$clean/echo")
                .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                .build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    "Connected (${res.body?.string()?.take(40)?.ifBlank { "OK" }})"
                } else {
                    "Responded HTTP ${res.code}"
                }
            }
        }
    }
}
