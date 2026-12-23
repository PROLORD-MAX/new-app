package com.routerguard.driver

import com.routerguard.model.BlockedRule
import com.routerguard.model.ConnectedDevice
import com.routerguard.model.DriverErrorCode
import com.routerguard.model.DriverResult
import com.routerguard.model.RouterTelemetry
import com.routerguard.model.WifiSettings

/**
 * Unified contract implemented by every ISP / home router driver.
 * All calls run on Dispatchers.IO and talk strictly to the local gateway IP.
 */
interface RouterDriver {
    suspend fun login(baseUrl: String, username: String, password: String): DriverResult<Unit>
    suspend fun getDevices(): DriverResult<List<ConnectedDevice>>
    suspend fun getBlockedList(): DriverResult<List<BlockedRule>>
    suspend fun block(mac: String): DriverResult<Unit>
    suspend fun unblock(mac: String): DriverResult<Unit>
    suspend fun logout(): DriverResult<Unit>

    // Extended router controls (with safe defaults when a firmware does not expose an endpoint)
    suspend fun getRouterTelemetry(): DriverResult<RouterTelemetry> =
        DriverResult.Success(RouterTelemetry())

    suspend fun getWifiSettings(): DriverResult<WifiSettings> =
        DriverResult.Failure(DriverErrorCode.UNSUPPORTED_FEATURE)

    suspend fun updateWifiSettings(settings: WifiSettings): DriverResult<Unit> =
        DriverResult.Failure(DriverErrorCode.UNSUPPORTED_FEATURE)

    suspend fun rebootRouter(): DriverResult<Unit> =
        DriverResult.Failure(DriverErrorCode.UNSUPPORTED_FEATURE)

    suspend fun getBlockedUrls(): DriverResult<List<String>> =
        DriverResult.Success(emptyList())

    suspend fun blockUrl(domain: String): DriverResult<Unit> =
        DriverResult.Failure(DriverErrorCode.UNSUPPORTED_FEATURE)

    suspend fun unblockUrl(domain: String): DriverResult<Unit> =
        DriverResult.Failure(DriverErrorCode.UNSUPPORTED_FEATURE)

    suspend fun setBandwidthLimit(enabled: Boolean, maxMbps: Int): DriverResult<Unit> =
        DriverResult.Failure(DriverErrorCode.UNSUPPORTED_FEATURE)
}
