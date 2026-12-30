package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class SignalQualityTier(val label: String) {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    BAD("Bad")
}

data class NetworkSnapshot(
    val isConnected: Boolean,
    val connectionType: String,
    val speedLabel: String,
    val speedMbps: Double,
    val signalDetail: String,
    val qualityTier: SignalQualityTier,
    val updatedAtMs: Long = System.currentTimeMillis()
)

object NetworkStatusHelper {

    private val speedTestClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    @Suppress("DEPRECATION")
    fun readSnapshot(context: Context): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return offlineSnapshot()
        val network = cm.activeNetwork ?: return offlineSnapshot()
        val caps = cm.getNetworkCapabilities(network) ?: return offlineSnapshot()

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return offlineSnapshot()

        val downKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        val estMbps = downKbps / 1000.0

        val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)

        val connectionType = when {
            isEthernet -> "Ethernet"
            isWifi -> "Wi-Fi"
            isCellular -> "Mobile"
            else -> "Online"
        }

        var rssiDbm: Int? = null
        var wifiLinkMbps: Int? = null
        if (isWifi) {
            val wifiInfo = extractWifiInfo(context, caps)
            if (wifiInfo != null) {
                val r = wifiInfo.rssi
                if (r in -120..-1) rssiDbm = r
                val ls = wifiInfo.linkSpeed
                if (ls > 0) wifiLinkMbps = ls
            }
        }

        val effectiveMbps = when {
            wifiLinkMbps != null && wifiLinkMbps > 0 -> wifiLinkMbps.toDouble()
            estMbps > 0.0 -> estMbps
            else -> 0.0
        }

        val qualityTier = when {
            isEthernet -> when {
                effectiveMbps >= 50.0 -> SignalQualityTier.EXCELLENT
                effectiveMbps >= 10.0 -> SignalQualityTier.GOOD
                effectiveMbps > 0.0 -> SignalQualityTier.BAD
                else -> SignalQualityTier.EXCELLENT
            }
            isWifi && rssiDbm != null -> when {
                rssiDbm >= -62 -> SignalQualityTier.EXCELLENT
                rssiDbm >= -75 -> SignalQualityTier.GOOD
                else -> SignalQualityTier.BAD
            }
            effectiveMbps >= 25.0 -> SignalQualityTier.EXCELLENT
            effectiveMbps >= 5.0 -> SignalQualityTier.GOOD
            else -> SignalQualityTier.BAD
        }

        val signalDetail = when {
            isWifi && rssiDbm != null -> "${qualityTier.label} ($rssiDbm dBm)"
            else -> qualityTier.label
        }

        return NetworkSnapshot(
            isConnected = true,
            connectionType = connectionType,
            speedLabel = formatSpeed(effectiveMbps),
            speedMbps = effectiveMbps,
            signalDetail = signalDetail,
            qualityTier = qualityTier
        )
    }

    suspend fun measureLiveSpeed(context: Context): NetworkSnapshot = withContext(Dispatchers.IO) {
        val base = readSnapshot(context)
        if (!base.isConnected) return@withContext base
        val measuredMbps = runCatching {
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=500000")
                .header("User-Agent", NetStarHttpClient.DEFAULT_USER_AGENT)
                .get()
                .build()
            val startNs = System.nanoTime()
            speedTestClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body ?: return@use null
                val buffer = ByteArray(16 * 1024)
                var totalBytes = 0L
                val stream = body.byteStream()
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    totalBytes += read
                }
                val elapsedSec = (System.nanoTime() - startNs) / 1_000_000_000.0
                if (elapsedSec <= 0.01 || totalBytes < 8_192L) return@use null
                (totalBytes * 8.0) / elapsedSec / 1_000_000.0
            }
        }.getOrNull()

        if (measuredMbps != null && measuredMbps > 0.05) {
            val tier = if (base.connectionType == "Wi-Fi" && base.signalDetail.contains("dBm")) {
                base.qualityTier
            } else {
                when {
                    measuredMbps >= 25.0 -> SignalQualityTier.EXCELLENT
                    measuredMbps >= 5.0 -> SignalQualityTier.GOOD
                    else -> SignalQualityTier.BAD
                }
            }
            base.copy(
                speedMbps = measuredMbps,
                speedLabel = formatSpeed(measuredMbps),
                qualityTier = tier,
                signalDetail = if (base.signalDetail.contains("dBm")) base.signalDetail else tier.label,
                updatedAtMs = System.currentTimeMillis()
            )
        } else {
            base
        }
    }

    @Suppress("DEPRECATION")
    private fun extractWifiInfo(context: Context, caps: NetworkCapabilities): WifiInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (caps.transportInfo as? WifiInfo)?.let { return it }
        }
        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wm?.connectionInfo
        }.getOrNull()
    }

    fun formatSpeed(mbps: Double): String = when {
        mbps <= 0.01 -> "-- Mbps"
        mbps >= 1.0 -> String.format(Locale.US, "%.1f Mbps", mbps)
        else -> {
            val kbps = mbps * 1000.0 / 8.0
            String.format(Locale.US, "%.0f KB/s", kbps)
        }
    }

    private fun offlineSnapshot() = NetworkSnapshot(
        isConnected = false,
        connectionType = "Offline",
        speedLabel = "0 Mbps",
        speedMbps = 0.0,
        signalDetail = "No Connection",
        qualityTier = SignalQualityTier.BAD
    )
}
