package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.SmartSourceStore
import com.example.data.local.SmartWebSource
import com.example.data.model.AppSettings
import com.example.data.network.GenericWebScraper
import com.example.data.network.ScrapedCard
import com.example.data.network.ScrapedPage
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ShieldEmerald
import kotlinx.coroutines.launch

@Composable
fun SmartSourcesScreen(
    initialSourceUrl: String? = null,
    settings: AppSettings = AppSettings(),
    onPlayStreamWithHeaders: (url: String, title: String, headers: Map<String, String>) -> Unit,
    onOpenInWebBridge: (stuckUrl: String) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { SmartSourceStore(context.applicationContext) }
    var sources by remember { mutableStateOf(store.loadSources()) }
    var showAddDialog by remember { mutableStateOf(false) }

    // Lazy-loaded single-page navigation stack inside a selected website source
    val pageHistory = remember { mutableStateListOf<ScrapedPage>() }
    var activePage by remember { mutableStateOf<ScrapedPage?>(null) }
    var isLoadingPage by remember { mutableStateOf(false) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var currentTargetUrl by remember { mutableStateOf<String?>(null) }

    // Active single-instance headless WebView sniffer target
    var sniffingCard by remember { mutableStateOf<ScrapedCard?>(null) }

    fun loadSinglePage(url: String, pushCurrentToHistory: Boolean) {
        if (isLoadingPage) return
        val previous = activePage
        isLoadingPage = true
        pageError = null
        currentTargetUrl = url
        scope.launch {
            val result = GenericWebScraper.fetchPage(url)
            isLoadingPage = false
            result.onSuccess { page ->
                if (pushCurrentToHistory && previous != null) {
                    pageHistory.add(previous)
                }
                activePage = page
            }.onFailure { err ->
                pageError = err.message ?: "Unable to load website"
            }
        }
    }

    // Optional deep-link directly into a source URL (e.g., opened from Settings)
    androidx.compose.runtime.LaunchedEffect(initialSourceUrl) {
        if (!initialSourceUrl.isNullOrBlank() && activePage == null && !isLoadingPage) {
            loadSinglePage(initialSourceUrl, pushCurrentToHistory = false)
        }
    }

    BackHandler(enabled = sniffingCard == null) {
        when {
            pageHistory.isNotEmpty() -> {
                val prev = pageHistory.removeAt(pageHistory.lastIndex)
                activePage = prev
                currentTargetUrl = prev.pageUrl
                pageError = null
            }
            activePage != null || pageError != null -> {
                activePage = null
                pageError = null
                currentTargetUrl = null
            }
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        when {
                            pageHistory.isNotEmpty() -> {
                                val prev = pageHistory.removeAt(pageHistory.lastIndex)
                                activePage = prev
                                currentTargetUrl = prev.pageUrl
                                pageError = null
                            }
                            activePage != null || pageError != null -> {
                                activePage = null
                                pageError = null
                                currentTargetUrl = null
                            }
                            else -> onBack()
                        }
                    },
                    modifier = Modifier
                        .tvIconFocusRing()
                        .testTag("smart_sources_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activePage?.title ?: "Smart Sources",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activePage?.pageUrl ?: "Lazy-loading web scraper & auto video sniffer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activePage != null && currentTargetUrl != null) {
                    IconButton(
                        onClick = { loadSinglePage(currentTargetUrl!!, pushCurrentToHistory = false) },
                        modifier = Modifier
                            .tvIconFocusRing()
                            .testTag("smart_sources_refresh")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reload page",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .testTag("smart_sources_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Site", maxLines = 1)
                    }
                }
            }

            when {
                isLoadingPage -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Loading page HTML...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                pageError != null && activePage == null -> {
                    EmptyStatePanel(
                        icon = Icons.Filled.Language,
                        title = "Couldn't load website",
                        subtitle = pageError.orEmpty(),
                        actionLabel = if (currentTargetUrl != null) "Retry" else null,
                        onAction = { currentTargetUrl?.let { loadSinglePage(it, pushCurrentToHistory = false) } }
                    )
                }
                activePage != null -> {
                    SmartPageBrowserContent(
                        page = activePage!!,
                        pageNumber = pageHistory.size + 1,
                        errorBanner = pageError,
                        onCategoryClick = { cat -> loadSinglePage(cat.url, pushCurrentToHistory = true) },
                        onCardClick = { card ->
                            if (card.isDirectStream || GenericWebScraper.isDirectVideoUrl(card.pageUrl)) {
                                onPlayStreamWithHeaders(
                                    card.pageUrl,
                                    card.title,
                                    mapOf("Referer" to activePage!!.pageUrl)
                                )
                            } else {
                                sniffingCard = card
                            }
                        },
                        onPrevPage = {
                            val prevUrl = activePage?.prevPageUrl
                            when {
                                !prevUrl.isNullOrBlank() -> loadSinglePage(prevUrl, pushCurrentToHistory = false)
                                pageHistory.isNotEmpty() -> {
                                    val prev = pageHistory.removeAt(pageHistory.lastIndex)
                                    activePage = prev
                                    currentTargetUrl = prev.pageUrl
                                    pageError = null
                                }
                            }
                        },
                        onNextPage = {
                            activePage?.nextPageUrl?.let { nextUrl ->
                                loadSinglePage(nextUrl, pushCurrentToHistory = true)
                            }
                        }
                    )
                }
                sources.isEmpty() -> {
                    EmptyStatePanel(
                        icon = Icons.Filled.Language,
                        title = "No Smart Sources saved",
                        subtitle = "Paste any website URL to browse folders and poster grids lazily, with automatic multi-step video stream detection.",
                        actionLabel = "Add Website URL",
                        onAction = { showAddDialog = true }
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(sources, key = { it.id }) { source ->
                            SavedSourceRow(
                                source = source,
                                onOpen = {
                                    pageHistory.clear()
                                    loadSinglePage(source.url, pushCurrentToHistory = false)
                                },
                                onDelete = {
                                    sources = store.removeSource(source.id)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Single-instance headless WebView sniffer overlay
        sniffingCard?.let { card ->
            SmartSourceSnifferOverlay(
                targetUrl = card.pageUrl,
                title = card.title,
                settings = settings,
                onStreamDetected = { streamUrl, title, headers ->
                    sniffingCard = null
                    onPlayStreamWithHeaders(streamUrl, title, headers)
                },
                onOpenInWebBridge = { stuckUrl ->
                    sniffingCard = null
                    onOpenInWebBridge(stuckUrl)
                },
                onCancel = { sniffingCard = null }
            )
        }
    }

    if (showAddDialog) {
        AddSmartSourceDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, url ->
                store.addSource(name, url).onSuccess {
                    sources = store.loadSources()
                    showAddDialog = false
                }
            }
        )
    }
}

@Composable
private fun SavedSourceRow(
    source: SmartWebSource,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .tvFocusable(shape = RoundedCornerShape(16.dp), focusedScale = 1.02f)
            .clickable(onClick = onOpen)
            .testTag("smart_source_row_${source.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = source.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.tvIconFocusRing()
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Remove ${source.name}",
                    tint = LiveCrimson
                )
            }
        }
    }
}

@Composable
private fun SmartPageBrowserContent(
    page: ScrapedPage,
    pageNumber: Int,
    errorBanner: String?,
    onCategoryClick: (com.example.data.network.ScrapedCategory) -> Unit,
    onCardClick: (ScrapedCard) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit
) {
    val gridState = rememberLazyGridState()
    val hasPrev = !page.prevPageUrl.isNullOrBlank() || pageNumber > 1
    val hasNext = !page.nextPageUrl.isNullOrBlank()

    Column(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 140.dp),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (!errorBanner.isNullOrBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LiveCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = errorBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = LiveCrimson,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            if (page.directStreams.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Direct Video Streams (${page.directStreams.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ShieldEmerald
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(page.directStreams, key = { "dir_${it.pageUrl}" }) { stream ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ShieldEmerald.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, ShieldEmerald.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .tvFocusable(shape = RoundedCornerShape(12.dp))
                                        .clickable { onCardClick(stream) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ShieldEmerald, modifier = Modifier.size(18.dp))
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
            }

            if (page.categories.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Folders & Categories (${page.categories.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(page.categories, key = { "cat_${it.url}" }) { cat ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .tvFocusable(shape = RoundedCornerShape(12.dp))
                                        .clickable { onCategoryClick(cat) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (page.cards.isEmpty() && page.directStreams.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Movie,
                        title = "No poster cards on this page",
                        subtitle = if (page.categories.isNotEmpty()) "Pick a folder or category above to load its contents."
                        else "Try opening another page or use Web Bridge for JavaScript-only sites."
                    )
                }
            } else {
                items(page.cards, key = { it.pageUrl }) { card ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .tvFocusable(shape = RoundedCornerShape(14.dp), focusedScale = 1.04f)
                            .clickable { onCardClick(card) }
                            .testTag("smart_card_${card.pageUrl.hashCode()}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!card.posterUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = card.posterUrl,
                                        contentDescription = card.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = card.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // D-pad friendly Pagination footer
        if (hasPrev || hasNext) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onPrevPage,
                        enabled = hasPrev,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .testTag("smart_sources_prev_page")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Previous")
                    }
                    Text(
                        text = "Page $pageNumber",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onNextPage,
                        enabled = hasNext,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(12.dp))
                            .testTag("smart_sources_next_page")
                    ) {
                        Text("Next Page")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSmartSourceDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val valid = remember(url) { SmartSourceStore.normalizeUrl(url) != null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Website Source") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste any http:// or https:// website URL. Pages load lazily one at a time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("smart_source_name_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website URL") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("smart_source_url_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, url) },
                enabled = valid,
                modifier = Modifier.tvFocusable(shape = RoundedCornerShape(10.dp)).testTag("smart_source_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusable(shape = RoundedCornerShape(10.dp))
            ) {
                Text("Cancel")
            }
        }
    )
}
