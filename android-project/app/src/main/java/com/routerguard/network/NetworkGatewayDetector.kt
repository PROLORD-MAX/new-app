package com.routerguard.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.InetAddress
import java.nio.ByteOrder

object NetworkGatewayDetector {
    const val DEFAULT_GATEWAY = "192.168.0.1"

    /**
     * Auto-detects the current Wi-Fi router gateway IP using LinkProperties (preferred on API 26+)
     * with fallback to WifiManager.dhcpInfo, and finally 192.168.0.1 (ZLT S50 default).
     */
    fun detectGatewayIp(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm != null) {
            val activeNetwork = cm.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                val linkProps = cm.getLinkProperties(activeNetwork)
                val gateway = linkProps?.routes
                    ?.firstOrNull { route ->
                        route.isDefaultRoute && route.gateway is Inet4Address && !route.gateway!!.isAnyLocalAddress
                    }
                    ?.gateway
                    ?.hostAddress
                if (!gateway.isNullOrBlank() && isPrivateIpv4(gateway)) {
                    return gateway
                }
            }
        }

        @Suppress("DEPRECATION")
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val rawGateway = wifiManager?.dhcpInfo?.gateway ?: 0
        if (rawGateway != 0) {
            val ip = intToIpv4(rawGateway)
            if (isPrivateIpv4(ip)) return ip
        }

        return DEFAULT_GATEWAY
    }

    /**
     * Detects this phone's own local Wi-Fi IPv4 address so we can mark it as "This device"
     * and block accidental self-blocking even when Android hides the hardware MAC address.
     */
    fun detectLocalDeviceIp(context: Context): String? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            val linkProps = cm.getLinkProperties(activeNetwork)
            val ipv4 = linkProps?.linkAddresses
                ?.map { it.address }
                ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
            if (!ipv4.isNullOrBlank()) return ipv4
        }

        @Suppress("DEPRECATION")
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val rawIp = wifiManager?.dhcpInfo?.ipAddress ?: 0
        return if (rawIp != 0) intToIpv4(rawIp) else null
    }

    /**
     * Enforces RFC 1918 private IPv4 ranges ONLY:
     *  - 192.168.0.0/16
     *  - 10.0.0.0/8
     *  - 172.16.0.0/12 (172.16.0.0 – 172.31.255.255)
     */
    fun isPrivateIpv4(host: String): Boolean {
        val clean = host.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
            .substringBefore(":")
        val parts = clean.split(".")
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false

        return when {
            octets[0] == 192 && octets[1] == 168 -> true
            octets[0] == 10 -> true
            octets[0] == 172 && octets[1] in 16..31 -> true
            else -> false
        }
    }

    fun normalizeBaseUrl(rawInput: String): String {
        val trimmed = rawInput.trim().trimEnd('/')
        val hasScheme = trimmed.startsWith("http://") || trimmed.startsWith("https://")
        return if (hasScheme) trimmed else "http://$trimmed"
    }

    private fun intToIpv4(ipInt: Int): String {
        val ordered = if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN) {
            ipInt
        } else {
            Integer.reverseBytes(ipInt)
        }
        val bytes = byteArrayOf(
            (ordered and 0xFF).toByte(),
            (ordered shr 8 and 0xFF).toByte(),
            (ordered shr 16 and 0xFF).toByte(),
            (ordered shr 24 and 0xFF).toByte(),
        )
        return InetAddress.getByAddress(bytes).hostAddress ?: DEFAULT_GATEWAY
    }
}
