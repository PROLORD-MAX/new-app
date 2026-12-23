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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.routerguard.data.BlockScheduleEntity
import com.routerguard.model.ConnectedDevice
import com.routerguard.model.ScheduleType
import com.routerguard.ui.UiStrings

@Composable
fun SchedulesScreen(
    devices: List<ConnectedDevice>,
    schedules: List<BlockScheduleEntity>,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    onAddSchedule: (ConnectedDevice, Int, Int, Int, Int) -> Unit,
    onAddRebootSchedule: (Int, Int) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
) {
    var showAddBlockDialog by remember { mutableStateOf(false) }
    var showAddRebootDialog by remember { mutableStateOf(false) }
    val eligibleDevices = devices.filter { !it.isThisDevice }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (eligibleDevices.isNotEmpty()) {
                FloatingActionButton(onClick = { showAddBlockDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = strings.addSchedule)
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedButton(
                onClick = { showAddRebootDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Default.PowerSettingsNew, contentDescription = null)
                Spacer(Modifier.padding(4.dp))
                Text(strings.addRebootSchedule)
            }

            if (schedules.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.noSchedules, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(schedules, key = { it.id }) { item ->
                        val isReboot = item.type == ScheduleType.DAILY_REBOOT.name
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isReboot) strings.dailyRebootSchedule else item.deviceLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (isReboot) {
                                            "${strings.dailyWindow} · %02d:%02d".format(item.startHour, item.startMinute)
                                        } else {
                                            "${strings.dailyWindow} · %02d:%02d – %02d:%02d".format(
                                                item.startHour, item.startMinute, item.endHour, item.endMinute
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (!isReboot) {
                                        Text(
                                            text = item.mac,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = item.enabled,
                                        onCheckedChange = { onToggleSchedule(item.id, it) },
                                    )
                                    IconButton(onClick = { onDeleteSchedule(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = null)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBlockDialog && eligibleDevices.isNotEmpty()) {
        var selectedIndex by remember { mutableStateOf(0) }
        var startHourText by remember { mutableStateOf("00") }
        var endHourText by remember { mutableStateOf("07") }

        AlertDialog(
            onDismissRequest = { showAddBlockDialog = false },
            title = { Text(strings.addSchedule) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    eligibleDevices.take(5).forEachIndexed { idx, dev ->
                        TextButton(onClick = { selectedIndex = idx }) {
                            val marker = if (selectedIndex == idx) "✓ " else ""
                            Text("$marker${dev.displayName}")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startHourText,
                            onValueChange = { startHourText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Start (0-23)") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = endHourText,
                            onValueChange = { endHourText = it.filter(Char::isDigit).take(2) },
                            label = { Text("End (0-23)") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sH = (startHourText.toIntOrNull() ?: 0).coerceIn(0, 23)
                        val eH = (endHourText.toIntOrNull() ?: 7).coerceIn(0, 23)
                        onAddSchedule(eligibleDevices[selectedIndex], sH, 0, eH, 0)
                        showAddBlockDialog = false
                    },
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAddBlockDialog = false }) { Text(strings.cancel) }
            },
        )
    }

    if (showAddRebootDialog) {
        var rebootHourText by remember { mutableStateOf("04") }
        AlertDialog(
            onDismissRequest = { showAddRebootDialog = false },
            title = { Text(strings.dailyRebootSchedule) },
            text = {
                OutlinedTextField(
                    value = rebootHourText,
                    onValueChange = { rebootHourText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Hour (0-23)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val h = (rebootHourText.toIntOrNull() ?: 4).coerceIn(0, 23)
                        onAddRebootSchedule(h, 0)
                        showAddRebootDialog = false
                    },
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAddRebootDialog = false }) { Text(strings.cancel) }
            },
        )
    }
}
