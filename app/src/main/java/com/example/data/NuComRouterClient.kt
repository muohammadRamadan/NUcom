package com.example.data

import android.net.Network
import com.example.model.ConnectedDevice
import com.example.model.DeviceConnectionType
import com.example.model.RouterActionResult
import com.example.model.RouterConnectionStatus
import com.example.model.RouterInfo
import com.example.model.RouterSettings
import com.example.model.WifiBand
import com.example.model.WifiBandConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class RouterSyncSnapshot(
    val status: RouterConnectionStatus,
    val routerInfo: RouterInfo?,
    val devices: List<ConnectedDevice>,
    val detectedSsid24: String?,
    val detectedSsid5: String?
)

class NuComRouterClient {

    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookieStore[url.host] = cookies
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return cookieStore[url.host].orEmpty()
        }
    }

    private fun buildClient(
        wifiNetwork: Network?,
        connectTimeoutMs: Long,
        readTimeoutMs: Long
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            // Force HTTP/1.1 because embedded router servers (Boa/GoAhead/mini_httpd) often choke on HTTP/2
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)

        if (wifiNetwork != null) {
            builder.socketFactory(wifiNetwork.socketFactory)
        }
        return builder.build()
    }

    suspend fun pingGateway(
        settings: RouterSettings,
        wifiNetwork: Network? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        val client = buildClient(wifiNetwork, connectTimeoutMs = 2500, readTimeoutMs = 3000)
        val url = "${settings.baseUrl}/"
        val start = System.currentTimeMillis()
        try {
            val req = buildRequest(url, settings).build()
            client.newCall(req).execute().use {
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                Result.success(elapsed)
            }
        } catch (e: IOException) {
            // Fallback raw TCP port probe in case HTTP server resets HEAD/GET without cookies
            val port = if (settings.useHttps) 443 else 80
            val tcpMs = probeTcpPort(settings.gatewayIp, port, timeoutMs = 1500, wifiNetwork = wifiNetwork)
            if (tcpMs != null) {
                Result.success(tcpMs)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun syncRouter(
        settings: RouterSettings,
        fallbackInfo: RouterInfo,
        aliases: Map<String, String>,
        blockedMacs: Set<String>,
        localIp: String,
        wifiNetwork: Network? = null
    ): RouterSyncSnapshot = withContext(Dispatchers.IO) {
        val client = buildClient(wifiNetwork, connectTimeoutMs = 4000, readTimeoutMs = 5500)
        val fastClient = buildClient(wifiNetwork, connectTimeoutMs = 2000, readTimeoutMs = 2500)
        val baseUrl = settings.baseUrl
        val start = System.currentTimeMillis()

        // 1. Probe root '/', '/index.htm', and '/index.html' in order (matching real Chrome navigation)
        val entryPaths = listOf("/", "/index.htm", "/index.html")
        var rootResult: Triple<Int, String, String>? = null
        var lastError: Throwable? = null

        for (entryPath in entryPaths) {
            val attempt = runCatching {
                val req = buildRequest("$baseUrl$entryPath", settings).build()
                client.newCall(req).execute().use { resp ->
                    Triple(resp.code, resp.body?.string().orEmpty(), resp.request.url.toString())
                }
            }
            if (attempt.isSuccess) {
                val res = attempt.getOrThrow()
                rootResult = res
                if (res.first != 404 && res.second.isNotBlank()) break
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }

        if (rootResult == null) {
            return@withContext RouterSyncSnapshot(
                status = RouterConnectionStatus.Offline(
                    reason = "تعذر الوصول إلى ${settings.gatewayIp} (${lastError?.javaClass?.simpleName ?: "انتهت المهلة"})"
                ),
                routerInfo = null,
                devices = emptyList(),
                detectedSsid24 = null,
                detectedSsid5 = null
            )
        }

        val latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        var (code, body, finalUrl) = rootResult

        // 2. If auth required or login page shown, attempt session login when password is provided
        if ((code == 401 || code == 403 || NuComHtmlParser.isLoginPage(body)) && settings.password.isNotBlank()) {
            tryFormLogin(client, baseUrl, settings, body)
            runCatching {
                val retryReq = buildRequest(finalUrl, settings).build()
                client.newCall(retryReq).execute().use { resp ->
                    code = resp.code
                    body = resp.body?.string().orEmpty()
                    finalUrl = resp.request.url.toString()
                }
            }
        }

        if (code == 401 || code == 403) {
            return@withContext RouterSyncSnapshot(
                status = RouterConnectionStatus.AuthRequired(latencyMs = latencyMs, httpCode = code),
                routerInfo = null,
                devices = emptyList(),
                detectedSsid24 = null,
                detectedSsid5 = null
            )
        }

        // 3. Try parsing device info from main page & common NuCom / Boa / Home Gateway status endpoints
        var parsedInfo = NuComHtmlParser.parseDeviceInfo(body, fallbackInfo)
        val infoPaths = listOf(
            "/",
            "/index.htm",
            "/index.html",
            "/info.html",
            "/info.htm",
            "/status.asp",
            "/status_device.asp",
            "/status_deviceinfo.asp",
            "/cgi-bin/status_deviceinfo.asp",
            "/cgi-bin/status.asp",
            "/devinfo.html"
        )
        if (parsedInfo == null) {
            for (path in infoPaths) {
                val html = fetchTextOrNull(fastClient, "$baseUrl$path", settings) ?: continue
                val info = NuComHtmlParser.parseDeviceInfo(html, fallbackInfo)
                if (info != null) {
                    parsedInfo = info
                    break
                }
            }
        }

        // 4. Parse DHCP / connected devices if firmware exposes them directly
        val dhcpPaths = listOf(
            "/dhcpinfo.asp",
            "/status_dhcp.asp",
            "/lan_dhcp_clients.asp",
            "/cgi-bin/status_dhcp.asp",
            "/cgi-bin/home_lan.asp",
            "/wlstatbl.asp",
            "/associated_devices.asp"
        )
        var devices = NuComHtmlParser.parseConnectedDevices(
            html = body,
            aliases = aliases,
            blockedMacs = blockedMacs,
            gatewayIp = settings.gatewayIp,
            localIp = localIp
        )
        if (devices.isEmpty()) {
            for (path in dhcpPaths) {
                val html = fetchTextOrNull(fastClient, "$baseUrl$path", settings) ?: continue
                val parsed = NuComHtmlParser.parseConnectedDevices(
                    html = html,
                    aliases = aliases,
                    blockedMacs = blockedMacs,
                    gatewayIp = settings.gatewayIp,
                    localIp = localIp
                )
                if (parsed.isNotEmpty()) {
                    devices = parsed
                    break
                }
            }
        }

        // 5. Try detecting current SSID names
        var ssid24: String? = NuComHtmlParser.extractSsidFromHtml(body)
        val ssid5: String? = null
        val wifiPaths = listOf("/wlbasic.asp", "/wireless_basic.asp", "/cgi-bin/home_wireless.asp", "/wlan_basic.asp")
        if (ssid24 == null) {
            for (path in wifiPaths) {
                val html = fetchTextOrNull(fastClient, "$baseUrl$path", settings) ?: continue
                ssid24 = NuComHtmlParser.extractSsidFromHtml(html)
                if (ssid24 != null) break
            }
        }

        val status = if (NuComHtmlParser.isLoginPage(body) && settings.password.isBlank()) {
            RouterConnectionStatus.AuthRequired(latencyMs = latencyMs, httpCode = code)
        } else {
            RouterConnectionStatus.Connected(latencyMs = latencyMs, endpoint = finalUrl)
        }

        RouterSyncSnapshot(
            status = status,
            routerInfo = parsedInfo,
            devices = devices,
            detectedSsid24 = ssid24,
            detectedSsid5 = ssid5
        )
    }

    suspend fun rebootRouter(
        settings: RouterSettings,
        wifiNetwork: Network? = null
    ): RouterActionResult = withContext(Dispatchers.IO) {
        val client = buildClient(wifiNetwork, connectTimeoutMs = 3500, readTimeoutMs = 5000)
        val baseUrl = settings.baseUrl

        val reachable = pingGateway(settings, wifiNetwork).isSuccess
        if (!reachable) {
            return@withContext RouterActionResult(
                success = false,
                message = "لا يمكن الوصول إلى الراوتر (${settings.gatewayIp}). تأكد من أنك متصل بشبكة الواي فاي الخاصة بالراوتر.",
                suggestWebConsole = false
            )
        }

        val rootHtml = fetchTextOrNull(client, "$baseUrl/", settings)
            ?: fetchTextOrNull(client, "$baseUrl/index.htm", settings)
            ?: fetchTextOrNull(client, "$baseUrl/index.html", settings).orEmpty()
        if (settings.password.isNotBlank() && NuComHtmlParser.isLoginPage(rootHtml)) {
            tryFormLogin(client, baseUrl, settings, rootHtml)
        }

        val hidden = NuComHtmlParser.extractHiddenFields(rootHtml)
        val rebootTargets = listOf(
            "/reboot.cgi",
            "/boaform/admin/formReboot",
            "/cgi-bin/reboot.asp",
            "/goform/SysToolReboot",
            "/sysconf_reboot.asp",
            "/cgi-bin/tools_system.asp"
        )

        var confirmedAccepted = false
        for (path in rebootTargets) {
            val url = "$baseUrl$path"
            try {
                val formBuilder = FormBody.Builder()
                    .add("reboot", "Reboot")
                    .add("restart", "1")
                    .add("action", "reboot")
                    .add("reset", "Reboot")
                hidden.forEach { (k, v) -> formBuilder.add(k, v) }

                val req = buildRequest(url, settings)
                    .post(formBuilder.build())
                    .header("Referer", "$baseUrl/")
                    .build()

                client.newCall(req).execute().use { resp ->
                    val text = resp.body?.string().orEmpty().lowercase()
                    if (resp.isSuccessful && (
                            text.contains("reboot") ||
                                text.contains("restart") ||
                                text.contains("restarting") ||
                                text.contains("wait")
                            )
                    ) {
                        confirmedAccepted = true
                    }
                }
                if (confirmedAccepted) break
            } catch (_: IOException) {
                val stillAlive = pingGateway(settings, wifiNetwork).isSuccess
                if (!stillAlive) {
                    confirmedAccepted = true
                    break
                }
            }
        }

        if (confirmedAccepted) {
            RouterActionResult(
                success = true,
                message = "تم قبول أمر إعادة التشغيل من الراوتر. سيبدأ التشغيل خلال ثوانٍ."
            )
        } else {
            RouterActionResult(
                success = false,
                message = "يتطلب هذا الإصدار من نظام الراوتر ($baseUrl) تأكيد إعادة التشغيل مباشرة من لوحة الويب المدمجة لضمان رمز الحماية.",
                suggestWebConsole = true,
                suggestedUrl = "$baseUrl/"
            )
        }
    }

    suspend fun applyWifiSettings(
        settings: RouterSettings,
        config: WifiBandConfig,
        wifiNetwork: Network? = null
    ): RouterActionResult = withContext(Dispatchers.IO) {
        val client = buildClient(wifiNetwork, connectTimeoutMs = 3500, readTimeoutMs = 5000)
        val baseUrl = settings.baseUrl
        if (config.ssid.isBlank()) {
            return@withContext RouterActionResult(success = false, message = "يرجى إدخال اسم شبكة (SSID) صحيح.")
        }
        if (config.securityMode.formValue != "open" && config.password.length < 8) {
            return@withContext RouterActionResult(success = false, message = "يجب أن تتكون كلمة سر الواي فاي من 8 أحرف على الأقل.")
        }

        val reachable = pingGateway(settings, wifiNetwork).isSuccess
        if (!reachable) {
            return@withContext RouterActionResult(
                success = false,
                message = "تعذر الاتصال بالراوتر (${settings.gatewayIp}). اتصل بشبكة الواي فاي الخاصة بالراوتر ثم أعد المحاولة."
            )
        }

        val rootHtml = fetchTextOrNull(client, "$baseUrl/", settings).orEmpty()
        if (settings.password.isNotBlank() && NuComHtmlParser.isLoginPage(rootHtml)) {
            tryFormLogin(client, baseUrl, settings, rootHtml)
        }

        val ssidIndex = if (config.band == WifiBand.BAND_5GHZ) "1" else "0"
        val hidden = NuComHtmlParser.extractHiddenFields(rootHtml)
        val targets = listOf(
            "/boaform/formWlanSetup",
            "/boaform/formWlEncrypt",
            "/cgi-bin/home_wireless.asp",
            "/wlbasic.asp",
            "/wireless_security.asp"
        )

        var applied = false
        for (path in targets) {
            try {
                val form = FormBody.Builder()
                    .add("ssid", config.ssid.trim())
                    .add("wl_ssid", config.ssid.trim())
                    .add("ESSID", config.ssid.trim())
                    .add("pskValue", config.password)
                    .add("wpa_psk", config.password)
                    .add("WPAPSK", config.password)
                    .add("method", config.securityMode.formValue)
                    .add("wlan_idx", ssidIndex)
                    .add("channel", if (config.channel == "Auto") "0" else config.channel)
                    .add("hiddenSSID", if (config.hideSsid) "1" else "0")
                    .add("wlanDisabled", if (config.enabled) "0" else "1")
                    .add("submit-url", path)
                    .add("save", "Apply Changes")
                    .add("Save", "Apply")
                hidden.forEach { (k, v) -> form.add(k, v) }

                val req = buildRequest("$baseUrl$path", settings)
                    .post(form.build())
                    .header("Referer", "$baseUrl/")
                    .build()

                client.newCall(req).execute().use { resp ->
                    val text = resp.body?.string().orEmpty().lowercase()
                    if (resp.isSuccessful && (
                            text.contains("change setting successfully") ||
                                text.contains("applied") ||
                                text.contains("saved") ||
                                text.contains("success")
                            )
                    ) {
                        applied = true
                    }
                }
                if (applied) break
            } catch (_: IOException) {
            }
        }

        if (applied) {
            RouterActionResult(
                success = true,
                message = "تم إرسال إعدادات شبكة ${config.band.shortLabel} بنجاح إلى الراوتر."
            )
        } else {
            RouterActionResult(
                success = false,
                message = "هذا الإصدار من firmware (WR764TGVSTAD00) يستخدم نموذج JS خاص لحفظ الواي فاي. افتح لوحة الراوتر المدمجة (Basic Setup ← Wireless ← Security Settings) لإتمام الحفظ فوراً.",
                suggestWebConsole = true,
                suggestedUrl = "$baseUrl/"
            )
        }
    }

    suspend fun toggleMacFilterBlock(
        settings: RouterSettings,
        macAddress: String,
        block: Boolean,
        wifiNetwork: Network? = null
    ): RouterActionResult = withContext(Dispatchers.IO) {
        if (macAddress.isBlank()) {
            return@withContext RouterActionResult(
                success = false,
                message = "تم تحديث القائمة المحلية. لحظر الجهاز على مستوى الراوتر يُرجى التأكد من وجود عنوان MAC."
            )
        }

        val reachable = pingGateway(settings, wifiNetwork).isSuccess
        if (!reachable) {
            return@withContext RouterActionResult(
                success = false,
                message = "تم حفظ الحالة محلياً فقط (غير متصل بالراوتر الآن). عند الاتصال يمكنك تطبيق الحظر من صفحة الراوتر.",
                suggestWebConsole = false
            )
        }

        val client = buildClient(wifiNetwork, connectTimeoutMs = 3000, readTimeoutMs = 4000)
        val baseUrl = settings.baseUrl
        val endpoints = listOf("/boaform/formFilter", "/cgi-bin/macfilter.asp", "/wlactrl.asp")
        var accepted = false
        for (path in endpoints) {
            try {
                val form = FormBody.Builder()
                    .add("mac", macAddress.replace(":", ""))
                    .add("macAddr", macAddress)
                    .add("filterMode", "1")
                    .add("action", if (block) "add" else "delete")
                    .add("submit-url", path)
                    .build()
                val req = buildRequest("$baseUrl$path", settings)
                    .post(form)
                    .header("Referer", "$baseUrl/")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val text = resp.body?.string().orEmpty().lowercase()
                    if (resp.isSuccessful && (text.contains("success") || text.contains("apply"))) {
                        accepted = true
                    }
                }
                if (accepted) break
            } catch (_: IOException) {
            }
        }

        if (accepted) {
            RouterActionResult(
                success = true,
                message = if (block) "تم حظر الجهاز ($macAddress) على الراوتر." else "تم إلغاء حظر الجهاز ($macAddress)."
            )
        } else {
            RouterActionResult(
                success = false,
                message = if (block) {
                    "تم تعليم الجهاز كمحظور في التطبيق. لتأكيد الحظر على الراوتر افتح صفحة الراوتر المدمجة (MAC Filter)."
                } else {
                    "تمت إزالة علامة الحظر في التطبيق."
                },
                suggestWebConsole = block,
                suggestedUrl = "$baseUrl/"
            )
        }
    }

    suspend fun scanLocalSubnet(
        gatewayIp: String,
        localIp: String,
        aliases: Map<String, String>,
        blockedMacs: Set<String>,
        wifiNetwork: Network? = null,
        onProgress: (Float) -> Unit
    ): List<ConnectedDevice> = withContext(Dispatchers.IO) {
        val seedIp = when {
            localIp.contains(".") -> localIp
            gatewayIp.contains(".") -> gatewayIp
            else -> "192.168.1.1"
        }
        val parts = seedIp.split(".")
        if (parts.size != 4) return@withContext emptyList()
        val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"

        val completed = AtomicInteger(0)
        val total = 254
        val semaphore = Semaphore(24)

        val discovered = coroutineScope {
            (1..254).map { host ->
                async {
                    semaphore.withPermit {
                        val ip = "$prefix.$host"
                        val result = if (ip == localIp) {
                            ConnectedDevice(
                                id = ip,
                                ipAddress = ip,
                                alias = aliases[ip].orEmpty(),
                                hostname = "هذا الهاتف",
                                connectionType = DeviceConnectionType.WIFI_24,
                                isCurrentPhone = true,
                                isGateway = ip == gatewayIp,
                                responseMs = 1L,
                                discoveredVia = "جهازك الحالي"
                            )
                        } else {
                            val probeMs = probeHostLatencyMs(ip, wifiNetwork)
                            if (probeMs != null) {
                                val resolvedName = runCatching {
                                    val hostName = InetAddress.getByName(ip).hostName
                                    if (hostName == ip) "" else hostName
                                }.getOrDefault("")
                                ConnectedDevice(
                                    id = ip,
                                    ipAddress = ip,
                                    hostname = resolvedName,
                                    alias = aliases[ip].orEmpty(),
                                    connectionType = if (ip == gatewayIp) DeviceConnectionType.LAN else DeviceConnectionType.UNKNOWN,
                                    isGateway = ip == gatewayIp,
                                    isBlocked = blockedMacs.contains(ip),
                                    responseMs = probeMs,
                                    discoveredVia = "فحص الشبكة LAN"
                                )
                            } else {
                                null
                            }
                        }
                        val done = completed.incrementAndGet()
                        if (done % 6 == 0 || done == total) {
                            onProgress(done.toFloat() / total.toFloat())
                        }
                        result
                    }
                }
            }.awaitAll().filterNotNull()
        }

        discovered.sortedWith(
            compareByDescending<ConnectedDevice> { it.isGateway }
                .thenByDescending { it.isCurrentPhone }
                .thenBy { it.ipAddress.substringAfterLast(".").toIntOrNull() ?: 999 }
        )
    }

    private fun probeHostLatencyMs(ip: String, wifiNetwork: Network?): Long? {
        val start = System.currentTimeMillis()
        val reachable = runCatching {
            val addr = wifiNetwork?.getByName(ip) ?: InetAddress.getByName(ip)
            addr.isReachable(220)
        }.getOrDefault(false)
        if (reachable) return (System.currentTimeMillis() - start).coerceAtLeast(1L)

        val ports = intArrayOf(80, 443, 53, 62078, 8080)
        for (port in ports) {
            val ms = probeTcpPort(ip, port, timeoutMs = 130, wifiNetwork = wifiNetwork)
            if (ms != null) return ms
        }
        return null
    }

    private fun probeTcpPort(
        ip: String,
        port: Int,
        timeoutMs: Int,
        wifiNetwork: Network?
    ): Long? {
        val start = System.currentTimeMillis()
        return runCatching {
            val socket = wifiNetwork?.socketFactory?.createSocket() ?: Socket()
            socket.use {
                it.connect(InetSocketAddress(ip, port), timeoutMs)
                (System.currentTimeMillis() - start).coerceAtLeast(1L)
            }
        }.getOrNull()
    }

    private fun tryFormLogin(
        client: OkHttpClient,
        baseUrl: String,
        settings: RouterSettings,
        pageHtml: String
    ) {
        val hidden = NuComHtmlParser.extractHiddenFields(pageHtml)
        val loginEndpoints = listOf(
            "/boaform/admin/formLogin",
            "/login.cgi",
            "/cgi-bin/login.asp",
            "/goform/login"
        )
        for (path in loginEndpoints) {
            try {
                val form = FormBody.Builder()
                    .add("username", settings.username)
                    .add("user", settings.username)
                    .add("name", settings.username)
                    .add("password", settings.password)
                    .add("passwd", settings.password)
                    .add("pass", settings.password)
                    .add("submit.htm?login.htm", "Send")
                hidden.forEach { (k, v) -> form.add(k, v) }

                val req = buildRequest("$baseUrl$path", settings)
                    .post(form.build())
                    .header("Referer", "$baseUrl/")
                    .build()
                client.newCall(req).execute().use { /* CookieJar captures session cookie */ }
            } catch (_: IOException) {
            }
        }
    }

    private fun fetchTextOrNull(
        client: OkHttpClient,
        url: String,
        settings: RouterSettings
    ): String? {
        return try {
            val req = buildRequest(url, settings).build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun buildRequest(url: String, settings: RouterSettings): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android) NuComManager/1.0")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Encoding", "identity")
            .header("Connection", "close")
        if (settings.password.isNotBlank()) {
            val basic = Credentials.basic(settings.username, settings.password)
            builder.header("Authorization", basic)
        }
        return builder
    }
}
