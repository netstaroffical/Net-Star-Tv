package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Message
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.example.data.local.SpeedDialShortcut
import com.example.data.local.WebBridgeShortcutStore
import com.example.data.model.AppSettings
import com.example.data.model.DetectedStream
import com.example.data.model.StreamFormat
import com.example.data.model.StreamHeaderUtils
import com.example.data.network.AdBlockEngine
import com.example.data.network.NetStarHttpClient
import com.example.data.network.StreamSizeProbe
import com.example.ui.components.FormatBadge
import com.example.ui.components.LocalIsTvMode
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import com.example.ui.theme.StarlightCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WebBridgeScreen(
    initialUrl: String,
    settings: AppSettings,
    onBlockedRequest: () -> Unit,
    onPlayStream: (url: String, title: String) -> Unit,
    onDownloadStream: (url: String, title: String) -> Unit,
    onBack: () -> Unit,
    onPlayStreamWithHeaders: (url: String, title: String, headers: Map<String, String>) -> Unit = { url, title, _ ->
        onPlayStream(url, title)
    },
    autoPlaySniffedStream: Boolean = false,
    onAutoPlayStreamAndClose: (url: String, title: String, headers: Map<String, String>) -> Unit = { url, title, headers ->
        onPlayStreamWithHeaders(url, title, headers)
    }
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val density = LocalDensity.current
    val activity = remember(context) { context.findHostActivity() }
    val isTvMode = LocalIsTvMode.current
    val scope = rememberCoroutineScope()
    val shortcutStore = remember { WebBridgeShortcutStore(context.applicationContext) }
    val shortcuts by shortcutStore.shortcuts.collectAsStateWithLifecycle()
    val bookmarks by shortcutStore.bookmarks.collectAsStateWithLifecycle()
    val history by shortcutStore.history.collectAsStateWithLifecycle()

    val startOnHome = remember(initialUrl) {
        val clean = initialUrl.trim().lowercase()
        clean.isBlank() ||
            clean == "about:home" ||
            clean == "about:blank" ||
            clean == "https://duckduckgo.com" ||
            clean == "https://duckduckgo.com/"
    }

    var showHomeDashboard by remember { mutableStateOf(startOnHome) }
    var dashboardSearchQuery by remember { mutableStateOf("") }
    var addressText by remember { mutableStateOf(if (startOnHome) "" else initialUrl) }
    var currentPageUrl by remember { mutableStateOf(if (startOnHome) "about:home" else initialUrl) }
    var currentPageTitle by remember { mutableStateOf(if (startOnHome) "Speed Dial" else "Web Bridge") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var sessionBlockedCount by remember { mutableIntStateOf(0) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    var showStreamsDrawer by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var addShortcutInitialTitle by remember { mutableStateOf("") }
    var addShortcutInitialUrl by remember { mutableStateOf("") }
    var shortcutActionTarget by remember { mutableStateOf<SpeedDialShortcut?>(null) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    val detectedStreams = remember { mutableStateListOf<DetectedStream>() }
    val seenUrls = remember { mutableSetOf<String>() }
    val capturedRequestHeaders = remember { ConcurrentHashMap<String, Map<String, String>>() }
    val autoRoutedUrls = remember { ConcurrentHashMap.newKeySet<String>() }
    val autoSniffProbedUrls = remember { ConcurrentHashMap.newKeySet<String>() }
    val autoSniffFinished = remember(initialUrl, autoPlaySniffedStream) {
        java.util.concurrent.atomic.AtomicBoolean(false)
    }
    val dismissedFallbackUrls = remember { mutableSetOf<String>() }
    var corsFallbackStream by remember { mutableStateOf<DetectedStream?>(null) }
    var corsFallbackReason by remember { mutableStateOf<String?>(null) }

    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    // Fullscreen HTML5 / YouTube video state
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Fresh Full-Screen Cursor Mode state (covers Top Bar -> Webpage/Speed Dial -> Bottom Bar!)
    val topSearchFocusRequester = remember { FocusRequester() }
    val fullScreenCursorFocusRequester = remember { FocusRequester() }
    var cursorEnabled by remember(isTvMode) { mutableStateOf(isTvMode) }
    var isCursorFocused by remember { mutableStateOf(false) }
    var heldCursorKeys by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var screenWidthPx by remember { mutableFloatStateOf(1280f) }
    var screenHeightPx by remember { mutableFloatStateOf(720f) }
    var rootWindowOffsetX by remember { mutableFloatStateOf(0f) }
    var rootWindowOffsetY by remember { mutableFloatStateOf(0f) }
    var topBarHeightPx by remember { mutableFloatStateOf(0f) }
    var bottomBarHeightPx by remember { mutableFloatStateOf(0f) }
    var cursorX by remember { mutableFloatStateOf(640f) }
    var cursorY by remember { mutableFloatStateOf(360f) }
    var clickPulseTick by remember { mutableIntStateOf(0) }
    var showClickPulse by remember { mutableStateOf(false) }

    val cursorEnabledState = rememberUpdatedState(cursorEnabled)
    val showHomeDashboardState = rememberUpdatedState(showHomeDashboard)
    val anyDialogOpen = showAddShortcutDialog || shortcutActionTarget != null || showBookmarksDialog || showHistoryDialog
    val anyDialogOpenState = rememberUpdatedState(anyDialogOpen)
    val fullScreenCursorActive = cursorEnabled && !anyDialogOpen && customFullscreenView == null
    val cursorKeyHandlerRef = remember { mutableStateOf<(android.view.KeyEvent) -> Boolean>({ false }) }

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2_200L)
            statusNotice = null
        }
    }

    LaunchedEffect(clickPulseTick) {
        if (clickPulseTick > 0) {
            showClickPulse = true
            delay(180L)
            showClickPulse = false
        }
    }

    LaunchedEffect(customFullscreenView) {
        val win = activity?.window ?: return@LaunchedEffect
        val controller = WindowInsetsControllerCompat(win, win.decorView)
        if (customFullscreenView != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { win ->
                WindowInsetsControllerCompat(win, win.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Fresh WebView — only intercepts D-pad when full-screen Cursor Mode is ON
    val webView = remember {
        object : WebView(context) {
            override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
                if (cursorEnabledState.value && !anyDialogOpenState.value) {
                    return when (event.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_UP,
                        android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                        android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                        android.view.KeyEvent.KEYCODE_ENTER,
                        android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            cursorKeyHandlerRef.value(event)
                            true
                        }
                        else -> super.dispatchKeyEvent(event)
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            this.settings.javaScriptEnabled = true
            this.settings.domStorageEnabled = true
            this.settings.allowFileAccess = false
            this.settings.allowContentAccess = false
            this.settings.setSupportMultipleWindows(true)
            this.settings.mediaPlaybackRequiresUserGesture = true
            this.settings.loadWithOverviewMode = true
            this.settings.useWideViewPort = true
            this.settings.userAgentString = this.settings.userAgentString + " NetStarBridge/1.0"
            isFocusable = true
            isFocusableInTouchMode = true
        }
    }

    fun wipeWebViewDataCompletely() {
        runCatching { webView.stopLoading() }
        runCatching { webView.clearCache(true) }
        runCatching { webView.clearHistory() }
        runCatching { webView.clearFormData() }
        runCatching { webView.clearMatches() }
        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        detectedStreams.clear()
        seenUrls.clear()
        capturedRequestHeaders.clear()
        autoRoutedUrls.clear()
        dismissedFallbackUrls.clear()
        corsFallbackStream = null
        corsFallbackReason = null
        canGoBack = false
        canGoForward = false
    }

    // One-time full Web Bridge reset (clears old cache, cookies, history, WebStorage, and shortcuts)
    LaunchedEffect(Unit) {
        if (shortcutStore.pendingWebViewDataClear) {
            wipeWebViewDataCompletely()
            shortcutStore.markWebViewDataCleared()
            showHomeDashboard = true
            currentPageUrl = "about:home"
            currentPageTitle = "Speed Dial"
            addressText = ""
            statusNotice = "Web Bridge cleared for a fresh start"
        }
    }

    fun exitCustomFullscreen() {
        val callback = customViewCallback
        customFullscreenView = null
        customViewCallback = null
        runCatching { callback?.onCustomViewHidden() }
    }

    // Dispatches a real touch tap relative to the full root window so Top Bar, Webpage, Speed Dial, AND Bottom Bar all click cleanly!
    fun dispatchGlobalCursorTap(localX: Float, localY: Float) {
        clickPulseTick++
        val targetView = hostView.rootView ?: hostView
        val winX = rootWindowOffsetX + localX
        val winY = rootWindowOffsetY + localY
        val downTime = SystemClock.uptimeMillis()
        val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, winX, winY, 0)
        val upEvent = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, winX, winY, 0)
        runCatching {
            targetView.dispatchTouchEvent(downEvent)
            targetView.dispatchTouchEvent(upEvent)
        }
        downEvent.recycle()
        upEvent.recycle()
    }

    // Handles ALL D-pad & OK keys when full-screen Cursor Mode is ON (covering Top Bar to Bottom Bar)
    fun handleFullScreenCursorKey(nativeEvent: android.view.KeyEvent): Boolean {
        if (!fullScreenCursorActive) return false
        val code = nativeEvent.keyCode
        val maxX = (screenWidthPx - 8f).coerceAtLeast(8f)
        val maxY = (screenHeightPx - 8f).coerceAtLeast(8f)
        val tapNudgePx = with(density) { 12.dp.toPx() }
        val edgePx = with(density) { 60.dp.toPx() }
        val webTop = topBarHeightPx
        val webBottom = (screenHeightPx - bottomBarHeightPx).coerceAtLeast(webTop)
        val onWebArea = !showHomeDashboardState.value && !showStreamsDrawer && cursorY in webTop..webBottom

        return when (code) {
            android.view.KeyEvent.KEYCODE_DPAD_UP,
            android.view.KeyEvent.KEYCODE_DPAD_DOWN,
            android.view.KeyEvent.KEYCODE_DPAD_LEFT,
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (nativeEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                    if (nativeEvent.repeatCount == 0) {
                        when (code) {
                            android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                if (onWebArea && cursorY <= webTop + edgePx && webView.canScrollVertically(-1)) {
                                    webView.scrollBy(0, -with(density) { 26.dp.roundToPx() })
                                } else {
                                    cursorY = (cursorY - tapNudgePx).coerceAtLeast(8f)
                                }
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                if (onWebArea && cursorY >= webBottom - edgePx && webView.canScrollVertically(1)) {
                                    webView.scrollBy(0, with(density) { 26.dp.roundToPx() })
                                } else {
                                    cursorY = (cursorY + tapNudgePx).coerceAtMost(maxY)
                                }
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                if (onWebArea && cursorX <= edgePx && webView.canScrollHorizontally(-1)) {
                                    webView.scrollBy(-with(density) { 26.dp.roundToPx() }, 0)
                                }
                                cursorX = (cursorX - tapNudgePx).coerceAtLeast(8f)
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (onWebArea && cursorX >= screenWidthPx - edgePx && webView.canScrollHorizontally(1)) {
                                    webView.scrollBy(with(density) { 26.dp.roundToPx() }, 0)
                                }
                                cursorX = (cursorX + tapNudgePx).coerceAtMost(maxX)
                            }
                        }
                        heldCursorKeys = heldCursorKeys + code
                    }
                } else if (nativeEvent.action == android.view.KeyEvent.ACTION_UP) {
                    heldCursorKeys = heldCursorKeys - code
                }
                true
            }
            android.view.KeyEvent.KEYCODE_DPAD_CENTER,
            android.view.KeyEvent.KEYCODE_ENTER,
            android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (nativeEvent.action == android.view.KeyEvent.ACTION_DOWN && nativeEvent.repeatCount == 0) {
                    dispatchGlobalCursorTap(cursorX, cursorY)
                }
                true
            }
            else -> false
        }
    }

    cursorKeyHandlerRef.value = { ev -> handleFullScreenCursorKey(ev) }

    // Frame-rate-independent smooth acceleration loop while D-pad is held in full-screen Cursor Mode
    val anyCursorKeyHeld = heldCursorKeys.isNotEmpty()
    LaunchedEffect(fullScreenCursorActive, anyCursorKeyHeld) {
        if (!fullScreenCursorActive) {
            heldCursorKeys = emptySet()
            return@LaunchedEffect
        }
        if (!anyCursorKeyHeld) return@LaunchedEffect
        val d = density.density
        val edgePx = 60f * d
        val baseSpeedPx = 340f * d
        val maxSpeedPx = 1200f * d
        val baseScrollPx = 420f * d
        val extraScrollPx = 580f * d
        var elapsed = 0f
        var lastNanos = withFrameNanos { it }
        while (fullScreenCursorActive && heldCursorKeys.isNotEmpty()) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNanos = now
            elapsed += dt
            val accel = (elapsed / 0.50f).coerceIn(0f, 1f)
            val stepPx = (baseSpeedPx + (maxSpeedPx - baseSpeedPx) * (accel * accel)) * dt
            val scrollPx = ((baseScrollPx + extraScrollPx * accel) * dt).toInt().coerceAtLeast(1)
            val maxX = (screenWidthPx - 8f).coerceAtLeast(8f)
            val maxY = (screenHeightPx - 8f).coerceAtLeast(8f)
            val webTop = topBarHeightPx
            val webBottom = (screenHeightPx - bottomBarHeightPx).coerceAtLeast(webTop)
            val onWebArea = !showHomeDashboard && !showStreamsDrawer && cursorY in webTop..webBottom
            val active = heldCursorKeys
            if (android.view.KeyEvent.KEYCODE_DPAD_UP in active) {
                if (onWebArea && cursorY <= webTop + edgePx && webView.canScrollVertically(-1)) {
                    webView.scrollBy(0, -scrollPx)
                } else {
                    cursorY = (cursorY - stepPx).coerceAtLeast(8f)
                }
            }
            if (android.view.KeyEvent.KEYCODE_DPAD_DOWN in active) {
                if (onWebArea && cursorY >= webBottom - edgePx && webView.canScrollVertically(1)) {
                    webView.scrollBy(0, scrollPx)
                } else {
                    cursorY = (cursorY + stepPx).coerceAtMost(maxY)
                }
            }
            if (android.view.KeyEvent.KEYCODE_DPAD_LEFT in active) {
                cursorX = (cursorX - stepPx).coerceAtLeast(8f)
                if (onWebArea && cursorX <= edgePx && webView.canScrollHorizontally(-1)) {
                    webView.scrollBy(-scrollPx, 0)
                }
            }
            if (android.view.KeyEvent.KEYCODE_DPAD_RIGHT in active) {
                cursorX = (cursorX + stepPx).coerceAtMost(maxX)
                if (onWebArea && cursorX >= screenWidthPx - edgePx && webView.canScrollHorizontally(1)) {
                    webView.scrollBy(scrollPx, 0)
                }
            }
        }
    }

    // Hand initial focus cleanly depending on Cursor Mode ON vs OFF (Keypad Mode)
    LaunchedEffect(fullScreenCursorActive) {
        delay(80L)
        if (fullScreenCursorActive) {
            runCatching { fullScreenCursorFocusRequester.requestFocus() }
        } else if (!anyDialogOpen) {
            heldCursorKeys = emptySet()
            isCursorFocused = false
            webView.isFocusable = true
            webView.isFocusableInTouchMode = true
            runCatching { topSearchFocusRequester.requestFocus() }
        }
    }

    fun sortDetectedStreams() {
        val sorted = detectedStreams.sortedWith(
            compareByDescending<DetectedStream> { it.sizeBytes != null && it.sizeBytes > 0L }
                .thenByDescending { it.sizeBytes ?: -1L }
                .thenByDescending { it.hlsBandwidthBps != null && it.hlsBandwidthBps > 0L }
                .thenByDescending { it.hlsBandwidthBps ?: -1L }
                .thenByDescending { it.sizeLabel?.contains("p", ignoreCase = true) == true }
                .thenByDescending { it.detectedAtMs }
        )
        detectedStreams.clear()
        detectedStreams.addAll(sorted)
    }

    fun buildHeadersForStream(streamUrl: String, fallbackPageUrl: String = currentPageUrl): Map<String, String> {
        val merged = linkedMapOf<String, String>()
        merged.putAll(buildPageHeaders(fallbackPageUrl, NetStarHttpClient.DEFAULT_USER_AGENT))
        capturedRequestHeaders[streamUrl]?.forEach { (key, value) ->
            val normalized = StreamHeaderUtils.normalizeHeaderName(key)
            if (normalized.equals("User-Agent", ignoreCase = true) && value.contains("NetStarBridge")) {
                return@forEach
            }
            merged[normalized] = value
        }
        runCatching { CookieManager.getInstance().getCookie(streamUrl) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && merged.keys.none { k -> k.equals("Cookie", ignoreCase = true) } }
            ?.let { merged["Cookie"] = it }
        if (merged.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            merged["User-Agent"] = NetStarHttpClient.DEFAULT_USER_AGENT
        }
        return StreamHeaderUtils.sanitizeHeaders(merged)
    }

    fun navigateToUrl(rawInput: String) {
        val clean = rawInput.trim()
        if (clean.isBlank()) return
        val target = normalizeDuckDuckGoOrUrl(clean)
        corsFallbackStream = null
        corsFallbackReason = null
        showStreamsDrawer = false
        showBookmarksDialog = false
        showHistoryDialog = false
        showHomeDashboard = false
        currentPageUrl = target
        addressText = target
        webView.loadUrl(target)
    }

    fun openHomeDashboard() {
        corsFallbackStream = null
        corsFallbackReason = null
        showStreamsDrawer = false
        showHomeDashboard = true
        currentPageTitle = "Speed Dial"
        addressText = ""
    }

    fun triggerAddToSpeedDial() {
        if (!showHomeDashboard && currentPageUrl.startsWith("http", ignoreCase = true)) {
            val saved = shortcutStore.addShortcut(currentPageTitle, currentPageUrl, pinned = true)
            statusNotice = if (saved != null) "Added \"${saved.title}\" to Speed Dial" else "Could not add URL"
        } else {
            addShortcutInitialTitle = ""
            addShortcutInitialUrl = ""
            showAddShortcutDialog = true
        }
    }

    fun recordDetectedStream(url: String) {
        if (seenUrls.add(url)) {
            val format = AdBlockEngine.detectFormat(url)
            val isHls = format == StreamFormat.HLS || url.contains(".m3u8", ignoreCase = true)
            val initialItem = DetectedStream(
                url = url,
                format = format,
                pageTitle = currentPageTitle.ifBlank { "Web Video" },
                sizeLabel = if (isHls) "Checking HLS..." else "Checking size...",
                isSizeLoading = true
            )
            postToMain(webView) {
                detectedStreams.add(0, initialItem)
                sortDetectedStreams()
            }
            val headers = buildHeadersForStream(url)
            scope.launch {
                val info = StreamSizeProbe.probe(url = url, headers = headers, isHlsHint = isHls)
                postToMain(webView) {
                    val idx = detectedStreams.indexOfFirst { it.url == url }
                    if (idx >= 0) {
                        val existing = detectedStreams[idx]
                        detectedStreams[idx] = existing.copy(
                            sizeBytes = info.sizeBytes,
                            sizeLabel = info.label,
                            hlsBandwidthBps = info.hlsBandwidthBps,
                            isSizeLoading = false
                        )
                        sortDetectedStreams()
                    }
                }
            }
        }
    }

    fun triggerCorsFallback(url: String, reason: String) {
        if (!isAdaptiveStreamUrl(url)) return
        recordDetectedStream(url)
        val format = AdBlockEngine.detectFormat(url)
        postToMain(webView) {
            if (url !in dismissedFallbackUrls) {
                corsFallbackStream = DetectedStream(
                    url = url,
                    format = format,
                    pageTitle = currentPageTitle.ifBlank { "Web Stream" }
                )
                corsFallbackReason = reason.ifBlank { "CORS / HTTP error" }
            }
        }
    }

    fun injectPageScripts(view: WebView?, url: String?) {
        view?.evaluateJavascript(KEYPAD_FOCUS_BORDER_CSS_JS, null)
        if (settings.adBlockEnabled && !url.isNullOrBlank() && AdBlockEngine.isYouTubeUrl(url)) {
            view?.evaluateJavascript(YOUTUBE_ADBLOCK_JS, null)
        }
    }

    DisposableEffect(webView, settings) {
        val playerBridge = object {
            @JavascriptInterface
            fun onStreamError(rawUrl: String?, reason: String?) {
                val candidate = rawUrl?.trim().orEmpty()
                if (candidate.isEmpty() || candidate.length > 2048) return
                if (!isAdaptiveStreamUrl(candidate)) return
                val safeReason = reason?.trim()?.take(48).orEmpty().ifBlank { "CORS / blocked" }
                triggerCorsFallback(candidate, safeReason)
            }
        }
        webView.addJavascriptInterface(playerBridge, "NetStarPlayerBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return super.shouldInterceptRequest(view, request)
                val reason = AdBlockEngine.evaluateRequest(reqUrl, currentPageUrl, settings)
                if (reason != null) {
                    postToMain(webView) {
                        sessionBlockedCount++
                        onBlockedRequest()
                    }
                    return WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        204,
                        "Blocked by Net Star Ad-Shield",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                if (autoPlaySniffedStream && !autoSniffFinished.get()) {
                    val reqUa = request.requestHeaders?.entries
                        ?.firstOrNull { it.key.equals("User-Agent", true) }?.value
                    if (isStrongSnifferStreamUrl(reqUrl, request.requestHeaders) && autoSniffFinished.compareAndSet(false, true)) {
                        val sanitized = extractAllowedHeaders(request.requestHeaders)
                        if (sanitized.isNotEmpty()) {
                            capturedRequestHeaders[reqUrl] = sanitized
                        }
                        val headers = buildSnifferPlaybackHeaders(
                            streamUrl = reqUrl,
                            referer = currentPageUrl,
                            userAgent = reqUa
                        )
                        val title = currentPageTitle.ifBlank { "Web Stream" }
                        postToMain(webView) {
                            webView.stopLoading()
                            onAutoPlayStreamAndClose(reqUrl, title, headers)
                        }
                        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                    } else if (isAmbiguousSnifferStreamCandidate(reqUrl) && autoSniffProbedUrls.add(reqUrl)) {
                        val headers = buildSnifferPlaybackHeaders(
                            streamUrl = reqUrl,
                            referer = currentPageUrl,
                            userAgent = reqUa
                        )
                        val title = currentPageTitle.ifBlank { "Web Stream" }
                        Thread {
                            if (autoSniffFinished.get()) return@Thread
                            if (probeUrlForVideoContentType(reqUrl, headers) &&
                                autoSniffFinished.compareAndSet(false, true)
                            ) {
                                postToMain(webView) {
                                    webView.stopLoading()
                                    onAutoPlayStreamAndClose(reqUrl, title, headers)
                                }
                            }
                        }.start()
                    }
                }
                if (AdBlockEngine.isPlayableStreamUrl(reqUrl)) {
                    val sanitized = extractAllowedHeaders(request.requestHeaders)
                    if (sanitized.isNotEmpty()) {
                        capturedRequestHeaders[reqUrl] = sanitized
                    }
                    recordDetectedStream(reqUrl)
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val reqUrl = request?.url?.toString() ?: return false
                if (autoPlaySniffedStream && !autoSniffFinished.get() &&
                    isStrongSnifferStreamUrl(reqUrl, request.requestHeaders) &&
                    autoSniffFinished.compareAndSet(false, true)
                ) {
                    val headers = buildSnifferPlaybackHeaders(
                        streamUrl = reqUrl,
                        referer = currentPageUrl,
                        userAgent = runCatching { view?.settings?.userAgentString }.getOrNull()
                    )
                    val title = currentPageTitle.ifBlank { "Web Stream" }
                    postToMain(webView) {
                        webView.stopLoading()
                        onAutoPlayStreamAndClose(reqUrl, title, headers)
                    }
                    return true
                }
                if (reqUrl.startsWith("http://", true) || reqUrl.startsWith("https://", true)) {
                    postToMain(webView) { showHomeDashboard = false }
                }
                if (settings.adBlockEnabled && settings.blockPopups) {
                    val reason = AdBlockEngine.evaluateRequest(reqUrl, currentPageUrl, settings)
                    if (reason != null) {
                        sessionBlockedCount++
                        onBlockedRequest()
                        return true
                    }
                }
                return false
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                val reqUrl = request?.url?.toString() ?: return
                val code = errorResponse?.statusCode ?: return
                if (code !in setOf(401, 403, 404, 410)) return
                if (!isAdaptiveStreamUrl(reqUrl)) return
                val sanitized = extractAllowedHeaders(request.requestHeaders)
                if (sanitized.isNotEmpty()) {
                    capturedRequestHeaders[reqUrl] = sanitized
                }
                val reason = if (code == 403) "403 Forbidden" else "HTTP $code"
                if (request.isForMainFrame && autoRoutedUrls.add(reqUrl)) {
                    val headers = buildHeadersForStream(reqUrl)
                    postToMain(webView) {
                        onPlayStreamWithHeaders(reqUrl, currentPageTitle.ifBlank { "Web Stream" }, headers)
                    }
                } else {
                    triggerCorsFallback(reqUrl, reason)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                val reqUrl = request?.url?.toString() ?: return
                if (!isAdaptiveStreamUrl(reqUrl)) return
                val sanitized = extractAllowedHeaders(request.requestHeaders)
                if (sanitized.isNotEmpty()) {
                    capturedRequestHeaders[reqUrl] = sanitized
                }
                val reason = error?.description?.toString()?.take(32)?.ifBlank { "CORS / network" }
                    ?: "CORS / network"
                if (request.isForMainFrame && autoRoutedUrls.add(reqUrl)) {
                    val headers = buildHeadersForStream(reqUrl)
                    postToMain(webView) {
                        onPlayStreamWithHeaders(reqUrl, currentPageTitle.ifBlank { "Web Stream" }, headers)
                    }
                } else {
                    triggerCorsFallback(reqUrl, reason)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val loadedUrl = url.orEmpty()
                val pageTitle = view?.title?.takeIf { it.isNotBlank() }
                if (loadedUrl.startsWith("http://", true) || loadedUrl.startsWith("https://", true)) {
                    currentPageUrl = loadedUrl
                    if (!showHomeDashboard) {
                        addressText = loadedUrl
                    }
                    shortcutStore.recordHistory(loadedUrl, pageTitle)
                }
                pageTitle?.let { if (!showHomeDashboard) currentPageTitle = it }
                canGoBack = view?.canGoBack() == true
                canGoForward = view?.canGoForward() == true
                view?.evaluateJavascript(STREAM_ERROR_HOOK_JS, null)
                injectPageScripts(view, loadedUrl)
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                canGoBack = view?.canGoBack() == true
                canGoForward = view?.canGoForward() == true
                injectPageScripts(view, url)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadProgress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank() && !showHomeDashboard) currentPageTitle = title
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) return
                if (customFullscreenView != null) {
                    runCatching { callback?.onCustomViewHidden() }
                    return
                }
                customFullscreenView = view
                customViewCallback = callback
            }

            override fun onHideCustomView() {
                exitCustomFullscreen()
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (settings.adBlockEnabled && settings.blockPopups) {
                    sessionBlockedCount++
                    onBlockedRequest()
                    return false
                }
                return false
            }
        }
        onDispose {
            exitCustomFullscreen()
            webView.removeJavascriptInterface("NetStarPlayerBridge")
        }
    }

    DisposableEffect(Unit) {
        if (!startOnHome) {
            webView.loadUrl(initialUrl)
        }
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    BackHandler(enabled = true) {
        when {
            customFullscreenView != null -> exitCustomFullscreen()
            shortcutActionTarget != null -> shortcutActionTarget = null
            showAddShortcutDialog -> showAddShortcutDialog = false
            showBookmarksDialog -> showBookmarksDialog = false
            showHistoryDialog -> showHistoryDialog = false
            showStreamsDrawer -> showStreamsDrawer = false
            !showHomeDashboard && webView.canGoBack() -> {
                webView.goBack()
                canGoBack = webView.canGoBack()
                canGoForward = webView.canGoForward()
            }
            !showHomeDashboard -> openHomeDashboard()
            else -> onBack()
        }
    }

    val isCurrentPageBookmarked = remember(currentPageUrl, bookmarks) {
        !showHomeDashboard && shortcutStore.isBookmarked(currentPageUrl)
    }
    val keypadBorderEnabled = !cursorEnabled
    val forwardAvailable = canGoForward || (showHomeDashboard && webView.url?.startsWith("http", true) == true)

    // Root container covering Top Bar -> Speed Dial / WebView -> Bottom Bar
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                rootWindowOffsetX = pos.x
                rootWindowOffsetY = pos.y
            }
            .onSizeChanged { sz ->
                if (sz.width > 0 && sz.height > 0) {
                    val prevW = screenWidthPx
                    val prevH = screenHeightPx
                    screenWidthPx = sz.width.toFloat()
                    screenHeightPx = sz.height.toFloat()
                    if (prevW == 1280f && cursorX == 640f) {
                        cursorX = screenWidthPx / 2f
                    } else {
                        cursorX = cursorX.coerceIn(8f, (screenWidthPx - 8f).coerceAtLeast(8f))
                    }
                    if (prevH == 720f && cursorY == 360f) {
                        cursorY = screenHeightPx / 2f
                    } else {
                        cursorY = cursorY.coerceIn(8f, (screenHeightPx - 8f).coerceAtLeast(8f))
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isTvMode) Modifier.statusBarsPadding() else Modifier)
        ) {
            // === TOP BAR: Search (DuckDuckGo) + Reload + Cursor ON/OFF + Add to Speed Dial + Video Identifier + Close ===
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { topBarHeightPx = it.height.toFloat() }
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = if (isTvMode) 3.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        OutlinedTextField(
                            value = addressText,
                            onValueChange = { addressText = it },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search DuckDuckGo",
                                    tint = StarlightCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            placeholder = {
                                Text(
                                    text = "Search DuckDuckGo or URL...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigateToUrl(addressText) }),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(topSearchFocusRequester)
                                .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = RoundedCornerShape(12.dp))
                                .testTag("web_bridge_address_input")
                        )

                        IconButton(
                            onClick = {
                                if (!showHomeDashboard) {
                                    webView.reload()
                                    statusNotice = "Reloading page..."
                                } else if (addressText.isNotBlank()) {
                                    navigateToUrl(addressText)
                                }
                            },
                            modifier = Modifier
                                .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                                .testTag("web_bridge_reload_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reload")
                        }

                        IconButton(
                            onClick = {
                                val next = !cursorEnabled
                                heldCursorKeys = emptySet()
                                cursorEnabled = next
                                statusNotice = if (next) "Cursor Mode ON" else "Keypad Mode ON"
                                if (!next) {
                                    isCursorFocused = false
                                    webView.isFocusable = true
                                    webView.isFocusableInTouchMode = true
                                    runCatching { topSearchFocusRequester.requestFocus() }
                                }
                            },
                            modifier = Modifier
                                .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                                .testTag("web_bridge_cursor_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mouse,
                                contentDescription = if (cursorEnabled) "Cursor ON" else "Cursor OFF",
                                tint = if (cursorEnabled) StarlightCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { triggerAddToSpeedDial() },
                            modifier = Modifier
                                .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                                .testTag("web_bridge_add_speed_dial_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddToHomeScreen,
                                contentDescription = "Add to Speed Dial",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = { showStreamsDrawer = !showStreamsDrawer },
                            modifier = Modifier
                                .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                                .testTag("web_bridge_detected_button")
                        ) {
                            Box {
                                Icon(
                                    Icons.Filled.VideoLibrary,
                                    contentDescription = "Video identifier",
                                    tint = if (detectedStreams.isNotEmpty()) StarlightCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (detectedStreams.isNotEmpty()) {
                                    Badge(
                                        containerColor = StarlightCyan,
                                        contentColor = ObsidianBlack,
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Text("${detectedStreams.size}")
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                                .testTag("web_bridge_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Exit Web Bridge")
                        }
                    }

                    // Slim status strip: Ad-Shield + mode indicator + video count / toast
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (settings.adBlockEnabled) ShieldEmeraldContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = if (settings.adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (settings.adBlockEnabled) "Ad-Shield: $sessionBlockedCount" else "Ad-Shield OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (settings.adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = statusNotice
                                ?: if (detectedStreams.isNotEmpty()) {
                                    "${detectedStreams.size} video(s) · ${if (cursorEnabled) "Cursor" else "Keypad"}"
                                } else {
                                    "DuckDuckGo · ExoPlayer · ${if (cursorEnabled) "Cursor" else "Keypad"}"
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (statusNotice != null || detectedStreams.isNotEmpty()) StarlightCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!showHomeDashboard && loadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            color = StarlightCyan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }
                }
            }

            // Active Sniffer Banner when opened from Smart Sources fallback
            AnimatedVisibility(visible = autoPlaySniffedStream && !showHomeDashboard) {
                Surface(
                    color = ShieldEmeraldContainer,
                    border = BorderStroke(1.dp, ShieldEmerald.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = null,
                            tint = ShieldEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sniffer active — tap Play or Download to open in ExoPlayer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // CORS / 403 Native ExoPlayer Fallback Banner
            AnimatedVisibility(visible = corsFallbackStream != null && !showHomeDashboard) {
                val fallback = corsFallbackStream
                if (fallback != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, StarlightCyan.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FormatBadge(text = fallback.format.badge)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Play in ExoPlayer",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                                Text(
                                    text = corsFallbackReason ?: "CORS or headers required",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    val headers = buildHeadersForStream(fallback.url)
                                    corsFallbackStream = null
                                    corsFallbackReason = null
                                    onPlayStreamWithHeaders(fallback.url, fallback.pageTitle, headers)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StarlightCyan,
                                    contentColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = RoundedCornerShape(10.dp))
                                    .testTag("web_bridge_native_fallback_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play", maxLines = 1)
                            }
                            IconButton(
                                onClick = {
                                    dismissedFallbackUrls.add(fallback.url)
                                    corsFallbackStream = null
                                    corsFallbackReason = null
                                },
                                modifier = Modifier.webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                            }
                        }
                    }
                }
            }

            // Video Identifier Drawer — exact file size & HLS quality/bandwidth sorted largest first
            AnimatedVisibility(visible = showStreamsDrawer) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, StarlightCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (detectedStreams.isEmpty()) {
                        Text(
                            text = "No videos detected yet. Open a page with .mp4, .mkv, .webm, .m3u8, or .mpd video streams to see their sizes and play in ExoPlayer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(236.dp)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(detectedStreams, key = { it.url }) { stream ->
                                val sizeDisplay = stream.sizeLabel ?: "Size unknown"
                                val isLargeFile = (stream.sizeBytes ?: 0L) >= 150L * 1024L * 1024L
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = if (isLargeFile) BorderStroke(1.dp, ShieldEmerald.copy(alpha = 0.55f)) else null
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FormatBadge(text = stream.format.badge)
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stream.url.substringAfterLast('/').substringBefore('?').ifBlank { stream.url },
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (stream.isSizeLoading) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(10.dp),
                                                        strokeWidth = 1.5.dp,
                                                        color = StarlightCyan
                                                    )
                                                }
                                                Text(
                                                    text = sizeDisplay,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = when {
                                                        isLargeFile -> ShieldEmerald
                                                        stream.sizeLabel?.contains("p", ignoreCase = true) == true -> StarlightCyan
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (stream.format in setOf(StreamFormat.MP4, StreamFormat.MKV, StreamFormat.WEBM, StreamFormat.MOV)) {
                                            IconButton(
                                                onClick = { onDownloadStream(stream.url, stream.pageTitle) },
                                                modifier = Modifier.webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = "Download stream", tint = StarlightCyan)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                val headers = buildHeadersForStream(stream.url)
                                                onPlayStreamWithHeaders(stream.url, stream.pageTitle, headers)
                                            },
                                            modifier = Modifier.webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play in ExoPlayer", tint = StarlightCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // === CENTER AREA: Clean Speed Dial Home OR Live WebView ===
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier.fillMaxSize()
                )

                if (showHomeDashboard) {
                    CleanSpeedDialHome(
                        searchQuery = dashboardSearchQuery,
                        onSearchQueryChange = { dashboardSearchQuery = it },
                        onSubmitSearch = { q ->
                            if (q.isNotBlank()) {
                                navigateToUrl(q)
                                dashboardSearchQuery = ""
                            }
                        },
                        shortcuts = shortcuts,
                        keypadBorderEnabled = keypadBorderEnabled,
                        onOpenShortcut = { shortcut -> navigateToUrl(shortcut.url) },
                        onLongPressShortcut = { shortcut -> shortcutActionTarget = shortcut },
                        onAddShortcut = {
                            addShortcutInitialTitle = ""
                            addShortcutInitialUrl = ""
                            showAddShortcutDialog = true
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }

            // === BOTTOM BAR: Backward + Forward + Bookmark + Home + History ===
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!isTvMode) Modifier.navigationBarsPadding() else Modifier)
                    .onSizeChanged { bottomBarHeightPx = it.height.toFloat() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomNavAction(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = "Back",
                        enabled = true,
                        highlighted = false,
                        keypadBorderEnabled = keypadBorderEnabled,
                        testTag = "web_bridge_back_button",
                        onClick = {
                            if (!showHomeDashboard && webView.canGoBack()) {
                                webView.goBack()
                                canGoBack = webView.canGoBack()
                                canGoForward = webView.canGoForward()
                            } else if (!showHomeDashboard) {
                                openHomeDashboard()
                            } else {
                                onBack()
                            }
                        }
                    )
                    BottomNavAction(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        label = "Forward",
                        enabled = forwardAvailable,
                        highlighted = false,
                        keypadBorderEnabled = keypadBorderEnabled,
                        testTag = "web_bridge_forward_button",
                        onClick = {
                            if (showHomeDashboard && webView.url?.startsWith("http", true) == true) {
                                showHomeDashboard = false
                                addressText = webView.url.orEmpty()
                            } else if (webView.canGoForward()) {
                                webView.goForward()
                                canGoBack = webView.canGoBack()
                                canGoForward = webView.canGoForward()
                            }
                        }
                    )
                    BottomNavAction(
                        icon = if (isCurrentPageBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        label = "Bookmark",
                        enabled = true,
                        highlighted = isCurrentPageBookmarked,
                        keypadBorderEnabled = keypadBorderEnabled,
                        testTag = "web_bridge_bookmark_button",
                        onClick = { showBookmarksDialog = true }
                    )
                    BottomNavAction(
                        icon = Icons.Filled.Home,
                        label = "Home",
                        enabled = true,
                        highlighted = showHomeDashboard,
                        keypadBorderEnabled = keypadBorderEnabled,
                        testTag = "web_bridge_home_button",
                        onClick = { openHomeDashboard() }
                    )
                    BottomNavAction(
                        icon = Icons.Filled.History,
                        label = "History",
                        enabled = true,
                        highlighted = history.isNotEmpty() && showHistoryDialog,
                        keypadBorderEnabled = keypadBorderEnabled,
                        testTag = "web_bridge_history_button",
                        onClick = { showHistoryDialog = true }
                    )
                }
            }
        }

        // === FULL-SCREEN CURSOR OVERLAY (Top Bar -> Webpage / Speed Dial -> Bottom Bar) ===
        // Completely omitted (non-focusable, zero key interception) when Cursor Mode is OFF!
        if (fullScreenCursorActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(fullScreenCursorFocusRequester)
                    .onFocusChanged { state ->
                        isCursorFocused = state.isFocused
                        if (!state.isFocused) {
                            heldCursorKeys = emptySet()
                        }
                    }
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        handleFullScreenCursorKey(ev.nativeKeyEvent)
                    }
                    .testTag("web_bridge_fullscreen_cursor_layer")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tip = Offset(cursorX, cursorY)
                    if (showClickPulse) {
                        drawCircle(
                            color = StarlightCyan.copy(alpha = 0.35f),
                            radius = 28f,
                            center = tip
                        )
                        drawCircle(
                            color = StarlightCyan,
                            radius = 18f,
                            center = tip,
                            style = Stroke(width = 3f)
                        )
                    }
                    val arrow = Path().apply {
                        moveTo(tip.x, tip.y)
                        lineTo(tip.x, tip.y + 34f)
                        lineTo(tip.x + 9f, tip.y + 25f)
                        lineTo(tip.x + 17f, tip.y + 39f)
                        lineTo(tip.x + 23f, tip.y + 36f)
                        lineTo(tip.x + 15f, tip.y + 22f)
                        lineTo(tip.x + 27f, tip.y + 22f)
                        close()
                    }
                    drawPath(path = arrow, color = StarlightCyan)
                    drawPath(path = arrow, color = ObsidianBlack, style = Stroke(width = 2.6f))
                }
            }
        }

        // === FULLSCREEN HTML5 / YOUTUBE VIDEO OVERLAY ===
        val fsView = customFullscreenView
        if (fsView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("web_bridge_fullscreen_overlay")
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            setBackgroundColor(AndroidColor.BLACK)
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    update = { container ->
                        if (fsView.parent !== container) {
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            container.removeAllViews()
                            container.addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showAddShortcutDialog) {
        AddShortcutDialog(
            initialTitle = addShortcutInitialTitle,
            initialUrl = addShortcutInitialUrl,
            onDismiss = { showAddShortcutDialog = false },
            onSave = { name, rawUrl ->
                shortcutStore.addShortcut(name, rawUrl, pinned = true)
                statusNotice = "Shortcut added to Speed Dial"
                showAddShortcutDialog = false
            }
        )
    }

    shortcutActionTarget?.let { target ->
        ShortcutActionDialog(
            target = target,
            onDismiss = { shortcutActionTarget = null },
            onTogglePin = {
                shortcutStore.togglePin(target.id)
                shortcutActionTarget = null
            },
            onDelete = {
                shortcutStore.deleteShortcut(target.id)
                shortcutActionTarget = null
            }
        )
    }

    if (showBookmarksDialog) {
        BookmarksDialog(
            currentUrl = if (showHomeDashboard) null else currentPageUrl,
            currentTitle = currentPageTitle,
            isCurrentBookmarked = isCurrentPageBookmarked,
            bookmarks = bookmarks,
            onToggleCurrent = {
                val added = shortcutStore.toggleBookmark(currentPageTitle, currentPageUrl)
                statusNotice = if (added) "Bookmarked page" else "Bookmark removed"
            },
            onOpenUrl = { url ->
                showBookmarksDialog = false
                navigateToUrl(url)
            },
            onDeleteBookmark = { id -> shortcutStore.removeBookmark(id) },
            onDismiss = { showBookmarksDialog = false }
        )
    }

    if (showHistoryDialog) {
        HistoryDialog(
            history = history,
            onOpenUrl = { url ->
                showHistoryDialog = false
                navigateToUrl(url)
            },
            onDeleteEntry = { id -> shortcutStore.removeHistoryEntry(id) },
            onClearAllData = {
                wipeWebViewDataCompletely()
                shortcutStore.clearAllBrowserData()
                showHistoryDialog = false
                openHomeDashboard()
                statusNotice = "All browser data cleared"
            },
            onDismiss = { showHistoryDialog = false }
        )
    }
}

@Composable
private fun BottomNavAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    highlighted: Boolean,
    keypadBorderEnabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        highlighted -> StarlightCyan
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = RoundedCornerShape(12.dp))
            .then(
                if (enabled) Modifier.combinedClickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CleanSpeedDialHome(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    shortcuts: List<SpeedDialShortcut>,
    keypadBorderEnabled: Boolean,
    onOpenShortcut: (SpeedDialShortcut) -> Unit,
    onLongPressShortcut: (SpeedDialShortcut) -> Unit,
    onAddShortcut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "NetStar Web Bridge",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Clean start · Search with DuckDuckGo or add your own Speed Dial shortcuts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = StarlightCyan)
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(
                        onClick = { onSubmitSearch(searchQuery) },
                        modifier = Modifier.webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Go", tint = StarlightCyan)
                    }
                }
            },
            placeholder = { Text("Search DuckDuckGo or paste URL...") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(searchQuery) }),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = RoundedCornerShape(16.dp))
                .testTag("speed_dial_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Speed Dial (${shortcuts.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (shortcuts.isNotEmpty()) {
                Text(
                    text = "Hold OK / Long-press to manage",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 112.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("speed_dial_grid")
        ) {
            items(shortcuts, key = { it.id }) { shortcut ->
                val host = runCatching { Uri.parse(shortcut.url).host.orEmpty() }.getOrDefault("")
                val faviconUrl = if (host.isNotBlank()) {
                    "https://www.google.com/s2/favicons?sz=128&domain=$host"
                } else ""
                val initial = shortcut.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (shortcut.isPinned) StarlightCyan.copy(alpha = 0.38f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = RoundedCornerShape(16.dp))
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown &&
                                ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_MENU
                            ) {
                                onLongPressShortcut(shortcut)
                                true
                            } else false
                        }
                        .combinedClickable(
                            onClick = { onOpenShortcut(shortcut) },
                            onLongClick = { onLongPressShortcut(shortcut) }
                        )
                        .testTag("speed_dial_tile_${shortcut.id}")
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        if (shortcut.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = AmberGold,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(14.dp)
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(StarlightCyan.copy(alpha = 0.14f))
                            ) {
                                if (faviconUrl.isNotBlank()) {
                                    SubcomposeAsyncImage(
                                        model = faviconUrl,
                                        contentDescription = shortcut.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape),
                                        error = {
                                            Text(
                                                text = initial,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = StarlightCyan
                                            )
                                        }
                                    )
                                } else {
                                    Text(
                                        text = initial,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = StarlightCyan
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = shortcut.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            item(key = "add_shortcut_tile") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, StarlightCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .webBridgeFocusBorder(enabled = keypadBorderEnabled, shape = RoundedCornerShape(16.dp))
                        .combinedClickable(onClick = onAddShortcut)
                        .testTag("speed_dial_add_button")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(StarlightCyan.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add Shortcut",
                                tint = StarlightCyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Add Shortcut",
                            style = MaterialTheme.typography.labelMedium,
                            color = StarlightCyan,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun isAdaptiveStreamUrl(raw: String): Boolean {
    val lower = raw.trim().lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    return lower.contains(".m3u8") || lower.contains(".mpd")
}

private fun buildPageHeaders(pageUrl: String, userAgent: String): Map<String, String> {
    val raw = linkedMapOf<String, String>()
    if (userAgent.isNotBlank()) raw["User-Agent"] = userAgent
    val cleanPage = pageUrl.trim()
    if (cleanPage.startsWith("http://", true) || cleanPage.startsWith("https://", true)) {
        raw["Referer"] = cleanPage
        val parsed = runCatching { Uri.parse(cleanPage) }.getOrNull()
        val scheme = parsed?.scheme
        val authority = parsed?.encodedAuthority
        if (!scheme.isNullOrBlank() && !authority.isNullOrBlank()) {
            raw["Origin"] = "$scheme://$authority"
        }
    }
    return StreamHeaderUtils.sanitizeHeaders(raw)
}

private fun extractAllowedHeaders(requestHeaders: Map<String, String>?): Map<String, String> {
    if (requestHeaders.isNullOrEmpty()) return emptyMap()
    val allowed = setOf("user-agent", "referer", "referrer", "origin", "cookie", "authorization")
    val filtered = linkedMapOf<String, String>()
    requestHeaders.forEach { (key, value) ->
        if (key.trim().lowercase() in allowed) filtered[key] = value
    }
    return StreamHeaderUtils.sanitizeHeaders(filtered)
}

private fun normalizeDuckDuckGoOrUrl(raw: String): String {
    val clean = raw.trim()
    return when {
        clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
        clean.contains('.') && !clean.contains(' ') -> "https://$clean"
        else -> "https://duckduckgo.com/?q=${java.net.URLEncoder.encode(clean, "UTF-8")}"
    }
}

private fun postToMain(webView: WebView, action: () -> Unit) {
    webView.post(action)
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

private const val KEYPAD_FOCUS_BORDER_CSS_JS = """
(function() {
  if (document.getElementById('ns-keypad-focus-style')) return;
  var st = document.createElement('style');
  st.id = 'ns-keypad-focus-style';
  st.textContent = [
    'a:focus',
    'button:focus',
    'input:focus',
    'select:focus',
    'textarea:focus',
    '[role="button"]:focus',
    '[tabindex]:focus',
    'a:focus-visible',
    'button:focus-visible'
  ].join(',') + '{outline:3px solid #38BDF8 !important;outline-offset:2px !important;box-shadow:0 0 0 4px rgba(56,189,248,0.28) !important;border-radius:4px !important;}';
  (document.head || document.documentElement).appendChild(st);
})();
"""

private const val YOUTUBE_ADBLOCK_JS = """
(function() {
  if (window.__nsYtAdBlock) return;
  window.__nsYtAdBlock = true;
  var styleId = 'ns-yt-adblock-style';
  if (!document.getElementById(styleId)) {
    var st = document.createElement('style');
    st.id = styleId;
    st.textContent = [
      'ytd-ad-slot-renderer',
      'ytd-banner-promo-renderer',
      'ytd-promoted-video-renderer',
      'ytd-promoted-sparkles-web-renderer',
      'ytd-in-feed-ad-layout-renderer',
      'ytd-statement-banner-renderer',
      'ytm-promoted-sparkles-web-renderer',
      'ytm-companion-ad-renderer',
      '#masthead-ad',
      '#player-ads',
      '.video-ads',
      '.ytp-ad-overlay-container',
      '.ytp-ad-image-overlay',
      'ytd-engagement-panel-section-list-renderer[target-id="engagement-panel-ads"]'
    ].join(',') + '{display:none!important;height:0!important;max-height:0!important;overflow:hidden!important;}';
    (document.head || document.documentElement).appendChild(st);
  }
  function sweepAds() {
    try {
      var skipBtns = document.querySelectorAll('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, button[id^="skip-button"]');
      for (var i = 0; i < skipBtns.length; i++) { skipBtns[i].click(); }
      var player = document.querySelector('.html5-video-player');
      var video = document.querySelector('video');
      if (player && video) {
        if (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting')) {
          if (!video.__nsPrevMuted) { video.__nsPrevMuted = video.muted; }
          video.muted = true;
          video.playbackRate = 16;
          if (isFinite(video.duration) && video.duration > 0 && video.currentTime < video.duration - 0.1) {
            video.currentTime = video.duration - 0.05;
          }
        } else if (video.playbackRate === 16) {
          video.playbackRate = 1;
          if (video.__nsPrevMuted === false) { video.muted = false; }
          video.__nsPrevMuted = undefined;
        }
      }
    } catch (_) {}
  }
  sweepAds();
  setInterval(sweepAds, 600);
})();
"""

private const val STREAM_ERROR_HOOK_JS = """
(function() {
  if (window.__netStarHooked) return;
  window.__netStarHooked = true;
  var streamRe = /\.(m3u8|mpd)(\?|#|$)/i;
  function notify(url, reason) {
    try {
      if (typeof url === 'string' && streamRe.test(url) && window.NetStarPlayerBridge) {
        window.NetStarPlayerBridge.onStreamError(url, reason || 'CORS / blocked');
      }
    } catch (_) {}
  }
  if (window.fetch) {
    var origFetch = window.fetch;
    window.fetch = function(input, init) {
      var reqUrl = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
      return origFetch.apply(this, arguments).then(function(res) {
        if (reqUrl && streamRe.test(reqUrl) && (res.status === 401 || res.status === 403 || res.status === 404 || res.status === 410)) {
          notify(reqUrl, 'HTTP ' + res.status);
        }
        return res;
      }).catch(function(err) {
        notify(reqUrl, 'CORS / network error');
        throw err;
      });
    };
  }
  if (window.XMLHttpRequest) {
    var origOpen = XMLHttpRequest.prototype.open;
    var origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function(method, url) {
      this.__nsUrl = typeof url === 'string' ? url : '';
      return origOpen.apply(this, arguments);
    };
    XMLHttpRequest.prototype.send = function() {
      var self = this;
      if (self.__nsUrl && streamRe.test(self.__nsUrl) && !self.__nsBound) {
        self.__nsBound = true;
        self.addEventListener('error', function() { notify(self.__nsUrl, 'CORS / network error'); });
        self.addEventListener('timeout', function() { notify(self.__nsUrl, 'Request timed out'); });
        self.addEventListener('load', function() {
          if (self.status === 401 || self.status === 403 || self.status === 404 || self.status === 410) {
            notify(self.__nsUrl, 'HTTP ' + self.status);
          }
        });
      }
      return origSend.apply(this, arguments);
    };
  }
  document.addEventListener('error', function(e) {
    var t = e && e.target;
    if (t && t.tagName === 'VIDEO') {
      var src = t.currentSrc || t.src || '';
      notify(src, 'Video element error');
    }
  }, true);
})();
"""
