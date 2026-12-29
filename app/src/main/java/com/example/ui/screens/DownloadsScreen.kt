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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FormatBadge
import com.example.ui.components.NetStarArtwork
import com.example.ui.components.formatBytes
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.StarlightCyan

@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntity>,
    storageUsedBytes: Long,
    onRefreshStorage: () -> Unit,
    onPlayOffline: (DownloadEntity) -> Unit,
    onCancelDownload: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit
) {
    LaunchedEffect(downloads.size) {
        onRefreshStorage()
    }

    val completedCount = downloads.count { it.statusName == DownloadStatus.COMPLETED.name }
    val activeCount = downloads.count {
        it.statusName == DownloadStatus.DOWNLOADING.name || it.statusName == DownloadStatus.QUEUED.name
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item(key = "downloads_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Offline Downloads",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$completedCount ready offline · $activeCount downloading",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "storage_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline Library Storage", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Stored privately inside Net Star · No broad permissions needed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatBytes(storageUsedBytes),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (downloads.isEmpty()) {
            item(key = "downloads_empty") {
                EmptyStatePanel(
                    icon = Icons.Filled.FolderOpen,
                    title = "No offline videos yet",
                    subtitle = "Tap Download on any MP4, MKV, or WebM movie, episode, or Web Bridge stream to watch offline anytime."
                )
            }
        } else {
            items(downloads, key = { it.id }) { download ->
                DownloadRowCard(
                    download = download,
                    onPlay = { onPlayOffline(download) },
                    onCancel = { onCancelDownload(download) },
                    onDelete = { onDeleteDownload(download) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun DownloadRowCard(
    download: DownloadEntity,
    onPlay: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = runCatching { DownloadStatus.valueOf(download.statusName) }.getOrDefault(DownloadStatus.FAILED)
    val progress = if (download.totalBytes > 0L) {
        (download.downloadedBytes.toFloat() / download.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = status == DownloadStatus.COMPLETED, onClick = onPlay)
            .testTag("download_card_${download.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 50.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    NetStarArtwork(
                        drawableRes = download.artworkRes,
                        imageUrl = download.artworkUrl,
                        contentDescription = download.title,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = download.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        FormatBadge(text = download.formatName)
                        Text(
                            text = when (status) {
                                DownloadStatus.COMPLETED -> "Offline · ${formatBytes(download.downloadedBytes)}"
                                DownloadStatus.DOWNLOADING -> "${formatBytes(download.downloadedBytes)} / ${if (download.totalBytes > 0) formatBytes(download.totalBytes) else "…"}"
                                DownloadStatus.QUEUED -> "Starting..."
                                DownloadStatus.FAILED -> download.errorMessage ?: "Failed"
                                DownloadStatus.CANCELLED -> "Cancelled"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when (status) {
                                DownloadStatus.COMPLETED -> ShieldEmerald
                                DownloadStatus.FAILED -> LiveCrimson
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                when (status) {
                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onPlay) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play offline", tint = StarlightCyan)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete download", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel download", tint = LiveCrimson)
                        }
                    }
                    else -> {
                        Icon(
                            Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = LiveCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED) {
                Spacer(Modifier.height(10.dp))
                if (download.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = StarlightCyan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = StarlightCyan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            } else if (status == DownloadStatus.COMPLETED) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Icon(
                        Icons.Filled.DownloadDone,
                        contentDescription = null,
                        tint = ShieldEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        "Saved locally for airplane-mode playback",
                        style = MaterialTheme.typography.bodySmall,
                        color = ShieldEmerald
                    )
                }
            }
        }
    }
}
