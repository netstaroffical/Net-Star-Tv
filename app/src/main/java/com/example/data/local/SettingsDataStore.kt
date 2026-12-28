package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.DohProviderOption
import com.example.data.model.NetStarThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.netStarDataStore: DataStore<Preferences> by preferencesDataStore(name = "netstar_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val AD_BLOCK_ENABLED = booleanPreferencesKey("ad_block_enabled")
        val BLOCK_TRACKERS = booleanPreferencesKey("block_trackers")
        val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
        val BLOCK_CRYPTO_MINERS = booleanPreferencesKey("block_crypto_miners")
        val BLOCKED_COUNT = longPreferencesKey("blocked_count")
        val WHITELISTED_DOMAINS = stringSetPreferencesKey("whitelisted_domains")
        val TORRENT_BRIDGE_URL = stringPreferencesKey("torrent_bridge_url")
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val PREFER_HW_DECODER = booleanPreferencesKey("prefer_hw_decoder")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val WEB_BRIDGE_HOME_URL = stringPreferencesKey("web_bridge_home_url")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val AUTO_RELOAD_ENABLED = booleanPreferencesKey("auto_reload_enabled")
        val AUTO_UPDATE_REPOS_ENABLED = booleanPreferencesKey("auto_update_repos_enabled")
        val DOH_ENABLED = booleanPreferencesKey("doh_enabled")
        val DOH_PROVIDER_URL = stringPreferencesKey("doh_provider_url")
        val HTTPS_ONLY_LINKS = booleanPreferencesKey("https_only_links")
        val PREFERRED_VPN_PACKAGE = stringPreferencesKey("preferred_vpn_package")
        val THEME_PRESET_NAME = stringPreferencesKey("theme_preset_name")
    }

    val settingsFlow: Flow<AppSettings> = context.netStarDataStore.data.map { prefs ->
        AppSettings(
            adBlockEnabled = prefs[Keys.AD_BLOCK_ENABLED] ?: true,
            blockTrackers = prefs[Keys.BLOCK_TRACKERS] ?: true,
            blockPopups = prefs[Keys.BLOCK_POPUPS] ?: true,
            blockCryptoMiners = prefs[Keys.BLOCK_CRYPTO_MINERS] ?: true,
            blockedCount = prefs[Keys.BLOCKED_COUNT] ?: 0L,
            whitelistedDomains = prefs[Keys.WHITELISTED_DOMAINS] ?: emptySet(),
            torrentBridgeUrl = prefs[Keys.TORRENT_BRIDGE_URL] ?: "http://127.0.0.1:8090",
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            preferHardwareDecoder = prefs[Keys.PREFER_HW_DECODER] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false,
            webBridgeHomeUrl = prefs[Keys.WEB_BRIDGE_HOME_URL] ?: "https://peach.blender.org/download/",
            profileName = prefs[Keys.PROFILE_NAME] ?: "Net Star Viewer",
            autoReloadEnabled = prefs[Keys.AUTO_RELOAD_ENABLED] ?: true,
            autoUpdateReposEnabled = prefs[Keys.AUTO_UPDATE_REPOS_ENABLED] ?: true,
            dohEnabled = prefs[Keys.DOH_ENABLED] ?: false,
            dohProviderUrl = prefs[Keys.DOH_PROVIDER_URL] ?: DohProviderOption.CLOUDFLARE.endpoint,
            httpsOnlyLinks = prefs[Keys.HTTPS_ONLY_LINKS] ?: true,
            preferredVpnPackage = prefs[Keys.PREFERRED_VPN_PACKAGE] ?: "ch.protonvpn.android",
            themePresetName = prefs[Keys.THEME_PRESET_NAME] ?: NetStarThemePreset.STARLIGHT_CYAN.name
        )
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.AD_BLOCK_ENABLED] = enabled }
    }

    suspend fun setBlockTrackers(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.BLOCK_TRACKERS] = enabled }
    }

    suspend fun setBlockPopups(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.BLOCK_POPUPS] = enabled }
    }

    suspend fun setBlockCryptoMiners(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.BLOCK_CRYPTO_MINERS] = enabled }
    }

    suspend fun incrementBlockedCount(delta: Long = 1L) {
        context.netStarDataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_COUNT] ?: 0L
            prefs[Keys.BLOCKED_COUNT] = current + delta
        }
    }

    suspend fun resetBlockedCount() {
        context.netStarDataStore.edit { it[Keys.BLOCKED_COUNT] = 0L }
    }

    suspend fun addWhitelistDomain(domain: String) {
        val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/")
        if (clean.isEmpty()) return
        context.netStarDataStore.edit { prefs ->
            val set = (prefs[Keys.WHITELISTED_DOMAINS] ?: emptySet()).toMutableSet()
            set.add(clean)
            prefs[Keys.WHITELISTED_DOMAINS] = set
        }
    }

    suspend fun removeWhitelistDomain(domain: String) {
        context.netStarDataStore.edit { prefs ->
            val set = (prefs[Keys.WHITELISTED_DOMAINS] ?: emptySet()).toMutableSet()
            set.remove(domain)
            prefs[Keys.WHITELISTED_DOMAINS] = set
        }
    }

    suspend fun setTorrentBridgeUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.isEmpty()) return
        context.netStarDataStore.edit { it[Keys.TORRENT_BRIDGE_URL] = clean }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.netStarDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.5f, 2.5f) }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setPreferHardwareDecoder(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.PREFER_HW_DECODER] = enabled }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.WIFI_ONLY_DOWNLOADS] = enabled }
    }

    suspend fun setWebBridgeHomeUrl(url: String) {
        context.netStarDataStore.edit { it[Keys.WEB_BRIDGE_HOME_URL] = url.trim() }
    }

    suspend fun setProfileName(name: String) {
        val clean = name.trim().ifBlank { "Net Star Viewer" }
        context.netStarDataStore.edit { it[Keys.PROFILE_NAME] = clean }
    }

    suspend fun setAutoReloadEnabled(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.AUTO_RELOAD_ENABLED] = enabled }
    }

    suspend fun setAutoUpdateReposEnabled(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.AUTO_UPDATE_REPOS_ENABLED] = enabled }
    }

    suspend fun setDohEnabled(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.DOH_ENABLED] = enabled }
    }

    suspend fun setDohProviderUrl(url: String) {
        val clean = url.trim().ifBlank { DohProviderOption.CLOUDFLARE.endpoint }
        context.netStarDataStore.edit { it[Keys.DOH_PROVIDER_URL] = clean }
    }

    suspend fun setHttpsOnlyLinks(enabled: Boolean) {
        context.netStarDataStore.edit { it[Keys.HTTPS_ONLY_LINKS] = enabled }
    }

    suspend fun setPreferredVpnPackage(pkg: String) {
        context.netStarDataStore.edit { it[Keys.PREFERRED_VPN_PACKAGE] = pkg }
    }

    suspend fun setThemePresetName(name: String) {
        context.netStarDataStore.edit { it[Keys.THEME_PRESET_NAME] = name }
    }
}
