package com.example

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.DownloadStatus
import com.example.data.model.ExtensionType
import com.example.data.model.NetStarThemeMode
import com.example.data.model.NetStarThemePreset
import com.example.data.model.VideoPlayerEngine
import com.example.data.network.VpnLauncher
import com.example.ui.components.AccountTopBarDialog
import com.example.ui.components.LocalDpadHighlightActive
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.MagnetBridgeDialog
import com.example.ui.components.QuickPlayDialog
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.navigation.Routes
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KidsScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.ViewAllGridScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartSourcesScreen
import com.example.ui.screens.WebBridgeScreen
import com.example.ui.state.NetStarViewModel
import com.example.ui.theme.NetStarTheme
import com.example.ui.theme.isNetStarDarkTheme
import kotlinx.coroutines.delay

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val phoneBottomTabs = listOf(
    NavTabItem(Routes.SMART_SOURCES, "Sources", Icons.Filled.TravelExplore, Icons.Outlined.TravelExplore),
    NavTabItem(Routes.LIVE_TV, "Live TV", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    NavTabItem(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTabItem(Routes.EXPLORE, "Addons", Icons.Filled.Extension, Icons.Outlined.Extension),
    NavTabItem(Routes.FAVORITES, "Favorites", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder)
)

private val tvSideTabs = listOf(
    NavTabItem(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTabItem(Routes.LIVE_TV, "Live TV", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    NavTabItem(Routes.KIDS, "Kids", Icons.Filled.ChildCare, Icons.Outlined.ChildCare),
    NavTabItem(Routes.FAVORITES, "Favorites", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    NavTabItem(Routes.EXPLORE, "Addons", Icons.Filled.Extension, Icons.Outlined.Extension),
    NavTabItem(Routes.DOWNLOADS, "Downloads", Icons.Filled.Download, Icons.Outlined.Download),
    NavTabItem(Routes.SMART_SOURCES, "Sources", Icons.Filled.TravelExplore, Icons.Outlined.TravelExplore),
    NavTabItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

private val topLevelRoutes = (phoneBottomTabs + tvSideTabs).map { it.route }.toSet()

class MainActivity : ComponentActivity() {

    private val viewModel: NetStarViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        handleIncomingIntent(intent)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val activePreset = remember(state.settings.themePresetName) {
                NetStarThemePreset.entries.firstOrNull { it.name == state.settings.themePresetName }
                    ?: NetStarThemePreset.STARLIGHT_CYAN
            }
            val activeMode = state.settings.themeMode
            val isDark = isNetStarDarkTheme(activeMode)
            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            NetStarTheme(preset = activePreset, mode = activeMode) {
                NetStarRootApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data?.toString() ?: return
            viewModel.playDirectOrMagnet(dataUri, title = "External Link")
        }
    }
}

@Composable
private fun NetStarRootApp(viewModel: NetStarViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activePlayerRequest by viewModel.activePlayerRequest.collectAsStateWithLifecycle()
    val pendingMagnet by viewModel.pendingMagnet.collectAsStateWithLifecycle()
    val webBridgeUrl by viewModel.webBridgeUrl.collectAsStateWithLifecycle()
    val webBridgeAutoSniff by viewModel.webBridgeAutoSniff.collectAsStateWithLifecycle()
    val resolvedAddonStreams by viewModel.resolvedAddonStreams.collectAsStateWithLifecycle()
    val isResolvingStreams by viewModel.isResolvingStreams.collectAsStateWithLifecycle()
    val resolvedItemMeta by viewModel.resolvedItemMeta.collectAsStateWithLifecycle()
    val resolvedSeriesDescription by viewModel.resolvedSeriesDescription.collectAsStateWithLifecycle()
    val resolvedSeriesEpisodes by viewModel.resolvedSeriesEpisodes.collectAsStateWithLifecycle()
    val isLoadingEpisodes by viewModel.isLoadingEpisodes.collectAsStateWithLifecycle()
    val seriesMetadataError by viewModel.seriesMetadataError.collectAsStateWithLifecycle()
    val resolvingEpisodeId by viewModel.resolvingEpisodeId.collectAsStateWithLifecycle()
    val globalSearchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val isGlobalSearching by viewModel.isGlobalSearching.collectAsStateWithLifecycle()
    val globalSearchErrorCount by viewModel.globalSearchErrorCount.collectAsStateWithLifecycle()
    val lastSyncedAtMs by viewModel.lastSyncedAtMs.collectAsStateWithLifecycle()
    val loadingMoreRows by viewModel.loadingMoreRows.collectAsStateWithLifecycle()
    val exhaustedRows by viewModel.exhaustedRows.collectAsStateWithLifecycle()
    val backupSummary by viewModel.backupSummary.collectAsStateWithLifecycle()
    val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
    val liveTvSearchQuery by viewModel.liveTvSearchQuery.collectAsStateWithLifecycle()
    val liveTvSelectedCategory by viewModel.liveTvSelectedCategory.collectAsStateWithLifecycle()
    val pendingFocusRestore by viewModel.pendingFocusRestore.collectAsStateWithLifecycle()

    // Initialize Home catalogs immediately in the background without blocking behind the splash screen
    LaunchedEffect(Unit) {
        viewModel.startInitialSyncIfNeeded()
    }

    val homeListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val liveTvListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val kidsListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val favoritesListState = androidx.compose.foundation.lazy.rememberLazyListState()

    val snackbarHostState = remember { SnackbarHostState() }
    var showQuickPlayDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }

    val isTelevision = remember(context) {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }
    val effectiveIsTv = isTelevision || uiState.settings.forceTvMode
    var dpadHighlightActive by remember { mutableStateOf(false) }
    var dpadKeyTick by remember { mutableIntStateOf(0) }
    val activeRailTabFocusRequester = remember { FocusRequester() }

    LaunchedEffect(dpadKeyTick, effectiveIsTv) {
        if (!effectiveIsTv && dpadHighlightActive) {
            delay(10_000L)
            dpadHighlightActive = false
        }
    }

    // Auto-reload on app resume (throttled inside ViewModel) for both TV and mobile
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-reload when Wi-Fi / Ethernet / Mobile network reconnects on TV or phone
    DisposableEffect(context, uiState.settings.autoReloadEnabled) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm != null && uiState.settings.autoReloadEnabled) {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    viewModel.onAppResumed()
                }
            }
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            runCatching { cm.registerNetworkCallback(request, callback) }
            onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
        } else {
            onDispose {}
        }
    }

    // Periodic foreground auto-reload every 6 hours when enabled
    LaunchedEffect(uiState.settings.autoReloadEnabled) {
        while (uiState.settings.autoReloadEnabled) {
            delay(NetStarViewModel.AUTO_RELOAD_INTERVAL_MS)
            viewModel.syncAllEnabledSources(showFeedback = false)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showNavigationChrome = currentRoute in topLevelRoutes

    BackHandler(
        enabled = currentRoute == Routes.HOME &&
            activePlayerRequest == null &&
            !showQuickPlayDialog &&
            !showAccountDialog &&
            pendingMagnet == null &&
            !showExitConfirmDialog
    ) {
        showExitConfirmDialog = true
    }

    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            title = { Text("Exit NetStar TV?") },
            text = { Text("Are you sure you want to close the app?") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        (context as? ComponentActivity)?.finish()
                    },
                    modifier = Modifier
                        .tvFocusable(shape = RoundedCornerShape(10.dp))
                        .testTag("confirm_exit_yes")
                ) {
                    Text("Yes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExitConfirmDialog = false },
                    modifier = Modifier
                        .tvFocusable(shape = RoundedCornerShape(10.dp))
                        .testTag("confirm_exit_no")
                ) {
                    Text("No")
                }
            }
        )
    }

    val activeDownloadCount = remember(uiState.downloads) {
        uiState.downloads.count {
            it.statusName == DownloadStatus.DOWNLOADING.name || it.statusName == DownloadStatus.QUEUED.name
        }
    }

    val customDomainItems = remember(uiState.customMedia) {
        uiState.customMedia.map { viewModel.repository.customMediaToDomain(it) }
    }

    val favoriteChannels = remember(uiState.liveChannels) {
        uiState.liveChannels.filter { it.isFavorite }
    }

    val favoriteCatalogItems = remember(customDomainItems, uiState.watchlistIds) {
        customDomainItems.filter { uiState.watchlistIds.contains(it.id) }
    }

    val kidsChannels = remember(uiState.liveChannels) {
        uiState.liveChannels.filter {
            it.catalogName.equals("Kids", ignoreCase = true) ||
                (!it.country.equals("BRIDGE", ignoreCase = true) && it.category.contains("kids", ignoreCase = true))
        }
    }

    val kidsCatalogItems = remember(customDomainItems) {
        customDomainItems.filter {
            it.catalogName.contains("kids", ignoreCase = true) ||
                it.genres.any { g -> g.contains("kids", ignoreCase = true) || g.contains("animation", ignoreCase = true) }
        }
    }

    val lastSyncedLabel = remember(lastSyncedAtMs) {
        if (lastSyncedAtMs <= 0L) "Syncing on launch..."
        else {
            val secs = ((System.currentTimeMillis() - lastSyncedAtMs) / 1000L).coerceAtLeast(0L)
            when {
                secs < 60L -> "Updated just now"
                secs < 3600L -> "Updated ${secs / 60L}m ago"
                else -> "Updated ${secs / 3600L}h ago"
            }
        }
    }

    // Collect one-shot snackbar feedback with Undo support for Continue Watching removal
    LaunchedEffect(Unit) {
        viewModel.feedback.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = if (event.undoEntry != null) "Undo" else null,
                duration = if (event.undoEntry != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && event.undoEntry != null) {
                viewModel.undoRemoveContinueWatching(event.undoEntry)
            }
        }
    }

    // Automatically navigate to Player when a new playback request is opened
    LaunchedEffect(activePlayerRequest) {
        if (activePlayerRequest != null && currentRoute != Routes.PLAYER) {
            navController.navigate(Routes.PLAYER) {
                launchSingleTop = true
            }
        }
    }

    if (showQuickPlayDialog) {
        QuickPlayDialog(
            onDismiss = { showQuickPlayDialog = false },
            onPlayUrl = { url, title ->
                showQuickPlayDialog = false
                viewModel.playDirectOrMagnet(url, title)
            }
        )
    }

    if (showAccountDialog) {
        AccountTopBarDialog(
            settings = uiState.settings,
            liveChannelCount = uiState.liveChannels.size,
            favoriteCount = favoriteChannels.size + favoriteCatalogItems.size,
            downloadCount = uiState.downloads.size,
            isSyncing = uiState.isSyncingExtension,
            lastSyncedLabel = lastSyncedLabel,
            onSaveProfileName = viewModel::setProfileName,
            onSelectProfile = viewModel::selectProfile,
            onAddProfile = viewModel::addProfile,
            onDeleteProfile = viewModel::deleteProfile,
            onUpdateProfileAvatar = viewModel::updateProfileAvatar,
            onAutoReloadChange = viewModel::setAutoReloadEnabled,
            onReloadNow = { viewModel.syncAllEnabledSources(showFeedback = true) },
            onOpenSettings = {
                navController.navigate(Routes.SETTINGS) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            onDismiss = { showAccountDialog = false }
        )
    }

    pendingMagnet?.let { magnet ->
        MagnetBridgeDialog(
            magnet = magnet,
            bridgeBaseUrl = uiState.settings.torrentBridgeUrl,
            onDismiss = { viewModel.dismissPendingMagnet() },
            onPlayViaBridge = { viewModel.playMagnetViaBridge(magnet) },
            onOpenExternal = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(magnet.rawUri))
                runCatching {
                    context.startActivity(intent)
                }.onFailure {
                    viewModel.emitFeedback("No external torrent app installed on this device.")
                }
                viewModel.dismissPendingMagnet()
            }
        )
    }

    CompositionLocalProvider(
        LocalIsTvMode provides effectiveIsTv,
        LocalDpadHighlightActive provides (effectiveIsTv || dpadHighlightActive)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_DPAD_DOWN,
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_DPAD_RIGHT,
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER -> {
                                dpadHighlightActive = true
                                dpadKeyTick++
                            }
                        }
                    }
                    false
                }
        ) {
            val useRail = effectiveIsTv || maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && showNavigationChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        header = {
                            IconButton(
                                onClick = { showAccountDialog = true },
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown &&
                                            event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT &&
                                            currentRoute != null
                                        ) {
                                            viewModel.triggerFocusRestoreForRoute(currentRoute)
                                        } else false
                                    }
                                    .tvIconFocusRing()
                                    .testTag("rail_account_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = "Account",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    ) {
                        tvSideTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        badgeCount = if (tab.route == Routes.DOWNLOADS) activeDownloadCount else 0
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .then(if (selected) Modifier.focusRequester(activeRailTabFocusRequester) else Modifier)
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown &&
                                            event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT &&
                                            currentRoute != null
                                        ) {
                                            viewModel.triggerFocusRestoreForRoute(currentRoute)
                                        } else false
                                    }
                                    .tvFocusable(shape = RoundedCornerShape(14.dp), focusedScale = 1.04f)
                                    .testTag("nav_${tab.route}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = if (showNavigationChrome && !useRail) Modifier.padding(bottom = 4.dp) else Modifier.navigationBarsPadding()
                    )
                },
                bottomBar = {
                    if (showNavigationChrome && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 8.dp
                        ) {
                            phoneBottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            badgeCount = if (tab.route == Routes.DOWNLOADS) activeDownloadCount else 0
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (currentRoute == Routes.PLAYER) 0.dp else innerPadding.calculateBottomPadding())
                        .onKeyEvent { keyEvent ->
                            // On Home and Live TV, short DPAD_LEFT moves inside horizontal rows/chips;
                            // ONLY long-press DPAD_LEFT (repeatCount >= 1) jumps straight to the sidebar.
                            if (useRail && showNavigationChrome &&
                                keyEvent.type == KeyEventType.KeyDown &&
                                keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                            ) {
                                val isHorizontalRoute = currentRoute == Routes.HOME ||
                                    currentRoute == Routes.LIVE_TV ||
                                    currentRoute == Routes.SMART_SOURCES
                                val isLongPress = keyEvent.nativeKeyEvent.repeatCount >= 1
                                if (!isHorizontalRoute || isLongPress) {
                                    runCatching { activeRailTabFocusRequester.requestFocus() }.isSuccess
                                } else {
                                    false
                                }
                            } else false
                        }
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                uiState = uiState,
                                catalogItems = customDomainItems,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setHomeFilter,
                                onItemClick = { item ->
                                    viewModel.handleMediaItemClick(item) { id ->
                                        navController.navigate(Routes.detail(id))
                                    }
                                },
                                onPlayRequest = { req -> viewModel.playLiveChannelRequest(req) },
                                onRemoveContinueWatching = viewModel::removeContinueWatching,
                                onClearContinueWatching = viewModel::clearAllContinueWatching,
                                onSyncAll = { viewModel.syncAllEnabledSources(showFeedback = true) },
                                onOpenQuickPlay = { showQuickPlayDialog = true },
                                onOpenWebBridge = {
                                    viewModel.openWebBridge()
                                    navController.navigate(Routes.WEB_BRIDGE)
                                },
                                onOpenDownloads = {
                                    navController.navigate(Routes.DOWNLOADS)
                                },
                                activeDownloadCount = activeDownloadCount,
                                onOpenAccount = { showAccountDialog = true },
                                onOpenVpn = {
                                    val msg = VpnLauncher.launchOneTouchVpn(context, uiState.settings.preferredVpnPackage)
                                    viewModel.emitFeedback(msg)
                                },
                                onGoToLiveTv = {
                                    navController.navigate(Routes.LIVE_TV) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onGoToKids = {
                                    navController.navigate(Routes.KIDS) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onGoToExtensions = {
                                    navController.navigate(Routes.EXPLORE) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onGoToSettings = {
                                    navController.navigate(Routes.SETTINGS) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onSaveSectionOrder = viewModel::setHomeSectionOrder,
                                onResetSectionOrder = viewModel::resetHomeSectionOrder,
                                loadingMoreRows = loadingMoreRows,
                                exhaustedRows = exhaustedRows,
                                onLoadMoreRow = viewModel::loadMoreForRow,
                                onViewAllSection = { sectionKey ->
                                    navController.navigate(Routes.viewAll(sectionKey))
                                },
                                globalSearchResults = globalSearchResults,
                                isGlobalSearching = isGlobalSearching,
                                globalSearchErrorCount = globalSearchErrorCount,
                                onFocusSidebar = {
                                    if (useRail && showNavigationChrome) {
                                        runCatching { activeRailTabFocusRequester.requestFocus() }
                                    }
                                },
                                restoreFocusItemId = pendingFocusRestore?.takeIf { it.route == Routes.HOME }?.itemId,
                                restoreFocusRowKey = pendingFocusRestore?.takeIf { it.route == Routes.HOME }?.rowKey,
                                onRememberFocusedCard = { itemId, rowKey ->
                                    viewModel.saveFocusedTarget(Routes.HOME, itemId, rowKey)
                                },
                                onFocusRestored = { itemId ->
                                    viewModel.consumeFocusRestore(Routes.HOME, itemId)
                                },
                                listState = homeListState
                            )
                        }

                        composable(Routes.LIVE_TV) {
                            LiveTvScreen(
                                channels = uiState.liveChannels,
                                isSyncing = uiState.isSyncingExtension,
                                searchQuery = liveTvSearchQuery,
                                selectedCategory = liveTvSelectedCategory,
                                onSearchQueryChange = viewModel::setLiveTvSearchQuery,
                                onCategoryChange = viewModel::setLiveTvSelectedCategory,
                                onRefreshPlaylists = { viewModel.syncAllEnabledSources(showFeedback = true) },
                                onPlayChannel = viewModel::playLiveChannelRequest,
                                onToggleFavorite = viewModel::toggleLiveChannelFavorite,
                                onDeleteChannel = viewModel::deleteLiveChannel,
                                onImportM3uUrl = { url, name, catalogName ->
                                    viewModel.addOrSyncExtension(
                                        url = url,
                                        type = ExtensionType.M3U_PLAYLIST,
                                        customName = name.ifBlank { null },
                                        catalogName = catalogName.ifBlank { null }
                                    )
                                },
                                onImportM3uRaw = { raw, name, catalogName ->
                                    viewModel.importRawM3u(raw, name, catalogName)
                                },
                                onFocusSidebar = {
                                    if (useRail && showNavigationChrome) {
                                        runCatching { activeRailTabFocusRequester.requestFocus() }
                                    }
                                },
                                restoreFocusChannelId = pendingFocusRestore?.takeIf { it.route == Routes.LIVE_TV }?.itemId,
                                onRememberFocusedChannel = { channelId, category ->
                                    viewModel.saveFocusedTarget(Routes.LIVE_TV, channelId, category)
                                },
                                onFocusRestored = { channelId ->
                                    viewModel.consumeFocusRestore(Routes.LIVE_TV, channelId)
                                },
                                listState = liveTvListState
                            )
                        }

                        composable(Routes.KIDS) {
                            KidsScreen(
                                kidsChannels = kidsChannels,
                                kidsCatalogItems = kidsCatalogItems,
                                isSyncing = uiState.isSyncingExtension,
                                onRefresh = { viewModel.syncAllEnabledSources(showFeedback = true) },
                                onOpenAccount = { showAccountDialog = true },
                                onPlayChannel = viewModel::playLiveChannelRequest,
                                onToggleFavorite = viewModel::toggleLiveChannelFavorite,
                                onItemClick = { item ->
                                    viewModel.handleMediaItemClick(item) { id ->
                                        navController.navigate(Routes.detail(id))
                                    }
                                },
                                restoreFocusItemId = pendingFocusRestore?.takeIf { it.route == Routes.KIDS }?.itemId,
                                onRememberFocused = { itemId, rowKey ->
                                    viewModel.saveFocusedTarget(Routes.KIDS, itemId, rowKey)
                                },
                                onFocusRestored = { itemId ->
                                    viewModel.consumeFocusRestore(Routes.KIDS, itemId)
                                },
                                listState = kidsListState
                            )
                        }

                        composable(Routes.FAVORITES) {
                            FavoritesScreen(
                                favoriteChannels = favoriteChannels,
                                favoriteCatalogItems = favoriteCatalogItems,
                                onPlayChannel = viewModel::playLiveChannelRequest,
                                onToggleChannelFavorite = viewModel::toggleLiveChannelFavorite,
                                onItemClick = { item ->
                                    viewModel.handleMediaItemClick(item) { id ->
                                        navController.navigate(Routes.detail(id))
                                    }
                                },
                                onOpenSettings = {
                                    navController.navigate(Routes.SETTINGS) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onGoToLiveTv = {
                                    navController.navigate(Routes.LIVE_TV) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                restoreFocusItemId = pendingFocusRestore?.takeIf { it.route == Routes.FAVORITES }?.itemId,
                                onRememberFocused = { itemId, rowKey ->
                                    viewModel.saveFocusedTarget(Routes.FAVORITES, itemId, rowKey)
                                },
                                onFocusRestored = { itemId ->
                                    viewModel.consumeFocusRestore(Routes.FAVORITES, itemId)
                                },
                                listState = favoritesListState
                            )
                        }

                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                extensions = uiState.extensions,
                                isSyncing = uiState.isSyncingExtension,
                                adBlockEnabled = uiState.settings.adBlockEnabled,
                                onAddOrSyncExtension = viewModel::addOrSyncExtension,
                                onSyncAll = { viewModel.syncAllEnabledSources(showFeedback = true) },
                                onToggleExtension = viewModel::setExtensionEnabled,
                                onDeleteExtension = viewModel::deleteExtension,
                                onOpenWebBridge = {
                                    viewModel.openWebBridge()
                                    navController.navigate(Routes.WEB_BRIDGE)
                                },
                                onOpenQuickPlay = { showQuickPlayDialog = true },
                                sidebarFocusRequester = if (useRail) activeRailTabFocusRequester else null,
                                restoreFocusItemId = pendingFocusRestore?.takeIf { it.route == Routes.EXPLORE }?.itemId,
                                onRememberFocused = { itemId ->
                                    viewModel.saveFocusedTarget(Routes.EXPLORE, itemId)
                                },
                                onFocusRestored = { itemId ->
                                    viewModel.consumeFocusRestore(Routes.EXPLORE, itemId)
                                }
                            )
                        }

                        composable(Routes.DOWNLOADS) {
                            DownloadsScreen(
                                downloads = uiState.downloads,
                                storageUsedBytes = uiState.storageUsedBytes,
                                onRefreshStorage = viewModel::refreshStorageUsage,
                                onPlayOffline = viewModel::playOfflineDownload,
                                onCancelDownload = viewModel::cancelDownload,
                                onDeleteDownload = viewModel::deleteDownload
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = uiState.settings,
                                storageUsedBytes = uiState.storageUsedBytes,
                                continueWatchingCount = uiState.continueWatching.size,
                                onAdBlockEnabledChange = viewModel::setAdBlockEnabled,
                                onBlockTrackersChange = viewModel::setBlockTrackers,
                                onBlockPopupsChange = viewModel::setBlockPopups,
                                onBlockMinersChange = viewModel::setBlockCryptoMiners,
                                onResetBlockedCount = viewModel::resetBlockedCount,
                                onAddWhitelist = viewModel::addWhitelistDomain,
                                onRemoveWhitelist = viewModel::removeWhitelistDomain,
                                onDefaultSpeedChange = viewModel::setDefaultPlaybackSpeed,
                                onAutoPlayNextChange = viewModel::setAutoPlayNext,
                                onAutoReloadChange = viewModel::setAutoReloadEnabled,
                                onAutoUpdateReposChange = viewModel::setAutoUpdateReposEnabled,
                                onSyncNow = { viewModel.syncAllEnabledSources(showFeedback = true) },
                                onThemePresetChange = viewModel::setThemePresetName,
                                onThemeModeChange = viewModel::setThemeModeName,
                                onDohEnabledChange = viewModel::setDohEnabled,
                                onDohProviderChange = viewModel::setDohProviderUrl,
                                onHttpsOnlyChange = viewModel::setHttpsOnlyLinks,
                                onPreferredVpnChange = viewModel::setPreferredVpnPackage,
                                onLaunchVpn = {
                                    val msg = VpnLauncher.launchOneTouchVpn(context, uiState.settings.preferredVpnPackage)
                                    viewModel.emitFeedback(msg)
                                },
                                onPreferredEngineChange = viewModel::setPreferredPlayerEngine,
                                onHwDecoderChange = viewModel::setPreferHardwareDecoder,
                                onWifiOnlyChange = viewModel::setWifiOnlyDownloads,
                                onForceTvModeChange = viewModel::setForceTvMode,
                                onClearContinueWatching = viewModel::clearAllContinueWatching,
                                backupSummary = backupSummary,
                                isBackupBusy = isBackupBusy,
                                onRefreshBackupSummary = viewModel::refreshBackupSummary,
                                onExportBackupToUri = { uri -> viewModel.exportBackupToUri(context, uri) },
                                onRestoreBackupFromUri = { uri -> viewModel.restoreBackupFromUri(context, uri) },
                                onSaveQuickLocalBackup = viewModel::saveQuickLocalBackup,
                                onRestoreQuickLocalBackup = viewModel::restoreQuickLocalBackup,
                                onOpenSmartSources = { navController.navigate(Routes.SMART_SOURCES) }
                            )
                        }

                        composable(
                            route = Routes.VIEW_ALL,
                            arguments = listOf(navArgument("sectionKey") { type = NavType.StringType })
                        ) { entry ->
                            val sectionKey = android.net.Uri.decode(entry.arguments?.getString("sectionKey").orEmpty())
                            val baseItems = remember(customDomainItems, sectionKey) {
                                val nonLive = customDomainItems.filter { it.type != com.example.data.model.MediaType.LIVE_TV }
                                when (sectionKey) {
                                    "__new_releases__" -> nonLive
                                        .filterNot { com.example.data.model.ReleaseDateHelper.isDailySerial(it) }
                                        .sortedByDescending { com.example.data.model.ReleaseDateHelper.parseSortScore(it.year, it.subtitle) }
                                    "__recommended__" -> nonLive
                                        .filterNot { com.example.data.model.ReleaseDateHelper.isDailySerial(it) }
                                        .sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
                                    else -> {
                                        val catName = sectionKey.removePrefix("cat_")
                                        nonLive.filter { it.catalogName.equals(catName, ignoreCase = true) }
                                    }
                                }
                            }
                            val displayTitle = when (sectionKey) {
                                "__new_releases__" -> "New Releases"
                                "__recommended__" -> "Recommended"
                                else -> sectionKey.removePrefix("cat_")
                            }
                            val targetCatalogName = when (sectionKey) {
                                "__new_releases__", "__recommended__" -> null
                                else -> sectionKey.removePrefix("cat_")
                            }
                            ViewAllGridScreen(
                                title = displayTitle,
                                items = baseItems,
                                isLoadingMore = sectionKey in loadingMoreRows,
                                isExhausted = sectionKey in exhaustedRows,
                                onBack = { navController.popBackStack() },
                                onItemClick = { item ->
                                    viewModel.handleMediaItemClick(item) { id ->
                                        navController.navigate(Routes.detail(id))
                                    }
                                },
                                onLoadMore = {
                                    viewModel.loadMoreForRow(sectionKey, targetCatalogName, baseItems.size)
                                }
                            )
                        }

                        composable(
                            route = Routes.DETAIL,
                            arguments = listOf(navArgument("mediaId") { type = NavType.StringType })
                        ) { entry ->
                            val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                            val media = viewModel.findMediaIncludingSearch(mediaId)
                            if (media == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                val cwEntry = uiState.continueWatching.firstOrNull { it.mediaId == media.id }
                                DetailScreen(
                                    item = media,
                                    isSaved = uiState.watchlistIds.contains(media.id),
                                    resumePositionMs = cwEntry?.positionMs ?: 0L,
                                    resolvedAddonStreams = resolvedAddonStreams,
                                    isResolvingStreams = isResolvingStreams,
                                    resolvedItemMeta = resolvedItemMeta,
                                    resolvedSeriesDescription = resolvedSeriesDescription,
                                    resolvedSeriesEpisodes = resolvedSeriesEpisodes,
                                    isLoadingEpisodes = isLoadingEpisodes,
                                    seriesMetadataError = seriesMetadataError,
                                    resolvingEpisodeId = resolvingEpisodeId,
                                    onLoadAddonStreams = viewModel::loadStreamsForItem,
                                    onRetrySeriesMetadata = { viewModel.loadStreamsForItem(media) },
                                    onPlayEpisode = viewModel::playEpisode,
                                    onBack = {
                                        viewModel.clearResolvedStreams()
                                        viewModel.triggerFocusRestoreForRoute(Routes.HOME)
                                        navController.popBackStack()
                                    },
                                    onToggleWatchlist = { viewModel.toggleWatchlist(media.id) },
                                    onPlayRequest = { req -> viewModel.openPlayer(req) },
                                    onPlayMagnetOrUrl = { url, title ->
                                        viewModel.playDirectOrMagnet(url, title)
                                    },
                                    onDownloadSource = { title, subtitle, source ->
                                        viewModel.startDownload(
                                            mediaId = media.id,
                                            title = title,
                                            subtitle = subtitle,
                                            url = source.url,
                                            artworkRes = media.backdropRes ?: media.posterRes,
                                            artworkUrl = media.backdropUrl ?: media.posterUrl
                                        )
                                    }
                                )
                            }
                        }

                        composable(Routes.WEB_BRIDGE) {
                            WebBridgeScreen(
                                initialUrl = webBridgeUrl,
                                settings = uiState.settings,
                                onBlockedRequest = viewModel::recordBlockedRequest,
                                onPlayStream = { url, title ->
                                    viewModel.playDirectOrMagnet(
                                        rawUrl = url,
                                        title = title,
                                        preferredEngine = VideoPlayerEngine.EXO_PLAYER
                                    )
                                },
                                onPlayStreamWithHeaders = { url, title, headers ->
                                    viewModel.playDirectOrMagnet(
                                        rawUrl = url,
                                        title = title,
                                        headers = headers,
                                        preferredEngine = VideoPlayerEngine.EXO_PLAYER
                                    )
                                },
                                autoPlaySniffedStream = webBridgeAutoSniff,
                                onAutoPlayStreamAndClose = { url, title, headers ->
                                    viewModel.clearWebBridgeAutoSniff()
                                    navController.popBackStack()
                                    viewModel.playDirectOrMagnet(
                                        rawUrl = url,
                                        title = title,
                                        headers = headers,
                                        preferredEngine = VideoPlayerEngine.EXO_PLAYER
                                    )
                                },
                                onDownloadStream = { url, title ->
                                    viewModel.startDownload(
                                        mediaId = "web_${url.hashCode().toUInt().toString(16)}",
                                        title = title,
                                        subtitle = "Captured from Web Bridge",
                                        url = url
                                    )
                                },
                                onBack = {
                                    viewModel.clearWebBridgeAutoSniff()
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable(Routes.SMART_SOURCES) {
                            SmartSourcesScreen(
                                settings = uiState.settings,
                                onPlayStreamWithHeaders = { url, title, headers ->
                                    viewModel.playDirectOrMagnet(
                                        rawUrl = url,
                                        title = title,
                                        headers = headers,
                                        preferredEngine = VideoPlayerEngine.EXO_PLAYER
                                    )
                                },
                                onOpenInWebBridge = { stuckUrl ->
                                    viewModel.openWebBridge(url = stuckUrl, autoSniffToPlayer = true)
                                    navController.navigate(Routes.WEB_BRIDGE)
                                },
                                onFocusSidebar = {
                                    runCatching { activeRailTabFocusRequester.requestFocus() }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.PLAYER) {
                            val req = activePlayerRequest
                            if (req != null) {
                                PlayerScreen(
                                    request = req,
                                    defaultSpeed = uiState.settings.defaultPlaybackSpeed,
                                    defaultEngine = uiState.settings.preferredPlayerEngine,
                                    defaultAudioBoostPercent = uiState.settings.defaultAudioBoostPercent,
                                    preferHardwareDecoder = uiState.settings.preferHardwareDecoder,
                                    onAudioBoostChanged = viewModel::setDefaultAudioBoostPercent,
                                    onSaveProgress = { pos, dur ->
                                        viewModel.savePlaybackProgress(req, pos, dur)
                                    },
                                    onSwitchEpisode = viewModel::switchPlayerEpisode,
                                    liveChannels = uiState.liveChannels,
                                    onToggleLiveChannelFavorite = viewModel::toggleLiveChannelFavorite,
                                    onDeleteLiveChannel = viewModel::deleteLiveChannel,
                                    onUndoDeleteLiveChannel = viewModel::restoreLiveChannel,
                                    onResolveLiveChannel = viewModel::resolveLiveChannelForPlayer,
                                    onBack = {
                                        viewModel.triggerFocusRestoreOnPlayerExit()
                                        navController.popBackStack(Routes.PLAYER, inclusive = true)
                                        viewModel.clearActivePlayer()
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
}

@Composable
private fun TabIconWithBadge(
    tab: NavTabItem,
    selected: Boolean,
    badgeCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.Black
                ) {
                    Text("$badgeCount")
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
