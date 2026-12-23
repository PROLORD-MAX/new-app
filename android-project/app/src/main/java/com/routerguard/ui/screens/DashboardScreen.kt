package com.routerguard.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.routerguard.model.TrafficSample
import com.routerguard.ui.UiStrings
import com.routerguard.ui.theme.StatusBlockedRed
import com.routerguard.ui.theme.StatusOnlineGreen
import com.routerguard.viewmodel.RouterGuardUiState

@Composable
fun DashboardScreen(
    state: RouterGuardUiState,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenSettings: () -> Unit,
    onReboot: () -> Unit,
    onRunSpeedTest: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var showRebootDialog by remember { mutableStateOf(false) }
    var showSpeedTestDialog by remember { mutableStateOf(false) }

    val onlineCount = state.devices.count { it.isOnline && !it.isBlocked }
    val blockedCount = (state.blockedRules.map { it.normalizedMac } +
        state.devices.filter { it.isBlocked }.map { it.normalizedMac }).distinct().size
    val latestTraffic = state.trafficHistory.lastOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Hero Connection Status Card (Apple/Google Home style)
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Router,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = state.telemetry.wifiSsid.ifBlank { state.selectedModel.displayName },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${strings.connected} · ${state.telemetry.lteNetworkType ?: state.selectedModel.ispHint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusOnlineGreen,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = strings.refresh)
                        }
                    }

                    // Gateway IP + Copy Button + Firmware
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = state.routerIp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (state.telemetry.firmwareVersion.isNotBlank()) {
                                    Text(
                                        text = state.telemetry.firmwareVersion,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(state.routerIp)) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy IP", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // 3 Key Metrics Row: Online Devices | Blocked | Wi-Fi Signal dBm
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = strings.tabDevices,
                            value = "$onlineCount",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = strings.tabBlocked,
                            value = "$blockedCount",
                            accent = if (blockedCount > 0) StatusBlockedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = strings.wifiSignal,
                            value = "${state.wifiSignalDbm} dBm",
                            accent = StatusOnlineGreen,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 2. Live Traffic Sparkline Chart Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.liveTraffic,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${state.wifiLinkSpeedMbps} Mbps",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = strings.download,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "%.1f KB/s".format(latestTraffic?.downloadKbps ?: 0.0),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = strings.upload,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "%.1f KB/s".format(latestTraffic?.uploadKbps ?: 0.0),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    LiveTrafficSparkline(
                        samples = state.trafficHistory,
                        lineColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp),
                    )
                }
            }
        }

        // 3. Quick Actions Squircle Grid
        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionTile(
                    icon = Icons.Default.Devices,
                    label = strings.tabDevices,
                    onClick = onOpenDevices,
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Default.Speed,
                    label = strings.speedTest,
                    onClick = { showSpeedTestDialog = true },
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Default.Wifi,
                    label = strings.wifiSettings,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Default.PowerSettingsNew,
                    label = strings.rebootRouter,
                    onClick = { showRebootDialog = true },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showRebootDialog) {
        AlertDialog(
            onDismissRequest = { showRebootDialog = false },
            title = { Text(strings.confirmRebootTitle, fontWeight = FontWeight.Bold) },
            text = { Text(strings.confirmRebootBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRebootDialog = false
                        onReboot()
                    },
                ) {
                    Text(strings.rebootRouter, color = StatusBlockedRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRebootDialog = false }) { Text(strings.cancel) }
            },
        )
    }

    if (showSpeedTestDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.isRunningSpeedTest) showSpeedTestDialog = false },
            title = { Text(strings.speedTest, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val displayMbps = if (state.isRunningSpeedTest) {
                        state.speedTestLiveMbps
                    } else {
                        state.speedTestResult?.downloadMbps ?: 0.0
                    }

                    SpeedGaugeCanvas(
                        mbps = displayMbps,
                        primaryColor = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.download, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "%.1f Mbps".format(state.speedTestResult?.downloadMbps ?: 0.0),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.upload, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "%.1f Mbps".format(state.speedTestResult?.uploadMbps ?: 0.0),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.ping, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "${state.speedTestResult?.pingMs ?: 0} ms",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Text(
                        text = strings.speedTestNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onRunSpeedTest,
                    enabled = !state.isRunningSpeedTest,
                ) {
                    if (state.isRunningSpeedTest) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(strings.testingSpeed)
                    } else {
                        Text(strings.startSpeedTest)
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showSpeedTestDialog = false },
                    enabled = !state.isRunningSpeedTest,
                ) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.height(84.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LiveTrafficSparkline(
    samples: List<TrafficSample>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val values = if (samples.size >= 2) {
            samples.map { it.downloadKbps.toFloat() }
        } else {
            listOf(4f, 6f, 5f, 9f, 8f, 12f)
        }
        val maxVal = (values.maxOrNull() ?: 10f).coerceAtLeast(10f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v / maxVal) * (size.height * 0.85f)) - 6f
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun SpeedGaugeCanvas(
    mbps: Double,
    primaryColor: Color,
    trackColor: Color,
) {
    Box(
        modifier = Modifier.size(164.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val stroke = Stroke(width = 18f, cap = StrokeCap.Round)
            val arcSize = Size(size.width, size.height)
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset.Zero,
                size = arcSize,
                style = stroke,
            )
            val ratio = (mbps / 100.0).coerceIn(0.0, 1.0).toFloat()
            drawArc(
                color = primaryColor,
                startAngle = 140f,
                sweepAngle = 260f * ratio,
                useCenter = false,
                topLeft = Offset.Zero,
                size = arcSize,
                style = stroke,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "%.1f".format(mbps),
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Mbps",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
