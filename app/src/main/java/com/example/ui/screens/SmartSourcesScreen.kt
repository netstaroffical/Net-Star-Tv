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
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.network.ScrapedCategory
import com.example.data.network.ScrapedPage
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ShieldEmerald
import kotlinx.coroutines.launch

private val PRIORITY_CATEGORY_KEYWORDS = listOf(
    "latest", "new", "2026", "2025", "tamil", "dubbed", "hd", "malayalam", "series", "movies"
)

private fun buildSmartCatalogRows(page: ScrapedPage): List<SmartCatalogRowState> {
    val rows = mutableListOf<SmartCatalogRowState>()
    val cards = page.cards
    if (cards.isNotEmpty()) {
        rows.add(
            SmartCatalogRowState(
                key = "latest",
                title = "Latest",
                subtitle = "${cards.size} titles · Lazy pagination",
                categoryUrl = null,
                cards = cards,
                nextPageUrl = page.nextPageUrl
            )
        )
        val tamil = cards.filter { "${it.title} ${it.pageUrl}".contains("tamil", ignoreCase = true) }
        if (tamil.size >= 2 && tamil.size < cards.size) {
            rows.add(
                SmartCatalogRowState(
                    key = "grp_tamil",
                    title = "Tamil",
                    subtitle = "${tamil.size} Tamil titles",
                    categoryUrl = null,
                    cards = tamil,
                    nextPageUrl = null
                )
            )
        }
        val dubbed = cards.filter {
            val s = "${it.title} ${it.pageUrl}".lowercase()
            s.contains("dubbed") || s.contains("dual")
        }
        if (dubbed.size >= 2 && dubbed.size < cards.size) {
            rows.add(
                SmartCatalogRowState(
                    key = "grp_dubbed",
                    title = "Dubbed",
                    subtitle = "${dubbed.size} Dubbed titles",
                    categoryUrl = null,
                    cards = dubbed,
                    nextPageUrl = null
                )
            )
        }
        val hd = cards.filter {
            val s = "${it.title} ${it.pageUrl}".lowercase()
            s.contains("hd") || s.contains("1080p") || s.contains("720p") || s.contains("4k")
        }
        if (hd.size >= 2 && hd.size < cards.size) {
            rows.add(
                SmartCatalogRowState(
                    key = "grp_hd",
                    title = "HD",
                    subtitle = "${hd.size} HD titles",
                    categoryUrl = null,
                    cards = hd,
                    nextPageUrl = null
                )
            )
        }
    }
    return rows
}

private fun prioritizeCategoriesForRows(categories: List<ScrapedCategory>, limit: Int): List<ScrapedCategory> {
    return categories
        .sortedBy { cat ->
            val lower = cat.label.lowercase()
            val matchIdx = PRIORITY_CATEGORY_KEYWORDS.indexOfFirst { lower.contains(it) }
            if (matchIdx >= 0) matchIdx else PRIORITY_CATEGORY_KEYWORDS.size
        }
        .take(limit)
}

@Composable
fun SmartSourcesScreen(
    initialSourceUrl: String? = null,
    settings: AppSettings = AppSettings(),
    onPlayStreamWithHeaders: (url: String, title: String, headers: Map<String, String>) -> Unit,
    onOpenInWebBridge: (stuckUrl: String) -> Unit = {},
    onFocusSidebar: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { SmartSourceStore(context.applicationContext) }

    var sources by remember { mutableStateOf(store.loadSources()) }
    var activeDomainUrl by remember { mutableStateOf(initialSourceUrl?.takeIf { it.isNotBlank() } ?: store.getActiveSourceUrl()) }
    var showEditDomainDialog by remember { mutableStateOf(false) }
    var showSavedDomainsSheet by remember { mutableStateOf(false) }

    // Netflix-style Smart Sources Catalog state
    var catalogHeroCard by remember { mutableStateOf<ScrapedCard?>(null) }
    var catalogCategories by remember { mutableStateOf<List<ScrapedCategory>>(emptyList()) }
    var catalogDirectStreams by remember { mutableStateOf<List<ScrapedCard>>(emptyList()) }
    val catalogRows = remember { mutableStateListOf<SmartCatalogRowState>() }
    var isCatalogLoading by remember { mutableStateOf(false) }
    var catalogError by remember { mutableStateOf<String?>(null) }

    // Lazy-loaded folder / pagination browser stack
    val pageHistory = remember { mutableStateListOf<ScrapedPage>() }
    var activeFolderPage by remember { mutableStateOf<ScrapedPage?>(null) }
    var isLoadingFolder by remember { mutableStateOf(false) }
    var folderError by remember { mutableStateOf<String?>(null) }
    var currentFolderUrl by remember { mutableStateOf<String?>(null) }

    // Active single-instance headless WebView sniffer target
    var sniffingCard by remember { mutableStateOf<ScrapedCard?>(null) }

    fun loadCatalogForDomain(rawUrl: String) {
        val target = SmartSourceStore.normalizeUrl(rawUrl) ?: return
        isCatalogLoading = true
        catalogError = null
        catalogHeroCard = null
        catalogCategories = emptyList()
        catalogDirectStreams = emptyList()
        catalogRows.clear()

        scope.launch {
            val result = GenericWebScraper.fetchPage(target)
            result.onSuccess { page ->
                catalogCategories = page.categories
                catalogDirectStreams = page.directStreams
                catalogHeroCard = page.cards.firstOrNull { !it.posterUrl.isNullOrBlank() } ?: page.cards.firstOrNull()

                val baseRows = buildSmartCatalogRows(page)
                catalogRows.addAll(baseRows)
                isCatalogLoading = false

                // If homepage has few/no poster cards, lazily fetch top priority category rows (1 page each)
                val needCategoryRows = baseRows.isEmpty() || baseRows.size < 3
                if (needCategoryRows && page.categories.isNotEmpty()) {
                    val existingTitles = catalogRows.map { it.title.lowercase() }.toSet()
                    val candidateCats = prioritizeCategoriesForRows(
                        page.categories.filterNot { it.label.lowercase() in existingTitles },
                        limit = if (baseRows.isEmpty()) 4 else 3
                    )
                    for (cat in candidateCats) {
                        val catRes = GenericWebScraper.fetchPage(cat.url)
                        catRes.onSuccess { catPage ->
                            if (catPage.cards.isNotEmpty()) {
                                val rowKey = "cat_${cat.url.hashCode().toUInt().toString(16)}"
                                if (catalogRows.none { it.key == rowKey }) {
                                    if (catalogHeroCard == null) {
                                        catalogHeroCard = catPage.cards.firstOrNull { !it.posterUrl.isNullOrBlank() }
                                            ?: catPage.cards.firstOrNull()
                                    }
                                    catalogRows.add(
                                        SmartCatalogRowState(
                                            key = rowKey,
                                            title = cat.label,
                                            subtitle = "${catPage.cards.size} titles · Scroll for more",
                                            categoryUrl = cat.url,
                                            cards = catPage.cards,
                                            nextPageUrl = catPage.nextPageUrl
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }.onFailure { err ->
                isCatalogLoading = false
                catalogError = err.message ?: "Unable to load website"
            }
        }
    }

    fun loadMoreForCatalogRow(rowKey: String) {
        val idx = catalogRows.indexOfFirst { it.key == rowKey }
        if (idx < 0) return
        val row = catalogRows[idx]
        val nextUrl = row.nextPageUrl ?: return
        if (row.isLoadingMore) return

        catalogRows[idx] = row.copy(isLoadingMore = true)
        scope.launch {
            val res = GenericWebScraper.fetchPage(nextUrl)
            val currentIdx = catalogRows.indexOfFirst { it.key == rowKey }
            if (currentIdx < 0) return@launch
            val currentRow = catalogRows[currentIdx]
            res.onSuccess { nextPage ->
                val existingUrls = currentRow.cards.map { it.pageUrl }.toSet()
                val uniqueNew = nextPage.cards.filterNot { it.pageUrl in existingUrls }
                val updatedCards = currentRow.cards + uniqueNew
                val updatedNext = nextPage.nextPageUrl?.takeIf {
                    uniqueNew.isNotEmpty() && !it.equals(nextUrl, ignoreCase = true)
                }
                catalogRows[currentIdx] = currentRow.copy(
                    cards = updatedCards,
                    nextPageUrl = updatedNext,
                    subtitle = "${updatedCards.size} titles${if (updatedNext != null) " · Scroll for more" else ""}",
                    isLoadingMore = false
                )
            }.onFailure {
                catalogRows[currentIdx] = currentRow.copy(isLoadingMore = false, nextPageUrl = null)
            }
        }
    }

    fun loadSingleFolderPage(url: String, pushCurrentToHistory: Boolean) {
        if (isLoadingFolder) return
        val previous = activeFolderPage
        isLoadingFolder = true
        folderError = null
        currentFolderUrl = url
        scope.launch {
            val result = GenericWebScraper.fetchPage(url)
            isLoadingFolder = false
            result.onSuccess { page ->
                if (pushCurrentToHistory && previous != null) {
                    pageHistory.add(previous)
                }
                activeFolderPage = page
            }.onFailure { err ->
                folderError = err.message ?: "Unable to load folder page"
            }
        }
    }

    fun saveAndActivateDomain(name: String, rawUrl: String) {
        store.addSource(name, rawUrl).onSuccess { saved ->
            store.setActiveSourceUrl(saved.url)
            sources = store.loadSources()
            activeDomainUrl = saved.url
            activeFolderPage = null
            pageHistory.clear()
            folderError = null
            showEditDomainDialog = false
            showSavedDomainsSheet = false
            loadCatalogForDomain(saved.url)
        }
    }

    LaunchedEffect(activeDomainUrl) {
        val url = activeDomainUrl
        if (!url.isNullOrBlank() && catalogRows.isEmpty() && catalogHeroCard == null && !isCatalogLoading) {
            loadCatalogForDomain(url)
        }
    }

    val showingSubView = activeFolderPage != null || folderError != null || showSavedDomainsSheet
    BackHandler(enabled = sniffingCard == null && showingSubView) {
        when {
            pageHistory.isNotEmpty() -> {
                val prev = pageHistory.removeAt(pageHistory.lastIndex)
                activeFolderPage = prev
                currentFolderUrl = prev.pageUrl
                folderError = null
            }
            activeFolderPage != null || folderError != null -> {
                activeFolderPage = null
                folderError = null
                currentFolderUrl = null
            }
            showSavedDomainsSheet -> {
                showSavedDomainsSheet = false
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
                .then(if (showingSubView) Modifier.navigationBarsPadding() else Modifier)
        ) {
            when {
                // Sub-view 1: Lazy folder / pagination grid browser
                activeFolderPage != null || folderError != null || isLoadingFolder -> {
                    SubViewTopBar(
                        title = activeFolderPage?.title ?: "Folder",
                        subtitle = activeFolderPage?.pageUrl ?: currentFolderUrl.orEmpty(),
                        onBack = {
                            when {
                                pageHistory.isNotEmpty() -> {
                                    val prev = pageHistory.removeAt(pageHistory.lastIndex)
                                    activeFolderPage = prev
                                    currentFolderUrl = prev.pageUrl
                                    folderError = null
                                }
                                else -> {
                                    activeFolderPage = null
                                    folderError = null
                                    currentFolderUrl = null
                                }
                            }
                        },
                        onRefresh = currentFolderUrl?.let { url ->
                            { loadSingleFolderPage(url, pushCurrentToHistory = false) }
                        }
                    )
                    when {
                        isLoadingFolder -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Loading page HTML...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        folderError != null && activeFolderPage == null -> {
                            EmptyStatePanel(
                                icon = Icons.Filled.Language,
                                title = "Couldn't load folder",
                                subtitle = folderError.orEmpty(),
                                actionLabel = if (currentFolderUrl != null) "Retry" else null,
                                onAction = { currentFolderUrl?.let { loadSingleFolderPage(it, pushCurrentToHistory = false) } }
                            )
                        }
                        activeFolderPage != null -> {
                            SmartPageBrowserContent(
                                page = activeFolderPage!!,
                                pageNumber = pageHistory.size + 1,
                                errorBanner = folderError,
                                onCategoryClick = { cat -> loadSingleFolderPage(cat.url, pushCurrentToHistory = true) },
                                onCardClick = { card ->
                                    if (card.isDirectStream || GenericWebScraper.isDirectVideoUrl(card.pageUrl)) {
                                        onPlayStreamWithHeaders(
                                            card.pageUrl,
                                            card.title,
                                            mapOf("Referer" to activeFolderPage!!.pageUrl)
                                        )
                                    } else {
                                        sniffingCard = card
                                    }
                                },
                                onPrevPage = {
                                    val prevUrl = activeFolderPage?.prevPageUrl
                                    when {
                                        !prevUrl.isNullOrBlank() -> loadSingleFolderPage(prevUrl, pushCurrentToHistory = false)
                                        pageHistory.isNotEmpty() -> {
                                            val prev = pageHistory.removeAt(pageHistory.lastIndex)
                                            activeFolderPage = prev
                                            currentFolderUrl = prev.pageUrl
                                            folderError = null
                                        }
                                    }
                                },
                                onNextPage = {
                                    activeFolderPage?.nextPageUrl?.let { nextUrl ->
                                        loadSingleFolderPage(nextUrl, pushCurrentToHistory = true)
                                    }
                                }
                            )
                        }
                    }
                }

                // Sub-view 2: Saved Domains manager
                showSavedDomainsSheet -> {
                    SubViewTopBar(
                        title = "Saved Domains",
                        subtitle = "Switch active domain or add a new site",
                        onBack = { showSavedDomainsSheet = false },
                        trailingContent = {
                            Button(
                                onClick = { showEditDomainDialog = true },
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
                    )
                    if (sources.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Filled.Language,
                            title = "No Smart Sources saved",
                            subtitle = "Paste any website URL to build your Netflix-style Smart Sources catalog.",
                            actionLabel = "Add Website URL",
                            onAction = { showEditDomainDialog = true }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(sources, key = { it.id }) { source ->
                                val isActive = source.url.equals(activeDomainUrl, ignoreCase = true)
                                SavedSourceRow(
                                    source = source,
                                    isActive = isActive,
                                    onOpen = {
                                        store.setActiveSourceUrl(source.url)
                                        activeDomainUrl = source.url
                                        showSavedDomainsSheet = false
                                        loadCatalogForDomain(source.url)
                                    },
                                    onDelete = {
                                        sources = store.removeSource(source.id)
                                        val nextActive = store.getActiveSourceUrl()
                                        if (isActive && nextActive != activeDomainUrl) {
                                            activeDomainUrl = nextActive
                                            if (!nextActive.isNullOrBlank()) {
                                                loadCatalogForDomain(nextActive)
                                            } else {
                                                catalogHeroCard = null
                                                catalogRows.clear()
                                                catalogCategories = emptyList()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Default primary view: Netflix-style Smart Sources Catalog
                else -> {
                    SmartSourcesCatalogView(
                        activeUrl = activeDomainUrl,
                        heroCard = catalogHeroCard,
                        rows = catalogRows,
                        categories = catalogCategories,
                        directStreams = catalogDirectStreams,
                        isLoading = isCatalogLoading,
                        errorMessage = catalogError,
                        onEditDomain = { showEditDomainDialog = true },
                        onRefresh = {
                            activeDomainUrl?.let { loadCatalogForDomain(it) }
                        },
                        onOpenSavedList = {
                            sources = store.loadSources()
                            showSavedDomainsSheet = true
                        },
                        onCardClick = { card ->
                            val referer = activeDomainUrl.orEmpty()
                            if (card.isDirectStream || GenericWebScraper.isDirectVideoUrl(card.pageUrl)) {
                                onPlayStreamWithHeaders(
                                    card.pageUrl,
                                    card.title,
                                    if (referer.isNotBlank()) mapOf("Referer" to referer) else emptyMap()
                                )
                            } else {
                                sniffingCard = card
                            }
                        },
                        onCategoryClick = { cat ->
                            pageHistory.clear()
                            loadSingleFolderPage(cat.url, pushCurrentToHistory = false)
                        },
                        onRowLoadMore = { rowKey -> loadMoreForCatalogRow(rowKey) },
                        onFocusSidebar = onFocusSidebar
                    )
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

    if (showEditDomainDialog) {
        AddSmartSourceDialog(
            initialUrl = activeDomainUrl.orEmpty(),
            title = if (showSavedDomainsSheet) "Add Website Source" else "Update Smart Source Domain",
            onDismiss = { showEditDomainDialog = false },
            onSave = { name, url -> saveAndActivateDomain(name, url) }
        )
    }
}

@Composable
private fun SubViewTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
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
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onRefresh != null) {
            IconButton(
                onClick = onRefresh,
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
        }
        trailingContent?.invoke()
    }
}

@Composable
private fun SavedSourceRow(
    source: SmartWebSource,
    isActive: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        ),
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
                    .background(
                        if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Filled.Check else Icons.Filled.Language,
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
                    text = if (isActive) "Active · ${source.url}" else source.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
    onCategoryClick: (ScrapedCategory) -> Unit,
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
                                    .aspectRatio(0.70f)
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
    initialUrl: String = "",
    title: String = "Update Smart Source Domain",
    onDismiss: () -> Unit,
    onSave: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    val valid = remember(url) { SmartSourceStore.normalizeUrl(url) != null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste any http:// or https:// website URL. Saves immediately and refreshes your catalog.",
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
                    label = { Text("Domain URL") },
                    placeholder = { Text("https://moviesda39.com") },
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
                Text("Save & Refresh")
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
