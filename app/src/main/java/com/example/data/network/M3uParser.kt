package com.example.data.network

import com.example.data.local.LiveChannelEntity
import com.example.data.model.ClearKeyUtils
import com.example.data.model.StreamHeaderUtils

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    /**
     * Returns null if a category/group/catalog label is null, blank, "null", or "undefined".
     */
    fun cleanLabelOrNull(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        return if (
            trimmed.isEmpty() ||
            trimmed.equals("null", ignoreCase = true) ||
            trimmed.equals("undefined", ignoreCase = true)
        ) null else trimmed
    }

    /**
     * Resolves the Live TV grouping bucket for a channel:
     * 1. Valid group/genre/category (normalizing Tamil/Malayalam/Kids; keeping any other valid name).
     * 2. Source catalog name from manifest (e.g., "Jio Tv +").
     * 3. Source addon/playlist name (e.g., "CNCVerse Bridge").
     * 4. Only falls back to "Others" if ALL of the above are missing/blank/"null".
     */
    private val reservedM3uCatalogs = setOf("tamil", "malayalam", "kids")

    /**
     * Resolves the Live TV grouping bucket strictly for Bridge Live TV (e.g., CNCVerse / Jio Tv +).
     * Never mixes bridge channels into M3U "Tamil", "Malayalam", or "Kids" catalogs.
     */
    fun resolveBridgeCatalog(
        rawGroup: String?,
        sourceCatalogName: String?,
        addonOrPlaylistName: String?
    ): String {
        val cleanCatalog = cleanLabelOrNull(sourceCatalogName)
            ?.takeUnless { it.equals("Others", ignoreCase = true) }
        val cleanAddon = cleanLabelOrNull(addonOrPlaylistName)
            ?.substringBefore("·")?.trim()?.takeIf { it.isNotBlank() }
        val cleanGroup = cleanLabelOrNull(rawGroup)
            ?.takeUnless { it.equals("Others", ignoreCase = true) }

        val candidate = when {
            cleanCatalog != null && cleanCatalog.lowercase() !in reservedM3uCatalogs -> cleanCatalog
            cleanAddon != null && cleanAddon.lowercase() !in reservedM3uCatalogs -> cleanAddon
            cleanGroup != null && cleanGroup.lowercase() !in reservedM3uCatalogs -> cleanGroup
            cleanCatalog != null -> "${cleanAddon ?: "Bridge"} · $cleanCatalog"
            else -> cleanAddon ?: "Bridge Live TV"
        }
        return if (candidate.lowercase() in reservedM3uCatalogs) {
            "Bridge · $candidate"
        } else {
            candidate
        }
    }

    fun resolveChannelCatalog(
        rawGroup: String?,
        sourceCatalogName: String?,
        addonOrPlaylistName: String?
    ): String {
        val cleanGroup = cleanLabelOrNull(rawGroup)
        val cleanCatalog = cleanLabelOrNull(sourceCatalogName)
        val cleanAddon = cleanLabelOrNull(addonOrPlaylistName)

        if (cleanGroup != null) {
            return normalizeKnownLanguageOrKeep(cleanGroup)
        }
        if (cleanCatalog != null) {
            return normalizeKnownLanguageOrKeep(cleanCatalog)
        }
        if (cleanAddon != null) {
            return cleanAddon
        }
        return "Others"
    }

    private fun normalizeKnownLanguageOrKeep(label: String): String {
        val lower = label.lowercase()
        return when {
            lower.contains("tamil") || lower.contains("tam") -> "Tamil"
            lower.contains("malayalam") || lower.contains("mal") -> "Malayalam"
            lower.contains("kids") || lower.contains("cartoon") || lower.contains("animation") || lower.contains("children") -> "Kids"
            else -> label
        }
    }

    fun normalizeCatalogBucket(rawCategory: String, catalogName: String): String {
        return resolveChannelCatalog(
            rawGroup = rawCategory,
            sourceCatalogName = catalogName,
            addonOrPlaylistName = null
        )
    }

    fun parse(
        rawContent: String,
        sourcePlaylist: String = "Imported M3U",
        catalogName: String = "",
        favoriteIds: Set<String> = emptySet(),
        maxChannels: Int = 400
    ): List<LiveChannelEntity> {
        val lines = rawContent.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val channels = mutableListOf<LiveChannelEntity>()
        var currentName: String? = null
        var currentLogo: String? = null
        var currentCategory: String? = null
        var currentCountry = "INTL"
        var currentId: String? = null
        var currentDrmType: String? = null
        var currentDrmKey: String? = null
        val currentHeaders = linkedMapOf<String, String>()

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
                    currentCategory = cleanLabelOrNull(attrs["group-title"])
                    currentCountry = attrs["tvg-country"]?.takeIf { it.isNotBlank() }?.uppercase() ?: "INTL"
                    currentId = attrs["tvg-id"]?.takeIf { it.isNotBlank() }
                }

                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val prop = line.substringAfter(":", "").trim()
                    val eqIdx = prop.indexOf('=')
                    if (eqIdx > 0 && eqIdx < prop.lastIndex) {
                        val key = prop.substring(0, eqIdx).trim().lowercase()
                        val value = prop.substring(eqIdx + 1).trim()
                        when (key) {
                            "inputstream.adaptive.license_type" -> {
                                currentDrmType = normalizeLicenseType(value)
                            }
                            "inputstream.adaptive.license_key" -> {
                                currentDrmKey = value
                            }
                            "inputstream.adaptive.stream_headers" -> {
                                parseInlineQueryHeaders(value, currentHeaders)
                            }
                        }
                    }
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(":", "").trim()
                    val eqIdx = opt.indexOf('=')
                    if (eqIdx > 0 && eqIdx < opt.lastIndex) {
                        val key = opt.substring(0, eqIdx).trim().lowercase()
                        val value = opt.substring(eqIdx + 1).trim()
                        if (value.isNotEmpty()) {
                            when (key) {
                                "http-user-agent" -> currentHeaders["User-Agent"] = value
                                "http-referrer", "http-referer" -> currentHeaders["Referer"] = value
                                "http-cookie" -> currentHeaders["Cookie"] = value
                                "http-origin" -> currentHeaders["Origin"] = value
                                else -> if (key.startsWith("http-")) {
                                    val headerName = key.removePrefix("http-")
                                        .split("-")
                                        .joinToString("-") { part -> part.replaceFirstChar { it.uppercase() } }
                                    currentHeaders[headerName] = value
                                }
                            }
                        }
                    }
                }

                line.startsWith("#") -> {
                    // Ignore other directives
                }

                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) ||
                    line.startsWith("rtsp://", ignoreCase = true) ||
                    line.startsWith("rtmp://", ignoreCase = true) -> {
                    val (cleanStreamUrl, pipeHeaders) = splitPipeHeaders(line)
                    val mergedHeaders = StreamHeaderUtils.sanitizeHeaders(
                        linkedMapOf<String, String>().apply {
                            putAll(currentHeaders)
                            putAll(pipeHeaders)
                        }
                    )

                    val name = currentName ?: cleanStreamUrl.substringAfterLast('/').substringBefore('?').ifBlank {
                        "Stream ${channels.size + 1}"
                    }
                    val resolvedCatalog = resolveChannelCatalog(
                        rawGroup = currentCategory,
                        sourceCatalogName = catalogName,
                        addonOrPlaylistName = sourcePlaylist
                    )
                    val categoryLabel = currentCategory
                        ?: cleanLabelOrNull(catalogName)
                        ?: cleanLabelOrNull(sourcePlaylist)
                        ?: "Others"
                    val hasClearKey = ClearKeyUtils.isClearKeyDrm(currentDrmType, currentDrmKey)
                    val quality = detectQualityBadge(name, cleanStreamUrl, hasClearKey)
                    // Deterministic ID so refreshing playlists preserves favorites cleanly!
                    val stableKey = "$sourcePlaylist|${currentId ?: name}|$cleanStreamUrl"
                    val stableId = "ch_${stableKey.hashCode().toUInt().toString(16)}"

                    channels.add(
                        LiveChannelEntity(
                            id = stableId,
                            name = name,
                            category = categoryLabel,
                            catalogName = resolvedCatalog,
                            streamUrl = cleanStreamUrl,
                            logoUrl = currentLogo,
                            quality = quality,
                            country = currentCountry,
                            sourcePlaylist = sourcePlaylist,
                            isFavorite = favoriteIds.contains(stableId),
                            drmLicenseType = currentDrmType,
                            drmLicenseKey = currentDrmKey,
                            headersJson = StreamHeaderUtils.encodeHeaders(mergedHeaders)
                        )
                    )
                    currentName = null
                    currentLogo = null
                    currentCategory = null
                    currentCountry = "INTL"
                    currentId = null
                    currentDrmType = null
                    currentDrmKey = null
                    currentHeaders.clear()
                }
            }
        }
        return channels.distinctBy { it.id }
    }

    private fun normalizeLicenseType(raw: String): String {
        val lower = raw.trim().lowercase()
        return when {
            lower.contains("clearkey") -> "clearkey"
            else -> raw.trim()
        }
    }

    private fun splitPipeHeaders(rawLine: String): Pair<String, Map<String, String>> {
        val pipeIdx = rawLine.indexOf('|')
        if (pipeIdx <= 0) return rawLine to emptyMap()
        val urlPart = rawLine.substring(0, pipeIdx).trim()
        val headerPart = rawLine.substring(pipeIdx + 1).trim()
        val headers = linkedMapOf<String, String>()
        parseInlineQueryHeaders(headerPart, headers)
        return urlPart to headers
    }

    private fun parseInlineQueryHeaders(raw: String, out: MutableMap<String, String>) {
        raw.split("&").forEach { token ->
            val eqIdx = token.indexOf('=')
            if (eqIdx > 0 && eqIdx < token.lastIndex) {
                val rawKey = token.substring(0, eqIdx).trim()
                val rawVal = token.substring(eqIdx + 1).trim()
                val decodedVal = runCatching {
                    java.net.URLDecoder.decode(rawVal, "UTF-8")
                }.getOrDefault(rawVal)
                val normalizedKey = when (rawKey.lowercase()) {
                    "user-agent", "ua" -> "User-Agent"
                    "referer", "referrer" -> "Referer"
                    "cookie" -> "Cookie"
                    "origin" -> "Origin"
                    else -> rawKey
                }
                if (normalizedKey.isNotBlank() && decodedVal.isNotBlank()) {
                    out[normalizedKey] = decodedVal
                }
            }
        }
    }

    private fun detectQualityBadge(name: String, url: String, hasClearKey: Boolean): String {
        val combined = "$name $url".lowercase()
        return when {
            hasClearKey -> "DRM"
            combined.contains("4k") || combined.contains("2160") || combined.contains("uhd") -> "4K"
            combined.contains("1080") || combined.contains("fhd") -> "FHD"
            combined.contains("720") || combined.contains("hd") -> "HD"
            combined.contains(".mpd") -> "DASH"
            combined.contains(".m3u8") -> "HLS"
            else -> "LIVE"
        }
    }
}
