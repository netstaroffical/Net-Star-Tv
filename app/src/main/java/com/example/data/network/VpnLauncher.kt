package com.example.data.network

import android.content.Context
import android.content.Intent
import android.provider.Settings

data class VpnAppSpec(
    val id: String,
    val label: String,
    val packageName: String
)

object VpnLauncher {

    val supportedVpns: List<VpnAppSpec> = listOf(
        VpnAppSpec("proton", "Proton VPN", "ch.protonvpn.android"),
        VpnAppSpec("warp", "Cloudflare WARP", "com.cloudflare.onedotonedotonedotone"),
        VpnAppSpec("wireguard", "WireGuard", "com.wireguard.android"),
        VpnAppSpec("openvpn", "OpenVPN", "net.openvpn.openvpn"),
        VpnAppSpec("mullvad", "Mullvad VPN", "net.mullvad.mullvadvpn"),
        VpnAppSpec("tailscale", "Tailscale", "com.tailscale.ipn"),
        VpnAppSpec("nord", "NordVPN", "com.nordvpn.android"),
        VpnAppSpec("express", "ExpressVPN", "com.expressvpn.vpn"),
        VpnAppSpec("system", "System VPN Settings", "")
    )

    fun launchOneTouchVpn(context: Context, preferredPackage: String): String {
        val pm = context.packageManager

        // 1) Try user's preferred VPN app first
        if (preferredPackage.isNotBlank()) {
            val preferredIntent = pm.getLaunchIntentForPackage(preferredPackage)
            if (preferredIntent != null) {
                preferredIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val label = supportedVpns.firstOrNull { it.packageName == preferredPackage }?.label ?: "VPN"
                return runCatching {
                    context.startActivity(preferredIntent)
                    "Opening $label"
                }.getOrElse {
                    openSystemVpnSettings(context)
                }
            }
        }

        // 2) Auto-detect any installed supported VPN (Proton VPN prioritized first!)
        for (vpn in supportedVpns) {
            if (vpn.packageName.isBlank()) continue
            val intent = pm.getLaunchIntentForPackage(vpn.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching {
                    context.startActivity(intent)
                    "Opening ${vpn.label}"
                }.getOrElse { continue }
            }
        }

        // 3) Fallback to Android System VPN Settings
        return openSystemVpnSettings(context)
    }

    fun getInstalledVpnLabels(context: Context): List<VpnAppSpec> {
        val pm = context.packageManager
        return supportedVpns.filter { vpn ->
            vpn.packageName.isBlank() || pm.getLaunchIntentForPackage(vpn.packageName) != null
        }
    }

    private fun openSystemVpnSettings(context: Context): String {
        return runCatching {
            val intent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened Android VPN Settings"
        }.getOrElse {
            "Install Proton VPN or configure VPN in Android Settings"
        }
    }
}
