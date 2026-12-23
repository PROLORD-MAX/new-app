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
import org.json.JSONObject
import java.io.IOException

/**
 * RouterDriver for TP-Link Archer C6 (LuCI / stok JSON API).
 *
 * Protocol summary:
 * 1. Login: POST /cgi-bin/luci/;stok=/login?form=login -> returns JSON { data: { stok } }
 * 2. Hosts: POST /cgi-bin/luci/;stok=<stok>/admin/dhcps?form=client (operation=load)
 * 3. Blacklist: POST /cgi-bin/luci/;stok=<stok>/admin/access_control?form=black_list
 *    Strictly checks access_mode == "black" and NEVER enables "white".
 */
class TpLinkArcherC6Driver(
    private val client: OkHttpClient,
    private val cookieJar: InMemoryCookieJar,
) : RouterDriver {

    @Volatile
    private var baseUrl: String = ""

    @Volatile
    private var stok: String = ""

    override suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): DriverResult<Unit> = withContext(Dispatchers.IO) {
        this@TpLinkArcherC6Driver.baseUrl = baseUrl.trimEnd('/')
        cookieJar.clear()
        stok = ""

        try {
            val encodedPass = Base64.encodeToString(
                password.toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP,
            )

            val form = FormBody.Builder()
                .add("operation", "login")
                .add("username", username)
                .add("password", encodedPass)
                .build()

            val req = Request.Builder()
                .url("${this@TpLinkArcherC6Driver.baseUrl}/cgi-bin/luci/;stok=/login?form=login")
                .post(form)
                .build()

            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                    ?: return@withContext DriverResult.Failure(
                        DriverErrorCode.PARSE_ERROR,
                        "Non-JSON response from TP-Link login",
                    )

                val errorCode = json.optString("errorcode")
                if (errorCode.contains("other user", ignoreCase = true) || errorCode == "712") {
                    return@withContext DriverResult.Failure(DriverErrorCode.SESSION_ALREADY_ACTIVE)
                }

                if (!json.optBoolean("success", false)) {
                    return@withContext DriverResult.Failure(DriverErrorCode.WRONG_PASSWORD)
                }

                stok = json.optJSONObject("data")?.optString("stok").orEmpty()
                if (stok.isBlank()) {
                    return@withContext DriverResult.Failure(DriverErrorCode.PARSE_ERROR, "Empty stok")
                }

                DriverResult.Success(Unit)
            }
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun getDevices(): DriverResult<List<ConnectedDevice>> = withContext(Dispatchers.IO) {
        try {
            val form = FormBody.Builder().add("operation", "load").build()
            val req = Request.Builder()
                .url("$baseUrl/cgi-bin/luci/;stok=$stok/admin/dhcps?form=client")
                .post(form)
                .build()

            val raw = client.newCall(req).execute().use { res ->
                if (res.code == 403) return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
                res.body?.string().orEmpty()
            }

            val blockedSet = when (val b = getBlockedList()) {
                is DriverResult.Success -> b.data.map { it.normalizedMac }.toSet()
                is DriverResult.Failure -> emptySet()
            }

            val json = JSONObject(raw)
            val arr = json.optJSONArray("data") ?: return@withContext DriverResult.Success(emptyList())
            val list = mutableListOf<ConnectedDevice>()

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val mac = obj.optString("macaddr").uppercase().replace("-", ":")
                if (mac.length != 17) continue
                val ip = obj.optString("ipaddr")
                val name = obj.optString("name")
                val wireType = obj.optString("wire_type").lowercase()

                val conn = when {
                    wireType.contains("wired") || wireType.contains("lan") -> ConnectionType.LAN
                    wireType.contains("5g") -> ConnectionType.WIFI_5
                    wireType.contains("2.4g") || wireType.contains("wifi") -> ConnectionType.WIFI_24
                    else -> ConnectionType.UNKNOWN
                }

                val vendor = OuiDatabase.lookupVendor(mac)
                list.add(
                    ConnectedDevice(
                        mac = mac,
                        ip = ip,
                        hostname = name,
                        manufacturer = vendor,
                        connectionType = conn,
                        isOnline = true,
                        isBlocked = mac in blockedSet,
                        category = OuiDatabase.inferCategory(name, vendor),
                    )
                )
            }

            DriverResult.Success(list.distinctBy { it.normalizedMac })
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.PARSE_ERROR, ex.message.orEmpty())
        }
    }

    override suspend fun getBlockedList(): DriverResult<List<BlockedRule>> = withContext(Dispatchers.IO) {
        try {
            val form = FormBody.Builder().add("operation", "load").build()
            val req = Request.Builder()
                .url("$baseUrl/cgi-bin/luci/;stok=$stok/admin/access_control?form=black_list")
                .post(form)
                .build()

            val raw = client.newCall(req).execute().use { res ->
                if (res.code == 403) return@withContext DriverResult.Failure(DriverErrorCode.SESSION_EXPIRED)
                res.body?.string().orEmpty()
            }

            val json = JSONObject(raw)
            val arr = json.optJSONArray("data") ?: return@withContext DriverResult.Success(emptyList())
            val rules = mutableListOf<BlockedRule>()

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val mac = obj.optString("mac").uppercase().replace("-", ":")
                if (mac.length == 17) {
                    rules.add(
                        BlockedRule(
                            mac = mac,
                            ruleId = obj.optString("key"),
                            label = obj.optString("name"),
                            mechanism = BlockMechanism.MAC_BLACKLIST,
                        )
                    )
                }
            }

            DriverResult.Success(rules)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        } catch (ex: Exception) {
            DriverResult.Failure(DriverErrorCode.PARSE_ERROR, ex.message.orEmpty())
        }
    }

    override suspend fun block(mac: String): DriverResult<Unit> = withContext(Dispatchers.IO) {
        val targetMac = mac.trim().uppercase().replace("-", ":")
        try {
            // Check current access_mode first; NEVER switch to whitelist
            val modeRaw = client.newCall(
                Request.Builder()
                    .url("$baseUrl/cgi-bin/luci/;stok=$stok/admin/access_control?form=mode")
                    .post(FormBody.Builder().add("operation", "read").build())
                    .build()
            ).execute().use { it.body?.string().orEmpty() }

            if (modeRaw.contains("\"access_mode\":\"white\"")) {
                return@withContext DriverResult.Failure(DriverErrorCode.WHITELIST_MODE_DETECTED)
            }

            val payload = JSONObject().apply {
                put("name", "RouterGuard")
                put("mac", targetMac)
            }.toString()

            val form = FormBody.Builder()
                .add("operation", "insert")
                .add("key", "add")
                .add("new", payload)
                .build()

            client.newCall(
                Request.Builder()
                    .url("$baseUrl/cgi-bin/luci/;stok=$stok/admin/access_control?form=black_list")
                    .post(form)
                    .build()
            ).execute().close()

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
                .add("operation", "remove")
                .add("key", rule.ruleId.orEmpty())
                .build()

            client.newCall(
                Request.Builder()
                    .url("$baseUrl/cgi-bin/luci/;stok=$stok/admin/access_control?form=black_list")
                    .post(form)
                    .build()
            ).execute().close()

            DriverResult.Success(Unit)
        } catch (ex: IOException) {
            DriverResult.Failure(DriverErrorCode.ROUTER_UNREACHABLE, ex.message.orEmpty())
        }
    }

    override suspend fun logout(): DriverResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            client.newCall(
                Request.Builder()
                    .url("$baseUrl/cgi-bin/luci/;stok=$stok/admin/system?form=logout")
                    .post(FormBody.Builder().add("operation", "write").build())
                    .build()
            ).execute().close()
        }
        stok = ""
        cookieJar.clear()
        DriverResult.Success(Unit)
    }
}
