package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.DohProviderOption
import com.example.data.model.NetStarThemeMode
import com.example.data.model.NetStarThemePreset
import com.example.data.model.VideoPlayerEngine
import com.example.data.network.VpnLauncher
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatBytes
import com.example.ui.components.tvFocusable
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import com.example.ui.theme.isNetStarDarkTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    storageUsedBytes: Long,
    continueWatchingCount: Int,
    onAdBlockEnabledChange: (Boolean) -> Unit,
    onBlockTrackersChange: (Boolean) -> Unit,
    onBlockPopupsChange: (Boolean) -> Unit,
    onBlockMinersChange: (Boolean) -> Unit,
    onResetBlockedCount: () -> Unit,
    onAddWhitelist: (String) -> Unit,
    onRemoveWhitelist: (String) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onAutoPlayNextChange: (Boolean) -> Unit,
    onAutoReloadChange: (Boolean) -> Unit,
    onAutoUpdateReposChange: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onThemePresetChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit = {},
    onDohEnabledChange: (Boolean) -> Unit,
    onDohProviderChange: (String) -> Unit,
    onHttpsOnlyChange: (Boolean) -> Unit,
    onPreferredVpnChange: (String) -> Unit,
    onLaunchVpn: () -> Unit,
    onPreferredEngineChange: (VideoPlayerEngine) -> Unit,
    onHwDecoderChange: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onForceTvModeChange: (Boolean) -> Unit = {},
    onClearContinueWatching: () -> Unit
) {
    var dohInput by remember(settings.dohProviderUrl) { mutableStateOf(settings.dohProviderUrl) }
    var whitelistInput by remember { mutableStateOf("") }
    val isDark = isNetStarDarkTheme(settings.themeMode)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item(key = "settings_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Dark Mode, 12 Themes, VPN, DoH / HTTPS, Ad-Shield & About",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Display Mode (System / Dark / AMOLED / Light) + 12 Custom Multi-Color Themes
        item(key = "themes_section") {
            SectionHeader(
                title = "Appearance & Themes",
                subtitle = "Choose System, Dark, AMOLED true black, or Light mode + 12 accent themes",
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Dark Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val modes = listOf(
                            Triple(NetStarThemeMode.SYSTEM, Icons.Filled.BrightnessAuto, "Follow device"),
                            Triple(NetStarThemeMode.DARK, Icons.Filled.DarkMode, "Obsidian"),
                            Triple(NetStarThemeMode.AMOLED, Icons.Filled.Contrast, "Pure black"),
                            Triple(NetStarThemeMode.LIGHT, Icons.Filled.LightMode, "Daylight")
                        )
                        modes.forEach { (mode, icon, _) ->
                            val selected = settings.themeMode == mode
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .tvFocusable(shape = RoundedCornerShape(12.dp))
                                    .clickable { onThemeModeChange(mode.name) }
                                    .testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Color Themes (${NetStarThemePreset.entries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NetStarThemePreset.entries.forEach { preset ->
                            val selected = settings.themePresetName == preset.name
                            val primary = Color(if (isDark) preset.primaryHex else preset.lightPrimaryHex)
                            val secondary = Color(preset.secondaryHex)
                            val container = Color(if (isDark) preset.containerHex else preset.lightContainerHex)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) container
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .tvFocusable(shape = RoundedCornerShape(14.dp), focusedBorderColor = primary)
                                    .clickable { onThemePresetChange(preset.name) }
                                    .testTag("theme_preset_${preset.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(primary)
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = if (isDark) Color.Black else Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(secondary)
                                            )
                                        }
                                    }
                                    Text(
                                        text = preset.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // One-Touch VPN, DoH & HTTPS Links Section
        item(key = "network_security_section") {
            SectionHeader(
                title = "VPN, DoH & HTTPS Security",
                subtitle = "One-touch Proton VPN launcher, DNS-over-HTTPS & encrypted links",
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.VpnKey,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("One-Touch VPN Key", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Choose your preferred VPN app (Proton VPN prioritized by default, falls back to any installed VPN or System VPN Settings).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VpnLauncher.supportedVpns.forEach { vpn ->
                            val selected = settings.preferredVpnPackage == vpn.packageName
                            FilterChip(
                                selected = selected,
                                onClick = { onPreferredVpnChange(vpn.packageName) },
                                label = { Text(vpn.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                    Button(
                        onClick = onLaunchVpn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_launch_vpn_button")
                    ) {
                        Icon(Icons.Filled.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Launch VPN Now")
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(
                            Icons.Filled.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("DNS-over-HTTPS (DoH)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (settings.dohEnabled) "Encrypted DNS active for addons & streams"
                                else "Using device default DNS",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (settings.dohEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.dohEnabled,
                            onCheckedChange = onDohEnabledChange,
                            modifier = Modifier.testTag("settings_doh_switch")
                        )
                    }

                    if (settings.dohEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DohProviderOption.entries.forEach { option ->
                                FilterChip(
                                    selected = settings.dohProviderUrl == option.endpoint,
                                    onClick = {
                                        dohInput = option.endpoint
                                        onDohProviderChange(option.endpoint)
                                    },
                                    label = { Text(option.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = dohInput,
                                onValueChange = { dohInput = it },
                                label = { Text("DoH HTTPS Endpoint") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = { onDohProviderChange(dohInput) }) {
                                Text("Save")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enforce HTTPS Links", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Upgrades external http:// links to https:// automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.httpsOnlyLinks,
                            onCheckedChange = onHttpsOnlyChange,
                            modifier = Modifier.testTag("settings_https_switch")
                        )
                    }
                }
            }
        }

        // Ad-Blocker Shield Card
        item(key = "adblock_section") {
            SectionHeader(
                title = "Ad-Blocker Shield",
                subtitle = "Blocks ads, trackers, popups & miners in Web Bridge",
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, ShieldEmerald.copy(alpha = if (settings.adBlockEnabled) 0.4f else 0.12f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ShieldEmeraldContainer)
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = ShieldEmerald)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Ad-Blocker", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${settings.blockedCount} requests blocked total",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShieldEmerald
                            )
                        }
                        Switch(
                            checked = settings.adBlockEnabled,
                            onCheckedChange = onAdBlockEnabledChange,
                            modifier = Modifier.testTag("settings_adblock_switch")
                        )
                    }

                    SettingToggleRow("Block Analytics Trackers", "Stops tracking pixels & beacons", settings.blockTrackers, onBlockTrackersChange)
                    SettingToggleRow("Block Popups & Redirects", "Prevents unwanted tab/ad redirects", settings.blockPopups, onBlockPopupsChange)
                    SettingToggleRow("Block Crypto Miners", "Drops browser coin-mining scripts", settings.blockCryptoMiners, onBlockMinersChange)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = whitelistInput,
                            onValueChange = { whitelistInput = it },
                            label = { Text("Whitelist domain") },
                            placeholder = { Text("example.com") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (whitelistInput.isNotBlank()) {
                                    onAddWhitelist(whitelistInput)
                                    whitelistInput = ""
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add domain to whitelist", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    if (settings.whitelistedDomains.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            settings.whitelistedDomains.forEach { domain ->
                                InputChip(
                                    selected = true,
                                    onClick = { onRemoveWhitelist(domain) },
                                    label = { Text(domain) },
                                    trailingIcon = {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove $domain", modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onResetBlockedCount,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Reset Counter")
                    }
                }
            }
        }

        // Playback Engine Section
        item(key = "playback_section") {
            SectionHeader(
                title = "Playback & Formats",
                subtitle = "Media3 ExoPlayer hardware & decoding options",
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VideoSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Default Video Player Engine", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Live TV uses ExoPlayer. Movies & Series support both ExoPlayer and LibVLC (MKV, AVI, WMV, FLV, AC3/DTS) with buffer-free auto-retry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            VideoPlayerEngine.AUTO to "Auto (Live: Exo)",
                            VideoPlayerEngine.EXO_PLAYER to "ExoPlayer",
                            VideoPlayerEngine.LIB_VLC to "LibVLC"
                        ).forEach { (eng, label) ->
                            FilterChip(
                                selected = settings.preferredPlayerEngine == eng,
                                onClick = { onPreferredEngineChange(eng) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VideoSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Default Playback Speed", style = MaterialTheme.typography.titleMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            FilterChip(
                                selected = settings.defaultPlaybackSpeed == speed,
                                onClick = { onDefaultSpeedChange(speed) },
                                label = { Text("${speed}x") }
                            )
                        }
                    }
                    SettingToggleRow("Auto-Reload Live TV & Addons", "Refreshes on launch, resume & reconnect (TV & mobile)", settings.autoReloadEnabled, onAutoReloadChange)
                    SettingToggleRow("Auto-Update Addons & Repos", "Syncs enabled addons, bridges & playlists automatically", settings.autoUpdateReposEnabled, onAutoUpdateReposChange)
                    OutlinedButton(
                        onClick = onSyncNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_sync_repos_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Update Bridges, Addons & Playlists Now")
                    }
                    SettingToggleRow("Hardware Video Decoder", "Recommended for 4K / HDR efficiency", settings.preferHardwareDecoder, onHwDecoderChange)
                    SettingToggleRow("Auto-Play Next Episode", "Continue smoothly through web series", settings.autoPlayNext, onAutoPlayNextChange)
                    SettingToggleRow("Wi-Fi Only Downloads", "Avoid mobile data for large files", settings.wifiOnlyDownloads, onWifiOnlyChange)
                    SettingToggleRow(
                        title = "Force TV Mode",
                        subtitle = "Preview Android TV left sidebar, D-pad focus rings & TV player overlays on mobile",
                        checked = settings.forceTvMode,
                        onCheckedChange = onForceTvModeChange,
                        switchTestTag = "settings_force_tv_mode_toggle"
                    )
                }
            }
        }

        // Library & Privacy
        item(key = "library_section") {
            SectionHeader(
                title = "Library & Privacy",
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Offline storage used", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatBytes(storageUsedBytes), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Continue Watching entries", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$continueWatchingCount", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onClearContinueWatching,
                        enabled = continueWatchingCount > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Continue Watching History")
                    }
                }
            }
        }

        // About Net Star TV (last section in Settings)
        item(key = "about_section") {
            SectionHeader(
                title = "About",
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("settings_about_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NetStarArtwork(
                            drawableRes = R.drawable.net_star_icon_1798489308689,
                            imageUrl = null,
                            contentDescription = "Net Star TV",
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Net Star TV",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Platforms", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Android Mobile · Google TV · Fire TV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Default Movie DB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("AIOStreams + CNCVerse Bridge", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Engine & Shield", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("ExoPlayer · LibVLC · DoH · Ad-Shield", style = MaterialTheme.typography.labelSmall, color = ShieldEmerald)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Created by", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Malu Appu",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(12.dp), focusedScale = 1.01f)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}
