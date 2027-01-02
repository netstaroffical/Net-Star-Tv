package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.data.local.ExtensionEntity
import com.example.data.model.ExtensionType
import com.example.ui.components.FormatBadge
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.NetworkStatusCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StellarViolet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    extensions: List<ExtensionEntity>,
    isSyncing: Boolean,
    adBlockEnabled: Boolean,
    onAddOrSyncExtension: (url: String, type: ExtensionType, customName: String?, catalogName: String?) -> Unit,
    onSyncAll: () -> Unit,
    onToggleExtension: (id: String, enabled: Boolean) -> Unit,
    onDeleteExtension: (id: String) -> Unit,
    onOpenWebBridge: () -> Unit,
    onOpenQuickPlay: () -> Unit,
    sidebarFocusRequester: FocusRequester? = null,
    restoreFocusItemId: String? = null,
    onRememberFocused: (itemId: String) -> Unit = {},
    onFocusRestored: (itemId: String) -> Unit = {}
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedExtension by remember { mutableStateOf<ExtensionEntity?>(null) }
    val restoreFocusRequester = remember { FocusRequester() }

    LaunchedEffect(restoreFocusItemId) {
        if (restoreFocusItemId != null) {
            delay(80L)
            runCatching { restoreFocusRequester.requestFocus() }
            onFocusRestored(restoreFocusItemId)
        }
    }

    if (showAddDialog) {
        AddExtensionDialog(
            onDismiss = { showAddDialog = false },
            onSubmit = { url, type, name, catalogName ->
                onAddOrSyncExtension(url, type, name, catalogName)
                showAddDialog = false
            }
        )
    }

    selectedExtension?.let { current ->
        val liveExt = extensions.firstOrNull { it.id == current.id } ?: current
        val extType = runCatching { ExtensionType.valueOf(liveExt.typeName) }
            .getOrDefault(ExtensionType.STREMIO_ADDON)
        AddonDetailDialog(
            extension = liveExt,
            typeLabel = extType.label,
            onDismiss = { selectedExtension = null },
            onToggle = { enabled -> onToggleExtension(liveExt.id, enabled) },
            onSync = if (liveExt.endpointUrl.startsWith("http")) {
                {
                    onAddOrSyncExtension(
                        liveExt.endpointUrl,
                        extType,
                        liveExt.name,
                        liveExt.catalogName.ifBlank { null }
                    )
                }
            } else null,
            onDelete = if (!liveExt.id.startsWith("ext_builtin_")) {
                {
                    onDeleteExtension(liveExt.id)
                    selectedExtension = null
                }
            } else null
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item(key = "explore_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Addons & Bridges",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Stremio addons, M3U playlists & Web Bridge",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onSyncAll,
                            modifier = Modifier
                                .then(if (restoreFocusItemId == "explore_sync_all") Modifier.focusRequester(restoreFocusRequester) else Modifier)
                                .focusProperties {
                                    if (sidebarFocusRequester != null) left = sidebarFocusRequester
                                }
                                .onFocusChanged { if (it.isFocused) onRememberFocused("explore_sync_all") }
                                .tvIconFocusRing()
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = "Sync all enabled addons", tint = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                        Button(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("add_extension_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            }
        }

        // Featured Bridges Cards
        item(key = "bridges_grid") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .then(if (restoreFocusItemId == "explore_web_bridge") Modifier.focusRequester(restoreFocusRequester) else Modifier)
                        .focusProperties {
                            if (sidebarFocusRequester != null) left = sidebarFocusRequester
                        }
                        .onFocusChanged { if (it.isFocused) onRememberFocused("explore_web_bridge") }
                        .tvFocusable(shape = RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenWebBridge)
                        .testTag("open_web_extractor_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Web Bridge", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Browse sites with Ad-Block & capture video streams.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                Icons.Filled.Shield,
                                contentDescription = null,
                                tint = if (adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (adBlockEnabled) "Ad-Block ON" else "Ad-Block OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, StellarViolet.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .then(if (restoreFocusItemId == "explore_torrent_url") Modifier.focusRequester(restoreFocusRequester) else Modifier)
                        .onFocusChanged { if (it.isFocused) onRememberFocused("explore_torrent_url") }
                        .tvFocusable(shape = RoundedCornerShape(18.dp), focusedBorderColor = StellarViolet)
                        .clickable(onClick = onOpenQuickPlay)
                        .testTag("open_torrent_bridge_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(StellarViolet.copy(alpha = 0.18f))
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, tint = StellarViolet)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Play URL", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Play direct HTTP/HTTPS video streams (MP4, MKV, HLS/M3U8).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Direct HTTP / HLS",
                            style = MaterialTheme.typography.labelSmall,
                            color = StellarViolet,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // TV-only Network Speed & Signal Strength widget (hidden on mobile touch mode)
        item(key = "tv_network_status_widget") {
            if (LocalIsTvMode.current) {
                NetworkStatusCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        // Installed Extensions List
        item(key = "installed_header") {
            SectionHeader(
                title = "Installed Sources (${extensions.size})",
                subtitle = "Enabled Stremio addons & M3U playlists auto-sync on launch",
                modifier = Modifier.padding(top = 18.dp, bottom = 10.dp)
            )
        }

        items(extensions, key = { it.id }) { ext ->
            val extType = runCatching { ExtensionType.valueOf(ext.typeName) }.getOrDefault(ExtensionType.STREMIO_ADDON)
            ExtensionRowCard(
                extension = ext,
                typeLabel = extType.label,
                onOpenDetails = { selectedExtension = ext },
                onToggle = { enabled -> onToggleExtension(ext.id, enabled) },
                onSync = if (ext.endpointUrl.startsWith("http")) {
                    { onAddOrSyncExtension(ext.endpointUrl, extType, ext.name, ext.catalogName.ifBlank { null }) }
                } else null,
                onDelete = if (!ext.id.startsWith("ext_builtin_")) {
                    { onDeleteExtension(ext.id) }
                } else null,
                sidebarFocusRequester = sidebarFocusRequester,
                restoreFocusRequester = if (restoreFocusItemId == ext.id) restoreFocusRequester else null,
                onFocused = { onRememberFocused(ext.id) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun ExtensionRowCard(
    extension: ExtensionEntity,
    typeLabel: String,
    onOpenDetails: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSync: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    sidebarFocusRequester: FocusRequester? = null,
    restoreFocusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val switchFR = remember(extension.id) { FocusRequester() }
    val syncFR = remember(extension.id) { FocusRequester() }
    val deleteFR = remember(extension.id) { FocusRequester() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .tvFocusable(shape = RoundedCornerShape(16.dp), focusedScale = 1.01f)
            .clickable(onClick = onOpenDetails)
            .testTag("addon_card_${extension.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(Icons.Filled.Extension, contentDescription = null, tint = StarlightCyan)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extension.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        FormatBadge(text = typeLabel, contentColor = StellarViolet)
                        if (extension.catalogName.isNotBlank()) {
                            FormatBadge(text = extension.catalogName, contentColor = StarlightCyan)
                        }
                    }
                }
                Switch(
                    checked = extension.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier
                        .focusRequester(restoreFocusRequester ?: switchFR)
                        .focusProperties {
                            if (sidebarFocusRequester != null) left = sidebarFocusRequester
                            if (onSync != null) down = syncFR else if (onDelete != null) down = deleteFR
                        }
                        .onFocusChanged { if (it.isFocused) onFocused() }
                        .tvFocusable(shape = RoundedCornerShape(24.dp), focusedScale = 1.08f)
                        .testTag("addon_toggle_${extension.id}")
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = extension.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = extension.statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = ShieldEmerald,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    if (onSync != null) {
                        IconButton(
                            onClick = onSync,
                            modifier = Modifier
                                .focusRequester(syncFR)
                                .focusProperties {
                                    if (sidebarFocusRequester != null) left = sidebarFocusRequester
                                    if (onDelete != null) right = deleteFR
                                    up = restoreFocusRequester ?: switchFR
                                }
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .tvIconFocusRing(focusedBorderColor = StarlightCyan)
                                .testTag("addon_sync_${extension.id}")
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "Sync ${extension.name}",
                                tint = StarlightCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .focusRequester(deleteFR)
                                .focusProperties {
                                    left = when {
                                        onSync != null -> syncFR
                                        sidebarFocusRequester != null -> sidebarFocusRequester
                                        else -> FocusRequester.Default
                                    }
                                    up = restoreFocusRequester ?: switchFR
                                }
                                .onFocusChanged { if (it.isFocused) onFocused() }
                                .tvIconFocusRing(focusedBorderColor = MaterialTheme.colorScheme.error)
                                .testTag("addon_delete_${extension.id}")
                        ) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Remove ${extension.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExtensionDialog(
    onDismiss: () -> Unit,
    onSubmit: (url: String, type: ExtensionType, customName: String?, catalogName: String?) -> Unit
) {
    var selectedType by remember { mutableStateOf(ExtensionType.STREMIO_ADDON) }
    var url by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var catalogName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Extension or Bridge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a Stremio addon manifest.json URL, M3U playlist URL, JSON feed, or HTTP bridge endpoint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExtensionType.entries
                        .filter { it != ExtensionType.TORRENT_BRIDGE && it != ExtensionType.CLOUDSTREAM_REPO }
                        .forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                label = { Text(type.label, maxLines = 1) }
                            )
                        }
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Manifest / Playlist URL") },
                    placeholder = { Text("https://.../manifest.json") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extension_url_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = catalogName,
                    onValueChange = { catalogName = it },
                    label = { Text("Catalog Name (optional, e.g. Tamil)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        url.trim(),
                        selectedType,
                        name.trim().ifBlank { null },
                        catalogName.trim().ifBlank { null }
                    )
                },
                enabled = url.isNotBlank(),
                modifier = Modifier.testTag("extension_submit_button")
            ) {
                Text("Fetch & Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddonDetailDialog(
    extension: ExtensionEntity,
    typeLabel: String,
    onDismiss: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSync: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    val lastSyncedLabel = remember(extension.lastSyncedAt) {
        if (extension.lastSyncedAt <= 0L) {
            "Not synced yet"
        } else {
            val fmt = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
            fmt.format(java.util.Date(extension.lastSyncedAt))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(Icons.Filled.Extension, contentDescription = null, tint = StarlightCyan)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = extension.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (extension.isEnabled) "Enabled" else "Disabled",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (extension.isEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FormatBadge(text = typeLabel, contentColor = StellarViolet)
                    if (extension.catalogName.isNotBlank()) {
                        FormatBadge(text = extension.catalogName, contentColor = StarlightCyan)
                    }
                    if (extension.version.isNotBlank()) {
                        FormatBadge(text = "v${extension.version.removePrefix("v")}", contentColor = AmberGold)
                    }
                }
                if (extension.description.isNotBlank()) {
                    Text(
                        text = extension.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AddonDetailRow(label = "Status", value = extension.statusMessage.ifBlank { "Ready" }, valueColor = ShieldEmerald)
                AddonDetailRow(label = "Items Loaded", value = "${extension.itemCount}")
                AddonDetailRow(label = "Last Synced", value = lastSyncedLabel)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Endpoint URL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = extension.endpointUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(extension.endpointUrl))
                                copied = true
                            },
                            modifier = Modifier.tvIconFocusRing()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy URL",
                                tint = if (copied) ShieldEmerald else StarlightCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = extension.isEnabled,
                        onCheckedChange = onToggle
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onSync != null) {
                    Button(
                        onClick = onSync,
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(10.dp))
                            .testTag("addon_detail_sync")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.tvFocusable(shape = RoundedCornerShape(10.dp))
                ) {
                    Text("Close")
                }
            }
        },
        dismissButton = {
            if (onDelete != null) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .tvFocusable(shape = RoundedCornerShape(10.dp))
                        .testTag("addon_detail_delete")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    )
}

@Composable
private fun AddonDetailRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
