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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LiveChannelEntity
import com.example.data.model.ExtensionType
import com.example.data.model.MediaType
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FormatBadge
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.NetStarArtwork
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StarlightCyan

@Composable
fun LiveTvScreen(
    channels: List<LiveChannelEntity>,
    onPlayChannel: (PlayerLaunchRequest) -> Unit,
    onToggleFavorite: (LiveChannelEntity) -> Unit,
    onDeleteChannel: (LiveChannelEntity) -> Unit,
    onImportM3uUrl: (url: String, name: String) -> Unit,
    onImportM3uRaw: (rawText: String, name: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showImportDialog by remember { mutableStateOf(false) }

    val categories = remember(channels) {
        val unique = channels.map { it.category }.distinct().sorted()
        listOf("All", "Favorites") + unique
    }

    val filteredChannels = remember(channels, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        channels.filter { ch ->
            val matchCat = when (selectedCategory) {
                "All" -> true
                "Favorites" -> ch.isFavorite
                else -> ch.category.equals(selectedCategory, ignoreCase = true)
            }
            val matchQuery = q.isEmpty() ||
                ch.name.lowercase().contains(q) ||
                ch.category.lowercase().contains(q) ||
                ch.sourcePlaylist.lowercase().contains(q)
            matchCat && matchQuery
        }
    }

    if (showImportDialog) {
        ImportM3uDialog(
            onDismiss = { showImportDialog = false },
            onImportUrl = { url, name ->
                onImportM3uUrl(url, name)
                showImportDialog = false
            },
            onImportRaw = { raw, name ->
                onImportM3uRaw(raw, name)
                showImportDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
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
                                1.0f to ObsidianBlack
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
                    Column {
                        Text(
                            text = "Live TV & IPTV",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Text(
                            text = "${channels.size} active channels · HLS, DASH & RTSP ready",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "live_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search live channels or playlists...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("live_search_input")
            )
        }

        item(key = "live_categories") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) }
                    )
                }
            }
        }

        if (filteredChannels.isEmpty()) {
            item(key = "live_empty") {
                EmptyStatePanel(
                    icon = Icons.Filled.LiveTv,
                    title = "No matching channels",
                    subtitle = "Import an M3U/M3U8 playlist URL or clear your filter to see all live streams.",
                    actionLabel = "Import M3U",
                    onAction = { showImportDialog = true }
                )
            }
        } else {
            items(filteredChannels, key = { it.id }) { channel ->
                LiveChannelRow(
                    channel = channel,
                    onPlay = {
                        onPlayChannel(
                            PlayerLaunchRequest(
                                mediaId = channel.id,
                                title = channel.name,
                                subtitle = "LIVE · ${channel.category} (${channel.quality})",
                                streamUrl = channel.streamUrl,
                                format = StreamFormat.detect(channel.streamUrl),
                                isLive = true,
                                artworkRes = R.drawable.img_live_broadcast_1798489310968,
                                artworkUrl = channel.logoUrl,
                                mediaType = MediaType.LIVE_TV
                            )
                        )
                    },
                    onToggleFavorite = { onToggleFavorite(channel) },
                    onDelete = if (channel.sourcePlaylist != "Built-in") {
                        { onDeleteChannel(channel) }
                    } else null,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveChannelRow(
    channel: LiveChannelEntity,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .testTag("live_channel_${channel.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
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
                        tint = StarlightCyan,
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
                    FormatBadge(text = channel.quality)
                    Text(
                        text = channel.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite ${channel.name}",
                    tint = if (channel.isFavorite) LiveCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete ${channel.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(StarlightCyan.copy(alpha = 0.16f))
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = StarlightCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ImportM3uDialog(
    onDismiss: () -> Unit,
    onImportUrl: (url: String, name: String) -> Unit,
    onImportRaw: (raw: String, name: String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import IPTV / M3U Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                if (tabIndex == 0) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("M3U / M3U8 URL") },
                        placeholder = { Text("https://example.com/playlist.m3u") },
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
                    if (tabIndex == 0) onImportUrl(url.trim(), name.trim())
                    else onImportRaw(rawText, name.trim())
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
