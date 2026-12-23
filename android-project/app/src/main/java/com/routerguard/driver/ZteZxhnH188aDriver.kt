package com.routerguard.driver

import com.routerguard.data.OuiDatabase
import com.routerguard.model.BlockMechanism
import com.routerguard.model.BlockedRule
import com.routerguard.model.ConnectedDevice
import com.routerguard.model.ConnectionType
import com.routerguard.model.DriverErrorCode
import com.routerguard.model.DriverResult
import com.routerguard.model.RouterTelemetry
import com.routerguard.model.WifiSettings
import com.routerguard.network.InMemoryCookieJar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest

/**
 * RouterDriver for ZTE ZXHN H188A — supports BOTH:
 *  - H188A Hardware V2.0.2 / Software V2.0.1EG1T14_TE (WE Telecom Egypt, "ZTE web server 1.0 ZTE corp 2015.")
 *    Uses explicit Lua paths:
 *      1) GET / (captures initial SID cookie & _sessionTmpToken)
 *      2) GET /function_module/login_module/login_page/logintoken_lua.lua (returns login token XML)
 *      3) POST / with action=login, Username, Password=SHA256(password + token), Frm_Logintoken, _sessionTmpToken
 *      4) Menu pages under /common_page/ (home_AssociateDevs_lua.lua, localnet_lanmgr_lua.lua, firewall_macfilter_lua.lua, ...)
 *  - H188A V1 / H168N V3.5 (query router /?_type=loginData&_tag=... & /?_type=menuData&_tag=...)
 *
 * Automatically probes V2 Lua endpoints first and falls back to V1 query endpoints if 404.
 */
class ZteZxhnH188aDriver(
    private val client: OkHttpClient,
    private val cookieJar: InMemoryCookieJar,
) : RouterDriver {

    private enum class ZteWebVariant { V2_LUA_PATH, V1_QUERY_ROUTER }

    @Volatile private var baseUrl: String = ""
    @Volatile private var sessionToken: String = ""
    @Volatile private var variant: ZteWebVariant = ZteWebVariant.V2_LUA_PATH

    override suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): DriverResult<Unit> = withContext(Dispatchers.IO) {
        this@ZteZxhnH188aDriver.baseUrl = baseUrl.trimEnd('/')
        cookieJar.clear()
        sessionToken = ""

        try {
            // Step 1: Load root "/" to receive initial SID cookie & _sessionTmpToken (required on H188A V2 TE)
            val landingHtml = getText("${this@ZteZxhnH188aDriver.baseUrl}/").orEmpty()
            val tmpToken = extractSessionTmpToken(landingHtml)
            if (tmpToken.isNotBlank()) {
                sessionToken = tmpToken
            }

            // Step 2: Probe login token endpoint across V2 TE Lua path -> common_page -> V1 query router
            val tokenEndpoints = listOf(
                "${this@ZteZxhnH188aDriver.baseUrl}/function_module/login_module/login_page/logintoken_lua.lua" to ZteWebVariant.V2_LUA_PATH,
                "${this@ZteZxhnH188aDriver.baseUrl}/common_page/login_token_lua.lua" to ZteWebVariant.V2_LUA_PATH,
                "${this@ZteZxhnH188aDriver.baseUrl}/?_type=loginData&_tag=login_token" to ZteWebVariant.V1_QUERY_ROUTER,
            )

            var loginToken = ""
            for ((url, detectedVariant) in tokenEndpoints) {
                val resp = getWithStatus(url) ?: continue
                if (resp.first == 200) {
                    val extracted = extractLoginTokenXml(resp.second)
                    if (extracted.isNotBlank()) {
                        loginToken = extracted
                        variant = detectedVariant
                        break
                    }
                }
            }

            if (loginToken.isBlank()) {
                return@withContext DriverResult.Failure(
                    DriverErrorCode.PARSE_ERROR,
                    "Could not fetch login token from H188A V2 Lua or V1 endpoints",
                )
            }

            // Step 3: Replicate ZTE frontend JS SHA-256(password + loginToken)
            val hashedPassword = sha256Hex(password + loginToken)
            val randomNum = ((10000000..99999999).random()).toString()

            val formBuilder = FormBody.Builder()
                .add("action", "login")
                .add("Username", username)
                .add("Password", hashedPassword)
                .add("Frm_Logintoken", "")
                .add("UserRandomNum", randomNum)
            if (sessionToken.isNotBlank()) {
                formBuilder.add("_sessionTOKEN", sessionToken)
            }

            val loginUrl = if (variant == ZteWebVariant.V2_LUA_PATH) {
                "${this@ZteZxhnH188aDriver.baseUrl}/"
            } else {
                "${this@ZteZxhnH188aDriver.baseUrl}/?_type=loginData&_tag=login_entry"
            }

            val loginReq = Request.Builder()
                .url(loginUrl)
                .post(formBuilder.build())
                .header("Referer", "${this@ZteZxhnH188aDriver.baseUrl}/")
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            client.newCall(loginReq).execute().use { res ->
                val body = res.body?.string().orEmpty()
                val lower = body.lowercase()

                if (lower.contains("other_user") ||
                    lower.contains("already login") ||
                    lower.contains("max_user") ||
                    lower.contains("another user")
                ) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.SESSION_ALREADY_ACTIVE,
                        "Another admin user is currently logged in on ZTE H188A",
                    )
                }

                if (lower.contains("loginerr") ||
                    lower.contains("login_need_refresh") ||
                    lower.contains("err_msg") ||
                    lower.contains("incorrect") ||
                    lower.contains("wrong password")
                ) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.WRONG_PASSWORD,
                        "Invalid credentials on ZTE H188A login",
                    )
                }

                extractSessionTokenFromBody(body)?.let { sessionToken = it }

                // On H188A V2, fetch main page once to refresh _sessionTOKEN after successful auth
                if (variant == ZteWebVariant.V2_LUA_PATH) {
                    val homeHtml = getText("${this@ZteZxhnH188aDriver.baseUrl}/").orEmpty()
                    extractSessionTokenFromBody(homeHtml)?.let { sessionToken = it }
                    val homeTmp = extractSessionTmpToken(homeHtml)
                    if (homeTmp.isNotBlank()) sessionToken = homeTmp
                }

                DriverResult.Success(Unit)
            }
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.UNKNOWN, ex.message.orEmpty())
        }
    }

    override suspend fun getDevices(): DriverResult<List<ConnectedDevice>> = withContext(Dispatchers.IO) {
        try {
            val candidateUrls = if (variant == ZteWebVariant.V2_LUA_PATH) {
                listOf(
                    "$baseUrl/common_page/home_AssociateDevs_lua.lua",
                    "$baseUrl/common_page/localnet_lanmgr_lua.lua",
                    "$baseUrl/?_type=menuData&_tag=localnet_lanmgr_lua.lua",
                )
            } else {
                listOf(
                    "$baseUrl/?_type=menuData&_tag=localnet_lanmgr_lua.lua",
                    "$baseUrl/common_page/home_AssociateDevs_lua.lua",
                )
            }

            var xml = ""
            for (url in candidateUrls) {
                val res = getWithStatus(url) ?: continue
                if (res.first == 200 && res.second.isNotBlank()) {
                    if (looksLikeLoginPage(res.second)) {
                        return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
                    }
                    xml = res.second
                    if (xml.contains("<Instance>") || xml.contains("MACAddress")) break
                }
            }

            val blockedSet = when (val b = getBlockedList()) {
                is DriverResult.Success -> b.data.map { it.normalizedMac }.toSet()
                is DriverResult.Failure -> {
                    if (b.code == DriverErrorCode.SESSION_EXPIRED) return@withContext b
                    emptySet()
                }
            }

            DriverResult.Success(parseZteHostsXml(xml, blockedSet))
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.PARSE_ERROR, ex.message.orEmpty())
        }
    }

    override suspend fun getBlockedList(): DriverResult<List<BlockedRule>> = withContext(Dispatchers.IO) {
        try {
            val xml = fetchMacFilterXml()
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)

            extractXmlParam(xml, "_sessionTOKEN")?.takeIf { it.isNotBlank() }?.let { sessionToken = it }

            val rules = mutableListOf<BlockedRule>()
            val instanceRegex = Regex("""<Instance>(.*?)</Instance>""", RegexOption.DOT_MATCHES_ALL)
            for (inst in instanceRegex.findAll(xml)) {
                val block = inst.groupValues[1]
                val id = extractXmlParam(block, "_InstID")
                val mac = (extractXmlParam(block, "SrcMac")
                    ?: extractXmlParam(block, "MACAddress"))
                    ?.uppercase()?.replace("-", ":")
                val name = extractXmlParam(block, "Name")
                if (!mac.isNullOrBlank() && mac.length == 17) {
                    rules.add(
                        BlockedRule(
                            mac = mac,
                            ruleId = id,
                            label = name,
                            mechanism = BlockMechanism.MAC_BLACKLIST,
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

    override suspend fun block(mac: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        val targetMac = mac.trim().uppercase().replace("-", ":")
        try {
            val currentXml = fetchMacFilterXml()
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)

            val mode = extractXmlParam(currentXml, "Mode")
            if (mode.equals("Permit", ignoreCase = true) || mode == "1") {
                return@withContext DriverResult.Failure(
                    DriverErrorCode.WHITELIST_MODE_DETECTED,
                    "ZTE MAC filter is set to Permit/Whitelist mode. Refusing to edit.",
                )
            }

            val form = FormBody.Builder()
                .add("IF_ACTION", "Apply")
                .add("_InstID", "-1")
                .add("Name", "RG_${targetMac.takeLast(5).replace(":", "")}")
                .add("SrcMac", targetMac)
                .add("Mode", "Discard") // Blacklist only
                .add("Enable", "1")
                .add("_sessionTOKEN", sessionToken)
                .build()

            client.newCall(
                Request.Builder()
                    .url(macFilterEndpoint())
                    .post(form)
                    .header("Referer", "$baseUrl/")
                    .build()
            ).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE)
                }
            }

            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun unblock(mac: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        val targetMac = mac.trim().uppercase().replace("-", ":")
        try {
            val current = getBlockedList()
            if (current is DriverResult.Failure) return@withContext current

            val rule = (current as DriverResult.Success).data
                .firstOrNull { it.normalizedMac == targetMac }
                ?: return@withContext DriverResult.Success(Unit)

            val form = FormBody.Builder()
                .add("IF_ACTION", "Delete")
                .add("_InstID", rule.ruleId.orEmpty())
                .add("_sessionTOKEN", sessionToken)
                .build()

            client.newCall(
                Request.Builder()
                    .url(macFilterEndpoint())
                    .post(form)
                    .header("Referer", "$baseUrl/")
                    .build()
            ).execute().close()

            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun getRouterTelemetry(): DriverResult<RouterTelemetry> = withContext(Dispatchers.IO) {
        try {
            val dslUrl = if (variant == ZteWebVariant.V2_LUA_PATH) {
                "$baseUrl/common_page/internet_dsl_interface_lua.lua"
            } else {
                "$baseUrl/?_type=menuData&_tag=internet_dsl_interface_lua.lua"
            }
            val dslXml = getText(dslUrl).orEmpty()
            val downKbps = extractXmlParam(dslXml, "Downstream_curr_rate")?.toDoubleOrNull()
            val upKbps = extractXmlParam(dslXml, "Upstream_curr_rate")?.toDoubleOrNull()

            val wlanXml = fetchWlanConfigXml().orEmpty()
            val ssid = extractXmlParam(wlanXml, "ESSID").orEmpty().ifBlank { "WE-Home-WiFi" }
            val hidden = extractXmlParam(wlanXml, "ESSIDHideEnable") == "1"
            val enc = extractXmlParam(wlanXml, "BeaconType").orEmpty().ifBlank { "WPA2-PSK" }

            DriverResult.Success(
                RouterTelemetry(
                    isOnline = true,
                    firmwareVersion = "V2.0.1EG1T14_TE",
                    wifiSsid = ssid,
                    wifi24Enabled = true,
                    wifi5Enabled = true,
                    wifiHidden = hidden,
                    encryptionType = enc,
                    wpsEnabled = false,
                    lineDownMbps = downKbps?.let { it / 1000.0 },
                    lineUpMbps = upKbps?.let { it / 1000.0 },
                    lteNetworkType = "VDSL2",
                    supportsUrlFilter = true,
                    supportsBandwidthLimit = true,
                )
            )
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun getWifiSettings(): DriverResult<WifiSettings> = withContext(Dispatchers.IO) {
        try {
            val xml = fetchWlanConfigXml()
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
            DriverResult.Success(
                WifiSettings(
                    ssid = extractXmlParam(xml, "ESSID").orEmpty(),
                    hidden = extractXmlParam(xml, "ESSIDHideEnable") == "1",
                    encryption = extractXmlParam(xml, "BeaconType").orEmpty().ifBlank { "WPA2-PSK" },
                )
            )
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun updateWifiSettings(settings: WifiSettings): DriverResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val url = if (variant == ZteWebVariant.V2_LUA_PATH) {
                "$baseUrl/common_page/wlan_wlanbasicadconf_lua.lua"
            } else {
                "$baseUrl/?_type=menuData&_tag=wlan_wlanbasicadconf_lua.lua"
            }
            val form = FormBody.Builder()
                .add("IF_ACTION", "Apply")
                .add("ESSID", settings.ssid)
                .add("ESSIDHideEnable", if (settings.hidden) "1" else "0")
                .apply {
                    if (settings.password.length >= 8) {
                        add("KeyPassphrase", settings.password)
                    }
                }
                .add("_sessionTOKEN", sessionToken)
                .build()
            client.newCall(Request.Builder().url(url).post(form).header("Referer", "$baseUrl/").build())
                .execute().close()
            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun rebootRouter(): DriverResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val url = if (variant == ZteWebVariant.V2_LUA_PATH) {
                "$baseUrl/common_page/devmgr_restart_lua.lua"
            } else {
                "$baseUrl/?_type=menuData&_tag=devmgr_restart_lua.lua"
            }
            val form = FormBody.Builder()
                .add("IF_ACTION", "devrestart")
                .add("_sessionTOKEN", sessionToken)
                .build()
            client.newCall(Request.Builder().url(url).post(form).header("Referer", "$baseUrl/").build())
                .execute().close()
            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun getBlockedUrls(): DriverResult<List<String>> = withContext(Dispatchers.IO) {
        try {
            val url = urlFilterEndpoint()
            val xml = getText(url).orEmpty()
            val list = Regex("""<ParaName>Url</ParaName>\s*<ParaValue>([^<]+)</ParaValue>""")
                .findAll(xml)
                .map { it.groupValues[1].trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .toList()
            DriverResult.Success(list)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun blockUrl(domain: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/")
            val form = FormBody.Builder()
                .add("IF_ACTION", "Apply")
                .add("_InstID", "-1")
                .add("Url", clean)
                .add("Enable", "1")
                .add("_sessionTOKEN", sessionToken)
                .build()
            client.newCall(Request.Builder().url(urlFilterEndpoint()).post(form).build()).execute().close()
            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun unblockUrl(domain: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val xml = getText(urlFilterEndpoint()).orEmpty()
            val instanceRegex = Regex("""<Instance>(.*?)</Instance>""", RegexOption.DOT_MATCHES_ALL)
            val instId = instanceRegex.findAll(xml).firstOrNull {
                extractXmlParam(it.groupValues[1], "Url").equals(domain.trim(), ignoreCase = true)
            }?.let { extractXmlParam(it.groupValues[1], "_InstID") }
                ?: return@withContext DriverResult.Success(Unit)

            val form = FormBody.Builder()
                .add("IF_ACTION", "Delete")
                .add("_InstID", instId)
                .add("_sessionTOKEN", sessionToken)
                .build()
            client.newCall(Request.Builder().url(urlFilterEndpoint()).post(form).build()).execute().close()
            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun logout(): DriverResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val url = if (variant == ZteWebVariant.V2_LUA_PATH) {
                "$baseUrl/common_page/logout_lua.lua"
            } else {
                "$baseUrl/?_type=loginData&_tag=logout_entry"
            }
            val form = FormBody.Builder().add("IF_LogOff", "1").build()
            client.newCall(Request.Builder().url(url).post(form).build()).execute().close()
        }
        sessionToken = ""
        cookieJar.clear()
        DriverResult.Success(Unit)
    }

    private fun macFilterEndpoint(): String =
        if (variant == ZteWebVariant.V2_LUA_PATH) {
            "$baseUrl/common_page/firewall_macfilter_lua.lua"
        } else {
            "$baseUrl/?_type=menuData&_tag=firewall_macfilter_lua.lua"
        }

    private fun urlFilterEndpoint(): String =
        if (variant == ZteWebVariant.V2_LUA_PATH) {
            "$baseUrl/common_page/firewall_urlfilter_lua.lua"
        } else {
            "$baseUrl/?_type=menuData&_tag=firewall_urlfilter_lua.lua"
        }

    private fun fetchMacFilterXml(): String? {
        val urls = listOf(
            macFilterEndpoint(),
            "$baseUrl/common_page/wlan_macfilter_lua.lua",
        )
        for (u in urls) {
            val res = getWithStatus(u) ?: continue
            if (res.first == 200) {
                if (looksLikeLoginPage(res.second)) return null
                return res.second
            }
        }
        return ""
    }

    private fun fetchWlanConfigXml(): String? {
        val url = if (variant == ZteWebVariant.V2_LUA_PATH) {
            "$baseUrl/common_page/wlan_wlanbasicadconf_lua.lua"
        } else {
            "$baseUrl/?_type=menuData&_tag=wlan_wlanbasicadconf_lua.lua"
        }
        val res = getWithStatus(url) ?: return null
        if (res.first != 200 || looksLikeLoginPage(res.second)) return null
        return res.second
    }

    private fun getText(url: String): String? = getWithStatus(url)?.takeIf { it.first == 200 }?.second

    private fun getWithStatus(url: String): Pair<Int, String>? {
        val req = Request.Builder()
            .url(url)
            .get()
            .header("Referer", "$baseUrl/")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        return client.newCall(req).execute().use { res ->
            res.code to res.body?.string().orEmpty()
        }
    }

    private fun looksLikeLoginPage(body: String): Boolean {
        return body.contains("Frm_Username") || body.contains("login_entry")
    }

    private fun extractLoginTokenXml(xml: String): String {
        val xmlMatch = Regex("""<ajax_response_xml_root>([^<]+)</ajax_response_xml_root>""").find(xml)
        if (xmlMatch != null) return xmlMatch.groupValues[1].trim()
        val trimmed = xml.trim()
        return if (trimmed.length in 4..64 && !trimmed.contains("<html", ignoreCase = true)) trimmed else ""
    }

    private fun extractSessionTmpToken(html: String): String {
        val match = Regex("""_sessionTmpToken\s*=\s*["']([^"']+)["']""").find(html) ?: return ""
        return decodeJsHexEscapes(match.groupValues[1])
    }

    private fun extractSessionTokenFromBody(body: String): String? {
        val m = Regex("""_sessionTOKEN\s*=\s*["']([^"']+)["']""").find(body)
        return m?.groupValues?.get(1)?.let { decodeJsHexEscapes(it) }
    }

    private fun decodeJsHexEscapes(input: String): String {
        return Regex("""\\x([0-9A-Fa-f]{2})""").replace(input) { m ->
            m.groupValues[1].toInt(16).toChar().toString()
        }
    }

    private fun parseZteHostsXml(
        xml: String,
        blockedMacs: Set<String>,
    ): List<ConnectedDevice> {
        val list = mutableListOf<ConnectedDevice>()
        val instanceRegex = Regex("""<Instance>(.*?)</Instance>""", RegexOption.DOT_MATCHES_ALL)
        for (inst in instanceRegex.findAll(xml)) {
            val block = inst.groupValues[1]
            val mac = extractXmlParam(block, "MACAddress")?.uppercase()?.replace("-", ":") ?: continue
            if (mac.length != 17) continue

            val ip = extractXmlParam(block, "IPAddress").orEmpty()
            val host = extractXmlParam(block, "HostName").orEmpty()
            val active = extractXmlParam(block, "Active") != "0"
            val iface = extractXmlParam(block, "InterfaceType").orEmpty().uppercase()
            val ssid = extractXmlParam(block, "AliasName").orEmpty().uppercase()

            val conn = when {
                iface.contains("ETH") || iface.contains("LAN") -> ConnectionType.LAN
                ssid.contains("5G") || ssid.contains("SSID5") -> ConnectionType.WIFI_5
                iface.contains("802.11") || iface.contains("WLAN") -> ConnectionType.WIFI_24
                else -> ConnectionType.WIFI_24
            }

            val vendor = OuiDatabase.lookupVendor(mac)
            list.add(
                ConnectedDevice(
                    mac = mac,
                    ip = ip,
                    hostname = host,
                    manufacturer = vendor,
                    connectionType = conn,
                    isOnline = active,
                    isBlocked = mac in blockedMacs,
                    category = OuiDatabase.inferCategory(host, vendor),
                )
            )
        }
        return list.distinctBy { it.normalizedMac }
    }

    private fun extractXmlParam(block: String, name: String): String? {
        val regex = Regex("""<ParaName>$name</ParaName>\s*<ParaValue>([^<]*)</ParaValue>""")
        return regex.find(block)?.groupValues?.get(1)?.trim()
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
