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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.FormatBadge
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.SectionHeader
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
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onPlayRequest: (PlayerLaunchRequest) -> Unit,
    onDownloadSource: (title: String, subtitle: String, source: StreamSource) -> Unit
) {
    val primarySource = item.sources.firstOrNull() ?: item.episodes.firstOrNull()?.sources?.firstOrNull()
    val downloadableSource = item.sources.firstOrNull { it.isDownloadable }
        ?: item.episodes.firstOrNull()?.sources?.firstOrNull { it.isDownloadable }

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
                    FormatBadge(text = item.qualityBadge)
                    FormatBadge(text = item.providerName, contentColor = StellarViolet)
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
                                        mediaType = item.type
                                    )
                                )
                            }
                        },
                        enabled = primarySource != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StarlightCyan,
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
                        enabled = primarySource != null,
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
            }
        }

        // Stream Sources Selector
        if (item.sources.isNotEmpty()) {
            item(key = "sources_header") {
                SectionHeader(
                    title = "Stream Sources",
                    subtitle = "Choose format mirror or offline download",
                    modifier = Modifier.padding(top = 24.dp, bottom = 10.dp)
                )
            }
            items(item.sources, key = { it.id }) { source ->
                SourceRowCard(
                    source = source,
                    onPlay = {
                        onPlayRequest(
                            PlayerLaunchRequest(
                                mediaId = item.id,
                                title = item.title,
                                subtitle = "${source.label} · ${source.quality}",
                                streamUrl = source.url,
                                format = source.format,
                                artworkRes = item.backdropRes ?: item.posterRes,
                                artworkUrl = item.backdropUrl ?: item.posterUrl,
                                mediaType = item.type
                            )
                        )
                    },
                    onDownload = {
                        onDownloadSource(item.title, source.quality, source)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
        }

        // Episodes List
        if (item.episodes.isNotEmpty()) {
            item(key = "episodes_header") {
                SectionHeader(
                    title = "Episodes (${item.episodes.size})",
                    subtitle = "Season 1 · Tap to play or save offline",
                    modifier = Modifier.padding(top = 24.dp, bottom = 10.dp)
                )
            }
            items(item.episodes, key = { it.id }) { ep ->
                EpisodeRowCard(
                    episode = ep,
                    seriesTitle = item.title,
                    onPlay = {
                        val src = ep.sources.firstOrNull() ?: return@EpisodeRowCard
                        onPlayRequest(
                            PlayerLaunchRequest(
                                mediaId = ep.id,
                                title = item.title,
                                subtitle = "S${ep.season} E${ep.number} · ${ep.title}",
                                streamUrl = src.url,
                                format = src.format,
                                artworkRes = ep.thumbnailRes ?: item.posterRes,
                                mediaType = MediaType.EPISODE
                            )
                        )
                    },
                    onDownload = {
                        val src = ep.sources.firstOrNull() ?: return@EpisodeRowCard
                        onDownloadSource("${item.title} - E${ep.number}", ep.title, src)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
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
private fun EpisodeRowCard(
    episode: EpisodeItem,
    seriesTitle: String,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = episode.sources.firstOrNull()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                NetStarArtwork(
                    drawableRes = episode.thumbnailRes,
                    imageUrl = null,
                    contentDescription = episode.title,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.72f))
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = StarlightCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "E${episode.number} · ${episode.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = episode.synopsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = episode.durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (src != null) {
                        FormatBadge(text = src.format.badge)
                    }
                }
            }
            if (src?.isDownloadable == true) {
                IconButton(onClick = onDownload) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = "Download $seriesTitle episode ${episode.number}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
