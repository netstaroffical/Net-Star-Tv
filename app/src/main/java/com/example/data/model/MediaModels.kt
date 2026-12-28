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
    val providerName: String = "Open Cinema"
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
    val webBridgeHomeUrl: String = "https://peach.blender.org/download/"
)
