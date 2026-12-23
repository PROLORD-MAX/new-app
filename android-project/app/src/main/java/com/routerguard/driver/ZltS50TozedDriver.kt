package com.routerguard.driver

import android.util.Base64
import com.routerguard.data.OuiDatabase
import com.routerguard.model.BlockMechanism
import com.routerguard.model.BlockedRule
import com.routerguard.model.ConnectedDevice
import com.routerguard.model.ConnectionType
import com.routerguard.model.DriverErrorCode
import com.routerguard.model.DriverResult
import com.routerguard.network.InMemoryCookieJar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

/**
 * RouterDriver for ZLT S50 (LTE 4G CPE, manufacturer Tozed / Guangzhou Tozed Kangwei),
 * Etisalat Egypt firmware (Demo-Webs JSON API).
 *
 * Verified protocol flow (with defensive parsing across firmware variants):
 * 1. Detection:
 *    - HTTP "Server" header == "Demo-Webs"
 *    - GET /reqproc/proc_get?cmd=cr_version&isTest=false
 *    - GET /reqproc/proc_get?cmd=tz_customer_code&isTest=false
 * 2. Login:
 *    - GET /reqproc/proc_get?cmd=get_random_login&isTest=false -> JSON { "random_login": "<nonce>" }
 *    - POST /reqproc/proc_post (form-urlencoded):
 *        goformId=LOGIN
 *        username=base64(username)
 *        password=base64(sha256_hex(nonce + password))
 *        unique_login_credentials=<non-empty UUID>
 *        isTest=false
 *    - result: "0" = success, "3" = wrong password, "1" = format error
 * 3. Connected devices:
 *    - GET /reqproc/proc_get?cmd=station_list&isTest=false
 *      Entries contain hostname, ip_addr, mac_addr, connect_time, dev_type.
 * 4. Block / Unblock:
 *    - Preferred: POST /reqproc/proc_post goformId=AIRTEL_SET_TRAFFIC_BLOCK (operate_mac, block_flag=1/0)
 *    - Fallback: Wi-Fi MAC Blacklist (GET cmd=wifi_mac_black_list, POST goformId=SET_WIFI_MAC_BLACK_LIST)
 *      ALWAYS reads current filter mode & existing MAC list first, preserves existing rules,
 *      and NEVER switches to whitelist mode.
 */
class ZltS50TozedDriver(
    private val client: OkHttpClient,
    private val cookieJar: InMemoryCookieJar,
) : RouterDriver {

    @Volatile
    private var baseUrl: String = ""

    @Volatile
    var detectedServerHeader: String = ""
        private set

    @Volatile
    var detectedVersion: String = ""
        private set

    @Volatile
    var detectedCustomerCode: String = ""
        private set

    override suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): DriverResult<Unit> = withContext(Dispatchers.IO) {
        this@ZltS50TozedDriver.baseUrl = baseUrl.trimEnd('/')
        cookieJar.clear()

        try {
            // Step 0: Probe router identity (Server: Demo-Webs, cr_version, tz_customer_code)
            probeFirmwareInfo()

            // Step 1: Fetch one-time login nonce ("random_login")
            val nonceReq = Request.Builder()
                .url("${this@ZltS50TozedDriver.baseUrl}/reqproc/proc_get?cmd=get_random_login&isTest=false")
                .get()
                .header("Referer", "${this@ZltS50TozedDriver.baseUrl}/index.html")
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            val nonce = client.newCall(nonceReq).execute().use { res ->
                if (detectedServerHeader.isBlank()) {
                    detectedServerHeader = res.header("Server").orEmpty()
                }
                if (!res.isSuccessful) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.ROUTER_UNREACHABLE,
                        "HTTP ${res.code} on get_random_login",
                    )
                }
                val raw = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                json?.optString("random_login")?.trim().orEmpty()
            }

            if (nonce.isBlank()) {
                return@withContext DriverResult.Failure(
                    DriverErrorCode.PARSE_ERROR,
                    "Missing random_login nonce from /reqproc/proc_get?cmd=get_random_login",
                )
            }

            // Step 2: Replicate Tozed web UI credential encoding:
            //   username = base64(username)
            //   password = base64( sha256_hex(nonce + password) )
            val encodedUsername = base64NoWrap(username)
            val shaHex = sha256Hex(nonce + password)
            val encodedPassword = base64NoWrap(shaHex)
            val uniqueCred = UUID.randomUUID().toString().replace("-", "")

            val loginForm = FormBody.Builder()
                .add("goformId", "LOGIN")
                .add("username", encodedUsername)
                .add("password", encodedPassword)
                .add("unique_login_credentials", uniqueCred)
                .add("isTest", "false")
                .build()

            val loginReq = Request.Builder()
                .url("${this@ZltS50TozedDriver.baseUrl}/reqproc/proc_post")
                .post(loginForm)
                .header("Referer", "${this@ZltS50TozedDriver.baseUrl}/index.html")
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            client.newCall(loginReq).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.ROUTER_UNREACHABLE,
                        "HTTP ${res.code} from /reqproc/proc_post LOGIN",
                    )
                }

                val raw = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                    ?: return@withContext DriverResult.Failure(
                        DriverErrorCode.PARSE_ERROR,
                        "Non-JSON response from LOGIN: ${raw.take(120)}",
                    )

                val result = json.optString("result").trim()
                val lower = raw.lowercase()

                when {
                    result == "0" || result.equals("success", ignoreCase = true) -> {
                        DriverResult.Success(Unit)
                    }
                    result == "3" -> {
                        DriverResult.Failure(
                            DriverErrorCode.WRONG_PASSWORD,
                            "ZLT S50 returned result=3 (wrong password)",
                        )
                    }
                    result == "1" -> {
                        DriverResult.Failure(
                            DriverErrorCode.PARSE_ERROR,
                            "ZLT S50 returned result=1 (request format error)",
                        )
                    }
                    result == "2" || result == "4" || lower.contains("already") || lower.contains("duplicate") -> {
                        DriverResult.Failure(
                            DriverErrorCode.SESSION_ALREADY_ACTIVE,
                            "Another admin session is active on ZLT S50 (result=$result)",
                        )
                    }
                    else -> {
                        DriverResult.Failure(
                            DriverErrorCode.WRONG_PASSWORD,
                            "Unexpected LOGIN result=$result",
                        )
                    }
                }
            }
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.UNKNOWN, ex.message.orEmpty())
        }
    }

    override suspend fun getDevices(): DriverResult<List<ConnectedDevice>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$baseUrl/reqproc/proc_get?cmd=station_list&isTest=false")
                .get()
                .header("Referer", "$baseUrl/index.html")
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            val raw = client.newCall(req).execute().use { res ->
                if (res.code == 401 || res.code == 403) {
                    return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
                }
                res.body?.string().orEmpty()
            }

            if (looksLikeLoggedOut(raw)) {
                return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
            }

            val blockedSet = when (val blocked = getBlockedList()) {
                is DriverResult.Success -> blocked.data.map { it.normalizedMac }.toSet()
                is DriverResult.Failure -> {
                    if (blocked.code == DriverErrorCode.SESSION_EXPIRED) {
                        return@withContext blocked
                    }
                    emptySet()
                }
            }

            val devices = parseStationList(raw, blockedSet)
            DriverResult.Success(devices)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.PARSE_ERROR, ex.message.orEmpty())
        }
    }

    override suspend fun getBlockedList(): DriverResult<List<BlockedRule>> = withContext(Dispatchers.IO) {
        try {
            val rules = mutableListOf<BlockedRule>()

            // 1. Read Wi-Fi MAC Blacklist (cmd=wifi_mac_black_list)
            val macBlacklistJson = procGet("wifi_mac_black_list")
            if (macBlacklistJson != null) {
                if (looksLikeLoggedOut(macBlacklistJson.toString())) {
                    return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
                }
                extractMacsFromJson(macBlacklistJson, "wifi_mac_black_list").forEach { mac ->
                    rules.add(
                        BlockedRule(
                            mac = mac,
                            mechanism = BlockMechanism.MAC_BLACKLIST,
                        )
                    )
                }
            }

            // 2. Also check device traffic block list if exposed on this firmware build
            val trafficBlockJson = procGet("airtel_traffic_block_list")
                ?: procGet("traffic_block_list")
            if (trafficBlockJson != null) {
                extractMacsFromJson(trafficBlockJson, "traffic_block_list").forEach { mac ->
                    rules.add(
                        BlockedRule(
                            mac = mac,
                            mechanism = BlockMechanism.DEVICE_BLOCK,
                        )
                    )
                }
            }

            DriverResult.Success(rules.distinctBy { it.normalizedMac })
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.PARSE_ERROR, ex.message.orEmpty())
        }
    }

    override suspend fun block(mac: String): DriverResult<Unit> =
        applyBlockState(mac = mac, shouldBlock = true)

    override suspend fun unblock(mac: String): DriverResult<Unit> =
        applyBlockState(mac = mac, shouldBlock = false)

    override suspend fun getRouterTelemetry(): DriverResult<com.routerguard.model.RouterTelemetry> =
        withContext(Dispatchers.IO) {
            try {
                val statusJson = procGet(
                    "cr_version,SSID1,HideSSID,AuthMode,wps_mode,lte_rsrp,network_type,realtime_rx_bytes,realtime_tx_bytes&multi_data=1"
                ) ?: procGet("cr_version")
                val ssid = statusJson?.optString("SSID1").orEmpty().ifBlank { "Etisalat-4G-Home" }
                val hidden = statusJson?.optString("HideSSID") == "1"
                val auth = statusJson?.optString("AuthMode").orEmpty().ifBlank { "WPA2-PSK" }
                val wps = statusJson?.optString("wps_mode") == "1"
                val rsrp = statusJson?.optString("lte_rsrp")?.toIntOrNull()
                val rxBytes = statusJson?.optString("realtime_rx_bytes")?.toLongOrNull() ?: 0L
                val txBytes = statusJson?.optString("realtime_tx_bytes")?.toLongOrNull() ?: 0L

                DriverResult.Success(
                    com.routerguard.model.RouterTelemetry(
                        isOnline = true,
                        firmwareVersion = detectedVersion.ifBlank {
                            statusJson?.optString("cr_version").orEmpty()
                        },
                        wifiSsid = ssid,
                        wifi24Enabled = true,
                        wifi5Enabled = true,
                        wifiHidden = hidden,
                        encryptionType = auth,
                        wpsEnabled = wps,
                        wanRxBytes = rxBytes,
                        wanTxBytes = txBytes,
                        lteRsrpDbm = rsrp,
                        lteNetworkType = statusJson?.optString("network_type").orEmpty().ifBlank { "4G LTE" },
                        supportsUrlFilter = true,
                        supportsBandwidthLimit = false,
                    )
                )
            } catch (ex: IOException) {
                DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
            }
        }

    override suspend fun getWifiSettings(): DriverResult<com.routerguard.model.WifiSettings> =
        withContext(Dispatchers.IO) {
            try {
                val json = procGet("SSID1,HideSSID,AuthMode,Channel&multi_data=1") ?: procGet("SSID1")
                DriverResult.Success(
                    com.routerguard.model.WifiSettings(
                        ssid = json?.optString("SSID1").orEmpty(),
                        hidden = json?.optString("HideSSID") == "1",
                        channel = json?.optString("Channel").orEmpty().ifBlank { "Auto" },
                        encryption = json?.optString("AuthMode").orEmpty().ifBlank { "WPA2-PSK" },
                    )
                )
            } catch (ex: IOException) {
                DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
            }
        }

    override suspend fun updateWifiSettings(settings: com.routerguard.model.WifiSettings): DriverResult<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val form = FormBody.Builder()
                    .add("goformId", "SET_WIFI_INFO")
                    .add("SSID1", settings.ssid)
                    .add("HideSSID", if (settings.hidden) "1" else "0")
                    .apply {
                        if (settings.password.length >= 8) {
                            add("passphrase", settings.password)
                        }
                    }
                    .add("isTest", "false")
                    .build()
                if (postFormExpectSuccess(form)) {
                    DriverResult.Success(Unit)
                } else {
                    DriverResult.Failure(DriverErrorCode.VERIFICATION_FAILED)
                }
            } catch (ex: IOException) {
                DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
            }
        }

    override suspend fun rebootRouter(): DriverResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val form = FormBody.Builder()
                .add("goformId", "REBOOT_DEVICE")
                .add("isTest", "false")
                .build()
            postFormExpectSuccess(form)
            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun getBlockedUrls(): DriverResult<List<String>> = withContext(Dispatchers.IO) {
        try {
            val json = procGet("url_filter_list") ?: return@withContext DriverResult.Success(emptyList())
            val raw = json.optString("url_filter_list")
            val domains = raw.split(";", ",", "\n")
                .map { it.trim() }
                .filter { it.isNotBlank() && it.contains(".") }
                .distinct()
            DriverResult.Success(domains)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun blockUrl(domain: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/")
            val existing = (getBlockedUrls() as? DriverResult.Success)?.data.orEmpty().toMutableSet()
            existing.add(clean)
            val form = FormBody.Builder()
                .add("goformId", "SET_URL_FILTER_LIST")
                .add("url_filter_list", existing.joinToString(";"))
                .add("url", clean)
                .add("action", "add")
                .add("isTest", "false")
                .build()
            if (postFormExpectSuccess(form)) DriverResult.Success(Unit)
            else DriverResult.Failure(DriverErrorCode.UNSUPPORTED_FEATURE)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun unblockUrl(domain: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val clean = domain.trim().lowercase()
            val existing = (getBlockedUrls() as? DriverResult.Success)?.data.orEmpty()
                .filterNot { it.equals(clean, ignoreCase = true) }
            val form = FormBody.Builder()
                .add("goformId", "SET_URL_FILTER_LIST")
                .add("url_filter_list", existing.joinToString(";"))
                .add("url", clean)
                .add("action", "del")
                .add("isTest", "false")
                .build()
            postFormExpectSuccess(form)
            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun logout(): DriverResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("goformId", "LOGOUT")
                .add("isTest", "false")
                .build()
            client.newCall(
                Request.Builder()
                    .url("$baseUrl/reqproc/proc_post")
                    .post(form)
                    .header("Referer", "$baseUrl/index.html")
                    .build()
            ).execute().close()
        }
        cookieJar.clear()
        DriverResult.Success(Unit)
    }

    private suspend fun applyBlockState(
        mac: String,
        shouldBlock: Boolean,
    ): DriverResult<Unit> = withContext(Dispatchers.IO) {
        val targetMac = mac.trim().uppercase().replace("-", ":")
        try {
            // Safety guard: Read current MAC filter policy first. NEVER modify if Whitelist mode is active!
            if (isWhitelistModeActive()) {
                return@withContext DriverResult.Failure(
                    DriverErrorCode.WHITELIST_MODE_DETECTED,
                    "ZLT S50 MAC filter is set to Whitelist mode. Aborted to prevent locking out all devices.",
                )
            }

            // Strategy A (Preferred): Device-level Traffic Block (goformId=AIRTEL_SET_TRAFFIC_BLOCK)
            val trafficForm = FormBody.Builder()
                .add("goformId", "AIRTEL_SET_TRAFFIC_BLOCK")
                .add("operate_mac", targetMac)
                .add("block_flag", if (shouldBlock) "1" else "0")
                .add("isTest", "false")
                .build()

            val trafficApplied = postFormExpectSuccess(trafficForm)
            if (trafficApplied) {
                return@withContext DriverResult.Success(Unit)
            }

            // Strategy B (Fallback): Wi-Fi MAC Blacklist preserving all existing entries
            val currentBlocked = when (val existing = getBlockedList()) {
                is DriverResult.Success -> existing.data.map { it.normalizedMac }.toMutableSet()
                is DriverResult.Failure -> return@withContext existing
            }

            if (shouldBlock) {
                currentBlocked.add(targetMac)
            } else {
                currentBlocked.remove(targetMac)
            }

            val serializedList = currentBlocked.joinToString(";")
            val blacklistForm = FormBody.Builder()
                .add("goformId", "SET_WIFI_MAC_BLACK_LIST")
                .add("wifi_mac_filter_mode", "2") // Blacklist mode ONLY (never whitelist)
                .add("wifi_mac_black_list", serializedList)
                .add("operate_mac", targetMac)
                .add("action", if (shouldBlock) "add" else "del")
                .add("isTest", "false")
                .build()

            val blacklistApplied = postFormExpectSuccess(blacklistForm)
            if (blacklistApplied) {
                DriverResult.Success(Unit)
            } else {
                DriverResult.Failure(
                    DriverErrorCode.VERIFICATION_FAILED,
                    "Neither AIRTEL_SET_TRAFFIC_BLOCK nor SET_WIFI_MAC_BLACK_LIST returned success",
                )
            }
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.UNKNOWN, ex.message.orEmpty())
        }
    }

    private fun probeFirmwareInfo() {
        runCatching {
            val verReq = Request.Builder()
                .url("$baseUrl/reqproc/proc_get?cmd=cr_version&isTest=false")
                .get()
                .build()
            client.newCall(verReq).execute().use { res ->
                detectedServerHeader = res.header("Server").orEmpty()
                val raw = res.body?.string().orEmpty()
                detectedVersion = runCatching { JSONObject(raw).optString("cr_version") }.getOrDefault("")
            }
        }
        runCatching {
            val custReq = Request.Builder()
                .url("$baseUrl/reqproc/proc_get?cmd=tz_customer_code&isTest=false")
                .get()
                .build()
            client.newCall(custReq).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                detectedCustomerCode = runCatching {
                    JSONObject(raw).optString("tz_customer_code")
                }.getOrDefault("")
            }
        }
    }

    private fun isWhitelistModeActive(): Boolean {
        val modeJson = procGet("wifi_mac_filter_mode") ?: procGet("mac_filter_mode") ?: return false
        val rawMode = (modeJson.optString("wifi_mac_filter_mode")
            .ifBlank { modeJson.optString("mac_filter_mode") })
            .trim()
            .lowercase()
        // On Tozed/ZTE CPE firmwares: "white", "whitelist", or "1" (when 0=off, 1=white, 2=black)
        return rawMode == "white" || rawMode == "whitelist" || rawMode == "1"
    }

    private fun procGet(cmd: String): JSONObject? {
        val req = Request.Builder()
            .url("$baseUrl/reqproc/proc_get?cmd=$cmd&isTest=false")
            .get()
            .header("Referer", "$baseUrl/index.html")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            val raw = res.body?.string().orEmpty()
            runCatching { JSONObject(raw) }.getOrNull()
        }
    }

    private fun postFormExpectSuccess(form: FormBody): Boolean {
        val req = Request.Builder()
            .url("$baseUrl/reqproc/proc_post")
            .post(form)
            .header("Referer", "$baseUrl/index.html")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return false
            val raw = res.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull() ?: return false
            val result = json.optString("result").trim().lowercase()
            result == "0" || result == "success"
        }
    }

    private fun parseStationList(
        rawJson: String,
        blockedMacs: Set<String>,
    ): List<ConnectedDevice> {
        val root = JSONObject(rawJson)
        val rawList = root.opt("station_list")
        val array: JSONArray = when (rawList) {
            is JSONArray -> rawList
            is String -> runCatching { JSONArray(rawList) }.getOrDefault(JSONArray())
            else -> JSONArray()
        }

        val devices = mutableListOf<ConnectedDevice>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val mac = obj.optString("mac_addr")
                .ifBlank { obj.optString("mac") }
                .trim()
                .uppercase()
                .replace("-", ":")
            if (mac.length != 17) continue

            val ip = obj.optString("ip_addr").ifBlank { obj.optString("ip") }.trim()
            val hostname = obj.optString("hostname").trim()
            val connectTime = obj.optString("connect_time").trim().ifBlank { null }
            val devType = obj.optString("dev_type").trim().uppercase()
            val blockFlag = obj.optString("block_flag").trim()

            val connType = when {
                devType.contains("LAN") || devType.contains("ETH") || devType == "WIRE" -> ConnectionType.LAN
                devType.contains("5G") || devType.contains("5GHZ") || devType == "WIFI_5G" -> ConnectionType.WIFI_5
                devType.contains("2.4") || devType.contains("WIFI") || devType.contains("WLAN") -> ConnectionType.WIFI_24
                else -> ConnectionType.WIFI_24
            }

            val isBlocked = mac in blockedMacs || blockFlag == "1"
            val vendor = OuiDatabase.lookupVendor(mac)

            devices.add(
                ConnectedDevice(
                    mac = mac,
                    ip = ip,
                    hostname = hostname,
                    manufacturer = vendor,
                    connectionType = connType,
                    isOnline = true,
                    isBlocked = isBlocked,
                    connectTime = connectTime,
                    category = OuiDatabase.inferCategory(hostname, vendor),
                )
            )
        }
        return devices.distinctBy { it.normalizedMac }
    }

    private fun extractMacsFromJson(json: JSONObject, primaryKey: String): List<String> {
        val macRegex = Regex("""([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}""")
        val target = json.opt(primaryKey)?.toString() ?: json.toString()
        return macRegex.findAll(target)
            .map { it.value.uppercase().replace("-", ":") }
            .distinct()
            .toList()
    }

    private fun looksLikeLoggedOut(raw: String): Boolean {
        val lower = raw.lowercase()
        return lower.contains("\"loginfo\":\"\"") ||
            lower.contains("\"result\":\"no_login\"") ||
            lower.contains("not_login")
    }

    private fun base64NoWrap(value: String): String =
        Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
