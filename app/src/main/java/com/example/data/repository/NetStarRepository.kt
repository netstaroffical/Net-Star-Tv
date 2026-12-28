package com.example.data.repository

import android.content.Context
import com.example.data.local.ContinueWatchingEntity
import com.example.data.local.CustomMediaEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.local.NetStarDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.WatchlistEntity
import com.example.data.model.AppSettings
import com.example.data.model.ExtensionType
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.StreamFormat
import com.example.data.model.StreamSource
import com.example.data.network.DownloadEngine
import com.example.data.network.ExtensionManifestFetcher
import com.example.data.network.M3uParser
import com.example.data.seed.SeedCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class NetStarRepository(context: Context) {

    private val database = NetStarDatabase.getInstance(context)
    private val dao = database.netStarDao()
    val settingsStore = SettingsDataStore(context)
    private val fetcher = ExtensionManifestFetcher()
    val downloadEngine = DownloadEngine(context, dao)

    val continueWatching: Flow<List<ContinueWatchingEntity>> = dao.observeContinueWatching()
    val watchlistIds: Flow<Set<String>> = dao.observeWatchlistIds().map { it.toSet() }
    val liveChannels: Flow<List<LiveChannelEntity>> = dao.observeLiveChannels()
    val extensions: Flow<List<ExtensionEntity>> = dao.observeExtensions()
    val downloads: Flow<List<DownloadEntity>> = dao.observeDownloads()
    val customMedia: Flow<List<CustomMediaEntity>> = dao.observeCustomMedia()
    val settings: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.countLiveChannels() == 0) {
            dao.upsertLiveChannels(SeedCatalog.seedLiveChannels())
        }
        if (dao.countExtensions() == 0) {
            dao.upsertExtensions(SeedCatalog.seedExtensions())
            // Seed initial Continue Watching items once on first install so users can immediately test Resume & One-Touch Remove
            if (dao.observeContinueWatching().first().isEmpty()) {
                SeedCatalog.seedInitialContinueWatching().forEach {
                    dao.upsertContinueWatching(it)
                }
            }
        }
    }

    fun getCatalogMedia(): List<MediaItem> = SeedCatalog.allCatalogItems
    fun getMovies(): List<MediaItem> = SeedCatalog.movies
    fun getWebSeries(): List<MediaItem> = SeedCatalog.webSeries
    fun getHeroMedia(): MediaItem = SeedCatalog.featuredHero

    fun findMediaById(id: String): MediaItem? {
        return SeedCatalog.allCatalogItems.firstOrNull { it.id == id }
    }

    suspend fun saveContinueWatching(entry: ContinueWatchingEntity) {
        if (entry.isLive) return
        dao.upsertContinueWatching(entry)
    }

    suspend fun removeContinueWatching(mediaId: String) {
        dao.deleteContinueWatchingById(mediaId)
    }

    suspend fun restoreContinueWatching(entry: ContinueWatchingEntity) {
        dao.upsertContinueWatching(entry)
    }

    suspend fun clearContinueWatching() {
        dao.clearContinueWatching()
    }

    suspend fun toggleWatchlist(mediaId: String, currentlySaved: Boolean) {
        if (currentlySaved) {
            dao.removeFromWatchlist(mediaId)
        } else {
            dao.addToWatchlist(WatchlistEntity(mediaId = mediaId))
        }
    }

    suspend fun toggleLiveChannelFavorite(id: String, isFavorite: Boolean) {
        dao.setLiveChannelFavorite(id, isFavorite)
    }

    suspend fun importRawM3u(rawText: String, playlistName: String): Result<Int> = withContext(Dispatchers.IO) {
        val channels = M3uParser.parse(rawText, sourcePlaylist = playlistName.ifBlank { "Custom M3U" })
        if (channels.isEmpty()) {
            Result.failure(IllegalArgumentException("No valid stream URLs found in M3U content"))
        } else {
            dao.upsertLiveChannels(channels)
            Result.success(channels.size)
        }
    }

    suspend fun deleteLiveChannel(id: String) {
        dao.deleteLiveChannel(id)
    }

    suspend fun addOrSyncExtension(
        url: String,
        type: ExtensionType,
        customName: String?
    ): Result<String> {
        val result = fetcher.fetchAndParse(url, type, customName)
        return result.map { sync ->
            dao.upsertExtension(sync.extension)
            if (sync.liveChannels.isNotEmpty()) {
                dao.upsertLiveChannels(sync.liveChannels)
            }
            if (sync.catalogItems.isNotEmpty()) {
                dao.upsertCustomMediaList(sync.catalogItems)
            }
            sync.message
        }
    }

    suspend fun setExtensionEnabled(id: String, enabled: Boolean) {
        dao.setExtensionEnabled(id, enabled)
    }

    suspend fun deleteExtension(id: String) {
        dao.deleteExtension(id)
    }

    suspend fun testTorrentBridge(url: String): Result<String> = fetcher.pingBridge(url)

    suspend fun saveCustomStream(
        title: String,
        url: String,
        subtitle: String = "Direct Link",
        provider: String = "Quick Play"
    ) {
        val entity = CustomMediaEntity(
            id = "cm_${url.hashCode().toUInt().toString(16)}",
            title = title.ifBlank { url.substringAfterLast('/').substringBefore('?').ifBlank { "Custom Stream" } },
            subtitle = subtitle,
            description = url,
            streamUrl = url.trim(),
            formatName = StreamFormat.detect(url).name,
            mediaTypeName = if (url.trim().startsWith("magnet:", true)) MediaType.TORRENT.name else MediaType.WEB_STREAM.name,
            providerName = provider
        )
        dao.upsertCustomMedia(entity)
    }

    suspend fun deleteCustomMedia(id: String) {
        dao.deleteCustomMedia(id)
    }

    fun customMediaToDomain(entity: CustomMediaEntity): MediaItem {
        val format = runCatching { StreamFormat.valueOf(entity.formatName) }.getOrDefault(StreamFormat.AUTO)
        val mediaType = runCatching { MediaType.valueOf(entity.mediaTypeName) }.getOrDefault(MediaType.WEB_STREAM)
        return MediaItem(
            id = entity.id,
            title = entity.title,
            subtitle = entity.subtitle,
            description = entity.description,
            type = mediaType,
            year = format.badge,
            rating = "EXT",
            durationLabel = entity.providerName,
            genres = listOf(format.badge, entity.providerName),
            qualityBadge = format.badge,
            posterUrl = entity.posterUrl,
            providerName = entity.providerName,
            sources = listOf(
                StreamSource(
                    id = "${entity.id}_src",
                    label = "${format.badge} Source",
                    url = entity.streamUrl,
                    quality = format.badge,
                    format = format,
                    provider = entity.providerName
                )
            )
        )
    }

    fun startOfflineDownload(
        mediaId: String,
        title: String,
        subtitle: String,
        sourceUrl: String,
        artworkRes: Int? = null,
        artworkUrl: String? = null
    ): String {
        return downloadEngine.startDownload(mediaId, title, subtitle, sourceUrl, artworkRes, artworkUrl)
    }

    fun cancelDownload(id: String) {
        downloadEngine.cancelDownload(id)
    }

    suspend fun deleteDownload(id: String) {
        downloadEngine.deleteDownload(id)
    }

    fun getDownloadsStorageBytes(): Long = downloadEngine.getStorageUsedBytes()

    fun getOfflineFileUri(path: String): String = downloadEngine.fileUriFor(path)
}
