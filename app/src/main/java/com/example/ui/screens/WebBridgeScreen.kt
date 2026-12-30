package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Message
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.AmberGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import com.example.ui.theme.StarlightCyan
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
    }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shortcutStore = remember { WebBridgeShortcutStore(context.applicationContext) }
    val shortcuts by shortcutStore.shortcuts.collectAsStateWithLifecycle()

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
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var shortcutActionTarget by remember { mutableStateOf<SpeedDialShortcut?>(null) }

    var addressText by remember { mutableStateOf(if (startOnHome) "" else initialUrl) }
    var currentPageUrl by remember { mutableStateOf(if (startOnHome) "about:home" else initialUrl) }
    var currentPageTitle by remember { mutableStateOf(if (startOnHome) "Speed Dial" else "Web Bridge") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var sessionBlockedCount by remember { mutableIntStateOf(0) }
    var showStreamsDrawer by remember { mutableStateOf(false) }

    val detectedStreams = remember { mutableStateListOf<DetectedStream>() }
    val seenUrls = remember { mutableSetOf<String>() }
    val capturedRequestHeaders = remember { ConcurrentHashMap<String, Map<String, String>>() }
    val autoRoutedUrls = remember { ConcurrentHashMap.newKeySet<String>() }
    val dismissedFallbackUrls = remember { mutableSetOf<String>() }
    var corsFallbackStream by remember { mutableStateOf<DetectedStream?>(null) }
    var corsFallbackReason by remember { mutableStateOf<String?>(null) }

    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    val webView = remember {
        WebView(context).apply {
            this.settings.javaScriptEnabled = true
            this.settings.domStorageEnabled = true
            this.settings.allowFileAccess = false
            this.settings.allowContentAccess = false
            this.settings.setSupportMultipleWindows(true)
            this.settings.mediaPlaybackRequiresUserGesture = true
            this.settings.userAgentString = this.settings.userAgentString + " NetStarBridge/1.0"
            isFocusable = true
            isFocusableInTouchMode = true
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
        val pageHeaders = buildPageHeaders(fallbackPageUrl, NetStarHttpClient.DEFAULT_USER_AGENT)
        merged.putAll(pageHeaders)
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
        val target = normalizeUrl(clean)
        corsFallbackStream = null
        corsFallbackReason = null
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
                    shortcutStore.recordVisit(loadedUrl, pageTitle)
                }
                pageTitle?.let { if (!showHomeDashboard) currentPageTitle = it }
                canGoBack = view?.canGoBack() == true
                canGoForward = view?.canGoForward() == true
                view?.evaluateJavascript(STREAM_ERROR_HOOK_JS, null)
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                canGoBack = view?.canGoBack() == true
                canGoForward = view?.canGoForward() == true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadProgress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank() && !showHomeDashboard) currentPageTitle = title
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
        if (shortcutActionTarget != null) {
            shortcutActionTarget = null
        } else if (showAddShortcutDialog) {
            showAddShortcutDialog = false
        } else if (showStreamsDrawer) {
            showStreamsDrawer = false
        } else if (!showHomeDashboard && webView.canGoBack()) {
            webView.goBack()
            canGoBack = webView.canGoBack()
            canGoForward = webView.canGoForward()
        } else if (!showHomeDashboard) {
            openHomeDashboard()
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Top Browser Bridge Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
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
                        },
                        modifier = Modifier
                            .tvIconFocusRing()
                            .testTag("web_bridge_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (!showHomeDashboard && canGoBack) "Previous page" else "Back"
                        )
                    }
                    IconButton(
                        onClick = {
                            if (showHomeDashboard && webView.url?.startsWith("http", true) == true) {
                                showHomeDashboard = false
                                addressText = webView.url.orEmpty()
                            } else if (webView.canGoForward()) {
                                webView.goForward()
                                canGoBack = webView.canGoBack()
                                canGoForward = webView.canGoForward()
                            }
                        },
                        enabled = canGoForward || (showHomeDashboard && webView.url?.startsWith("http", true) == true),
                        modifier = Modifier
                            .tvIconFocusRing()
                            .testTag("web_bridge_forward_button")
                    ) {
                        val fwdEnabled = canGoForward || (showHomeDashboard && webView.url?.startsWith("http", true) == true)
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forward page",
                            tint = if (fwdEnabled) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { openHomeDashboard() },
                        modifier = Modifier
                            .tvIconFocusRing(focusedBorderColor = StarlightCyan)
                            .testTag("web_bridge_home_button")
                    ) {
                        Icon(
                            Icons.Filled.Home,
                            contentDescription = "Speed Dial Home",
                            tint = if (showHomeDashboard) StarlightCyan else MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = addressText,
                        onValueChange = { addressText = it },
                        singleLine = true,
                        placeholder = { Text("Search DuckDuckGo or enter URL...") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigateToUrl(addressText) }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("web_bridge_address_input")
                    )
                    IconButton(
                        onClick = {
                            if (!showHomeDashboard) webView.reload()
                        },
                        modifier = Modifier.tvIconFocusRing()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload page")
                    }
                    IconButton(
                        onClick = { showStreamsDrawer = !showStreamsDrawer },
                        modifier = Modifier
                            .tvIconFocusRing()
                            .testTag("web_bridge_detected_button")
                    ) {
                        Box {
                            Icon(
                                Icons.Filled.VideoLibrary,
                                contentDescription = "Detected video streams",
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
                            .tvIconFocusRing()
                            .testTag("web_bridge_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Exit web bridge")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Shield,
                                contentDescription = null,
                                tint = if (settings.adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (settings.adBlockEnabled) "Ad-Shield: $sessionBlockedCount blocked" else "Ad-Shield OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = if (detectedStreams.isEmpty()) "Listening for video streams..." else "${detectedStreams.size} stream(s) found",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (detectedStreams.isNotEmpty()) StarlightCyan else MaterialTheme.colorScheme.onSurfaceVariant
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

        // Native Player CORS/403 Fallback Banner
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
                                text = "Stream blocked in WebView",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = corsFallbackReason ?: "CORS or custom headers required",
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
                                .tvIconFocusRing(focusedBorderColor = MaterialTheme.colorScheme.onSurface)
                                .testTag("web_bridge_native_fallback_button")
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Native Player",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                        IconButton(
                            onClick = {
                                dismissedFallbackUrls.add(fallback.url)
                                corsFallbackStream = null
                                corsFallbackReason = null
                            },
                            modifier = Modifier
                                .tvIconFocusRing()
                                .testTag("web_bridge_native_fallback_dismiss")
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Dismiss native player prompt"
                            )
                        }
                    }
                }
            }
        }

        // Detected Streams Drawer (sorted largest file size first)
        AnimatedVisibility(visible = showStreamsDrawer) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, StarlightCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (detectedStreams.isEmpty()) {
                    Text(
                        text = "Open a page containing direct .mp4, .mkv, .webm, .m3u8, or .mpd video streams to capture them here.",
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
                                border = if (isLargeFile) BorderStroke(1.dp, ShieldEmerald.copy(alpha = 0.45f)) else null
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
                                            color = MaterialTheme.colorScheme.onSurface,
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
                                                fontWeight = FontWeight.SemiBold,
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
                                            modifier = Modifier.tvIconFocusRing()
                                        ) {
                                            Icon(Icons.Filled.Download, contentDescription = "Download stream", tint = StarlightCyan)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val headers = buildHeadersForStream(stream.url)
                                            onPlayStreamWithHeaders(stream.url, stream.pageTitle, headers)
                                        },
                                        modifier = Modifier.tvIconFocusRing()
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play stream", tint = StarlightCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Main Area: Speed Dial Home Dashboard OR WebView Host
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
                SpeedDialDashboard(
                    searchQuery = dashboardSearchQuery,
                    onSearchQueryChange = { dashboardSearchQuery = it },
                    onSubmitSearch = { query ->
                        if (query.isNotBlank()) {
                            navigateToUrl(query)
                            dashboardSearchQuery = ""
                        }
                    },
                    shortcuts = shortcuts,
                    onOpenShortcut = { shortcut -> navigateToUrl(shortcut.url) },
                    onLongPressShortcut = { shortcut -> shortcutActionTarget = shortcut },
                    onAddShortcut = { showAddShortcutDialog = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
            }
        }
    }

    if (showAddShortcutDialog) {
        AddShortcutDialog(
            onDismiss = { showAddShortcutDialog = false },
            onSave = { name, rawUrl ->
                shortcutStore.addShortcut(name, rawUrl, pinned = true)
                showAddShortcutDialog = false
            }
        )
    }

    shortcutActionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { shortcutActionTarget = null },
            title = { Text(target.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = target.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (target.visitCount > 0) {
                        Text(
                            text = "Visited ${target.visitCount} time(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = StarlightCyan
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusable(shape = RoundedCornerShape(12.dp), focusedBorderColor = StarlightCyan)
                            .combinedClickable(onClick = {
                                shortcutStore.togglePin(target.id)
                                shortcutActionTarget = null
                            })
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = if (target.isPinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
                                contentDescription = null,
                                tint = StarlightCyan
                            )
                            Text(if (target.isPinned) "Unpin Shortcut" else "Pin to Top")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusable(shape = RoundedCornerShape(12.dp), focusedBorderColor = LiveCrimson)
                            .combinedClickable(onClick = {
                                shortcutStore.deleteShortcut(target.id)
                                shortcutActionTarget = null
                            })
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = LiveCrimson
                            )
                            Text("Delete Shortcut", color = LiveCrimson)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { shortcutActionTarget = null },
                    modifier = Modifier.tvFocusable(shape = RoundedCornerShape(8.dp))
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedDialDashboard(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    shortcuts: List<SpeedDialShortcut>,
    onOpenShortcut: (SpeedDialShortcut) -> Unit,
    onLongPressShortcut: (SpeedDialShortcut) -> Unit,
    onAddShortcut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "NetStar Web Bridge",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Pin favorite sites or search with DuckDuckGo. Streams are detected automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Top Search / URL Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = StarlightCyan
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(
                        onClick = { onSubmitSearch(searchQuery) },
                        modifier = Modifier.tvIconFocusRing(focusedBorderColor = StarlightCyan)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Go",
                            tint = StarlightCyan
                        )
                    }
                }
            },
            placeholder = { Text("Search DuckDuckGo or paste website URL...") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(searchQuery) }),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(16.dp), focusedBorderColor = StarlightCyan)
                .testTag("speed_dial_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Speed Dial & Frequent Sites (${shortcuts.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Hold OK / Long-press to manage",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 112.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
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
                        if (shortcut.isPinned) StarlightCyan.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .tvFocusable(shape = RoundedCornerShape(16.dp), focusedBorderColor = StarlightCyan)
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
                                color = MaterialTheme.colorScheme.onSurface,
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
                        .tvFocusable(shape = RoundedCornerShape(16.dp), focusedBorderColor = StarlightCyan)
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

@Composable
private fun AddShortcutDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val valid = remember(url) { WebBridgeShortcutStore.normalizeUrl(url) != null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Shortcut") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Shortcut Name") },
                    placeholder = { Text("e.g. Archive Movies") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_name_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website URL") },
                    placeholder = { Text("https://example.com") },
                    isError = url.isNotBlank() && !valid,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_url_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), url.trim()) },
                enabled = valid,
                modifier = Modifier
                    .tvFocusable(shape = RoundedCornerShape(999.dp))
                    .testTag("shortcut_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusable(shape = RoundedCornerShape(999.dp))
            ) {
                Text("Cancel")
            }
        }
    )
}

private fun isAdaptiveStreamUrl(raw: String): Boolean {
    val clean = raw.trim()
    val lower = clean.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    return lower.contains(".m3u8") || lower.contains(".mpd")
}

private fun buildPageHeaders(pageUrl: String, userAgent: String): Map<String, String> {
    val raw = linkedMapOf<String, String>()
    if (userAgent.isNotBlank()) {
        raw["User-Agent"] = userAgent
    }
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
        if (key.trim().lowercase() in allowed) {
            filtered[key] = value
        }
    }
    return StreamHeaderUtils.sanitizeHeaders(filtered)
}

private fun normalizeUrl(raw: String): String {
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
