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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatBytes
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StellarViolet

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
    onSaveAndTestBridge: (String) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onAutoPlayNextChange: (Boolean) -> Unit,
    onHwDecoderChange: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onClearContinueWatching: () -> Unit
) {
    var bridgeInput by remember(settings.torrentBridgeUrl) { mutableStateOf(settings.torrentBridgeUrl) }
    var whitelistInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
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
                    color = Color.White
                )
                Text(
                    text = "Ad-Blocker Shield, Video Engine, Torrent Bridge & Privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            Icon(Icons.Filled.Add, contentDescription = "Add domain to whitelist", tint = StarlightCyan)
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

        // Torrent Bridge Section
        item(key = "bridge_section") {
            SectionHeader(
                title = "Torrent / Magnet Bridge",
                subtitle = "Connect TorrServer or any HTTP torrent streaming proxy",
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Hub, contentDescription = null, tint = StellarViolet)
                        Spacer(Modifier.width(8.dp))
                        Text("HTTP Bridge Endpoint", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = bridgeInput,
                        onValueChange = { bridgeInput = it },
                        label = { Text("Bridge Base URL") },
                        placeholder = { Text("http://127.0.0.1:8090") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveAndTestBridge(bridgeInput) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save & Ping Bridge")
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
                        Icon(Icons.Filled.VideoSettings, contentDescription = null, tint = StarlightCyan)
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
                    SettingToggleRow("Hardware Video Decoder", "Recommended for 4K / HDR efficiency", settings.preferHardwareDecoder, onHwDecoderChange)
                    SettingToggleRow("Auto-Play Next Episode", "Continue smoothly through web series", settings.autoPlayNext, onAutoPlayNextChange)
                    SettingToggleRow("Wi-Fi Only Downloads", "Avoid mobile data for large files", settings.wifiOnlyDownloads, onWifiOnlyChange)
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
                        Text(formatBytes(storageUsedBytes), style = MaterialTheme.typography.labelLarge, color = StarlightCyan)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Continue Watching entries", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$continueWatchingCount", style = MaterialTheme.typography.labelLarge, color = Color.White)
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

        item(key = "version_footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Net Star v1.0",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Media3 ExoPlayer · Material Design 3 Dark",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
