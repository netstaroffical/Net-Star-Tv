package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.local.LiveChannelEntity
import com.example.data.model.MediaType
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.data.model.StreamHeaderUtils
import com.example.data.network.M3uParser
import com.example.data.seed.SeedCatalog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FormatBadge
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StarlightCyan

@Composable
fun LiveTvScreen(
    channels: List<LiveChannelEntity>,
    isSyncing: Boolean,
    searchQuery: String,
    selectedCategory: String,
    onSearchQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onRefreshPlaylists: () -> Unit,
    onPlayChannel: (PlayerLaunchRequest) -> Unit,
    onToggleFavorite: (LiveChannelEntity) -> Unit,
    onDeleteChannel: (LiveChannelEntity) -> Unit,
    onImportM3uUrl: (url: String, name: String, catalogName: String) -> Unit,
    onImportM3uRaw: (rawText: String, name: String, catalogName: String) -> Unit,
    onFocusSidebar: () -> Unit = {},
    restoreFocusChannelId: String? = null,
    onRememberFocusedChannel: (channelId: String, category: String) -> Unit = { _, _ -> },
    onFocusRestored: (channelId: String) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(searchQuery.isNotBlank()) }
    val searchFocusRequester = remember { FocusRequester() }
    val restoreFocusRequester = remember { FocusRequester() }

    val visibleChannels = remember(channels) {
        channels.filterNot { ch ->
            val isBridge = ch.country.equals("BRIDGE", ignoreCase = true) ||
                ch.sourcePlaylist.contains("·") ||
                ch.sourcePlaylist.contains("bridge", ignoreCase = true) ||
                ch.streamUrl.startsWith("netstar-stream://") ||
                ch.catalogName.equals("Bridge", ignoreCase = true) ||
                M3uParser.isJioTvPlusLabel(ch.sourcePlaylist) ||
                M3uParser.isJioTvPlusLabel(ch.catalogName)
            !isBridge && M3uParser.isReligiousChannel(ch.name, ch.category, ch.streamUrl)
        }
    }

    val channelBuckets = remember(visibleChannels) {
        visibleChannels.associate { ch ->
            val isBridgeChannel = ch.country.equals("BRIDGE", ignoreCase = true) ||
                ch.sourcePlaylist.contains("·") ||
                ch.sourcePlaylist.contains("bridge", ignoreCase = true) ||
                ch.streamUrl.startsWith("netstar-stream://") ||
                ch.catalogName.equals("Bridge", ignoreCase = true) ||
                M3uParser.isJioTvPlusLabel(ch.sourcePlaylist) ||
                M3uParser.isJioTvPlusLabel(ch.catalogName)
            val bucket = if (isBridgeChannel) {
                val srcCatalog = ch.sourcePlaylist.substringAfter("·", missingDelimiterValue = "").trim().ifBlank { null }
                val srcAddon = ch.sourcePlaylist.substringBefore("·").trim().ifBlank { null }
                M3uParser.resolveBridgeCatalog(
                    rawGroup = ch.category,
                    sourceCatalogName = srcCatalog ?: ch.catalogName,
                    addonOrPlaylistName = srcAddon
                )
            } else {
                val playlistLower = ch.sourcePlaylist.lowercase()
                when {
                    playlistLower.contains("tamil") -> "Tamil"
                    playlistLower.contains("malayalam") -> "Malayalam"
                    else -> {
                        val cleanCat = M3uParser.cleanLabelOrNull(ch.catalogName)
                        if (cleanCat != null && !cleanCat.equals("Others", ignoreCase = true)) {
                            cleanCat
                        } else {
                            val srcCatalog = ch.sourcePlaylist.substringAfter("·", missingDelimiterValue = "").trim().ifBlank { null }
                            val srcAddon = ch.sourcePlaylist.substringBefore("·").trim().ifBlank { null }
                            M3uParser.resolveChannelCatalog(
                                rawGroup = ch.category,
                                sourceCatalogName = srcCatalog,
                                addonOrPlaylistName = srcAddon
                            )
                        }
                    }
                }
            }
            ch.id to bucket
        }
    }

    val categories = remember(visibleChannels, channelBuckets) {
        val coreM3u = buildList {
            add("Tamil")
            add("Malayalam")
            if (channelBuckets.values.any { it.equals("Kids", ignoreCase = true) }) {
                add("Kids")
            }
            add("Bridge")
        }
        val otherBuckets = channelBuckets.values
            .filter { it.isNotBlank() && it !in coreM3u && !it.equals("Others", ignoreCase = true) }
            .distinct()
            .sorted()
        val hasOthers = channelBuckets.values.any { it.equals("Others", ignoreCase = true) }
        buildList {
            add("All")
            add("Favorites")
            addAll(coreM3u)
            addAll(otherBuckets)
            if (hasOthers) add("Others")
        }
    }

    val filteredChannels = remember(visibleChannels, channelBuckets, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        visibleChannels.filter { ch ->
            val bucket = channelBuckets[ch.id] ?: ch.catalogName
            val matchCat = when (selectedCategory) {
                "All" -> true
                "Favorites" -> ch.isFavorite
                else -> bucket.equals(selectedCategory, ignoreCase = true)
            }
            val matchQuery = q.isEmpty() ||
                ch.name.lowercase().contains(q) ||
                ch.category.lowercase().contains(q) ||
                bucket.lowercase().contains(q) ||
                ch.sourcePlaylist.lowercase().contains(q)
            matchCat && matchQuery
        }
    }

    LaunchedEffect(restoreFocusChannelId, filteredChannels) {
        val targetId = restoreFocusChannelId ?: return@LaunchedEffect
        val idx = filteredChannels.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            val headerOffset = 2 + (if (isSyncing) 1 else 0) + (if (searchExpanded) 1 else 0)
            runCatching { listState.scrollToItem(headerOffset + idx) }
            delay(80L)
            runCatching { restoreFocusRequester.requestFocus() }
            onFocusRestored(targetId)
        } else if (filteredChannels.isNotEmpty()) {
            onFocusRestored(targetId)
        }
    }

    if (showImportDialog) {
        ImportM3uDialog(
            onDismiss = { showImportDialog = false },
            onImportUrl = { url, name, catalogName ->
                onImportM3uUrl(url, name, catalogName)
                showImportDialog = false
            },
            onImportRaw = { raw, name, catalogName ->
                onImportM3uRaw(raw, name, catalogName)
                showImportDialog = false
            }
        )
    }

    val bgColor = MaterialTheme.colorScheme.background
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item(key = "live_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                NetStarArtwork(
                    drawableRes = R.drawable.img_live_broadcast_1798489310968,
                    imageUrl = null,
                    contentDescription = "Live TV Broadcast",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to ObsidianBlack.copy(alpha = 0.55f),
                                1.0f to bgColor
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LivePulseBadge()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (searchExpanded) {
                                        searchExpanded = false
                                        if (searchQuery.isNotEmpty()) onSearchQueryChange("")
                                    } else {
                                        searchExpanded = true
                                    }
                                },
                                modifier = Modifier
                                    .tvIconFocusRing()
                                    .testTag("live_search_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                    contentDescription = if (searchExpanded) "Close search" else "Search Live TV",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = onRefreshPlaylists,
                                modifier = Modifier
                                    .tvIconFocusRing()
                                    .testTag("live_refresh_button")
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = StarlightCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = "Refresh M3U playlists",
                                        tint = Color.White
                                    )
                                }
                            }
                            Button(
                                onClick = { showImportDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("import_m3u_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Import M3U")
                            }
                        }
                    }
                    Column {
                        Text(
                            text = "Live TV & IPTV",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Text(
                            text = "${visibleChannels.size} channels · Tamil, Malayalam & Bridge Live TV",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isSyncing) {
            item(key = "live_syncing") {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }

        if (searchExpanded) {
            item(key = "live_search") {
                LaunchedEffect(Unit) {
                    runCatching { searchFocusRequester.requestFocus() }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search Tamil, Malayalam, or Bridge Live TV...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (searchQuery.isNotEmpty()) {
                                    onSearchQueryChange("")
                                } else {
                                    searchExpanded = false
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = if (searchQuery.isNotEmpty()) "Clear search" else "Close search")
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .focusRequester(searchFocusRequester)
                        .testTag("live_search_input")
                )
            }
        }

        item(key = "live_categories") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    count = categories.size,
                    key = { idx -> "live_cat_${categories[idx]}" }
                ) { idx ->
                    val category = categories[idx]
                    val count = when (category) {
                        "All" -> visibleChannels.size
                        "Favorites" -> visibleChannels.count { it.isFavorite }
                        else -> channelBuckets.values.count { it.equals(category, ignoreCase = true) }
                    }
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onCategoryChange(category) },
                        label = { Text("$category ($count)") },
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(8.dp))
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown &&
                                    ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                                ) {
                                    if (ev.nativeKeyEvent.repeatCount >= 1 || idx == 0) {
                                        onFocusSidebar()
                                        true
                                    } else false
                                } else false
                            }
                            .testTag("live_cat_$category")
                    )
                }
            }
        }

        if (filteredChannels.isEmpty()) {
            item(key = "live_empty") {
                EmptyStatePanel(
                    icon = Icons.Filled.LiveTv,
                    title = when {
                        isSyncing -> "Loading Live TV playlists..."
                        selectedCategory == "Bridge" -> "Bridge catalog is empty"
                        else -> "No channels in $selectedCategory"
                    },
                    subtitle = when {
                        isSyncing -> "Fetching Tamil & Malayalam M3U channels from iptv-org."
                        selectedCategory == "Bridge" -> "JioTV+ stays in its own catalogs. Other Live TV added to the Bridge will appear here."
                        else -> "Tap Refresh to sync default playlists or import your own M3U/M3U8 URL."
                    },
                    actionLabel = if (isSyncing) null else "Refresh Playlists",
                    onAction = if (isSyncing) null else onRefreshPlaylists
                )
            }
        } else {
            items(filteredChannels, key = { it.id }) { channel ->
                val bucketLabel = channelBuckets[channel.id] ?: channel.catalogName
                LiveChannelRow(
                    channel = channel,
                    bucketLabel = bucketLabel,
                    playFocusRequester = if (channel.id == restoreFocusChannelId) restoreFocusRequester else null,
                    onPlay = {
                        onRememberFocusedChannel(channel.id, selectedCategory)
                        onPlayChannel(
                            PlayerLaunchRequest(
                                mediaId = channel.id,
                                title = channel.name,
                                subtitle = "LIVE · $bucketLabel (${channel.quality})",
                                streamUrl = channel.streamUrl,
                                format = StreamFormat.detect(channel.streamUrl),
                                isLive = true,
                                artworkRes = R.drawable.img_live_broadcast_1798489310968,
                                artworkUrl = channel.logoUrl,
                                mediaType = MediaType.LIVE_TV,
                                headers = StreamHeaderUtils.decodeHeaders(channel.headersJson),
                                drmLicenseType = channel.drmLicenseType,
                                drmLicenseKey = channel.drmLicenseKey
                            )
                        )
                    },
                    onToggleFavorite = { onToggleFavorite(channel) },
                    onDelete = { onDeleteChannel(channel) },
                    onFocusSidebar = onFocusSidebar,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveChannelRow(
    channel: LiveChannelEntity,
    bucketLabel: String,
    playFocusRequester: FocusRequester? = null,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?,
    onFocusSidebar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .testTag("live_channel_${channel.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Separately focusable main play area so Favorite & Delete icons get independent D-Pad focus!
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (playFocusRequester != null) Modifier.focusRequester(playFocusRequester) else Modifier)
                    .tvFocusable(shape = RoundedCornerShape(12.dp))
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                        ) {
                            onFocusSidebar()
                            true
                        } else false
                    }
                    .clickable(onClick = onPlay)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    if (!channel.logoUrl.isNullOrBlank()) {
                        NetStarArtwork(
                            drawableRes = R.drawable.img_live_broadcast_1798489310968,
                            imageUrl = channel.logoUrl,
                            contentDescription = channel.name,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.LiveTv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LivePulseBadge()
                        FormatBadge(text = bucketLabel)
                        FormatBadge(text = channel.quality)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Play ${channel.name}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .tvIconFocusRing(focusedBorderColor = LiveCrimson)
                    .testTag("live_favorite_${channel.id}")
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (channel.isFavorite) "Remove ${channel.name} from favorites" else "Add ${channel.name} to favorites",
                    tint = if (channel.isFavorite) LiveCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .tvIconFocusRing(focusedBorderColor = MaterialTheme.colorScheme.error)
                        .testTag("live_delete_${channel.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete ${channel.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportM3uDialog(
    onDismiss: () -> Unit,
    onImportUrl: (url: String, name: String, catalogName: String) -> Unit,
    onImportRaw: (raw: String, name: String, catalogName: String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var catalogName by remember { mutableStateOf("Others") }
    var url by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import IPTV / M3U Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TabRow(selectedTabIndex = tabIndex) {
                    Tab(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        text = { Text("From URL") }
                    )
                    Tab(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        text = { Text("Paste M3U") }
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = catalogName,
                    onValueChange = { catalogName = it },
                    label = { Text("Catalog Name (e.g. Tamil, Sports, Others)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (tabIndex == 0) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("M3U / M3U8 URL") },
                        placeholder = { Text("https://iptv-org.github.io/iptv/languages/tam.m3u") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("#EXTM3U Content") },
                        placeholder = { Text("#EXTM3U\n#EXTINF:-1,My Channel\nhttps://.../live.m3u8") },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (tabIndex == 0) onImportUrl(url.trim(), name.trim(), catalogName.trim())
                    else onImportRaw(rawText, name.trim(), catalogName.trim())
                },
                enabled = if (tabIndex == 0) url.isNotBlank() else rawText.isNotBlank()
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
