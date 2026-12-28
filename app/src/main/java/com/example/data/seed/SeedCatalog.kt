package com.example.data.seed

import com.example.data.local.ExtensionEntity
import com.example.data.model.ExtensionType

object SeedCatalog {

    const val MOVIE_DB_CINEMETA_URL = "https://v3-cinemeta.strem.io/manifest.json"
    const val M3U_TAMIL_URL = "https://iptv-org.github.io/iptv/languages/tam.m3u"
    const val M3U_MALAYALAM_URL = "https://iptv-org.github.io/iptv/languages/mal.m3u"
    const val M3U_KIDS_URL = "https://iptv-org.github.io/iptv/categories/kids.m3u"

    val defaultLiveTvCategories: List<String> = listOf("Tamil", "Malayalam", "Kids", "Others")

    /**
     * Default real sources:
     * - Official Cinemeta Movie Database (live HTTPS Stremio catalog addon — zero hardcoded sample movies)
     * - Tamil, Malayalam & Kids IPTV M3U playlists (live HTTPS auto-fetch)
     * - Configurable TorrServer HTTP Bridge
     */
    fun seedExtensions(): List<ExtensionEntity> = listOf(
        ExtensionEntity(
            id = "ext_db_cinemeta",
            name = "Cinemeta Movie Database",
            catalogName = "Movies & Series",
            version = "3.0",
            typeName = ExtensionType.STREMIO_ADDON.name,
            endpointUrl = MOVIE_DB_CINEMETA_URL,
            description = "Default live movie & TV series database addon (posters, ratings, IMDb IDs).",
            isEnabled = true,
            itemCount = 0,
            lastSyncedAt = 0L,
            statusMessage = "Pending sync"
        ),
        ExtensionEntity(
            id = "ext_m3u_tamil",
            name = "Tamil Live TV",
            catalogName = "Tamil",
            version = "M3U",
            typeName = ExtensionType.M3U_PLAYLIST.name,
            endpointUrl = M3U_TAMIL_URL,
            description = "Default Tamil IPTV playlist fetched live from iptv-org.",
            isEnabled = true,
            itemCount = 0,
            lastSyncedAt = 0L,
            statusMessage = "Pending sync"
        ),
        ExtensionEntity(
            id = "ext_m3u_malayalam",
            name = "Malayalam Live TV",
            catalogName = "Malayalam",
            version = "M3U",
            typeName = ExtensionType.M3U_PLAYLIST.name,
            endpointUrl = M3U_MALAYALAM_URL,
            description = "Default Malayalam IPTV playlist fetched live from iptv-org.",
            isEnabled = true,
            itemCount = 0,
            lastSyncedAt = 0L,
            statusMessage = "Pending sync"
        ),
        ExtensionEntity(
            id = "ext_m3u_kids",
            name = "Kids Live TV",
            catalogName = "Kids",
            version = "M3U",
            typeName = ExtensionType.M3U_PLAYLIST.name,
            endpointUrl = M3U_KIDS_URL,
            description = "Default Kids IPTV playlist fetched live from iptv-org.",
            isEnabled = true,
            itemCount = 0,
            lastSyncedAt = 0L,
            statusMessage = "Pending sync"
        ),
        ExtensionEntity(
            id = "ext_builtin_torrserver",
            name = "TorrServer HTTP Bridge",
            catalogName = "Bridge",
            version = "LAN",
            typeName = ExtensionType.TORRENT_BRIDGE.name,
            endpointUrl = "http://127.0.0.1:8090",
            description = "Bridge magnet & .torrent links into instant HTTP streams for Net Star's ExoPlayer.",
            isEnabled = true,
            itemCount = 1,
            lastSyncedAt = 0L,
            statusMessage = "Configure endpoint in Settings"
        )
    )
}
