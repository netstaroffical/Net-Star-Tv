package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.network.NetworkSnapshot
import com.example.data.network.NetworkStatusHelper
import com.example.data.network.SignalQualityTier
import com.example.ui.theme.AmberGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ShieldEmerald
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
private fun qualityColor(tier: SignalQualityTier): Color = when (tier) {
    SignalQualityTier.EXCELLENT -> ShieldEmerald
    SignalQualityTier.GOOD -> AmberGold
    SignalQualityTier.BAD -> LiveCrimson
}

@Composable
private fun connectionIcon(snapshot: NetworkSnapshot) = when {
    !snapshot.isConnected -> Icons.Filled.WifiOff
    snapshot.connectionType.equals("Wi-Fi", ignoreCase = true) -> Icons.Filled.Wifi
    snapshot.connectionType.equals("Ethernet", ignoreCase = true) -> Icons.Filled.Router
    else -> Icons.Filled.SignalCellularAlt
}

@Composable
fun NetworkStatusCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf(NetworkStatusHelper.readSnapshot(context)) }
    var isTesting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (isActive) {
            if (!isTesting) {
                snapshot = NetworkStatusHelper.readSnapshot(context)
            }
            delay(4_000L)
        }
    }

    val tierColor = qualityColor(snapshot.qualityTier)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, tierColor.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("tv_network_status_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tierColor.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = connectionIcon(snapshot),
                    contentDescription = snapshot.connectionType,
                    tint = tierColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${snapshot.connectionType} • ${snapshot.speedLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = tierColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, tierColor.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = snapshot.qualityTier.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tierColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = if (snapshot.isConnected) "Signal: ${snapshot.signalDetail}" else "Disconnected • Check network settings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    if (!isTesting) {
                        isTesting = true
                        scope.launch {
                            snapshot = NetworkStatusHelper.measureLiveSpeed(context)
                            isTesting = false
                        }
                    }
                },
                modifier = Modifier
                    .tvIconFocusRing(focusedBorderColor = tierColor)
                    .testTag("tv_network_refresh_button")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = tierColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Re-test network speed",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun NetworkSpeedDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf(NetworkStatusHelper.readSnapshot(context)) }
    var isTesting by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        snapshot = NetworkStatusHelper.measureLiveSpeed(context)
        isTesting = false
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(4_000L)
            if (!isTesting) {
                snapshot = NetworkStatusHelper.readSnapshot(context)
            }
        }
    }

    val tierColor = qualityColor(snapshot.qualityTier)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.NetworkCheck,
                contentDescription = null,
                tint = tierColor
            )
        },
        title = { Text("Network Speed & Signal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, tierColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = connectionIcon(snapshot),
                                contentDescription = null,
                                tint = tierColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = snapshot.connectionType,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = tierColor
                            )
                            Text(
                                text = "Measuring live speed...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = snapshot.speedLabel,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tierColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, tierColor.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = snapshot.signalDetail,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tierColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Signal quality: Excellent (smooth 4K/FHD), Good (HD streaming), Bad (buffering likely).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!isTesting) {
                        isTesting = true
                        scope.launch {
                            snapshot = NetworkStatusHelper.measureLiveSpeed(context)
                            isTesting = false
                        }
                    }
                },
                enabled = !isTesting,
                modifier = Modifier
                    .tvFocusable(shape = RoundedCornerShape(10.dp), focusedBorderColor = tierColor)
                    .testTag("network_dialog_retest_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Re-test")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .tvFocusable(shape = RoundedCornerShape(10.dp))
                    .testTag("network_dialog_close_button")
            ) {
                Text("Close")
            }
        }
    )
}
