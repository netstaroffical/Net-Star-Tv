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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamFormat
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.FormatBadge
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.SectionHeader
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
    heroMedia: MediaItem,
    movies: List<MediaItem>,
    webSeries: List<MediaItem>,
    customItems: List<MediaItem>,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onPlayRequest: (PlayerLaunchRequest) -> Unit,
    onRemoveContinueWatching: (ContinueWatchingEntity) -> Unit,
    onClearContinueWatching: () -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onOpenQuickPlay: () -> Unit,
    onOpenWebBridge: () -> Unit,
    onGoToLiveTv: () -> Unit,
    onGoToSettings: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }

    val query = uiState.searchQuery.trim().lowercase()
    val filteredMovies = remember(movies, query) {
        if (query.isEmpty()) movies
        else movies.filter { it.title.lowercase().contains(query) || it.genres.any { g -> g.lowercase().contains(query) } }
    }
    val filteredSeries = remember(webSeries, query) {
        if (query.isEmpty()) webSeries
        else webSeries.filter { it.title.lowercase().contains(query) || it.genres.any { g -> g.lowercase().contains(query) } }
    }
    val filteredCustom = remember(customItems, query) {
        if (query.isEmpty()) customItems
        else customItems.filter { it.title.lowercase().contains(query) || it.providerName.lowercase().contains(query) }
    }
    val watchlistItems = remember(movies, webSeries, customItems, uiState.watchlistIds) {
        (movies + webSeries + customItems).distinctBy { it.id }.filter { uiState.watchlistIds.contains(it.id) }
    }

    val isHeroSaved = uiState.watchlistIds.contains(heroMedia.id)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        // Hero Showcase with overlaid Top Header
        item(key = "hero_section") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 17.5f)
            ) {
                NetStarArtwork(
                    drawableRes = heroMedia.backdropRes,
                    imageUrl = heroMedia.backdropUrl,
                    contentDescription = heroMedia.title,
                    modifier = Modifier.fillMaxSize()
                )
                // Atmospheric multi-stop cinema vignette
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to ObsidianBlack.copy(alpha = 0.78f),
                                0.25f to ObsidianBlack.copy(alpha = 0.22f),
                                0.55f to ObsidianBlack.copy(alpha = 0.48f),
                                0.85f to ObsidianBlack.copy(alpha = 0.92f),
                                1.0f to ObsidianBlack
                            )
                        )
                )

                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NetStarArtwork(
                            drawableRes = R.drawable.net_star_icon_1798489308689,
                            imageUrl = null,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "NET STAR",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                            Text(
                                text = "STREAM · LIVE · BRIDGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = StarlightCyan
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (uiState.settings.adBlockEnabled) ShieldEmeraldContainer.copy(alpha = 0.9f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.settings.adBlockEnabled) ShieldEmerald.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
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
                            onClick = { searchExpanded = !searchExpanded },
                            modifier = Modifier.testTag("home_search_toggle")
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                tint = Color.White
                            )
                        }
                    }
                }

                // Hero Content Overlay at Bottom
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FormatBadge(text = heroMedia.qualityBadge)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianBlack.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = AmberGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = heroMedia.rating,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold
                                )
                            }
                        }
                        Text(
                            text = heroMedia.durationLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = heroMedia.title,
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = heroMedia.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val src = heroMedia.sources.firstOrNull()
                                if (src != null) {
                                    onPlayRequest(
                                        PlayerLaunchRequest(
                                            mediaId = heroMedia.id,
                                            title = heroMedia.title,
                                            subtitle = src.label,
                                            streamUrl = src.url,
                                            format = src.format,
                                            artworkRes = heroMedia.backdropRes,
                                            mediaType = heroMedia.type
                                        )
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StarlightCyan,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("hero_play_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play Now", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { onOpenDetail(heroMedia.id) },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ObsidianBlack.copy(alpha = 0.45f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hero_details_button")
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Details", style = MaterialTheme.typography.labelLarge)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianBlack.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                        ) {
                            IconButton(
                                onClick = { onToggleWatchlist(heroMedia.id) },
                                modifier = Modifier.testTag("hero_watchlist_button")
                            ) {
                                Icon(
                                    imageVector = if (isHeroSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = stringResource(R.string.cd_favorite),
                                    tint = if (isHeroSaved) StarlightCyan else Color.White
                                )
                            }
                        }
                    }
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
                    placeholder = { Text("Search movies, web episodes, extensions...") },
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
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("home_search_input")
                )
            }
        }

        // Quick Action Utility Rail
        item(key = "quick_actions") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        icon = Icons.Filled.Language,
                        label = "Web Bridge",
                        accent = StellarViolet,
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
                        icon = Icons.Filled.Shield,
                        label = if (uiState.settings.adBlockEnabled) "Shield Active" else "Shield Off",
                        accent = ShieldEmerald,
                        onClick = onGoToSettings,
                        tag = "quick_action_shield"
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
                    modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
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

        // Category Filter Chips
        item(key = "home_filters") {
            val filters = listOf("All", "Movies", "Web Series", "Custom")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filters) { filter ->
                    val selected = uiState.selectedHomeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("filter_chip_$filter")
                    )
                }
            }
        }

        // Movies Section
        if ((uiState.selectedHomeFilter == "All" || uiState.selectedHomeFilter == "Movies") && filteredMovies.isNotEmpty()) {
            item(key = "movies_header") {
                SectionHeader(
                    title = stringResource(R.string.home_featured_movies),
                    subtitle = "Open-license cinema · HLS, DASH & Direct MP4",
                    modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
                )
            }
            item(key = "movies_rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredMovies, key = { it.id }) { movie ->
                        MediaPosterCard(
                            item = movie,
                            onClick = { onOpenDetail(movie.id) }
                        )
                    }
                }
            }
        }

        // Web Episodes Section
        if ((uiState.selectedHomeFilter == "All" || uiState.selectedHomeFilter == "Web Series") && filteredSeries.isNotEmpty()) {
            item(key = "series_header") {
                SectionHeader(
                    title = stringResource(R.string.home_web_series),
                    subtitle = "Multi-episode playback & format lab",
                    modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
                )
            }
            item(key = "series_rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredSeries, key = { it.id }) { series ->
                        MediaPosterCard(
                            item = series,
                            onClick = { onOpenDetail(series.id) }
                        )
                    }
                }
            }
        }

        // Custom Streams / Extension Items
        if ((uiState.selectedHomeFilter == "All" || uiState.selectedHomeFilter == "Custom") && filteredCustom.isNotEmpty()) {
            item(key = "custom_header") {
                SectionHeader(
                    title = "Extension & Custom Streams",
                    subtitle = "Added from URL, Magnet, Web Bridge, or addons",
                    actionLabel = "Add",
                    onActionClick = onOpenQuickPlay,
                    modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
                )
            }
            item(key = "custom_rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredCustom, key = { it.id }) { item ->
                        MediaPosterCard(
                            item = item,
                            onClick = { onOpenDetail(item.id) }
                        )
                    }
                }
            }
        } else if (uiState.selectedHomeFilter == "Custom") {
            item(key = "custom_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = StarlightCyan,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "No custom streams yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Paste any video URL, magnet link, or browse with the Web Bridge.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onOpenQuickPlay) {
                            Text("Play URL / Magnet")
                        }
                    }
                }
            }
        }

        // My Watchlist
        if (watchlistItems.isNotEmpty() && query.isEmpty()) {
            item(key = "watchlist_header") {
                SectionHeader(
                    title = stringResource(R.string.home_my_list),
                    subtitle = "${watchlistItems.size} saved title${if (watchlistItems.size == 1) "" else "s"}",
                    modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)
                )
            }
            item(key = "watchlist_rail") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(watchlistItems, key = { "wl_${it.id}" }) { item ->
                        MediaPosterCard(
                            item = item,
                            onClick = { onOpenDetail(item.id) }
                        )
                    }
                }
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
