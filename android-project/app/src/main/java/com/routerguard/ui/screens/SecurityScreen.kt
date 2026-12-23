package com.routerguard.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.routerguard.ui.UiStrings
import com.routerguard.ui.theme.StatusOnlineGreen
import com.routerguard.ui.theme.StatusWarningAmber
import com.routerguard.viewmodel.RouterGuardUiState

@Composable
fun SecurityScreen(
    state: RouterGuardUiState,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    onBlockUrl: (String) -> Unit,
    onUnblockUrl: (String) -> Unit,
    onRunSpeedTest: () -> Unit,
) {
    var domainDraft by remember { mutableStateOf("") }
    val allSafe = state.securityAudit.all { it.isSafe }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Network Security Check Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (allSafe) StatusOnlineGreen else StatusWarningAmber,
                            modifier = Modifier.size(28.dp),
                        )
                        Column {
                            Text(
                                text = strings.securityCheck,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (allSafe) strings.networkSafe else strings.needsAttention,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (allSafe) StatusOnlineGreen else StatusWarningAmber,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    state.securityAudit.forEach { audit ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (audit.isSafe) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (audit.isSafe) StatusOnlineGreen else StatusWarningAmber,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(audit.id.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = audit.detail,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 2. Website / URL Filter Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.urlFilterTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = domainDraft,
                            onValueChange = { domainDraft = it },
                            placeholder = { Text(strings.urlFilterHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                if (domainDraft.isNotBlank()) {
                                    onBlockUrl(domainDraft)
                                    domainDraft = ""
                                }
                            },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = strings.addDomain)
                        }
                    }

                    state.blockedUrls.forEach { domain ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(domain, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = { onUnblockUrl(domain) }) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }

        // 3. Line Speed vs Actual Speed Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.lineVsActual, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val lineDown = state.telemetry.lineDownMbps?.let { "%.1f Mbps".format(it) } ?: "—"
                    val actualDown = state.speedTestResult?.let { "%.1f Mbps".format(it.downloadMbps) } ?: "—"
                    val lteText = state.telemetry.lteRsrpDbm?.let { "4G RSRP: $it dBm" }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.download, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Line: $lineDown · Actual: $actualDown",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (lteText != null) {
                        Text(
                            text = lteText,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    OutlinedButton(
                        onClick = onRunSpeedTest,
                        enabled = !state.isRunningSpeedTest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.isRunningSpeedTest) strings.testingSpeed else strings.startSpeedTest)
                    }
                }
            }
        }
    }
}
