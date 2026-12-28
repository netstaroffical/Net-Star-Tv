package com.example.data.network

import com.example.data.local.CustomMediaEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.ExtensionType
import com.example.data.model.MediaType
import com.example.data.model.StreamFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ExtensionSyncResult(
    val extension: ExtensionEntity,
    val liveChannels: List<LiveChannelEntity> = emptyList(),
    val catalogItems: List<CustomMediaEntity> = emptyList(),
    val message: String
)

class ExtensionManifestFetcher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchAndParse(
        rawUrl: String,
        preferredType: ExtensionType,
        customName: String? = null
    ): Result<ExtensionSyncResult> = withContext(Dispatchers.IO) {
        val cleanUrl = rawUrl.trim()
        if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// URL"))
        }

        runCatching {
            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "NetStar/1.0 (Android)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: ${response.message}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    throw IllegalStateException("Empty response from endpoint")
                }

                when {
                    preferredType == ExtensionType.M3U_PLAYLIST || body.trimStart().startsWith("#EXTM3U", true) -> {
                        val playlistName = customName?.takeIf { it.isNotBlank() }
                            ?: cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "M3U Playlist" }
                        val channels = M3uParser.parse(body, sourcePlaylist = playlistName)
                        val ext = ExtensionEntity(
                            id = "ext_${cleanUrl.hashCode().toUInt().toString(16)}",
                            name = playlistName,
                            version = "M3U",
                            typeName = ExtensionType.M3U_PLAYLIST.name,
                            endpointUrl = cleanUrl,
                            description = "Live TV playlist with ${channels.size} playable channels",
                            isEnabled = true,
                            itemCount = channels.size,
                            lastSyncedAt = System.currentTimeMillis(),
                            statusMessage = "Synced ${channels.size} channels"
                        )
                        ExtensionSyncResult(
                            extension = ext,
                            liveChannels = channels,
                            message = "Imported ${channels.size} Live TV channels"
                        )
                    }

                    preferredType == ExtensionType.TORRENT_BRIDGE -> {
                        val ext = ExtensionEntity(
                            id = "ext_${cleanUrl.hashCode().toUInt().toString(16)}",
                            name = customName?.takeIf { it.isNotBlank() } ?: "Torrent HTTP Bridge",
                            version = "HTTP",
                            typeName = ExtensionType.TORRENT_BRIDGE.name,
                            endpointUrl = cleanUrl.trimEnd('/'),
                            description = "Connected bridge endpoint: ${body.take(80).trim()}",
                            isEnabled = true,
                            itemCount = 1,
                            lastSyncedAt = System.currentTimeMillis(),
                            statusMessage = "Online (${response.code})"
                        )
                        ExtensionSyncResult(
                            extension = ext,
                            message = "Bridge reachable (HTTP ${response.code})"
                        )
                    }

                    body.trimStart().startsWith("{") -> {
                        parseJsonManifestOrCatalog(body, cleanUrl, preferredType, customName)
                    }

                    body.trimStart().startsWith("[") -> {
                        parseJsonArrayCatalog(JSONArray(body), cleanUrl, preferredType, customName)
                    }

                    else -> {
                        val ext = ExtensionEntity(
                            id = "ext_${cleanUrl.hashCode().toUInt().toString(16)}",
                            name = customName?.takeIf { it.isNotBlank() } ?: "Web Bridge",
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

    private fun parseJsonManifestOrCatalog(
        jsonText: String,
        url: String,
        preferredType: ExtensionType,
        customName: String?
    ): ExtensionSyncResult {
        val json = JSONObject(jsonText)
        val name = customName?.takeIf { it.isNotBlank() }
            ?: json.optString("name").takeIf { it.isNotBlank() }
            ?: json.optString("id").takeIf { it.isNotBlank() }
            ?: "Custom Extension"
        val version = json.optString("version", "1.0.0").ifBlank { "1.0.0" }
        val desc = json.optString("description", "Custom media extension manifest").ifBlank { "Custom media extension" }

        val catalogItems = mutableListOf<CustomMediaEntity>()
        val metas = json.optJSONArray("metas") ?: json.optJSONArray("items") ?: json.optJSONArray("streams")
        if (metas != null) {
            for (i in 0 until minOf(metas.length(), 40)) {
                val obj = metas.optJSONObject(i) ?: continue
                val streamUrl = obj.optString("url")
                    .ifBlank { obj.optString("streamUrl") }
                    .ifBlank { obj.optString("externalUrl") }
                if (streamUrl.isBlank()) continue
                val title = obj.optString("name")
                    .ifBlank { obj.optString("title") }
                    .ifBlank { "Stream ${i + 1}" }
                catalogItems.add(
                    CustomMediaEntity(
                        id = "cm_${UUID.randomUUID().toString().take(8)}",
                        title = title,
                        subtitle = obj.optString("type", "Stream").replaceFirstChar { it.uppercase() },
                        description = obj.optString("description", "Provided by $name"),
                        streamUrl = streamUrl,
                        formatName = StreamFormat.detect(streamUrl).name,
                        mediaTypeName = if (streamUrl.startsWith("magnet:", true)) MediaType.TORRENT.name else MediaType.WEB_STREAM.name,
                        posterUrl = obj.optString("poster").takeIf { it.startsWith("http") },
                        providerName = name
                    )
                )
            }
        }

        val resolvedType = when {
            json.has("pluginLists") || json.has("manifestVersion") -> ExtensionType.CLOUDSTREAM_REPO
            json.has("catalogs") || json.has("resources") -> ExtensionType.STREMIO_ADDON
            else -> preferredType
        }

        val catalogCount = json.optJSONArray("catalogs")?.length()
            ?: json.optJSONArray("pluginLists")?.length()
            ?: catalogItems.size

        val ext = ExtensionEntity(
            id = "ext_${url.hashCode().toUInt().toString(16)}",
            name = name,
            version = version,
            typeName = resolvedType.name,
            endpointUrl = url,
            description = desc,
            isEnabled = true,
            itemCount = catalogCount,
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = "Manifest verified (${resolvedType.label})"
        )
        return ExtensionSyncResult(
            extension = ext,
            catalogItems = catalogItems,
            message = "Loaded $name v$version"
        )
    }

    private fun parseJsonArrayCatalog(
        array: JSONArray,
        url: String,
        preferredType: ExtensionType,
        customName: String?
    ): ExtensionSyncResult {
        val name = customName?.takeIf { it.isNotBlank() } ?: "JSON Feed"
        val items = mutableListOf<CustomMediaEntity>()
        for (i in 0 until minOf(array.length(), 40)) {
            val obj = array.optJSONObject(i) ?: continue
            val streamUrl = obj.optString("url").ifBlank { obj.optString("streamUrl") }
            if (streamUrl.isBlank()) continue
            items.add(
                CustomMediaEntity(
                    id = "cm_${UUID.randomUUID().toString().take(8)}",
                    title = obj.optString("title").ifBlank { obj.optString("name").ifBlank { "Item ${i + 1}" } },
                    subtitle = obj.optString("category", "Feed"),
                    description = obj.optString("description", "Loaded from $name"),
                    streamUrl = streamUrl,
                    formatName = StreamFormat.detect(streamUrl).name,
                    mediaTypeName = MediaType.WEB_STREAM.name,
                    posterUrl = obj.optString("poster").takeIf { it.startsWith("http") },
                    providerName = name
                )
            )
        }
        val ext = ExtensionEntity(
            id = "ext_${url.hashCode().toUInt().toString(16)}",
            name = name,
            version = "JSON",
            typeName = preferredType.name,
            endpointUrl = url,
            description = "Loaded ${items.size} items from JSON feed",
            isEnabled = true,
            itemCount = items.size,
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = "${items.size} items loaded"
        )
        return ExtensionSyncResult(ext, catalogItems = items, message = "Loaded ${items.size} feed items")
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
