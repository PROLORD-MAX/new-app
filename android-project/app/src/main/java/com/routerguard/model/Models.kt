package com.routerguard.model

enum class RouterModel(val displayName: String, val ispHint: String, val defaultIp: String) {
    ZLT_S50("ZLT S50 (Tozed 4G CPE)", "Etisalat Egypt · Demo-Webs", "192.168.0.1"),
    ZTE_ZXHN_H188A("ZTE ZXHN H188A (V1 & V2)", "WE / Vodafone / Etisalat", "192.168.1.1"),
    HUAWEI_HG8145V5("Huawei HG8145V5", "WE / Vodafone / Orange / Etisalat", "192.168.1.1"),
    TPLINK_ARCHER_C6("TP-Link Archer C6", "Universal / Dual-Band", "192.168.0.1"),
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ConnectionType {
    WIFI_24,
    WIFI_5,
    LAN,
    UNKNOWN,
}

enum class DeviceCategory {
    PHONE,
    LAPTOP,
    TABLET,
    TV,
    CONSOLE,
    IOT,
    UNKNOWN,
}

enum class DeviceStatus {
    ONLINE,
    BLOCKED,
    OFFLINE,
}

enum class BlockMechanism {
    PARENTAL_CONTROL,
    MAC_BLACKLIST,
    DEVICE_BLOCK,
}

enum class ScheduleType {
    BLOCK_DEVICE,
    DAILY_REBOOT,
}

data class ConnectedDevice(
    val mac: String,
    val ip: String,
    val hostname: String,
    val nickname: String? = null,
    val manufacturer: String,
    val connectionType: ConnectionType,
    val isOnline: Boolean,
    val isBlocked: Boolean,
    val isThisDevice: Boolean = false,
    val connectTime: String? = null,
    val isNewAlert: Boolean = false,
    val category: DeviceCategory = DeviceCategory.UNKNOWN,
) {
    val normalizedMac: String get() = mac.trim().uppercase()

    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: hostname.takeIf { it.isNotBlank() && it != "*" }
            ?: manufacturer.takeIf { it != "Unknown" }
            ?: normalizedMac

    val status: DeviceStatus
        get() = when {
            isBlocked -> DeviceStatus.BLOCKED
            isOnline -> DeviceStatus.ONLINE
            else -> DeviceStatus.OFFLINE
        }
}

data class BlockedRule(
    val mac: String,
    val ruleId: String? = null,
    val label: String? = null,
    val mechanism: BlockMechanism = BlockMechanism.MAC_BLACKLIST,
) {
    val normalizedMac: String get() = mac.trim().uppercase()
}

data class SavedRouterProfile(
    val id: String,
    val label: String,
    val routerIp: String,
    val username: String,
    val password: String,
    val model: RouterModel,
    val rememberMe: Boolean = true,
)

data class RouterTelemetry(
    val isOnline: Boolean = true,
    val firmwareVersion: String = "",
    val wifiSsid: String = "",
    val wifi24Enabled: Boolean = true,
    val wifi5Enabled: Boolean = true,
    val wifiHidden: Boolean = false,
    val encryptionType: String = "WPA2-PSK",
    val wpsEnabled: Boolean = false,
    val wanRxBytes: Long = 0L,
    val wanTxBytes: Long = 0L,
    val lineDownMbps: Double? = null, // VDSL sync down or LTE estimate
    val lineUpMbps: Double? = null,   // VDSL sync up
    val lteRsrpDbm: Int? = null,      // ZLT S50 4G signal strength
    val lteNetworkType: String? = null, // "4G LTE", "VDSL2"
    val supportsUrlFilter: Boolean = true,
    val supportsBandwidthLimit: Boolean = false,
    val bandwidthLimitEnabled: Boolean = false,
    val bandwidthLimitMbps: Int = 0,
)

data class TrafficSample(
    val timestampMs: Long,
    val downloadKbps: Double,
    val uploadKbps: Double,
)

data class WifiSettings(
    val ssid: String,
    val password: String = "",
    val hidden: Boolean = false,
    val band24Enabled: Boolean = true,
    val band5Enabled: Boolean = true,
    val channel: String = "Auto",
    val encryption: String = "WPA2-PSK",
)

data class SpeedTestResult(
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val pingMs: Int = 0,
    val completedAt: String? = null,
)

data class SecurityAuditItem(
    val id: String,
    val isSafe: Boolean,
    val detail: String,
)

enum class DriverErrorCode {
    WRONG_PASSWORD,
    ROUTER_UNREACHABLE,
    SESSION_ALREADY_ACTIVE,
    SESSION_EXPIRED,
    NON_PRIVATE_IP,
    WHITELIST_MODE_DETECTED,
    VERIFICATION_FAILED,
    UNSUPPORTED_FEATURE,
    PARSE_ERROR,
    UNKNOWN,
}

sealed class DriverResult<out T> {
    data class Success<T>(val data: T) : DriverResult<T>()
    data class Failure(
        val code: DriverErrorCode,
        val detail: String = "",
    ) : DriverResult<Nothing>()
}

data class HttpLogEntry(
    val id: Long,
    val timestamp: String,
    val method: String,
    val url: String,
    val requestHeaders: String,
    val requestBody: String,
    val statusCode: Int,
    val durationMs: Long,
    val responseBodySnippet: String,
)
