package com.example.data.network

import com.example.data.model.ParsedMagnet
import java.net.URLDecoder

object MagnetParser {

    fun isMagnetLink(input: String): Boolean {
        return input.trim().startsWith("magnet:?", ignoreCase = true)
    }

    fun parse(rawUri: String): ParsedMagnet? {
        val trimmed = rawUri.trim()
        if (!isMagnetLink(trimmed)) return null

        val query = trimmed.substringAfter("?", missingDelimiterValue = "")
        if (query.isEmpty()) return null

        var infoHash = ""
        var displayName = ""
        val trackers = mutableListOf<String>()
        val webSeeds = mutableListOf<String>()
        var exactLength: Long? = null

        query.split('&').forEach { pair ->
            val key = pair.substringBefore('=').lowercase()
            val rawVal = pair.substringAfter('=', "")
            val decoded = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
            when (key) {
                "xt" -> {
                    val hash = decoded
                        .removePrefix("urn:btih:")
                        .removePrefix("URN:BTIH:")
                        .removePrefix("urn:btmh:1220")
                        .trim()
                    if (hash.isNotEmpty() && infoHash.isEmpty()) {
                        infoHash = hash.uppercase()
                    }
                }
                "dn" -> if (decoded.isNotBlank()) displayName = decoded.replace('+', ' ')
                "tr" -> if (decoded.isNotBlank() && !trackers.contains(decoded)) trackers.add(decoded)
                "ws", "as" -> if (decoded.isNotBlank()) webSeeds.add(decoded)
                "xl" -> exactLength = decoded.toLongOrNull()
            }
        }

        if (infoHash.isEmpty()) return null

        return ParsedMagnet(
            rawUri = trimmed,
            infoHash = infoHash,
            displayName = displayName.ifBlank { "Torrent ${infoHash.take(8)}" },
            trackers = trackers,
            webSeeds = webSeeds,
            exactLengthBytes = exactLength
        )
    }
}
