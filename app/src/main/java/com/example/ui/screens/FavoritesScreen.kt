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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StarlightCyan

@Composable
fun FavoritesScreen(
    favoriteChannels: List<LiveChannelEntity>,
    favoriteCatalogItems: List<MediaItem>,
    onPlayChannel: (PlayerLaunchRequest) -> Unit,
    onToggleChannelFavorite: (LiveChannelEntity) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onOpenSettings: () -> Unit,
    onGoToLiveTv: () -> Unit,
    restoreFocusItemId: String? = null,
    onRememberFocused: (itemId: String, rowKey: String) -> Unit = { _, _ -> },
    onFocusRestored: (itemId: String) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    val isEmpty = remember(favoriteChannels, favoriteCatalogItems) {
        favoriteChannels.isEmpty() && favoriteCatalogItems.isEmpty()
    }
    val restoreFocusRequester = remember { FocusRequester() }
    val mediaRowState = rememberLazyListState()

    LaunchedEffect(restoreFocusItemId, favoriteChannels, favoriteCatalogItems) {
        val targetId = restoreFocusItemId ?: return@LaunchedEffect
        val mediaIdx = favoriteCatalogItems.indexOfFirst { it.id == targetId }
        val chIdx = favoriteChannels.indexOfFirst { it.id == targetId }
        if (mediaIdx >= 0) {
            runCatching { listState.scrollToItem(1) }
            runCatching { mediaRowState.scrollToItem(mediaIdx) }
            delay(80L)
            runCatching { restoreFocusRequester.requestFocus() }
            onFocusRestored(targetId)
        } else if (chIdx >= 0) {
            val offset = (if (favoriteCatalogItems.isNotEmpty()) 2 else 0) + 2
            runCatching { listState.scrollToItem(offset + chIdx) }
            delay(80L)
            runCatching { restoreFocusRequester.requestFocus() }
            onFocusRestored(targetId)
        } else if (!isEmpty) {
            onFocusRestored(targetId)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item(key = "fav_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Favorites",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${favoriteChannels.size} channels · ${favoriteCatalogItems.size} catalog items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .tvIconFocusRing()
                        .testTag("favorites_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        if (isEmpty) {
            item(key = "fav_empty") {
                EmptyStatePanel(
                    icon = Icons.Filled.Favorite,
                    title = "No favorites yet",
                    subtitle = "Tap the heart on any Live TV channel or bookmark any Stremio addon item to keep it one click away.",
                    actionLabel = "Browse Live TV",
                    onAction = onGoToLiveTv
                )
            }
        } else {
            if (favoriteCatalogItems.isNotEmpty()) {
                item(key = "fav_media_header") {
                    SectionHeader(
                        title = "Saved Movies & Series",
                        subtitle = "From your Stremio addons & custom streams",
                        modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
                    )
                }
                item(key = "fav_media_rail") {
                    LazyRow(
                        state = mediaRowState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(favoriteCatalogItems, key = { "fav_${it.id}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                onClick = {
                                    onRememberFocused(item.id, "fav_media")
                                    onItemClick(item)
                                },
                                modifier = if (restoreFocusItemId == item.id) Modifier.focusRequester(restoreFocusRequester) else Modifier
                            )
                        }
                    }
                }
            }

            if (favoriteChannels.isNotEmpty()) {
                item(key = "fav_channels_header") {
                    SectionHeader(
                        title = "Favorite Live TV (${favoriteChannels.size})",
                        subtitle = "Instant launch on phone, Google TV & Fire TV",
                        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
                    )
                }
                items(favoriteChannels, key = { "fav_ch_${it.id}" }) { channel ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                                    .tvFocusable(shape = RoundedCornerShape(12.dp))
                                    .clickable {
                                        onRememberFocused(channel.id, "fav_channels")
                                        onPlayChannel(
                                            PlayerLaunchRequest(
                                                mediaId = channel.id,
                                                title = channel.name,
                                                subtitle = "LIVE · ${channel.catalogName} (${channel.quality})",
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
                                        Icon(
                                            Icons.Filled.LiveTv,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LivePulseBadge()
                                        FormatBadge(text = channel.catalogName)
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
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onToggleChannelFavorite(channel) },
                                modifier = Modifier.tvIconFocusRing(focusedBorderColor = LiveCrimson)
                            ) {
                                Icon(
                                    Icons.Filled.Favorite,
                                    contentDescription = "Remove ${channel.name} from favorites",
                                    tint = LiveCrimson
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
