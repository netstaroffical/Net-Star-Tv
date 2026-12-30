package com.example.data.network

import android.net.Uri
import com.example.data.model.AppSettings
import com.example.data.model.StreamFormat

object AdBlockEngine {

    private val adDomains = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adnxs.com",
        "adsrvr.org",
        "advertising.com",
        "admob.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "casalemedia.com",
        "media.net",
        "propellerads.com",
        "exoclick.com",
        "trafficjunky.net",
        "juicyads.com",
        "revcontent.com",
        "mgid.com",
        "adsterra.com",
        "monetag.com",
        "hilltopads.net",
        "clickadu.com",
        "richads.com",
        "yieldmo.com",
        "moatads.com",
        "serving-sys.com",
        "amazon-adsystem.com",
        "ads-twitter.com",
        "adcolony.com",
        "unityads.unity3d.com",
        "applovin.com",
        "chartboost.com",
        "inmobi.com",
        "vungle.com",
        "ads.youtube.com",
        "ad.youtube.com",
        "s.youtube.com",
        "imasdk.googleapis.com",
        "fundingchoicesmessages.google.com",
        "zedo.com",
        "adroll.com",
        "bidswitch.net",
        "smartadserver.com",
        "adform.net",
        "admaven.com",
        "ad-maven.com",
        "popmyads.com",
        "clicksor.com",
        "syndication.realsrv.com",
        "syndication.exosrv.com"
    )

    private val trackerDomains = setOf(
        "google-analytics.com",
        "googletagmanager.com",
        "analytics.google.com",
        "connect.facebook.net",
        "pixel.facebook.com",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "mixpanel.com",
        "segment.io",
        "amplitude.com",
        "fullstory.com",
        "clarity.ms",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "matomo.cloud",
        "newrelic.com",
        "nr-data.net",
        "bugsnag.com",
        "sentry.io"
    )

    private val popupDomains = setOf(
        "popads.net",
        "popcash.net",
        "popunder.net",
        "onclickads.net",
        "adcash.com",
        "adf.ly",
        "shorte.st",
        "ouo.io",
        "shrinkme.io",
        "linkvertise.com",
        "bc.vc",
        "pushengage.com",
        "onesignal.com",
        "izooto.com"
    )

    private val cryptoMinerDomains = setOf(
        "coinhive.com",
        "coin-hive.com",
        "cryptoloot.pro",
        "jsecoin.com",
        "minero.cc",
        "webminepool.com",
        "coinimp.com",
        "authedmine.com"
    )

    private val adPathHints = listOf(
        "/ads/",
        "/adserver",
        "/advert",
        "/pagead/",
        "/popunder",
        "/banner_ad",
        "/prebid",
        "adsbygoogle",
        "/api/stats/ads",
        "/youtubei/v1/player/ad_break",
        "/get_midroll_info",
        "/pcs/activeview",
        "/ptracking?"
    )

    private val videoExtensions = listOf(
        ".m3u8", ".mpd", ".mp4", ".m4v", ".mkv", ".webm", ".mov", ".avi", ".ts", ".flv", ".ism/manifest"
    )

    enum class BlockReason(val label: String) {
        AD("Ad"),
        TRACKER("Tracker"),
        POPUP("Popup"),
        CRYPTO_MINER("Miner")
    }

    fun evaluateRequest(
        requestUrl: String,
        pageUrl: String?,
        settings: AppSettings
    ): BlockReason? {
        if (!settings.adBlockEnabled) return null

        val requestHost = extractHost(requestUrl) ?: return null
        val pageHost = pageUrl?.let { extractHost(it) }

        if (pageHost != null && isWhitelisted(pageHost, settings.whitelistedDomains)) {
            return null
        }
        if (isWhitelisted(requestHost, settings.whitelistedDomains)) {
            return null
        }

        if (settings.blockCryptoMiners && matchesDomainSet(requestHost, cryptoMinerDomains)) {
            return BlockReason.CRYPTO_MINER
        }
        if (settings.blockPopups && matchesDomainSet(requestHost, popupDomains)) {
            return BlockReason.POPUP
        }
        if (settings.blockTrackers && matchesDomainSet(requestHost, trackerDomains)) {
            return BlockReason.TRACKER
        }
        if (matchesDomainSet(requestHost, adDomains)) {
            return BlockReason.AD
        }

        val lowerUrl = requestUrl.lowercase()
        if (!isPlayableStreamUrl(lowerUrl) && adPathHints.any { lowerUrl.contains(it) }) {
            return BlockReason.AD
        }

        return null
    }

    fun isPlayableStreamUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        if (lower.startsWith("magnet:?")) return true
        if (lower.contains(".m3u8") || lower.contains(".mpd") || lower.contains(".torrent")) return true
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        return videoExtensions.any { pathOnly.endsWith(it) }
    }

    fun detectFormat(url: String): StreamFormat = StreamFormat.detect(url)

    fun isYouTubeUrl(url: String): Boolean {
        val host = extractHost(url) ?: return false
        return host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtu.be" ||
            host == "youtube-nocookie.com"
    }

    private fun extractHost(url: String): String? {
        return runCatching { Uri.parse(url).host?.lowercase()?.removePrefix("www.") }.getOrNull()
    }

    private fun isWhitelisted(host: String, whitelist: Set<String>): Boolean {
        return whitelist.any { allowed -> host == allowed || host.endsWith(".$allowed") }
    }

    private fun matchesDomainSet(host: String, domains: Set<String>): Boolean {
        return domains.any { blocked -> host == blocked || host.endsWith(".$blocked") }
    }
}
