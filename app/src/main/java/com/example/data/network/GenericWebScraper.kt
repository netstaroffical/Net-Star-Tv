package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.IOException

data class ScrapedCard(
    val title: String,
    val pageUrl: String,
    val posterUrl: String?,
    val isDirectStream: Boolean = false
)

data class ScrapedCategory(
    val label: String,
    val url: String
)

data class ScrapedPage(
    val pageUrl: String,
    val title: String,
    val categories: List<ScrapedCategory>,
    val cards: List<ScrapedCard>,
    val directStreams: List<ScrapedCard>,
    val nextPageUrl: String?,
    val prevPageUrl: String?
)

/**
 * Lightweight, lazy-loading generic HTML page scraper using the existing OkHttp client.
 * Fetches strictly one requested page per call with zero extra dependencies.
 */
object GenericWebScraper {

    private const val MAX_HTML_BYTES = 2 * 1024 * 1024 // 2 MB cap for low-RAM TV boxes
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val scriptStyleRegex = Regex("""<(script|style|noscript|svg)\b[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val titleTagRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val anchorRegex = Regex("""<a\b([^>]*)>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val linkRelRegex = Regex("""<link\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val imgRegex = Regex("""<img\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val sourceTagRegex = Regex("""<(?:video|source)\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val attrRegex = Regex("""([a-zA-Z0-9_:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""")
    private val stripTagsRegex = Regex("""<[^>]+>""")
    private val whitespaceRegex = Regex("""\s+""")
    private val directStreamRegex = Regex("""\.(?:mp4|m3u8|mkv|webm)(?:\?|#|$)""", RegexOption.IGNORE_CASE)
    private val pageNumberPathRegex = Regex("""(/page/)(\d+)(/?)""", RegexOption.IGNORE_CASE)

    private val ignoredLinkWords = setOf(
        "login", "log in", "sign in", "signup", "sign up", "register", "account",
        "privacy", "privacy policy", "terms", "dmca", "contact", "about", "faq",
        "disclaimer", "cookie", "cookies", "policy", "rss", "facebook", "twitter",
        "telegram", "instagram", "youtube", "discord", "home"
    )
    private val ignoredImageTokens = listOf("spacer", "pixel", "blank.", "1x1", "loading", "avatar", "emoji", "icon-")
    private val nextWords = listOf("next page", "next", "older", "»", "›", "→")
    private val prevWords = listOf("previous page", "prev page", "previous", "prev", "newer", "«", "‹", "←")

    suspend fun fetchPage(targetUrl: String): Result<ScrapedPage> = withContext(Dispatchers.IO) {
        runCatching {
            val baseHttpUrl = targetUrl.trim().toHttpUrlOrNull()
                ?: throw IllegalArgumentException("Invalid URL")
            val scheme = baseHttpUrl.scheme.lowercase()
            if (scheme != "http" && scheme != "https") {
                throw IllegalArgumentException("Only http:// and https:// URLs are supported")
            }

            val request = Request.Builder()
                .url(baseHttpUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            val response = NetStarHttpClient.sharedClient.newCall(request).execute()
            response.use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} loading page")
                }
                val finalUrl = resp.request.url
                val body = resp.body ?: throw IOException("Empty response body")
                val rawBytes = body.source().use { source ->
                    source.request(MAX_HTML_BYTES.toLong())
                    val available = minOf(source.buffer.size, MAX_HTML_BYTES.toLong()).toInt()
                    source.buffer.readByteArray(available.toLong())
                }
                val html = rawBytes.toString(Charsets.UTF_8)
                parseHtml(finalUrl, html)
            }
        }
    }

    private fun parseHtml(baseUrl: HttpUrl, rawHtml: String): ScrapedPage {
        val pageTitle = decodeEntities(
            titleTagRegex.find(rawHtml)?.groupValues?.get(1).orEmpty()
        ).replace(whitespaceRegex, " ").trim().ifBlank { baseUrl.host }

        // Check <link rel="next|prev"> in full HTML before stripping heavy sections
        var nextUrl: String? = null
        var prevUrl: String? = null
        linkRelRegex.findAll(rawHtml).forEach { match ->
            val attrs = parseAttrs(match.groupValues[1])
            val rel = attrs["rel"].orEmpty().lowercase()
            val href = resolveHttpUrl(baseUrl, attrs["href"]) ?: return@forEach
            if (nextUrl == null && rel.contains("next")) nextUrl = href
            if (prevUrl == null && rel.contains("prev")) prevUrl = href
        }

        val cleanedHtml = scriptStyleRegex.replace(rawHtml, " ")
        val directStreams = linkedMapOf<String, ScrapedCard>()
        val cards = linkedMapOf<String, ScrapedCard>()
        val categories = linkedMapOf<String, ScrapedCategory>()

        // Capture <video> / <source> direct stream URLs
        sourceTagRegex.findAll(cleanedHtml).forEach { match ->
            val attrs = parseAttrs(match.groupValues[1])
            val src = resolveHttpUrl(baseUrl, attrs["src"] ?: attrs["data-src"]) ?: return@forEach
            if (isDirectVideoUrl(src) && src !in directStreams) {
                directStreams[src] = ScrapedCard(
                    title = guessStreamLabel(src, directStreams.size + 1),
                    pageUrl = src,
                    posterUrl = null,
                    isDirectStream = true
                )
            }
        }

        // Parse <a> elements for media cards, direct video links, categories, and pagination
        anchorRegex.findAll(cleanedHtml).forEach { match ->
            val attrs = parseAttrs(match.groupValues[1])
            val inner = match.groupValues[2]
            val rawHref = attrs["href"] ?: return@forEach
            val resolvedUrl = resolveHttpUrl(baseUrl, rawHref) ?: return@forEach

            val rel = attrs["rel"].orEmpty().lowercase()
            val text = decodeEntities(stripTagsRegex.replace(inner, " "))
                .replace(whitespaceRegex, " ")
                .trim()
            val ariaOrTitle = decodeEntities(
                attrs["title"].orEmpty().ifBlank { attrs["aria-label"].orEmpty() }
            ).replace(whitespaceRegex, " ").trim()
            val labelLower = (text.ifBlank { ariaOrTitle }).lowercase()

            // Pagination detection
            if (nextUrl == null && (rel.contains("next") || isPaginationLabel(labelLower, nextWords) || isNextPageUrl(baseUrl.toString(), resolvedUrl))) {
                if (!resolvedUrl.equals(baseUrl.toString(), ignoreCase = true)) {
                    nextUrl = resolvedUrl
                }
            }
            if (prevUrl == null && (rel.contains("prev") || isPaginationLabel(labelLower, prevWords))) {
                if (!resolvedUrl.equals(baseUrl.toString(), ignoreCase = true)) {
                    prevUrl = resolvedUrl
                }
            }

            // Direct .mp4 / .m3u8 links
            if (isDirectVideoUrl(resolvedUrl)) {
                if (resolvedUrl !in directStreams) {
                    val label = text.ifBlank { ariaOrTitle }.ifBlank { guessStreamLabel(resolvedUrl, directStreams.size + 1) }
                    directStreams[resolvedUrl] = ScrapedCard(
                        title = label.take(80),
                        pageUrl = resolvedUrl,
                        posterUrl = null,
                        isDirectStream = true
                    )
                }
                return@forEach
            }

            // Cards containing an <img> poster thumbnail
            val imgMatch = imgRegex.find(inner)
            if (imgMatch != null) {
                val imgAttrs = parseAttrs(imgMatch.groupValues[1])
                val poster = extractBestImageUrl(baseUrl, imgAttrs)
                val cardTitle = text
                    .ifBlank { ariaOrTitle }
                    .ifBlank { decodeEntities(imgAttrs["alt"].orEmpty()).trim() }
                    .replace(whitespaceRegex, " ")
                    .take(90)
                if (poster != null && cardTitle.isNotBlank() && resolvedUrl !in cards) {
                    cards[resolvedUrl] = ScrapedCard(
                        title = cardTitle,
                        pageUrl = resolvedUrl,
                        posterUrl = poster,
                        isDirectStream = false
                    )
                }
                return@forEach
            }

            // Category / folder text links (same host, short descriptive label, skip pagination/boilerplate)
            val linkHost = resolvedUrl.toHttpUrlOrNull()?.host
            if (linkHost.equals(baseUrl.host, ignoreCase = true) &&
                text.length in 3..34 &&
                labelLower !in ignoredLinkWords &&
                !isPaginationLabel(labelLower, nextWords) &&
                !isPaginationLabel(labelLower, prevWords) &&
                text.any { it.isLetter() } &&
                !resolvedUrl.equals(baseUrl.toString(), ignoreCase = true) &&
                categories.size < 40 &&
                resolvedUrl !in categories
            ) {
                categories[resolvedUrl] = ScrapedCategory(label = text, url = resolvedUrl)
            }
        }

        // Remove categories that duplicate media cards
        val filteredCategories = categories.values.filterNot { it.url in cards }.take(30)

        // Fallback URL-pattern pagination if next wasn't explicitly linked
        if (nextUrl == null && cards.size >= 8) {
            nextUrl = detectNextByUrlPattern(baseUrl.toString(), cleanedHtml)
        }

        return ScrapedPage(
            pageUrl = baseUrl.toString(),
            title = pageTitle,
            categories = filteredCategories,
            cards = cards.values.toList(),
            directStreams = directStreams.values.toList(),
            nextPageUrl = nextUrl,
            prevPageUrl = prevUrl
        )
    }

    private fun parseAttrs(raw: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        attrRegex.findAll(raw).forEach { m ->
            val key = m.groupValues[1].lowercase()
            val value = m.groupValues[2].ifEmpty { m.groupValues[3] }.ifEmpty { m.groupValues[4] }
            map[key] = value.trim()
        }
        return map
    }

    private fun extractBestImageUrl(baseUrl: HttpUrl, attrs: Map<String, String>): String? {
        val srcsetFirst = attrs["srcset"]?.split(",")?.firstOrNull()?.trim()?.substringBefore(' ')
        val candidates = listOf(
            attrs["data-src"],
            attrs["data-lazy-src"],
            attrs["data-original"],
            attrs["data-poster"],
            srcsetFirst,
            attrs["src"]
        )
        for (raw in candidates) {
            val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("data:", true) } ?: continue
            val resolved = resolveHttpUrl(baseUrl, cleaned) ?: continue
            val lower = resolved.lowercase()
            if (ignoredImageTokens.any { lower.contains(it) }) continue
            return resolved
        }
        return null
    }

    private fun resolveHttpUrl(baseUrl: HttpUrl, raw: String?): String? {
        val trimmed = decodeEntities(raw?.trim().orEmpty())
        if (trimmed.isEmpty() ||
            trimmed.startsWith("#") ||
            trimmed.startsWith("javascript:", true) ||
            trimmed.startsWith("mailto:", true) ||
            trimmed.startsWith("tel:", true) ||
            trimmed.startsWith("data:", true)
        ) return null
        val resolved = baseUrl.resolve(trimmed) ?: return null
        val scheme = resolved.scheme.lowercase()
        return if (scheme == "http" || scheme == "https") resolved.toString() else null
    }

    fun isDirectVideoUrl(url: String): Boolean = directStreamRegex.containsMatchIn(url)

    private fun isPaginationLabel(lower: String, tokens: List<String>): Boolean {
        if (lower.isEmpty() || lower.length > 18) return false
        return tokens.any { token ->
            lower == token || lower.startsWith("$token ") || lower.endsWith(" $token")
        }
    }

    private fun isNextPageUrl(currentUrl: String, candidateUrl: String): Boolean {
        val curPathMatch = pageNumberPathRegex.find(currentUrl)
        val candPathMatch = pageNumberPathRegex.find(candidateUrl)
        if (candPathMatch != null) {
            val candNum = candPathMatch.groupValues[2].toIntOrNull() ?: return false
            val curNum = curPathMatch?.groupValues?.get(2)?.toIntOrNull() ?: 1
            if (candNum == curNum + 1) return true
        }
        val curPage = extractQueryPage(currentUrl) ?: 1
        val candPage = extractQueryPage(candidateUrl) ?: return false
        return candPage == curPage + 1
    }

    private fun detectNextByUrlPattern(currentUrl: String, html: String): String? {
        val curHttp = currentUrl.toHttpUrlOrNull() ?: return null
        val curPage = pageNumberPathRegex.find(currentUrl)?.groupValues?.get(2)?.toIntOrNull()
            ?: extractQueryPage(currentUrl)
            ?: 1
        val targetPage = curPage + 1
        val pageQueryPresent = html.contains("?page=$targetPage", true) || html.contains("&page=$targetPage", true)
        val pagePathPresent = html.contains("/page/$targetPage", true)
        return when {
            pagePathPresent && pageNumberPathRegex.containsMatchIn(currentUrl) -> {
                pageNumberPathRegex.replace(currentUrl) { "${it.groupValues[1]}$targetPage${it.groupValues[3]}" }
            }
            pageQueryPresent -> {
                curHttp.newBuilder().setQueryParameter("page", targetPage.toString()).build().toString()
            }
            else -> null
        }
    }

    private fun extractQueryPage(url: String): Int? {
        val parsed = url.toHttpUrlOrNull() ?: return null
        return parsed.queryParameter("page")?.toIntOrNull()
            ?: parsed.queryParameter("p")?.toIntOrNull()
    }

    private fun guessStreamLabel(url: String, index: Int): String {
        val seg = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        return if (seg.isNotBlank() && seg.length <= 48) seg else "Video Stream $index"
    }

    private fun decodeEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&raquo;", "»")
            .replace("&laquo;", "«")
            .replace("&rsaquo;", "›")
            .replace("&lsaquo;", "‹")
            .replace(Regex("&#(\\d+);")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
    }
}
