package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Message
import android.webkit.WebChromeClient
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Badge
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
import com.example.data.network.AdBlockEngine
import com.example.ui.components.FormatBadge
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import com.example.ui.theme.StarlightCyan
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebBridgeScreen(
    initialUrl: String,
    settings: AppSettings,
    onBlockedRequest: () -> Unit,
    onPlayStream: (url: String, title: String) -> Unit,
    onDownloadStream: (url: String, title: String) -> Unit,
    onBack: () -> Unit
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

    var canGoBack by remember { mutableStateOf(false) }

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

    DisposableEffect(webView, settings) {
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
                    onPlayStream(reqUrl, currentPageTitle)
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
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                canGoBack = view?.canGoBack() == true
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
        onDispose {}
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
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("web_bridge_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (canGoBack) "Previous page" else "Close web bridge"
                        )
                    }
                    OutlinedTextField(
                        value = addressText,
                        onValueChange = { addressText = it },
                        singleLine = true,
                        placeholder = { Text("Search DuckDuckGo or enter URL...") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val target = normalizeUrl(addressText)
                            webView.loadUrl(target)
                        }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("web_bridge_address_input")
                    )
                    IconButton(onClick = { webView.reload() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload page")
                    }
                    IconButton(
                        onClick = { showStreamsDrawer = !showStreamsDrawer },
                        modifier = Modifier.testTag("web_bridge_detected_button")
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
                        modifier = Modifier.testTag("web_bridge_close_button")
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
                                    IconButton(onClick = { onPlayStream(stream.url, stream.pageTitle) }) {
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
