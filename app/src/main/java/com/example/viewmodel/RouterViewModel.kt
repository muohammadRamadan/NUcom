package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NetworkDiagnosticsProvider
import com.example.data.NuComHtmlParser
import com.example.data.NuComRouterClient
import com.example.data.RouterPreferences
import com.example.model.ConnectedDevice
import com.example.model.DeviceConnectionType
import com.example.model.MainTab
import com.example.model.MainUiState
import com.example.model.RebootState
import com.example.model.RouterConnectionStatus
import com.example.model.RouterSettings
import com.example.model.ThemeMode
import com.example.model.WifiBand
import com.example.model.WifiBandConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RouterViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = RouterPreferences(application)
    private val diagnosticsProvider = NetworkDiagnosticsProvider(application)
    private val routerClient = NuComRouterClient()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var rebootJob: Job? = null

    init {
        val settings = preferences.loadSettings()
        val info = preferences.loadLastRouterInfo()
        val aliases = preferences.loadDeviceAliases()
        val blocked = preferences.loadBlockedMacs()
        val wifi24 = preferences.loadWifiConfig(WifiBand.BAND_24GHZ)
        val wifi5 = preferences.loadWifiConfig(WifiBand.BAND_5GHZ)
        val diagnostics = diagnosticsProvider.getCurrentDiagnostics()

        _uiState.update {
            it.copy(
                settings = settings,
                routerInfo = info,
                deviceAliases = aliases,
                blockedMacs = blocked,
                wifi24Config = wifi24,
                wifi5Config = wifi5,
                diagnostics = diagnostics
            )
        }

        refreshRouterStatus()
    }

    fun selectTab(tab: MainTab, webTargetUrl: String? = null) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                webConsoleTargetUrl = if (tab == MainTab.CONSOLE && webTargetUrl != null) {
                    webTargetUrl
                } else {
                    it.webConsoleTargetUrl
                }
            )
        }
    }

    fun consumeWebTargetUrl() {
        _uiState.update { it.copy(webConsoleTargetUrl = null) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun refreshRouterStatus() {
        viewModelScope.launch {
            val diagnostics = diagnosticsProvider.getCurrentDiagnostics()
            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    diagnostics = diagnostics,
                    connectionStatus = if (it.connectionStatus is RouterConnectionStatus.Offline) {
                        RouterConnectionStatus.Checking
                    } else {
                        it.connectionStatus
                    }
                )
            }

            val current = _uiState.value
            val wifiNetwork = diagnosticsProvider.findLocalLanNetwork()
            val snapshot = routerClient.syncRouter(
                settings = current.settings,
                fallbackInfo = current.routerInfo,
                aliases = current.deviceAliases,
                blockedMacs = current.blockedMacs,
                localIp = diagnostics.localIp,
                wifiNetwork = wifiNetwork
            )

            val updatedInfo = snapshot.routerInfo?.also { preferences.saveRouterInfo(it) }
                ?: current.routerInfo.copy(isLiveFromRouter = false)

            val syncedLabel = if (snapshot.status is RouterConnectionStatus.Connected) {
                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            } else {
                current.lastSyncedLabel
            }

            val mergedDevices = mergeDevices(
                existing = current.devices,
                incoming = snapshot.devices,
                gatewayIp = current.settings.gatewayIp,
                localIp = diagnostics.localIp,
                aliases = current.deviceAliases,
                blockedMacs = current.blockedMacs
            )

            _uiState.update { state ->
                val w24 = if (!snapshot.detectedSsid24.isNullOrBlank()) {
                    state.wifi24Config.copy(ssid = snapshot.detectedSsid24, isLoadedFromRouter = true)
                        .also { preferences.saveWifiConfigMeta(it) }
                } else state.wifi24Config

                val w5 = if (!snapshot.detectedSsid5.isNullOrBlank()) {
                    state.wifi5Config.copy(ssid = snapshot.detectedSsid5, isLoadedFromRouter = true)
                        .also { preferences.saveWifiConfigMeta(it) }
                } else state.wifi5Config

                state.copy(
                    isRefreshing = false,
                    connectionStatus = snapshot.status,
                    routerInfo = updatedInfo,
                    devices = mergedDevices,
                    wifi24Config = w24,
                    wifi5Config = w5,
                    lastSyncedLabel = syncedLabel
                )
            }
        }
    }

    fun applyDetectedGateway(gatewayIp: String) {
        if (gatewayIp.isBlank()) return
        val newSettings = _uiState.value.settings.copy(gatewayIp = gatewayIp)
        saveSettings(newSettings)
    }

    fun saveSettings(settings: RouterSettings) {
        val cleaned = settings.copy(
            gatewayIp = settings.gatewayIp.trim().ifBlank { "192.168.1.1" },
            username = settings.username.trim().ifBlank { "admin" }
        )
        preferences.saveSettings(cleaned)
        _uiState.update {
            it.copy(
                settings = cleaned,
                statusBannerMessage = "تم حفظ إعدادات الاتصال بالراوتر"
            )
        }
        refreshRouterStatus()
    }

    fun setThemeMode(mode: ThemeMode) {
        val updated = _uiState.value.settings.copy(themeMode = mode)
        preferences.saveSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun bindWebConsoleToWifi() {
        diagnosticsProvider.bindProcessToWifiIfAvailable()
    }

    fun unbindWebConsoleFromWifi() {
        diagnosticsProvider.unbindProcessNetwork()
    }

    fun pingGateway() {
        viewModelScope.launch {
            _uiState.update { it.copy(isPinging = true, pingResultText = null) }
            val settings = _uiState.value.settings
            val res = routerClient.pingGateway(settings, diagnosticsProvider.findLocalLanNetwork())
            val text = res.fold(
                onSuccess = { ms -> "الراوتر ${settings.gatewayIp} يستجيب خلال $ms ms" },
                onFailure = { "لا توجد استجابة من ${settings.gatewayIp} — تأكد من الواي فاي" }
            )
            _uiState.update { it.copy(isPinging = false, pingResultText = text) }
        }
    }

    // --- Reboot Flow ---

    fun requestRebootConfirmation() {
        _uiState.update { it.copy(rebootState = RebootState.Confirming) }
    }

    fun dismissRebootDialog() {
        if (_uiState.value.rebootState !is RebootState.WaitingRestart &&
            _uiState.value.rebootState !is RebootState.Sending
        ) {
            _uiState.update { it.copy(rebootState = RebootState.Idle) }
        }
    }

    fun cancelRebootWatch() {
        rebootJob?.cancel()
        _uiState.update { it.copy(rebootState = RebootState.Idle) }
    }

    fun confirmReboot() {
        rebootJob?.cancel()
        rebootJob = viewModelScope.launch {
            val settings = _uiState.value.settings
            val wifiNetwork = diagnosticsProvider.findLocalLanNetwork()
            _uiState.update { it.copy(rebootState = RebootState.Sending()) }

            val result = routerClient.rebootRouter(settings, wifiNetwork)
            if (!result.success) {
                _uiState.update {
                    it.copy(
                        rebootState = RebootState.Failed(
                            message = result.message,
                            suggestWebConsole = result.suggestWebConsole
                        )
                    )
                }
                return@launch
            }

            // Wait for router to go down and come back online
            val totalExpected = 65
            var sawOffline = false
            for (elapsed in 1..totalExpected) {
                val statusMsg = when {
                    elapsed <= 10 -> "جارٍ إيقاف الخدمات وحفظ الإعدادات..."
                    elapsed <= 35 -> "الراوتر يعيد التشغيل الآن..."
                    elapsed <= 50 -> "جارٍ إعادة تشغيل شبكتي Wi-Fi 2.4G / 5G..."
                    else -> "جارٍ التحقق من عودة الاتصال بالراوتر..."
                }
                _uiState.update {
                    it.copy(
                        rebootState = RebootState.WaitingRestart(
                            elapsedSeconds = elapsed,
                            totalExpectedSeconds = totalExpected,
                            statusMessage = statusMsg
                        )
                    )
                }
                delay(1000)

                if (elapsed >= 6) {
                    val alive = routerClient.pingGateway(settings, diagnosticsProvider.findLocalLanNetwork()).isSuccess
                    if (!alive) {
                        sawOffline = true
                    } else if (sawOffline || elapsed >= 22) {
                        _uiState.update {
                            it.copy(
                                rebootState = RebootState.Success(
                                    "تمت إعادة تشغيل راوتر NuCom وعاد للعمل بنجاح."
                                )
                            )
                        }
                        refreshRouterStatus()
                        return@launch
                    }
                }
            }

            _uiState.update {
                it.copy(
                    rebootState = RebootState.Success(
                        "انتهت مهلة الانتظار. أعد الاتصال بشبكة الواي فاي إذا لم تعد تلقائياً."
                    )
                )
            }
            refreshRouterStatus()
        }
    }

    // --- Wi-Fi Management ---

    fun updateWifiConfig(updated: WifiBandConfig) {
        _uiState.update {
            if (updated.band == WifiBand.BAND_24GHZ) {
                it.copy(wifi24Config = updated)
            } else {
                it.copy(wifi5Config = updated)
            }
        }
    }

    fun generateStrongPassword(band: WifiBand) {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#!"
        val random = SecureRandom()
        val password = buildString(12) {
            repeat(12) { append(chars[random.nextInt(chars.length)]) }
        }
        val current = if (band == WifiBand.BAND_24GHZ) _uiState.value.wifi24Config else _uiState.value.wifi5Config
        updateWifiConfig(current.copy(password = password))
    }

    fun saveAndApplyWifi(band: WifiBand) {
        viewModelScope.launch {
            val state = _uiState.value
            val config = if (band == WifiBand.BAND_24GHZ) state.wifi24Config else state.wifi5Config
            preferences.saveWifiConfigMeta(config)

            _uiState.update { it.copy(isSavingWifi = true) }
            val result = routerClient.applyWifiSettings(state.settings, config, diagnosticsProvider.findLocalLanNetwork())
            _uiState.update {
                it.copy(
                    isSavingWifi = false,
                    statusBannerMessage = result.message
                )
            }
            if (result.suggestWebConsole && result.suggestedUrl != null) {
                _uiState.update { it.copy(webConsoleTargetUrl = result.suggestedUrl) }
            }
        }
    }

    // --- Connected Devices & LAN Scan ---

    fun scanLanDevices() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val diagnostics = diagnosticsProvider.getCurrentDiagnostics()
            val state = _uiState.value
            if (!diagnostics.isConnected) {
                _uiState.update {
                    it.copy(statusBannerMessage = "يرجى الاتصال بشبكة الواي فاي أولاً لفحص الأجهزة المتصلة.")
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    diagnostics = diagnostics,
                    isScanningDevices = true,
                    scanProgress = 0f
                )
            }

            val scanned = routerClient.scanLocalSubnet(
                gatewayIp = state.settings.gatewayIp,
                localIp = diagnostics.localIp,
                aliases = state.deviceAliases,
                blockedMacs = state.blockedMacs,
                wifiNetwork = diagnosticsProvider.findLocalLanNetwork(),
                onProgress = { progress ->
                    _uiState.update { it.copy(scanProgress = progress) }
                }
            )

            _uiState.update { current ->
                val merged = mergeDevices(
                    existing = current.devices,
                    incoming = scanned,
                    gatewayIp = current.settings.gatewayIp,
                    localIp = diagnostics.localIp,
                    aliases = current.deviceAliases,
                    blockedMacs = current.blockedMacs
                )
                current.copy(
                    isScanningDevices = false,
                    scanProgress = 1f,
                    devices = merged,
                    statusBannerMessage = if (scanned.isEmpty()) {
                        "لم يتم العثور على أجهزة مستجيبة على الشبكة الفرعية."
                    } else {
                        "تم اكتشاف ${merged.size} جهاز نشط على الشبكة."
                    }
                )
            }
        }
    }

    fun renameDevice(device: ConnectedDevice, newAlias: String) {
        val key = if (device.macAddress.isNotBlank()) device.macAddress else device.ipAddress
        preferences.saveDeviceAlias(key, newAlias)
        val updatedAliases = preferences.loadDeviceAliases()
        _uiState.update { state ->
            state.copy(
                deviceAliases = updatedAliases,
                devices = state.devices.map { d ->
                    val dKey = if (d.macAddress.isNotBlank()) d.macAddress else d.ipAddress
                    if (dKey == key) d.copy(alias = newAlias.trim()) else d
                },
                statusBannerMessage = "تم تحديث اسم الجهاز"
            )
        }
    }

    fun toggleBlockDevice(device: ConnectedDevice) {
        viewModelScope.launch {
            val macOrIp = if (device.macAddress.isNotBlank()) device.macAddress else device.ipAddress
            val nextBlocked = !device.isBlocked
            val updatedSet = _uiState.value.blockedMacs.toMutableSet().apply {
                if (nextBlocked) add(macOrIp.uppercase()) else remove(macOrIp.uppercase())
            }
            preferences.saveBlockedMacs(updatedSet)

            _uiState.update { state ->
                state.copy(
                    blockedMacs = updatedSet,
                    devices = state.devices.map { d ->
                        val key = (if (d.macAddress.isNotBlank()) d.macAddress else d.ipAddress).uppercase()
                        if (key == macOrIp.uppercase()) d.copy(isBlocked = nextBlocked) else d
                    }
                )
            }

            val result = routerClient.toggleMacFilterBlock(
                settings = _uiState.value.settings,
                macAddress = device.macAddress,
                block = nextBlocked,
                wifiNetwork = diagnosticsProvider.findLocalLanNetwork()
            )
            _uiState.update { it.copy(statusBannerMessage = result.message) }
        }
    }

    // --- Hybrid WebView Bridge Sync ---

    fun importHtmlFromWebView(rawHtml: String) {
        val current = _uiState.value
        val parsedInfo = NuComHtmlParser.parseDeviceInfo(rawHtml, current.routerInfo)
        val parsedDevices = NuComHtmlParser.parseConnectedDevices(
            html = rawHtml,
            aliases = current.deviceAliases,
            blockedMacs = current.blockedMacs,
            gatewayIp = current.settings.gatewayIp,
            localIp = current.diagnostics.localIp
        )
        val detectedSsid = NuComHtmlParser.extractSsidFromHtml(rawHtml)

        var importedAnything = false
        _uiState.update { state ->
            val newInfo = parsedInfo?.also {
                preferences.saveRouterInfo(it)
                importedAnything = true
            } ?: state.routerInfo

            val newDevices = if (parsedDevices.isNotEmpty()) {
                importedAnything = true
                mergeDevices(
                    existing = state.devices,
                    incoming = parsedDevices,
                    gatewayIp = state.settings.gatewayIp,
                    localIp = state.diagnostics.localIp,
                    aliases = state.deviceAliases,
                    blockedMacs = state.blockedMacs
                )
            } else {
                state.devices
            }

            val newW24 = if (!detectedSsid.isNullOrBlank()) {
                importedAnything = true
                state.wifi24Config.copy(ssid = detectedSsid, isLoadedFromRouter = true)
                    .also { preferences.saveWifiConfigMeta(it) }
            } else {
                state.wifi24Config
            }

            state.copy(
                routerInfo = newInfo,
                devices = newDevices,
                wifi24Config = newW24,
                connectionStatus = if (importedAnything) {
                    RouterConnectionStatus.Connected(
                        latencyMs = 0L,
                        endpoint = state.settings.baseUrl
                    )
                } else state.connectionStatus,
                lastSyncedLabel = if (importedAnything) {
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                } else state.lastSyncedLabel,
                statusBannerMessage = if (importedAnything) {
                    "تم استيراد بيانات الراوتر الحية من الصفحة المفتوحة بنجاح."
                } else {
                    "افتح صفحة Device Info أو الأجهزة المتصلة في الراوتر ثم اضغط استيراد."
                }
            )
        }
    }

    private fun mergeDevices(
        existing: List<ConnectedDevice>,
        incoming: List<ConnectedDevice>,
        gatewayIp: String,
        localIp: String,
        aliases: Map<String, String>,
        blockedMacs: Set<String>
    ): List<ConnectedDevice> {
        val byIp = linkedMapOf<String, ConnectedDevice>()

        fun normalize(device: ConnectedDevice): ConnectedDevice {
            val alias = aliases[device.macAddress] ?: aliases[device.ipAddress] ?: device.alias
            val isBlocked = (device.macAddress.isNotBlank() && blockedMacs.contains(device.macAddress.uppercase())) ||
                blockedMacs.contains(device.ipAddress.uppercase())
            return device.copy(
                alias = alias,
                isBlocked = isBlocked,
                isCurrentPhone = localIp.isNotBlank() && device.ipAddress == localIp,
                isGateway = device.ipAddress == gatewayIp
            )
        }

        existing.forEach { byIp[it.ipAddress] = normalize(it) }
        incoming.forEach { next ->
            val prev = byIp[next.ipAddress]
            byIp[next.ipAddress] = normalize(
                if (prev == null) next else next.copy(
                    macAddress = next.macAddress.ifBlank { prev.macAddress },
                    hostname = next.hostname.ifBlank { prev.hostname },
                    connectionType = if (next.connectionType != DeviceConnectionType.UNKNOWN) next.connectionType else prev.connectionType,
                    leaseTime = next.leaseTime.ifBlank { prev.leaseTime },
                    responseMs = next.responseMs ?: prev.responseMs
                )
            )
        }

        return byIp.values.sortedWith(
            compareByDescending<ConnectedDevice> { it.isGateway }
                .thenByDescending { it.isCurrentPhone }
                .thenBy { it.ipAddress.substringAfterLast(".").toIntOrNull() ?: 999 }
        )
    }
}
