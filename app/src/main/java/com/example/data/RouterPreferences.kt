package com.example.data

import android.content.Context
import com.example.model.RouterInfo
import com.example.model.RouterSettings
import com.example.model.ThemeMode
import com.example.model.WifiBand
import com.example.model.WifiBandConfig
import com.example.model.WifiSecurityMode
import org.json.JSONArray
import org.json.JSONObject

class RouterPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): RouterSettings {
        val remember = prefs.getBoolean(KEY_REMEMBER_PASSWORD, false)
        val themeRaw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(themeRaw) }.getOrDefault(ThemeMode.SYSTEM)
        return RouterSettings(
            gatewayIp = prefs.getString(KEY_GATEWAY_IP, "192.168.1.1")?.ifBlank { "192.168.1.1" } ?: "192.168.1.1",
            username = prefs.getString(KEY_USERNAME, "admin")?.ifBlank { "admin" } ?: "admin",
            password = if (remember) prefs.getString(KEY_PASSWORD, "") ?: "" else "",
            rememberPassword = remember,
            themeMode = themeMode,
            useHttps = prefs.getBoolean(KEY_USE_HTTPS, false)
        )
    }

    fun saveSettings(settings: RouterSettings) {
        prefs.edit()
            .putString(KEY_GATEWAY_IP, settings.gatewayIp.trim().ifBlank { "192.168.1.1" })
            .putString(KEY_USERNAME, settings.username.trim().ifBlank { "admin" })
            .putBoolean(KEY_REMEMBER_PASSWORD, settings.rememberPassword)
            .putString(KEY_PASSWORD, if (settings.rememberPassword) settings.password else "")
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putBoolean(KEY_USE_HTTPS, settings.useHttps)
            .apply()
    }

    fun loadLastRouterInfo(): RouterInfo {
        return RouterInfo(
            productType = prefs.getString(KEY_INFO_PRODUCT, "NC-WR764TGV") ?: "NC-WR764TGV",
            deviceId = prefs.getString(KEY_INFO_ID, "1907016844") ?: "1907016844",
            hardwareVersion = prefs.getString(KEY_INFO_HW, "V1.0.0") ?: "V1.0.0",
            softwareVersion = prefs.getString(KEY_INFO_SW, "WR764TGVSTAD00") ?: "WR764TGVSTAD00",
            macAddress = prefs.getString(KEY_INFO_MAC, "4C:6E:6E:D3:39:5D") ?: "4C:6E:6E:D3:39:5D",
            systemUpTime = prefs.getString(KEY_INFO_UPTIME, "1 hours, 19 mins, 2 secs") ?: "1 hours, 19 mins, 2 secs",
            isLiveFromRouter = false,
            lastUpdatedEpochMs = prefs.getLong(KEY_INFO_UPDATED_AT, 0L).takeIf { it > 0L }
        )
    }

    fun saveRouterInfo(info: RouterInfo) {
        prefs.edit()
            .putString(KEY_INFO_PRODUCT, info.productType)
            .putString(KEY_INFO_ID, info.deviceId)
            .putString(KEY_INFO_HW, info.hardwareVersion)
            .putString(KEY_INFO_SW, info.softwareVersion)
            .putString(KEY_INFO_MAC, info.macAddress)
            .putString(KEY_INFO_UPTIME, info.systemUpTime)
            .putLong(KEY_INFO_UPDATED_AT, info.lastUpdatedEpochMs ?: System.currentTimeMillis())
            .apply()
    }

    fun loadDeviceAliases(): Map<String, String> {
        val raw = prefs.getString(KEY_ALIASES, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                result[k] = json.optString(k)
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun saveDeviceAlias(key: String, alias: String) {
        val current = loadDeviceAliases().toMutableMap()
        if (alias.isBlank()) current.remove(key) else current[key] = alias.trim()
        val json = JSONObject()
        current.forEach { (k, v) -> json.put(k, v) }
        prefs.edit().putString(KEY_ALIASES, json.toString()).apply()
    }

    fun loadBlockedMacs(): Set<String> {
        val raw = prefs.getString(KEY_BLOCKED_MACS, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val mac = arr.optString(i).uppercase()
                if (mac.isNotBlank()) set.add(mac)
            }
            set
        }.getOrDefault(emptySet())
    }

    fun saveBlockedMacs(macs: Set<String>) {
        val arr = JSONArray()
        macs.forEach { arr.put(it.uppercase()) }
        prefs.edit().putString(KEY_BLOCKED_MACS, arr.toString()).apply()
    }

    fun loadWifiConfig(band: WifiBand): WifiBandConfig {
        val prefix = "wifi_${band.id}_"
        val secRaw = prefs.getString("${prefix}sec", WifiSecurityMode.WPA2_PSK.name)
        val sec = runCatching { WifiSecurityMode.valueOf(secRaw ?: "") }
            .getOrDefault(WifiSecurityMode.WPA2_PSK)
        return WifiBandConfig(
            band = band,
            enabled = prefs.getBoolean("${prefix}enabled", true),
            ssid = prefs.getString("${prefix}ssid", "") ?: "",
            password = "",
            securityMode = sec,
            channel = prefs.getString("${prefix}channel", "Auto") ?: "Auto",
            hideSsid = prefs.getBoolean("${prefix}hide", false),
            isLoadedFromRouter = false
        )
    }

    fun saveWifiConfigMeta(config: WifiBandConfig) {
        val prefix = "wifi_${config.band.id}_"
        prefs.edit()
            .putBoolean("${prefix}enabled", config.enabled)
            .putString("${prefix}ssid", config.ssid)
            .putString("${prefix}sec", config.securityMode.name)
            .putString("${prefix}channel", config.channel)
            .putBoolean("${prefix}hide", config.hideSsid)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "nucom_router_prefs"
        private const val KEY_GATEWAY_IP = "gateway_ip"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_REMEMBER_PASSWORD = "remember_password"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_USE_HTTPS = "use_https"

        private const val KEY_INFO_PRODUCT = "info_product"
        private const val KEY_INFO_ID = "info_id"
        private const val KEY_INFO_HW = "info_hw"
        private const val KEY_INFO_SW = "info_sw"
        private const val KEY_INFO_MAC = "info_mac"
        private const val KEY_INFO_UPTIME = "info_uptime"
        private const val KEY_INFO_UPDATED_AT = "info_updated_at"

        private const val KEY_ALIASES = "device_aliases"
        private const val KEY_BLOCKED_MACS = "blocked_macs"
    }
}
