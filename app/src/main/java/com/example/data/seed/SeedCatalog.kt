package com.example.data.seed

import com.example.data.local.ExtensionEntity
import com.example.data.model.ExtensionType

object SeedCatalog {

    const val MOVIE_DB_AIOMETADATA_URL = "https://aiometadata.elfhosted.com/stremio/9b176ea8-f760-4a7b-8889-8773c0362f51/manifest.json"
    const val DEFAULT_BRIDGE_CNCVERSE_URL = "https://cncverse.dpdns.org/u/p_uyxzqv47ueyzgp/manifest.json"
    const val M3U_TAMIL_URL = "https://iptv-org.github.io/iptv/languages/tam.m3u"
    const val M3U_MALAYALAM_URL = "https://iptv-org.github.io/iptv/languages/mal.m3u"
    const val M3U_KIDS_URL = "https://iptv-org.github.io/iptv/categories/kids.m3u"

    val defaultLiveTvCategories: List<String> = listOf("Tamil", "Malayalam", "Kids")

    /**
     * Default real sources:
     * - AIOMetadata (default live metadata & catalogs addon)
     * - CNCVerse Bridge (strictly playable stream URLs & Bridge Live TV catalog)
     * - Tamil, Malayalam & Kids IPTV M3U playlists (live HTTPS auto-fetch)
     */
    fun seedExtensions(): List<ExtensionEntity> = listOf(
        ExtensionEntity(
            id = "ext_db_aiometadata",
            name = "AIOMetadata",
            catalogName = "Movies & Series",
            version = "1.0",
            typeName = ExtensionType.STREMIO_ADDON.name,
            endpointUrl = MOVIE_DB_AIOMETADATA_URL,
            description = "Default live movie & TV series metadata & catalogs addon.",
            isEnabled = true,
            itemCount = 0,
            lastSyncedAt = 0L,
            statusMessage = "Pending sync"
        ),
        ExtensionEntity(
            id = "ext_bridge_cncverse",
            name = "CNCVerse Bridge",
            catalogName = "Movies & Series",
            version = "1.0",
            typeName = ExtensionType.STREMIO_ADDON.name,
            endpointUrl = DEFAULT_BRIDGE_CNCVERSE_URL,
            description = "Default bridge for CineTv, MovieBoxIN, Castle TV, Web Series & Bridge Live TV.",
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
        )
    )
}
