package com.routerguard.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.routerguard.data.OuiDatabase
import com.routerguard.model.ConnectedDevice
import com.routerguard.model.ConnectionType
import com.routerguard.model.DeviceCategory
import com.routerguard.model.DeviceStatus
import com.routerguard.ui.UiStrings
import com.routerguard.ui.theme.StatusBlockedRed
import com.routerguard.ui.theme.StatusOfflineGrey
import com.routerguard.ui.theme.StatusOnlineGreen
import com.routerguard.viewmodel.RouterGuardUiState

private enum class DeviceFilterTab { ALL, ONLINE, BLOCKED, OFFLINE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    state: RouterGuardUiState,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
    onToggleBlock: (ConnectedDevice, Boolean) -> Unit,
    onUnblockMac: (String) -> Unit,
    onSaveNickname: (String, String) -> Unit,
    onDismissNewAlert: () -> Unit,
) {
    var activeFilter by remember { mutableStateOf(DeviceFilterTab.ALL) }
    var pendingBlockDevice by remember { mutableStateOf<ConnectedDevice?>(null) }
    var editingDevice by remember { mutableStateOf<ConnectedDevice?>(null) }
    var nicknameDraft by remember { mutableStateOf("") }

    // Merge offline blocked MACs so the Blocked filter shows ALL blocked devices even when offline
    val knownByMac = state.devices.associateBy { it.normalizedMac }
    val offlineBlockedDevices = state.blockedRules
        .map { it.normalizedMac }
        .distinct()
        .filter { it !in knownByMac }
        .map { mac ->
            val vendor = OuiDatabase.lookupVendor(mac)
            ConnectedDevice(
                mac = mac,
                ip = "",
                hostname = "",
                manufacturer = vendor,
                connectionType = ConnectionType.UNKNOWN,
                isOnline = false,
                isBlocked = true,
                category = OuiDatabase.inferCategory("", vendor),
            )
        }

    val allDevices = state.devices + offlineBlockedDevices
    val filtered = when (activeFilter) {
        DeviceFilterTab.ALL -> allDevices
        DeviceFilterTab.ONLINE -> allDevices.filter { it.isOnline && !it.isBlocked }
        DeviceFilterTab.BLOCKED -> allDevices.filter { it.isBlocked }
        DeviceFilterTab.OFFLINE -> allDevices.filter { !it.isOnline && !it.isBlocked }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // New Device Joined Alert Banner
            state.newDeviceAlert?.let { alertDev ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Column {
                                Text(
                                    text = strings.newDeviceJoined,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "${alertDev.displayName} · ${alertDev.ip.ifBlank { alertDev.normalizedMac }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        TextButton(onClick = onDismissNewAlert) {
                            Text(strings.inspectAction, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Filter Chips Row + Auto-refresh Countdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = activeFilter == DeviceFilterTab.ALL,
                    onClick = { activeFilter = DeviceFilterTab.ALL },
                    label = { Text("${strings.all} (${allDevices.size})") },
                )
                FilterChip(
                    selected = activeFilter == DeviceFilterTab.ONLINE,
                    onClick = { activeFilter = DeviceFilterTab.ONLINE },
                    label = { Text(strings.online) },
                )
                FilterChip(
                    selected = activeFilter == DeviceFilterTab.BLOCKED,
                    onClick = { activeFilter = DeviceFilterTab.BLOCKED },
                    label = { Text("${strings.blocked} (${allDevices.count { it.isBlocked }})") },
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = strings.refresh, modifier = Modifier.size(18.dp))
                }
            }

            if (state.errorCode != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = strings.errorFor(state.errorCode),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (filtered.isEmpty() && !state.isRefreshing) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (activeFilter == DeviceFilterTab.BLOCKED) strings.noBlockedDevices else strings.noDevices,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filtered, key = { it.normalizedMac }) { device ->
                        DeviceRowCard(
                            device = device,
                            isBusy = state.busyMac == device.normalizedMac,
                            strings = strings,
                            onEditNickname = {
                                editingDevice = device
                                nicknameDraft = device.nickname.orEmpty()
                            },
                            onToggleRequested = { wantBlocked ->
                                if (wantBlocked) {
                                    pendingBlockDevice = device
                                } else {
                                    if (device.ip.isBlank()) onUnblockMac(device.normalizedMac)
                                    else onToggleBlock(device, false)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    pendingBlockDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingBlockDevice = null },
            title = { Text(strings.confirmBlockTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(target.displayName, fontWeight = FontWeight.SemiBold)
                    Text(target.normalizedMac, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(4.dp))
                    Text(strings.confirmBlockBody)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleBlock(target, true)
                        pendingBlockDevice = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusBlockedRed),
                ) {
                    Text(strings.block)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBlockDevice = null }) { Text(strings.cancel) }
            },
        )
    }

    editingDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { editingDevice = null },
            title = { Text(strings.editNickname) },
            text = {
                OutlinedTextField(
                    value = nicknameDraft,
                    onValueChange = { nicknameDraft = it },
                    placeholder = { Text(strings.nicknameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveNickname(target.normalizedMac, nicknameDraft)
                        editingDevice = null
                    },
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { editingDevice = null }) { Text(strings.cancel) }
            },
        )
    }
}

private fun iconForCategory(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.PHONE -> Icons.Default.PhoneAndroid
    DeviceCategory.LAPTOP -> Icons.Default.Computer
    DeviceCategory.TABLET -> Icons.Default.TabletMac
    DeviceCategory.TV -> Icons.Default.Tv
    DeviceCategory.CONSOLE -> Icons.Default.SportsEsports
    DeviceCategory.IOT -> Icons.Default.Sensors
    DeviceCategory.UNKNOWN -> Icons.Default.DevicesOther
}

@Composable
private fun DeviceRowCard(
    device: ConnectedDevice,
    isBusy: Boolean,
    strings: UiStrings,
    onEditNickname: () -> Unit,
    onToggleRequested: (Boolean) -> Unit,
) {
    val statusColor = when (device.status) {
        DeviceStatus.ONLINE -> StatusOnlineGreen
        DeviceStatus.BLOCKED -> StatusBlockedRed
        DeviceStatus.OFFLINE -> StatusOfflineGrey
    }
    val statusLabel = when (device.status) {
        DeviceStatus.ONLINE -> strings.online
        DeviceStatus.BLOCKED -> strings.blocked
        DeviceStatus.OFFLINE -> strings.offline
    }
    val connLabel = when (device.connectionType) {
        ConnectionType.WIFI_24 -> strings.wifi24
        ConnectionType.WIFI_5 -> strings.wifi5
        ConnectionType.LAN -> strings.lan
        ConnectionType.UNKNOWN -> strings.unknownConn
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconForCategory(device.category),
                            contentDescription = null,
                            tint = if (device.isBlocked) StatusBlockedRed else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = device.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(onClick = onEditNickname, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = strings.editNickname, modifier = Modifier.size(15.dp))
                        }
                    }

                    Text(
                        text = buildString {
                            append("${device.manufacturer} · $connLabel")
                            if (!device.connectTime.isNullOrBlank()) {
                                append(" · ${device.connectTime}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                } else {
                    Switch(
                        checked = !device.isBlocked,
                        enabled = !device.isThisDevice,
                        onCheckedChange = { allowed -> onToggleRequested(!allowed) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = StatusOnlineGreen,
                            uncheckedTrackColor = StatusBlockedRed.copy(alpha = 0.25f),
                            uncheckedThumbColor = StatusBlockedRed,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AssistChip(
                    onClick = {},
                    label = { Text(statusLabel, fontWeight = FontWeight.SemiBold) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = statusColor.copy(alpha = 0.14f),
                        labelColor = statusColor,
                    ),
                )

                if (device.isThisDevice) {
                    AssistChip(
                        onClick = {},
                        leadingIcon = { Icon(Icons.Default.PhoneAndroid, null, modifier = Modifier.size(15.dp)) },
                        label = { Text(strings.thisDevice, fontWeight = FontWeight.SemiBold) },
                    )
                }

                Spacer(Modifier.weight(1f))

                Icon(
                    imageVector = if (device.connectionType == ConnectionType.LAN) Icons.Default.Lan else Icons.Default.Wifi,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = "IP: ${device.ip.ifBlank { "—" }}   ·   MAC: ${device.normalizedMac}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (device.isThisDevice) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.cannotBlockSelf,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
