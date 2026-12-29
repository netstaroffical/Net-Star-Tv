package com.example.data.model

import androidx.annotation.DrawableRes

enum class MediaType(val label: String) {
    MOVIE("Movie"),
    SERIES("Series"),
    EPISODE("Episode"),
    LIVE_TV("Live TV"),
    WEB_STREAM("Web Stream"),
    TORRENT("Torrent")
}

enum class StreamFormat(val badge: String) {
    HLS("HLS"),
    DASH("DASH"),
    SMOOTH("MSS"),
    RTSP("RTSP"),
    RTMP("RTMP"),
    MP4("MP4"),
    MKV("MKV"),
    WEBM("WEBM"),
    AVI("AVI"),
    MOV("MOV"),
    FLV("FLV"),
    WMV("WMV"),
    OGG("OGG"),
    TS("TS"),
    MAGNET("MAGNET"),
    TORRENT("TORRENT"),
    LOCAL("OFFLINE"),
    AUTO("AUTO");

    companion object {
        fun detect(url: String): StreamFormat {
            val lower = url.trim().lowercase()
            return when {
                lower.startsWith("magnet:") -> MAGNET
                lower.startsWith("file:") || lower.startsWith("/") -> LOCAL
                lower.contains(".torrent") -> TORRENT
                lower.contains(".m3u8") || lower.contains("hls") -> HLS
                lower.contains(".mpd") || lower.contains("dash") -> DASH
                lower.contains(".ism") || lower.contains("manifest") -> SMOOTH
                lower.startsWith("rtsp://") -> RTSP
                lower.startsWith("rtmp://") -> RTMP
                lower.contains(".mkv") -> MKV
                lower.contains(".webm") -> WEBM
                lower.contains(".avi") -> AVI
                lower.contains(".mov") -> MOV
                lower.contains(".flv") -> FLV
                lower.contains(".wmv") -> WMV
                lower.contains(".ogv") || lower.contains(".ogg") -> OGG
                lower.contains(".m2ts") || lower.contains(".ts") -> TS
                lower.contains(".mp4") || lower.contains(".m4v") -> MP4
                else -> AUTO
            }
        }
    }
}

enum class ExtensionType(val label: String) {
    STREMIO_ADDON("Stremio Addon"),
    CLOUDSTREAM_REPO("CloudStream Repo"),
    M3U_PLAYLIST("M3U Playlist"),
    TORRENT_BRIDGE("Torrent Bridge"),
    WEB_PROVIDER("Web Bridge")
}

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    COMPLETED("Offline Ready"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    STRETCH("Stretch")
}

enum class VideoPlayerEngine(val label: String) {
    AUTO("Auto"),
    EXO_PLAYER("ExoPlayer"),
    LIB_VLC("LibVLC")
}

enum class VideoQualityPreset(val label: String, val maxWidth: Int, val maxHeight: Int) {
    AUTO("Auto", 0, 0),
    Q_4K("4K", 3840, 2160),
    Q_1080P("1080p", 1920, 1080),
    Q_720P("720p", 1280, 720),
    Q_480P("480p", 854, 480),
    DATA_SAVER("360p", 640, 360)
}

data class UserProfile(
    val id: String,
    val name: String,
    val avatarPath: String? = null
)

data class StreamSource(
    val id: String,
    val label: String,
    val url: String,
    val quality: String,
    val format: StreamFormat = StreamFormat.detect(url),
    val provider: String = "Direct",
    val subtitleUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val drmLicenseType: String? = null,
    val drmLicenseKey: String? = null,
    val isDownloadable: Boolean = drmLicenseKey.isNullOrBlank() && format in setOf(
        StreamFormat.MP4, StreamFormat.MKV, StreamFormat.WEBM,
        StreamFormat.MOV, StreamFormat.AVI, StreamFormat.FLV,
        StreamFormat.WMV, StreamFormat.TS
    )
) {
    fun hasClearKeyDrm(): Boolean = ClearKeyUtils.isClearKeyDrm(drmLicenseType, drmLicenseKey)
}

data class EpisodeItem(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val durationLabel: String,
    val synopsis: String,
    val sources: List<StreamSource>,
    val thumbnailRes: Int? = null,
    val thumbnailUrl: String? = null
)

data class MediaItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val type: MediaType,
    val year: String,
    val rating: String,
    val durationLabel: String,
    val genres: List<String>,
    val qualityBadge: String,
    @DrawableRes val posterRes: Int? = null,
    @DrawableRes val backdropRes: Int? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val sources: List<StreamSource> = emptyList(),
    val episodes: List<EpisodeItem> = emptyList(),
    val providerName: String = "Addon",
    val catalogName: String = "Catalog",
    val addonBaseUrl: String? = null,
    val stremioType: String? = null,
    val stremioId: String? = null
) {
    /**
     * Smart Click Behavior:
     * Direct-play items with no/blank description and a direct stream URL (e.g. Castle TV),
     * while items with metadata/description or series/episodes open DetailScreen first.
     */
    val isDirectPlayCandidate: Boolean
        get() {
            val typeLower = stremioType?.trim()?.lowercase().orEmpty()
            val catalogLower = catalogName.trim().lowercase()
            val isSeriesOrShow = type == MediaType.SERIES ||
                type == MediaType.EPISODE ||
                episodes.isNotEmpty() ||
                typeLower == "series" ||
                typeLower == "tv" ||
                typeLower == "show" ||
                typeLower == "anime" ||
                catalogLower.contains("series") ||
                catalogLower.contains("web series") ||
                catalogLower.contains("tv show") ||
                Regex("""\b(season\s*\d+|s\d{1,2}\s*e\d{1,2}|s\d{1,2})\b""", RegexOption.IGNORE_CASE).containsMatchIn(title)
            val hasDirectUrl = sources.firstOrNull()?.url?.trim()?.isNotEmpty() == true
            return !isSeriesOrShow && description.isBlank() && hasDirectUrl
        }
}

object RegionalPriority {
    private val tamilTokenRegex = Regex("""\b(tamil|tam|ta)\b|தமிழ்""", RegexOption.IGNORE_CASE)
    private val malayalamTokenRegex = Regex("""\b(malayalam|mal|ml)\b|മലയാളം""", RegexOption.IGNORE_CASE)

    fun isTamil(vararg fields: String?): Boolean =
        fields.any { !it.isNullOrBlank() && tamilTokenRegex.containsMatchIn(it) }

    fun isMalayalam(vararg fields: String?): Boolean =
        fields.any { !it.isNullOrBlank() && malayalamTokenRegex.containsMatchIn(it) }

    /**
     * Lower score sorts FIRST:
     * 0 = Tamil
     * 1 = Malayalam
     * 2 = Everything else
     */
    fun score(
        title: String,
        subtitle: String = "",
        description: String = "",
        catalogName: String = "",
        genres: List<String> = emptyList()
    ): Int {
        val genreText = genres.joinToString(" ")
        return when {
            isTamil(title, subtitle, catalogName, genreText, description) -> 0
            isMalayalam(title, subtitle, catalogName, genreText, description) -> 1
            else -> 2
        }
    }

    fun detectTags(vararg fields: String?): List<String> = buildList {
        if (isTamil(*fields)) {
            add("Tamil")
            add("TA")
        }
        if (isMalayalam(*fields)) {
            add("Malayalam")
            add("ML")
        }
    }
}

object ClearKeyUtils {

    fun isClearKeyDrm(licenseType: String?, licenseKey: String?): Boolean {
        if (licenseKey.isNullOrBlank()) return false
        val t = licenseType?.trim()?.lowercase().orEmpty()
        return t.isEmpty() || t.contains("clearkey")
    }

    /**
     * Converts either:
     * - Kodi/JioTV hex pair `kid:key` (supports comma-separated multiple pairs)
     * - Raw ClearKey JWK JSON `{"keys":[...]}`
     * into a valid W3C ClearKey JWK JSON payload for Media3 LocalMediaDrmCallback.
     */
    fun toClearKeyJwkJson(rawLicenseKey: String?): String? {
        val clean = rawLicenseKey?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (clean.startsWith("{")) return clean

        val entries = clean.split(",")
            .map { it.trim() }
            .filter { it.contains(":") }
        if (entries.isEmpty()) return null

        val keyObjects = mutableListOf<String>()
        for (pair in entries) {
            val idx = pair.indexOf(':')
            if (idx <= 0 || idx >= pair.lastIndex) continue
            val kidHex = pair.substring(0, idx).replace("-", "").replace(" ", "").trim()
            val keyHex = pair.substring(idx + 1).replace("-", "").replace(" ", "").trim()
            val kidBytes = hexToBytes(kidHex) ?: continue
            val keyBytes = hexToBytes(keyHex) ?: continue
            val kidB64 = base64UrlNoPadding(kidBytes)
            val keyB64 = base64UrlNoPadding(keyBytes)
            keyObjects.add("""{"kty":"oct","k":"$keyB64","kid":"$kidB64"}""")
        }
        if (keyObjects.isEmpty()) return null
        return """{"keys":[${keyObjects.joinToString(",")}],"type":"temporary"}"""
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    private fun base64UrlNoPadding(bytes: ByteArray): String {
        return android.util.Base64.encodeToString(
            bytes,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
        )
    }
}

object StreamHeaderUtils {
    fun encodeHeaders(headers: Map<String, String>): String? {
        if (headers.isEmpty()) return null
        val obj = org.json.JSONObject()
        headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) obj.put(k.trim(), v.trim())
        }
        return if (obj.length() > 0) obj.toString() else null
    }

    fun decodeHeaders(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.optString(key)
                    if (key.isNotBlank() && value.isNotBlank()) {
                        put(key, value)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }
}

data class PlayerLaunchRequest(
    val mediaId: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val format: StreamFormat,
    val isLive: Boolean = false,
    val startPositionMs: Long = 0L,
    val artworkRes: Int? = null,
    val artworkUrl: String? = null,
    val mediaType: MediaType = MediaType.MOVIE,
    val subtitleUrl: String? = null,
    val isOffline: Boolean = false,
    val alternateSources: List<StreamSource> = emptyList(),
    val preferredEngine: VideoPlayerEngine = VideoPlayerEngine.AUTO,
    val headers: Map<String, String> = emptyMap(),
    val drmLicenseType: String? = null,
    val drmLicenseKey: String? = null,
    val seriesItemId: String? = null,
    val seriesTitle: String? = null,
    val seriesAddonBaseUrl: String? = null,
    val seriesStremioType: String? = null,
    val seriesEpisodes: List<EpisodeItem> = emptyList(),
    val currentEpisodeId: String? = null,
    val seriesStremioId: String? = null,
    val seriesYear: String? = null
) {
    fun hasClearKeyDrm(): Boolean = ClearKeyUtils.isClearKeyDrm(drmLicenseType, drmLicenseKey)

    fun requiresExoPlayer(): Boolean =
        hasClearKeyDrm() ||
            format == StreamFormat.DASH ||
            streamUrl.contains(".mpd", ignoreCase = true)
}

data class ParsedMagnet(
    val rawUri: String,
    val infoHash: String,
    val displayName: String,
    val trackers: List<String>,
    val webSeeds: List<String>,
    val exactLengthBytes: Long?
) {
    fun buildTorrServerStreamUrl(bridgeBaseUrl: String): String {
        val cleanBase = bridgeBaseUrl.trim().trimEnd('/')
        val encodedLink = java.net.URLEncoder.encode(rawUri, "UTF-8")
        return "$cleanBase/stream/video?link=$encodedLink&index=1&play"
    }
}

data class DetectedStream(
    val url: String,
    val format: StreamFormat,
    val pageTitle: String,
    val detectedAtMs: Long = System.currentTimeMillis()
)

enum class NetStarThemeMode(val displayName: String) {
    SYSTEM("System"),
    DARK("Dark"),
    AMOLED("AMOLED"),
    LIGHT("Light")
}

enum class NetStarThemePreset(
    val displayName: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val containerHex: Long,
    val lightPrimaryHex: Long,
    val lightContainerHex: Long
) {
    STARLIGHT_CYAN("Cyan", 0xFF38BDF8, 0xFFA78BFA, 0xFF0E2F44, 0xFF0284C7, 0xFFE0F2FE),
    CRIMSON_CINEMA("Crimson", 0xFFF43F5E, 0xFFFB923C, 0xFF3B1320, 0xFFE11D48, 0xFFFFE4E6),
    EMERALD_SHIELD("Emerald", 0xFF34D399, 0xFF38BDF8, 0xFF0F2E24, 0xFF059669, 0xFFD1FAE5),
    AMBER_GOLD("Gold", 0xFFFBBF24, 0xFFF97316, 0xFF3A2A0A, 0xFFD97706, 0xFFFEF3C7),
    STELLAR_VIOLET("Violet", 0xFFA78BFA, 0xFFEC4899, 0xFF2B214A, 0xFF7C3AED, 0xFFEDE9FE),
    ELECTRIC_BLUE("Blue", 0xFF60A5FA, 0xFF22D3EE, 0xFF13294B, 0xFF2563EB, 0xFFDBEAFE),
    SUNSET_CORAL("Coral", 0xFFFF6B6B, 0xFFFBBF24, 0xFF3E1818, 0xFFDC2626, 0xFFFEE2E2),
    NEON_LIME("Lime", 0xFFA3E635, 0xFF2DD4BF, 0xFF1F3310, 0xFF4D7C0F, 0xFFECFCCB),
    ROSE_QUARTZ("Rose", 0xFFF472B6, 0xFFC084FC, 0xFF3B1530, 0xFFDB2777, 0xFFFCE7F3),
    TEAL_AURORA("Teal", 0xFF2DD4BF, 0xFF38BDF8, 0xFF0E3333, 0xFF0D9488, 0xFFCCFBF1),
    ROYAL_INDIGO("Indigo", 0xFF818CF8, 0xFF38BDF8, 0xFF1E224A, 0xFF4F46E5, 0xFFE0E7FF),
    LAVA_ORANGE("Orange", 0xFFFB923C, 0xFFF43F5E, 0xFF3B1D0E, 0xFFEA580C, 0xFFFFEDD5)
}

enum class DohProviderOption(val label: String, val endpoint: String) {
    CLOUDFLARE("Cloudflare", "https://cloudflare-dns.com/dns-query"),
    GOOGLE("Google", "https://dns.google/resolve"),
    ADGUARD("AdGuard", "https://dns.adguard-dns.com/resolve"),
    QUAD9("Quad9", "https://dns.quad9.net:5053/dns-query")
}

data class AppSettings(
    val adBlockEnabled: Boolean = true,
    val blockTrackers: Boolean = true,
    val blockPopups: Boolean = true,
    val blockCryptoMiners: Boolean = true,
    val blockedCount: Long = 0L,
    val whitelistedDomains: Set<String> = emptySet(),
    val torrentBridgeUrl: String = "http://127.0.0.1:8090",
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoPlayNext: Boolean = true,
    val preferHardwareDecoder: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val webBridgeHomeUrl: String = "https://duckduckgo.com/",
    val profileName: String = "Net Star Viewer",
    val autoReloadEnabled: Boolean = true,
    val autoUpdateReposEnabled: Boolean = true,
    val dohEnabled: Boolean = false,
    val dohProviderUrl: String = DohProviderOption.CLOUDFLARE.endpoint,
    val httpsOnlyLinks: Boolean = true,
    val preferredVpnPackage: String = "ch.protonvpn.android",
    val themePresetName: String = NetStarThemePreset.STARLIGHT_CYAN.name,
    val themeModeName: String = NetStarThemeMode.DARK.name,
    val preferredPlayerEngineName: String = VideoPlayerEngine.AUTO.name,
    val defaultAudioBoostPercent: Int = 100,
    val profiles: List<UserProfile> = listOf(UserProfile(id = "default_profile", name = "Net Star Viewer")),
    val activeProfileId: String = "default_profile",
    val homeSectionOrder: List<String> = emptyList()
) {
    val activeProfile: UserProfile
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
            ?: UserProfile(id = "default_profile", name = profileName)

    val preferredPlayerEngine: VideoPlayerEngine
        get() = runCatching { VideoPlayerEngine.valueOf(preferredPlayerEngineName) }
            .getOrDefault(VideoPlayerEngine.AUTO)

    val themeMode: NetStarThemeMode
        get() = runCatching { NetStarThemeMode.valueOf(themeModeName) }
            .getOrDefault(NetStarThemeMode.DARK)
}
