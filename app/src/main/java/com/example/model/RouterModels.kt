package com.example.model

enum class MainTab {
    DASHBOARD,
    WIFI,
    DEVICES,
    CONSOLE
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class WifiBand(val id: String, val labelAr: String, val shortLabel: String, val defaultSsidIndex: String) {
    BAND_24GHZ(id = "2.4g", labelAr = "شبكة 2.4 GHz (مدى أوسع)", shortLabel = "2.4 GHz", defaultSsidIndex = "SSID1"),
    BAND_5GHZ(id = "5g", labelAr = "شبكة 5 GHz (سرعة أعلى)", shortLabel = "5 GHz", defaultSsidIndex = "SSID5")
}

enum class WifiSecurityMode(val label: String, val formValue: String) {
    WPA2_PSK("WPA2-PSK (AES)", "wpa2psk"),
    WPA_WPA2_PSK("WPA / WPA2 Mixed", "wpawpa2psk"),
    WPA3_TRANSITION("WPA2 / WPA3", "wpa2wpa3"),
    OPEN("مفتوحة (بدون كلمة سر)", "open")
}

enum class DeviceConnectionType(val labelAr: String) {
    WIFI_24("Wi-Fi 2.4G"),
    WIFI_5("Wi-Fi 5G"),
    LAN("كابل LAN"),
    UNKNOWN("شبكة محلية")
}

enum class DeviceFilter(val labelAr: String) {
    ALL("الكل"),
    WIFI("واي فاي"),
    LAN("كابل LAN"),
    BLOCKED("المحظورة")
}

data class RouterInfo(
    val productType: String = "NC-WR764TGV",
    val deviceId: String = "1907016844",
    val hardwareVersion: String = "V1.0.0",
    val softwareVersion: String = "WR764TGVSTAD00",
    val macAddress: String = "4C:6E:6E:D3:39:5D",
    val systemUpTime: String = "1 hours, 19 mins, 2 secs",
    val isLiveFromRouter: Boolean = false,
    val lastUpdatedEpochMs: Long? = null
)

data class WifiBandConfig(
    val band: WifiBand,
    val enabled: Boolean = true,
    val ssid: String = "",
    val password: String = "",
    val securityMode: WifiSecurityMode = WifiSecurityMode.WPA2_PSK,
    val channel: String = "Auto",
    val hideSsid: Boolean = false,
    val isLoadedFromRouter: Boolean = false
)

data class ConnectedDevice(
    val id: String,
    val ipAddress: String,
    val macAddress: String = "",
    val hostname: String = "",
    val alias: String = "",
    val connectionType: DeviceConnectionType = DeviceConnectionType.UNKNOWN,
    val leaseTime: String = "",
    val isBlocked: Boolean = false,
    val isCurrentPhone: Boolean = false,
    val isGateway: Boolean = false,
    val responseMs: Long? = null,
    val discoveredVia: String = "LAN"
) {
    val displayName: String
        get() = when {
            alias.isNotBlank() -> alias
            isGateway -> "راوتر NuCom NC-WR764TGV"
            isCurrentPhone -> "هذا الهاتف"
            hostname.isNotBlank() && hostname != "*" -> hostname
            else -> "جهاز متصل ($ipAddress)"
        }
}

data class NetworkDiagnostics(
    val isConnected: Boolean = false,
    val isWifi: Boolean = false,
    val transportLabel: String = "غير متصل",
    val localIp: String = "",
    val gatewayIp: String = "",
    val dnsServers: List<String> = emptyList(),
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val wifiSsidHint: String = ""
)

data class RouterSettings(
    val gatewayIp: String = "192.168.1.1",
    val username: String = "admin",
    val password: String = "",
    val rememberPassword: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useHttps: Boolean = false
) {
    val baseUrl: String
        get() = "${if (useHttps) "https" else "http"}://${gatewayIp.trim().trimEnd('/')}"
}

sealed class RouterConnectionStatus {
    data object Checking : RouterConnectionStatus()
    data class Connected(val latencyMs: Long, val endpoint: String) : RouterConnectionStatus()
    data class AuthRequired(val latencyMs: Long, val httpCode: Int) : RouterConnectionStatus()
    data class Offline(val reason: String) : RouterConnectionStatus()
}

sealed class RebootState {
    data object Idle : RebootState()
    data object Confirming : RebootState()
    data class Sending(val message: String = "جارٍ إرسال أمر إعادة التشغيل إلى الراوتر...") : RebootState()
    data class WaitingRestart(
        val elapsedSeconds: Int,
        val totalExpectedSeconds: Int,
        val statusMessage: String
    ) : RebootState()
    data class Success(val message: String) : RebootState()
    data class Failed(val message: String, val suggestWebConsole: Boolean = true) : RebootState()
}

data class RouterActionResult(
    val success: Boolean,
    val message: String,
    val suggestWebConsole: Boolean = false,
    val suggestedUrl: String? = null
)

data class MainUiState(
    val currentTab: MainTab = MainTab.DASHBOARD,
    val settings: RouterSettings = RouterSettings(),
    val routerInfo: RouterInfo = RouterInfo(),
    val connectionStatus: RouterConnectionStatus = RouterConnectionStatus.Checking,
    val diagnostics: NetworkDiagnostics = NetworkDiagnostics(),
    val wifi24Config: WifiBandConfig = WifiBandConfig(band = WifiBand.BAND_24GHZ),
    val wifi5Config: WifiBandConfig = WifiBandConfig(band = WifiBand.BAND_5GHZ),
    val devices: List<ConnectedDevice> = emptyList(),
    val isScanningDevices: Boolean = false,
    val scanProgress: Float = 0f,
    val isSavingWifi: Boolean = false,
    val isRefreshing: Boolean = false,
    val rebootState: RebootState = RebootState.Idle,
    val webConsoleTargetUrl: String? = null,
    val statusBannerMessage: String? = null,
    val lastSyncedLabel: String? = null,
    val deviceAliases: Map<String, String> = emptyMap(),
    val blockedMacs: Set<String> = emptySet(),
    val pingResultText: String? = null,
    val isPinging: Boolean = false
)
