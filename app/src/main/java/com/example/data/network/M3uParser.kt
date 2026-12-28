package com.example.data.network

import com.example.data.local.LiveChannelEntity
import java.util.UUID

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    fun parse(rawContent: String, sourcePlaylist: String = "Imported M3U"): List<LiveChannelEntity> {
        val lines = rawContent.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val channels = mutableListOf<LiveChannelEntity>()
        var currentName: String? = null
        var currentLogo: String? = null
        var currentCategory = "General"
        var currentCountry = "INTL"
        var currentId: String? = null

        for (line in lines) {
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attrs = mutableMapOf<String, String>()
                    attrRegex.findAll(line).forEach { match ->
                        attrs[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
                    }
                    val commaIndex = line.lastIndexOf(',')
                    val trailingName = if (commaIndex >= 0 && commaIndex < line.lastIndex) {
                        line.substring(commaIndex + 1).trim()
                    } else {
                        ""
                    }
                    currentName = attrs["tvg-name"]?.takeIf { it.isNotBlank() }
                        ?: trailingName.takeIf { it.isNotBlank() }
                        ?: "Live Channel ${channels.size + 1}"
                    currentLogo = attrs["tvg-logo"]?.takeIf { it.startsWith("http") }
                    currentCategory = attrs["group-title"]?.takeIf { it.isNotBlank() } ?: "General"
                    currentCountry = attrs["tvg-country"]?.takeIf { it.isNotBlank() }?.uppercase() ?: "INTL"
                    currentId = attrs["tvg-id"]?.takeIf { it.isNotBlank() }
                }

                line.startsWith("#") -> {
                    // Ignore other directives like #EXTM3U, #EXTVLCOPT, #KODIPROP
                }

                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) ||
                    line.startsWith("rtsp://", ignoreCase = true) ||
                    line.startsWith("rtmp://", ignoreCase = true) -> {
                    val name = currentName ?: line.substringAfterLast('/').substringBefore('?').ifBlank {
                        "Stream ${channels.size + 1}"
                    }
                    val quality = detectQualityBadge(name, line)
                    val stableId = (currentId ?: "$sourcePlaylist-$name-$line")
                        .hashCode()
                        .toUInt()
                        .toString(16)
                    channels.add(
                        LiveChannelEntity(
                            id = "ch_${stableId}_${UUID.randomUUID().toString().take(4)}",
                            name = name,
                            category = currentCategory,
                            streamUrl = line,
                            logoUrl = currentLogo,
                            quality = quality,
                            country = currentCountry,
                            sourcePlaylist = sourcePlaylist,
                            isFavorite = false
                        )
                    )
                    currentName = null
                    currentLogo = null
                    currentCategory = "General"
                    currentCountry = "INTL"
                    currentId = null
                }
            }
        }
        return channels
    }

    private fun detectQualityBadge(name: String, url: String): String {
        val combined = "$name $url".lowercase()
        return when {
            combined.contains("4k") || combined.contains("2160") || combined.contains("uhd") -> "4K"
            combined.contains("1080") || combined.contains("fhd") -> "FHD"
            combined.contains("720") || combined.contains("hd") -> "HD"
            combined.contains(".m3u8") -> "HLS"
            combined.contains(".mpd") -> "DASH"
            else -> "LIVE"
        }
    }
}
