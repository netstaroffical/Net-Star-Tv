package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Message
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AppSettings
import com.example.data.model.DetectedStream
import com.example.data.model.StreamFormat
import com.example.data.model.StreamHeaderUtils
import com.example.data.network.AdBlockEngine
import com.example.data.network.NetStarHttpClient
import com.example.ui.components.FormatBadge
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import com.example.ui.theme.StarlightCyan
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("SetJavaScriptEnabled")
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
    var addressText by remember { mutableStateOf(initialUrl) }
    var currentPageUrl by remember { mutableStateOf(initialUrl) }
    var currentPageTitle by remember { mutableStateOf("Web Bridge") }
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
    val duckDuckGoHome = "https://duckduckgo.com/"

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
        if (merged.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            merged["User-Agent"] = NetStarHttpClient.DEFAULT_USER_AGENT
        }
        return StreamHeaderUtils.sanitizeHeaders(merged)
    }

    fun recordDetectedStream(url: String) {
        if (seenUrls.add(url)) {
            val format = AdBlockEngine.detectFormat(url)
            postToMain(webView) {
                detectedStreams.add(
                    0,
                    DetectedStream(
                        url = url,
                        format = format,
                        pageTitle = currentPageTitle.ifBlank { "Web Video" }
                    )
                )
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
                if (reqUrl.startsWith("magnet:", ignoreCase = true)) {
                    recordDetectedStream(reqUrl)
                    onPlayStreamWithHeaders(reqUrl, currentPageTitle, emptyMap())
                    return true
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
                url?.let {
                    currentPageUrl = it
                    addressText = it
                }
                view?.title?.takeIf { it.isNotBlank() }?.let {
                    currentPageTitle = it
                }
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
                if (!title.isNullOrBlank()) currentPageTitle = title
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
        webView.loadUrl(initialUrl)
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    BackHandler(enabled = true) {
        if (webView.canGoBack()) {
            webView.goBack()
            canGoBack = webView.canGoBack()
            canGoForward = webView.canGoForward()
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
                            if (webView.canGoBack()) {
                                webView.goBack()
                                canGoBack = webView.canGoBack()
                                canGoForward = webView.canGoForward()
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
                            contentDescription = if (canGoBack) "Previous page" else "Close web bridge"
                        )
                    }
                    IconButton(
                        onClick = {
                            if (webView.canGoForward()) {
                                webView.goForward()
                                canGoBack = webView.canGoBack()
                                canGoForward = webView.canGoForward()
                            }
                        },
                        enabled = canGoForward,
                        modifier = Modifier
                            .tvIconFocusRing()
                            .testTag("web_bridge_forward_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forward page",
                            tint = if (canGoForward) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = {
                            corsFallbackStream = null
                            corsFallbackReason = null
                            currentPageUrl = duckDuckGoHome
                            addressText = duckDuckGoHome
                            webView.loadUrl(duckDuckGoHome)
                        },
                        modifier = Modifier
                            .tvIconFocusRing(focusedBorderColor = StarlightCyan)
                            .testTag("web_bridge_home_button")
                    ) {
                        Icon(
                            Icons.Filled.Home,
                            contentDescription = "DuckDuckGo Home",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = addressText,
                        onValueChange = { addressText = it },
                        singleLine = true,
                        placeholder = { Text("Search DuckDuckGo or enter URL...") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            corsFallbackStream = null
                            corsFallbackReason = null
                            val target = normalizeUrl(addressText)
                            webView.loadUrl(target)
                        }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("web_bridge_address_input")
                    )
                    IconButton(
                        onClick = { webView.reload() },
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
                if (loadProgress in 1..99) {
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
        AnimatedVisibility(visible = corsFallbackStream != null) {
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

        // Detected Streams Drawer
        AnimatedVisibility(visible = showStreamsDrawer) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, StarlightCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (detectedStreams.isEmpty()) {
                    Text(
                        text = "Open a page containing direct .mp4, .mkv, .webm, .m3u8, .mpd, or magnet: links to capture them here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(detectedStreams, key = { it.url }) { stream ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FormatBadge(text = stream.format.badge)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stream.url.substringAfterLast('/').ifBlank { stream.url },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (stream.format in setOf(StreamFormat.MP4, StreamFormat.MKV, StreamFormat.WEBM, StreamFormat.MOV)) {
                                        IconButton(onClick = { onDownloadStream(stream.url, stream.pageTitle) }) {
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

        // WebView Host
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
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
        clean.contains('.') -> "https://$clean"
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
