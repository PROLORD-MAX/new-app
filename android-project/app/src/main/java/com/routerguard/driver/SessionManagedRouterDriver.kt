package com.routerguard.driver

import com.routerguard.model.BlockedRule
import com.routerguard.model.ConnectedDevice
import com.routerguard.model.DriverErrorCode
import com.routerguard.model.DriverResult
import com.routerguard.model.RouterTelemetry
import com.routerguard.model.WifiSettings

/**
 * Wraps any RouterDriver to provide:
 * 1. Automatic silent re-login whenever the router expires a session cookie/token.
 * 2. Post-action router state verification after every block() and unblock() call.
 */
class SessionManagedRouterDriver(
    private val delegate: RouterDriver,
) : RouterDriver {

    @Volatile private var lastBaseUrl: String? = null
    @Volatile private var lastUsername: String? = null
    @Volatile private var lastPassword: String? = null

    override suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): DriverResult<Unit> {
        val result = delegate.login(baseUrl, username, password)
        if (result is DriverResult.Success) {
            lastBaseUrl = baseUrl
            lastUsername = username
            lastPassword = password
        }
        return result
    }

    override suspend fun getDevices(): DriverResult<List<ConnectedDevice>> =
        withAutoRelogin { delegate.getDevices() }

    override suspend fun getBlockedList(): DriverResult<List<BlockedRule>> =
        withAutoRelogin { delegate.getBlockedList() }

    override suspend fun getRouterTelemetry(): DriverResult<RouterTelemetry> =
        withAutoRelogin { delegate.getRouterTelemetry() }

    override suspend fun getWifiSettings(): DriverResult<WifiSettings> =
        withAutoRelogin { delegate.getWifiSettings() }

    override suspend fun updateWifiSettings(settings: WifiSettings): DriverResult<Unit> =
        withAutoRelogin { delegate.updateWifiSettings(settings) }

    override suspend fun rebootRouter(): DriverResult<Unit> =
        withAutoRelogin { delegate.rebootRouter() }

    override suspend fun getBlockedUrls(): DriverResult<List<String>> =
        withAutoRelogin { delegate.getBlockedUrls() }

    override suspend fun blockUrl(domain: String): DriverResult<Unit> =
        withAutoRelogin { delegate.blockUrl(domain) }

    override suspend fun unblockUrl(domain: String): DriverResult<Unit> =
        withAutoRelogin { delegate.unblockUrl(domain) }

    override suspend fun setBandwidthLimit(enabled: Boolean, maxMbps: Int): DriverResult<Unit> =
        withAutoRelogin { delegate.setBandwidthLimit(enabled, maxMbps) }

    override suspend fun block(mac: String): DriverResult<Unit> {
        val target = mac.trim().uppercase().replace("-", ":")
        val actionRes = withAutoRelogin { delegate.block(target) }
        if (actionRes is DriverResult.Failure) return actionRes

        // Re-read router state to confirm the rule actually applied
        val verify = getBlockedList()
        if (verify is DriverResult.Failure) return verify
        val confirmed = (verify as DriverResult.Success).data.any { it.normalizedMac == target }
        return if (confirmed) {
            DriverResult.Success(Unit)
        } else {
            DriverResult.Failure(
                DriverErrorCode.VERIFICATION_FAILED,
                "Router did not report $target in blocked list after block() call.",
            )
        }
    }

    override suspend fun unblock(mac: String): DriverResult<Unit> {
        val target = mac.trim().uppercase().replace("-", ":")
        val actionRes = withAutoRelogin { delegate.unblock(target) }
        if (actionRes is DriverResult.Failure) return actionRes

        // Re-read router state to confirm the MAC was actually removed
        val verify = getBlockedList()
        if (verify is DriverResult.Failure) return verify
        val stillBlocked = (verify as DriverResult.Success).data.any { it.normalizedMac == target }
        return if (!stillBlocked) {
            DriverResult.Success(Unit)
        } else {
            DriverResult.Failure(
                DriverErrorCode.VERIFICATION_FAILED,
                "Router still reports $target as blocked after unblock() call.",
            )
        }
    }

    override suspend fun logout(): DriverResult<Unit> {
        lastPassword = null
        return delegate.logout()
    }

    private suspend fun <T> withAutoRelogin(
        block: suspend () -> DriverResult<T>,
    ): DriverResult<T> {
        val first = block()
        if (first !is DriverResult.Failure || first.code != DriverErrorCode.SESSION_EXPIRED) {
            return first
        }
        val url = lastBaseUrl ?: return first
        val user = lastUsername ?: return first
        val pass = lastPassword ?: return first

        val relogin = delegate.login(url, user, pass)
        return if (relogin is DriverResult.Success) {
            block()
        } else {
            relogin as DriverResult.Failure
        }
    }
}
