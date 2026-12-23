package com.routerguard.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.routerguard.RouterGuardApp
import com.routerguard.data.BackupManager
import com.routerguard.data.BlockScheduleEntity
import com.routerguard.data.DeviceNicknameEntity
import com.routerguard.data.KnownDeviceEntity
import com.routerguard.data.OuiDatabase
import com.routerguard.driver.RouterDriver
import com.routerguard.driver.RouterDriverFactory
import com.routerguard.model.BlockedRule
import com.routerguard.model.ConnectedDevice
import com.routerguard.model.ConnectionType
import com.routerguard.model.DriverErrorCode
import com.routerguard.model.DriverResult
import com.routerguard.model.HttpLogEntry
import com.routerguard.model.RouterModel
import com.routerguard.model.RouterTelemetry
import com.routerguard.model.SavedRouterProfile
import com.routerguard.model.ScheduleType
import com.routerguard.model.SecurityAuditItem
import com.routerguard.model.SpeedTestResult
import com.routerguard.model.ThemeMode
import com.routerguard.model.TrafficSample
import com.routerguard.model.WifiSettings
import com.routerguard.network.NetworkGatewayDetector
import com.routerguard.network.SpeedTestService
import com.routerguard.network.WifiSignalMonitor
import com.routerguard.ui.AppLanguage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class MainTab { DASHBOARD, DEVICES, SECURITY, SCHEDULES, SETTINGS }

data class RouterGuardUiState(
    val language: AppLanguage = AppLanguage.AR,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val routerIp: String = NetworkGatewayDetector.DEFAULT_GATEWAY,
    val selectedModel: RouterModel = RouterModel.ZLT_S50,
    val username: String = "admin",
    val password: String = "", // Always entered by the user; never hardcoded
    val rememberMe: Boolean = true,
    val savedProfiles: List<SavedRouterProfile> = emptyList(),
    val isLoggedIn: Boolean = false,
    val showWebMode: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val busyMac: String? = null,
    val activeTab: MainTab = MainTab.DASHBOARD,
    val devices: List<ConnectedDevice> = emptyList(),
    val blockedRules: List<BlockedRule> = emptyList(),
    val blockedUrls: List<String> = emptyList(),
    val telemetry: RouterTelemetry = RouterTelemetry(),
    val trafficHistory: List<TrafficSample> = emptyList(),
    val wifiSignalDbm: Int = -52,
    val wifiLinkSpeedMbps: Int = 150,
    val newDeviceAlert: ConnectedDevice? = null,
    val newDeviceAlertsEnabled: Boolean = true,
    val isRunningSpeedTest: Boolean = false,
    val speedTestPhase: String = "",
    val speedTestLiveMbps: Double = 0.0,
    val speedTestResult: SpeedTestResult? = null,
    val statusMessage: String? = null,
    val errorCode: DriverErrorCode? = null,
    val showDebugLog: Boolean = false,
    val localPhoneIp: String? = null,
    val secondsToNextRefresh: Int = 30,
) {
    val securityAudit: List<SecurityAuditItem>
        get() {
            val enc = telemetry.encryptionType.uppercase()
            val strongEnc = enc.contains("WPA2") || enc.contains("WPA3") || enc.contains("AES")
            val nonDefaultPass = password.length >= 8 &&
                !password.equals("admin", ignoreCase = true) &&
                !password.equals("12345678", ignoreCase = true)
            return listOf(
                SecurityAuditItem("encryption", strongEnc, telemetry.encryptionType.ifBlank { "WPA2-PSK" }),
                SecurityAuditItem("wps", !telemetry.wpsEnabled, if (telemetry.wpsEnabled) "WPS On" else "WPS Off"),
                SecurityAuditItem("password", nonDefaultPass, if (nonDefaultPass) "Strong" else "Weak / Default"),
            )
        }
}

class RouterGuardViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RouterGuardApp
    private val nicknameDao = app.database.nicknameDao()
    private val knownDeviceDao = app.database.knownDeviceDao()
    private val scheduleDao = app.database.scheduleDao()
    private val credStore = app.credentialStore

    private var activeDriver: RouterDriver? = null
    private var autoRefreshJob: Job? = null
    private var trafficPollJob: Job? = null
    private var lastRxBytes: Long = -1L
    private var lastTxBytes: Long = -1L
    private var lastTrafficTs: Long = 0L
    private var cachedNicknames: Map<String, String> = emptyMap()

    private val _uiState = MutableStateFlow(RouterGuardUiState())
    val uiState: StateFlow<RouterGuardUiState> = _uiState.asStateFlow()

    val schedules: StateFlow<List<BlockScheduleEntity>> = scheduleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val httpLogs: StateFlow<List<HttpLogEntry>> = app.debugLogger.logs

    init {
        val detectedGateway = NetworkGatewayDetector.detectGatewayIp(app)
        val localIp = NetworkGatewayDetector.detectLocalDeviceIp(app)
        val profiles = credStore.loadAllProfiles()
        val active = credStore.getActiveProfile()
        val signal = WifiSignalMonitor.readCurrentSignal(app)

        _uiState.update {
            it.copy(
                themeMode = credStore.getThemeMode(),
                newDeviceAlertsEnabled = credStore.isNewDeviceAlertsEnabled(),
                savedProfiles = profiles,
                routerIp = active?.routerIp ?: detectedGateway,
                username = active?.username ?: "admin",
                password = active?.password ?: "",
                selectedModel = active?.model ?: RouterModel.ZLT_S50,
                rememberMe = active?.rememberMe ?: true,
                localPhoneIp = localIp,
                wifiSignalDbm = signal.rssiDbm,
                wifiLinkSpeedMbps = signal.linkSpeedMbps,
            )
        }

        viewModelScope.launch {
            nicknameDao.observeAll().collect { list ->
                cachedNicknames = list.associate { it.mac.uppercase() to it.nickname }
                _uiState.update { state ->
                    state.copy(
                        devices = state.devices.map { d ->
                            d.copy(nickname = cachedNicknames[d.normalizedMac])
                        }
                    )
                }
            }
        }
    }

    fun toggleLanguage() = _uiState.update {
        it.copy(language = if (it.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR)
    }

    fun setThemeMode(mode: ThemeMode) {
        credStore.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setNewDeviceAlertsEnabled(enabled: Boolean) {
        credStore.setNewDeviceAlertsEnabled(enabled)
        _uiState.update { it.copy(newDeviceAlertsEnabled = enabled) }
    }

    fun updateRouterIp(value: String) = _uiState.update { it.copy(routerIp = value, errorCode = null) }
    fun updateUsername(value: String) = _uiState.update { it.copy(username = value, errorCode = null) }
    fun updatePassword(value: String) = _uiState.update { it.copy(password = value, errorCode = null) }
    fun updateRememberMe(value: Boolean) = _uiState.update { it.copy(rememberMe = value) }

    fun selectModel(model: RouterModel) = _uiState.update {
        val updatedIp = if (it.routerIp == "192.168.0.1" || it.routerIp == "192.168.1.1") {
            model.defaultIp
        } else {
            it.routerIp
        }
        it.copy(selectedModel = model, routerIp = updatedIp, errorCode = null)
    }

    fun selectTab(tab: MainTab) = _uiState.update { it.copy(activeTab = tab, statusMessage = null) }
    fun openDebugLog() = _uiState.update { it.copy(showDebugLog = true) }
    fun closeDebugLog() = _uiState.update { it.copy(showDebugLog = false) }
    fun dismissNewDeviceAlert() = _uiState.update { it.copy(newDeviceAlert = null) }
    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    fun openWebMode() {
        if (!NetworkGatewayDetector.isPrivateIpv4(_uiState.value.routerIp)) {
            _uiState.update { it.copy(errorCode = DriverErrorCode.NON_PRIVATE_IP) }
            return
        }
        _uiState.update { it.copy(showWebMode = true, errorCode = null) }
    }

    fun closeWebMode() = _uiState.update { it.copy(showWebMode = false) }

    fun switchToProfile(profile: SavedRouterProfile) {
        credStore.setActiveProfileId(profile.id)
        autoRefreshJob?.cancel()
        trafficPollJob?.cancel()
        _uiState.update {
            it.copy(
                routerIp = profile.routerIp,
                username = profile.username,
                password = profile.password,
                selectedModel = profile.model,
                rememberMe = profile.rememberMe,
                isLoggedIn = false,
                devices = emptyList(),
                trafficHistory = emptyList(),
                errorCode = null,
            )
        }
        if (profile.password.isNotBlank()) {
            login()
        }
    }

    fun deleteProfile(id: String) {
        credStore.deleteProfile(id)
        _uiState.update { it.copy(savedProfiles = credStore.loadAllProfiles()) }
    }

    fun login() {
        val state = _uiState.value
        if (!NetworkGatewayDetector.isPrivateIpv4(state.routerIp)) {
            _uiState.update { it.copy(errorCode = DriverErrorCode.NON_PRIVATE_IP) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorCode = null, statusMessage = null) }
            val driver = RouterDriverFactory.create(state.selectedModel, app.httpClient, app.cookieJar)
            val baseUrl = NetworkGatewayDetector.normalizeBaseUrl(state.routerIp)

            when (val res = driver.login(baseUrl, state.username.trim(), state.password)) {
                is DriverResult.Success -> {
                    activeDriver = driver
                    val profile = SavedRouterProfile(
                        id = UUID.randomUUID().toString(),
                        label = state.selectedModel.displayName,
                        routerIp = state.routerIp.trim(),
                        username = state.username.trim(),
                        password = state.password,
                        model = state.selectedModel,
                        rememberMe = state.rememberMe,
                    )
                    credStore.saveOrUpdateProfile(profile, setAsActive = true)
                    lastRxBytes = -1L
                    lastTxBytes = -1L
                    _uiState.update {
                        it.copy(
                            isLoggedIn = true,
                            showWebMode = false,
                            isLoading = false,
                            activeTab = MainTab.DASHBOARD,
                            savedProfiles = credStore.loadAllProfiles(),
                        )
                    }
                    refreshAll(silent = false)
                    startLoops()
                }
                is DriverResult.Failure -> {
                    _uiState.update { it.copy(isLoading = false, errorCode = res.code) }
                }
            }
        }
    }

    fun refreshAll(silent: Boolean = false) {
        val driver = activeDriver ?: return
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isRefreshing = true, errorCode = null) }

            val signal = WifiSignalMonitor.readCurrentSignal(app)
            val devicesRes = driver.getDevices()
            val blockedRes = driver.getBlockedList()
            val telemetryRes = driver.getRouterTelemetry()
            val urlsRes = driver.getBlockedUrls()

            when (devicesRes) {
                is DriverResult.Success -> {
                    val blockedList = (blockedRes as? DriverResult.Success)?.data.orEmpty()
                    val blockedSet = blockedList.map { it.normalizedMac }.toSet()
                    val ownIp = NetworkGatewayDetector.detectLocalDeviceIp(app) ?: _uiState.value.localPhoneIp

                    val knownMacs = knownDeviceDao.getAllKnownMacs().map { it.uppercase() }.toSet()
                    val firstNew = if (knownMacs.isNotEmpty() && _uiState.value.newDeviceAlertsEnabled) {
                        devicesRes.data.firstOrNull { it.normalizedMac !in knownMacs }
                    } else {
                        null
                    }
                    knownDeviceDao.insertAll(
                        devicesRes.data.map { KnownDeviceEntity(mac = it.normalizedMac, lastHostname = it.hostname) }
                    )

                    val enriched = devicesRes.data.map { d ->
                        d.copy(
                            nickname = cachedNicknames[d.normalizedMac],
                            isBlocked = d.normalizedMac in blockedSet || d.isBlocked,
                            isThisDevice = ownIp != null && d.ip == ownIp,
                            isNewAlert = firstNew?.normalizedMac == d.normalizedMac,
                        )
                    }.sortedWith(
                        compareByDescending<ConnectedDevice> { it.isThisDevice }
                            .thenByDescending { it.isOnline && !it.isBlocked }
                            .thenByDescending { it.isBlocked }
                            .thenBy { it.displayName.lowercase() }
                    )

                    val telemetry = (telemetryRes as? DriverResult.Success)?.data ?: _uiState.value.telemetry
                    appendTrafficSample(telemetry)

                    _uiState.update {
                        it.copy(
                            devices = enriched,
                            blockedRules = blockedList,
                            blockedUrls = (urlsRes as? DriverResult.Success)?.data ?: it.blockedUrls,
                            telemetry = telemetry,
                            wifiSignalDbm = signal.rssiDbm,
                            wifiLinkSpeedMbps = signal.linkSpeedMbps,
                            newDeviceAlert = firstNew ?: it.newDeviceAlert,
                            isRefreshing = false,
                            secondsToNextRefresh = 30,
                            localPhoneIp = ownIp,
                        )
                    }
                }
                is DriverResult.Failure -> {
                    _uiState.update { it.copy(isRefreshing = false, errorCode = devicesRes.code) }
                }
            }
        }
    }

    fun setDeviceBlocked(device: ConnectedDevice, shouldBlock: Boolean) {
        if (device.isThisDevice && shouldBlock) return
        val driver = activeDriver ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(busyMac = device.normalizedMac, errorCode = null) }
            val res = if (shouldBlock) driver.block(device.normalizedMac) else driver.unblock(device.normalizedMac)
            when (res) {
                is DriverResult.Success -> {
                    _uiState.update { it.copy(busyMac = null) }
                    refreshAll(silent = true)
                }
                is DriverResult.Failure -> {
                    _uiState.update { it.copy(busyMac = null, errorCode = res.code) }
                }
            }
        }
    }

    fun unblockByMac(mac: String) {
        val synthetic = ConnectedDevice(
            mac = mac,
            ip = "",
            hostname = "",
            manufacturer = OuiDatabase.lookupVendor(mac),
            connectionType = ConnectionType.UNKNOWN,
            isOnline = false,
            isBlocked = true,
            isThisDevice = false,
        )
        setDeviceBlocked(synthetic, shouldBlock = false)
    }

    fun updateWifiSettings(settings: WifiSettings) {
        val driver = activeDriver ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(errorCode = null, statusMessage = null) }
            when (val res = driver.updateWifiSettings(settings)) {
                is DriverResult.Success -> {
                    _uiState.update {
                        it.copy(
                            telemetry = it.telemetry.copy(
                                wifiSsid = settings.ssid,
                                wifiHidden = settings.hidden,
                            ),
                            statusMessage = "Wi-Fi settings updated",
                        )
                    }
                }
                is DriverResult.Failure -> _uiState.update { it.copy(errorCode = res.code) }
            }
        }
    }

    fun rebootRouter() {
        val driver = activeDriver ?: return
        viewModelScope.launch {
            when (val res = driver.rebootRouter()) {
                is DriverResult.Success -> _uiState.update {
                    it.copy(statusMessage = "Router is rebooting...")
                }
                is DriverResult.Failure -> _uiState.update { it.copy(errorCode = res.code) }
            }
        }
    }

    fun blockUrl(domain: String) {
        val driver = activeDriver ?: return
        if (domain.isBlank()) return
        viewModelScope.launch {
            when (val res = driver.blockUrl(domain)) {
                is DriverResult.Success -> refreshAll(silent = true)
                is DriverResult.Failure -> _uiState.update { it.copy(errorCode = res.code) }
            }
        }
    }

    fun unblockUrl(domain: String) {
        val driver = activeDriver ?: return
        viewModelScope.launch {
            when (val res = driver.unblockUrl(domain)) {
                is DriverResult.Success -> refreshAll(silent = true)
                is DriverResult.Failure -> _uiState.update { it.copy(errorCode = res.code) }
            }
        }
    }

    fun runSpeedTest() {
        if (_uiState.value.isRunningSpeedTest) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isRunningSpeedTest = true, speedTestPhase = "ping", speedTestLiveMbps = 0.0)
            }
            val result = SpeedTestService.runSpeedTest { phase, liveMbps, _ ->
                _uiState.update { it.copy(speedTestPhase = phase, speedTestLiveMbps = liveMbps) }
            }
            result.onSuccess { finalRes ->
                _uiState.update {
                    it.copy(
                        isRunningSpeedTest = false,
                        speedTestPhase = "done",
                        speedTestLiveMbps = finalRes.downloadMbps,
                        speedTestResult = finalRes,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(isRunningSpeedTest = false, errorCode = DriverErrorCode.ROUTER_UNREACHABLE)
                }
            }
        }
    }

    fun saveNickname(mac: String, nickname: String) {
        viewModelScope.launch {
            val cleanMac = mac.trim().uppercase()
            val trimmed = nickname.trim()
            if (trimmed.isEmpty()) nicknameDao.deleteByMac(cleanMac)
            else nicknameDao.upsert(DeviceNicknameEntity(mac = cleanMac, nickname = trimmed))
        }
    }

    fun addSchedule(
        device: ConnectedDevice,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ) {
        if (device.isThisDevice) return
        viewModelScope.launch {
            scheduleDao.upsert(
                BlockScheduleEntity(
                    type = ScheduleType.BLOCK_DEVICE.name,
                    mac = device.normalizedMac,
                    deviceLabel = device.displayName,
                    startHour = startHour,
                    startMinute = startMinute,
                    endHour = endHour,
                    endMinute = endMinute,
                    enabled = true,
                )
            )
        }
    }

    fun addDailyRebootSchedule(hour: Int, minute: Int) {
        viewModelScope.launch {
            scheduleDao.upsert(
                BlockScheduleEntity(
                    type = ScheduleType.DAILY_REBOOT.name,
                    mac = "ROUTER_REBOOT",
                    deviceLabel = _uiState.value.selectedModel.displayName,
                    startHour = hour,
                    startMinute = minute,
                    endHour = hour,
                    endMinute = minute,
                    enabled = true,
                )
            )
        }
    }

    fun toggleSchedule(id: Long, enabled: Boolean) {
        viewModelScope.launch { scheduleDao.setEnabled(id, enabled) }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch { scheduleDao.deleteById(id) }
    }

    suspend fun exportBackupJson(): String = BackupManager.exportJson(app.database, credStore)

    fun importBackupJson(raw: String) {
        viewModelScope.launch {
            val ok = BackupManager.importJson(raw, app.database, credStore)
            _uiState.update {
                it.copy(
                    savedProfiles = credStore.loadAllProfiles(),
                    statusMessage = if (ok) "Backup restored" else "Invalid backup JSON",
                )
            }
        }
    }

    fun clearHttpLogs() = app.debugLogger.clear()
    fun exportHttpLogs(): String = app.debugLogger.exportAsPlainText()

    fun logout() {
        autoRefreshJob?.cancel()
        trafficPollJob?.cancel()
        viewModelScope.launch {
            activeDriver?.logout()
            activeDriver = null
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    showWebMode = false,
                    devices = emptyList(),
                    blockedRules = emptyList(),
                    trafficHistory = emptyList(),
                    errorCode = null,
                )
            }
        }
    }

    private fun appendTrafficSample(telemetry: RouterTelemetry) {
        val now = System.currentTimeMillis()
        if (lastRxBytes >= 0 && lastTrafficTs > 0 && telemetry.wanRxBytes >= lastRxBytes) {
            val dtSec = ((now - lastTrafficTs) / 1000.0).coerceAtLeast(1.0)
            val dlKbps = ((telemetry.wanRxBytes - lastRxBytes) / 1024.0) / dtSec
            val ulKbps = ((telemetry.wanTxBytes - lastTxBytes).coerceAtLeast(0L) / 1024.0) / dtSec
            val sample = TrafficSample(now, dlKbps, ulKbps)
            _uiState.update { it.copy(trafficHistory = (it.trafficHistory + sample).takeLast(18)) }
        }
        lastRxBytes = telemetry.wanRxBytes
        lastTxBytes = telemetry.wanTxBytes
        lastTrafficTs = now
    }

    private fun startLoops() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (isActive && _uiState.value.isLoggedIn) {
                for (sec in 30 downTo 1) {
                    _uiState.update { it.copy(secondsToNextRefresh = sec) }
                    delay(1000L)
                    if (!_uiState.value.isLoggedIn) return@launch
                }
                refreshAll(silent = true)
            }
        }

        trafficPollJob?.cancel()
        trafficPollJob = viewModelScope.launch {
            while (isActive && _uiState.value.isLoggedIn) {
                delay(4000L)
                val driver = activeDriver ?: continue
                val res = driver.getRouterTelemetry()
                if (res is DriverResult.Success) {
                    appendTrafficSample(res.data)
                    val sig = WifiSignalMonitor.readCurrentSignal(app)
                    _uiState.update {
                        it.copy(
                            telemetry = res.data,
                            wifiSignalDbm = sig.rssiDbm,
                            wifiLinkSpeedMbps = sig.linkSpeedMbps,
                        )
                    }
                }
            }
        }
    }

    override fun onCleared() {
        autoRefreshJob?.cancel()
        trafficPollJob?.cancel()
        super.onCleared()
    }
}
