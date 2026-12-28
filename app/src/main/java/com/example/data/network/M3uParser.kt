package com.example.data.network

import com.example.data.local.LiveChannelEntity

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    fun normalizeCatalogBucket(rawCategory: String, catalogName: String): String {
        val combined = "$catalogName $rawCategory".lowercase()
        return when {
            combined.contains("tamil") || combined.contains("tam") -> "Tamil"
            combined.contains("malayalam") || combined.contains("mal") -> "Malayalam"
            combined.contains("kids") || combined.contains("cartoon") || combined.contains("animation") || combined.contains("children") -> "Kids"
            else -> "Others"
        }
    }

    fun parse(
        rawContent: String,
        sourcePlaylist: String = "Imported M3U",
        catalogName: String = "",
        favoriteIds: Set<String> = emptySet(),
        maxChannels: Int = 250
    ): List<LiveChannelEntity> {
        val lines = rawContent.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val channels = mutableListOf<LiveChannelEntity>()
        var currentName: String? = null
        var currentLogo: String? = null
        var currentCategory = catalogName.ifBlank { "Others" }
        var currentCountry = "INTL"
        var currentId: String? = null

        for (line in lines) {
            if (channels.size >= maxChannels) break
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
                    currentCategory = attrs["group-title"]?.takeIf { it.isNotBlank() }
                        ?: catalogName.ifBlank { "Others" }
                    currentCountry = attrs["tvg-country"]?.takeIf { it.isNotBlank() }?.uppercase() ?: "INTL"
                    currentId = attrs["tvg-id"]?.takeIf { it.isNotBlank() }
                }

                line.startsWith("#") -> {
                    // Ignore directives
                }

                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) ||
                    line.startsWith("rtsp://", ignoreCase = true) ||
                    line.startsWith("rtmp://", ignoreCase = true) -> {
                    val name = currentName ?: line.substringAfterLast('/').substringBefore('?').ifBlank {
                        "Stream ${channels.size + 1}"
                    }
                    val resolvedCatalog = catalogName.ifBlank {
                        normalizeCatalogBucket(currentCategory, sourcePlaylist)
                    }
                    val quality = detectQualityBadge(name, line)
                    // Deterministic ID so refreshing playlists preserves favorites cleanly!
                    val stableKey = "$sourcePlaylist|${currentId ?: name}|$line"
                    val stableId = "ch_${stableKey.hashCode().toUInt().toString(16)}"

                    channels.add(
                        LiveChannelEntity(
                            id = stableId,
                            name = name,
                            category = currentCategory,
                            catalogName = resolvedCatalog,
                            streamUrl = line,
                            logoUrl = currentLogo,
                            quality = quality,
                            country = currentCountry,
                            sourcePlaylist = sourcePlaylist,
                            isFavorite = favoriteIds.contains(stableId)
                        )
                    )
                    currentName = null
                    currentLogo = null
                    currentCategory = catalogName.ifBlank { "Others" }
                    currentCountry = "INTL"
                    currentId = null
                }
            }
        }
        return channels.distinctBy { it.id }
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
