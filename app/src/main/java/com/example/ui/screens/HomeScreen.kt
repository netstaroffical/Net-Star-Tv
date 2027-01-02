package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ContinueWatchingEntity
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.RegionalPriority
import com.example.data.model.ReleaseDateHelper
import com.example.data.model.StreamFormat
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.LoadMorePosterCard
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.NetworkSpeedDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.ViewAllPosterCard
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.state.NetStarUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.ShieldEmeraldContainer
import java.io.File

private const val SECTION_CONTINUE_WATCHING = "__continue_watching__"
private const val SECTION_NEW_RELEASES = "__new_releases__"
private const val SECTION_RECOMMENDED = "__recommended__"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: NetStarUiState,
    catalogItems: List<MediaItem>,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onPlayRequest: (PlayerLaunchRequest) -> Unit,
    onRemoveContinueWatching: (ContinueWatchingEntity) -> Unit,
    onClearContinueWatching: () -> Unit,
    onSyncAll: () -> Unit,
    onOpenQuickPlay: () -> Unit,
    onOpenWebBridge: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    activeDownloadCount: Int = 0,
    onOpenAccount: () -> Unit,
    onOpenVpn: () -> Unit,
    onGoToLiveTv: () -> Unit,
    onGoToKids: () -> Unit,
    onGoToExtensions: () -> Unit,
    onGoToSettings: () -> Unit,
    onSaveSectionOrder: (List<String>) -> Unit = {},
    onResetSectionOrder: () -> Unit = {},
    loadingMoreRows: Set<String> = emptySet(),
    exhaustedRows: Set<String> = emptySet(),
    onLoadMoreRow: (sectionKey: String, catalogName: String?, currentCount: Int) -> Unit = { _, _, _ -> },
    onViewAllSection: (sectionKey: String) -> Unit = {},
    globalSearchResults: List<MediaItem> = emptyList(),
    isGlobalSearching: Boolean = false,
    globalSearchErrorCount: Int = 0,
    onFocusSidebar: () -> Unit = {},
    restoreFocusItemId: String? = null,
    restoreFocusRowKey: String? = null,
    onRememberFocusedCard: (itemId: String, rowKey: String) -> Unit = { _, _ -> },
    onFocusRestored: (itemId: String) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    var searchExpanded by remember { mutableStateOf(uiState.searchQuery.isNotBlank()) }
    var showNetworkSpeedDialog by remember { mutableStateOf(false) }
    var reorderingKey by remember { mutableStateOf<String?>(null) }
    var dialogSectionKey by remember { mutableStateOf<String?>(null) }
    val restoreFocusRequester = remember { FocusRequester() }
    val rowListStates = remember { mutableMapOf<String, LazyListState>() }

    if (showNetworkSpeedDialog) {
        NetworkSpeedDialog(onDismiss = { showNetworkSpeedDialog = false })
    }

    val query = uiState.searchQuery.trim().lowercase()
    val activeProfile = uiState.settings.activeProfile
    val bgColor = MaterialTheme.colorScheme.background

    // Home focuses FULL and FULL on Movies & Series catalogs!
    val moviesAndSeriesItems = remember(catalogItems, query) {
        val base = catalogItems.filter { it.type != MediaType.LIVE_TV }
        val matched = if (query.isEmpty()) base
        else base.filter {
            it.title.lowercase().contains(query) ||
                it.subtitle.lowercase().contains(query) ||
                it.catalogName.lowercase().contains(query) ||
                it.providerName.lowercase().contains(query) ||
                it.genres.any { g -> g.lowercase().contains(query) }
        }
        matched.sortedBy {
            RegionalPriority.score(
                title = it.title,
                subtitle = it.subtitle,
                description = it.description,
                catalogName = it.catalogName,
                genres = it.genres
            )
        }
    }

    val filteredByTopChip = remember(moviesAndSeriesItems, uiState.selectedHomeFilter) {
        when (uiState.selectedHomeFilter) {
            "Tamil" -> moviesAndSeriesItems.filter {
                RegionalPriority.isTamil(
                    it.title,
                    it.subtitle,
                    it.description,
                    it.catalogName,
                    it.genres.joinToString(" ")
                )
            }
            "Malayalam" -> moviesAndSeriesItems.filter {
                RegionalPriority.isMalayalam(
                    it.title,
                    it.subtitle,
                    it.description,
                    it.catalogName,
                    it.genres.joinToString(" ")
                )
            }
            "Movies" -> moviesAndSeriesItems.filter {
                it.type == MediaType.MOVIE ||
                    it.type == MediaType.TORRENT ||
                    it.type == MediaType.WEB_STREAM ||
                    it.catalogName.contains("movie", true) ||
                    (it.type != MediaType.SERIES && it.type != MediaType.EPISODE && !it.catalogName.contains("series", true))
            }
            "Series" -> moviesAndSeriesItems.filter {
                it.type == MediaType.SERIES || it.type == MediaType.EPISODE || it.catalogName.contains("series", true)
            }
            "All" -> moviesAndSeriesItems
            else -> moviesAndSeriesItems.filter { it.catalogName.equals(uiState.selectedHomeFilter, true) }
        }
    }

    val catalogGroups = remember(filteredByTopChip) {
        filteredByTopChip
            .groupBy { it.catalogName.ifBlank { "Movies" } }
            .entries
            .map { (name, items) ->
                name to items.sortedBy {
                    RegionalPriority.score(
                        title = it.title,
                        subtitle = it.subtitle,
                        description = it.description,
                        catalogName = it.catalogName,
                        genres = it.genres
                    )
                }
            }
            .sortedBy { (_, items) ->
                items.minOfOrNull {
                    RegionalPriority.score(
                        title = it.title,
                        subtitle = it.subtitle,
                        description = it.description,
                        catalogName = it.catalogName,
                        genres = it.genres
                    )
                } ?: 2
            }
    }

    // Auto-updated "New Releases" row: newest Tamil & Malayalam movies & web series (excluding daily TV serials)
    val newReleasesItems = remember(filteredByTopChip) {
        val eligible = filteredByTopChip.filterNot { ReleaseDateHelper.isDailySerial(it) }
        val regional = eligible.filter {
            RegionalPriority.isTamil(it.title, it.subtitle, it.description, it.catalogName, it.genres.joinToString(" ")) ||
                RegionalPriority.isMalayalam(it.title, it.subtitle, it.description, it.catalogName, it.genres.joinToString(" "))
        }
        val pool = if (regional.isNotEmpty()) regional else eligible
        pool.distinctBy { it.stremioId ?: it.title.lowercase() }
            .sortedWith(
                compareByDescending<MediaItem> { ReleaseDateHelper.parseSortScore(it.year, it.subtitle) }
                    .thenBy { RegionalPriority.score(it.title, it.subtitle, it.description, it.catalogName, it.genres) }
                    .thenByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
            )
    }

    // Auto-updated "Recommended" row: best-rated + recent Tamil & Malayalam movies & web series (no daily serials)
    val recommendedItems = remember(filteredByTopChip) {
        val eligible = filteredByTopChip.filterNot { ReleaseDateHelper.isDailySerial(it) }
        val regional = eligible.filter {
            RegionalPriority.isTamil(it.title, it.subtitle, it.description, it.catalogName, it.genres.joinToString(" ")) ||
                RegionalPriority.isMalayalam(it.title, it.subtitle, it.description, it.catalogName, it.genres.joinToString(" "))
        }
        val pool = if (regional.isNotEmpty()) regional else eligible
        pool.distinctBy { it.stremioId ?: it.title.lowercase() }
            .sortedWith(
                compareByDescending<MediaItem> { item ->
                    val ratingVal = (item.rating.toDoubleOrNull() ?: 5.0).coerceIn(0.0, 10.0)
                    val yearVal = (ReleaseDateHelper.parseSortScore(item.year, item.subtitle) / 10000).coerceIn(1990, 2030)
                    val regBonus = when (RegionalPriority.score(item.title, item.subtitle, item.description, item.catalogName, item.genres)) {
                        0 -> 1.6
                        1 -> 1.4
                        else -> 0.0
                    }
                    ratingVal + ((yearVal - 2000) * 0.12) + regBonus
                }
            )
    }

    val catalogMap = remember(catalogGroups) {
        catalogGroups.associate { (name, items) -> "cat_$name" to (name to items) }
    }

    val showContinueWatching = uiState.continueWatching.isNotEmpty() && query.isEmpty()

    val availableSectionKeys = remember(showContinueWatching, newReleasesItems, recommendedItems, catalogGroups) {
        buildList {
            if (showContinueWatching) add(SECTION_CONTINUE_WATCHING)
            if (newReleasesItems.isNotEmpty()) add(SECTION_NEW_RELEASES)
            if (recommendedItems.isNotEmpty()) add(SECTION_RECOMMENDED)
            catalogGroups.forEach { (name, _) -> add("cat_$name") }
        }
    }

    val orderedSectionKeys = remember(availableSectionKeys, uiState.settings.homeSectionOrder) {
        val saved = uiState.settings.homeSectionOrder.filter { it in availableSectionKeys }
        saved + availableSectionKeys.filter { it !in saved }
    }

    LaunchedEffect(restoreFocusItemId, restoreFocusRowKey, orderedSectionKeys, uiState.isSyncingExtension, searchExpanded, query.length, reorderingKey) {
        val targetRow = restoreFocusRowKey ?: return@LaunchedEffect
        if (restoreFocusItemId == null) return@LaunchedEffect
        val secIdx = orderedSectionKeys.indexOf(targetRow)
        if (secIdx >= 0) {
            // Exact item count before orderedSectionKeys begins:
            // home_header_banner (1) + sync_strip? + search_bar (1) + global_search_results_section? +
            // quick_actions (1) + home_filters (1) + reorder_mode_banner?
            val leadingItems = 1 +
                (if (uiState.isSyncingExtension) 1 else 0) +
                1 +
                (if (query.length >= 2) 1 else 0) +
                1 +
                1 +
                (if (reorderingKey != null) 1 else 0)
            // Land directly on the rail item (hdr = +0, rail = +1)
            val railItemIndex = leadingItems + (secIdx * 2) + 1
            runCatching { listState.scrollToItem(railItemIndex) }
        }
    }

    fun sectionDisplayName(key: String): String = when (key) {
        SECTION_CONTINUE_WATCHING -> "Continue Watching"
        SECTION_NEW_RELEASES -> "New Releases"
        SECTION_RECOMMENDED -> "Recommended"
        else -> catalogMap[key]?.first ?: key.removePrefix("cat_")
    }

    fun moveSection(key: String, delta: Int) {
        val mutable = orderedSectionKeys.toMutableList()
        val idx = mutable.indexOf(key)
        val target = idx + delta
        if (idx in mutable.indices && target in mutable.indices) {
            val tmp = mutable[idx]
            mutable[idx] = mutable[target]
            mutable[target] = tmp
            // Preserve any currently hidden sections at the end so custom order isn't lost across filters
            val hiddenSaved = uiState.settings.homeSectionOrder.filter { it !in mutable }
            onSaveSectionOrder(mutable + hiddenSaved)
        }
    }

    val availableFilters = remember(moviesAndSeriesItems) {
        val dynamicCats = moviesAndSeriesItems.map { it.catalogName.ifBlank { "Movies" } }.distinct()
        (listOf("All", "Tamil", "Malayalam", "Movies", "Series") + dynamicCats).distinct()
    }

    val movieCount = remember(moviesAndSeriesItems) {
        moviesAndSeriesItems.count { it.type == MediaType.MOVIE || it.catalogName.contains("movie", true) }
    }
    val seriesCount = remember(moviesAndSeriesItems) {
        moviesAndSeriesItems.count { it.type == MediaType.SERIES || it.catalogName.contains("series", true) }
    }

    dialogSectionKey?.let { key ->
        val idx = orderedSectionKeys.indexOf(key)
        val canMoveUp = idx > 0
        val canMoveDown = idx in 0 until orderedSectionKeys.lastIndex
        AlertDialog(
            onDismissRequest = { dialogSectionKey = null },
            title = { Text("Reorder \"${sectionDisplayName(key)}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Position ${idx + 1} of ${orderedSectionKeys.size}. Long-press any heading on Mobile or TV remote OK to reorder directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { moveSection(key, -1) },
                            enabled = canMoveUp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reorder_move_up_button")
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Move Up")
                        }
                        Button(
                            onClick = { moveSection(key, 1) },
                            enabled = canMoveDown,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reorder_move_down_button")
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Move Down")
                        }
                    }
                    if (uiState.settings.homeSectionOrder.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onResetSectionOrder()
                                dialogSectionKey = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reset Default Order")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialogSectionKey = null }) {
                    Text("Done")
                }
            }
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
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
                                bgColor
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
                    // Tapping Net Star icon opens Profile & Picture manager!
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenAccount)
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("home_logo_profile_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                        ) {
                            if (!activeProfile.avatarPath.isNullOrBlank() && File(activeProfile.avatarPath).exists()) {
                                AsyncImage(
                                    model = File(activeProfile.avatarPath),
                                    contentDescription = "Open Profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                NetStarArtwork(
                                    drawableRes = R.drawable.netstar_logo,
                                    imageUrl = null,
                                    contentDescription = stringResource(R.string.cd_app_logo),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "NET STAR",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "LIVE TV · MOVIES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Swapped positions: Search icon sits where Shield icon was; Shield sits where Search icon was!
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { searchExpanded = !searchExpanded },
                            modifier = Modifier
                                .tvIconFocusRing()
                                .testTag("home_search_toggle")
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(
                            onClick = onOpenVpn,
                            modifier = Modifier
                                .tvIconFocusRing()
                                .testTag("home_vpn_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VpnKey,
                                contentDescription = "Open VPN (Proton VPN or others)",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onSyncAll,
                            modifier = Modifier
                                .tvIconFocusRing()
                                .testTag("home_sync_button")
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
                                    contentDescription = "Sync Movies & Series catalogs",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        IconButton(
                            onClick = onGoToSettings,
                            modifier = Modifier
                                .tvIconFocusRing()
                                .testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onBackground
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

        // Live Multi-Source Search Results
        if (query.length >= 2) {
            item(key = "global_search_results_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isGlobalSearching) "Searching all addons..."
                            else "Live Search Results (${globalSearchResults.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isGlobalSearching) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (globalSearchErrorCount > 0 && !isGlobalSearching) {
                            Text(
                                text = "($globalSearchErrorCount source(s) timed out)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                    }
                    if (globalSearchResults.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.testTag("global_search_results_row")
                        ) {
                            items(
                                count = globalSearchResults.size,
                                key = { idx -> "gsearch_${globalSearchResults[idx].id}_$idx" }
                            ) { idx ->
                                val item = globalSearchResults[idx]
                                MediaPosterCard(
                                    item = item,
                                    onClick = { onItemClick(item) },
                                    modifier = Modifier.onPreviewKeyEvent { ev ->
                                        handleDpadLeftForRow(ev, isFirstItem = idx == 0, onFocusSidebar = onFocusSidebar)
                                    }
                                )
                            }
                        }
                    } else if (!isGlobalSearching) {
                        Text(
                            text = "No remote addon matches found for \"${uiState.searchQuery.trim()}\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Quick Action Utility Rail — exact order: Movies, Series, Web Bridge, Network Speed, VPN, Play URL
        item(key = "quick_actions") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Movie,
                        label = "Movies ($movieCount)",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onFilterChange("Movies") },
                        tag = "quick_action_movies",
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            handleDpadLeftForRow(ev, isFirstItem = true, onFocusSidebar = onFocusSidebar)
                        }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Tv,
                        label = "Series ($seriesCount)",
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = { onFilterChange("Series") },
                        tag = "quick_action_series",
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                        }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Language,
                        label = "Web Bridge",
                        accent = ShieldEmerald,
                        onClick = onOpenWebBridge,
                        tag = "quick_action_web_bridge",
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                        }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Download,
                        label = if (activeDownloadCount > 0) "Downloads ($activeDownloadCount)" else "Downloads",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onOpenDownloads,
                        tag = "quick_action_downloads",
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                        }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.NetworkCheck,
                        label = "Network Speed",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { showNetworkSpeedDialog = true },
                        tag = "quick_action_network_speed",
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                        }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.VpnKey,
                        label = "VPN",
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenVpn,
                        tag = "quick_action_vpn",
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                        }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Filled.Link,
                        label = "Play URL",
                        accent = AmberGold,
                        onClick = onOpenQuickPlay,
                        tag = "quick_action_stream",
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                        }
                    )
                }
            }
        }

        // Movies & Series Filter Bar (Full Movies & Series Home experience!)
        item(key = "home_filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    count = availableFilters.size,
                    key = { idx -> "home_filter_${availableFilters[idx]}" }
                ) { idx ->
                    val filter = availableFilters[idx]
                    val selected = uiState.selectedHomeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(8.dp))
                            .onPreviewKeyEvent { ev ->
                                handleDpadLeftForRow(ev, isFirstItem = idx == 0, onFocusSidebar = onFocusSidebar)
                            }
                    )
                }
            }
        }

        // Banner while actively reordering via D-Pad or long-press
        if (reorderingKey != null) {
            item(key = "reorder_mode_banner") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Reorder mode: D-Pad Up/Down or arrows to move · OK/Back to save",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { reorderingKey = null }) {
                            Text("Done", color = AmberGold)
                        }
                    }
                }
            }
        }

        // Reorderable Home Sections (Continue Watching + every Catalog row)
        if (orderedSectionKeys.isNotEmpty()) {
            orderedSectionKeys.forEachIndexed { index, key ->
                val isReorderingThis = reorderingKey == key
                val canMoveUp = index > 0
                val canMoveDown = index < orderedSectionKeys.lastIndex

                val headingTitle = when (key) {
                    SECTION_CONTINUE_WATCHING -> null // resolved in composable with stringResource
                    SECTION_NEW_RELEASES -> "New Releases"
                    SECTION_RECOMMENDED -> "Recommended"
                    else -> catalogMap[key]?.first ?: "Catalog"
                }

                item(key = "hdr_$key") {
                    val resolvedTitle = headingTitle ?: stringResource(R.string.home_continue_watching)
                    val resolvedSubtitle = when (key) {
                        SECTION_CONTINUE_WATCHING -> {
                            if (isReorderingThis) "Use Up/Down to move section · OK to save"
                            else "Tap × on any card · Hold heading to reorder"
                        }
                        SECTION_NEW_RELEASES -> {
                            if (isReorderingThis) "Use Up/Down to move section · OK to save"
                            else "Latest Tamil & Malayalam movies & series · Auto-updated"
                        }
                        SECTION_RECOMMENDED -> {
                            if (isReorderingThis) "Use Up/Down to move section · OK to save"
                            else "Top picks for you · Excluding daily serials"
                        }
                        else -> {
                            val count = catalogMap[key]?.second?.size ?: 0
                            if (isReorderingThis) "Use Up/Down to move section · OK to save"
                            else "$count title${if (count == 1) "" else "s"} · Hold heading to reorder"
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isReorderingThis) AmberGold.copy(alpha = 0.12f) else Color.Transparent,
                        border = if (isReorderingThis) BorderStroke(1.5.dp, AmberGold) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 6.dp)
                            .tvFocusable(
                                shape = RoundedCornerShape(12.dp),
                                focusedBorderColor = if (isReorderingThis) AmberGold else MaterialTheme.colorScheme.primary,
                                focusedScale = 1.01f
                            )
                            .onPreviewKeyEvent { event ->
                                if (reorderingKey == key && event.type == KeyEventType.KeyDown) {
                                    when (event.key) {
                                        Key.DirectionUp -> {
                                            moveSection(key, -1)
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            moveSection(key, 1)
                                            true
                                        }
                                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back -> {
                                            reorderingKey = null
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                            .combinedClickable(
                                onClick = {
                                    if (reorderingKey == key) reorderingKey = null
                                },
                                onLongClick = {
                                    reorderingKey = key
                                    dialogSectionKey = key
                                }
                            )
                            .testTag("section_header_$key")
                    ) {
                        SectionHeader(
                            title = resolvedTitle,
                            subtitle = resolvedSubtitle,
                            actionLabel = if (!isReorderingThis && key == SECTION_CONTINUE_WATCHING) "Clear All" else null,
                            onActionClick = if (!isReorderingThis && key == SECTION_CONTINUE_WATCHING) onClearContinueWatching else null,
                            modifier = Modifier.padding(vertical = 4.dp),
                            trailingContent = {
                                if (isReorderingThis) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { moveSection(key, -1) },
                                            enabled = canMoveUp,
                                            modifier = Modifier.tvIconFocusRing(focusedBorderColor = AmberGold)
                                        ) {
                                            Icon(
                                                Icons.Filled.ArrowUpward,
                                                contentDescription = "Move $resolvedTitle up",
                                                tint = if (canMoveUp) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            )
                                        }
                                        IconButton(
                                            onClick = { moveSection(key, 1) },
                                            enabled = canMoveDown,
                                            modifier = Modifier.tvIconFocusRing(focusedBorderColor = AmberGold)
                                        ) {
                                            Icon(
                                                Icons.Filled.ArrowDownward,
                                                contentDescription = "Move $resolvedTitle down",
                                                tint = if (canMoveDown) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            )
                                        }
                                        IconButton(
                                            onClick = { reorderingKey = null },
                                            modifier = Modifier.tvIconFocusRing(focusedBorderColor = ShieldEmerald)
                                        ) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = "Save section order",
                                                tint = ShieldEmerald
                                            )
                                        }
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            reorderingKey = key
                                            dialogSectionKey = key
                                        },
                                        modifier = Modifier
                                            .tvIconFocusRing()
                                            .testTag("section_reorder_btn_$key")
                                    ) {
                                        Icon(
                                            Icons.Filled.SwapVert,
                                            contentDescription = "Reorder $resolvedTitle",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }

                if (key == SECTION_CONTINUE_WATCHING) {
                    item(key = "rail_$key") {
                        val rowState = remember(key) { rowListStates.getOrPut(key) { LazyListState() } }
                        LaunchedEffect(restoreFocusItemId, restoreFocusRowKey, uiState.continueWatching.size) {
                            if (restoreFocusItemId != null && restoreFocusRowKey == key) {
                                val itemIdx = uiState.continueWatching.indexOfFirst { it.mediaId == restoreFocusItemId }
                                if (itemIdx >= 0) {
                                    runCatching { rowState.scrollToItem(itemIdx) }
                                    delay(90L)
                                    runCatching { restoreFocusRequester.requestFocus() }
                                    onFocusRestored(restoreFocusItemId)
                                }
                            }
                        }
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.testTag("continue_watching_list")
                        ) {
                            items(
                                count = uiState.continueWatching.size,
                                key = { idx -> uiState.continueWatching[idx].mediaId }
                            ) { idx ->
                                val entry = uiState.continueWatching[idx]
                                val isRestoreTarget = restoreFocusItemId == entry.mediaId && restoreFocusRowKey == key
                                ContinueWatchingCard(
                                    entry = entry,
                                    focusRequester = if (isRestoreTarget) restoreFocusRequester else null,
                                    onResume = {
                                        onRememberFocusedCard(entry.mediaId, key)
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
                                    onRemove = { onRemoveContinueWatching(entry) },
                                    modifier = Modifier.onPreviewKeyEvent { ev ->
                                        handleDpadLeftForRow(ev, isFirstItem = idx == 0, onFocusSidebar = onFocusSidebar)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    val itemsForRow = when (key) {
                        SECTION_NEW_RELEASES -> newReleasesItems
                        SECTION_RECOMMENDED -> recommendedItems
                        else -> catalogMap[key]?.second.orEmpty()
                    }
                    val targetCatalogName = when (key) {
                        SECTION_NEW_RELEASES, SECTION_RECOMMENDED -> null
                        else -> catalogMap[key]?.first
                    }
                    val isLoadingMore = key in loadingMoreRows
                    val isRowExhausted = key in exhaustedRows
                    item(key = "rail_$key") {
                        val rowState = remember(key) { rowListStates.getOrPut(key) { LazyListState() } }
                        LaunchedEffect(restoreFocusItemId, restoreFocusRowKey, itemsForRow.size) {
                            if (restoreFocusItemId != null && restoreFocusRowKey == key) {
                                val itemIdx = itemsForRow.indexOfFirst { it.id == restoreFocusItemId }
                                if (itemIdx >= 0) {
                                    runCatching { rowState.scrollToItem(itemIdx) }
                                    delay(90L)
                                    val focused = runCatching {
                                        restoreFocusRequester.requestFocus()
                                        true
                                    }.getOrDefault(false)
                                    if (!focused) {
                                        delay(120L)
                                        runCatching { restoreFocusRequester.requestFocus() }
                                    }
                                    onFocusRestored(restoreFocusItemId)
                                }
                            }
                        }
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.testTag("media_row_$key")
                        ) {
                            items(
                                count = itemsForRow.size,
                                key = { idx -> "${key}_${itemsForRow[idx].id}" }
                            ) { idx ->
                                val item = itemsForRow[idx]
                                val isRestoreTarget = restoreFocusItemId == item.id && restoreFocusRowKey == key
                                MediaPosterCard(
                                    item = item,
                                    onClick = {
                                        onRememberFocusedCard(item.id, key)
                                        onItemClick(item)
                                    },
                                    modifier = Modifier
                                        .then(if (isRestoreTarget) Modifier.focusRequester(restoreFocusRequester) else Modifier)
                                        .onPreviewKeyEvent { ev ->
                                            handleDpadLeftForRow(ev, isFirstItem = idx == 0, onFocusSidebar = onFocusSidebar)
                                        }
                                )
                            }
                            if (query.isEmpty() && itemsForRow.isNotEmpty()) {
                                item(key = "view_all_$key") {
                                    ViewAllPosterCard(
                                        dynamicCount = itemsForRow.size,
                                        onClick = { onViewAllSection(key) },
                                        testTag = "view_all_btn_$key",
                                        modifier = Modifier.onPreviewKeyEvent { ev ->
                                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                                        }
                                    )
                                }
                                item(key = "load_more_$key") {
                                    LoadMorePosterCard(
                                        isLoading = isLoadingMore,
                                        isExhausted = isRowExhausted,
                                        onClick = {
                                            onLoadMoreRow(key, targetCatalogName, itemsForRow.size)
                                        },
                                        testTag = "load_more_btn_$key",
                                        modifier = Modifier.onPreviewKeyEvent { ev ->
                                            handleDpadLeftForRow(ev, isFirstItem = false, onFocusSidebar = onFocusSidebar)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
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
                                Icons.Filled.Movie,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (uiState.isSyncingExtension) "Loading Movies & Series..."
                            else "Sync Movies & Series Catalogs",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap Refresh or add a Stremio addon / torrent bridge to populate full Movies & Series catalogs on Home.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onSyncAll,
                                modifier = Modifier.testTag("home_sync_catalogs_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reload Catalog")
                            }
                            Button(
                                onClick = onGoToExtensions,
                                modifier = Modifier.testTag("home_connect_addon_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Addons")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun handleDpadLeftForRow(
    keyEvent: androidx.compose.ui.input.key.KeyEvent,
    isFirstItem: Boolean,
    onFocusSidebar: () -> Unit
): Boolean {
    if (keyEvent.type != KeyEventType.KeyDown ||
        keyEvent.nativeKeyEvent.keyCode != android.view.KeyEvent.KEYCODE_DPAD_LEFT
    ) {
        return false
    }
    val isLongPress = keyEvent.nativeKeyEvent.repeatCount >= 1
    return if (isLongPress || isFirstItem) {
        onFocusSidebar()
        true
    } else {
        false
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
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
