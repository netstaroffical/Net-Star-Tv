package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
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
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AppSettings
import com.example.data.network.AdBlockEngine
import com.example.data.network.NetStarHttpClient
import com.example.ui.components.tvFocusable
import com.example.ui.theme.LiveCrimson
import kotlinx.coroutines.delay
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val SNIFFER_TIMEOUT_SECONDS = 40
private const val SNIFFER_EXTEND_SECONDS = 25
private const val SNIFFER_MAX_TOTAL_SECONDS = 120
private const val SNIFFER_MAX_STEPS = 6
private const val AUTO_CLICK_DELAY_MS = 1500L

private const val STANDARD_WEBVIEW_UA =
    "Mozilla/5.0 (Linux; Android 13; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

internal val SNIFFER_VIDEO_URL_REGEX =
    Regex("""\.(?:m3u8|mp4|mkv|webm|m4v|mov)(?:\?|#|$)""", RegexOption.IGNORE_CASE)
internal val SNIFFER_STRONG_HINT_REGEX =
    Regex("""(googlevideo\.com/videoplayback|mime=video)""", RegexOption.IGNORE_CASE)
internal val SNIFFER_AMBIGUOUS_HINT_REGEX =
    Regex("""(googlevideo|token=|/stream/)""", RegexOption.IGNORE_CASE)
internal val SNIFFER_NON_VIDEO_EXT_REGEX =
    Regex("""\.(?:js|mjs|css|png|jpe?g|gif|webp|svg|ico|woff2?|ttf|otf|json|xml|txt|map)(?:\?|#|$)""", RegexOption.IGNORE_CASE)
internal val SNIFFER_DRM_TOKEN_REGEX =
    Regex("""(widevine|playready|fairplay|license|drm)""", RegexOption.IGNORE_CASE)
internal val SNIFFER_VIDEO_MIME_TYPES = listOf(
    "video/mp4",
    "application/x-mpegurl",
    "application/vnd.apple.mpegurl",
    "video/webm",
    "video/x-matroska",
    "video/"
)

internal fun normalizeSnifferUrl(url: String): String {
    return url.trim().substringBefore('#').trimEnd('/').lowercase()
}

internal fun extractBaseHost(url: String): String? {
    return runCatching { Uri.parse(url).host?.lowercase()?.removePrefix("www.") }.getOrNull()
}

internal fun isSameSiteDomain(requestUrl: String, siteUrl: String): Boolean {
    val reqHost = extractBaseHost(requestUrl) ?: return false
    val siteHost = extractBaseHost(siteUrl) ?: return false
    if (reqHost == siteHost || reqHost.endsWith(".$siteHost") || siteHost.endsWith(".$reqHost")) {
        return true
    }
    // Match root domain (e.g. moviesda39.com & cdn.moviesda39.com)
    val reqParts = reqHost.split('.')
    val siteParts = siteHost.split('.')
    if (reqParts.size >= 2 && siteParts.size >= 2) {
        val reqRoot = "${reqParts[reqParts.size - 2]}.${reqParts.last()}"
        val siteRoot = "${siteParts[siteParts.size - 2]}.${siteParts.last()}"
        return reqRoot == siteRoot
    }
    return false
}

internal fun hasVideoMimeHeader(headers: Map<String, String>?): Boolean {
    if (headers.isNullOrEmpty()) return false
    val accept = headers.entries.firstOrNull { it.key.equals("Accept", true) }?.value.orEmpty().lowercase()
    return SNIFFER_VIDEO_MIME_TYPES.any { accept.contains(it) }
}

internal fun isStrongSnifferStreamUrl(url: String, requestHeaders: Map<String, String>? = null): Boolean {
    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return false
    if (SNIFFER_DRM_TOKEN_REGEX.containsMatchIn(url)) return false
    if (SNIFFER_VIDEO_URL_REGEX.containsMatchIn(url)) return true
    if (SNIFFER_STRONG_HINT_REGEX.containsMatchIn(url)) return true
    if (!SNIFFER_NON_VIDEO_EXT_REGEX.containsMatchIn(url) && hasVideoMimeHeader(requestHeaders)) return true
    return false
}

internal fun isAmbiguousSnifferStreamCandidate(url: String): Boolean {
    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return false
    if (SNIFFER_DRM_TOKEN_REGEX.containsMatchIn(url)) return false
    if (SNIFFER_NON_VIDEO_EXT_REGEX.containsMatchIn(url)) return false
    return SNIFFER_AMBIGUOUS_HINT_REGEX.containsMatchIn(url)
}

internal fun probeUrlForVideoContentType(url: String, headers: Map<String, String>): Boolean {
    return runCatching {
        val builder = Request.Builder()
            .url(url)
            .head()
        headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                builder.header(k, v)
            }
        }
        NetStarHttpClient.sharedClient.newCall(builder.build()).execute().use { res ->
            if (!res.isSuccessful) {
                if (res.code == 405 || res.code == 403) {
                    // Fallback GET with 1-byte Range for servers that reject HEAD
                    val getReq = Request.Builder()
                        .url(url)
                        .header("Range", "bytes=0-0")
                        .apply {
                            headers.forEach { (k, v) ->
                                if (k.isNotBlank() && v.isNotBlank()) header(k, v)
                            }
                        }
                        .build()
                    NetStarHttpClient.sharedClient.newCall(getReq).execute().use { getRes ->
                        return isVideoResponseHeaders(getRes.header("Content-Type"), getRes.header("Content-Disposition"))
                    }
                }
                return false
            }
            isVideoResponseHeaders(res.header("Content-Type"), res.header("Content-Disposition"))
        }
    }.getOrDefault(false)
}

private fun isVideoResponseHeaders(contentType: String?, contentDisposition: String?): Boolean {
    val ct = contentType.orEmpty().lowercase()
    if (SNIFFER_VIDEO_MIME_TYPES.any { ct.contains(it) }) return true
    val cd = contentDisposition.orEmpty().lowercase()
    if (SNIFFER_VIDEO_URL_REGEX.containsMatchIn(cd)) return true
    return false
}

internal fun buildSnifferPlaybackHeaders(
    streamUrl: String,
    referer: String,
    userAgent: String?
): Map<String, String> {
    val ua = userAgent?.takeIf { it.isNotBlank() } ?: STANDARD_WEBVIEW_UA
    val cookieManager = CookieManager.getInstance()
    val streamCookie = runCatching { cookieManager.getCookie(streamUrl) }.getOrNull().orEmpty()
    val pageCookie = runCatching { cookieManager.getCookie(referer) }.getOrNull().orEmpty()
    val mergedCookie = listOf(streamCookie, pageCookie)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString("; ")
    return linkedMapOf<String, String>("User-Agent" to ua).apply {
        if (referer.startsWith("http://", true) || referer.startsWith("https://", true)) {
            put("Referer", referer)
            runCatching {
                val u = Uri.parse(referer)
                if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) {
                    put("Origin", "${u.scheme}://${u.host}")
                }
            }
        }
        if (mergedCookie.isNotBlank()) {
            put("Cookie", mergedCookie)
        }
    }
}

private fun buildAutoNavigationJs(visitedUrls: Set<String>): String {
    val visitedJson = JSONArray(visitedUrls.toList()).toString()
    return """
(function() {
  try {
    var visited = new Set($visitedJson);
    if (!window.__nsVisited) window.__nsVisited = new Set();
    visited.forEach(function(v) { window.__nsVisited.add(v); });

    function normUrl(raw) {
      if (!raw) return '';
      try {
        var u = new URL(raw, location.href).href;
        return u.split('#')[0].replace(/\/+$/, '').toLowerCase();
      } catch (_) {
        return '';
      }
    }

    var result = { video: '', iframe: '', next: '', clicked: false, label: '' };

    // 1) Direct <video> / <source> URLs
    var vids = document.querySelectorAll('video, source');
    for (var i = 0; i < vids.length; i++) {
      var s = vids[i].currentSrc || vids[i].getAttribute('src') || '';
      if (s && /^https?:\/\//i.test(s) && /(\.(m3u8|mp4|mkv|webm|m4v|mov)(\?|#|$)|googlevideo\.com\/videoplayback|mime=video)/i.test(s)) {
        result.video = s;
        return JSON.stringify(result);
      }
    }

    // 2) Direct video href links (ignore Sample)
    var allLinks = document.querySelectorAll('a[href]');
    for (var a = 0; a < allLinks.length; a++) {
      var linkEl = allLinks[a];
      var ltxt = (linkEl.innerText || linkEl.textContent || linkEl.getAttribute('title') || '').trim();
      var lhref = linkEl.getAttribute('href') || '';
      if (/sample/i.test(ltxt) || /sample/i.test(lhref)) continue;
      if (/\.(m3u8|mp4|mkv|webm|m4v|mov)(\?|#|$)/i.test(lhref)) {
        try {
          var fullVid = new URL(lhref, location.href).href;
          if (/^https?:\/\//i.test(fullVid)) {
            result.video = fullVid;
            result.label = ltxt.slice(0, 32);
            return JSON.stringify(result);
          }
        } catch (_) {}
      }
    }

    // 3) Prioritized multi-step navigation links & buttons (moviesda39.com etc.)
    var priorityGroups = [
      /\b(1080p|720p)\b/i,
      /\b480p\b/i,
      /\b(original|full\s*hd|hd)\b/i,
      /single\s*part/i,
      /server\s*1/i,
      /server\s*2/i,
      /watch\s*online/i,
      /fast\s*download/i,
      /\bdownload\b/i,
      /\bcontinue\b/i
    ];
    var skipText = /\b(sample|trailer|teaser|login|sign\s*in|register|whatsapp|telegram|facebook|twitter|instagram|share|privacy|dmca|contact|disclaimer|home|back|menu|report)\b/i;

    var candidates = document.querySelectorAll('a[href], button, [role="button"], input[type="button"], input[type="submit"]');
    var bestScore = 999;
    var bestEl = null;
    var bestHref = '';
    var bestLabel = '';

    for (var k = 0; k < candidates.length; k++) {
      var el = candidates[k];
      if (el.offsetParent === null) continue;
      var txt = (el.innerText || el.value || el.getAttribute('title') || el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim();
      if (!txt || txt.length > 90) continue;
      if (skipText.test(txt)) continue;

      var rawHref = el.getAttribute('href') || el.getAttribute('data-href') || el.getAttribute('data-url') || '';
      if (rawHref && (/^(mailto:|tel:|intent:|market:)/i.test(rawHref) || /sample/i.test(rawHref))) continue;

      var resolvedHref = '';
      if (rawHref && rawHref !== '#' && !/^javascript:/i.test(rawHref)) {
        try { resolvedHref = new URL(rawHref, location.href).href; } catch (_) {}
      }
      if (resolvedHref) {
        var nUrl = normUrl(resolvedHref);
        if (!nUrl || window.__nsVisited.has(nUrl) || nUrl === normUrl(location.href)) continue;
      }

      for (var p = 0; p < priorityGroups.length; p++) {
        if (priorityGroups[p].test(txt)) {
          if (p < bestScore) {
            bestScore = p;
            bestEl = el;
            bestHref = resolvedHref;
            bestLabel = txt.slice(0, 32);
          }
          break;
        }
      }
    }

    if (bestEl) {
      if (bestHref && /^https?:\/\//i.test(bestHref)) {
        window.__nsVisited.add(normUrl(bestHref));
        result.next = bestHref;
        result.label = bestLabel;
        return JSON.stringify(result);
      } else {
        result.clicked = true;
        result.label = bestLabel;
        bestEl.click();
        return JSON.stringify(result);
      }
    }

    // 4) Non-ad iframe embeds
    var frames = document.querySelectorAll('iframe[src], iframe[data-src]');
    for (var j = 0; j < frames.length; j++) {
      var f = frames[j].getAttribute('src') || frames[j].getAttribute('data-src') || '';
      if (f && f !== 'about:blank' && !/ads|doubleclick|googlesyndication|adsterra|popads|captcha|facebook|twitter|recaptcha|analytics/i.test(f)) {
        try {
          var fullFrame = new URL(f, location.href).href;
          var nFrame = normUrl(fullFrame);
          if (nFrame && !window.__nsVisited.has(nFrame)) {
            window.__nsVisited.add(nFrame);
            result.iframe = fullFrame;
            return JSON.stringify(result);
          }
        } catch (_) {}
      }
    }

    return JSON.stringify(result);
  } catch (e) {
    return '{}';
  }
})();
""".trimIndent()
}

/**
 * Single-instance headless WebView auto-resolver for Smart Sources.
 * Features a 40s dynamic timeout, multi-step JS auto-navigation (1.5s DOM settle delay),
 * AdBlockEngine filtering, broader stream + MIME detection, immediate memory cleanup,
 * and a manual "Open in Web Bridge" fallback.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SmartSourceSnifferOverlay(
    targetUrl: String,
    title: String,
    settings: AppSettings = AppSettings(),
    onStreamDetected: (streamUrl: String, title: String, headers: Map<String, String>) -> Unit,
    onOpenInWebBridge: (stuckUrl: String) -> Unit = {},
    onCancel: () -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val cancelFocusRequester = remember { FocusRequester() }
    val webBridgeFocusRequester = remember { FocusRequester() }
    val finished = remember(targetUrl) { AtomicBoolean(false) }
    val visitedUrls = remember(targetUrl) { Collections.synchronizedSet(mutableSetOf<String>()) }
    val probedCandidates = remember(targetUrl) { ConcurrentHashMap.newKeySet<String>() }

    var attemptKey by remember { mutableIntStateOf(0) }
    var currentStep by remember(targetUrl, attemptKey) { mutableIntStateOf(1) }
    var currentPageUrl by remember(targetUrl, attemptKey) { mutableStateOf(targetUrl) }
    var secondsLeft by remember(targetUrl, attemptKey) { mutableIntStateOf(SNIFFER_TIMEOUT_SECONDS) }
    var statusMessage by remember(targetUrl, attemptKey) { mutableStateOf("Opening page...") }
    var timedOut by remember(targetUrl, attemptKey) { mutableStateOf(false) }

    val startTimeMs = remember(targetUrl, attemptKey) { AtomicLong(SystemClock.elapsedRealtime()) }
    val deadlineMs = remember(targetUrl, attemptKey) {
        AtomicLong(SystemClock.elapsedRealtime() + SNIFFER_TIMEOUT_SECONDS * 1000L)
    }

    val webViewRef = remember { arrayOfNulls<WebView>(1) }
    val pendingJsRunnable = remember { arrayOfNulls<Runnable>(1) }

    fun cancelPendingJs() {
        pendingJsRunnable[0]?.let { mainHandler.removeCallbacks(it) }
        pendingJsRunnable[0] = null
    }

    fun extendTimeout(minRemainingSeconds: Int = SNIFFER_EXTEND_SECONDS) {
        val now = SystemClock.elapsedRealtime()
        val hardCap = startTimeMs.get() + SNIFFER_MAX_TOTAL_SECONDS * 1000L
        val proposed = minOf(now + minRemainingSeconds * 1000L, hardCap)
        while (true) {
            val prev = deadlineMs.get()
            if (proposed <= prev) break
            if (deadlineMs.compareAndSet(prev, proposed)) break
        }
    }

    fun destroyWebViewNow() {
        cancelPendingJs()
        mainHandler.removeCallbacksAndMessages(null)
        val wv = webViewRef[0] ?: return
        webViewRef[0] = null
        runCatching {
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.clearHistory()
            wv.clearCache(false)
            wv.webViewClient = WebViewClient()
            wv.webChromeClient = WebChromeClient()
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
    }

    fun finishWithStream(streamUrl: String, referer: String) {
        if (!finished.compareAndSet(false, true)) return
        val headers = buildSnifferPlaybackHeaders(streamUrl, referer, STANDARD_WEBVIEW_UA)
        mainHandler.post {
            destroyWebViewNow()
            onStreamDetected(streamUrl, title, headers)
        }
    }

    fun maybeProbeAmbiguousStream(candidateUrl: String, referer: String) {
        if (!isAmbiguousSnifferStreamCandidate(candidateUrl)) return
        if (!probedCandidates.add(candidateUrl)) return
        val headers = buildSnifferPlaybackHeaders(candidateUrl, referer, STANDARD_WEBVIEW_UA)
        Thread {
            if (finished.get()) return@Thread
            if (probeUrlForVideoContentType(candidateUrl, headers)) {
                finishWithStream(candidateUrl, referer)
            }
        }.start()
    }

    BackHandler {
        finished.set(true)
        destroyWebViewNow()
        onCancel()
    }

    LaunchedEffect(targetUrl, attemptKey) {
        finished.set(false)
        visitedUrls.clear()
        probedCandidates.clear()
        visitedUrls.add(normalizeSnifferUrl(targetUrl))
        val now = SystemClock.elapsedRealtime()
        startTimeMs.set(now)
        deadlineMs.set(now + SNIFFER_TIMEOUT_SECONDS * 1000L)
        secondsLeft = SNIFFER_TIMEOUT_SECONDS
        runCatching { cancelFocusRequester.requestFocus() }

        while (!finished.get()) {
            val remainingMs = deadlineMs.get() - SystemClock.elapsedRealtime()
            if (remainingMs <= 0L) {
                if (finished.compareAndSet(false, true)) {
                    secondsLeft = 0
                    timedOut = true
                    destroyWebViewNow()
                }
                return@LaunchedEffect
            }
            secondsLeft = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            delay(500L)
        }
    }

    LaunchedEffect(timedOut) {
        if (timedOut) {
            delay(60L)
            runCatching { webBridgeFocusRequester.requestFocus() }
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
                            javaScriptCanOpenWindowsAutomatically = false
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webChromeClient = object : WebChromeClient() {
                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: android.os.Message?
                            ): Boolean {
                                // Strictly block popup windows / ad tabs in headless sniffer
                                return false
                            }
                        }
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
                                // 1) Never block direct video streams or video MIME requests
                                if (isStrongSnifferStreamUrl(reqUrl, request.requestHeaders)) {
                                    finishWithStream(reqUrl, currentPageUrl)
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream("".toByteArray()))
                                }
                                // 2) Reuse existing AdBlockEngine, without blocking the movie site's main domain
                                val sameSite = isSameSiteDomain(reqUrl, targetUrl) ||
                                    isSameSiteDomain(reqUrl, currentPageUrl)
                                if (!sameSite && AdBlockEngine.evaluateRequest(reqUrl, currentPageUrl, settings) != null) {
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream("".toByteArray()))
                                }
                                // 3) Probe ambiguous stream URLs (googlevideo / token= / /stream/) via HEAD Content-Type
                                if (isAmbiguousSnifferStreamCandidate(reqUrl)) {
                                    maybeProbeAmbiguousStream(reqUrl, currentPageUrl)
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val next = request?.url?.toString() ?: return true
                                if (!next.startsWith("http://", true) && !next.startsWith("https://", true)) {
                                    // Block intent://, market://, and popup external app redirects
                                    return true
                                }
                                if (isStrongSnifferStreamUrl(next, request.requestHeaders)) {
                                    finishWithStream(next, currentPageUrl)
                                    return true
                                }
                                val sameSite = isSameSiteDomain(next, targetUrl) ||
                                    isSameSiteDomain(next, currentPageUrl)
                                if (!sameSite && AdBlockEngine.evaluateRequest(next, currentPageUrl, settings) != null) {
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (finished.get() || url.isNullOrBlank() || url == "about:blank") return
                                cancelPendingJs()
                                currentPageUrl = url
                                visitedUrls.add(normalizeSnifferUrl(url))
                                extendTimeout(SNIFFER_EXTEND_SECONDS)
                                statusMessage = "Loading step $currentStep/$SNIFFER_MAX_STEPS..."
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (finished.get() || view == null || url.isNullOrBlank() || url == "about:blank") return
                                currentPageUrl = url
                                visitedUrls.add(normalizeSnifferUrl(url))
                                extendTimeout(SNIFFER_EXTEND_SECONDS)
                                statusMessage = "Waiting for DOM (step $currentStep/$SNIFFER_MAX_STEPS)..."

                                cancelPendingJs()
                                val scanTask = Runnable {
                                    if (finished.get()) return@Runnable
                                    val activeView = webViewRef[0] ?: return@Runnable
                                    statusMessage = "Scanning step $currentStep/$SNIFFER_MAX_STEPS..."
                                    val js = buildAutoNavigationJs(visitedUrls.toSet())
                                    activeView.evaluateJavascript(js) { rawJson ->
                                        if (finished.get()) return@evaluateJavascript
                                        val cleaned = rawJson?.trim().orEmpty()
                                            .removePrefix("\"").removeSuffix("\"")
                                            .replace("\\\"", "\"")
                                            .replace("\\\\", "\\")
                                        val parsed = runCatching { JSONObject(cleaned) }.getOrNull()
                                            ?: return@evaluateJavascript

                                        val directVid = parsed.optString("video").trim()
                                        if (directVid.startsWith("http", true) && !SNIFFER_DRM_TOKEN_REGEX.containsMatchIn(directVid)) {
                                            finishWithStream(directVid, url)
                                            return@evaluateJavascript
                                        }
                                        val clicked = parsed.optBoolean("clicked", false)
                                        val label = parsed.optString("label").trim()
                                        if (clicked) {
                                            if (currentStep < SNIFFER_MAX_STEPS) currentStep += 1
                                            extendTimeout(SNIFFER_EXTEND_SECONDS)
                                            statusMessage = if (label.isNotBlank()) "Clicked \"$label\"..." else "Following button..."
                                            return@evaluateJavascript
                                        }
                                        if (currentStep >= SNIFFER_MAX_STEPS) {
                                            statusMessage = "Listening for video stream..."
                                            return@evaluateJavascript
                                        }
                                        val iframeUrl = parsed.optString("iframe").trim()
                                        val nextLink = parsed.optString("next").trim()
                                        val hop = when {
                                            nextLink.startsWith("http", true) &&
                                                normalizeSnifferUrl(nextLink) !in visitedUrls &&
                                                !SNIFFER_DRM_TOKEN_REGEX.containsMatchIn(nextLink) -> nextLink
                                            iframeUrl.startsWith("http", true) &&
                                                normalizeSnifferUrl(iframeUrl) !in visitedUrls &&
                                                !SNIFFER_DRM_TOKEN_REGEX.containsMatchIn(iframeUrl) -> iframeUrl
                                            else -> ""
                                        }
                                        if (hop.isNotEmpty()) {
                                            visitedUrls.add(normalizeSnifferUrl(hop))
                                            currentStep += 1
                                            currentPageUrl = hop
                                            extendTimeout(SNIFFER_EXTEND_SECONDS)
                                            statusMessage = when {
                                                hop == iframeUrl -> "Following embed (step $currentStep/$SNIFFER_MAX_STEPS)..."
                                                label.isNotBlank() -> "Opening \"$label\" ($currentStep/$SNIFFER_MAX_STEPS)..."
                                                else -> "Opening next step ($currentStep/$SNIFFER_MAX_STEPS)..."
                                            }
                                            mainHandler.post {
                                                if (!finished.get()) webViewRef[0]?.loadUrl(hop)
                                            }
                                        } else {
                                            statusMessage = "Listening for video stream..."
                                        }
                                    }
                                }
                                pendingJsRunnable[0] = scanTask
                                mainHandler.postDelayed(scanTask, AUTO_CLICK_DELAY_MS)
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
            border = BorderStroke(
                1.5.dp,
                if (timedOut) LiveCrimson.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth(0.92f)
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
                        text = "Timed out after ${SNIFFER_TIMEOUT_SECONDS}s while checking \"$title\". Open it in Web Bridge to tap play/download manually while the sniffer keeps listening.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            val stuck = currentPageUrl.ifBlank { targetUrl }
                            finished.set(true)
                            destroyWebViewNow()
                            onOpenInWebBridge(stuck)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(webBridgeFocusRequester)
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .testTag("smart_sniffer_open_web_bridge")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open in Web Bridge")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                timedOut = false
                                attemptKey += 1
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("smart_sniffer_retry")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        TextButton(
                            onClick = {
                                finished.set(true)
                                destroyWebViewNow()
                                onCancel()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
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
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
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
