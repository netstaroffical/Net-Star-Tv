package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ContinueWatchingEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.FormatBadge
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.components.tvFocusable
import com.example.ui.state.NetStarUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StellarViolet

@Composable
fun HomeScreen(
    uiState: NetStarUiState,
    catalogItems: List<MediaItem>,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onPlayRequest: (PlayerLaunchRequest) -> Unit,
    onRemoveContinueWatching: (ContinueWatchingEntity) -> Unit,
    onClearContinueWatching: () -> Unit,
    onSyncAll: () -> Unit,
    onOpenQuickPlay: () -> Unit,
    onOpenWebBridge: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenVpn: () -> Unit,
    onGoToLiveTv: () -> Unit,
    onGoToKids: () -> Unit,
    onGoToExtensions: () -> Unit,
    onGoToSettings: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }

    val query = uiState.searchQuery.trim().lowercase()

    // Group live Stremio addon / custom items by catalogName
    val catalogGroups = remember(catalogItems, query) {
        val filtered = if (query.isEmpty()) catalogItems
        else catalogItems.filter {
            it.title.lowercase().contains(query) ||
                it.catalogName.lowercase().contains(query) ||
                it.providerName.lowercase().contains(query)
        }
        filtered.groupBy { it.catalogName.ifBlank { "Catalog" } }
    }

    val availableFilters = remember(catalogGroups) {
        listOf("All") + catalogGroups.keys.toList()
    }

    val visibleGroups = remember(catalogGroups, uiState.selectedHomeFilter) {
        if (uiState.selectedHomeFilter == "All" || !catalogGroups.containsKey(uiState.selectedHomeFilter)) {
            catalogGroups
        } else {
            mapOf(uiState.selectedHomeFilter to catalogGroups.getValue(uiState.selectedHomeFilter))
        }
    }

    val livePreviewChannels = remember(uiState.liveChannels, query) {
        val base = if (query.isEmpty()) uiState.liveChannels
        else uiState.liveChannels.filter {
            it.name.lowercase().contains(query) || it.catalogName.lowercase().contains(query)
        }
        base.take(16)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        // Branded Atmospheric Header (No hardcoded sample movies!)
        item(key = "home_header_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                                ObsidianBlack
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NetStarArtwork(
                            drawableRes = R.drawable.net_star_icon_1798489308689,
                            imageUrl = null,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "NET STAR",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "LIVE · ADDONS · BRIDGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (uiState.settings.adBlockEnabled) ShieldEmeraldContainer.copy(alpha = 0.9f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (uiState.settings.adBlockEnabled) ShieldEmerald.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .tvFocusable(shape = RoundedCornerShape(20.dp))
                                .clickable(onClick = onGoToSettings)
                                .testTag("home_adblock_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Ad-Blocker Shield",
                                    tint = if (uiState.settings.adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (uiState.settings.adBlockEnabled) "${uiState.settings.blockedCount}" else "OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.settings.adBlockEnabled) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenVpn,
                            modifier = Modifier.testTag("home_vpn_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VpnKey,
                                contentDescription = "Open VPN (Proton VPN or others)",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onSyncAll,
                            modifier = Modifier.testTag("home_sync_button")
                        ) {
                            if (uiState.isSyncingExtension) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Sync addons and Live TV playlists",
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = { searchExpanded = !searchExpanded },
                            modifier = Modifier.testTag("home_search_toggle")
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onOpenAccount,
                            modifier = Modifier.testTag("home_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = "Account",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Live sync progress strip
        if (uiState.isSyncingExtension) {
            item(key = "sync_strip") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                    Text(
                        text = "Fetching live Stremio addon catalogs & IPTV playlists...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Expandable Search Field
        item(key = "search_bar") {
            AnimatedVisibility(
                visible = searchExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search addon catalogs, channels, streams...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("home_search_input")
                )
            }
        }

        // Quick Action Utility Rail (TV D-pad focusable)
        item(key = "quick_actions") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickActionPill(
                        icon = Icons.Filled.VpnKey,
                        label = "One-Touch VPN",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onOpenVpn,
                        tag = "quick_action_vpn"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Link,
                        label = "Play URL / Magnet",
                        accent = StarlightCyan,
                        onClick = onOpenQuickPlay,
                        tag = "quick_action_stream"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Extension,
                        label = "Add Stremio Addon",
                        accent = StellarViolet,
                        onClick = onGoToExtensions,
                        tag = "quick_action_addons"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Language,
                        label = "Web Bridge",
                        accent = ShieldEmerald,
                        onClick = onOpenWebBridge,
                        tag = "quick_action_web_bridge"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.LiveTv,
                        label = "Live TV (${uiState.liveChannels.size})",
                        accent = AmberGold,
                        onClick = onGoToLiveTv,
                        tag = "quick_action_live_tv"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.ChildCare,
                        label = "Kids",
                        accent = AmberGold,
                        onClick = onGoToKids,
                        tag = "quick_action_kids"
                    )
                }
            }
        }

        // Continue Watching Rail with One-Touch Remove
        if (uiState.continueWatching.isNotEmpty() && query.isEmpty()) {
            item(key = "continue_watching_header") {
                SectionHeader(
                    title = stringResource(R.string.home_continue_watching),
                    subtitle = "Tap × on any card for one-touch remove",
                    actionLabel = "Clear All",
                    onActionClick = onClearContinueWatching,
                    modifier = Modifier.padding(top = 10.dp, bottom = 10.dp)
                )
            }
            item(key = "continue_watching_rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("continue_watching_list")
                ) {
                    items(uiState.continueWatching, key = { it.mediaId }) { entry ->
                        ContinueWatchingCard(
                            entry = entry,
                            onResume = {
                                val fmt = runCatching { StreamFormat.valueOf(entry.formatName) }.getOrDefault(StreamFormat.AUTO)
                                val type = runCatching { MediaType.valueOf(entry.mediaTypeName) }.getOrDefault(MediaType.MOVIE)
                                onPlayRequest(
                                    PlayerLaunchRequest(
                                        mediaId = entry.mediaId,
                                        title = entry.title,
                                        subtitle = entry.subtitle,
                                        streamUrl = entry.streamUrl,
                                        format = fmt,
                                        startPositionMs = entry.positionMs,
                                        artworkRes = entry.artworkRes,
                                        artworkUrl = entry.artworkUrl,
                                        mediaType = type
                                    )
                                )
                            },
                            onRemove = { onRemoveContinueWatching(entry) }
                        )
                    }
                }
            }
        }

        // Live TV Quick Preview Rail (Real fetched channels from Tamil, Malayalam, Kids, etc.)
        if (livePreviewChannels.isNotEmpty()) {
            item(key = "live_preview_header") {
                SectionHeader(
                    title = "Live TV Now",
                    subtitle = "Tamil, Malayalam, Kids & custom M3U playlists",
                    actionLabel = "See All",
                    onActionClick = onGoToLiveTv,
                    modifier = Modifier.padding(top = 18.dp, bottom = 10.dp)
                )
            }
            item(key = "live_preview_rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(livePreviewChannels, key = { "hl_${it.id}" }) { ch ->
                        HomeLiveChannelCard(
                            channel = ch,
                            onClick = {
                                onPlayRequest(
                                    PlayerLaunchRequest(
                                        mediaId = ch.id,
                                        title = ch.name,
                                        subtitle = "LIVE · ${ch.catalogName} (${ch.quality})",
                                        streamUrl = ch.streamUrl,
                                        format = StreamFormat.detect(ch.streamUrl),
                                        isLive = true,
                                        artworkRes = R.drawable.img_live_broadcast_1798489310968,
                                        artworkUrl = ch.logoUrl,
                                        mediaType = MediaType.LIVE_TV
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }

        // Dynamic Catalog Filter Chips (only when Stremio/custom catalogs exist)
        if (catalogGroups.isNotEmpty()) {
            item(key = "home_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableFilters) { filter ->
                        val selected = uiState.selectedHomeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            visibleGroups.forEach { (catalogName, items) ->
                item(key = "cat_header_$catalogName") {
                    SectionHeader(
                        title = catalogName,
                        subtitle = "${items.size} title${if (items.size == 1) "" else "s"} from enabled addons",
                        modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)
                    )
                }
                item(key = "cat_rail_$catalogName") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            MediaPosterCard(
                                item = item,
                                onClick = { onOpenDetail(item.id) }
                            )
                        }
                    }
                }
            }
        } else {
            // Clean prompt to connect Stremio addon catalogs (zero fake sample movies!)
            item(key = "no_addons_prompt") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 22.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                Icons.Filled.Extension,
                                contentDescription = null,
                                tint = StarlightCyan,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Connect Stremio Addons for Home Catalogs",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Net Star auto-fetches live catalogs from your enabled Stremio addon manifest URLs on every launch — no hardcoded sample movies.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onGoToExtensions,
                                modifier = Modifier.testTag("home_connect_addon_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Addon")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLiveChannelCard(
    channel: LiveChannelEntity,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .width(176.dp)
            .clip(RoundedCornerShape(14.dp))
            .tvFocusable(shape = RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LivePulseBadge()
                FormatBadge(text = channel.catalogName)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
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
                            Icons.Filled.LiveTv,
                            contentDescription = null,
                            tint = StarlightCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = channel.quality,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = StarlightCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .tvFocusable(shape = RoundedCornerShape(14.dp), focusedBorderColor = accent)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
