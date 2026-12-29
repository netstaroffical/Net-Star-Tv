package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "continue_watching")
data class ContinueWatchingEntity(
    @PrimaryKey val mediaId: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val formatName: String,
    val mediaTypeName: String,
    val positionMs: Long,
    val durationMs: Long,
    val artworkRes: Int? = null,
    val artworkUrl: String? = null,
    val isLive: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val mediaId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_channels")
data class LiveChannelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val catalogName: String = "Others",
    val streamUrl: String,
    val logoUrl: String? = null,
    val quality: String = "HD",
    val country: String = "INTL",
    val sourcePlaylist: String = "Custom M3U",
    val isFavorite: Boolean = false,
    val drmLicenseType: String? = null,
    val drmLicenseKey: String? = null,
    val headersJson: String? = null
)

@Entity(tableName = "extensions")
data class ExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val catalogName: String = "",
    val version: String,
    val typeName: String,
    val endpointUrl: String,
    val description: String,
    val isEnabled: Boolean = true,
    val itemCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val statusMessage: String = "Ready"
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val mediaId: String,
    val title: String,
    val subtitle: String,
    val sourceUrl: String,
    val localFilePath: String,
    val mimeType: String,
    val formatName: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusName: String,
    val artworkRes: Int? = null,
    val artworkUrl: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_media")
data class CustomMediaEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val streamUrl: String,
    val formatName: String,
    val mediaTypeName: String,
    val catalogName: String = "Custom Streams",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val year: String = "",
    val rating: String = "",
    val providerName: String = "Extension",
    val addonBaseUrl: String? = null,
    val stremioType: String? = null,
    val stremioId: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)
