package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.MagnetBridgeDialog
import com.example.ui.components.QuickPlayDialog
import com.example.ui.navigation.Routes
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WebBridgeScreen
import com.example.ui.state.NetStarViewModel
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.NetStarTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StarlightCyanContainer

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    BottomNavTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavTab(Routes.LIVE_TV, "Live TV", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    BottomNavTab(Routes.EXPLORE, "Extensions", Icons.Filled.Extension, Icons.Outlined.Extension),
    BottomNavTab(Routes.DOWNLOADS, "Downloads", Icons.Filled.Download, Icons.Outlined.Download),
    BottomNavTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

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
            NetStarTheme {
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
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activePlayerRequest by viewModel.activePlayerRequest.collectAsStateWithLifecycle()
    val pendingMagnet by viewModel.pendingMagnet.collectAsStateWithLifecycle()
    val webBridgeUrl by viewModel.webBridgeUrl.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showQuickPlayDialog by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showNavigationChrome = currentRoute in mainTabs.map { it.route }

    val activeDownloadCount = remember(uiState.downloads) {
        uiState.downloads.count {
            it.statusName == DownloadStatus.DOWNLOADING.name || it.statusName == DownloadStatus.QUEUED.name
        }
    }

    val customDomainItems = remember(uiState.customMedia) {
        uiState.customMedia.map { viewModel.repository.customMediaToDomain(it) }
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

    // Automatically navigate to Player when a new playback request is opened outside Player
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
                    viewModel.emitFeedback("No external torrent app installed. Configure TorrServer bridge instead.")
                }
                viewModel.dismissPendingMagnet()
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showNavigationChrome) {
                NavigationRail(
                    containerColor = DeepSlate,
                    contentColor = StarlightCyan
                ) {
                    mainTabs.forEach { tab ->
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
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = ObsidianBlack,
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
                            containerColor = DeepSlate.copy(alpha = 0.96f),
                            tonalElevation = 8.dp
                        ) {
                            mainTabs.forEach { tab ->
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
                                        selectedIconColor = StarlightCyan,
                                        selectedTextColor = StarlightCyan,
                                        indicatorColor = StarlightCyanContainer,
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
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                uiState = uiState,
                                heroMedia = viewModel.heroMedia,
                                movies = viewModel.movies,
                                webSeries = viewModel.webSeries,
                                customItems = customDomainItems,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setHomeFilter,
                                onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                                onPlayRequest = { req -> viewModel.openPlayer(req) },
                                onRemoveContinueWatching = viewModel::removeContinueWatching,
                                onClearContinueWatching = viewModel::clearAllContinueWatching,
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onOpenQuickPlay = { showQuickPlayDialog = true },
                                onOpenWebBridge = {
                                    viewModel.openWebBridge()
                                    navController.navigate(Routes.WEB_BRIDGE)
                                },
                                onGoToLiveTv = {
                                    navController.navigate(Routes.LIVE_TV) {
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
                                }
                            )
                        }

                        composable(Routes.LIVE_TV) {
                            LiveTvScreen(
                                channels = uiState.liveChannels,
                                onPlayChannel = { req -> viewModel.openPlayer(req) },
                                onToggleFavorite = viewModel::toggleLiveChannelFavorite,
                                onDeleteChannel = viewModel::deleteLiveChannel,
                                onImportM3uUrl = { url, name ->
                                    viewModel.addOrSyncExtension(url, ExtensionType.M3U_PLAYLIST, name.ifBlank { null })
                                },
                                onImportM3uRaw = { raw, name ->
                                    viewModel.importRawM3u(raw, name)
                                }
                            )
                        }

                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                extensions = uiState.extensions,
                                isSyncing = uiState.isSyncingExtension,
                                torrentBridgeUrl = uiState.settings.torrentBridgeUrl,
                                adBlockEnabled = uiState.settings.adBlockEnabled,
                                onAddOrSyncExtension = viewModel::addOrSyncExtension,
                                onToggleExtension = viewModel::setExtensionEnabled,
                                onDeleteExtension = viewModel::deleteExtension,
                                onOpenWebBridge = {
                                    viewModel.openWebBridge()
                                    navController.navigate(Routes.WEB_BRIDGE)
                                },
                                onOpenQuickPlay = { showQuickPlayDialog = true },
                                onTestBridge = viewModel::testTorrentBridge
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
                                onSaveAndTestBridge = viewModel::testTorrentBridge,
                                onDefaultSpeedChange = viewModel::setDefaultPlaybackSpeed,
                                onAutoPlayNextChange = viewModel::setAutoPlayNext,
                                onHwDecoderChange = viewModel::setPreferHardwareDecoder,
                                onWifiOnlyChange = viewModel::setWifiOnlyDownloads,
                                onClearContinueWatching = viewModel::clearAllContinueWatching
                            )
                        }

                        composable(
                            route = Routes.DETAIL,
                            arguments = listOf(navArgument("mediaId") { type = NavType.StringType })
                        ) { entry ->
                            val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                            val media = viewModel.findMedia(mediaId) ?: viewModel.heroMedia
                            val cwEntry = uiState.continueWatching.firstOrNull { it.mediaId == media.id }
                            DetailScreen(
                                item = media,
                                isSaved = uiState.watchlistIds.contains(media.id),
                                resumePositionMs = cwEntry?.positionMs ?: 0L,
                                onBack = { navController.popBackStack() },
                                onToggleWatchlist = { viewModel.toggleWatchlist(media.id) },
                                onPlayRequest = { req -> viewModel.openPlayer(req) },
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

                        composable(Routes.WEB_BRIDGE) {
                            WebBridgeScreen(
                                initialUrl = webBridgeUrl,
                                settings = uiState.settings,
                                onBlockedRequest = viewModel::recordBlockedRequest,
                                onPlayStream = { url, title ->
                                    viewModel.playDirectOrMagnet(url, title)
                                },
                                onDownloadStream = { url, title ->
                                    viewModel.startDownload(
                                        mediaId = "web_${url.hashCode().toUInt().toString(16)}",
                                        title = title,
                                        subtitle = "Captured from Web Bridge",
                                        url = url
                                    )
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
                                    preferHardwareDecoder = uiState.settings.preferHardwareDecoder,
                                    onSaveProgress = { pos, dur ->
                                        viewModel.savePlaybackProgress(req, pos, dur)
                                    },
                                    onBack = {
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

@Composable
private fun TabIconWithBadge(
    tab: BottomNavTab,
    selected: Boolean,
    badgeCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = StarlightCyan,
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
