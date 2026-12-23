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
import java.io.IOException

/**
 * RouterDriver for Huawei HG8145V5 (commonly deployed by WE, Vodafone, Orange, Etisalat).
 *
 * Protocol summary:
 * 1. Token: POST /asp/GetRandCount.asp -> returns anti-CSRF token (x.X_HW_Token)
 * 2. Login: POST /login.cgi with UserName, PassWord = Base64(password), x.X_HW_Token
 * 3. Hosts: GET /html/bbsp/common/GetLanUserDevInfo.asp -> JS USERDevice(...) array
 * 4. Blocking (preference order):
 *    a) Parental control MAC block (/html/bbsp/parentalctrl/parentalctrlmac.asp)
 *    b) MAC Filter Blacklist (/html/bbsp/macfilter/macfilter.asp) with macFilterPolicy == 0
 *    NEVER switches to Whitelist mode (macFilterPolicy == 1).
 */
class HuaweiHg8145v5Driver(
    private val client: OkHttpClient,
    private val cookieJar: InMemoryCookieJar,
) : RouterDriver {

    @Volatile
    private var baseUrl: String = ""

    override suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): DriverResult<Unit> = withContext(Dispatchers.IO) {
        this@HuaweiHg8145v5Driver.baseUrl = baseUrl.trimEnd('/')
        cookieJar.clear()

        try {
            // Step 1: Obtain anti-CSRF login token
            val tokenReq = Request.Builder()
                .url("${this@HuaweiHg8145v5Driver.baseUrl}/asp/GetRandCount.asp")
                .post(FormBody.Builder().build())
                .header("Referer", "${this@HuaweiHg8145v5Driver.baseUrl}/")
                .build()

            val token = client.newCall(tokenReq).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.ROUTER_UNREACHABLE,
                        "HTTP ${res.code} on GetRandCount.asp",
                    )
                }
                res.body?.string()?.trim().orEmpty()
            }

            if (token.isBlank()) {
                return@withContext DriverResult.Failure(
                    DriverErrorCode.PARSE_ERROR,
                    "Empty CSRF token from /asp/GetRandCount.asp",
                )
            }

            // Step 2: Huawei ONT web UI Base64-encodes the password in JavaScript before posting
            val encodedPassword = Base64.encodeToString(
                password.toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP,
            )

            val loginForm = FormBody.Builder()
                .add("UserName", username)
                .add("PassWord", encodedPassword)
                .add("Language", "english")
                .add("x.X_HW_Token", token)
                .build()

            val loginReq = Request.Builder()
                .url("${this@HuaweiHg8145v5Driver.baseUrl}/login.cgi")
                .post(loginForm)
                .header("Cookie", "body:Language:english:id=-1")
                .header("Referer", "${this@HuaweiHg8145v5Driver.baseUrl}/")
                .build()

            client.newCall(loginReq).execute().use { res ->
                val body = res.body?.string().orEmpty()
                val lower = body.lowercase()

                if (lower.contains("errloginlock") ||
                    lower.contains("already logged in") ||
                    lower.contains("maxuser") ||
                    lower.contains("user already login")
                ) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.SESSION_ALREADY_ACTIVE,
                        "Another admin session is active on Huawei ONT",
                    )
                }

                if (lower.contains("var loginflag") ||
                    lower.contains("errusername") ||
                    lower.contains("errpassword") ||
                    lower.contains("incorrect") ||
                    lower.contains("loginfail")
                ) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.WRONG_PASSWORD,
                        "Invalid credentials rejected by /login.cgi",
                    )
                }

                if (!res.isSuccessful) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.ROUTER_UNREACHABLE,
                        "HTTP ${res.code} from /login.cgi",
                    )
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
            val req = Request.Builder()
                .url("$baseUrl/html/bbsp/common/GetLanUserDevInfo.asp")
                .get()
                .header("Referer", "$baseUrl/index.asp")
                .build()

            val body = client.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (looksLikeLoginRedirect(text)) {
                    return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
                }
                text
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

            val devices = parseHuaweiUserDevices(body, blockedSet)
            DriverResult.Success(devices)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.PARSE_ERROR, ex.message.orEmpty())
        }
    }

    override suspend fun getBlockedList(): DriverResult<List<BlockedRule>> = withContext(Dispatchers.IO) {
        try {
            val macFilterBody = fetchPage("$baseUrl/html/bbsp/macfilter/macfilter.asp")
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)

            val rules = mutableListOf<BlockedRule>()

            // Parse Huawei stMacFilter(domain, MACAddress) entries
            val regex = Regex("""new\s+stMacFilter\(\s*"([^"]+)"\s*,\s*"([0-9A-Fa-f:\-]{17})"""")
            for (match in regex.findAll(macFilterBody)) {
                val domain = match.groupValues[1]
                val mac = match.groupValues[2].uppercase().replace("-", ":")
                rules.add(
                    BlockedRule(
                        mac = mac,
                        ruleId = domain,
                        mechanism = BlockMechanism.MAC_BLACKLIST,
                    )
                )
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
            // 1. Read current MAC filter page FIRST to verify policy & preserve existing rules
            val filterPage = fetchPage("$baseUrl/html/bbsp/macfilter/macfilter.asp")
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)

            // Safety guard: Huawei macFilterPolicy == "1" means WHITELIST mode! NEVER touch it.
            val isWhitelist = Regex("""var\s+macFilterPolicy\s*=\s*['"]?1['"]?""").containsMatchIn(filterPage)
            if (isWhitelist) {
                return@withContext DriverResult.Failure(
                    DriverErrorCode.WHITELIST_MODE_DETECTED,
                    "Router MAC filter is in Whitelist mode (policy=1). Aborting to avoid lockout.",
                )
            }

            // Already blocked? Preserve rules and return success.
            val existing = getBlockedList()
            if (existing is DriverResult.Success && existing.data.any { it.normalizedMac == targetMac }) {
                return@withContext DriverResult.Success(Unit)
            }

            // 2. Ensure MAC filter is enabled in Blacklist mode (policy = 0) if currently disabled
            val token1 = fetchActionToken()
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)

            val ensureBlacklistForm = FormBody.Builder()
                .add("x.MacFilterRight", "1")
                .add("x.MacFilterPolicy", "0") // 0 = Blacklist ONLY
                .add("x.X_HW_Token", token1)
                .build()

            client.newCall(
                Request.Builder()
                    .url("$baseUrl/html/bbsp/macfilter/set.cgi?x=InternetGatewayDevice.X_HW_Security&RequestFile=html/bbsp/macfilter/macfilter.asp")
                    .post(ensureBlacklistForm)
                    .header("Referer", "$baseUrl/html/bbsp/macfilter/macfilter.asp")
                    .build()
            ).execute().close()

            // 3. Add ONLY the selected MAC entry (preserving all existing rows)
            val token2 = fetchActionToken()
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)

            val addForm = FormBody.Builder()
                .add("x.SourceMACAddress", targetMac)
                .add("x.X_HW_Token", token2)
                .build()

            client.newCall(
                Request.Builder()
                    .url("$baseUrl/html/bbsp/macfilter/add.cgi?x=InternetGatewayDevice.X_HW_Security.MacFilter&RequestFile=html/bbsp/macfilter/macfilter.asp")
                    .post(addForm)
                    .header("Referer", "$baseUrl/html/bbsp/macfilter/macfilter.asp")
                    .build()
            ).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.ROUTER_UNREACHABLE,
                        "HTTP ${res.code} on add.cgi",
                    )
                }
            }

            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.UNKNOWN, ex.message.orEmpty())
        }
    }

    override suspend fun unblock(mac: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        val targetMac = mac.trim().uppercase().replace("-", ":")
        try {
            // Read current rules first to locate exact domain instance ID
            val current = getBlockedList()
            if (current is DriverResult.Failure) return@withContext current

            val matchingRule = (current as DriverResult.Success).data
                .firstOrNull { it.normalizedMac == targetMac }
                ?: return@withContext DriverResult.Success(Unit)

            val domainId = matchingRule.ruleId
                ?: return@withContext DriverResult.Failure(
                    DriverErrorCode.PARSE_ERROR,
                    "Missing Huawei rule domain ID for $targetMac",
                )

            val token = fetchActionToken()
                ?: return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)

            val delForm = FormBody.Builder()
                .add(domainId, "")
                .add("x.X_HW_Token", token)
                .build()

            client.newCall(
                Request.Builder()
                    .url("$baseUrl/html/bbsp/macfilter/del.cgi?RequestFile=html/bbsp/macfilter/macfilter.asp")
                    .post(delForm)
                    .header("Referer", "$baseUrl/html/bbsp/macfilter/macfilter.asp")
                    .build()
            ).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext DriverResult.Failure(
                        DriverErrorCode.ROUTER_UNREACHABLE,
                        "HTTP ${res.code} on del.cgi",
                    )
                }
            }

            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.UNKNOWN, ex.message.orEmpty())
        }
    }

    override suspend fun logout(): DriverResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = fetchActionToken().orEmpty()
            val form = FormBody.Builder()
                .add("x.X_HW_Token", token)
                .build()
            client.newCall(
                Request.Builder()
                    .url("$baseUrl/logout.cgi?RequestFile=html/logout.html")
                    .post(form)
                    .build()
            ).execute().close()
        }
        cookieJar.clear()
        DriverResult.Success(Unit)
    }

    private fun fetchPage(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .get()
            .header("Referer", "$baseUrl/index.asp")
            .build()
        return client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (looksLikeLoginRedirect(body)) null else body
        }
    }

    private fun fetchActionToken(): String? {
        val req = Request.Builder()
            .url("$baseUrl/html/ssmp/common/getRandString.asp")
            .get()
            .header("Referer", "$baseUrl/index.asp")
            .build()
        return client.newCall(req).execute().use { res ->
            val raw = res.body?.string()?.trim().orEmpty()
            if (looksLikeLoginRedirect(raw) || raw.isBlank()) null else raw
        }
    }

    private fun looksLikeLoginRedirect(body: String): Boolean {
        val lower = body.lowercase()
        return lower.contains("login.cgi") || lower.contains("top.location.replace('/login.asp')")
    }

    private fun parseHuaweiUserDevices(
        jsBody: String,
        blockedMacs: Set<String>,
    ): List<ConnectedDevice> {
        // Matches: new USERDevice("domain","IpAddr","MacAddr","Port","IpType","DevType","DevStatus","PortType","Time","HostName",...)
        val entryRegex = Regex("""new\s+USERDevice\(([^)]+)\)""")
        val argRegex = Regex(""""([^"]*)"""")

        val list = mutableListOf<ConnectedDevice>()
        for (match in entryRegex.findAll(jsBody)) {
            val args = argRegex.findAll(match.groupValues[1]).map { it.groupValues[1] }.toList()
            if (args.size < 10) continue

            val ip = args[1].trim()
            val mac = args[2].trim().uppercase().replace("-", ":")
            if (mac.length != 17) continue

            val port = args[3].uppercase()
            val devStatus = args[6].lowercase()
            val portType = args[7].uppercase()
            val hostname = args[9].trim()

            val connType = when {
                portType.contains("ETH") || port.contains("LAN") -> ConnectionType.LAN
                port.contains("SSID5") || port.contains("SSID6") || port.contains("5G") -> ConnectionType.WIFI_5
                portType.contains("WIFI") || port.contains("SSID") -> ConnectionType.WIFI_24
                else -> ConnectionType.UNKNOWN
            }

            val online = devStatus == "online" || devStatus == "1" || devStatus == "active"

            val vendor = OuiDatabase.lookupVendor(mac)
            list.add(
                ConnectedDevice(
                    mac = mac,
                    ip = ip,
                    hostname = hostname,
                    manufacturer = vendor,
                    connectionType = connType,
                    isOnline = online,
                    isBlocked = mac in blockedMacs,
                    category = OuiDatabase.inferCategory(hostname, vendor),
                )
            )
        }
        return list.distinctBy { it.normalizedMac }
    }
}
