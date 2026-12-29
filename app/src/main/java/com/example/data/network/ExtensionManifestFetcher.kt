package com.example.data.network

import android.util.Log
import com.example.data.local.CustomMediaEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.ClearKeyUtils
import com.example.data.model.EpisodeItem
import com.example.data.model.ExtensionType
import com.example.data.model.MediaType
import com.example.data.model.RegionalPriority
import com.example.data.model.StreamFormat
import com.example.data.model.StreamHeaderUtils
import com.example.data.model.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder

data class ExtensionSyncResult(
    val extension: ExtensionEntity,
    val liveChannels: List<LiveChannelEntity> = emptyList(),
    val catalogItems: List<CustomMediaEntity> = emptyList(),
    val message: String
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
    }

    private val client get() = NetStarHttpClient.sharedClient

    suspend fun fetchAndParse(
        rawUrl: String,
        preferredType: ExtensionType,
        customName: String? = null,
        catalogName: String? = null,
        favoriteChannelIds: Set<String> = emptySet(),
        existingExtensionId: String? = null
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
                            if (liveFromBridge.isNotEmpty()) append(" · ${liveFromBridge.size} Live → Others")
                        }
                        val ext = ExtensionEntity(
                            id = resolvedId,
                            name = bridgeName,
                            catalogName = catalogName?.takeIf { it.isNotBlank() } ?: "Bridge",
                            version = "HTTP",
                            typeName = ExtensionType.TORRENT_BRIDGE.name,
                            endpointUrl = bridgeBase,
                            description = "Bridge supports MP4/MKV/AVI/MOV/Torrent & Live TV → Others",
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
                            routeLiveToOthers = preferredType != ExtensionType.M3U_PLAYLIST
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
        routeLiveToOthers: Boolean = true
    ): ExtensionSyncResult {
        val json = JSONObject(jsonText)
        val name = customName?.takeIf { it.isNotBlank() }
            ?: json.optString("name").takeIf { it.isNotBlank() }
            ?: json.optString("id").takeIf { it.isNotBlank() }
            ?: "Custom Extension"
        val version = json.optString("version", "1.0.0").ifBlank { "1.0.0" }
        val desc = json.optString("description", "Custom media extension manifest").ifBlank { "Custom media extension" }
        val addonBaseUrl = url.substringBefore("/manifest.json").trimEnd('/')

        val catalogItems = mutableListOf<CustomMediaEntity>()
        val bridgeLiveChannels = mutableListOf<LiveChannelEntity>()

        // 0) Extract any live TV channels declared inside bridge JSON payloads -> Live TV "Others"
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

        // 1) Parse inline metas/items/streams/torrents if present
        val inlineMetas = json.optJSONArray("metas")
            ?: json.optJSONArray("items")
            ?: json.optJSONArray("streams")
            ?: json.optJSONArray("torrents")
        if (inlineMetas != null) {
            val inlineCatalog = overrideCatalogName?.takeIf { it.isNotBlank() } ?: name
            catalogItems.addAll(parseMetaArray(inlineMetas, name, inlineCatalog, addonBaseUrl, "movie"))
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

                val finalCatalogName = when {
                    isLiveCatalog && routeLiveToOthers -> "Others"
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
                            val parsedMedia = parseMetaArray(
                                metas = metas,
                                providerName = name,
                                catalogName = finalCatalogName,
                                addonBaseUrl = addonBaseUrl,
                                defaultType = catType
                            )
                            catalogItems.addAll(parsedMedia)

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
                fetchedCatalogCount > 0 -> append("Synced $totalItems titles from $fetchedCatalogCount catalog(s)")
                resolvedType == ExtensionType.CLOUDSTREAM_REPO -> append("Metadata only (.cs3 runtime execution disabled)")
                else -> append("Manifest verified (${resolvedType.label})")
            }
            if (distinctLive.isNotEmpty()) {
                append(" · ${distinctLive.size} Live → Others")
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
            description = desc,
            isEnabled = true,
            itemCount = (totalItems + distinctLive.size).coerceAtLeast(json.optJSONArray("catalogs")?.length() ?: 0),
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = statusMsg
        )
        return ExtensionSyncResult(
            extension = ext,
            liveChannels = distinctLive,
            catalogItems = sortedMedia,
            message = "Loaded $name ($totalItems titles${if (distinctLive.isNotEmpty()) ", ${distinctLive.size} live → Others" else ""}${if (failedCatalogCount > 0) ", $failedCatalogCount failed" else ""})"
        )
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

            val resolvedBucket = M3uParser.resolveChannelCatalog(
                rawGroup = rawGroup,
                sourceCatalogName = resolvedSourceCatalog,
                addonOrPlaylistName = resolvedAddonName
            )
            val displayCategory = rawGroup
                ?: resolvedSourceCatalog
                ?: resolvedAddonName
                ?: "Others"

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
        defaultType: String
    ): List<CustomMediaEntity> {
        val result = mutableListOf<CustomMediaEntity>()
        val limit = minOf(metas.length(), 150)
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
            val year = obj.optString("releaseInfo").ifBlank { obj.optString("year") }
            val rating = obj.optString("imdbRating")

            // IMPORTANT: Keep description BLANK if missing so Smart Click Behavior can direct-play items like Castle TV!
            val desc = obj.optString("description").trim()
                .ifBlank { obj.optString("overview").trim() }
                .ifBlank { obj.optString("plot").trim() }

            // Preserve & index regional language tags (TA/Tamil, ML/Malayalam) in subtitle so they are never lost
            val rawGenres = obj.optJSONArray("genres")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }.joinToString(" ")
            }.orEmpty()
            val rawLang = obj.optString("language") + " " + obj.optString("lang")
            val regionalTags = RegionalPriority.detectTags(title, desc, catalogName, rawGenres, rawLang)
            val subtitleText = buildString {
                if (regionalTags.isNotEmpty()) {
                    append(regionalTags.first())
                    append(" · ")
                }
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
            description = "Loaded ${items.size} items${if (liveChannels.isNotEmpty()) ", ${liveChannels.size} live → Others" else ""} from JSON feed",
            isEnabled = true,
            itemCount = items.size + liveChannels.size,
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = "${items.size} items loaded"
        )
        return ExtensionSyncResult(
            extension = ext,
            liveChannels = liveChannels,
            catalogItems = items,
            message = "Loaded ${items.size} feed items${if (liveChannels.isNotEmpty()) " & ${liveChannels.size} live → Others" else ""}"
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
                    val label = s.optString("title").ifBlank { s.optString("name").ifBlank { "Live Stream" } }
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
     * Fetch full web series metadata & episode list from /meta/{type}/{id}.json.
     * Queries the item's originating addon (e.g., CNCVerse) first, then enabled metadata addons (e.g., AIOMetadata).
     */
    suspend fun fetchSeriesMeta(
        addons: List<ExtensionEntity>,
        preferredBaseUrl: String?,
        stremioType: String,
        stremioId: String
    ): Pair<String?, List<EpisodeItem>> = withContext(Dispatchers.IO) {
        val candidateBases = buildList {
            preferredBaseUrl?.trim()?.trimEnd('/')?.takeIf { it.startsWith("http", true) }?.let { add(it) }
            addons.filter {
                it.isEnabled &&
                    (it.typeName == ExtensionType.STREMIO_ADDON.name || it.typeName == ExtensionType.TORRENT_BRIDGE.name) &&
                    it.endpointUrl.contains("manifest.json", true)
            }.forEach { addon ->
                val base = addon.endpointUrl.substringBefore("/manifest.json").trimEnd('/')
                if (base.startsWith("http", true) && base !in this) add(base)
            }
        }

        val encodedType = URLEncoder.encode(stremioType, "UTF-8")
        val encodedId = URLEncoder.encode(stremioId, "UTF-8")
        var fallbackDescription: String? = null

        for (base in candidateBases) {
            val metaEndpoint = "$base/meta/$encodedType/$encodedId.json"
            try {
                val req = Request.Builder()
                    .url(metaEndpoint)
                    .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        Log.w(TAG, "Meta HTTP ${res.code} from $metaEndpoint")
                        return@use
                    }
                    val body = res.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use
                    val metaObj = JSONObject(body).optJSONObject("meta") ?: return@use
                    val desc = metaObj.optString("description")
                        .ifBlank { metaObj.optString("overview") }
                        .trim()
                        .takeIf { it.isNotBlank() }
                    if (fallbackDescription == null && desc != null) fallbackDescription = desc

                    val videosArr = metaObj.optJSONArray("videos") ?: return@use
                    val episodes = mutableListOf<EpisodeItem>()
                    for (i in 0 until videosArr.length()) {
                        val v = videosArr.optJSONObject(i) ?: continue
                        val epId = v.optString("id").ifBlank { "$stremioId:${v.optInt("season", 1)}:${v.optInt("episode", i + 1)}" }
                        val seasonNum = v.optInt("season", 1).coerceAtLeast(1)
                        val epNum = v.optInt("episode", v.optInt("number", i + 1)).coerceAtLeast(1)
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
                            .takeIf { it.startsWith("http") }

                        val inlineSources = mutableListOf<StreamSource>()
                        val inlineUrl = v.optString("streamUrl").ifBlank { v.optString("url") }
                        if (inlineUrl.startsWith("http", true) || inlineUrl.startsWith("magnet:", true)) {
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

                        episodes.add(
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
                    if (episodes.isNotEmpty()) {
                        val sorted = episodes.sortedWith(compareBy({ it.season }, { it.number }))
                        Log.d(TAG, "Loaded ${sorted.size} episodes for $stremioId from $base")
                        return@withContext (desc ?: fallbackDescription) to sorted
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Series meta fetch failed for $metaEndpoint: ${e.message}", e)
            }
        }
        fallbackDescription to emptyList()
    }

    suspend fun resolveStremioStreams(
        addons: List<ExtensionEntity>,
        stremioType: String,
        stremioId: String,
        preferredBaseUrl: String? = null
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val results = mutableListOf<StreamSource>()
        val encodedType = URLEncoder.encode(stremioType, "UTF-8")
        val encodedId = URLEncoder.encode(stremioId, "UTF-8")

        val endpoints = buildList {
            preferredBaseUrl?.trim()?.trimEnd('/')?.takeIf { it.startsWith("http", true) }?.let {
                add(it to "Bridge")
            }
            addons.filter {
                it.isEnabled &&
                    (it.typeName == ExtensionType.STREMIO_ADDON.name || it.typeName == ExtensionType.TORRENT_BRIDGE.name) &&
                    it.endpointUrl.contains("manifest.json", true)
            }.forEach { addon ->
                val base = addon.endpointUrl.substringBefore("/manifest.json").trimEnd('/')
                if (none { it.first == base }) add(base to addon.name)
            }
        }

        endpoints.forEach { (base, providerName) ->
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
                        parseStreamJsonObject(s, "${providerName.hashCode()}_s_$i", providerName)?.let {
                            results.add(it)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Stream resolve error from $providerName: ${e.message}", e)
            }
        }
        results.distinctBy { it.url }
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
        val title = s.optString("title").ifBlank { s.optString("name").ifBlank { "Stream" } }
        val quality = s.optString("name").ifBlank { StreamFormat.detect(finalUrl).badge }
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
        obj.optString("referer").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Referer", it) }
        obj.optString("referrer").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Referer", it) }
        obj.optString("cookie").takeIf { it.isNotBlank() }?.let { map.putIfAbsent("Cookie", it) }
        return map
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
