package com.example.data.network

import android.net.Uri
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object NetStarHttpClient {

    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    @Volatile
    private var dohEnabled: Boolean = false

    @Volatile
    private var dohEndpoint: String = "https://cloudflare-dns.com/dns-query"

    @Volatile
    private var httpsOnlyLinks: Boolean = true

    private val dnsCache = ConcurrentHashMap<String, CachedDnsRecord>()

    private data class CachedDnsRecord(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val userAgentInterceptor = Interceptor { chain ->
        val original = chain.request()
        val requestWithHeaders = original.newBuilder()
            .apply {
                if (original.header("User-Agent").isNullOrBlank()) {
                    header("User-Agent", DEFAULT_USER_AGENT)
                }
                if (original.header("Accept").isNullOrBlank()) {
                    header("Accept", "*/*")
                }
            }
            .build()
        chain.proceed(requestWithHeaders)
    }

    // Bootstrap client using system DNS strictly for resolving the DoH server itself
    private val bootstrapClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor(userAgentInterceptor)
        .build()

    private val dohDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (!dohEnabled) return Dns.SYSTEM.lookup(hostname)
            if (isIpOrLocalHost(hostname)) return Dns.SYSTEM.lookup(hostname)

            val dohHost = dohEndpoint.toHttpUrlOrNull()?.host
            if (dohHost != null && hostname.equals(dohHost, ignoreCase = true)) {
                return Dns.SYSTEM.lookup(hostname)
            }

            val now = System.currentTimeMillis()
            val cached = dnsCache[hostname]
            if (cached != null && cached.expiresAtMs > now) {
                return cached.addresses
            }

            val resolved = resolveViaJsonDoh(hostname)
            if (resolved.isNotEmpty()) {
                dnsCache[hostname] = CachedDnsRecord(resolved, now + 5 * 60 * 1000L)
                return resolved
            }
            return Dns.SYSTEM.lookup(hostname)
        }
    }

    val sharedClient: OkHttpClient = OkHttpClient.Builder()
        .dns(dohDns)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .addInterceptor(userAgentInterceptor)
        .build()

    fun configure(
        dohEnabled: Boolean,
        dohEndpoint: String,
        httpsOnlyLinks: Boolean
    ) {
        val changed = this.dohEnabled != dohEnabled || this.dohEndpoint != dohEndpoint
        this.dohEnabled = dohEnabled
        this.dohEndpoint = dohEndpoint.trim().ifBlank { "https://cloudflare-dns.com/dns-query" }
        this.httpsOnlyLinks = httpsOnlyLinks
        if (changed) dnsCache.clear()
    }

    /**
     * Upgrades external http:// links to https:// when HTTPS-only mode is enabled,
     * while leaving local LAN/loopback TorrServer bridges untouched.
     */
    fun normalizeStreamOrAddonUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (!httpsOnlyLinks || !clean.startsWith("http://", ignoreCase = true)) {
            return clean
        }
        val host = runCatching { Uri.parse(clean).host?.lowercase().orEmpty() }.getOrDefault("")
        if (isIpOrLocalHost(host)) return clean
        return "https://" + clean.removePrefix("http://").removePrefix("HTTP://")
    }

    private fun resolveViaJsonDoh(hostname: String): List<InetAddress> {
        return runCatching {
            val base = dohEndpoint.trim().trimEnd('?')
            val sep = if (base.contains('?')) '&' else '?'
            val url = "$base${sep}name=$hostname&type=A"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .build()
            bootstrapClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val body = res.body?.string().orEmpty()
                val json = JSONObject(body)
                val answers = json.optJSONArray("Answer") ?: return emptyList()
                val list = mutableListOf<InetAddress>()
                for (i in 0 until answers.length()) {
                    val ans = answers.optJSONObject(i) ?: continue
                    if (ans.optInt("type") == 1) {
                        val ip = ans.optString("data")
                        if (ip.isNotBlank()) {
                            runCatching { InetAddress.getByName(ip) }.getOrNull()?.let { list.add(it) }
                        }
                    }
                }
                list
            }
        }.getOrDefault(emptyList())
    }

    private fun isIpOrLocalHost(host: String): Boolean {
        val lower = host.lowercase()
        return lower == "localhost" ||
            lower.startsWith("127.") ||
            lower.startsWith("10.") ||
            lower.startsWith("192.168.") ||
            lower.startsWith("172.16.") ||
            lower.endsWith(".local") ||
            lower.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))
    }
}
