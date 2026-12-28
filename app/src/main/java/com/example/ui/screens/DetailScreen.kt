package com.example.ui.screens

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItem
import com.example.data.model.PlayerLaunchRequest
import com.example.data.model.StreamSource
import com.example.data.model.VideoPlayerEngine
import com.example.ui.components.FormatBadge
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.components.tvFocusable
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
    onLoadAddonStreams: (MediaItem) -> Unit,
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onPlayRequest: (PlayerLaunchRequest) -> Unit,
    onPlayMagnetOrUrl: (url: String, title: String) -> Unit,
    onDownloadSource: (title: String, subtitle: String, source: StreamSource) -> Unit
) {
    LaunchedEffect(item.id) {
        if (!item.stremioId.isNullOrBlank()) {
            onLoadAddonStreams(item)
        }
    }

    var selectedEngine by remember { mutableStateOf(VideoPlayerEngine.AUTO) }
    val allSources = (item.sources + resolvedAddonStreams).distinctBy { it.url }
    val primarySource = allSources.firstOrNull()
    val downloadableSource = allSources.firstOrNull { it.isDownloadable }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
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
                    imageUrl = item.backdropUrl ?: item.posterUrl,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to ObsidianBlack.copy(alpha = 0.6f),
                                0.55f to Color.Transparent,
                                1.0f to ObsidianBlack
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
                        modifier = Modifier.testTag("detail_back_button")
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
                        modifier = Modifier.testTag("detail_watchlist_button")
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
                    if (item.rating.isNotBlank() && item.rating != "EXT") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(item.rating, style = MaterialTheme.typography.labelMedium, color = AmberGold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${item.year} · ${item.durationLabel}",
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
                Spacer(Modifier.height(14.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (primarySource != null) {
                                if (primarySource.url.startsWith("magnet:", true)) {
                                    onPlayMagnetOrUrl(primarySource.url, item.title)
                                } else {
                                    onPlayRequest(
                                        PlayerLaunchRequest(
                                            mediaId = item.id,
                                            title = item.title,
                                            subtitle = primarySource.label,
                                            streamUrl = primarySource.url,
                                            format = primarySource.format,
                                            startPositionMs = resumePositionMs,
                                            artworkRes = item.backdropRes ?: item.posterRes,
                                            artworkUrl = item.backdropUrl ?: item.posterUrl,
                                            mediaType = item.type,
                                            alternateSources = allSources,
                                            preferredEngine = selectedEngine
                                        )
                                    )
                                }
                            }
                        },
                        enabled = primarySource != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp)
                            .testTag("detail_play_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (resumePositionMs > 5_000L) "Resume" else "Play Now")
                    }
                    OutlinedButton(
                        onClick = {
                            val target = downloadableSource ?: primarySource
                            if (target != null) {
                                onDownloadSource(item.title, target.quality, target)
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
                        text = "No streams returned yet. Enable a Stremio stream provider addon in Addons, or paste a direct stream/magnet link using Quick Play.",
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
                            onPlayMagnetOrUrl(source.url, item.title)
                        } else {
                            onPlayRequest(
                                PlayerLaunchRequest(
                                    mediaId = item.id,
                                    title = item.title,
                                    subtitle = "${source.label} · ${source.quality}",
                                    streamUrl = source.url,
                                    format = source.format,
                                    artworkRes = item.backdropRes ?: item.posterRes,
                                    artworkUrl = item.backdropUrl ?: item.posterUrl,
                                    mediaType = item.type,
                                    alternateSources = allSources,
                                    preferredEngine = selectedEngine
                                )
                            )
                        }
                    },
                    onDownload = {
                        onDownloadSource(item.title, source.quality, source)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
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
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .tvFocusable(shape = RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
                IconButton(onClick = onDownload) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = "Download ${source.label}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = onPlay) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Play ${source.label}",
                    tint = Color.White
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
