package com.routerguard.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.routerguard.model.RouterModel
import com.routerguard.model.SavedRouterProfile
import com.routerguard.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Stores multiple saved router profiles and app preferences strictly on-device using
 * EncryptedSharedPreferences backed by Android Keystore (AES256-GCM).
 */
class CredentialStore(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun loadAllProfiles(): List<SavedRouterProfile> {
        val raw = prefs.getString(KEY_PROFILES_JSON, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val list = mutableListOf<SavedRouterProfile>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val model = runCatching {
                RouterModel.valueOf(obj.optString("model", RouterModel.ZLT_S50.name))
            }.getOrDefault(RouterModel.ZLT_S50)
            list.add(
                SavedRouterProfile(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    label = obj.optString("label", model.displayName),
                    routerIp = obj.optString("routerIp", model.defaultIp),
                    username = obj.optString("username", "admin"),
                    password = obj.optString("password", ""),
                    model = model,
                    rememberMe = obj.optBoolean("rememberMe", true),
                )
            )
        }
        return list
    }

    fun getActiveProfile(): SavedRouterProfile? {
        val profiles = loadAllProfiles()
        if (profiles.isEmpty()) return null
        val activeId = prefs.getString(KEY_ACTIVE_PROFILE_ID, null)
        return profiles.firstOrNull { it.id == activeId } ?: profiles.first()
    }

    fun saveOrUpdateProfile(profile: SavedRouterProfile, setAsActive: Boolean = true) {
        val existing = loadAllProfiles().toMutableList()
        val idx = existing.indexOfFirst {
            it.id == profile.id || (it.routerIp == profile.routerIp && it.model == profile.model)
        }
        val toSave = if (profile.rememberMe) profile else profile.copy(password = "")
        if (idx >= 0) {
            existing[idx] = toSave.copy(id = existing[idx].id)
        } else {
            existing.add(0, toSave)
        }
        persistProfiles(existing)
        if (setAsActive) {
            val savedId = if (idx >= 0) existing[idx].id else toSave.id
            prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, savedId).apply()
        }
    }

    fun setActiveProfileId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, id).apply()
    }

    fun deleteProfile(id: String) {
        val remaining = loadAllProfiles().filterNot { it.id == id }
        persistProfiles(remaining)
        if (prefs.getString(KEY_ACTIVE_PROFILE_ID, null) == id) {
            prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, remaining.firstOrNull()?.id).apply()
        }
    }

    fun getThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw!!) }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun isNewDeviceAlertsEnabled(): Boolean = prefs.getBoolean(KEY_NEW_DEVICE_ALERTS, true)

    fun setNewDeviceAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NEW_DEVICE_ALERTS, enabled).apply()
    }

    private fun persistProfiles(profiles: List<SavedRouterProfile>) {
        val arr = JSONArray()
        for (p in profiles) {
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("label", p.label)
                    put("routerIp", p.routerIp)
                    put("username", p.username)
                    put("password", p.password)
                    put("model", p.model.name)
                    put("rememberMe", p.rememberMe)
                }
            )
        }
        prefs.edit().putString(KEY_PROFILES_JSON, arr.toString()).apply()
    }

    private companion object {
        const val FILE_NAME = "router_guard_secure_creds_v2"
        const val KEY_PROFILES_JSON = "saved_router_profiles"
        const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_NEW_DEVICE_ALERTS = "new_device_alerts"
    }
}
