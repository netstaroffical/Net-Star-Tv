package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LiveChannelEntity
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay

/**
 * Translucent left-side Live TV Quick Channel List overlay for in-player channel switching,
 * instant Favorite toggling, and Delete (with lightweight Undo) while keeping video playing.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LiveChannelSidebarOverlay(
    visible: Boolean,
    channels: List<LiveChannelEntity>,
    currentChannelId: String,
    recentlyDeleted: LiveChannelEntity?,
    onSelectChannel: (LiveChannelEntity) -> Unit,
    onToggleFavorite: (LiveChannelEntity) -> Unit,
    onDeleteChannel: (LiveChannelEntity) -> Unit,
    onUndoDelete: (LiveChannelEntity) -> Unit,
    onUserInteraction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val channelRowRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val closeButtonRequester = remember { FocusRequester() }
    val undoButtonRequester = remember { FocusRequester() }

    LaunchedEffect(visible, channels.isEmpty()) {
        if (visible && channels.isNotEmpty()) {
            val activeIdx = channels.indexOfFirst { it.id == currentChannelId }.coerceAtLeast(0)
            listState.scrollToItem(activeIdx)
            delay(80L)
            val targetId = channels.getOrNull(activeIdx)?.id
            val targetRequester = targetId?.let { channelRowRequesters[it] }
            if (targetRequester != null) {
                runCatching { targetRequester.requestFocus() }
            } else {
                runCatching { closeButtonRequester.requestFocus() }
            }
        } else if (visible) {
            delay(60L)
            runCatching { closeButtonRequester.requestFocus() }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally(initialOffsetX = { -it }),
        exit = fadeOut() + slideOutHorizontally(targetOffsetX = { -it }),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle dim scrim on right half so tapping outside closes the sidebar
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to ObsidianBlack.copy(alpha = 0.72f),
                            0.45f to ObsidianBlack.copy(alpha = 0.28f),
                            1.0f to Color.Transparent
                        )
                    )
                    .clickable(onClick = onDismiss)
            )

            Surface(
                color = ObsidianBlack.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
                shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 380.dp)
                    .focusGroup()
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            onUserInteraction()
                        }
                        false
                    }
                    .testTag("live_sidebar_overlay")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LivePulseBadge()
                                Text(
                                    text = "Channels (${channels.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "OK: Play · Right: Fav/Delete · Back: Close",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .focusRequester(closeButtonRequester)
                                .focusProperties {
                                    left = FocusRequester.Cancel
                                    right = FocusRequester.Cancel
                                    up = FocusRequester.Cancel
                                }
                                .tvIconFocusRing(focusedBorderColor = MaterialTheme.colorScheme.primary)
                                .testTag("live_sidebar_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close channel list",
                                tint = Color.White
                            )
                        }
                    }

                    // Undo Delete banner
                    AnimatedVisibility(visible = recentlyDeleted != null) {
                        recentlyDeleted?.let { deleted ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .testTag("live_sidebar_undo_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Removed ${deleted.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            onUserInteraction()
                                            onUndoDelete(deleted)
                                        },
                                        modifier = Modifier
                                            .focusRequester(undoButtonRequester)
                                            .tvFocusable(shape = RoundedCornerShape(8.dp))
                                            .testTag("live_sidebar_undo_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.Undo,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Undo", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (channels.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Text(
                                text = "No Live TV channels available",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("live_sidebar_list")
                        ) {
                            itemsIndexed(channels, key = { _, ch -> ch.id }) { _, channel ->
                                val itemRequester = remember(channel.id) {
                                    channelRowRequesters.getOrPut(channel.id) { FocusRequester() }
                                }
                                LiveSidebarChannelRow(
                                    channel = channel,
                                    isCurrent = channel.id == currentChannelId,
                                    channelItemRequester = itemRequester,
                                    onSelect = {
                                        onUserInteraction()
                                        onSelectChannel(channel)
                                    },
                                    onToggleFavorite = {
                                        onUserInteraction()
                                        onToggleFavorite(channel)
                                    },
                                    onDelete = {
                                        onUserInteraction()
                                        onDeleteChannel(channel)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun LiveSidebarChannelRow(
    channel: LiveChannelEntity,
    isCurrent: Boolean,
    channelItemRequester: FocusRequester,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val favRequester = remember(channel.id) { FocusRequester() }
    val deleteRequester = remember(channel.id) { FocusRequester() }
    var rowFocused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
            rowFocused -> Color.White.copy(alpha = 0.12f)
            else -> Color.White.copy(alpha = 0.06f)
        },
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            else Color.White.copy(alpha = 0.12f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { rowFocused = it.hasFocus }
            .testTag("sidebar_channel_row_${channel.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Focus element 1: Channel Logo + Name
            var itemFocused by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(channelItemRequester)
                    .focusProperties {
                        left = FocusRequester.Cancel
                        right = favRequester
                    }
                    .graphicsLayer {
                        val s = if (itemFocused) 1.02f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = if (itemFocused) 2.5.dp else 0.dp,
                        color = if (itemFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .background(
                        color = if (itemFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .onFocusChanged { itemFocused = it.isFocused }
                    .clickable(onClick = onSelect)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("sidebar_channel_item_${channel.id}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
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
                            imageVector = Icons.Filled.LiveTv,
                            contentDescription = null,
                            tint = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Currently playing",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Playing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = channel.catalogName.ifBlank { channel.category },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Focus element 2: Favorite Icon (48dp touch target)
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .focusRequester(favRequester)
                    .focusProperties {
                        left = channelItemRequester
                        right = deleteRequester
                    }
                    .tvIconFocusRing(focusedBorderColor = LiveCrimson, focusedScale = 1.15f)
                    .testTag("sidebar_channel_fav_${channel.id}")
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (channel.isFavorite) "Remove ${channel.name} from favorites" else "Add ${channel.name} to favorites",
                    tint = if (channel.isFavorite) LiveCrimson else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Focus element 3: Delete Icon (48dp touch target)
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .focusRequester(deleteRequester)
                    .focusProperties {
                        left = favRequester
                        right = FocusRequester.Cancel
                    }
                    .tvIconFocusRing(focusedBorderColor = MaterialTheme.colorScheme.error, focusedScale = 1.15f)
                    .testTag("sidebar_channel_del_${channel.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete ${channel.name}",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
