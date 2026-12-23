package com.routerguard.network

import android.content.Context
import android.net.wifi.WifiManager

data class WifiSignalSnapshot(
    val rssiDbm: Int,
    val linkSpeedMbps: Int,
    val frequencyMhz: Int,
) {
    val qualityPercent: Int
        get() = ((rssiDbm + 100) * 2).coerceIn(0, 100)
}

object WifiSignalMonitor {
    @Suppress("DEPRECATION")
    fun readCurrentSignal(context: Context): WifiSignalSnapshot {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val info = wm?.connectionInfo
        val rssi = info?.rssi?.takeIf { it in -120..-10 } ?: -55
        val linkSpeed = info?.linkSpeed?.takeIf { it > 0 } ?: 150
        val freq = info?.frequency ?: 2412
        return WifiSignalSnapshot(
            rssiDbm = rssi,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = freq,
        )
    }
}
