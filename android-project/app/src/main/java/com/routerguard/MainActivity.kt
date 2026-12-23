package com.routerguard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.routerguard.network.NetworkGatewayDetector
import com.routerguard.ui.AppLanguage
import com.routerguard.ui.UiStrings
import com.routerguard.ui.screens.DashboardScreen
import com.routerguard.ui.screens.DebugLogScreen
import com.routerguard.ui.screens.DevicesScreen
import com.routerguard.ui.screens.LoginScreen
import com.routerguard.ui.screens.SchedulesScreen
import com.routerguard.ui.screens.SecurityScreen
import com.routerguard.ui.screens.SettingsScreen
import com.routerguard.ui.screens.WebModeScreen
import com.routerguard.ui.theme.RouterGuardTheme
import com.routerguard.viewmodel.MainTab
import com.routerguard.viewmodel.RouterGuardViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: RouterGuardViewModel = viewModel()
            RouterGuardRoot(vm)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun RouterGuardRoot(vm: RouterGuardViewModel) {
    val state by vm.uiState.collectAsState()
    val schedules by vm.schedules.collectAsState()
    val logs by vm.httpLogs.collectAsState()
    val strings = UiStrings.forLanguage(state.language)
    val layoutDir = if (state.language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    val scope = rememberCoroutineScope()

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        RouterGuardTheme(themeMode = state.themeMode) {
            if (state.showDebugLog) {
                DebugLogScreen(
                    strings = strings,
                    logs = logs,
                    onCopyAll = { vm.exportHttpLogs() },
                    onClear = { vm.clearHttpLogs() },
                    onBack = { vm.closeDebugLog() },
                )
                return@RouterGuardTheme
            }

            if (state.showWebMode) {
                WebModeScreen(
                    url = NetworkGatewayDetector.normalizeBaseUrl(state.routerIp),
                    strings = strings,
                    onBack = { vm.closeWebMode() },
                )
                return@RouterGuardTheme
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                    TopAppBar(
                        title = {
                            // Long-press the app title to open the hidden HTTP Debug Log screen
                            Text(
                                text = strings.appTitle,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.combinedClickable(
                                    onClick = {},
                                    onLongClick = { vm.openDebugLog() },
                                ),
                            )
                        },
                        actions = {
                            IconButton(onClick = { vm.toggleLanguage() }) {
                                Icon(Icons.Default.Language, contentDescription = "Language")
                            }
                        },
                    )
                },
                bottomBar = {
                    if (state.isLoggedIn) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = state.activeTab == MainTab.DASHBOARD,
                                onClick = { vm.selectTab(MainTab.DASHBOARD) },
                                icon = { Icon(Icons.Default.Home, null) },
                                label = { Text(strings.tabDashboard, maxLines = 1) },
                            )
                            NavigationBarItem(
                                selected = state.activeTab == MainTab.DEVICES,
                                onClick = { vm.selectTab(MainTab.DEVICES) },
                                icon = { Icon(Icons.Default.Devices, null) },
                                label = { Text(strings.tabDevices, maxLines = 1) },
                            )
                            NavigationBarItem(
                                selected = state.activeTab == MainTab.SECURITY,
                                onClick = { vm.selectTab(MainTab.SECURITY) },
                                icon = { Icon(Icons.Default.Security, null) },
                                label = { Text(strings.tabSecurity, maxLines = 1) },
                            )
                            NavigationBarItem(
                                selected = state.activeTab == MainTab.SCHEDULES,
                                onClick = { vm.selectTab(MainTab.SCHEDULES) },
                                icon = { Icon(Icons.Default.Schedule, null) },
                                label = { Text(strings.tabSchedules, maxLines = 1) },
                            )
                            NavigationBarItem(
                                selected = state.activeTab == MainTab.SETTINGS,
                                onClick = { vm.selectTab(MainTab.SETTINGS) },
                                icon = { Icon(Icons.Default.Settings, null) },
                                label = { Text(strings.tabSettings, maxLines = 1) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                if (!state.isLoggedIn) {
                    LoginScreen(
                        state = state,
                        strings = strings,
                        modifier = Modifier.padding(innerPadding),
                        onRouterIpChange = vm::updateRouterIp,
                        onModelSelect = vm::selectModel,
                        onUsernameChange = vm::updateUsername,
                        onPasswordChange = vm::updatePassword,
                        onRememberChange = vm::updateRememberMe,
                        onLogin = vm::login,
                        onOpenWebMode = vm::openWebMode,
                        onSelectProfile = vm::switchToProfile,
                    )
                } else {
                    when (state.activeTab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            state = state,
                            strings = strings,
                            modifier = Modifier.padding(innerPadding),
                            onRefresh = { vm.refreshAll(silent = false) },
                            onOpenDevices = { vm.selectTab(MainTab.DEVICES) },
                            onOpenSettings = { vm.selectTab(MainTab.SETTINGS) },
                            onReboot = vm::rebootRouter,
                            onRunSpeedTest = vm::runSpeedTest,
                        )
                        MainTab.DEVICES -> DevicesScreen(
                            state = state,
                            strings = strings,
                            modifier = Modifier.padding(innerPadding),
                            onRefresh = { vm.refreshAll(silent = false) },
                            onToggleBlock = vm::setDeviceBlocked,
                            onUnblockMac = vm::unblockByMac,
                            onSaveNickname = vm::saveNickname,
                            onDismissNewAlert = vm::dismissNewDeviceAlert,
                        )
                        MainTab.SECURITY -> SecurityScreen(
                            state = state,
                            strings = strings,
                            modifier = Modifier.padding(innerPadding),
                            onBlockUrl = vm::blockUrl,
                            onUnblockUrl = vm::unblockUrl,
                            onRunSpeedTest = vm::runSpeedTest,
                        )
                        MainTab.SCHEDULES -> SchedulesScreen(
                            devices = state.devices,
                            schedules = schedules,
                            strings = strings,
                            modifier = Modifier.padding(innerPadding),
                            onAddSchedule = vm::addSchedule,
                            onAddRebootSchedule = vm::addDailyRebootSchedule,
                            onToggleSchedule = vm::toggleSchedule,
                            onDeleteSchedule = vm::deleteSchedule,
                        )
                        MainTab.SETTINGS -> SettingsScreen(
                            state = state,
                            strings = strings,
                            scope = scope,
                            modifier = Modifier.padding(innerPadding),
                            onThemeModeChange = vm::setThemeMode,
                            onToggleAlerts = vm::setNewDeviceAlertsEnabled,
                            onSwitchProfile = vm::switchToProfile,
                            onDeleteProfile = vm::deleteProfile,
                            onSaveWifi = vm::updateWifiSettings,
                            onExportBackup = { vm.exportBackupJson() },
                            onImportBackup = vm::importBackupJson,
                            onOpenWebMode = vm::openWebMode,
                            onLogout = vm::logout,
                        )
                    }
                }
            }
        }
    }
}
