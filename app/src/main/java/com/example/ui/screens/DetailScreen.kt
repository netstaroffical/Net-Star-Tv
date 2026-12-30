package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EpisodeItem
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamSource
import com.example.data.model.VideoPlayerEngine
import com.example.data.network.ResolvedMetadata
import com.example.ui.components.FormatBadge
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.components.tvFocusable
import com.example.ui.components.tvIconFocusRing
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.StellarViolet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    item: MediaItem,
    isSaved: Boolean,
    resumePositionMs: Long,
    resolvedAddonStreams: List<StreamSource>,
    isResolvingStreams: Boolean,
    resolvedItemMeta: ResolvedMetadata? = null,
    resolvedSeriesDescription: String? = null,
    resolvedSeriesEpisodes: List<EpisodeItem> = emptyList(),
    isLoadingEpisodes: Boolean = false,
    seriesMetadataError: String? = null,
    resolvingEpisodeId: String? = null,
    onLoadAddonStreams: (MediaItem) -> Unit,
    onRetrySeriesMetadata: () -> Unit = { onLoadAddonStreams(item) },
    onPlayEpisode: (MediaItem, EpisodeItem, VideoPlayerEngine) -> Unit = { _, _, _ -> },
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onPlayRequest: (PlayerLaunchRequest) -> Unit,
    onPlayMagnetOrUrl: (url: String, title: String) -> Unit,
    onDownloadSource: (title: String, subtitle: String, source: StreamSource) -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(item.id) {
        if (!item.stremioId.isNullOrBlank() ||
            item.type == MediaType.SERIES ||
            item.type == MediaType.MOVIE ||
            item.stremioType.equals("series", true) ||
            item.stremioType.equals("movie", true)
        ) {
            onLoadAddonStreams(item)
        }
    }

    var selectedEngine by remember { mutableStateOf(VideoPlayerEngine.AUTO) }
    var selectedSeason by remember(item.id) { mutableStateOf(0) } // 0 = All Seasons

    val allEpisodes = remember(item.episodes, resolvedSeriesEpisodes, resolvedItemMeta) {
        when {
            resolvedSeriesEpisodes.isNotEmpty() -> resolvedSeriesEpisodes
            resolvedItemMeta?.episodes?.isNotEmpty() == true -> resolvedItemMeta.episodes
            else -> item.episodes
        }
    }
    val seasons = remember(allEpisodes) {
        allEpisodes.map { it.season }.distinct().sorted()
    }
    val visibleEpisodes = remember(allEpisodes, selectedSeason) {
        if (selectedSeason == 0) allEpisodes else allEpisodes.filter { it.season == selectedSeason }
    }
    val isSeries = item.type == MediaType.SERIES ||
        item.stremioType.equals("series", true) ||
        allEpisodes.isNotEmpty() ||
        Regex("""\b(season\s*\d+|s\d{1,2})\b""", RegexOption.IGNORE_CASE).containsMatchIn(item.title)

    val displayTitle = resolvedItemMeta?.title?.takeIf { it.isNotBlank() } ?: item.title
    val displayPoster = resolvedItemMeta?.posterUrl?.takeIf { it.isNotBlank() } ?: item.posterUrl
    val displayBackdrop = resolvedItemMeta?.backdropUrl?.takeIf { it.isNotBlank() }
        ?: item.backdropUrl
        ?: displayPoster
    val displayYear = resolvedItemMeta?.year?.takeIf { it.isNotBlank() } ?: item.year
    val displayRating = resolvedItemMeta?.rating?.takeIf { it.isNotBlank() } ?: item.rating
    val displayDescription = resolvedItemMeta?.description?.takeIf { it.isNotBlank() }
        ?: resolvedSeriesDescription?.takeIf { it.isNotBlank() }
        ?: item.description

    val allSources = (item.sources + resolvedAddonStreams).distinctBy { it.url }
    val primarySource = allSources.firstOrNull()
    val downloadableSource = allSources.firstOrNull { it.isDownloadable }

    val bgColor = MaterialTheme.colorScheme.background
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
        contentPadding = PaddingValues(bottom = 48.dp)
    ) {
        item(key = "detail_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 11f)
            ) {
                NetStarArtwork(
                    drawableRes = item.backdropRes ?: item.posterRes,
                    imageUrl = displayBackdrop,
                    contentDescription = displayTitle,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to ObsidianBlack.copy(alpha = 0.6f),
                                0.55f to Color.Transparent,
                                1.0f to bgColor
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .tvIconFocusRing()
                            .testTag("detail_back_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleWatchlist,
                        modifier = Modifier
                            .tvIconFocusRing(focusedBorderColor = StarlightCyan)
                            .testTag("detail_watchlist_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (isSaved) StarlightCyan else Color.White
                            )
                        }
                    }
                }
            }
        }

        item(key = "detail_meta") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FormatBadge(text = item.catalogName)
                    FormatBadge(text = item.providerName, contentColor = StellarViolet)
                    if (isSeries && allEpisodes.isNotEmpty()) {
                        FormatBadge(text = "${allEpisodes.size} Episodes", contentColor = StarlightCyan)
                    }
                    if (displayRating.isNotBlank() && displayRating != "EXT") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(displayRating, style = MaterialTheme.typography.labelMedium, color = AmberGold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$displayYear · ${item.durationLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item.genres.forEach { genre ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                if (displayDescription.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = displayDescription,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (isSeries && allEpisodes.isNotEmpty()) {
                                onPlayEpisode(item, allEpisodes.first(), selectedEngine)
                            } else if (primarySource != null) {
                                if (primarySource.url.startsWith("magnet:", true)) {
                                    onPlayMagnetOrUrl(primarySource.url, displayTitle)
                                } else {
                                    onPlayRequest(
                                        PlayerLaunchRequest(
                                            mediaId = item.id,
                                            title = displayTitle,
                                            subtitle = primarySource.label,
                                            streamUrl = primarySource.url,
                                            format = primarySource.format,
                                            startPositionMs = resumePositionMs,
                                            artworkRes = item.backdropRes ?: item.posterRes,
                                            artworkUrl = displayBackdrop,
                                            mediaType = item.type,
                                            alternateSources = allSources,
                                            preferredEngine = selectedEngine,
                                            headers = primarySource.headers,
                                            drmLicenseType = primarySource.drmLicenseType,
                                            drmLicenseKey = primarySource.drmLicenseKey
                                        )
                                    )
                                }
                            } else if (allEpisodes.isNotEmpty()) {
                                onPlayEpisode(item, allEpisodes.first(), selectedEngine)
                            }
                        },
                        enabled = primarySource != null || allEpisodes.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp)
                            .testTag("detail_play_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                resumePositionMs > 5_000L -> "Resume"
                                isSeries && allEpisodes.isNotEmpty() -> "Play S${allEpisodes.first().season}E${allEpisodes.first().number}"
                                else -> "Play Now"
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val target = downloadableSource ?: primarySource
                            if (target != null) {
                                onDownloadSource(displayTitle, target.quality, target)
                            }
                        },
                        enabled = downloadableSource != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("detail_download_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download")
                    }
                }
                Spacer(Modifier.height(14.dp))
                // Player Engine selector (ExoPlayer & LibVLC)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        VideoPlayerEngine.AUTO to "Auto",
                        VideoPlayerEngine.EXO_PLAYER to "ExoPlayer",
                        VideoPlayerEngine.LIB_VLC to "LibVLC"
                    ).forEach { (eng, label) ->
                        FilterChip(
                            selected = selectedEngine == eng,
                            onClick = { selectedEngine = eng },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Iconic Catalog Capabilities Bar
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconicSpecChip(Icons.Filled.Layers, "${allSources.size} Sources")
                    IconicSpecChip(Icons.Filled.GraphicEq, "Booster 200%")
                    IconicSpecChip(Icons.Filled.HighQuality, "4K / HD")
                    IconicSpecChip(Icons.Filled.Audiotrack, "Multi-Audio")
                    IconicSpecChip(Icons.Filled.AspectRatio, "6 Fit Modes")
                }
            }
        }

        // Web Series Episodes Section (shows Total Episodes count & direct streaming)
        if (isSeries) {
            item(key = "episodes_header") {
                SectionHeader(
                    title = if (allEpisodes.isNotEmpty()) "Episodes (${allEpisodes.size} Total)" else "Episodes",
                    subtitle = when {
                        isLoadingEpisodes -> "Fetching seasons & episodes from AIOMetadata..."
                        allEpisodes.isNotEmpty() -> "Metadata via AIOMetadata · Tap any episode to stream via CNCVerse"
                        else -> "No episode list returned by AIOMetadata"
                    },
                    modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                )
            }
            if (isLoadingEpisodes) {
                item(key = "episodes_loading") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = StarlightCyan, modifier = Modifier.size(20.dp))
                        Text("Loading web series episodes...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (allEpisodes.isEmpty() && seriesMetadataError != null) {
                item(key = "episodes_error_retry") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("series_metadata_error_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AIOMetadata unavailable",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = seriesMetadataError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = onRetrySeriesMetadata,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), focusedBorderColor = StarlightCyan)
                                    .testTag("series_metadata_retry_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
            if (seasons.size > 1) {
                item(key = "season_filter_row") {
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedSeason == 0,
                                onClick = { selectedSeason = 0 },
                                label = { Text("All (${allEpisodes.size})") }
                            )
                        }
                        items(seasons.size) { idx ->
                            val sNum = seasons[idx]
                            val count = allEpisodes.count { it.season == sNum }
                            FilterChip(
                                selected = selectedSeason == sNum,
                                onClick = { selectedSeason = sNum },
                                label = { Text("Season $sNum ($count)") }
                            )
                        }
                    }
                }
            }
            if (visibleEpisodes.isNotEmpty()) {
                items(visibleEpisodes, key = { "ep_${it.id}_${it.season}_${it.number}" }) { ep ->
                    EpisodeRowCard(
                        episode = ep,
                        isResolving = resolvingEpisodeId == ep.id,
                        onPlay = { onPlayEpisode(item, ep, selectedEngine) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Stream Sources / Stremio Addon Stream Resolver
        item(key = "sources_header") {
            SectionHeader(
                title = "Stream Sources",
                subtitle = if (isResolvingStreams) "Querying enabled Stremio addons..." else "${allSources.size} source(s) available",
                modifier = Modifier.padding(top = 24.dp, bottom = 10.dp)
            )
        }

        if (isResolvingStreams) {
            item(key = "sources_loading") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = StarlightCyan, modifier = Modifier.size(20.dp))
                    Text("Resolving live streams from enabled addons...", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (allSources.isEmpty() && !isResolvingStreams) {
            item(key = "no_sources_info") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = if (isSeries) {
                            "Metadata loaded from AIOMetadata. Tap any episode above to fetch playable streams from CNCVerse Bridge."
                        } else {
                            "No playable streams returned by CNCVerse Bridge yet. Ensure CNCVerse Bridge is enabled in Addons, or paste a direct stream/magnet link using Quick Play."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(allSources, key = { it.id + it.url }) { source ->
                SourceRowCard(
                    source = source,
                    onPlay = {
                        if (source.url.startsWith("magnet:", true)) {
                            onPlayMagnetOrUrl(source.url, displayTitle)
                        } else {
                            onPlayRequest(
                                PlayerLaunchRequest(
                                    mediaId = item.id,
                                    title = displayTitle,
                                    subtitle = "${source.label} · ${source.quality}",
                                    streamUrl = source.url,
                                    format = source.format,
                                    artworkRes = item.backdropRes ?: item.posterRes,
                                    artworkUrl = displayBackdrop,
                                    mediaType = item.type,
                                    alternateSources = allSources,
                                    preferredEngine = selectedEngine,
                                    headers = source.headers,
                                    drmLicenseType = source.drmLicenseType,
                                    drmLicenseKey = source.drmLicenseKey
                                )
                            )
                        }
                    },
                    onDownload = {
                        onDownloadSource(displayTitle, source.quality, source)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun EpisodeRowCard(
    episode: EpisodeItem,
    isResolving: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .tvFocusable(shape = RoundedCornerShape(14.dp))
            .clickable(enabled = !isResolving, onClick = onPlay)
            .testTag("episode_card_s${episode.season}_e${episode.number}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(78.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (!episode.thumbnailUrl.isNullOrBlank()) {
                    NetStarArtwork(
                        drawableRes = episode.thumbnailRes,
                        imageUrl = episode.thumbnailUrl,
                        contentDescription = episode.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = "S${episode.season}E${episode.number}",
                        style = MaterialTheme.typography.labelMedium,
                        color = StarlightCyan
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FormatBadge(text = "S${episode.season} · E${episode.number}", contentColor = StarlightCyan)
                    if (episode.durationLabel.isNotBlank()) {
                        Text(
                            text = episode.durationLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
                if (episode.synopsis.isNotBlank()) {
                    Text(
                        text = episode.synopsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp)
            ) {
                if (isResolving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = StarlightCyan,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Stream episode ${episode.number}",
                        tint = StarlightCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceRowCard(
    source: StreamSource,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infoFocusRequester = remember(source.id) { FocusRequester() }
    val downloadFocusRequester = remember(source.id) { FocusRequester() }
    val playFocusRequester = remember(source.id) { FocusRequester() }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Independently focusable info/play region (no parent focus trap blocking Download icon!)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .focusRequester(infoFocusRequester)
                    .focusProperties {
                        right = if (source.isDownloadable) downloadFocusRequester else playFocusRequester
                    }
                    .tvFocusable(shape = RoundedCornerShape(10.dp), focusedScale = 1.01f)
                    .clickable(onClick = onPlay)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("source_info_${source.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FormatBadge(text = source.format.badge)
                    Text(
                        text = source.quality,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${source.label} · ${source.provider}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (source.isDownloadable) {
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier
                        .focusRequester(downloadFocusRequester)
                        .focusProperties {
                            left = infoFocusRequester
                            right = playFocusRequester
                        }
                        .tvIconFocusRing(focusedBorderColor = StarlightCyan, focusedScale = 1.18f)
                        .testTag("source_download_${source.id}")
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = "Download ${source.label}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = onPlay,
                modifier = Modifier
                    .focusRequester(playFocusRequester)
                    .focusProperties {
                        left = if (source.isDownloadable) downloadFocusRequester else infoFocusRequester
                    }
                    .tvIconFocusRing(focusedScale = 1.18f)
                    .testTag("source_play_${source.id}")
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Play ${source.label}",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun IconicSpecChip(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
