package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.local.LiveChannelEntity
import com.example.data.model.AspectRatioMode
import com.example.data.model.ClearKeyUtils
import com.example.data.model.EpisodeItem
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.data.model.StreamHeaderUtils
import com.example.data.model.StreamSource
import com.example.data.model.VideoPlayerEngine
import com.example.ui.components.LiveChannelSidebarOverlay
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.data.model.VideoQualityPreset
import com.example.data.network.NetStarHttpClient
import com.example.ui.components.AudioBoosterDialog
import com.example.ui.components.FormatBadge
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.MultiAudioSubtitleDialog
import com.example.ui.components.ScreenFitDialog
import com.example.ui.components.SimpleTrackOption
import com.example.ui.components.SourcesAndEngineDialog
import com.example.ui.components.VideoQualityDialog
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.math.abs
import kotlin.math.roundToInt
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

private const val MAX_AUTO_RETRIES = 3

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PlayerScreen(
    request: PlayerLaunchRequest,
    defaultSpeed: Float,
    defaultEngine: VideoPlayerEngine,
    defaultAudioBoostPercent: Int,
    preferHardwareDecoder: Boolean,
    onAudioBoostChanged: (Int) -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onSwitchEpisode: (EpisodeItem) -> Unit = {},
    liveChannels: List<LiveChannelEntity> = emptyList(),
    onToggleLiveChannelFavorite: (LiveChannelEntity) -> Unit = {},
    onDeleteLiveChannel: (LiveChannelEntity) -> Unit = {},
    onUndoDeleteLiveChannel: (LiveChannelEntity) -> Unit = {},
    onResolveLiveChannel: suspend (LiveChannelEntity) -> Result<StreamSource> = {
        Result.failure(UnsupportedOperationException("Channel resolver not attached"))
    },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val coroutineScope = rememberCoroutineScope()

    // Resolve starting engine:
    // - ClearKey DRM or DASH (.mpd) streams MUST use Media3 ExoPlayer.
    // - Live TV defaults to ExoPlayer.
    // - Normal non-DRM VOD/torrent streams keep LibVLC when Auto is selected.
    val sanitizedInitialHeaders = remember(request.headers) {
        StreamHeaderUtils.sanitizeHeaders(request.headers)
    }
    val isInitialHlsWithCustomHeaders = remember(request.streamUrl, request.format, sanitizedInitialHeaders) {
        val isHls = request.format == StreamFormat.HLS || request.streamUrl.contains(".m3u8", ignoreCase = true)
        isHls && sanitizedInitialHeaders.isNotEmpty()
    }
    val initialEngine = remember(request.mediaId, request.streamUrl, request.isLive, request.preferredEngine, defaultEngine, request.drmLicenseKey, isInitialHlsWithCustomHeaders) {
        when {
            request.requiresExoPlayer() -> VideoPlayerEngine.EXO_PLAYER
            request.isLive -> VideoPlayerEngine.EXO_PLAYER
            isInitialHlsWithCustomHeaders -> VideoPlayerEngine.EXO_PLAYER
            request.preferredEngine != VideoPlayerEngine.AUTO -> request.preferredEngine
            defaultEngine != VideoPlayerEngine.AUTO -> defaultEngine
            else -> VideoPlayerEngine.LIB_VLC
        }
    }

    var activeChannelId by remember(request.mediaId) { mutableStateOf(request.mediaId) }
    var activeTitle by remember(request.mediaId, request.title) { mutableStateOf(request.title) }
    var activeUrl by remember(request.mediaId, request.streamUrl) { mutableStateOf(request.streamUrl) }
    var activeSubtitle by remember(request.mediaId, request.subtitle) { mutableStateOf(request.subtitle) }
    var activeFormat by remember(request.mediaId, request.format) { mutableStateOf(request.format) }
    var activeHeaders by remember(request.mediaId, request.streamUrl) { mutableStateOf(sanitizedInitialHeaders) }
    var activeDrmType by remember(request.mediaId, request.streamUrl) { mutableStateOf(request.drmLicenseType) }
    var activeDrmKey by remember(request.mediaId, request.streamUrl) { mutableStateOf(request.drmLicenseKey) }
    var activeEngine by remember(initialEngine) { mutableStateOf(initialEngine) }

    // Live TV quick channel list sidebar state
    var showLiveChannelSidebar by remember { mutableStateOf(false) }
    var sidebarInteractionTick by remember { mutableIntStateOf(0) }
    var recentlyDeletedChannel by remember { mutableStateOf<LiveChannelEntity?>(null) }
    var undoBannerToken by remember { mutableIntStateOf(0) }
    var controlsInteractionTick by remember { mutableIntStateOf(0) }

    val nextEpisode = remember(request.seriesEpisodes, request.currentEpisodeId) {
        val list = request.seriesEpisodes
        val curIdx = list.indexOfFirst { it.id == request.currentEpisodeId }
        if (curIdx >= 0 && curIdx + 1 < list.size) list[curIdx + 1] else null
    }

    val activeHasClearKey = ClearKeyUtils.isClearKeyDrm(activeDrmType, activeDrmKey)
    val activeRequiresExo = activeHasClearKey || activeFormat == StreamFormat.DASH || activeUrl.contains(".mpd", ignoreCase = true)

    val availableSources = remember(request) {
        val base = request.alternateSources.toMutableList()
        if (base.none { it.url == request.streamUrl }) {
            base.add(
                0,
                StreamSource(
                    id = "primary",
                    label = request.subtitle.ifBlank { "Primary Stream" },
                    url = request.streamUrl,
                    quality = if (request.hasClearKeyDrm()) "DRM" else request.format.badge,
                    format = request.format,
                    headers = request.headers,
                    drmLicenseType = request.drmLicenseType,
                    drmLicenseKey = request.drmLicenseKey
                )
            )
        }
        base.distinctBy { it.url }
    }

    val nextAvailableSource = remember(availableSources, activeUrl) {
        if (availableSources.size <= 1) null
        else {
            val idx = availableSources.indexOfFirst { it.url == activeUrl }
            val nextIdx = if (idx >= 0) (idx + 1) % availableSources.size else 0
            availableSources.getOrNull(nextIdx)?.takeIf { it.url != activeUrl }
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    var playerSessionId by remember { mutableIntStateOf(0) }
    var switchChannelJob by remember { mutableStateOf<Job?>(null) }
    var isSwitchingChannel by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryAttempt by remember { mutableIntStateOf(0) }
    var isAutoRetrying by remember { mutableStateOf(false) }
    var resumeTargetMs by remember(request.startPositionMs) { mutableLongStateOf(request.startPositionMs) }

    var currentPosMs by remember { mutableLongStateOf(request.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var seekSliderValue by remember { mutableFloatStateOf(0f) }

    var playbackSpeed by remember { mutableFloatStateOf(defaultSpeed) }
    var aspectMode by remember { mutableStateOf(AspectRatioMode.FIT) }
    var pinchZoomScale by remember { mutableFloatStateOf(1.0f) }
    var gestureOverlayText by remember { mutableStateOf<String?>(null) }
    var gestureOverlayToken by remember { mutableIntStateOf(0) }
    var containerWidthPx by remember { mutableFloatStateOf(1f) }
    var containerHeightPx by remember { mutableFloatStateOf(1f) }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    fun showGestureBadge(label: String) {
        gestureOverlayText = label
        gestureOverlayToken++
    }

    LaunchedEffect(gestureOverlayToken) {
        if (gestureOverlayText != null) {
            delay(1_400L)
            gestureOverlayText = null
        }
    }

    var qualityPreset by remember { mutableStateOf(VideoQualityPreset.AUTO) }
    var audioBoostPercent by remember { mutableIntStateOf(defaultAudioBoostPercent.coerceIn(100, 200)) }
    var isLandscape by remember { mutableStateOf(false) }

    // Iconic catalog dialogs
    var showSourcesDialog by remember { mutableStateOf(false) }
    var showBoosterDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showTracksDialog by remember { mutableStateOf(false) }
    var showFitDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showEpisodesDialog by remember { mutableStateOf(false) }

    var exoTracks by remember { mutableStateOf(Tracks.EMPTY) }
    var vlcAudioTracks by remember { mutableStateOf<List<SimpleTrackOption>>(emptyList()) }
    var vlcSubTracks by remember { mutableStateOf<List<SimpleTrackOption>>(emptyList()) }

    val playerFocusRequester = remember { FocusRequester() }
    val topBackFocusRequester = remember { FocusRequester() }
    val topChannelsFocusRequester = remember { FocusRequester() }
    val topLockFocusRequester = remember { FocusRequester() }
    val centerRewindFocusRequester = remember { FocusRequester() }
    val centerPlayPauseFocusRequester = remember { FocusRequester() }
    val centerForwardFocusRequester = remember { FocusRequester() }
    val centerNextEpFocusRequester = remember { FocusRequester() }
    val seekBarFocusRequester = remember { FocusRequester() }
    val errorRetryFocusRequester = remember { FocusRequester() }
    val bottomRowState = rememberLazyListState()

    val canShowPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null
    val bottomChipIds = remember(request.isLive, request.seriesEpisodes.size, nextEpisode != null, canShowPip, liveChannels.isNotEmpty()) {
        buildList {
            if (request.isLive && liveChannels.isNotEmpty()) add("channels")
            if (request.seriesEpisodes.isNotEmpty()) add("episodes")
            if (nextEpisode != null) add("next_ep")
            add("sources")
            add("boost")
            add("quality")
            add("audio_sub")
            add("fit")
            add("speed")
            add("rotate")
            if (canShowPip) add("pip")
        }
    }
    val bottomChipRequesters = remember { mutableMapOf<String, FocusRequester>() }
    fun chipRequester(id: String): FocusRequester =
        bottomChipRequesters.getOrPut(id) { FocusRequester() }
    val firstBottomChipId = bottomChipIds.firstOrNull() ?: "sources"
    val firstBottomChipRequester = chipRequester(firstBottomChipId)

    LaunchedEffect(Unit) {
        runCatching {
            if (controlsVisible && !controlsLocked && errorMessage == null && !showLiveChannelSidebar) {
                delay(80L)
                centerPlayPauseFocusRequester.requestFocus()
            } else {
                playerFocusRequester.requestFocus()
            }
        }
    }

    // Restore focus to Center Play/Pause whenever controls open (and sidebar is closed)
    LaunchedEffect(controlsVisible, showLiveChannelSidebar, controlsLocked) {
        if (!showLiveChannelSidebar && controlsVisible && !controlsLocked && errorMessage == null) {
            delay(80L)
            runCatching { centerPlayPauseFocusRequester.requestFocus() }
        } else if (!showLiveChannelSidebar && !controlsVisible) {
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    // Auto-hide Undo banner inside Live TV sidebar after 5 seconds
    LaunchedEffect(undoBannerToken) {
        if (recentlyDeletedChannel != null) {
            delay(5_000L)
            recentlyDeletedChannel = null
        }
    }

    // Build Media3 ExoPlayer via createClearKeyExoPlayer when activeEngine == EXO_PLAYER
    val exoPlayer = remember(activeUrl, activeEngine, activeDrmKey, activeDrmType, activeHeaders, playerSessionId, isSwitchingChannel) {
        if (isSwitchingChannel || (activeEngine != VideoPlayerEngine.EXO_PLAYER && !activeRequiresExo)) null
        else {
            createClearKeyExoPlayer(
                context = context,
                streamUrl = activeUrl,
                format = activeFormat,
                headers = activeHeaders,
                drmLicenseType = activeDrmType,
                drmLicenseKey = activeDrmKey,
                isLive = request.isLive,
                preferHardwareDecoder = preferHardwareDecoder,
                playbackSpeed = playbackSpeed,
                resumePositionMs = resumeTargetMs
            )
        }
    }

    // Hardware LoudnessEnhancer attached to ExoPlayer audio session for real 100-200% audio boost
    var loudnessEnhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }
    DisposableEffect(exoPlayer) {
        onDispose {
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
        }
    }
    LaunchedEffect(exoPlayer, audioBoostPercent) {
        if (exoPlayer != null) {
            val sessionId = exoPlayer.audioSessionId
            if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0) {
                runCatching {
                    val enh = loudnessEnhancer ?: LoudnessEnhancer(sessionId).also { loudnessEnhancer = it }
                    val gainMb = ((audioBoostPercent - 100) * 14).coerceIn(0, 1400)
                    enh.setTargetGain(gainMb)
                    enh.enabled = audioBoostPercent > 100
                }
            }
        }
    }

    // Build LibVLC for normal non-DRM streams and torrents
    val libVlcHolder = remember(activeUrl, activeEngine, activeRequiresExo, activeHeaders, playerSessionId, isSwitchingChannel) {
        if (isSwitchingChannel || activeEngine != VideoPlayerEngine.LIB_VLC || activeRequiresExo) null
        else {
            val cleanHeaders = StreamHeaderUtils.sanitizeHeaders(activeHeaders)
            val ua = StreamHeaderUtils.resolveUserAgent(cleanHeaders, NetStarHttpClient.DEFAULT_USER_AGENT)
            val referer = cleanHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value
            val options = arrayListOf(
                "--network-caching=1800",
                "--live-caching=1500",
                "--file-caching=1200",
                "--http-reconnect",
                "--http-user-agent=$ua",
                "--clock-jitter=0",
                "--clock-synchro=0",
                "--drop-late-frames",
                "--skip-frames"
            )
            val libVlc = LibVLC(context, options)
            val mp = VlcMediaPlayer(libVlc)
            val media = Media(libVlc, Uri.parse(activeUrl)).apply {
                setHWDecoderEnabled(preferHardwareDecoder, false)
                addOption(":network-caching=1800")
                addOption(":http-reconnect")
                addOption(":http-user-agent=$ua")
                if (!referer.isNullOrBlank()) addOption(":http-referrer=$referer")
            }
            mp.media = media
            media.release()
            mp.setRate(playbackSpeed)
            mp.volume = audioBoostPercent.coerceIn(0, 200)
            Pair(libVlc, mp)
        }
    }

    LaunchedEffect(libVlcHolder, audioBoostPercent) {
        libVlcHolder?.second?.volume = audioBoostPercent.coerceIn(0, 200)
    }

    // Apply ExoPlayer quality cap
    LaunchedEffect(exoPlayer, qualityPreset) {
        if (exoPlayer != null) {
            val builder = exoPlayer.trackSelectionParameters.buildUpon()
            if (qualityPreset == VideoQualityPreset.AUTO) {
                builder.clearVideoSizeConstraints()
            } else {
                builder.setMaxVideoSize(qualityPreset.maxWidth, qualityPreset.maxHeight)
            }
            exoPlayer.trackSelectionParameters = builder.build()
        }
    }

    // Apply LibVLC video scale mode
    LaunchedEffect(libVlcHolder, aspectMode) {
        libVlcHolder?.second?.videoScale = when (aspectMode) {
            AspectRatioMode.FIT -> VlcMediaPlayer.ScaleType.SURFACE_BEST_FIT
            AspectRatioMode.FILL -> VlcMediaPlayer.ScaleType.SURFACE_FILL
            AspectRatioMode.ZOOM -> VlcMediaPlayer.ScaleType.SURFACE_FIT_SCREEN
            AspectRatioMode.RATIO_16_9 -> VlcMediaPlayer.ScaleType.SURFACE_16_9
            AspectRatioMode.RATIO_4_3 -> VlcMediaPlayer.ScaleType.SURFACE_4_3
            AspectRatioMode.STRETCH -> VlcMediaPlayer.ScaleType.SURFACE_FILL
        }
    }

    fun getCurrentPosition(): Long = when {
        exoPlayer != null -> exoPlayer.currentPosition.coerceAtLeast(0L)
        libVlcHolder != null -> libVlcHolder.second.time.coerceAtLeast(0L)
        else -> currentPosMs
    }

    fun getDuration(): Long = when {
        exoPlayer != null -> exoPlayer.duration.coerceAtLeast(0L)
        libVlcHolder != null -> libVlcHolder.second.length.coerceAtLeast(0L)
        else -> durationMs
    }

    fun togglePlayPause() {
        exoPlayer?.let { if (it.isPlaying) it.pause() else it.play() }
        libVlcHolder?.second?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun seekToMs(targetMs: Long) {
        val safe = if (durationMs > 0L) targetMs.coerceIn(0L, durationMs) else targetMs.coerceAtLeast(0L)
        exoPlayer?.seekTo(safe)
        libVlcHolder?.second?.time = safe
        currentPosMs = safe
    }

    fun switchToLiveChannel(channel: LiveChannelEntity, hideSidebar: Boolean = true) {
        if (hideSidebar) {
            showLiveChannelSidebar = false
        }
        // Cancel any in-flight channel switch request and immediately tear down the old player & surface
        switchChannelJob?.cancel()
        hasRenderedFirstFrame = false
        isBuffering = true
        isPlaying = false
        errorMessage = null
        retryAttempt = 0
        isAutoRetrying = false
        resumeTargetMs = 0L
        exoPlayer?.let { p ->
            runCatching {
                p.stop()
                p.clearMediaItems()
                p.clearVideoSurface()
            }
        }
        libVlcHolder?.second?.let { mp ->
            runCatching {
                mp.stop()
                mp.detachViews()
            }
        }
        isSwitchingChannel = true
        activeChannelId = channel.id
        activeTitle = channel.name
        activeSubtitle = "LIVE · ${channel.catalogName.ifBlank { channel.category }} (${channel.quality})"
        switchChannelJob = coroutineScope.launch {
            onResolveLiveChannel(channel)
                .onSuccess { resolved ->
                    activeChannelId = channel.id
                    activeTitle = channel.name
                    activeSubtitle = "LIVE · ${channel.catalogName.ifBlank { channel.category }} (${channel.quality})"
                    activeUrl = resolved.url
                    activeFormat = resolved.format
                    activeHeaders = StreamHeaderUtils.sanitizeHeaders(
                        StreamHeaderUtils.decodeHeaders(channel.headersJson) + resolved.headers
                    )
                    activeDrmType = resolved.drmLicenseType ?: channel.drmLicenseType
                    activeDrmKey = resolved.drmLicenseKey ?: channel.drmLicenseKey
                    activeEngine = VideoPlayerEngine.EXO_PLAYER
                    hasRenderedFirstFrame = false
                    playerSessionId++
                    isSwitchingChannel = false
                    if (!hideSidebar) {
                        sidebarInteractionTick++
                    }
                }
                .onFailure { err ->
                    isSwitchingChannel = false
                    isBuffering = false
                    errorMessage = "Unable to switch to ${channel.name}: ${err.message ?: "no stream found"}"
                }
        }
    }

    fun deleteLiveChannelFromSidebar(channel: LiveChannelEntity) {
        val currentList = liveChannels
        val delIdx = currentList.indexOfFirst { it.id == channel.id }
        val remaining = currentList.filterNot { it.id == channel.id }
        onDeleteLiveChannel(channel)
        recentlyDeletedChannel = channel
        undoBannerToken++
        sidebarInteractionTick++
        if (channel.id == activeChannelId) {
            val nextChannel = remaining.getOrNull(delIdx.coerceAtMost(remaining.lastIndex))
                ?: remaining.firstOrNull()
            if (nextChannel != null) {
                switchToLiveChannel(nextChannel, hideSidebar = false)
            } else {
                showLiveChannelSidebar = false
                onBack()
            }
        }
    }

    fun switchToSource(src: StreamSource) {
        retryAttempt = 0
        isAutoRetrying = false
        errorMessage = null
        isBuffering = true
        resumeTargetMs = if (request.isLive) 0L else getCurrentPosition()
        activeUrl = src.url
        activeSubtitle = "${src.label} · ${src.quality}"
        activeFormat = src.format
        activeHeaders = StreamHeaderUtils.sanitizeHeaders(src.headers)
        activeDrmType = src.drmLicenseType
        activeDrmKey = src.drmLicenseKey
        if (src.hasClearKeyDrm() ||
            src.format == StreamFormat.DASH ||
            src.url.contains(".mpd", ignoreCase = true) ||
            ((src.format == StreamFormat.HLS || src.url.contains(".m3u8", ignoreCase = true)) && activeHeaders.isNotEmpty())
        ) {
            activeEngine = VideoPlayerEngine.EXO_PLAYER
        }
    }

    fun reloadCurrentPlayback() {
        isBuffering = true
        hasRenderedFirstFrame = false
        errorMessage = null
        val savedPos = getCurrentPosition()
        resumeTargetMs = if (request.isLive) 0L else savedPos
        // Recreate player cleanly for Live TV so decoder buffers and stale frames are completely discarded
        if (request.isLive) {
            exoPlayer?.let { p ->
                runCatching {
                    p.stop()
                    p.clearMediaItems()
                    p.clearVideoSurface()
                }
            }
            libVlcHolder?.second?.let { mp ->
                runCatching { mp.stop() }
            }
            isSwitchingChannel = false
            playerSessionId++
            return
        }
        exoPlayer?.let {
            it.prepare()
            if (savedPos > 1000L) it.seekTo(savedPos)
            it.play()
        }
        libVlcHolder?.second?.let { mp ->
            val cleanHeaders = StreamHeaderUtils.sanitizeHeaders(activeHeaders)
            val ua = StreamHeaderUtils.resolveUserAgent(cleanHeaders, NetStarHttpClient.DEFAULT_USER_AGENT)
            val referer = cleanHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value
            val media = Media(libVlcHolder.first, Uri.parse(activeUrl)).apply {
                setHWDecoderEnabled(preferHardwareDecoder, false)
                addOption(":network-caching=2200")
                addOption(":http-reconnect")
                addOption(":http-user-agent=$ua")
                if (!referer.isNullOrBlank()) addOption(":http-referrer=$referer")
            }
            mp.media = media
            media.release()
            mp.play()
            if (savedPos > 1000L) mp.time = savedPos
        }
    }

    // Connection / first-frame timeout for Live TV so a broken channel never hangs on a frozen frame or endless spinner
    LaunchedEffect(activeUrl, activeEngine, playerSessionId, hasRenderedFirstFrame, errorMessage, isAutoRetrying, isSwitchingChannel) {
        if (request.isLive && !isSwitchingChannel && !hasRenderedFirstFrame && errorMessage == null && !isAutoRetrying) {
            delay(15_000L)
            if (!hasRenderedFirstFrame && errorMessage == null && !isSwitchingChannel) {
                isBuffering = false
                errorMessage = "Channel timed out while connecting — retry or switch channel"
            }
        }
    }

    // Move D-pad focus to Retry when the error overlay appears
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            delay(60L)
            runCatching { errorRetryFocusRequester.requestFocus() }
        }
    }

    // Automatic retry in low network (short backoff up to 3 attempts)
    LaunchedEffect(isAutoRetrying, retryAttempt) {
        if (isAutoRetrying && retryAttempt in 1..MAX_AUTO_RETRIES) {
            val delayMs = when (retryAttempt) {
                1 -> 1000L
                2 -> 2000L
                else -> 3500L
            }
            delay(delayMs)
            reloadCurrentPlayback()
            isAutoRetrying = false
        }
    }

    // Immersive system bars
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            switchChannelJob?.cancel()
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // ExoPlayer listener & lifecycle
    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
                errorMessage = null
                isAutoRetrying = false
                retryAttempt = 0
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> isBuffering = true
                    Player.STATE_READY -> {
                        // Keep buffering spinner visible on Live TV until the first frame of the new channel renders
                        if (!request.isLive || hasRenderedFirstFrame) {
                            isBuffering = false
                        }
                        errorMessage = null
                        isAutoRetrying = false
                        retryAttempt = 0
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                        // After starting fast on <=720p variant, lift the initial cap so ABR can ramp up smoothly to 1080p/4K
                        if (qualityPreset == VideoQualityPreset.AUTO) {
                            val currentParams = exoPlayer.trackSelectionParameters
                            if (currentParams.maxVideoHeight == 720 && currentParams.maxVideoWidth == 1280) {
                                exoPlayer.trackSelectionParameters = currentParams.buildUpon()
                                    .clearVideoSizeConstraints()
                                    .build()
                            }
                        }
                    }
                    else -> isBuffering = false
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                exoTracks = tracks
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                if (isNonRecoverablePlaybackError(error)) {
                    isAutoRetrying = false
                    errorMessage = classifyPlaybackError(error)
                } else if (retryAttempt < MAX_AUTO_RETRIES) {
                    retryAttempt++
                    isAutoRetrying = true
                    errorMessage = null
                } else {
                    isAutoRetrying = false
                    errorMessage = classifyPlaybackError(error)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            runCatching {
                exoPlayer.removeListener(listener)
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                exoPlayer.clearVideoSurface()
                exoPlayer.release()
            }
        }
    }

    // LibVLC listener & lifecycle
    DisposableEffect(libVlcHolder) {
        if (libVlcHolder == null) return@DisposableEffect onDispose {}
        val (libVlc, mp) = libVlcHolder
        mp.setEventListener { event ->
            when (event.type) {
                VlcMediaPlayer.Event.Vout -> {
                    if (event.voutCount > 0) {
                        hasRenderedFirstFrame = true
                        isBuffering = false
                        errorMessage = null
                    }
                }
                VlcMediaPlayer.Event.Playing -> {
                    isPlaying = true
                    if (!request.isLive || hasRenderedFirstFrame) {
                        isBuffering = false
                    }
                    errorMessage = null
                    isAutoRetrying = false
                    retryAttempt = 0
                }
                VlcMediaPlayer.Event.Paused -> isPlaying = false
                VlcMediaPlayer.Event.Buffering -> {
                    if (event.buffering < 99f) {
                        isBuffering = true
                    } else if (!request.isLive || hasRenderedFirstFrame) {
                        isBuffering = false
                    }
                }
                VlcMediaPlayer.Event.LengthChanged -> {
                    durationMs = event.lengthChanged.coerceAtLeast(0L)
                }
                VlcMediaPlayer.Event.TimeChanged -> {
                    if (!isUserSeeking) {
                        currentPosMs = event.timeChanged.coerceAtLeast(0L)
                        if (durationMs > 0L) {
                            seekSliderValue = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                }
                VlcMediaPlayer.Event.EncounteredError -> {
                    isBuffering = false
                    if (retryAttempt < MAX_AUTO_RETRIES) {
                        retryAttempt++
                        isAutoRetrying = true
                    } else {
                        errorMessage = "LibVLC failed to load stream — check link or switch engine"
                    }
                }
            }
        }
        onDispose {
            onSaveProgress(mp.time.coerceAtLeast(0L), mp.length.coerceAtLeast(0L))
            runCatching {
                mp.setEventListener(null)
                mp.stop()
                mp.detachViews()
                mp.release()
                libVlc.release()
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            showLiveChannelSidebar -> showLiveChannelSidebar = false
            showEpisodesDialog -> showEpisodesDialog = false
            showSourcesDialog -> showSourcesDialog = false
            showBoosterDialog -> showBoosterDialog = false
            showQualityDialog -> showQualityDialog = false
            showTracksDialog -> showTracksDialog = false
            showFitDialog -> showFitDialog = false
            showSpeedDialog -> showSpeedDialog = false
            else -> {
                onSaveProgress(getCurrentPosition(), getDuration())
                onBack()
            }
        }
    }

    // Poll position & persist Continue Watching
    LaunchedEffect(exoPlayer, libVlcHolder) {
        var tick = 0
        while (true) {
            if (!isUserSeeking) {
                currentPosMs = getCurrentPosition()
                durationMs = getDuration()
                if (durationMs > 0L) {
                    seekSliderValue = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                }
            }
            tick++
            if (tick % 8 == 0 && !request.isLive && isPlaying) {
                onSaveProgress(getCurrentPosition(), getDuration())
            }
            delay(500L)
        }
    }

    // Refresh LibVLC audio/subtitle track list when dialog opens
    LaunchedEffect(showTracksDialog, libVlcHolder) {
        if (showTracksDialog && libVlcHolder != null) {
            val mp = libVlcHolder.second
            val currentAudio = mp.audioTrack
            vlcAudioTracks = mp.audioTracks?.filter { it.id != -1 }?.map {
                SimpleTrackOption(
                    id = it.id.toString(),
                    label = it.name ?: "Audio ${it.id}",
                    isSelected = it.id == currentAudio
                )
            } ?: emptyList()
            val currentSub = mp.spuTrack
            vlcSubTracks = mp.spuTracks?.filter { it.id != -1 }?.map {
                SimpleTrackOption(
                    id = it.id.toString(),
                    label = it.name ?: "Subtitle ${it.id}",
                    isSelected = it.id == currentSub
                )
            } ?: emptyList()
        }
    }

    // Auto-hide controls after 4.5s while playing (resets on any D-pad interaction)
    LaunchedEffect(controlsVisible, isPlaying, controlsLocked, controlsInteractionTick, showLiveChannelSidebar) {
        if (controlsVisible && isPlaying && !controlsLocked && !showLiveChannelSidebar) {
            delay(4500L)
            controlsVisible = false
        }
    }

    // Auto-hide Live TV quick channel sidebar after 7s of inactivity while playing
    LaunchedEffect(showLiveChannelSidebar, isPlaying, sidebarInteractionTick) {
        if (showLiveChannelSidebar && isPlaying) {
            delay(7_000L)
            showLiveChannelSidebar = false
        }
    }

    // Dialogs
    if (showEpisodesDialog && request.seriesEpisodes.isNotEmpty()) {
        EpisodesPlaylistDialog(
            seriesTitle = request.seriesTitle ?: request.title.substringBefore(" · S"),
            episodes = request.seriesEpisodes,
            currentEpisodeId = request.currentEpisodeId,
            onSelectEpisode = { ep ->
                showEpisodesDialog = false
                if (ep.id != request.currentEpisodeId) {
                    onSaveProgress(getCurrentPosition(), getDuration())
                    onSwitchEpisode(ep)
                }
            },
            onDismiss = { showEpisodesDialog = false }
        )
    }

    if (showSourcesDialog) {
        SourcesAndEngineDialog(
            currentUrl = activeUrl,
            currentEngine = activeEngine,
            isLive = request.isLive,
            sources = availableSources,
            onSelectEngine = { engine ->
                resumeTargetMs = getCurrentPosition()
                activeEngine = if (activeRequiresExo) VideoPlayerEngine.EXO_PLAYER else engine
                retryAttempt = 0
                isAutoRetrying = false
                errorMessage = null
                showSourcesDialog = false
            },
            onSelectSource = { src ->
                resumeTargetMs = 0L
                activeUrl = src.url
                activeSubtitle = "${src.label} · ${src.quality}"
                activeFormat = src.format
                activeHeaders = src.headers
                activeDrmType = src.drmLicenseType
                activeDrmKey = src.drmLicenseKey
                if (src.hasClearKeyDrm() || src.format == StreamFormat.DASH || src.url.contains(".mpd", true)) {
                    activeEngine = VideoPlayerEngine.EXO_PLAYER
                }
                retryAttempt = 0
                isAutoRetrying = false
                errorMessage = null
                showSourcesDialog = false
            },
            onDismiss = { showSourcesDialog = false }
        )
    }

    if (showBoosterDialog) {
        AudioBoosterDialog(
            boostPercent = audioBoostPercent,
            onBoostChange = { pct ->
                audioBoostPercent = pct
                onAudioBoostChanged(pct)
            },
            onDismiss = { showBoosterDialog = false }
        )
    }

    if (showQualityDialog) {
        VideoQualityDialog(
            selectedQuality = qualityPreset,
            engine = activeEngine,
            onSelectQuality = { qualityPreset = it },
            onDismiss = { showQualityDialog = false }
        )
    }

    if (showFitDialog) {
        ScreenFitDialog(
            selectedMode = aspectMode,
            onSelectMode = { mode ->
                aspectMode = mode
                pinchZoomScale = 1.0f
                showGestureBadge(
                    when (mode) {
                        AspectRatioMode.FIT -> "Fit to Screen"
                        AspectRatioMode.ZOOM, AspectRatioMode.FILL -> "Zoomed to Fill"
                        else -> mode.label
                    }
                )
            },
            onDismiss = { showFitDialog = false }
        )
    }

    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Playback Speed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    speeds.forEach { spd ->
                        val selected = spd == playbackSpeed
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    playbackSpeed = spd
                                    exoPlayer?.setPlaybackSpeed(spd)
                                    libVlcHolder?.second?.setRate(spd)
                                    showSpeedDialog = false
                                }
                        ) {
                            Text(
                                text = "${spd}x${if (spd == 1.0f) " (Normal)" else ""}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text("Close") }
            }
        )
    }

    if (showTracksDialog) {
        val audioOpts = if (activeEngine == VideoPlayerEngine.EXO_PLAYER) {
            exoTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.mapIndexed { idx, grp ->
                val fmt = grp.getTrackFormat(0)
                val lbl = listOfNotNull(fmt.language?.uppercase(), fmt.label).joinToString(" · ")
                    .ifBlank { "Audio Track ${idx + 1}" }
                SimpleTrackOption("exo_a_$idx", lbl, grp.isTrackSelected(0))
            }
        } else vlcAudioTracks

        val subOpts = if (activeEngine == VideoPlayerEngine.EXO_PLAYER) {
            exoTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.mapIndexed { idx, grp ->
                val fmt = grp.getTrackFormat(0)
                val lbl = listOfNotNull(fmt.label, fmt.language?.uppercase()).joinToString(" · ")
                    .ifBlank { "Subtitle ${idx + 1}" }
                SimpleTrackOption("exo_s_$idx", lbl, grp.isTrackSelected(0))
            }
        } else vlcSubTracks

        MultiAudioSubtitleDialog(
            audioTracks = audioOpts,
            subtitleTracks = subOpts,
            onSelectAudio = { id ->
                if (activeEngine == VideoPlayerEngine.EXO_PLAYER && exoPlayer != null) {
                    val idx = id.removePrefix("exo_a_").toIntOrNull() ?: return@MultiAudioSubtitleDialog
                    val grp = exoTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.getOrNull(idx)
                        ?: return@MultiAudioSubtitleDialog
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, 0))
                        .build()
                } else if (libVlcHolder != null) {
                    id.toIntOrNull()?.let { libVlcHolder.second.setAudioTrack(it) }
                }
                showTracksDialog = false
            },
            onSelectSubtitle = { id ->
                if (activeEngine == VideoPlayerEngine.EXO_PLAYER && exoPlayer != null) {
                    val idx = id.removePrefix("exo_s_").toIntOrNull() ?: return@MultiAudioSubtitleDialog
                    val grp = exoTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.getOrNull(idx)
                        ?: return@MultiAudioSubtitleDialog
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, 0))
                        .build()
                } else if (libVlcHolder != null) {
                    id.toIntOrNull()?.let { libVlcHolder.second.setSpuTrack(it) }
                }
                showTracksDialog = false
            },
            onDisableSubtitles = {
                if (activeEngine == VideoPlayerEngine.EXO_PLAYER && exoPlayer != null) {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                } else {
                    libVlcHolder?.second?.setSpuTrack(-1)
                }
                showTracksDialog = false
            },
            onDismiss = { showTracksDialog = false }
        )
    }

    // Pinch-to-zoom ScaleGestureDetector & non-interfering swipe/tap tracking
    val scaleDetector = remember(context) {
        ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val prevScale = pinchZoomScale
                    val next = (prevScale * detector.scaleFactor).coerceIn(1.0f, 2.0f)
                    pinchZoomScale = next
                    if (next > 1.08f) {
                        if (aspectMode != AspectRatioMode.ZOOM) {
                            aspectMode = AspectRatioMode.ZOOM
                            showGestureBadge("Zoomed to Fill")
                        } else {
                            showGestureBadge("Zoom ${(next * 100).roundToInt()}%")
                        }
                    } else if (detector.scaleFactor < 1.0f && aspectMode != AspectRatioMode.FIT) {
                        aspectMode = AspectRatioMode.FIT
                        pinchZoomScale = 1.0f
                        showGestureBadge("Fit to Screen")
                    }
                    return true
                }

                override fun onScaleEnd(detector: ScaleGestureDetector) {
                    if (pinchZoomScale < 1.08f) {
                        pinchZoomScale = 1.0f
                        if (aspectMode != AspectRatioMode.FIT) {
                            aspectMode = AspectRatioMode.FIT
                            showGestureBadge("Fit to Screen")
                        }
                    }
                }
            }
        )
    }

    val touchState = remember {
        object {
            var downX = 0f
            var downY = 0f
            var downTime = 0L
            var multiTouchSeen = false
            var gestureMode = 0 // 0=none, 1=brightness, 2=volume, 3=seek
            var startBrightness = 0.5f
            var startVolume = 0
            var maxVolume = 15
            var startPosMs = 0L
            var pendingSeekMs = 0L
        }
    }

    // Root Video Surface + Controls
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
            .onSizeChanged { size ->
                containerWidthPx = size.width.toFloat().coerceAtLeast(1f)
                containerHeightPx = size.height.toFloat().coerceAtLeast(1f)
            }
            .focusRequester(playerFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (showLiveChannelSidebar) {
                    sidebarInteractionTick++
                    return@onPreviewKeyEvent false
                }
                if (controlsVisible) {
                    controlsInteractionTick++
                }
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_MENU -> {
                        if (request.isLive && liveChannels.isNotEmpty()) {
                            controlsVisible = false
                            sidebarInteractionTick++
                            showLiveChannelSidebar = true
                            true
                        } else {
                            controlsVisible = !controlsVisible
                            true
                        }
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        togglePlayPause()
                        if (request.isLive && liveChannels.isNotEmpty() && !controlsVisible && isPlaying) {
                            sidebarInteractionTick++
                            showLiveChannelSidebar = true
                        } else {
                            controlsVisible = true
                        }
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        exoPlayer?.play(); libVlcHolder?.second?.play()
                        controlsVisible = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        exoPlayer?.pause(); libVlcHolder?.second?.pause()
                        if (request.isLive && liveChannels.isNotEmpty()) {
                            controlsVisible = false
                            sidebarInteractionTick++
                            showLiveChannelSidebar = true
                        } else {
                            controlsVisible = true
                        }
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        if (!request.isLive) {
                            seekToMs(getCurrentPosition() - 10_000L)
                            controlsVisible = true
                        }
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (!request.isLive) {
                            seekToMs(getCurrentPosition() + 10_000L)
                            controlsVisible = true
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        if (!controlsVisible || controlsLocked) {
                            if (request.isLive && liveChannels.isNotEmpty() && !controlsLocked) {
                                sidebarInteractionTick++
                                showLiveChannelSidebar = true
                            } else {
                                togglePlayPause()
                                controlsVisible = true
                            }
                            true
                        } else {
                            // Let focused player button receive the click!
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!controlsVisible) {
                            if (request.isLive && liveChannels.isNotEmpty()) {
                                sidebarInteractionTick++
                                showLiveChannelSidebar = true
                            } else if (!request.isLive) {
                                seekToMs(getCurrentPosition() - 10_000L)
                                controlsVisible = true
                            }
                            true
                        } else {
                            // Let D-Pad navigate left across visible controls
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!controlsVisible && !request.isLive) {
                            seekToMs(getCurrentPosition() + 10_000L)
                            controlsVisible = true
                            true
                        } else {
                            // Let D-Pad navigate right across visible controls
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        // Video Rendering Surface (ExoPlayer or LibVLC) keyed to player instance so old frozen frames are never retained
        if (exoPlayer != null) {
            key(exoPlayer) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            player = exoPlayer
                            useController = false
                            keepScreenOn = true
                            isFocusable = false
                            isFocusableInTouchMode = false
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                        view.resizeMode = when (aspectMode) {
                            AspectRatioMode.FIT, AspectRatioMode.RATIO_16_9, AspectRatioMode.RATIO_4_3 ->
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            AspectRatioMode.FILL, AspectRatioMode.STRETCH ->
                                AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioMode.ZOOM ->
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        }
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = pinchZoomScale,
                            scaleY = pinchZoomScale
                        )
                )
            }
        } else if (libVlcHolder != null) {
            key(libVlcHolder) {
                AndroidView(
                    factory = { ctx ->
                        VLCVideoLayout(ctx).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            keepScreenOn = true
                            isFocusable = false
                            isFocusableInTouchMode = false
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            libVlcHolder.second.attachViews(this, null, false, false)
                            libVlcHolder.second.play()
                            if (resumeTargetMs > 0L && !request.isLive) {
                                libVlcHolder.second.time = resumeTargetMs
                            }
                        }
                    },
                    onRelease = {
                        runCatching { libVlcHolder.second.detachViews() }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = pinchZoomScale,
                            scaleY = pinchZoomScale
                        )
                )
            }
        }

        // Dedicated Gesture Surface (above video surface, below overlay controls buttons):
        // Handles two-finger pinch-to-zoom, brightness/volume vertical swipe, horizontal seek, and single-tap toggle.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInteropFilter { event ->
                    scaleDetector.onTouchEvent(event)
                    if (event.pointerCount >= 2 || scaleDetector.isInProgress) {
                        touchState.multiTouchSeen = true
                        touchState.gestureMode = 0
                        return@pointerInteropFilter true
                    }
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            touchState.downX = event.x
                            touchState.downY = event.y
                            touchState.downTime = event.eventTime
                            touchState.multiTouchSeen = false
                            touchState.gestureMode = 0
                            val curBright = activity?.window?.attributes?.screenBrightness ?: -1f
                            touchState.startBrightness = if (curBright in 0f..1f) curBright else 0.5f
                            touchState.maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                            touchState.startVolume = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                            touchState.startPosMs = getCurrentPosition()
                            touchState.pendingSeekMs = touchState.startPosMs
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (touchState.multiTouchSeen || controlsLocked) return@pointerInteropFilter true
                            val dx = event.x - touchState.downX
                            val dy = event.y - touchState.downY
                            if (touchState.gestureMode == 0) {
                                if (abs(dy) > 32f && abs(dy) > abs(dx) * 1.25f) {
                                    touchState.gestureMode = if (touchState.downX < containerWidthPx / 2f) 1 else 2
                                } else if (!request.isLive && abs(dx) > 40f && abs(dx) > abs(dy) * 1.5f) {
                                    touchState.gestureMode = 3
                                }
                            }
                            when (touchState.gestureMode) {
                                1 -> {
                                    // Vertical swipe on left half -> Brightness
                                    val delta = -dy / containerHeightPx
                                    val target = (touchState.startBrightness + delta * 1.2f).coerceIn(0.05f, 1.0f)
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = target
                                        win.attributes = lp
                                    }
                                    showGestureBadge("Brightness ${(target * 100).roundToInt()}%")
                                }
                                2 -> {
                                    // Vertical swipe on right half -> Volume
                                    val delta = -dy / containerHeightPx
                                    val targetVol = (touchState.startVolume + delta * touchState.maxVolume * 1.2f)
                                        .roundToInt()
                                        .coerceIn(0, touchState.maxVolume)
                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    val pct = ((targetVol.toFloat() / touchState.maxVolume.toFloat()) * 100).roundToInt()
                                    showGestureBadge("Volume $pct%")
                                }
                                3 -> {
                                    // Horizontal swipe -> Seek (for non-live content)
                                    if (!request.isLive && durationMs > 0L) {
                                        val deltaMs = ((dx / containerWidthPx) * 90_000f).toLong()
                                        touchState.pendingSeekMs = (touchState.startPosMs + deltaMs).coerceIn(0L, durationMs)
                                        val deltaSec = deltaMs / 1000L
                                        val sign = if (deltaSec >= 0) "+" else ""
                                        showGestureBadge("${sign}${deltaSec}s · ${formatDurationMs(touchState.pendingSeekMs)}")
                                    }
                                }
                            }
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            val elapsed = event.eventTime - touchState.downTime
                            val moved = abs(event.x - touchState.downX) + abs(event.y - touchState.downY)
                            if (touchState.gestureMode == 3 && !request.isLive && !touchState.multiTouchSeen) {
                                seekToMs(touchState.pendingSeekMs)
                            } else if (!touchState.multiTouchSeen && touchState.gestureMode == 0 && elapsed < 320L && moved < 28f) {
                                controlsVisible = !controlsVisible
                            }
                            touchState.gestureMode = 0
                            true
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            touchState.gestureMode = 0
                            true
                        }
                        else -> true
                    }
                }
        )

        // Centered Overlay Badge for Pinch-to-Zoom ("Zoomed to Fill" / "Fit to Screen"), Brightness, Volume & Seek
        AnimatedVisibility(
            visible = gestureOverlayText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBlack.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            ) {
                Text(
                    text = gestureOverlayText.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }

        // Buffering / Connecting / Low-Network Auto-Retry Indicator (stays visible until first frame renders on Live TV)
        if ((isBuffering || isAutoRetrying || isSwitchingChannel || (request.isLive && !hasRenderedFirstFrame)) && errorMessage == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                if (isAutoRetrying) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBlack.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Low network — auto-retrying ($retryAttempt/$MAX_AUTO_RETRIES)...",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Error Overlay with Retry + Next Source + Switch Engine fallback (TV D-pad focusable)
        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianBlack.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .testTag("player_error_overlay")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        text = "Stream blocked or unavailable",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                retryAttempt = 0
                                isAutoRetrying = false
                                reloadCurrentPlayback()
                            },
                            modifier = Modifier
                                .focusRequester(errorRetryFocusRequester)
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("player_error_retry_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        if (request.isLive && liveChannels.size > 1) {
                            val curIdx = liveChannels.indexOfFirst { it.id == activeChannelId }
                            val nextChannel = liveChannels.getOrNull(if (curIdx >= 0) (curIdx + 1) % liveChannels.size else 0)
                            if (nextChannel != null && nextChannel.id != activeChannelId) {
                                Button(
                                    onClick = { switchToLiveChannel(nextChannel, hideSidebar = true) },
                                    modifier = Modifier
                                        .tvFocusable(shape = RoundedCornerShape(12.dp))
                                        .testTag("player_error_next_channel_button")
                                ) {
                                    Text("Next Channel")
                                }
                            }
                        } else if (nextAvailableSource != null) {
                            Button(
                                onClick = { switchToSource(nextAvailableSource) },
                                modifier = Modifier
                                    .tvFocusable(shape = RoundedCornerShape(12.dp))
                                    .testTag("player_error_next_source_button")
                            ) {
                                Text("Next Source")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val nextEngine = if (activeEngine == VideoPlayerEngine.EXO_PLAYER) {
                                    VideoPlayerEngine.LIB_VLC
                                } else {
                                    VideoPlayerEngine.EXO_PLAYER
                                }
                                resumeTargetMs = getCurrentPosition()
                                retryAttempt = 0
                                isAutoRetrying = false
                                errorMessage = null
                                activeEngine = nextEngine
                            },
                            modifier = Modifier
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("player_error_switch_engine_button")
                        ) {
                            Text(if (activeEngine == VideoPlayerEngine.EXO_PLAYER) "Try LibVLC" else "Try ExoPlayer")
                        }
                    }
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.tvFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Text("Close")
                    }
                }
            }
        }

        // Overlay Controls (hidden when Quick Channel List sidebar is open)
        AnimatedVisibility(
            visible = controlsVisible && !showLiveChannelSidebar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to ObsidianBlack.copy(alpha = 0.85f),
                            0.3f to ObsidianBlack.copy(alpha = 0.25f),
                            0.7f to ObsidianBlack.copy(alpha = 0.25f),
                            1.0f to ObsidianBlack.copy(alpha = 0.94f)
                        )
                    )
                    .safeDrawingPadding()
            ) {
                if (controlsLocked) {
                    IconButton(
                        onClick = { controlsLocked = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .tvIconFocusRing()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.75f))
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Unlock player controls", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                onSaveProgress(getCurrentPosition(), getDuration())
                                onBack()
                            },
                            modifier = Modifier
                                .focusRequester(topBackFocusRequester)
                                .focusProperties {
                                    up = FocusRequester.Cancel
                                    left = FocusRequester.Cancel
                                    down = centerPlayPauseFocusRequester
                                    right = if (request.isLive && liveChannels.isNotEmpty()) topChannelsFocusRequester else topLockFocusRequester
                                }
                                .tvIconFocusRing()
                                .testTag("player_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit player", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = activeTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (request.isLive) LivePulseBadge()
                                else FormatBadge(text = activeFormat.badge)
                                if (activeHasClearKey) {
                                    FormatBadge(text = "DRM", contentColor = MaterialTheme.colorScheme.secondary)
                                }
                                FormatBadge(
                                    text = if (activeEngine == VideoPlayerEngine.EXO_PLAYER || activeRequiresExo) "EXO" else "VLC",
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = activeSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (request.isLive && liveChannels.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    controlsVisible = false
                                    sidebarInteractionTick++
                                    showLiveChannelSidebar = true
                                },
                                modifier = Modifier
                                    .focusRequester(topChannelsFocusRequester)
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        left = topBackFocusRequester
                                        right = topLockFocusRequester
                                        down = centerPlayPauseFocusRequester
                                    }
                                    .tvIconFocusRing()
                                    .testTag("player_channels_button")
                            ) {
                                Icon(Icons.Filled.LiveTv, contentDescription = "Channel list", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(
                            onClick = { controlsLocked = true },
                            modifier = Modifier
                                .focusRequester(topLockFocusRequester)
                                .focusProperties {
                                    up = FocusRequester.Cancel
                                    right = FocusRequester.Cancel
                                    left = if (request.isLive && liveChannels.isNotEmpty()) topChannelsFocusRequester else topBackFocusRequester
                                    down = centerPlayPauseFocusRequester
                                }
                                .tvIconFocusRing()
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = "Lock controls", tint = Color.White)
                        }
                    }

                    // Center Transport Controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!request.isLive) {
                            IconButton(
                                onClick = {
                                    seekToMs(getCurrentPosition() - 10_000L)
                                    controlsInteractionTick++
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .focusRequester(centerRewindFocusRequester)
                                    .focusProperties {
                                        up = topBackFocusRequester
                                        down = seekBarFocusRequester
                                        left = FocusRequester.Cancel
                                        right = centerPlayPauseFocusRequester
                                    }
                                    .tvIconFocusRing(focusedScale = 1.12f)
                            ) {
                                Icon(
                                    Icons.Filled.Replay10,
                                    contentDescription = "Rewind 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                togglePlayPause()
                                controlsInteractionTick++
                            },
                            modifier = Modifier
                                .size(70.dp)
                                .focusRequester(centerPlayPauseFocusRequester)
                                .focusProperties {
                                    up = topBackFocusRequester
                                    down = if (!request.isLive) seekBarFocusRequester else firstBottomChipRequester
                                    left = if (!request.isLive) centerRewindFocusRequester else FocusRequester.Cancel
                                    right = when {
                                        !request.isLive -> centerForwardFocusRequester
                                        nextEpisode != null -> centerNextEpFocusRequester
                                        else -> FocusRequester.Cancel
                                    }
                                }
                                .tvIconFocusRing(focusedBorderColor = Color.White, focusedScale = 1.12f)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.94f))
                                .testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = ObsidianBlack,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        if (!request.isLive) {
                            IconButton(
                                onClick = {
                                    seekToMs(getCurrentPosition() + 10_000L)
                                    controlsInteractionTick++
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .focusRequester(centerForwardFocusRequester)
                                    .focusProperties {
                                        up = topLockFocusRequester
                                        down = seekBarFocusRequester
                                        left = centerPlayPauseFocusRequester
                                        right = if (nextEpisode != null) centerNextEpFocusRequester else FocusRequester.Cancel
                                    }
                                    .tvIconFocusRing(focusedScale = 1.12f)
                            ) {
                                Icon(
                                    Icons.Filled.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        if (nextEpisode != null) {
                            IconButton(
                                onClick = {
                                    onSaveProgress(getCurrentPosition(), getDuration())
                                    onSwitchEpisode(nextEpisode)
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .focusRequester(centerNextEpFocusRequester)
                                    .focusProperties {
                                        up = topLockFocusRequester
                                        down = if (!request.isLive) seekBarFocusRequester else firstBottomChipRequester
                                        left = if (!request.isLive) centerForwardFocusRequester else centerPlayPauseFocusRequester
                                        right = FocusRequester.Cancel
                                    }
                                    .tvIconFocusRing(focusedScale = 1.12f)
                                    .testTag("player_next_episode_button")
                            ) {
                                Icon(
                                    Icons.Filled.SkipNext,
                                    contentDescription = "Next Episode",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    // Bottom Scrubber + Iconic Catalog Controls (explicit D-pad focus wiring for both ExoPlayer & LibVLC)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        if (!request.isLive) {
                            var seekBarFocused by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (seekBarFocused) 2.dp else 0.dp,
                                        color = if (seekBarFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .background(
                                        color = if (seekBarFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .focusRequester(seekBarFocusRequester)
                                    .focusProperties {
                                        up = centerPlayPauseFocusRequester
                                        down = firstBottomChipRequester
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                    }
                                    .onFocusChanged { seekBarFocused = it.isFocused || it.hasFocus }
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when (keyEvent.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                seekToMs(getCurrentPosition() - 10_000L)
                                                controlsInteractionTick++
                                                showGestureBadge("-10s · ${formatDurationMs(getCurrentPosition())}")
                                                true
                                            }
                                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                seekToMs(getCurrentPosition() + 10_000L)
                                                controlsInteractionTick++
                                                showGestureBadge("+10s · ${formatDurationMs(getCurrentPosition())}")
                                                true
                                            }
                                            KeyEvent.KEYCODE_DPAD_CENTER,
                                            KeyEvent.KEYCODE_ENTER -> {
                                                togglePlayPause()
                                                controlsInteractionTick++
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                                    .focusable()
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("player_seek_bar"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(formatDurationMs(currentPosMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                Slider(
                                    value = seekSliderValue,
                                    onValueChange = { value ->
                                        isUserSeeking = true
                                        seekSliderValue = value
                                        currentPosMs = (value * durationMs).toLong()
                                        controlsInteractionTick++
                                    },
                                    onValueChangeFinished = {
                                        if (durationMs > 0L) seekToMs((seekSliderValue * durationMs).toLong())
                                        isUserSeeking = false
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = if (seekBarFocused) Color.White else MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                        .focusProperties { canFocus = false }
                                )
                                Text(formatDurationMs(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }

                        LazyRow(
                            state = bottomRowState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("player_bottom_controls_row")
                        ) {
                            bottomChipIds.forEachIndexed { idx, chipId ->
                                val prevRequester = if (idx > 0) chipRequester(bottomChipIds[idx - 1]) else FocusRequester.Cancel
                                val nextRequester = if (idx < bottomChipIds.lastIndex) chipRequester(bottomChipIds[idx + 1]) else FocusRequester.Cancel
                                val upTarget = if (!request.isLive) seekBarFocusRequester else centerPlayPauseFocusRequester
                                val chipFocusModifier = Modifier
                                    .focusRequester(chipRequester(chipId))
                                    .focusProperties {
                                        up = upTarget
                                        down = FocusRequester.Cancel
                                        left = prevRequester
                                        right = nextRequester
                                    }
                                    .onFocusChanged { fs ->
                                        if (fs.isFocused) {
                                            controlsInteractionTick++
                                            coroutineScope.launch {
                                                runCatching { bottomRowState.animateScrollToItem(idx) }
                                            }
                                        }
                                    }
                                item(key = chipId) {
                                    when (chipId) {
                                        "channels" -> PlayerToolChip(
                                            icon = Icons.Filled.LiveTv,
                                            label = "Channels (${liveChannels.size})",
                                            highlighted = true,
                                            onClick = {
                                                controlsVisible = false
                                                sidebarInteractionTick++
                                                showLiveChannelSidebar = true
                                            },
                                            modifier = chipFocusModifier.testTag("player_chip_channels")
                                        )
                                        "episodes" -> PlayerToolChip(
                                            icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                            label = "Episodes (${request.seriesEpisodes.size})",
                                            highlighted = true,
                                            onClick = { showEpisodesDialog = true },
                                            modifier = chipFocusModifier.testTag("player_chip_episodes")
                                        )
                                        "next_ep" -> nextEpisode?.let { ep ->
                                            PlayerToolChip(
                                                icon = Icons.Filled.SkipNext,
                                                label = "Next: E${ep.number}",
                                                onClick = {
                                                    onSaveProgress(getCurrentPosition(), getDuration())
                                                    onSwitchEpisode(ep)
                                                },
                                                modifier = chipFocusModifier.testTag("player_chip_next_ep")
                                            )
                                        }
                                        "sources" -> PlayerToolChip(
                                            icon = Icons.Filled.Layers,
                                            label = "Sources (${availableSources.size})",
                                            onClick = { showSourcesDialog = true },
                                            modifier = chipFocusModifier.testTag("player_chip_sources")
                                        )
                                        "boost" -> PlayerToolChip(
                                            icon = Icons.Filled.GraphicEq,
                                            label = "Boost $audioBoostPercent%",
                                            highlighted = audioBoostPercent > 100,
                                            onClick = { showBoosterDialog = true },
                                            modifier = chipFocusModifier.testTag("player_chip_boost")
                                        )
                                        "quality" -> PlayerToolChip(
                                            icon = Icons.Filled.HighQuality,
                                            label = qualityPreset.label,
                                            onClick = { showQualityDialog = true },
                                            modifier = chipFocusModifier.testTag("player_chip_quality")
                                        )
                                        "audio_sub" -> PlayerToolChip(
                                            icon = Icons.Filled.Audiotrack,
                                            label = "Audio/Sub",
                                            onClick = { showTracksDialog = true },
                                            modifier = chipFocusModifier.testTag("player_chip_audio_sub")
                                        )
                                        "fit" -> PlayerToolChip(
                                            icon = Icons.Filled.AspectRatio,
                                            label = aspectMode.label,
                                            onClick = { showFitDialog = true },
                                            modifier = chipFocusModifier.testTag("player_chip_fit")
                                        )
                                        "speed" -> PlayerToolChip(
                                            icon = Icons.Filled.Speed,
                                            label = "${playbackSpeed}x",
                                            onClick = { showSpeedDialog = true },
                                            modifier = chipFocusModifier.testTag("player_chip_speed")
                                        )
                                        "rotate" -> PlayerToolChip(
                                            icon = Icons.Filled.ScreenRotation,
                                            label = if (isLandscape) "Portrait" else "Rotate",
                                            onClick = {
                                                isLandscape = !isLandscape
                                                activity?.requestedOrientation = if (isLandscape) {
                                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                                } else {
                                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                                }
                                            },
                                            modifier = chipFocusModifier.testTag("player_chip_rotate")
                                        )
                                        "pip" -> PlayerToolChip(
                                            icon = Icons.Filled.PictureInPictureAlt,
                                            label = "PiP",
                                            onClick = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                                    runCatching {
                                                        val params = PictureInPictureParams.Builder()
                                                            .setAspectRatio(Rational(16, 9))
                                                            .build()
                                                        activity.enterPictureInPictureMode(params)
                                                    }
                                                }
                                            },
                                            modifier = chipFocusModifier.testTag("player_chip_pip")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live TV Quick Channel List Sidebar Overlay (left side, translucent, keeps video playing behind it)
        if (request.isLive) {
            LiveChannelSidebarOverlay(
                visible = showLiveChannelSidebar,
                channels = liveChannels,
                currentChannelId = activeChannelId,
                recentlyDeleted = recentlyDeletedChannel,
                onSelectChannel = { channel -> switchToLiveChannel(channel, hideSidebar = true) },
                onToggleFavorite = onToggleLiveChannelFavorite,
                onDeleteChannel = { channel -> deleteLiveChannelFromSidebar(channel) },
                onUndoDelete = { deleted ->
                    onUndoDeleteLiveChannel(deleted)
                    recentlyDeletedChannel = null
                },
                onUserInteraction = { sidebarInteractionTick++ },
                onDismiss = { showLiveChannelSidebar = false }
            )
        }
    }
}

@Composable
private fun PlayerToolChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
        else ObsidianBlack.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.18f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .tvFocusable(shape = RoundedCornerShape(12.dp), focusedScale = 1.08f)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (highlighted) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) MaterialTheme.colorScheme.primary else Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EpisodesPlaylistDialog(
    seriesTitle: String,
    episodes: List<EpisodeItem>,
    currentEpisodeId: String?,
    onSelectEpisode: (EpisodeItem) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "$seriesTitle · Episodes (${episodes.size})",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(episodes, key = { "${it.season}_${it.number}_${it.id}" }) { ep ->
                    val isCurrent = ep.id == currentEpisodeId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .clickable { onSelectEpisode(ep) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "S${ep.season}E${ep.number} · ${ep.title}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ep.durationLabel.isNotBlank()) {
                                    Text(
                                        text = if (isCurrent) "Playing now · ${ep.durationLabel}" else ep.durationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusable(shape = RoundedCornerShape(8.dp))
            ) {
                Text("Close")
            }
        }
    )
}

@OptIn(UnstableApi::class)
private fun isNonRecoverablePlaybackError(error: PlaybackException): Boolean {
    val cause = error.cause
    if (cause is HttpDataSource.InvalidResponseCodeException) {
        return cause.responseCode in setOf(401, 403, 404, 410)
    }
    val msg = (error.message.orEmpty() + " " + (cause?.message.orEmpty())).lowercase()
    return msg.contains("403") || msg.contains("404") || msg.contains("cors")
}

@OptIn(UnstableApi::class)
private fun classifyPlaybackError(error: PlaybackException): String {
    val cause = error.cause
    if (cause is HttpDataSource.InvalidResponseCodeException) {
        return when (cause.responseCode) {
            403 -> "403 Forbidden — stream blocked or missing headers. Try Next Source."
            404 -> "404 Not Found — stream unavailable or expired."
            401 -> "401 Unauthorized — token expired or access denied."
            429 -> "429 Too Many Requests — wait a moment and tap Retry."
            in 500..599 -> "Server error (${cause.responseCode}) — try Next Source or Retry."
            else -> "HTTP ${cause.responseCode} — stream unavailable."
        }
    }
    if (cause is SocketTimeoutException || error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT) {
        return "Connection timed out after 15s — check network or try Next Source."
    }
    val msg = (error.message.orEmpty() + " " + (cause?.message.orEmpty())).lowercase()
    return when {
        msg.contains("cors") -> "Stream blocked by CORS — try Next Source."
        msg.contains("cleartext") -> "Insecure HTTP blocked — enable HTTP links in Settings."
        cause is IOException -> "Network error while loading segments — tap Retry or Next Source."
        else -> error.localizedMessage ?: "Low network or unsupported format — try Next Source or LibVLC"
    }
}

/**
 * Builds a Media3 ExoPlayer configured with:
 * - Sanitized custom HTTP headers (User-Agent, Referer, Origin, Cookie, Authorization, behaviorHints.proxyHeaders.request)
 *   forwarded identically to master .m3u8 playlists AND all child .ts/.m4s segment requests
 * - Standard mobile browser User-Agent fallback
 * - 15s connect/read timeouts & automatic segment retry (3 attempts with short backoff; fail-fast on 403/404)
 * - Fast HLS startup buffers & initial <=720p adaptive variant ramp-up
 * - ClearKey DRM session manager when ClearKey kid:key or JWK JSON is provided
 */
@OptIn(UnstableApi::class)
fun createClearKeyExoPlayer(
    context: Context,
    streamUrl: String,
    format: StreamFormat,
    headers: Map<String, String> = emptyMap(),
    drmLicenseType: String? = null,
    drmLicenseKey: String? = null,
    isLive: Boolean = false,
    preferHardwareDecoder: Boolean = true,
    playbackSpeed: Float = 1.0f,
    resumePositionMs: Long = 0L
): ExoPlayer {
    val sanitized = StreamHeaderUtils.sanitizeHeaders(headers)
    val userAgent = StreamHeaderUtils.resolveUserAgent(sanitized, NetStarHttpClient.DEFAULT_USER_AGENT)

    val requestProperties = linkedMapOf<String, String>()
    sanitized.forEach { (k, v) ->
        if (!k.equals("User-Agent", ignoreCase = true) && k.isNotBlank() && v.isNotBlank()) {
            requestProperties[k] = v
        }
    }

    val httpFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(userAgent)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(15_000)
        .setAllowCrossProtocolRedirects(true)
        .apply {
            if (requestProperties.isNotEmpty()) {
                setDefaultRequestProperties(requestProperties)
            }
        }

    // Retry failed segments up to 3 times with short backoff (1s, 2s, 3s); abort immediately on 401/403/404/410
    val errorPolicy = object : DefaultLoadErrorHandlingPolicy(3) {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val exc = loadErrorInfo.exception
            if (exc is HttpDataSource.InvalidResponseCodeException &&
                exc.responseCode in setOf(401, 403, 404, 410)
            ) {
                return C.TIME_UNSET
            }
            if (loadErrorInfo.errorCount > 3) {
                return C.TIME_UNSET
            }
            return when (loadErrorInfo.errorCount) {
                1 -> 1_000L
                2 -> 2_000L
                else -> 3_000L
            }
        }
    }

    val mediaSourceFactory = DefaultMediaSourceFactory(httpFactory)
        .setLoadErrorHandlingPolicy(errorPolicy)

    if (ClearKeyUtils.isClearKeyDrm(drmLicenseType, drmLicenseKey)) {
        val jwkJson = ClearKeyUtils.toClearKeyJwkJson(drmLicenseKey)
        if (!jwkJson.isNullOrBlank()) {
            val drmCallback = LocalMediaDrmCallback(jwkJson.toByteArray(Charsets.UTF_8))
            val drmSessionManager = DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                .build(drmCallback)
            mediaSourceFactory.setDrmSessionManagerProvider { drmSessionManager }
        }
    }

    // Fast startup buffer thresholds with steady cushion to prevent constant pause/resume loops
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 15_000,
            /* maxBufferMs = */ 50_000,
            /* bufferForPlaybackMs = */ if (isLive) 1_000 else 1_200,
            /* bufferForPlaybackAfterRebufferMs = */ 2_500
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    // Start on an adaptive <=720p variant for faster first segment, then lift cap once playing smoothly
    val trackSelector = DefaultTrackSelector(context).apply {
        setParameters(
            buildUponParameters()
                .setMaxVideoSize(1280, 720)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
        )
    }

    val renderersFactory = DefaultRenderersFactory(context).apply {
        setExtensionRendererMode(
            if (preferHardwareDecoder) DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            else DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        )
        setEnableDecoderFallback(true)
    }

    val isHls = format == StreamFormat.HLS || streamUrl.contains(".m3u8", ignoreCase = true)

    return ExoPlayer.Builder(context, renderersFactory)
        .setTrackSelector(trackSelector)
        .setMediaSourceFactory(mediaSourceFactory)
        .setLoadControl(loadControl)
        .build()
        .apply {
            val builder = MediaItem.Builder().setUri(streamUrl)
            when {
                format == StreamFormat.DASH || streamUrl.contains(".mpd", ignoreCase = true) -> {
                    builder.setMimeType(MimeTypes.APPLICATION_MPD)
                }
                isHls -> {
                    builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                }
                format == StreamFormat.SMOOTH -> {
                    builder.setMimeType(MimeTypes.APPLICATION_SS)
                }
                format == StreamFormat.RTSP -> {
                    builder.setMimeType(MimeTypes.APPLICATION_RTSP)
                }
            }
            val mediaItem = builder.build()
            if (isHls && !ClearKeyUtils.isClearKeyDrm(drmLicenseType, drmLicenseKey)) {
                val hlsSource = HlsMediaSource.Factory(httpFactory)
                    .setAllowChunklessPreparation(true)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
                setMediaSource(hlsSource)
            } else {
                setMediaItem(mediaItem)
            }
            setPlaybackSpeed(playbackSpeed)
            if (resumePositionMs > 0L && !isLive) seekTo(resumePositionMs)
            playWhenReady = true
            prepare()
        }
}
