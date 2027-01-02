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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.SmartSourceStore
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.network.ScrapedCard
import com.example.data.network.ScrapedCategory
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FormatBadge
import com.example.ui.components.LoadMorePosterCard
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald

data class SmartCatalogRowState(
    val key: String,
    val title: String,
    val subtitle: String,
    val categoryUrl: String?,
    val cards: List<ScrapedCard>,
    val nextPageUrl: String?,
    val isLoadingMore: Boolean = false,
    val isLoaded: Boolean = true
)

internal fun ScrapedCard.toSmartMediaItem(categoryTitle: String, domainHost: String): MediaItem {
    val combined = "$title $pageUrl $categoryTitle".lowercase()
    val quality = when {
        combined.contains("4k") || combined.contains("2160") -> "4K"
        combined.contains("1080") -> "1080p"
        combined.contains("720") -> "720p"
        combined.contains("hd") -> "HD"
        isDirectStream -> "STREAM"
        else -> "WEB"
    }
    val year = Regex("""\b(19|20)\d{2}\b""").find("$title $pageUrl")?.value.orEmpty()
    val inferredType = if (combined.contains("series") || combined.contains("season") || combined.contains("episode")) {
        MediaType.SERIES
    } else {
        MediaType.MOVIE
    }
    val tags = buildList {
        if (combined.contains("tamil")) add("Tamil")
        if (combined.contains("malayalam")) add("Malayalam")
        if (combined.contains("dubbed") || combined.contains("dual")) add("Dubbed")
        add(categoryTitle)
    }.distinct()

    return MediaItem(
        id = "smart_${pageUrl.hashCode().toUInt().toString(16)}",
        title = title,
        subtitle = "$categoryTitle · $domainHost",
        description = pageUrl,
        type = inferredType,
        year = year.ifBlank { domainHost },
        rating = "EXT",
        durationLabel = categoryTitle,
        genres = tags,
        qualityBadge = quality,
        posterUrl = posterUrl,
        backdropUrl = posterUrl,
        providerName = domainHost,
        catalogName = categoryTitle
    )
}

/**
 * Compact top domain bar showing the active manual domain URL with quick Edit, Refresh & Saved icons.
 */
@Composable
fun SmartSourcesDomainTopBar(
    activeUrl: String?,
    isRefreshing: Boolean,
    onEditDomain: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSavedList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hostLabel = remember(activeUrl) {
        activeUrl?.let { SmartSourceStore.extractHostLabel(it) } ?: "Set Domain URL"
    }
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .tvFocusable(shape = RoundedCornerShape(10.dp), focusedScale = 1.01f)
                    .clickable(onClick = onEditDomain)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .testTag("smart_active_domain_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hostLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeUrl ?: "Tap Edit to enter website domain",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onEditDomain,
                modifier = Modifier
                    .tvIconFocusRing()
                    .testTag("smart_edit_domain_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Edit domain URL",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !activeUrl.isNullOrBlank() && !isRefreshing,
                modifier = Modifier
                    .tvIconFocusRing()
                    .testTag("smart_refresh_catalog_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh catalog",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = onOpenSavedList,
                modifier = Modifier
                    .tvIconFocusRing()
                    .testTag("smart_saved_domains_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Bookmarks,
                    contentDescription = "Saved domains",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Netflix-style Smart Sources Catalog: featured hero banner + horizontal poster rows
 * using the exact MediaPosterCard style from Home's "New Releases" section,
 * with automatic lazy loading on horizontal scroll and D-pad/remote focus support.
 */
@Composable
fun SmartSourcesCatalogView(
    activeUrl: String?,
    heroCard: ScrapedCard?,
    rows: List<SmartCatalogRowState>,
    categories: List<ScrapedCategory>,
    directStreams: List<ScrapedCard>,
    isLoading: Boolean,
    errorMessage: String?,
    onEditDomain: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSavedList: () -> Unit,
    onCardClick: (ScrapedCard) -> Unit,
    onCategoryClick: (ScrapedCategory) -> Unit,
    onRowLoadMore: (rowKey: String) -> Unit,
    onFocusSidebar: () -> Unit = {}
) {
    val domainHost = remember(activeUrl) {
        activeUrl?.let { SmartSourceStore.extractHostLabel(it) } ?: "Smart Sources"
    }
    val bgColor = MaterialTheme.colorScheme.background

    Column(modifier = Modifier.fillMaxSize()) {
        SmartSourcesDomainTopBar(
            activeUrl = activeUrl,
            isRefreshing = isLoading,
            onEditDomain = onEditDomain,
            onRefresh = onRefresh,
            onOpenSavedList = onOpenSavedList
        )

        when {
            activeUrl.isNullOrBlank() -> {
                EmptyStatePanel(
                    icon = Icons.Filled.Language,
                    title = "Add a Smart Source domain",
                    subtitle = "Tap Edit above to paste your movie site domain and browse a Netflix-style poster catalog with auto video sniffing.",
                    actionLabel = "Set Domain URL",
                    onAction = onEditDomain
                )
            }
            isLoading && rows.isEmpty() && heroCard == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Loading $domainHost...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            errorMessage != null && rows.isEmpty() && heroCard == null -> {
                EmptyStatePanel(
                    icon = Icons.Filled.Language,
                    title = "Couldn't load $domainHost",
                    subtitle = errorMessage,
                    actionLabel = "Retry",
                    onAction = onRefresh
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("smart_catalog_list"),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Featured Hero Banner
                    if (heroCard != null) {
                        item(key = "smart_hero") {
                            SmartHeroBanner(
                                card = heroCard,
                                domainHost = domainHost,
                                hasCategories = categories.isNotEmpty(),
                                onPlay = { onCardClick(heroCard) },
                                onBrowseFirstCategory = {
                                    categories.firstOrNull()?.let(onCategoryClick)
                                },
                                onFocusSidebar = onFocusSidebar,
                                bgColor = bgColor
                            )
                        }
                    }

                    // Quick category pills row
                    if (categories.isNotEmpty()) {
                        item(key = "smart_category_pills") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    count = categories.size,
                                    key = { idx -> "pill_${categories[idx].url}" }
                                ) { idx ->
                                    val cat = categories[idx]
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .tvFocusable(shape = RoundedCornerShape(10.dp))
                                            .onPreviewKeyEvent { ev ->
                                                handleSmartDpadLeft(ev, idx == 0, onFocusSidebar)
                                            }
                                            .clickable { onCategoryClick(cat) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.FolderOpen,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = cat.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Direct streams strip when present
                    if (directStreams.isNotEmpty()) {
                        item(key = "smart_direct_streams") {
                            SectionHeader(
                                title = "Direct Streams",
                                subtitle = "${directStreams.size} ready to play",
                                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    count = directStreams.size,
                                    key = { idx -> "dir_${directStreams[idx].pageUrl}" }
                                ) { idx ->
                                    val stream = directStreams[idx]
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ShieldEmerald.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, ShieldEmerald.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                                            .onPreviewKeyEvent { ev ->
                                                handleSmartDpadLeft(ev, idx == 0, onFocusSidebar)
                                            }
                                            .clickable { onCardClick(stream) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                tint = ShieldEmerald,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = stream.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Horizontal Netflix-style poster rows using exact Home New Releases card style
                    rows.forEach { row ->
                        item(key = "hdr_smart_${row.key}") {
                            SectionHeader(
                                title = row.title,
                                subtitle = row.subtitle,
                                actionLabel = if (!row.categoryUrl.isNullOrBlank()) "Open Folder" else null,
                                onActionClick = if (!row.categoryUrl.isNullOrBlank()) {
                                    { onCategoryClick(ScrapedCategory(row.title, row.categoryUrl)) }
                                } else null,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                            )
                        }
                        item(key = "rail_smart_${row.key}") {
                            SmartCatalogPosterRow(
                                row = row,
                                domainHost = domainHost,
                                onCardClick = onCardClick,
                                onLoadMore = { onRowLoadMore(row.key) },
                                onFocusSidebar = onFocusSidebar
                            )
                        }
                    }

                    if (rows.isEmpty() && !isLoading) {
                        item(key = "smart_empty_rows") {
                            EmptyStatePanel(
                                icon = Icons.Filled.FolderOpen,
                                title = "No poster cards found on homepage",
                                subtitle = if (categories.isNotEmpty()) {
                                    "Pick a folder above to browse lazily with pagination."
                                } else {
                                    "Tap Edit above to try a different domain URL or category page."
                                },
                                actionLabel = "Edit Domain",
                                onAction = onEditDomain
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartHeroBanner(
    card: ScrapedCard,
    domainHost: String,
    hasCategories: Boolean,
    onPlay: () -> Unit,
    onBrowseFirstCategory: () -> Unit,
    onFocusSidebar: () -> Unit,
    bgColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(270.dp)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        if (!card.posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = card.posterUrl,
                contentDescription = card.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianBlack.copy(alpha = 0.25f),
                        0.45f to ObsidianBlack.copy(alpha = 0.55f),
                        1.0f to bgColor.copy(alpha = 0.96f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FormatBadge(text = "FEATURED")
                FormatBadge(text = domainHost)
            }
            Text(
                text = card.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPlay,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .tvFocusable(shape = RoundedCornerShape(12.dp))
                        .onPreviewKeyEvent { ev -> handleSmartDpadLeft(ev, true, onFocusSidebar) }
                        .testTag("smart_hero_play")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Watch Now")
                }
                if (hasCategories) {
                    OutlinedButton(
                        onClick = onBrowseFirstCategory,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .testTag("smart_hero_browse")
                    ) {
                        Icon(
                            Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Folders", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartCatalogPosterRow(
    row: SmartCatalogRowState,
    domainHost: String,
    onCardClick: (ScrapedCard) -> Unit,
    onLoadMore: () -> Unit,
    onFocusSidebar: () -> Unit
) {
    val rowState = rememberLazyListState()
    val hasMore = !row.nextPageUrl.isNullOrBlank()

    // Lazy load next page automatically when scrolling horizontally near the end
    val shouldLoadMore by remember(row.cards.size, hasMore, row.isLoadingMore) {
        derivedStateOf {
            if (!hasMore || row.isLoadingMore || row.cards.isEmpty()) return@derivedStateOf false
            val lastVisible = rowState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= (row.cards.size - 2).coerceAtLeast(0)
        }
    }
    LaunchedEffect(shouldLoadMore, row.nextPageUrl) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    LazyRow(
        state = rowState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("smart_row_${row.key}")
    ) {
        items(
            count = row.cards.size,
            key = { idx -> "${row.key}_${row.cards[idx].pageUrl}" }
        ) { idx ->
            val card = row.cards[idx]
            val mediaItem = remember(card.pageUrl, row.title, domainHost) {
                card.toSmartMediaItem(row.title, domainHost)
            }
            MediaPosterCard(
                item = mediaItem,
                onClick = { onCardClick(card) },
                modifier = Modifier.onPreviewKeyEvent { ev ->
                    handleSmartDpadLeft(ev, idx == 0, onFocusSidebar)
                }
            )
        }
        if (hasMore || row.isLoadingMore) {
            item(key = "load_more_${row.key}") {
                LoadMorePosterCard(
                    isLoading = row.isLoadingMore,
                    isExhausted = !hasMore,
                    onClick = onLoadMore,
                    testTag = "smart_load_more_${row.key}",
                    modifier = Modifier.onPreviewKeyEvent { ev ->
                        handleSmartDpadLeft(ev, false, onFocusSidebar)
                    }
                )
            }
        }
    }
}

private fun handleSmartDpadLeft(
    event: KeyEvent,
    isFirstItem: Boolean,
    onFocusSidebar: () -> Unit
): Boolean {
    if (event.type == KeyEventType.KeyDown &&
        event.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT
    ) {
        if (isFirstItem || event.nativeKeyEvent.repeatCount >= 1) {
            onFocusSidebar()
            return true
        }
    }
    return false
}
