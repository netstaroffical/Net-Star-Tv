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
import com.example.data.model.EpisodeItem
import com.example.data.model.ExtensionType
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.ParsedMagnet
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.data.model.StreamSource
import com.example.data.model.VideoPlayerEngine
import com.example.data.network.ExtensionManifestFetcher
import com.example.data.network.MagnetParser
import com.example.data.network.NetStarHttpClient
import com.example.data.network.ResolvedMetadata
import com.example.data.repository.NetStarRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UiFeedback(
    val message: String,
    val undoEntry: ContinueWatchingEntity? = null
)

data class LastFocusedTarget(
    val route: String,
    val itemId: String,
    val rowKey: String? = null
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

    private val _webBridgeUrl = MutableStateFlow("https://duckduckgo.com/")
    val webBridgeUrl: StateFlow<String> = _webBridgeUrl.asStateFlow()
    private val _webBridgeAutoSniff = MutableStateFlow(false)
    val webBridgeAutoSniff: StateFlow<Boolean> = _webBridgeAutoSniff.asStateFlow()

    private val _liveTvSearchQuery = MutableStateFlow("")
    val liveTvSearchQuery: StateFlow<String> = _liveTvSearchQuery.asStateFlow()

    private val _liveTvSelectedCategory = MutableStateFlow("All")
    val liveTvSelectedCategory: StateFlow<String> = _liveTvSelectedCategory.asStateFlow()

    private var hasStartedInitialSync = false

    private val _resolvedAddonStreams = MutableStateFlow<List<StreamSource>>(emptyList())
    val resolvedAddonStreams: StateFlow<List<StreamSource>> = _resolvedAddonStreams.asStateFlow()

    private val _isResolvingStreams = MutableStateFlow(false)
    val isResolvingStreams: StateFlow<Boolean> = _isResolvingStreams.asStateFlow()

    private val _resolvedItemMeta = MutableStateFlow<ResolvedMetadata?>(null)
    val resolvedItemMeta: StateFlow<ResolvedMetadata?> = _resolvedItemMeta.asStateFlow()

    private val _resolvedSeriesDescription = MutableStateFlow<String?>(null)
    val resolvedSeriesDescription: StateFlow<String?> = _resolvedSeriesDescription.asStateFlow()

    private val _resolvedSeriesEpisodes = MutableStateFlow<List<EpisodeItem>>(emptyList())
    val resolvedSeriesEpisodes: StateFlow<List<EpisodeItem>> = _resolvedSeriesEpisodes.asStateFlow()

    private val _isLoadingEpisodes = MutableStateFlow(false)
    val isLoadingEpisodes: StateFlow<Boolean> = _isLoadingEpisodes.asStateFlow()

    private val _seriesMetadataError = MutableStateFlow<String?>(null)
    val seriesMetadataError: StateFlow<String?> = _seriesMetadataError.asStateFlow()

    private val _resolvingEpisodeId = MutableStateFlow<String?>(null)
    val resolvingEpisodeId: StateFlow<String?> = _resolvingEpisodeId.asStateFlow()

    private val _globalSearchResults = MutableStateFlow<List<MediaItem>>(emptyList())
    val globalSearchResults: StateFlow<List<MediaItem>> = _globalSearchResults.asStateFlow()

    private val _isGlobalSearching = MutableStateFlow(false)
    val isGlobalSearching: StateFlow<Boolean> = _isGlobalSearching.asStateFlow()

    private val _globalSearchErrorCount = MutableStateFlow(0)
    val globalSearchErrorCount: StateFlow<Int> = _globalSearchErrorCount.asStateFlow()

    private var globalSearchJob: kotlinx.coroutines.Job? = null

    private val _lastSyncedAtMs = MutableStateFlow(0L)
    val lastSyncedAtMs: StateFlow<Long> = _lastSyncedAtMs.asStateFlow()

    private val _loadingMoreRows = MutableStateFlow<Set<String>>(emptySet())
    val loadingMoreRows: StateFlow<Set<String>> = _loadingMoreRows.asStateFlow()

    private val _exhaustedRows = MutableStateFlow<Set<String>>(emptySet())
    val exhaustedRows: StateFlow<Set<String>> = _exhaustedRows.asStateFlow()

    private val _backupSummary = MutableStateFlow(com.example.data.local.AccountBackupSummary())
    val backupSummary: StateFlow<com.example.data.local.AccountBackupSummary> = _backupSummary.asStateFlow()

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _lastFocusedTarget = MutableStateFlow<LastFocusedTarget?>(null)
    val lastFocusedTarget: StateFlow<LastFocusedTarget?> = _lastFocusedTarget.asStateFlow()

    private val _lastFocusedByRoute = mutableMapOf<String, LastFocusedTarget>()

    private val _pendingFocusRestore = MutableStateFlow<LastFocusedTarget?>(null)
    val pendingFocusRestore: StateFlow<LastFocusedTarget?> = _pendingFocusRestore.asStateFlow()

    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<UiFeedback> = _feedback.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.settings.collect { s ->
                NetStarHttpClient.configure(
                    dohEnabled = s.dohEnabled,
                    dohEndpoint = s.dohProviderUrl,
                    httpsOnlyLinks = s.httpsOnlyLinks
                )
            }
        }
        viewModelScope.launch {
            repository.ensureSeeded()
            val initialSettings = repository.settings.first()
            NetStarHttpClient.configure(
                dohEnabled = initialSettings.dohEnabled,
                dohEndpoint = initialSettings.dohProviderUrl,
                httpsOnlyLinks = initialSettings.httpsOnlyLinks
            )
            refreshStorageUsage()
            // Heavy addon syncing & M3U parsing is deferred until the splash screen finishes
            // so Android TV and mobile splash videos play smoothly without lag.
        }
    }

    fun startInitialSyncIfNeeded() {
        if (hasStartedInitialSync) return
        hasStartedInitialSync = true
        syncAllEnabledSources(showFeedback = false)
    }

    fun setLiveTvSearchQuery(query: String) {
        _liveTvSearchQuery.value = query
    }

    fun setLiveTvSelectedCategory(category: String) {
        _liveTvSelectedCategory.value = category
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

    fun syncAllEnabledSources(showFeedback: Boolean = true) {
        if (_isSyncingExtension.value) return
        viewModelScope.launch {
            _isSyncingExtension.value = true
            val currentSettings = repository.settings.first()
            NetStarHttpClient.configure(
                dohEnabled = currentSettings.dohEnabled,
                dohEndpoint = currentSettings.dohProviderUrl,
                httpsOnlyLinks = currentSettings.httpsOnlyLinks
            )
            val summary = runCatching {
                repository.syncAllEnabledSources(includeBridges = currentSettings.autoUpdateReposEnabled)
            }.getOrElse { "Sync failed: ${it.message}" }
            _lastSyncedAtMs.value = System.currentTimeMillis()
            _exhaustedRows.value = emptySet()
            _isSyncingExtension.value = false
            if (showFeedback) {
                emitFeedback(summary)
            }
        }
    }

    fun loadMoreForRow(sectionKey: String, catalogName: String?, currentCount: Int) {
        if (sectionKey in _loadingMoreRows.value) return
        viewModelScope.launch {
            _loadingMoreRows.value = _loadingMoreRows.value + sectionKey
            val result = if (catalogName != null) {
                repository.loadMoreForCatalog(catalogName, currentCount)
            } else {
                repository.loadMoreForSmartRow()
            }
            result.onSuccess { (added, hasMore) ->
                if (!hasMore || added == 0) {
                    _exhaustedRows.value = _exhaustedRows.value + sectionKey
                }
                val label = catalogName ?: "Home"
                emitFeedback(
                    if (added > 0) "Added $added more title${if (added == 1) "" else "s"} to $label"
                    else "All available titles loaded for $label"
                )
            }.onFailure { err ->
                emitFeedback("Couldn't load more: ${err.message?.take(48) ?: "network error"}")
            }
            _loadingMoreRows.value = _loadingMoreRows.value - sectionKey
        }
    }

    fun onAppResumed() {
        val autoReload = uiState.value.settings.autoReloadEnabled
        val elapsed = System.currentTimeMillis() - _lastSyncedAtMs.value
        if (autoReload && elapsed >= AUTO_RELOAD_INTERVAL_MS) {
            syncAllEnabledSources(showFeedback = false)
        }
    }

    fun findMedia(mediaId: String): MediaItem? {
        val custom = uiState.value.customMedia.firstOrNull { it.id == mediaId } ?: return null
        return repository.customMediaToDomain(custom)
    }

    fun loadStreamsForItem(item: MediaItem) {
        val typeLower = item.stremioType?.trim()?.lowercase().orEmpty()
        val isSeries = item.type == MediaType.SERIES ||
            typeLower == "series" ||
            typeLower == "tv" ||
            typeLower == "show" ||
            typeLower == "anime" ||
            item.episodes.isNotEmpty() ||
            Regex("""\b(season\s*\d+|s\d{1,2})\b""", RegexOption.IGNORE_CASE).containsMatchIn(item.title)
        val stremioType = item.stremioType?.takeIf { it.isNotBlank() }
            ?: if (isSeries) "series" else "movie"

        viewModelScope.launch {
            _isResolvingStreams.value = !isSeries
            _isLoadingEpisodes.value = isSeries
            _seriesMetadataError.value = null
            _resolvedAddonStreams.value = emptyList()
            _resolvedItemMeta.value = null
            _resolvedSeriesDescription.value = null
            _resolvedSeriesEpisodes.value = emptyList()

            // 1. Always fetch metadata (title, poster, banner, seasons, episodes) strictly from AIOMetadata
            var aioFetchFailed: String? = null
            val aioMeta = runCatching {
                repository.fetchMetadataFromAio(
                    stremioType = stremioType,
                    stremioId = item.stremioId,
                    titleHint = item.title,
                    yearHint = item.year,
                    isSeries = isSeries
                )
            }.getOrElse { err ->
                aioFetchFailed = err.message?.take(64) ?: "AIOMetadata unreachable"
                ResolvedMetadata()
            }

            _resolvedItemMeta.value = aioMeta
            _resolvedSeriesDescription.value = aioMeta.description
            _resolvedSeriesEpisodes.value = aioMeta.episodes
            if (isSeries && aioMeta.episodes.isEmpty()) {
                _seriesMetadataError.value = aioFetchFailed
                    ?: "Could not load season and episode list from AIOMetadata. Tap Retry to try again."
            }
            _isLoadingEpisodes.value = false

            // 2. For movies, query CNCVerse Bridge strictly for playable stream URLs.
            //    For series, do NOT query CNCVerse yet — wait until the user taps a specific episode!
            if (!isSeries) {
                val targetId = aioMeta.matchedMetaId?.takeIf { it.isNotBlank() }
                    ?: item.stremioId.orEmpty()
                val fallbackIds = listOfNotNull(item.stremioId, aioMeta.matchedMetaId)
                    .filter { it.isNotBlank() && it != targetId }
                    .distinct()
                val streams = runCatching {
                    repository.resolveStremioStreams(
                        stremioType = aioMeta.matchedMetaType?.takeIf { it.isNotBlank() } ?: stremioType,
                        stremioId = targetId,
                        preferredBaseUrl = item.addonBaseUrl,
                        titleHint = aioMeta.title?.takeIf { it.isNotBlank() } ?: item.title,
                        yearHint = aioMeta.year?.takeIf { it.isNotBlank() } ?: item.year,
                        fallbackIds = fallbackIds
                    )
                }.getOrDefault(emptyList())
                _resolvedAddonStreams.value = streams
            }
            _isResolvingStreams.value = false
        }
    }

    fun playEpisode(
        seriesItem: MediaItem,
        episode: EpisodeItem,
        preferredEngine: VideoPlayerEngine
    ) {
        val meta = _resolvedItemMeta.value
        val currentSeriesEpisodes = if (_resolvedSeriesEpisodes.value.isNotEmpty()) {
            _resolvedSeriesEpisodes.value
        } else {
            seriesItem.episodes
        }
        val resolvedTitle = meta?.title?.takeIf { it.isNotBlank() } ?: seriesItem.title
        val resolvedArtworkUrl = meta?.backdropUrl ?: meta?.posterUrl
            ?: seriesItem.backdropUrl ?: seriesItem.posterUrl
        val resolvedStremioId = meta?.matchedMetaId?.takeIf { it.isNotBlank() } ?: seriesItem.stremioId
        val resolvedYear = meta?.year?.takeIf { it.isNotBlank() } ?: seriesItem.year
        val fallbackSeriesIds = listOfNotNull(seriesItem.stremioId, meta?.matchedMetaId)
            .filter { it.isNotBlank() }
            .distinct()

        launchEpisodePlayback(
            seriesItemId = seriesItem.id,
            seriesTitle = resolvedTitle,
            seriesAddonBaseUrl = seriesItem.addonBaseUrl,
            seriesStremioType = meta?.matchedMetaType?.takeIf { it.isNotBlank() }
                ?: seriesItem.stremioType?.takeIf { it.isNotBlank() }
                ?: "series",
            seriesStremioId = resolvedStremioId,
            seriesYear = resolvedYear,
            fallbackSeriesIds = fallbackSeriesIds,
            seriesArtworkRes = seriesItem.backdropRes ?: seriesItem.posterRes,
            seriesArtworkUrl = resolvedArtworkUrl,
            seriesEpisodes = currentSeriesEpisodes,
            episode = episode,
            preferredEngine = preferredEngine
        )
    }

    fun switchPlayerEpisode(episode: EpisodeItem) {
        val currentReq = _activePlayerRequest.value ?: return
        val seriesId = currentReq.seriesItemId ?: currentReq.mediaId.substringBefore("_ep_")
        val seriesTitle = currentReq.seriesTitle ?: currentReq.title.substringBefore(" · S")
        val stremioType = currentReq.seriesStremioType ?: "series"
        val fallbackSeriesIds = listOfNotNull(
            currentReq.seriesStremioId,
            _resolvedItemMeta.value?.matchedMetaId
        ).filter { it.isNotBlank() }.distinct()
        launchEpisodePlayback(
            seriesItemId = seriesId,
            seriesTitle = seriesTitle,
            seriesAddonBaseUrl = currentReq.seriesAddonBaseUrl,
            seriesStremioType = stremioType,
            seriesStremioId = currentReq.seriesStremioId,
            seriesYear = currentReq.seriesYear,
            fallbackSeriesIds = fallbackSeriesIds,
            seriesArtworkRes = currentReq.artworkRes,
            seriesArtworkUrl = currentReq.artworkUrl,
            seriesEpisodes = currentReq.seriesEpisodes,
            episode = episode,
            preferredEngine = currentReq.preferredEngine
        )
    }

    private fun launchEpisodePlayback(
        seriesItemId: String,
        seriesTitle: String,
        seriesAddonBaseUrl: String?,
        seriesStremioType: String,
        seriesStremioId: String?,
        seriesYear: String?,
        fallbackSeriesIds: List<String>,
        seriesArtworkRes: Int?,
        seriesArtworkUrl: String?,
        seriesEpisodes: List<EpisodeItem>,
        episode: EpisodeItem,
        preferredEngine: VideoPlayerEngine
    ) {
        if (episode.sources.isNotEmpty()) {
            val primary = episode.sources.first()
            val cleanUrl = primary.url.trim()
            if (MagnetParser.isMagnetLink(cleanUrl)) {
                playDirectOrMagnet(cleanUrl, "$seriesTitle S${episode.season}E${episode.number}")
            } else {
                val normalized = NetStarHttpClient.normalizeStreamOrAddonUrl(cleanUrl)
                openPlayer(
                    PlayerLaunchRequest(
                        mediaId = "${seriesItemId}_ep_${episode.id}",
                        title = "$seriesTitle · S${episode.season}E${episode.number}",
                        subtitle = episode.title,
                        streamUrl = normalized,
                        format = StreamFormat.detect(normalized),
                        isLive = false,
                        artworkRes = seriesArtworkRes,
                        artworkUrl = episode.thumbnailUrl ?: seriesArtworkUrl,
                        mediaType = MediaType.EPISODE,
                        subtitleUrl = primary.subtitleUrl,
                        alternateSources = episode.sources,
                        preferredEngine = preferredEngine,
                        headers = primary.headers,
                        drmLicenseType = primary.drmLicenseType,
                        drmLicenseKey = primary.drmLicenseKey,
                        seriesItemId = seriesItemId,
                        seriesTitle = seriesTitle,
                        seriesAddonBaseUrl = seriesAddonBaseUrl,
                        seriesStremioType = seriesStremioType,
                        seriesEpisodes = seriesEpisodes,
                        currentEpisodeId = episode.id,
                        seriesStremioId = seriesStremioId,
                        seriesYear = seriesYear
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _resolvingEpisodeId.value = episode.id
            emitFeedback("Fetching S${episode.season}E${episode.number} stream from CNCVerse Bridge...")
            val episodeFallbackIds = buildList {
                fallbackSeriesIds.forEach { sid ->
                    add("$sid:${episode.season}:${episode.number}")
                    add(sid)
                }
            }.filter { it.isNotBlank() && it != episode.id }.distinct()
            val resolved = runCatching {
                repository.resolveStremioStreams(
                    stremioType = seriesStremioType,
                    stremioId = episode.id,
                    preferredBaseUrl = seriesAddonBaseUrl,
                    titleHint = seriesTitle,
                    season = episode.season,
                    episode = episode.number,
                    yearHint = seriesYear,
                    fallbackIds = episodeFallbackIds
                )
            }.getOrDefault(emptyList())
            _resolvingEpisodeId.value = null

            val primary = resolved.firstOrNull()
            if (primary == null) {
                emitFeedback("No streams available for S${episode.season}E${episode.number}")
                return@launch
            }
            val cleanUrl = primary.url.trim()
            if (MagnetParser.isMagnetLink(cleanUrl)) {
                playDirectOrMagnet(cleanUrl, "$seriesTitle S${episode.season}E${episode.number}")
            } else {
                val normalized = NetStarHttpClient.normalizeStreamOrAddonUrl(cleanUrl)
                openPlayer(
                    PlayerLaunchRequest(
                        mediaId = "${seriesItemId}_ep_${episode.id}",
                        title = "$seriesTitle · S${episode.season}E${episode.number}",
                        subtitle = "${episode.title} · ${primary.quality}",
                        streamUrl = normalized,
                        format = StreamFormat.detect(normalized),
                        isLive = false,
                        artworkRes = seriesArtworkRes,
                        artworkUrl = episode.thumbnailUrl ?: seriesArtworkUrl,
                        mediaType = MediaType.EPISODE,
                        subtitleUrl = primary.subtitleUrl,
                        alternateSources = resolved,
                        preferredEngine = preferredEngine,
                        headers = primary.headers,
                        drmLicenseType = primary.drmLicenseType,
                        drmLicenseKey = primary.drmLicenseKey,
                        seriesItemId = seriesItemId,
                        seriesTitle = seriesTitle,
                        seriesAddonBaseUrl = seriesAddonBaseUrl,
                        seriesStremioType = seriesStremioType,
                        seriesEpisodes = seriesEpisodes,
                        currentEpisodeId = episode.id,
                        seriesStremioId = seriesStremioId,
                        seriesYear = seriesYear
                    )
                )
            }
        }
    }

    fun clearResolvedStreams() {
        _resolvedAddonStreams.value = emptyList()
        _resolvedItemMeta.value = null
        _resolvedSeriesDescription.value = null
        _resolvedSeriesEpisodes.value = emptyList()
        _seriesMetadataError.value = null
        _isLoadingEpisodes.value = false
        _resolvingEpisodeId.value = null
        _isResolvingStreams.value = false
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        globalSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _globalSearchResults.value = emptyList()
            _isGlobalSearching.value = false
            _globalSearchErrorCount.value = 0
            return
        }
        globalSearchJob = viewModelScope.launch {
            _isGlobalSearching.value = true
            kotlinx.coroutines.delay(350L)
            val result = runCatching { repository.searchGlobalCatalogs(trimmed) }
                .getOrElse { com.example.data.network.GlobalSearchResult(failedSourceCount = 1) }
            val mapped = result.items.map { repository.customMediaToDomain(it) }
            // Keep search results clickable into DetailScreen via in-memory lookup
            _globalSearchCache.value = (_globalSearchCache.value + mapped.associateBy { it.id })
            _globalSearchResults.value = mapped
            _globalSearchErrorCount.value = result.failedSourceCount
            _isGlobalSearching.value = false
        }
    }

    private val _globalSearchCache = MutableStateFlow<Map<String, MediaItem>>(emptyMap())

    fun findMediaIncludingSearch(mediaId: String): MediaItem? {
        findMedia(mediaId)?.let { return it }
        return _globalSearchCache.value[mediaId]
    }

    fun setHomeFilter(filter: String) {
        _selectedHomeFilter.value = filter
    }

    fun saveFocusedTarget(route: String, itemId: String, rowKey: String? = null) {
        val target = LastFocusedTarget(route = route, itemId = itemId, rowKey = rowKey)
        _lastFocusedTarget.value = target
        _lastFocusedByRoute[route] = target
    }

    fun getLastFocusedForRoute(route: String): LastFocusedTarget? = _lastFocusedByRoute[route]

    fun triggerFocusRestoreOnPlayerExit() {
        _pendingFocusRestore.value = _lastFocusedTarget.value
    }

    fun triggerFocusRestoreForRoute(route: String): Boolean {
        val saved = _lastFocusedByRoute[route] ?: return false
        _pendingFocusRestore.value = saved
        return true
    }

    fun consumeFocusRestore(route: String, itemId: String) {
        val current = _pendingFocusRestore.value
        if (current != null && current.route == route && current.itemId == itemId) {
            _pendingFocusRestore.value = null
        }
    }

    fun openPlayer(request: PlayerLaunchRequest) {
        _activePlayerRequest.value = request
    }

    fun clearActivePlayer() {
        _activePlayerRequest.value = null
    }

    /**
     * Smart Click Behavior:
     * - Items with missing/blank description, non-series, and a direct stream URL (e.g. Castle TV)
     *   launch directly into the video player without opening DetailScreen.
     * - Items with description/metadata, series/episodes, or no direct stream URL open DetailScreen first.
     */
    fun handleMediaItemClick(item: MediaItem, onOpenDetail: (String) -> Unit) {
        val isFromCncVerse = ExtensionManifestFetcher.isCncVerseBridge("${item.providerName} ${item.addonBaseUrl.orEmpty()}")
        val looksLikeSeries = item.type == MediaType.SERIES ||
            Regex("""\b(season\s*\d+|s\d{1,2}\s*e\d{1,2}|s\d{1,2})\b""", RegexOption.IGNORE_CASE).containsMatchIn(item.title)
        if (item.isDirectPlayCandidate && !(isFromCncVerse && looksLikeSeries)) {
            val primarySource = item.sources.first()
            val rawUrl = primarySource.url.trim()
            if (MagnetParser.isMagnetLink(rawUrl)) {
                playDirectOrMagnet(rawUrl, item.title)
            } else {
                val normalizedUrl = NetStarHttpClient.normalizeStreamOrAddonUrl(rawUrl)
                val format = StreamFormat.detect(normalizedUrl)
                openPlayer(
                    PlayerLaunchRequest(
                        mediaId = item.id,
                        title = item.title,
                        subtitle = item.subtitle.ifBlank { "${item.catalogName} · ${primarySource.quality}" },
                        streamUrl = normalizedUrl,
                        format = format,
                        isLive = false,
                        artworkRes = item.backdropRes ?: item.posterRes,
                        artworkUrl = item.backdropUrl ?: item.posterUrl,
                        mediaType = item.type,
                        subtitleUrl = primarySource.subtitleUrl,
                        alternateSources = item.sources,
                        headers = primarySource.headers,
                        drmLicenseType = primarySource.drmLicenseType,
                        drmLicenseKey = primarySource.drmLicenseKey
                    )
                )
            }
        } else {
            onOpenDetail(item.id)
        }
    }

    /**
     * Plays a Live TV channel directly. If the channel uses a deferred CNCVerse/Stremio
     * stream marker (netstar-stream://), resolves the playable URL first then opens the player
     * with any ClearKey DRM license info and HTTP headers attached.
     */
    fun playLiveChannelRequest(request: PlayerLaunchRequest) {
        if (ExtensionManifestFetcher.isResolveMarker(request.streamUrl)) {
            viewModelScope.launch {
                emitFeedback("Connecting to ${request.title}...")
                repository.resolveLiveChannelStream(request.streamUrl)
                    .onSuccess { source ->
                        val normalizedUrl = NetStarHttpClient.normalizeStreamOrAddonUrl(source.url)
                        val mergedHeaders = request.headers + source.headers
                        openPlayer(
                            request.copy(
                                streamUrl = normalizedUrl,
                                format = StreamFormat.detect(normalizedUrl),
                                subtitleUrl = source.subtitleUrl,
                                alternateSources = listOf(source),
                                headers = mergedHeaders,
                                drmLicenseType = source.drmLicenseType ?: request.drmLicenseType,
                                drmLicenseKey = source.drmLicenseKey ?: request.drmLicenseKey
                            )
                        )
                    }
                    .onFailure { err ->
                        emitFeedback("Channel unavailable: ${err.message ?: "no stream found"}")
                    }
            }
        } else {
            val normalizedUrl = NetStarHttpClient.normalizeStreamOrAddonUrl(request.streamUrl)
            openPlayer(
                request.copy(
                    streamUrl = normalizedUrl,
                    format = StreamFormat.detect(normalizedUrl)
                )
            )
        }
    }

    fun playDirectOrMagnet(
        rawUrl: String,
        title: String = "",
        saveToLibrary: Boolean = true,
        headers: Map<String, String> = emptyMap(),
        preferredEngine: VideoPlayerEngine = VideoPlayerEngine.AUTO
    ): Boolean {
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
                        provider = "Torrent Bridge",
                        catalogName = "Torrents"
                    )
                }
            }
            _pendingMagnet.value = parsed
            return false
        }

        val normalizedUrl = NetStarHttpClient.normalizeStreamOrAddonUrl(clean)
        val format = StreamFormat.detect(normalizedUrl)
        val cleanHeaders = com.example.data.model.StreamHeaderUtils.sanitizeHeaders(headers)
        val displayTitle = title.ifBlank {
            normalizedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" }
        }
        if (saveToLibrary) {
            viewModelScope.launch {
                repository.saveCustomStream(
                    title = displayTitle,
                    url = normalizedUrl,
                    subtitle = "${format.badge} Direct Stream",
                    provider = "Quick Play",
                    catalogName = "Custom Streams"
                )
            }
        }
        openPlayer(
            PlayerLaunchRequest(
                mediaId = "stream_${normalizedUrl.hashCode().toUInt().toString(16)}",
                title = displayTitle,
                subtitle = "${format.badge} Stream",
                streamUrl = normalizedUrl,
                format = format,
                isLive = format == StreamFormat.HLS && normalizedUrl.contains("live", ignoreCase = true),
                mediaType = MediaType.WEB_STREAM,
                headers = cleanHeaders,
                preferredEngine = when {
                    preferredEngine != VideoPlayerEngine.AUTO -> preferredEngine
                    format == StreamFormat.HLS && cleanHeaders.isNotEmpty() -> VideoPlayerEngine.EXO_PLAYER
                    else -> VideoPlayerEngine.AUTO
                }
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

    fun openWebBridge(url: String? = null, autoSniffToPlayer: Boolean = false) {
        _webBridgeUrl.value = url?.takeIf { it.isNotBlank() } ?: "about:home"
        _webBridgeAutoSniff.value = autoSniffToPlayer
    }

    fun clearWebBridgeAutoSniff() {
        _webBridgeAutoSniff.value = false
    }

    fun getCatalogDescriptor(catalogName: String) =
        repository.getCatalogDescriptors()[catalogName.trim().lowercase()]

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
            emitFeedback(if (isSaved) "Removed from Favorites" else "Saved to Favorites")
        }
    }

    fun toggleLiveChannelFavorite(channel: LiveChannelEntity) {
        viewModelScope.launch {
            repository.toggleLiveChannelFavorite(channel.id, !channel.isFavorite)
            emitFeedback(if (channel.isFavorite) "Removed from Favorites" else "Added ${channel.name} to Favorites")
        }
    }

    fun importRawM3u(rawText: String, playlistName: String, catalogName: String = "") {
        viewModelScope.launch {
            repository.importRawM3u(rawText, playlistName, catalogName)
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

    fun restoreLiveChannel(channel: LiveChannelEntity) {
        viewModelScope.launch {
            repository.restoreLiveChannel(channel)
            emitFeedback("Restored ${channel.name}")
        }
    }

    suspend fun resolveLiveChannelForPlayer(channel: LiveChannelEntity): Result<StreamSource> {
        return if (ExtensionManifestFetcher.isResolveMarker(channel.streamUrl)) {
            repository.resolveLiveChannelStream(channel.streamUrl)
        } else {
            val normalizedUrl = NetStarHttpClient.normalizeStreamOrAddonUrl(channel.streamUrl)
            Result.success(
                StreamSource(
                    id = channel.id,
                    label = channel.name,
                    url = normalizedUrl,
                    quality = channel.quality,
                    format = StreamFormat.detect(normalizedUrl),
                    headers = com.example.data.model.StreamHeaderUtils.decodeHeaders(channel.headersJson),
                    drmLicenseType = channel.drmLicenseType,
                    drmLicenseKey = channel.drmLicenseKey
                )
            )
        }
    }

    fun addOrSyncExtension(
        url: String,
        type: ExtensionType,
        customName: String?,
        catalogName: String? = null
    ) {
        if (_isSyncingExtension.value) return
        viewModelScope.launch {
            _isSyncingExtension.value = true
            repository.addOrSyncExtension(url, type, customName, catalogName)
                .onSuccess { msg -> emitFeedback(msg) }
                .onFailure { err -> emitFeedback(err.message ?: "Sync failed") }
            _lastSyncedAtMs.value = System.currentTimeMillis()
            _isSyncingExtension.value = false
        }
    }

    fun setExtensionEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setExtensionEnabled(id, enabled)
            syncAllEnabledSources(showFeedback = false)
        }
    }

    fun deleteExtension(id: String) {
        viewModelScope.launch {
            repository.deleteExtension(id)
            emitFeedback("Extension removed")
            syncAllEnabledSources(showFeedback = false)
        }
    }

    fun deleteCustomMedia(id: String) {
        viewModelScope.launch {
            repository.deleteCustomMedia(id)
            emitFeedback("Removed catalog item")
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
            emitFeedback("Open magnet links with an external torrent app to download")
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

    fun setProfileName(name: String) {
        viewModelScope.launch {
            val activeId = uiState.value.settings.activeProfileId
            repository.settingsStore.updateProfile(activeId, name)
            emitFeedback("Profile updated")
        }
    }

    fun selectProfile(profileId: String) {
        viewModelScope.launch {
            repository.settingsStore.selectProfile(profileId)
        }
    }

    fun addProfile(name: String) {
        viewModelScope.launch {
            repository.settingsStore.addProfile(name)
            emitFeedback("Created profile \"${name.trim()}\"")
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            val deleted = repository.settingsStore.deleteProfile(profileId)
            emitFeedback(if (deleted) "Profile deleted" else "Keep at least one profile")
        }
    }

    fun updateProfileAvatar(profileId: String, avatarPath: String?) {
        viewModelScope.launch {
            repository.settingsStore.updateProfileAvatar(profileId, avatarPath)
            emitFeedback(if (avatarPath != null) "Profile photo updated" else "Profile photo removed")
        }
    }

    fun setPreferredPlayerEngine(engine: VideoPlayerEngine) {
        viewModelScope.launch {
            repository.settingsStore.setPreferredPlayerEngine(engine)
            emitFeedback("Default player: ${engine.label}")
        }
    }

    fun setDefaultAudioBoostPercent(percent: Int) {
        viewModelScope.launch {
            repository.settingsStore.setDefaultAudioBoostPercent(percent)
        }
    }

    fun setAutoReloadEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setAutoReloadEnabled(enabled)
            emitFeedback(if (enabled) "Auto-reload enabled" else "Auto-reload paused")
        }
    }

    fun setAutoUpdateReposEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setAutoUpdateReposEnabled(enabled)
            emitFeedback(
                if (enabled) "Auto-update bridges & repos enabled"
                else "Auto-update bridges & repos paused"
            )
        }
    }

    fun setDohEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setDohEnabled(enabled)
            emitFeedback(if (enabled) "DNS-over-HTTPS (DoH) enabled" else "DNS-over-HTTPS disabled")
        }
    }

    fun setDohProviderUrl(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) {
            emitFeedback("DoH endpoint must start with https://")
            return
        }
        viewModelScope.launch {
            repository.settingsStore.setDohProviderUrl(clean)
            emitFeedback("DoH provider updated")
        }
    }

    fun setHttpsOnlyLinks(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setHttpsOnlyLinks(enabled)
            emitFeedback(if (enabled) "HTTPS-only links enforced" else "HTTP & HTTPS links allowed")
        }
    }

    fun setPreferredVpnPackage(packageName: String) {
        viewModelScope.launch {
            repository.settingsStore.setPreferredVpnPackage(packageName)
            emitFeedback("Preferred VPN saved")
        }
    }

    fun setThemePresetName(presetName: String) {
        viewModelScope.launch {
            repository.settingsStore.setThemePresetName(presetName)
        }
    }

    fun setThemeModeName(modeName: String) {
        viewModelScope.launch {
            repository.settingsStore.setThemeModeName(modeName)
        }
    }

    fun setHomeSectionOrder(order: List<String>) {
        viewModelScope.launch {
            repository.settingsStore.setHomeSectionOrder(order)
        }
    }

    fun resetHomeSectionOrder() {
        viewModelScope.launch {
            repository.settingsStore.setHomeSectionOrder(emptyList())
            emitFeedback("Home section order reset")
        }
    }

    fun setForceTvMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setForceTvMode(enabled)
            emitFeedback(
                if (enabled) "Force TV Mode ON — sidebar & D-pad focus rings active"
                else "Force TV Mode OFF — normal mobile layout"
            )
        }
    }

    fun refreshBackupSummary() {
        viewModelScope.launch {
            _backupSummary.value = runCatching { repository.getAccountBackupSummary() }
                .getOrDefault(com.example.data.local.AccountBackupSummary())
        }
    }

    fun exportBackupToUri(context: android.content.Context, uri: android.net.Uri) {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            val res = runCatching {
                val json = repository.exportAccountBackupJson()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: throw IllegalStateException("Could not open destination file")
                }
            }
            _backupSummary.value = runCatching { repository.getAccountBackupSummary() }
                .getOrDefault(_backupSummary.value)
            _isBackupBusy.value = false
            res.onSuccess {
                emitFeedback("Account backup saved successfully")
            }.onFailure { err ->
                emitFeedback("Backup failed: ${err.message?.take(60) ?: "unknown error"}")
            }
        }
    }

    fun restoreBackupFromUri(context: android.content.Context, uri: android.net.Uri) {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            val res = runCatching {
                val rawJson = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("Could not read selected file")
                }
                repository.restoreAccountBackupJson(rawJson).getOrThrow()
            }
            _backupSummary.value = runCatching { repository.getAccountBackupSummary() }
                .getOrDefault(_backupSummary.value)
            _isBackupBusy.value = false
            res.onSuccess { counts ->
                emitFeedback(
                    "Restored ${counts.movieFavorites} movie favs, ${counts.liveFavorites} live favs, " +
                        "${counts.deletedChannels} deleted, ${counts.speedDialShortcuts} speed dial, " +
                        "${counts.addons} add-ons, ${counts.profiles} profile(s)"
                )
                syncAllEnabledSources(showFeedback = false)
            }.onFailure { err ->
                emitFeedback("Restore failed: ${err.message?.take(60) ?: "invalid backup file"}")
            }
        }
    }

    fun saveQuickLocalBackup() {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            val res = repository.saveQuickLocalBackup()
            _backupSummary.value = runCatching { repository.getAccountBackupSummary() }
                .getOrDefault(_backupSummary.value)
            _isBackupBusy.value = false
            res.onSuccess {
                emitFeedback("Saved local backup copy to device storage")
            }.onFailure { err ->
                emitFeedback("Local backup failed: ${err.message?.take(60) ?: "storage error"}")
            }
        }
    }

    fun restoreQuickLocalBackup() {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            val res = repository.restoreQuickLocalBackup()
            _backupSummary.value = runCatching { repository.getAccountBackupSummary() }
                .getOrDefault(_backupSummary.value)
            _isBackupBusy.value = false
            res.onSuccess { counts ->
                emitFeedback(
                    "Restored ${counts.movieFavorites} movie favs, ${counts.liveFavorites} live favs, " +
                        "${counts.deletedChannels} deleted, ${counts.speedDialShortcuts} speed dial, " +
                        "${counts.addons} add-ons, ${counts.profiles} profile(s)"
                )
                syncAllEnabledSources(showFeedback = false)
            }.onFailure { err ->
                emitFeedback("Restore failed: ${err.message?.take(60) ?: "no backup found"}")
            }
        }
    }

    fun emitFeedback(message: String) {
        _feedback.tryEmit(UiFeedback(message))
    }

    companion object {
        const val AUTO_RELOAD_INTERVAL_MS = 6L * 60L * 60L * 1000L
    }
}
