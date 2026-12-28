package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NetStarApp
import com.example.data.local.ContinueWatchingEntity
import com.example.data.local.CustomMediaEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.AppSettings
import com.example.data.model.ExtensionType
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.ParsedMagnet
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.data.network.MagnetParser
import com.example.data.repository.NetStarRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UiFeedback(
    val message: String,
    val undoEntry: ContinueWatchingEntity? = null
)

data class NetStarUiState(
    val continueWatching: List<ContinueWatchingEntity> = emptyList(),
    val watchlistIds: Set<String> = emptySet(),
    val liveChannels: List<LiveChannelEntity> = emptyList(),
    val extensions: List<ExtensionEntity> = emptyList(),
    val downloads: List<DownloadEntity> = emptyList(),
    val customMedia: List<CustomMediaEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val searchQuery: String = "",
    val selectedHomeFilter: String = "All",
    val isSyncingExtension: Boolean = false,
    val storageUsedBytes: Long = 0L
)

class NetStarViewModel(application: Application) : AndroidViewModel(application) {

    val repository: NetStarRepository = (application as NetStarApp).repository

    private val _searchQuery = MutableStateFlow("")
    private val _selectedHomeFilter = MutableStateFlow("All")
    private val _isSyncingExtension = MutableStateFlow(false)
    private val _storageBytes = MutableStateFlow(0L)

    private val _activePlayerRequest = MutableStateFlow<PlayerLaunchRequest?>(null)
    val activePlayerRequest: StateFlow<PlayerLaunchRequest?> = _activePlayerRequest.asStateFlow()

    private val _pendingMagnet = MutableStateFlow<ParsedMagnet?>(null)
    val pendingMagnet: StateFlow<ParsedMagnet?> = _pendingMagnet.asStateFlow()

    private val _webBridgeUrl = MutableStateFlow("https://peach.blender.org/download/")
    val webBridgeUrl: StateFlow<String> = _webBridgeUrl.asStateFlow()

    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<UiFeedback> = _feedback.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            refreshStorageUsage()
        }
    }

    val uiState: StateFlow<NetStarUiState> = combine(
        repository.continueWatching,
        repository.watchlistIds,
        repository.liveChannels,
        repository.extensions,
        repository.downloads
    ) { cw, wl, channels, exts, dls ->
        NetStarUiState(
            continueWatching = cw,
            watchlistIds = wl,
            liveChannels = channels,
            extensions = exts,
            downloads = dls
        )
    }.combine(repository.customMedia) { state, custom ->
        state.copy(customMedia = custom)
    }.combine(repository.settings) { state, settings ->
        state.copy(settings = settings)
    }.combine(_searchQuery) { state, query ->
        state.copy(searchQuery = query)
    }.combine(_selectedHomeFilter) { state, filter ->
        state.copy(selectedHomeFilter = filter)
    }.combine(_isSyncingExtension) { state, syncing ->
        state.copy(isSyncingExtension = syncing)
    }.combine(_storageBytes) { state, bytes ->
        state.copy(storageUsedBytes = bytes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NetStarUiState()
    )

    val heroMedia: MediaItem get() = repository.getHeroMedia()
    val movies: List<MediaItem> get() = repository.getMovies()
    val webSeries: List<MediaItem> get() = repository.getWebSeries()

    fun findMedia(mediaId: String): MediaItem? {
        repository.findMediaById(mediaId)?.let { return it }
        val custom = uiState.value.customMedia.firstOrNull { it.id == mediaId } ?: return null
        return repository.customMediaToDomain(custom)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setHomeFilter(filter: String) {
        _selectedHomeFilter.value = filter
    }

    fun openPlayer(request: PlayerLaunchRequest) {
        _activePlayerRequest.value = request
    }

    fun clearActivePlayer() {
        _activePlayerRequest.value = null
    }

    fun playDirectOrMagnet(rawUrl: String, title: String = "", saveToLibrary: Boolean = true): Boolean {
        val clean = rawUrl.trim()
        if (clean.isEmpty()) {
            emitFeedback("Enter a valid video URL or magnet link")
            return false
        }
        if (MagnetParser.isMagnetLink(clean)) {
            val parsed = MagnetParser.parse(clean)
            if (parsed == null) {
                emitFeedback("Invalid magnet URI (missing btih infoHash)")
                return false
            }
            if (saveToLibrary) {
                viewModelScope.launch {
                    repository.saveCustomStream(
                        title = parsed.displayName,
                        url = parsed.rawUri,
                        subtitle = "Magnet · ${parsed.trackers.size} trackers",
                        provider = "Torrent Bridge"
                    )
                }
            }
            _pendingMagnet.value = parsed
            return false
        }

        val format = StreamFormat.detect(clean)
        val displayTitle = title.ifBlank {
            clean.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" }
        }
        if (saveToLibrary) {
            viewModelScope.launch {
                repository.saveCustomStream(
                    title = displayTitle,
                    url = clean,
                    subtitle = "${format.badge} Direct Stream",
                    provider = "Quick Play"
                )
            }
        }
        openPlayer(
            PlayerLaunchRequest(
                mediaId = "stream_${clean.hashCode().toUInt().toString(16)}",
                title = displayTitle,
                subtitle = "${format.badge} Stream",
                streamUrl = clean,
                format = format,
                isLive = format == StreamFormat.HLS && clean.contains("live", ignoreCase = true),
                mediaType = MediaType.WEB_STREAM
            )
        )
        return true
    }

    fun dismissPendingMagnet() {
        _pendingMagnet.value = null
    }

    fun playMagnetViaBridge(magnet: ParsedMagnet) {
        val bridgeUrl = uiState.value.settings.torrentBridgeUrl
        val streamUrl = magnet.buildTorrServerStreamUrl(bridgeUrl)
        _pendingMagnet.value = null
        openPlayer(
            PlayerLaunchRequest(
                mediaId = "tor_${magnet.infoHash.take(12)}",
                title = magnet.displayName,
                subtitle = "Torrent Bridge · ${magnet.infoHash.take(8)}",
                streamUrl = streamUrl,
                format = StreamFormat.AUTO,
                mediaType = MediaType.TORRENT
            )
        )
    }

    fun openWebBridge(url: String? = null) {
        _webBridgeUrl.value = url?.takeIf { it.isNotBlank() } ?: uiState.value.settings.webBridgeHomeUrl
    }

    fun savePlaybackProgress(
        request: PlayerLaunchRequest,
        positionMs: Long,
        durationMs: Long
    ) {
        if (request.isLive || durationMs <= 0L || positionMs < 2_000L) return
        val progress = positionMs.toFloat() / durationMs.toFloat()
        viewModelScope.launch {
            if (progress >= 0.96f) {
                repository.removeContinueWatching(request.mediaId)
            } else {
                repository.saveContinueWatching(
                    ContinueWatchingEntity(
                        mediaId = request.mediaId,
                        title = request.title,
                        subtitle = request.subtitle,
                        streamUrl = request.streamUrl,
                        formatName = request.format.name,
                        mediaTypeName = request.mediaType.name,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        artworkRes = request.artworkRes,
                        artworkUrl = request.artworkUrl,
                        isLive = false,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun removeContinueWatching(entry: ContinueWatchingEntity) {
        viewModelScope.launch {
            repository.removeContinueWatching(entry.mediaId)
            _feedback.tryEmit(
                UiFeedback(
                    message = "Removed \"${entry.title}\"",
                    undoEntry = entry
                )
            )
        }
    }

    fun undoRemoveContinueWatching(entry: ContinueWatchingEntity) {
        viewModelScope.launch {
            repository.restoreContinueWatching(entry)
        }
    }

    fun clearAllContinueWatching() {
        viewModelScope.launch {
            repository.clearContinueWatching()
            emitFeedback("Continue Watching cleared")
        }
    }

    fun toggleWatchlist(mediaId: String) {
        val isSaved = uiState.value.watchlistIds.contains(mediaId)
        viewModelScope.launch {
            repository.toggleWatchlist(mediaId, isSaved)
            emitFeedback(if (isSaved) "Removed from Watchlist" else "Saved to Watchlist")
        }
    }

    fun toggleLiveChannelFavorite(channel: LiveChannelEntity) {
        viewModelScope.launch {
            repository.toggleLiveChannelFavorite(channel.id, !channel.isFavorite)
        }
    }

    fun importRawM3u(rawText: String, playlistName: String) {
        viewModelScope.launch {
            repository.importRawM3u(rawText, playlistName)
                .onSuccess { count -> emitFeedback("Imported $count Live TV channels") }
                .onFailure { err -> emitFeedback(err.message ?: "Failed to parse M3U") }
        }
    }

    fun deleteLiveChannel(channel: LiveChannelEntity) {
        viewModelScope.launch {
            repository.deleteLiveChannel(channel.id)
            emitFeedback("Removed channel ${channel.name}")
        }
    }

    fun addOrSyncExtension(url: String, type: ExtensionType, customName: String?) {
        if (_isSyncingExtension.value) return
        viewModelScope.launch {
            _isSyncingExtension.value = true
            repository.addOrSyncExtension(url, type, customName)
                .onSuccess { msg -> emitFeedback(msg) }
                .onFailure { err -> emitFeedback("Sync failed: ${err.message}") }
            _isSyncingExtension.value = false
        }
    }

    fun setExtensionEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setExtensionEnabled(id, enabled)
        }
    }

    fun deleteExtension(id: String) {
        viewModelScope.launch {
            repository.deleteExtension(id)
            emitFeedback("Extension removed")
        }
    }

    fun deleteCustomMedia(id: String) {
        viewModelScope.launch {
            repository.deleteCustomMedia(id)
            emitFeedback("Removed custom stream")
        }
    }

    fun testTorrentBridge(url: String) {
        viewModelScope.launch {
            repository.settingsStore.setTorrentBridgeUrl(url)
            repository.testTorrentBridge(url)
                .onSuccess { msg -> emitFeedback("Bridge OK: $msg") }
                .onFailure { err -> emitFeedback("Bridge unreachable: ${err.message}") }
        }
    }

    fun startDownload(
        mediaId: String,
        title: String,
        subtitle: String,
        url: String,
        artworkRes: Int? = null,
        artworkUrl: String? = null
    ) {
        if (MagnetParser.isMagnetLink(url)) {
            emitFeedback("Bridge magnet via TorrServer before downloading")
            return
        }
        val format = StreamFormat.detect(url)
        if (format == StreamFormat.HLS || format == StreamFormat.DASH) {
            emitFeedback("Tip: Choose a direct MP4/MKV source for offline download")
            return
        }
        repository.startOfflineDownload(mediaId, title, subtitle, url, artworkRes, artworkUrl)
        emitFeedback("Downloading \"$title\" for offline viewing")
    }

    fun cancelDownload(download: DownloadEntity) {
        repository.cancelDownload(download.id)
        emitFeedback("Download cancelled")
    }

    fun deleteDownload(download: DownloadEntity) {
        viewModelScope.launch {
            repository.deleteDownload(download.id)
            refreshStorageUsage()
            emitFeedback("Deleted offline copy")
        }
    }

    fun playOfflineDownload(download: DownloadEntity) {
        openPlayer(
            PlayerLaunchRequest(
                mediaId = download.mediaId,
                title = download.title,
                subtitle = "Offline · ${download.formatName}",
                streamUrl = repository.getOfflineFileUri(download.localFilePath),
                format = StreamFormat.LOCAL,
                artworkRes = download.artworkRes,
                artworkUrl = download.artworkUrl,
                isOffline = true
            )
        )
    }

    fun refreshStorageUsage() {
        _storageBytes.value = repository.getDownloadsStorageBytes()
    }

    // Ad-block & Settings mutations
    fun setAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setAdBlockEnabled(enabled) }
    }

    fun setBlockTrackers(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setBlockTrackers(enabled) }
    }

    fun setBlockPopups(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setBlockPopups(enabled) }
    }

    fun setBlockCryptoMiners(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setBlockCryptoMiners(enabled) }
    }

    fun recordBlockedRequest() {
        viewModelScope.launch { repository.settingsStore.incrementBlockedCount(1L) }
    }

    fun resetBlockedCount() {
        viewModelScope.launch {
            repository.settingsStore.resetBlockedCount()
            emitFeedback("Ad-block stats reset")
        }
    }

    fun addWhitelistDomain(domain: String) {
        viewModelScope.launch {
            repository.settingsStore.addWhitelistDomain(domain)
            emitFeedback("Whitelisted $domain")
        }
    }

    fun removeWhitelistDomain(domain: String) {
        viewModelScope.launch { repository.settingsStore.removeWhitelistDomain(domain) }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch { repository.settingsStore.setDefaultPlaybackSpeed(speed) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setAutoPlayNext(enabled) }
    }

    fun setPreferHardwareDecoder(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setPreferHardwareDecoder(enabled) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setWifiOnlyDownloads(enabled) }
    }

    fun setWebBridgeHomeUrl(url: String) {
        viewModelScope.launch { repository.settingsStore.setWebBridgeHomeUrl(url) }
    }

    fun emitFeedback(message: String) {
        _feedback.tryEmit(UiFeedback(message))
    }
}
