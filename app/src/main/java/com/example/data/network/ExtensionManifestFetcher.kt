package com.example.data.network

import android.util.Log
import com.example.data.local.CustomMediaEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.ExtensionType
import com.example.data.model.MediaType
import com.example.data.model.RegionalPriority
import com.example.data.model.StreamFormat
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
                                        catalogName = "Others",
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
                    onlyLiveEntries = false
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
                        onlyLiveEntries = true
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
                                onlyLiveEntries = false
                            )
                            bridgeLiveChannels.addAll(liveParsed)
                            Log.d(
                                TAG,
                                "Catalog '$catNameRaw' (type=$catType, id=$catId) routed ${liveParsed.size} Live TV channels → Others"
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
                                    sourceName = name,
                                    addonBaseUrl = addonBaseUrl,
                                    defaultType = catType,
                                    favoriteChannelIds = favoriteChannelIds,
                                    onlyLiveEntries = true
                                )
                                if (nestedLive.isNotEmpty()) {
                                    bridgeLiveChannels.addAll(nestedLive)
                                    Log.d(TAG, "Extracted ${nestedLive.size} nested Live TV channels from '$catNameRaw' → Others")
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
        onlyLiveEntries: Boolean = false
    ): List<LiveChannelEntity> {
        val out = mutableListOf<LiveChannelEntity>()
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
            val stableKey = "$sourceName|others|$chName|${stremioId ?: finalStreamUrl}"
            val stableId = "ch_${stableKey.hashCode().toUInt().toString(16)}"

            val qualityLabel = if (isResolveMarker(finalStreamUrl)) "LIVE"
            else StreamFormat.detect(finalStreamUrl).badge

            out.add(
                LiveChannelEntity(
                    id = stableId,
                    name = chName,
                    category = obj.optString("category").ifBlank {
                        if (sourceName.contains("·")) sourceName.substringAfter("·").trim() else "Bridge"
                    },
                    catalogName = "Others",
                    streamUrl = finalStreamUrl,
                    logoUrl = logo,
                    quality = qualityLabel,
                    country = obj.optString("country").ifBlank { "BRIDGE" }.uppercase(),
                    sourcePlaylist = sourceName,
                    isFavorite = favoriteChannelIds.contains(stableId)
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
                    return@runCatching StreamSource(
                        id = "live_${stremioId}_$i",
                        label = label.lineSequence().firstOrNull() ?: label,
                        url = directUrl,
                        quality = quality.take(18),
                        format = StreamFormat.detect(directUrl),
                        provider = "Bridge Live"
                    )
                }
                throw IllegalStateException("No playable stream URL in channel response")
            }
        }
    }

    suspend fun resolveStremioStreams(
        addons: List<ExtensionEntity>,
        stremioType: String,
        stremioId: String
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val results = mutableListOf<StreamSource>()
        val encodedType = URLEncoder.encode(stremioType, "UTF-8")
        val encodedId = URLEncoder.encode(stremioId, "UTF-8")

        addons.filter {
            it.isEnabled &&
                (it.typeName == ExtensionType.STREMIO_ADDON.name || it.typeName == ExtensionType.TORRENT_BRIDGE.name) &&
                it.endpointUrl.contains("manifest.json", true)
        }.forEach { addon ->
            val base = addon.endpointUrl.substringBefore("/manifest.json").trimEnd('/')
            val streamEndpoint = "$base/stream/$encodedType/$encodedId.json"
            try {
                val req = Request.Builder()
                    .url(streamEndpoint)
                    .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        Log.w(TAG, "Stream resolve HTTP ${res.code} from ${addon.name}: $streamEndpoint")
                        return@use
                    }
                    val body = res.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use
                    val streamsArr = JSONObject(body).optJSONArray("streams") ?: return@use
                    for (i in 0 until minOf(streamsArr.length(), 20)) {
                        val s = streamsArr.optJSONObject(i) ?: continue
                        val directUrl = s.optString("url")
                            .ifBlank { s.optString("externalUrl") }
                            .takeIf { it.startsWith("http", true) || it.startsWith("rtsp", true) || it.startsWith("rtmp", true) }
                        val infoHash = s.optString("infoHash").takeIf { it.isNotBlank() }
                        val finalUrl = directUrl ?: infoHash?.let { "magnet:?xt=urn:btih:$it" } ?: continue
                        val title = s.optString("title").ifBlank { s.optString("name").ifBlank { "Stream ${i + 1}" } }
                        val quality = s.optString("name").ifBlank { StreamFormat.detect(finalUrl).badge }
                        results.add(
                            StreamSource(
                                id = "${addon.id}_s_$i",
                                label = title.lineSequence().firstOrNull() ?: title,
                                url = finalUrl,
                                quality = quality.take(18),
                                format = StreamFormat.detect(finalUrl),
                                provider = addon.name
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Stream resolve error from ${addon.name}: ${e.message}", e)
            }
        }
        results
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
