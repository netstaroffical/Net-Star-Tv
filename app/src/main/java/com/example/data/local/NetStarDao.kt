package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NetStarDao {
    // Continue Watching
    @Query("SELECT * FROM continue_watching ORDER BY updatedAt DESC")
    fun observeContinueWatching(): Flow<List<ContinueWatchingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContinueWatching(entry: ContinueWatchingEntity)

    @Query("DELETE FROM continue_watching WHERE mediaId = :mediaId")
    suspend fun deleteContinueWatchingById(mediaId: String)

    @Query("DELETE FROM continue_watching")
    suspend fun clearContinueWatching()

    // Watchlist / Favorites
    @Query("SELECT mediaId FROM watchlist ORDER BY addedAt DESC")
    fun observeWatchlistIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToWatchlist(entry: WatchlistEntity)

    @Query("SELECT * FROM watchlist ORDER BY addedAt DESC")
    suspend fun getAllWatchlistEntities(): List<WatchlistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlistAll(entries: List<WatchlistEntity>)

    @Query("DELETE FROM watchlist WHERE mediaId = :mediaId")
    suspend fun removeFromWatchlist(mediaId: String)

    // Live TV Channels
    @Query("SELECT * FROM live_channels ORDER BY isFavorite DESC, catalogName ASC, name ASC")
    fun observeLiveChannels(): Flow<List<LiveChannelEntity>>

    @Query("SELECT * FROM live_channels ORDER BY isFavorite DESC, catalogName ASC, name ASC LIMIT :limit OFFSET :offset")
    suspend fun getLiveChannelsPage(limit: Int, offset: Int): List<LiveChannelEntity>

    @Query("SELECT * FROM live_channels WHERE isFavorite = 1 ORDER BY catalogName ASC, name ASC")
    suspend fun getFavoriteLiveChannels(): List<LiveChannelEntity>

    @Transaction
    suspend fun getAllLiveChannelsSafely(pageSize: Int = 200): List<LiveChannelEntity> {
        val out = mutableListOf<LiveChannelEntity>()
        var offset = 0
        while (true) {
            val page = getLiveChannelsPage(pageSize, offset)
            out.addAll(page)
            if (page.size < pageSize) break
            offset += page.size
        }
        return out
    }

    @Query("SELECT * FROM live_channels")
    suspend fun getAllLiveChannels(): List<LiveChannelEntity>

    @Query("SELECT id FROM live_channels WHERE isFavorite = 1")
    suspend fun getFavoriteLiveChannelIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveChannels(channels: List<LiveChannelEntity>)

    @Transaction
    suspend fun replaceChannelsForPlaylists(
        playlists: List<String>,
        channels: List<LiveChannelEntity>
    ) {
        playlists.distinct().forEach { pl ->
            deleteNonFavoriteChannelsByPlaylist(pl)
        }
        if (channels.isNotEmpty()) {
            upsertLiveChannels(channels)
        }
    }

    @Query("DELETE FROM live_channels WHERE LENGTH(COALESCE(streamUrl, '')) > 8192 OR LENGTH(COALESCE(logoUrl, '')) > 4096 OR LENGTH(COALESCE(headersJson, '')) > 16384 OR LENGTH(COALESCE(drmLicenseKey, '')) > 4096")
    suspend fun pruneOversizedLiveChannels()

    @Query("UPDATE live_channels SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setLiveChannelFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM live_channels WHERE id = :id")
    suspend fun deleteLiveChannel(id: String)

    @Query("DELETE FROM live_channels WHERE id IN (:ids)")
    suspend fun deleteLiveChannelsByIds(ids: List<String>)

    @Query("DELETE FROM live_channels WHERE sourcePlaylist = :playlistName AND isFavorite = 0")
    suspend fun deleteNonFavoriteChannelsByPlaylist(playlistName: String)

    @Query("DELETE FROM live_channels WHERE sourcePlaylist = 'Built-in'")
    suspend fun deleteLegacyBuiltinChannels()

    @Query("SELECT COUNT(*) FROM live_channels")
    suspend fun countLiveChannels(): Int

    // Extensions & Bridges
    @Query("SELECT * FROM extensions ORDER BY isEnabled DESC, name ASC")
    fun observeExtensions(): Flow<List<ExtensionEntity>>

    @Query("SELECT * FROM extensions")
    suspend fun getAllExtensions(): List<ExtensionEntity>

    @Query("SELECT * FROM extensions WHERE isEnabled = 1")
    suspend fun getEnabledExtensions(): List<ExtensionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtension(extension: ExtensionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtensions(extensions: List<ExtensionEntity>)

    @Query("UPDATE extensions SET isEnabled = :enabled WHERE id = :id")
    suspend fun setExtensionEnabled(id: String, enabled: Boolean)

    @Query("UPDATE extensions SET endpointUrl = :endpointUrl, statusMessage = 'Pending sync' WHERE id = :id AND endpointUrl != :endpointUrl")
    suspend fun updateExtensionEndpoint(id: String, endpointUrl: String)

    @Query("DELETE FROM extensions WHERE id = :id")
    suspend fun deleteExtension(id: String)

    @Query("SELECT COUNT(*) FROM extensions WHERE id = :id")
    suspend fun countExtensionById(id: String): Int

    @Query("SELECT COUNT(*) FROM extensions")
    suspend fun countExtensions(): Int

    // Downloads
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadEntity)

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total, statusName = :status, errorMessage = :error WHERE id = :id")
    suspend fun updateDownloadProgress(
        id: String,
        downloaded: Long,
        total: Long,
        status: String,
        error: String? = null
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownload(id: String)

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getDownloadById(id: String): DownloadEntity?

    // Custom & Stremio Addon Media
    @Query("SELECT * FROM custom_media ORDER BY catalogName ASC, addedAt DESC")
    fun observeCustomMedia(): Flow<List<CustomMediaEntity>>

    @Query("SELECT * FROM custom_media")
    suspend fun getAllCustomMedia(): List<CustomMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomMedia(item: CustomMediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomMediaList(items: List<CustomMediaEntity>)

    @Query("DELETE FROM custom_media WHERE providerName = :providerName AND addonBaseUrl IS NOT NULL")
    suspend fun deleteAddonCatalogByProvider(providerName: String)

    @Query("DELETE FROM custom_media WHERE id = :id")
    suspend fun deleteCustomMedia(id: String)
}
