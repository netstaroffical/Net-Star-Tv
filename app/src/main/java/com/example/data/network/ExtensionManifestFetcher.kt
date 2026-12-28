package com.example.data.network

import com.example.data.local.CustomMediaEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.ExtensionType
import com.example.data.model.MediaType
import com.example.data.model.StreamFormat
import com.example.data.model.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ExtensionSyncResult(
    val extension: ExtensionEntity,
    val liveChannels: List<LiveChannelEntity> = emptyList(),
    val catalogItems: List<CustomMediaEntity> = emptyList(),
    val message: String
)

class ExtensionManifestFetcher {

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
                .header("User-Agent", "NetStar/1.0 (Android; TV)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: ${response.message}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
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
                            catalogItems = mediaFromBridge,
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
                extractLiveChannelsFromJson(liveArr, name, favoriteChannelIds)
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
                    extractLiveChannelsFromJson(inlineMetas, name, favoriteChannelIds, onlyLiveEntries = true)
                )
            }
        }

        // 2) Auto-fetch live Movie & Series catalogs defined in Stremio manifest.json
        val catalogsArr = json.optJSONArray("catalogs")
        var fetchedCatalogCount = 0
        if (catalogsArr != null && url.contains("manifest.json", ignoreCase = true)) {
            val catalogSpecs = mutableListOf<Triple<String, String, String>>()
            for (i in 0 until catalogsArr.length()) {
                val catObj = catalogsArr.optJSONObject(i) ?: continue
                val catType = catObj.optString("type").ifBlank { "movie" }
                val catId = catObj.optString("id").ifBlank { continue }
                val rawName = catObj.optString("name")
                    .ifBlank { "${catType.replaceFirstChar { it.uppercase() }}" }
                catalogSpecs.add(Triple(catType, catId, rawName))
            }
            // Prioritize movie & series catalogs so Home is always full of Movies & Series!
            val prioritized = (
                catalogSpecs.filter { it.first.equals("movie", true) }.take(2) +
                    catalogSpecs.filter { it.first.equals("series", true) }.take(2) +
                    catalogSpecs.filter { !it.first.equals("movie", true) && !it.first.equals("series", true) }.take(2)
                ).distinct().take(6)

            for ((catType, catId, catNameRaw) in prioritized) {
                val typeLabel = when {
                    catType.equals("movie", true) -> "Movies"
                    catType.equals("series", true) -> "Series"
                    catType.equals("tv", true) -> "Others"
                    else -> catNameRaw
                }
                val finalCatalogName = when {
                    catType.equals("tv", true) && routeLiveToOthers -> "Others"
                    !overrideCatalogName.isNullOrBlank() && overrideCatalogName != "Movies & Series" -> overrideCatalogName
                    catNameRaw.contains("movie", true) || catNameRaw.contains("series", true) -> catNameRaw
                    else -> "$catNameRaw $typeLabel"
                }
                val encodedType = URLEncoder.encode(catType, "UTF-8")
                val encodedId = URLEncoder.encode(catId, "UTF-8")
                val catalogUrl = "$addonBaseUrl/catalog/$encodedType/$encodedId.json"

                runCatching {
                    val catReq = Request.Builder()
                        .url(catalogUrl)
                        .header("User-Agent", "NetStar/1.0 (Android; TV)")
                        .build()
                    client.newCall(catReq).execute().use { catRes ->
                        if (catRes.isSuccessful) {
                            val catBody = catRes.body?.string().orEmpty()
                            if (catBody.trimStart().startsWith("{")) {
                                val catJson = JSONObject(catBody)
                                val metas = catJson.optJSONArray("metas")
                                if (metas != null) {
                                    if (catType.equals("tv", true) && routeLiveToOthers) {
                                        bridgeLiveChannels.addAll(
                                            extractLiveChannelsFromJson(metas, name, favoriteChannelIds, onlyLiveEntries = false)
                                        )
                                    } else {
                                        catalogItems.addAll(
                                            parseMetaArray(metas, name, finalCatalogName, addonBaseUrl, catType)
                                        )
                                    }
                                    fetchedCatalogCount++
                                }
                            }
                        }
                    }
                }
            }
        }

        val resolvedType = when {
            preferredType == ExtensionType.TORRENT_BRIDGE -> ExtensionType.TORRENT_BRIDGE
            json.has("pluginLists") || json.has("manifestVersion") -> ExtensionType.CLOUDSTREAM_REPO
            json.has("catalogs") || json.has("resources") -> ExtensionType.STREMIO_ADDON
            else -> preferredType
        }

        val totalItems = catalogItems.size
        val statusMsg = buildString {
            when {
                fetchedCatalogCount > 0 -> append("Synced $totalItems titles from $fetchedCatalogCount catalog(s)")
                resolvedType == ExtensionType.CLOUDSTREAM_REPO -> append("Metadata only (.cs3 runtime execution disabled)")
                else -> append("Manifest verified (${resolvedType.label})")
            }
            if (bridgeLiveChannels.isNotEmpty()) {
                append(" · ${bridgeLiveChannels.size} Live → Others")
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
            itemCount = (totalItems + bridgeLiveChannels.size).coerceAtLeast(json.optJSONArray("catalogs")?.length() ?: 0),
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = statusMsg
        )
        return ExtensionSyncResult(
            extension = ext,
            liveChannels = bridgeLiveChannels.distinctBy { it.id },
            catalogItems = catalogItems.distinctBy { it.id },
            message = "Loaded $name ($totalItems titles${if (bridgeLiveChannels.isNotEmpty()) ", ${bridgeLiveChannels.size} live → Others" else ""})"
        )
    }

    private fun extractLiveChannelsFromJson(
        array: JSONArray,
        sourceName: String,
        favoriteChannelIds: Set<String>,
        onlyLiveEntries: Boolean = false
    ): List<LiveChannelEntity> {
        val out = mutableListOf<LiveChannelEntity>()
        for (i in 0 until minOf(array.length(), 200)) {
            val obj = array.optJSONObject(i) ?: continue
            val type = obj.optString("type").lowercase()
            val streamUrl = obj.optString("streamUrl")
                .ifBlank { obj.optString("url") }
                .ifBlank { obj.optString("link") }
                .trim()
            if (!streamUrl.startsWith("http://", true) &&
                !streamUrl.startsWith("https://", true) &&
                !streamUrl.startsWith("rtsp://", true) &&
                !streamUrl.startsWith("rtmp://", true)
            ) continue
            val looksLive = type == "tv" || type == "live" || type == "channel" ||
                obj.optBoolean("isLive", false) ||
                streamUrl.contains(".m3u8", true) ||
                streamUrl.startsWith("rtsp://", true) ||
                streamUrl.startsWith("rtmp://", true)
            if (onlyLiveEntries && !looksLive) continue

            val chName = obj.optString("name")
                .ifBlank { obj.optString("title") }
                .ifBlank { "Bridge Live ${i + 1}" }
            val logo = obj.optString("logo")
                .ifBlank { obj.optString("poster") }
                .takeIf { it.startsWith("http") }
            val stableKey = "$sourceName|others|$chName|$streamUrl"
            val stableId = "ch_${stableKey.hashCode().toUInt().toString(16)}"
            out.add(
                LiveChannelEntity(
                    id = stableId,
                    name = chName,
                    category = obj.optString("category").ifBlank { "Bridge" },
                    catalogName = "Others",
                    streamUrl = streamUrl,
                    logoUrl = logo,
                    quality = StreamFormat.detect(streamUrl).badge,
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
        for (i in 0 until minOf(metas.length(), 25)) {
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
            val desc = obj.optString("description").ifBlank { "Catalog item from $providerName ($catalogName)" }
            val idSeed = "${providerName}|${catalogName}|${stremioId ?: streamUrl}|$title"
            val itemId = "st_${idSeed.hashCode().toUInt().toString(16)}"

            val mediaType = when {
                streamUrl.startsWith("magnet:", true) -> MediaType.TORRENT
                metaType.equals("series", true) -> MediaType.SERIES
                metaType.equals("tv", true) -> MediaType.LIVE_TV
                metaType.equals("movie", true) -> MediaType.MOVIE
                else -> MediaType.WEB_STREAM
            }

            result.add(
                CustomMediaEntity(
                    id = itemId,
                    title = title,
                    subtitle = "$catalogName · ${metaType.replaceFirstChar { it.uppercase() }}",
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
        return result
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
        val items = parseMetaArray(array, name, catalogName, url.substringBeforeLast('/'), "movie")
        val liveChannels = if (routeLiveToOthers) {
            extractLiveChannelsFromJson(array, name, favoriteChannelIds, onlyLiveEntries = true)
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

    suspend fun resolveStremioStreams(
        addons: List<ExtensionEntity>,
        stremioType: String,
        stremioId: String
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val results = mutableListOf<StreamSource>()
        val encodedType = URLEncoder.encode(stremioType, "UTF-8")
        val encodedId = URLEncoder.encode(stremioId, "UTF-8")

        addons.filter {
            it.isEnabled && it.typeName == ExtensionType.STREMIO_ADDON.name && it.endpointUrl.contains("manifest.json", true)
        }.forEach { addon ->
            val base = addon.endpointUrl.substringBefore("/manifest.json").trimEnd('/')
            val streamEndpoint = "$base/stream/$encodedType/$encodedId.json"
            runCatching {
                val req = Request.Builder()
                    .url(streamEndpoint)
                    .header("User-Agent", "NetStar/1.0 (Android; TV)")
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use
                    val body = res.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use
                    val streamsArr = JSONObject(body).optJSONArray("streams") ?: return@use
                    for (i in 0 until minOf(streamsArr.length(), 15)) {
                        val s = streamsArr.optJSONObject(i) ?: continue
                        val directUrl = s.optString("url").takeIf { it.startsWith("http") }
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
                .header("User-Agent", "NetStar/1.0")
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
