package com.routerguard.data

import com.routerguard.model.RouterModel
import com.routerguard.model.SavedRouterProfile
import com.routerguard.model.ScheduleType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Exports and imports local app configuration (device nicknames, schedules, and non-secret router profiles)
 * as portable JSON — never exports passwords in plaintext.
 */
object BackupManager {
    suspend fun exportJson(
        db: AppDatabase,
        credentialStore: CredentialStore,
    ): String {
        val nicknames = db.nicknameDao().getAllOnce()
        val schedules = db.scheduleDao().getAllOnce()
        val profiles = credentialStore.loadAllProfiles()

        val root = JSONObject()
        root.put("format", "router_guard_backup_v2")
        root.put("exportedAt", System.currentTimeMillis())

        val nickArr = JSONArray()
        for (n in nicknames) {
            nickArr.put(JSONObject().apply {
                put("mac", n.mac)
                put("nickname", n.nickname)
            })
        }
        root.put("nicknames", nickArr)

        val schedArr = JSONArray()
        for (s in schedules) {
            schedArr.put(JSONObject().apply {
                put("type", s.type)
                put("mac", s.mac)
                put("deviceLabel", s.deviceLabel)
                put("startHour", s.startHour)
                put("startMinute", s.startMinute)
                put("endHour", s.endHour)
                put("endMinute", s.endMinute)
                put("enabled", s.enabled)
            })
        }
        root.put("schedules", schedArr)

        val routerArr = JSONArray()
        for (p in profiles) {
            routerArr.put(JSONObject().apply {
                put("label", p.label)
                put("routerIp", p.routerIp)
                put("username", p.username)
                put("model", p.model.name)
            })
        }
        root.put("routers", routerArr)
        return root.toString(2)
    }

    suspend fun importJson(
        rawJson: String,
        db: AppDatabase,
        credentialStore: CredentialStore,
    ): Boolean = runCatching {
        val root = JSONObject(rawJson)
        val nickArr = root.optJSONArray("nicknames")
        if (nickArr != null) {
            for (i in 0 until nickArr.length()) {
                val obj = nickArr.optJSONObject(i) ?: continue
                val mac = obj.optString("mac").trim().uppercase()
                val name = obj.optString("nickname").trim()
                if (mac.length == 17 && name.isNotBlank()) {
                    db.nicknameDao().upsert(DeviceNicknameEntity(mac = mac, nickname = name))
                }
            }
        }

        val schedArr = root.optJSONArray("schedules")
        if (schedArr != null) {
            for (i in 0 until schedArr.length()) {
                val obj = schedArr.optJSONObject(i) ?: continue
                db.scheduleDao().upsert(
                    BlockScheduleEntity(
                        type = obj.optString("type", ScheduleType.BLOCK_DEVICE.name),
                        mac = obj.optString("mac"),
                        deviceLabel = obj.optString("deviceLabel"),
                        startHour = obj.optInt("startHour", 0).coerceIn(0, 23),
                        startMinute = obj.optInt("startMinute", 0).coerceIn(0, 59),
                        endHour = obj.optInt("endHour", 7).coerceIn(0, 23),
                        endMinute = obj.optInt("endMinute", 0).coerceIn(0, 59),
                        enabled = obj.optBoolean("enabled", true),
                    )
                )
            }
        }

        val routerArr = root.optJSONArray("routers")
        if (routerArr != null) {
            for (i in 0 until routerArr.length()) {
                val obj = routerArr.optJSONObject(i) ?: continue
                val model = runCatching {
                    RouterModel.valueOf(obj.optString("model", RouterModel.ZLT_S50.name))
                }.getOrDefault(RouterModel.ZLT_S50)
                credentialStore.saveOrUpdateProfile(
                    SavedRouterProfile(
                        id = UUID.randomUUID().toString(),
                        label = obj.optString("label", model.displayName),
                        routerIp = obj.optString("routerIp", model.defaultIp),
                        username = obj.optString("username", "admin"),
                        password = "",
                        model = model,
                        rememberMe = true,
                    ),
                    setAsActive = false,
                )
            }
        }
        true
    }.getOrDefault(false)
}
