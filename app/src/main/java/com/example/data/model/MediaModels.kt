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
    MP4("MP4"),
    MKV("MKV"),
    WEBM("WEBM"),
    AVI("AVI"),
    MOV("MOV"),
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
                lower.contains(".mkv") -> MKV
                lower.contains(".webm") -> WEBM
                lower.contains(".avi") -> AVI
                lower.contains(".mov") -> MOV
                lower.contains(".ts") -> TS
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
    ZOOM("Zoom")
}

data class StreamSource(
    val id: String,
    val label: String,
    val url: String,
    val quality: String,
    val format: StreamFormat = StreamFormat.detect(url),
    val provider: String = "Direct",
    val subtitleUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val isDownloadable: Boolean = format in setOf(StreamFormat.MP4, StreamFormat.MKV, StreamFormat.WEBM, StreamFormat.MOV, StreamFormat.AVI, StreamFormat.TS)
)

data class EpisodeItem(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val durationLabel: String,
    val synopsis: String,
    val sources: List<StreamSource>,
    val thumbnailRes: Int? = null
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
)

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
    val isOffline: Boolean = false
)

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

enum class NetStarThemePreset(
    val displayName: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val containerHex: Long
) {
    STARLIGHT_CYAN("Cyan", 0xFF38BDF8, 0xFFA78BFA, 0xFF0E2F44),
    CRIMSON_CINEMA("Crimson", 0xFFF43F5E, 0xFFFB923C, 0xFF3B1320),
    EMERALD_SHIELD("Emerald", 0xFF34D399, 0xFF38BDF8, 0xFF0F2E24),
    AMBER_GOLD("Gold", 0xFFFBBF24, 0xFFF97316, 0xFF3A2A0A),
    STELLAR_VIOLET("Violet", 0xFFA78BFA, 0xFFEC4899, 0xFF2B214A),
    ELECTRIC_BLUE("Blue", 0xFF60A5FA, 0xFF22D3EE, 0xFF13294B)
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
    val webBridgeHomeUrl: String = "https://peach.blender.org/download/",
    val profileName: String = "Net Star Viewer",
    val autoReloadEnabled: Boolean = true,
    val autoUpdateReposEnabled: Boolean = true,
    val dohEnabled: Boolean = false,
    val dohProviderUrl: String = DohProviderOption.CLOUDFLARE.endpoint,
    val httpsOnlyLinks: Boolean = true,
    val preferredVpnPackage: String = "ch.protonvpn.android",
    val themePresetName: String = NetStarThemePreset.STARLIGHT_CYAN.name
)
