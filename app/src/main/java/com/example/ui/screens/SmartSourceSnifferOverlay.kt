package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AppSettings
import com.example.data.network.AdBlockEngine
import com.example.ui.components.tvFocusable
import com.example.ui.theme.LiveCrimson
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

private const val SNIFFER_TIMEOUT_SECONDS = 15
private const val SNIFFER_MAX_STEPS = 3

private const val STANDARD_WEBVIEW_UA =
    "Mozilla/5.0 (Linux; Android 13; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

private val VIDEO_URL_REGEX = Regex("""\.(?:m3u8|mp4|mkv|webm)(?:\?|#|$)""", RegexOption.IGNORE_CASE)
private val DRM_TOKEN_REGEX = Regex("""widevine|playready|fairplay|license|drm""", RegexOption.IGNORE_CASE)

private val NEXT_STEP_PROBE_JS = """
(function() {
  try {
    var result = { video: '', iframe: '', next: '' };
    var vids = document.querySelectorAll('video, source');
    for (var i = 0; i < vids.length; i++) {
      var s = vids[i].currentSrc || vids[i].getAttribute('src') || '';
      if (s && /^https?:\/\//i.test(s) && /\.(m3u8|mp4|mkv|webm)(\?|#|$)/i.test(s)) {
        result.video = s;
        break;
      }
    }
    if (!result.video) {
      var frames = document.querySelectorAll('iframe[src], iframe[data-src]');
      for (var j = 0; j < frames.length; j++) {
        var f = frames[j].getAttribute('src') || frames[j].getAttribute('data-src') || '';
        if (f && f !== 'about:blank' && !/ads|doubleclick|googlesyndication|captcha|facebook|twitter|recaptcha/i.test(f)) {
          try { result.iframe = new URL(f, location.href).href; break; } catch (_) {}
        }
      }
    }
    if (!result.video && !result.iframe) {
      var candidates = document.querySelectorAll('a[href], button[data-href], button[data-url]');
      var keywords = /(1080p|720p|480p|watch now|play now|play video|stream|server|hd link|continue|download)/i;
      for (var k = 0; k < candidates.length; k++) {
        var el = candidates[k];
        var txt = (el.innerText || el.getAttribute('title') || el.getAttribute('aria-label') || '').trim();
        var href = el.getAttribute('href') || el.getAttribute('data-href') || el.getAttribute('data-url') || '';
        if (!href || /^#|javascript:|mailto:/i.test(href)) continue;
        if (txt && txt.length <= 40 && keywords.test(txt)) {
          try { result.next = new URL(href, location.href).href; break; } catch (_) {}
        }
      }
    }
    return JSON.stringify(result);
  } catch (e) {
    return '{}';
  }
})();
""".trimIndent()

/**
 * Single-instance headless WebView auto-resolver for Smart Sources.
 * Intercepts .m3u8 / .mp4 streams (up to 3 navigation steps), extracts User-Agent/Referer/Cookie,
 * and destroys the WebView immediately on detection, timeout, or cancel to keep RAM usage minimal.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SmartSourceSnifferOverlay(
    targetUrl: String,
    title: String,
    settings: AppSettings = AppSettings(),
    onStreamDetected: (streamUrl: String, title: String, headers: Map<String, String>) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val cancelFocusRequester = remember { FocusRequester() }
    val finished = remember(targetUrl) { AtomicBoolean(false) }
    val visitedUrls = remember(targetUrl) { mutableSetOf<String>() }

    var attemptKey by remember { mutableIntStateOf(0) }
    var currentStep by remember(targetUrl, attemptKey) { mutableIntStateOf(1) }
    var currentPageUrl by remember(targetUrl, attemptKey) { mutableStateOf(targetUrl) }
    var secondsLeft by remember(targetUrl, attemptKey) { mutableIntStateOf(SNIFFER_TIMEOUT_SECONDS) }
    var statusMessage by remember(targetUrl, attemptKey) { mutableStateOf("Opening page...") }
    var timedOut by remember(targetUrl, attemptKey) { mutableStateOf(false) }

    val webViewRef = remember { arrayOfNulls<WebView>(1) }

    fun destroyWebViewNow() {
        val wv = webViewRef[0] ?: return
        webViewRef[0] = null
        runCatching {
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.clearHistory()
            wv.webViewClient = WebViewClient()
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
    }

    fun finishWithStream(streamUrl: String, referer: String) {
        if (!finished.compareAndSet(false, true)) return
        val ua = runCatching { webViewRef[0]?.settings?.userAgentString }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: STANDARD_WEBVIEW_UA
        val cookieManager = CookieManager.getInstance()
        val streamCookie = runCatching { cookieManager.getCookie(streamUrl) }.getOrNull().orEmpty()
        val pageCookie = runCatching { cookieManager.getCookie(referer) }.getOrNull().orEmpty()
        val mergedCookie = listOf(streamCookie, pageCookie)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("; ")
        val headers = linkedMapOf<String, String>("User-Agent" to ua).apply {
            if (referer.startsWith("http://", true) || referer.startsWith("https://", true)) {
                put("Referer", referer)
            }
            if (mergedCookie.isNotBlank()) {
                put("Cookie", mergedCookie)
            }
        }
        mainHandler.post {
            destroyWebViewNow()
            onStreamDetected(streamUrl, title, headers)
        }
    }

    BackHandler {
        finished.set(true)
        destroyWebViewNow()
        onCancel()
    }

    LaunchedEffect(targetUrl, attemptKey) {
        finished.set(false)
        visitedUrls.clear()
        visitedUrls.add(targetUrl.lowercase())
        runCatching { cancelFocusRequester.requestFocus() }
        for (sec in SNIFFER_TIMEOUT_SECONDS downTo 1) {
            if (finished.get()) return@LaunchedEffect
            secondsLeft = sec
            delay(1000L)
        }
        if (finished.compareAndSet(false, true)) {
            secondsLeft = 0
            timedOut = true
            destroyWebViewNow()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            finished.set(true)
            destroyWebViewNow()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.84f))
            .testTag("smart_sniffer_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Off-screen headless WebView (only created while sniffing, destroyed immediately on exit)
        if (!timedOut) {
            AndroidView(
                modifier = Modifier.size(1.dp),
                factory = { ctx ->
                    WebView(ctx).apply {
                        visibility = View.INVISIBLE
                        isFocusable = false
                        isFocusableInTouchMode = false
                        this.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            userAgentString = STANDARD_WEBVIEW_UA
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            allowFileAccess = false
                            allowContentAccess = false
                            setSupportMultipleWindows(false)
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                if (finished.get()) return null
                                val reqUrl = request?.url?.toString() ?: return null
                                if (!reqUrl.startsWith("http://", true) && !reqUrl.startsWith("https://", true)) {
                                    return null
                                }
                                if (AdBlockEngine.evaluateRequest(reqUrl, currentPageUrl, settings) != null) {
                                    return WebResourceResponse("text/plain", "UTF-8", "".byteInputStream())
                                }
                                val accept = request.requestHeaders?.entries
                                    ?.firstOrNull { it.key.equals("Accept", true) }?.value.orEmpty().lowercase()
                                val looksVideo = VIDEO_URL_REGEX.containsMatchIn(reqUrl) ||
                                    accept.contains("video/mp4") ||
                                    accept.contains("application/vnd.apple.mpegurl") ||
                                    accept.contains("application/x-mpegurl")
                                if (looksVideo && !DRM_TOKEN_REGEX.containsMatchIn(reqUrl)) {
                                    finishWithStream(reqUrl, currentPageUrl)
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val next = request?.url?.toString() ?: return true
                                if (next.startsWith("http://", true) || next.startsWith("https://", true)) {
                                    if (VIDEO_URL_REGEX.containsMatchIn(next) && !DRM_TOKEN_REGEX.containsMatchIn(next)) {
                                        finishWithStream(next, currentPageUrl)
                                        return true
                                    }
                                    return false
                                }
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (finished.get() || view == null || url.isNullOrBlank() || url == "about:blank") return
                                currentPageUrl = url
                                statusMessage = "Scanning step $currentStep/$SNIFFER_MAX_STEPS..."
                                view.evaluateJavascript(NEXT_STEP_PROBE_JS) { rawJson ->
                                    if (finished.get()) return@evaluateJavascript
                                    val cleaned = rawJson?.trim().orEmpty()
                                        .removePrefix("\"").removeSuffix("\"")
                                        .replace("\\\"", "\"")
                                        .replace("\\\\", "\\")
                                    val parsed = runCatching { JSONObject(cleaned) }.getOrNull() ?: return@evaluateJavascript
                                    val directVid = parsed.optString("video").trim()
                                    if (directVid.startsWith("http", true) && !DRM_TOKEN_REGEX.containsMatchIn(directVid)) {
                                        finishWithStream(directVid, url)
                                        return@evaluateJavascript
                                    }
                                    if (currentStep >= SNIFFER_MAX_STEPS) {
                                        statusMessage = "Waiting for player stream..."
                                        return@evaluateJavascript
                                    }
                                    val iframeUrl = parsed.optString("iframe").trim()
                                    val nextLink = parsed.optString("next").trim()
                                    val hop = when {
                                        iframeUrl.startsWith("http", true) &&
                                            iframeUrl.lowercase() !in visitedUrls &&
                                            !DRM_TOKEN_REGEX.containsMatchIn(iframeUrl) -> iframeUrl
                                        nextLink.startsWith("http", true) &&
                                            nextLink.lowercase() !in visitedUrls &&
                                            !DRM_TOKEN_REGEX.containsMatchIn(nextLink) -> nextLink
                                        else -> ""
                                    }
                                    if (hop.isNotEmpty()) {
                                        visitedUrls.add(hop.lowercase())
                                        currentStep += 1
                                        currentPageUrl = hop
                                        statusMessage = if (hop == iframeUrl) {
                                            "Following embed (step $currentStep/$SNIFFER_MAX_STEPS)..."
                                        } else {
                                            "Opening video link (step $currentStep/$SNIFFER_MAX_STEPS)..."
                                        }
                                        mainHandler.post {
                                            if (!finished.get()) webViewRef[0]?.loadUrl(hop)
                                        }
                                    } else {
                                        statusMessage = "Listening for video stream..."
                                    }
                                }
                            }
                        }
                        webViewRef[0] = this
                        loadUrl(targetUrl)
                    }
                },
                update = { /* Single navigation lifecycle managed inside factory */ }
            )
        }

        // Loading / Timeout dialog card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.5.dp, if (timedOut) LiveCrimson.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (timedOut) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = LiveCrimson,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No playable stream detected",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Timed out after ${SNIFFER_TIMEOUT_SECONDS}s while checking \"$title\". The site may require manual interaction or use DRM protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                timedOut = false
                                attemptKey += 1
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("smart_sniffer_retry")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        OutlinedButton(
                            onClick = {
                                finished.set(true)
                                destroyWebViewNow()
                                onCancel()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .focusRequester(cancelFocusRequester)
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("smart_sniffer_cancel")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel")
                        }
                    }
                } else {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Resolving Video Stream...",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$statusMessage • ${secondsLeft}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = {
                            finished.set(true)
                            destroyWebViewNow()
                            onCancel()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .focusRequester(cancelFocusRequester)
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .testTag("smart_sniffer_cancel")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
