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
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.LiveCrimson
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
    onClearContinueWatching: () -> Unit,
    backupSummary: com.example.data.local.AccountBackupSummary = com.example.data.local.AccountBackupSummary(),
    isBackupBusy: Boolean = false,
    onRefreshBackupSummary: () -> Unit = {},
    onExportBackupToUri: (Uri) -> Unit = {},
    onRestoreBackupFromUri: (Uri) -> Unit = {},
    onSaveQuickLocalBackup: () -> Unit = {},
    onRestoreQuickLocalBackup: () -> Unit = {},
    onOpenSmartSources: () -> Unit = {}
) {
    val settingsContext = LocalContext.current
    val smartSourceStore = remember(settingsContext) { com.example.data.local.SmartSourceStore(settingsContext.applicationContext) }
    var smartSources by remember { mutableStateOf(smartSourceStore.loadSources()) }
    var smartSourceNameInput by remember { mutableStateOf("") }
    var smartSourceUrlInput by remember { mutableStateOf("") }
    var smartSourceFeedback by remember { mutableStateOf<String?>(null) }
    var openFolder by remember { mutableStateOf<SettingsFolder?>(null) }
    var dohInput by remember(settings.dohProviderUrl) { mutableStateOf(settings.dohProviderUrl) }
    var whitelistInput by remember { mutableStateOf("") }
    val isDark = isNetStarDarkTheme(settings.themeMode)

    BackHandler(enabled = openFolder != null) {
        openFolder = null
    }

    LaunchedEffect(Unit) {
        onRefreshBackupSummary()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackupToUri(uri)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackupFromUri(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item(key = "settings_header") {
            if (openFolder == null) {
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
                        text = "Select a folder to manage preferences",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { openFolder = null },
                        modifier = Modifier
                            .tvIconFocusRing()
                            .testTag("settings_folder_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings folders",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = openFolder!!.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (openFolder == null) {
            item(key = "settings_folders_list") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsFolderCard(
                        icon = Icons.Filled.Palette,
                        title = SettingsFolder.APPEARANCE.title,
                        subtitle = "${settings.themeMode.displayName} • 12 accent themes",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "settings_folder_appearance",
                        onClick = { openFolder = SettingsFolder.APPEARANCE }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.VideoSettings,
                        title = SettingsFolder.PLAYBACK.title,
                        subtitle = "${settings.preferredPlayerEngine.label} • ${settings.defaultPlaybackSpeed}x • Auto-reload 6h",
                        accent = MaterialTheme.colorScheme.secondary,
                        tag = "settings_folder_playback",
                        onClick = { openFolder = SettingsFolder.PLAYBACK }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.Language,
                        title = SettingsFolder.SOURCES.title,
                        subtitle = "${smartSources.size} saved website source${if (smartSources.size == 1) "" else "s"}",
                        accent = ShieldEmerald,
                        tag = "settings_folder_sources",
                        onClick = { openFolder = SettingsFolder.SOURCES }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.VpnKey,
                        title = SettingsFolder.NETWORK.title,
                        subtitle = if (settings.dohEnabled) "DoH ON • VPN & HTTPS" else "VPN, DoH & HTTPS links",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "settings_folder_network",
                        onClick = { openFolder = SettingsFolder.NETWORK }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.Shield,
                        title = SettingsFolder.ADBLOCK.title,
                        subtitle = if (settings.adBlockEnabled) "Shield ON • ${settings.blockedCount} blocked" else "Shield OFF • Whitelist & rules",
                        accent = ShieldEmerald,
                        tag = "settings_folder_adblock",
                        onClick = { openFolder = SettingsFolder.ADBLOCK }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.Backup,
                        title = SettingsFolder.BACKUP.title,
                        subtitle = "Favorites, deleted, Speed Dial, add-ons & profile",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "settings_folder_backup",
                        onClick = { openFolder = SettingsFolder.BACKUP }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.DeleteSweep,
                        title = SettingsFolder.LIBRARY.title,
                        subtitle = "${formatBytes(storageUsedBytes)} offline • $continueWatchingCount continue watching",
                        accent = MaterialTheme.colorScheme.secondary,
                        tag = "settings_folder_library",
                        onClick = { openFolder = SettingsFolder.LIBRARY }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.VideoSettings,
                        title = SettingsFolder.FORMATS.title,
                        subtitle = "12 supported formats • Media3 ExoPlayer & VLC",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "settings_folder_formats",
                        onClick = { openFolder = SettingsFolder.FORMATS }
                    )
                    SettingsFolderCard(
                        icon = Icons.Filled.Info,
                        title = SettingsFolder.ABOUT.title,
                        subtitle = "NetStar TV v${BuildConfig.VERSION_NAME} • Created by MRKK",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "settings_folder_about",
                        onClick = { openFolder = SettingsFolder.ABOUT }
                    )
                }
            }
        }

        // Display Mode (System / Dark / AMOLED / Light) + 12 Custom Multi-Color Themes
        if (openFolder == SettingsFolder.APPEARANCE) item(key = "themes_section") {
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
        if (openFolder == SettingsFolder.NETWORK) item(key = "network_security_section") {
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
        if (openFolder == SettingsFolder.ADBLOCK) item(key = "adblock_section") {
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
        if (openFolder == SettingsFolder.PLAYBACK) item(key = "playback_section") {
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
                    SettingToggleRow("Auto-Reload Live TV & Addons", "Refreshes on app open, bridge changes & every 6 hours", settings.autoReloadEnabled, onAutoReloadChange)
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

        // Sources -> Smart Sources (Lazy-loading Website Scraper & Auto Video Sniffer)
        if (openFolder == SettingsFolder.SOURCES) item(key = "smart_sources_settings_section") {
            SectionHeader(
                title = "Sources · Smart Sources",
                subtitle = "Save any website URL to browse lazily with pagination & auto video stream detection",
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("settings_smart_sources_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Website Sources (${smartSources.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Separate from Web Bridge, .ns plugins & M3U",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenSmartSources,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .tvFocusable(shape = RoundedCornerShape(10.dp))
                                .testTag("settings_open_smart_sources")
                        ) {
                            Text("Open")
                        }
                    }

                    OutlinedTextField(
                        value = smartSourceNameInput,
                        onValueChange = { smartSourceNameInput = it },
                        label = { Text("Source name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_smart_source_name")
                    )
                    OutlinedTextField(
                        value = smartSourceUrlInput,
                        onValueChange = { smartSourceUrlInput = it; smartSourceFeedback = null },
                        label = { Text("Paste website URL") },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_smart_source_url")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                smartSourceStore.addSource(smartSourceNameInput, smartSourceUrlInput)
                                    .onSuccess {
                                        smartSources = smartSourceStore.loadSources()
                                        smartSourceNameInput = ""
                                        smartSourceUrlInput = ""
                                        smartSourceFeedback = "Saved ${it.name}"
                                    }
                                    .onFailure { err ->
                                        smartSourceFeedback = err.message ?: "Invalid URL"
                                    }
                            },
                            enabled = com.example.data.local.SmartSourceStore.normalizeUrl(smartSourceUrlInput) != null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("settings_save_smart_source")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Website")
                        }
                        smartSourceFeedback?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    smartSources.forEach { src ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenSmartSources)
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(src.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(
                                    onClick = { smartSources = smartSourceStore.removeSource(src.id) },
                                    modifier = Modifier.tvIconFocusRing()
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove ${src.name}", tint = LiveCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Account Backup & Restore (Local Storage)
        if (openFolder == SettingsFolder.BACKUP) item(key = "account_backup_section") {
            SectionHeader(
                title = "Account Backup & Restore",
                subtitle = "Movies & Live TV favorites, deleted channels, Speed Dial, add-ons, profile picture & name",
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
            )
            val lastBackupLabel = remember(backupSummary.lastBackupAtMs) {
                if (backupSummary.lastBackupAtMs <= 0L) {
                    "Not backed up yet"
                } else {
                    val fmt = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
                    "Last backup: ${fmt.format(java.util.Date(backupSummary.lastBackupAtMs))}"
                }
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("settings_backup_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Local Storage Backup",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lastBackupLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (backupSummary.lastBackupAtMs > 0L) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isBackupBusy) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Movies Favs: ${backupSummary.movieFavoritesCount}",
                            "Live Favs: ${backupSummary.liveFavoritesCount}",
                            "Deleted: ${backupSummary.deletedChannelsCount}",
                            "Speed Dial: ${backupSummary.speedDialCount}",
                            "Add-ons: ${backupSummary.addonsCount}",
                            "Profiles: ${backupSummary.profilesCount}"
                        ).forEach { badge ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US)
                                    .format(java.util.Date())
                                try {
                                    exportBackupLauncher.launch("netstar_backup_$stamp.json")
                                } catch (_: ActivityNotFoundException) {
                                    onSaveQuickLocalBackup()
                                }
                            },
                            enabled = !isBackupBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("settings_backup_export_button")
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup")
                        }

                        OutlinedButton(
                            onClick = {
                                try {
                                    restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                } catch (_: ActivityNotFoundException) {
                                    onRestoreQuickLocalBackup()
                                }
                            },
                            enabled = !isBackupBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("settings_backup_restore_button")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }

                    // Quick on-device local copy controls (ideal for Android TV boxes without a file picker)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSaveQuickLocalBackup,
                            enabled = !isBackupBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusable(shape = RoundedCornerShape(12.dp))
                                .testTag("settings_quick_backup_save_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Quick Save", maxLines = 1)
                        }
                        if (backupSummary.hasLocalQuickBackup) {
                            OutlinedButton(
                                onClick = onRestoreQuickLocalBackup,
                                enabled = !isBackupBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusable(shape = RoundedCornerShape(12.dp))
                                    .testTag("settings_quick_backup_restore_button")
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Quick Restore", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Library & Privacy
        if (openFolder == SettingsFolder.LIBRARY) item(key = "library_section") {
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

        // Universal Format Engine (moved from Addons, Magnet removed)
        if (openFolder == SettingsFolder.FORMATS) item(key = "formats_section") {
            val formats = listOf("HLS .m3u8", "DASH .mpd", "Smooth .ism", "RTSP", "MP4", "MKV", "WebM", "MOV", "AVI", "MPEG-TS", "FLV", "SRT / VTT")
            SectionHeader(
                title = "Universal Format Engine",
                subtitle = "Supported streaming & media formats (Media3 ExoPlayer & VLC)",
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("settings_formats_card")
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    formats.forEach { fmt ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = fmt,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // About Net Star TV (last section in Settings)
        if (openFolder == SettingsFolder.ABOUT) item(key = "about_section") {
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
                            drawableRes = R.drawable.netstar_logo,
                            imageUrl = null,
                            contentDescription = "NetStar TV",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NetStar TV",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Created by MRKK",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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

private enum class SettingsFolder(val title: String) {
    APPEARANCE("Appearance & Themes"),
    PLAYBACK("Playback & Formats"),
    SOURCES("Sources"),
    NETWORK("VPN, DoH & HTTPS Security"),
    ADBLOCK("Ad-Blocker Shield"),
    BACKUP("Account Backup & Restore"),
    LIBRARY("Library & Privacy"),
    FORMATS("Universal Format Engine"),
    ABOUT("About")
}

@Composable
private fun SettingsFolderCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .tvFocusable(shape = RoundedCornerShape(16.dp), focusedScale = 1.02f)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
