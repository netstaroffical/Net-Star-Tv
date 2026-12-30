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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.local.LiveChannelEntity
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.data.model.StreamHeaderUtils
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FormatBadge
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.AmberGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StellarViolet

@Composable
fun KidsScreen(
    kidsChannels: List<LiveChannelEntity>,
    kidsCatalogItems: List<MediaItem>,
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    onOpenAccount: () -> Unit,
    onPlayChannel: (PlayerLaunchRequest) -> Unit,
    onToggleFavorite: (LiveChannelEntity) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    restoreFocusItemId: String? = null,
    onRememberFocused: (itemId: String, rowKey: String) -> Unit = { _, _ -> },
    onFocusRestored: (itemId: String) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    val bgColor = MaterialTheme.colorScheme.background
    val restoreFocusRequester = remember { FocusRequester() }
    val kidsRowState = rememberLazyListState()

    LaunchedEffect(restoreFocusItemId, kidsChannels, kidsCatalogItems) {
        val targetId = restoreFocusItemId ?: return@LaunchedEffect
        val mediaIdx = kidsCatalogItems.indexOfFirst { it.id == targetId }
        val chIdx = kidsChannels.indexOfFirst { it.id == targetId }
        if (mediaIdx >= 0) {
            runCatching { kidsRowState.scrollToItem(mediaIdx) }
            delay(80L)
            runCatching { restoreFocusRequester.requestFocus() }
            onFocusRestored(targetId)
        } else if (chIdx >= 0) {
            delay(80L)
            runCatching { restoreFocusRequester.requestFocus() }
            onFocusRestored(targetId)
        } else if (kidsChannels.isNotEmpty() || kidsCatalogItems.isNotEmpty()) {
            onFocusRestored(targetId)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item(key = "kids_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                AmberGold.copy(alpha = 0.22f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                                bgColor
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmberGold.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ChildCare,
                                contentDescription = "Kids Zone",
                                tint = AmberGold,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Kids Zone",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${kidsChannels.size} live channels · Auto-reload enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRefresh, modifier = Modifier.tvIconFocusRing()) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = AmberGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reload Kids channels", tint = MaterialTheme.colorScheme.onBackground)
                            }
                        }
                        IconButton(onClick = onOpenAccount, modifier = Modifier.tvIconFocusRing()) {
                            Icon(Icons.Filled.AccountCircle, contentDescription = "Account", tint = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            }
        }

        if (isSyncing) {
            item(key = "kids_syncing") {
                LinearProgressIndicator(
                    color = AmberGold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }

        if (kidsCatalogItems.isNotEmpty()) {
            item(key = "kids_catalog_header") {
                SectionHeader(
                    title = "Kids Movies & Shows",
                    subtitle = "From your enabled Stremio addons",
                    modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)
                )
            }
            item(key = "kids_catalog_rail") {
                LazyRow(
                    state = kidsRowState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(kidsCatalogItems, key = { "kid_${it.id}" }) { item ->
                        MediaPosterCard(
                            item = item,
                            onClick = {
                                onRememberFocused(item.id, "kids_catalog")
                                onItemClick(item)
                            },
                            modifier = if (restoreFocusItemId == item.id) Modifier.focusRequester(restoreFocusRequester) else Modifier
                        )
                    }
                }
            }
        }

        if (kidsChannels.isEmpty()) {
            item(key = "kids_empty") {
                EmptyStatePanel(
                    icon = Icons.Filled.ChildCare,
                    title = if (isSyncing) "Loading Kids Live TV..." else "No Kids channels loaded yet",
                    subtitle = "Auto-fetching from iptv-org categories/kids.m3u. Tap Reload to try again.",
                    actionLabel = if (isSyncing) null else "Reload Now",
                    onAction = if (isSyncing) null else onRefresh
                )
            }
        } else {
            item(key = "kids_live_header") {
                SectionHeader(
                    title = "Kids Live TV (${kidsChannels.size})",
                    subtitle = "TV remote D-pad ready",
                    modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
                )
            }
            items(kidsChannels, key = { "kid_ch_${it.id}" }) { channel ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .then(if (restoreFocusItemId == channel.id) Modifier.focusRequester(restoreFocusRequester) else Modifier)
                                .tvFocusable(shape = RoundedCornerShape(12.dp), focusedBorderColor = AmberGold)
                                .clickable {
                                    onRememberFocused(channel.id, "kids_channels")
                                    onPlayChannel(
                                        PlayerLaunchRequest(
                                            mediaId = channel.id,
                                            title = channel.name,
                                            subtitle = "KIDS LIVE · ${channel.quality}",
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
                                }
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
                                    Icon(Icons.Filled.LiveTv, contentDescription = null, tint = AmberGold)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LivePulseBadge()
                                    FormatBadge(text = "Kids", contentColor = AmberGold)
                                    FormatBadge(text = channel.quality)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(AmberGold.copy(alpha = 0.2f))
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(
                            onClick = { onToggleFavorite(channel) },
                            modifier = Modifier.tvIconFocusRing(focusedBorderColor = LiveCrimson)
                        ) {
                            Icon(
                                imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (channel.isFavorite) "Remove ${channel.name} from favorites" else "Add ${channel.name} to favorites",
                                tint = if (channel.isFavorite) LiveCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
