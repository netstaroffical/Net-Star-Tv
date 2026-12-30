package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

data class StreamSizeInfo(
    val sizeBytes: Long? = null,
    val label: String,
    val hlsBandwidthBps: Long? = null
)

object StreamSizeProbe {

    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun probe(
        url: String,
        headers: Map<String, String> = emptyMap(),
        isHlsHint: Boolean = false
    ): StreamSizeInfo = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        val lower = cleanUrl.lowercase()
        val isHls = isHlsHint || lower.contains(".m3u8")
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return@withContext StreamSizeInfo(label = if (isHls) "HLS / Stream" else "Size unknown")
        }

        if (isHls) {
            return@withContext probeHlsPlaylist(cleanUrl, headers)
        }
        probeDirectContentLength(cleanUrl, headers)
    }

    private fun probeDirectContentLength(url: String, headers: Map<String, String>): StreamSizeInfo {
        val headReq = Request.Builder().url(url).head().apply {
            applyHeaders(this, headers)
        }.build()

        val contentLength = runCatching {
            probeClient.newCall(headReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.header("Content-Length")?.trim()?.toLongOrNull()?.takeIf { it > 0L }
            }
        }.getOrNull()

        if (contentLength != null) {
            return StreamSizeInfo(
                sizeBytes = contentLength,
                label = formatBytes(contentLength)
            )
        }

        // Fallback: byte-range GET 0-0 for servers rejecting HEAD or omitting Content-Length
        val rangeReq = Request.Builder().url(url).get()
            .header("Range", "bytes=0-0")
            .apply { applyHeaders(this, headers) }
            .build()
        val rangeTotal = runCatching {
            probeClient.newCall(rangeReq).execute().use { resp ->
                val cr = resp.header("Content-Range") ?: return@use null
                cr.substringAfter('/', "").trim().toLongOrNull()?.takeIf { it > 0L }
            }
        }.getOrNull()

        return if (rangeTotal != null) {
            StreamSizeInfo(sizeBytes = rangeTotal, label = formatBytes(rangeTotal))
        } else {
            StreamSizeInfo(sizeBytes = null, label = "Size unknown")
        }
    }

    private fun probeHlsPlaylist(url: String, headers: Map<String, String>): StreamSizeInfo {
        val req = Request.Builder().url(url).get().apply {
            applyHeaders(this, headers)
        }.build()

        val bodyText = runCatching {
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val reader = resp.body?.charStream() ?: return@use null
                val buf = CharArray(32 * 1024)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read) else null
            }
        }.getOrNull() ?: return StreamSizeInfo(label = "HLS / Stream")

        if (!bodyText.contains("#EXT-X-STREAM-INF")) {
            return StreamSizeInfo(label = "HLS / Stream")
        }

        var bestHeight = 0
        var bestBandwidth = 0L
        var bestResolutionLabel: String? = null

        val lines = bodyText.lineSequence()
        for (line in lines) {
            if (!line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) continue
            val attrs = line.substringAfter(':')
            val bwMatch = Regex("""(?:AVERAGE-)?BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE).find(attrs)
            val resMatch = Regex("""RESOLUTION=(\d+)x(\d+)""", RegexOption.IGNORE_CASE).find(attrs)
            val bw = bwMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            val height = resMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0

            if (height > bestHeight || (height == bestHeight && bw > bestBandwidth)) {
                bestHeight = height
                bestBandwidth = bw
                bestResolutionLabel = if (height > 0) "${height}p" else null
            }
        }

        val bwLabel = if (bestBandwidth > 0L) {
            val mbps = bestBandwidth / 1_000_000.0
            if (mbps >= 1.0) String.format(Locale.US, "%.1f Mbps", mbps)
            else String.format(Locale.US, "%.0f kbps", bestBandwidth / 1000.0)
        } else null

        val label = when {
            bestResolutionLabel != null && bwLabel != null -> "$bestResolutionLabel • $bwLabel"
            bestResolutionLabel != null -> "HLS • $bestResolutionLabel"
            bwLabel != null -> "HLS • $bwLabel"
            else -> "HLS / Stream"
        }

        return StreamSizeInfo(
            sizeBytes = null,
            label = label,
            hlsBandwidthBps = bestBandwidth.takeIf { it > 0L }
        )
    }

    private fun applyHeaders(builder: Request.Builder, headers: Map<String, String>) {
        var hasUa = false
        headers.forEach { (key, value) ->
            if (key.isNotBlank() && value.isNotBlank()) {
                if (key.equals("User-Agent", ignoreCase = true)) hasUa = true
                builder.header(key, value)
            }
        }
        if (!hasUa) {
            builder.header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
        }
    }

    fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        val mb = bytes / (1024.0 * 1024.0)
        val kb = bytes / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.0f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }
}
