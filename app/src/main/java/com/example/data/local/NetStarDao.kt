package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

    // Watchlist
    @Query("SELECT mediaId FROM watchlist ORDER BY addedAt DESC")
    fun observeWatchlistIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToWatchlist(entry: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE mediaId = :mediaId")
    suspend fun removeFromWatchlist(mediaId: String)

    // Live TV Channels
    @Query("SELECT * FROM live_channels ORDER BY isFavorite DESC, category ASC, name ASC")
    fun observeLiveChannels(): Flow<List<LiveChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveChannels(channels: List<LiveChannelEntity>)

    @Query("UPDATE live_channels SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setLiveChannelFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM live_channels WHERE id = :id")
    suspend fun deleteLiveChannel(id: String)

    @Query("SELECT COUNT(*) FROM live_channels")
    suspend fun countLiveChannels(): Int

    // Extensions & Bridges
    @Query("SELECT * FROM extensions ORDER BY isEnabled DESC, name ASC")
    fun observeExtensions(): Flow<List<ExtensionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtension(extension: ExtensionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtensions(extensions: List<ExtensionEntity>)

    @Query("UPDATE extensions SET isEnabled = :enabled WHERE id = :id")
    suspend fun setExtensionEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM extensions WHERE id = :id")
    suspend fun deleteExtension(id: String)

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

    // Custom Media (from extensions / quick-add / torrent bridge)
    @Query("SELECT * FROM custom_media ORDER BY addedAt DESC")
    fun observeCustomMedia(): Flow<List<CustomMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomMedia(item: CustomMediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomMediaList(items: List<CustomMediaEntity>)

    @Query("DELETE FROM custom_media WHERE id = :id")
    suspend fun deleteCustomMedia(id: String)
}
