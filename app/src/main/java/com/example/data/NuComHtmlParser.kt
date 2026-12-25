package com.example.data

import com.example.model.ConnectedDevice
import com.example.model.DeviceConnectionType
import com.example.model.RouterInfo
import java.util.Locale

object NuComHtmlParser {

    private val stripTagsRegex = Regex("<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")
    private val trRegex = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val cellRegex = Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val ipv4Regex = Regex("\\b(10\\.|172\\.(1[6-9]|2\\d|3[01])\\.|192\\.168\\.)\\d{1,3}\\.\\d{1,3}\\b")
    private val macRegex = Regex("\\b([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b")
    private val hiddenInputRegex = Regex(
        "<input[^>]*type=[\"']?hidden[\"']?[^>]*name=[\"']([^\"']+)[\"'][^>]*value=[\"']([^\"']*)[\"'][^>]*>",
        RegexOption.IGNORE_CASE
    )
    private val inputValueByNameRegexCache = mutableMapOf<String, Regex>()

    fun parseDeviceInfo(html: String, fallback: RouterInfo = RouterInfo()): RouterInfo? {
        val map = extractKeyValuePairs(html)
        if (map.isEmpty()) {
            val text = cleanText(html)
            if (!text.contains("Product Type", ignoreCase = true) &&
                !text.contains("NC-WR764TGV", ignoreCase = true) &&
                !text.contains("Software Version", ignoreCase = true) &&
                !text.contains("MAC Address", ignoreCase = true)
            ) {
                return null
            }
        }

        val productType = findValue(map, "product type", "model name", "model", "device name")
        val deviceId = findValue(map, "device id", "serial number", "serial no", "sn")
        val hwVersion = findValue(map, "hardware version", "hw version", "h/w version")
        val swVersion = findValue(map, "software version", "firmware version", "sw version", "s/w version")
        val macAddress = findValue(map, "mac address", "lan mac", "wan mac", "bssid")
            ?.let { normalizeMac(it) }
        val uptime = findValue(map, "system up time", "uptime", "up time", "system uptime")

        val matchedCount = listOfNotNull(productType, deviceId, hwVersion, swVersion, macAddress, uptime).size
        if (matchedCount < 2) return null

        return RouterInfo(
            productType = productType?.ifBlank { fallback.productType } ?: fallback.productType,
            deviceId = deviceId?.ifBlank { fallback.deviceId } ?: fallback.deviceId,
            hardwareVersion = hwVersion?.ifBlank { fallback.hardwareVersion } ?: fallback.hardwareVersion,
            softwareVersion = swVersion?.ifBlank { fallback.softwareVersion } ?: fallback.softwareVersion,
            macAddress = macAddress?.ifBlank { fallback.macAddress } ?: fallback.macAddress,
            systemUpTime = uptime?.ifBlank { fallback.systemUpTime } ?: fallback.systemUpTime,
            isLiveFromRouter = true,
            lastUpdatedEpochMs = System.currentTimeMillis()
        )
    }

    fun parseConnectedDevices(
        html: String,
        aliases: Map<String, String> = emptyMap(),
        blockedMacs: Set<String> = emptySet(),
        gatewayIp: String = "192.168.1.1",
        localIp: String = ""
    ): List<ConnectedDevice> {
        val found = linkedMapOf<String, ConnectedDevice>()
        val rows = trRegex.findAll(html)

        for (row in rows) {
            val rowHtml = row.groupValues[1]
            val cells = cellRegex.findAll(rowHtml)
                .map { cleanText(it.groupValues[1]) }
                .filter { it.isNotBlank() }
                .toList()
            if (cells.size < 2) continue

            val ip = cells.firstNotNullOfOrNull { ipv4Regex.find(it)?.value } ?: continue
            val mac = cells.firstNotNullOfOrNull { macRegex.find(it)?.value }?.let { normalizeMac(it) } ?: ""
            val joined = cells.joinToString(" ").lowercase(Locale.US)

            val connectionType = when {
                joined.contains("5g") || joined.contains("5ghz") || joined.contains("wlan1") || joined.contains("ra0") ->
                    DeviceConnectionType.WIFI_5
                joined.contains("2.4") || joined.contains("wlan") || joined.contains("wifi") || joined.contains("wi-fi") || joined.contains("ssid") ->
                    DeviceConnectionType.WIFI_24
                joined.contains("eth") || joined.contains("lan") || joined.contains("wired") ->
                    DeviceConnectionType.LAN
                else -> DeviceConnectionType.UNKNOWN
            }

            val lease = cells.firstOrNull {
                val lower = it.lowercase(Locale.US)
                (lower.contains(":") && !macRegex.matches(it) && !ipv4Regex.matches(it)) ||
                    lower.contains("day") || lower.contains("hour") || lower.contains("min") || lower.contains("sec")
            } ?: ""

            val hostname = cells.firstOrNull { cell ->
                cell != ip &&
                    !macRegex.containsMatchIn(cell) &&
                    !ipv4Regex.containsMatchIn(cell) &&
                    cell != lease &&
                    cell.length in 2..40 &&
                    !cell.equals("active", ignoreCase = true) &&
                    !cell.equals("static", ignoreCase = true) &&
                    !cell.equals("dhcp", ignoreCase = true) &&
                    !cell.equals("ethernet", ignoreCase = true) &&
                    !cell.equals("lan", ignoreCase = true) &&
                    !cell.equals("wireless", ignoreCase = true)
            } ?: ""

            val key = if (mac.isNotBlank()) mac else ip
            val alias = aliases[mac] ?: aliases[ip] ?: ""

            found[key] = ConnectedDevice(
                id = key,
                ipAddress = ip,
                macAddress = mac,
                hostname = hostname,
                alias = alias,
                connectionType = connectionType,
                leaseTime = lease,
                isBlocked = mac.isNotBlank() && blockedMacs.contains(mac),
                isCurrentPhone = localIp.isNotBlank() && ip == localIp,
                isGateway = ip == gatewayIp,
                discoveredVia = "راوتر DHCP"
            )
        }

        return found.values.toList()
    }

    fun extractSsidFromHtml(html: String): String? {
        val candidates = listOf("ssid", "wl_ssid", "wlan_ssid", "SSID", "wireless_ssid", "ssidName")
        for (name in candidates) {
            val value = extractInputValue(html, name)
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    fun extractHiddenFields(html: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        hiddenInputRegex.findAll(html).forEach { match ->
            map[match.groupValues[1]] = match.groupValues[2]
        }
        return map
    }

    fun extractInputValue(html: String, fieldName: String): String? {
        val regex = inputValueByNameRegexCache.getOrPut(fieldName) {
            Regex(
                "<input[^>]*name=[\"']${Regex.escape(fieldName)}[\"'][^>]*value=[\"']([^\"']*)[\"'][^>]*>",
                RegexOption.IGNORE_CASE
            )
        }
        return regex.find(html)?.groupValues?.getOrNull(1)?.trim()
    }

    fun isLoginPage(html: String): Boolean {
        val lower = html.lowercase(Locale.US)
        val hasPasswordField = lower.contains("type=\"password\"") || lower.contains("type='password'") || lower.contains("type=password")
        val hasDeviceInfo = lower.contains("product type") && lower.contains("software version")
        return hasPasswordField && !hasDeviceInfo
    }

    private fun extractKeyValuePairs(html: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        trRegex.findAll(html).forEach { match ->
            val cells = cellRegex.findAll(match.groupValues[1])
                .map { cleanText(it.groupValues[1]) }
                .filter { it.isNotBlank() }
                .toList()
            if (cells.size >= 2) {
                val key = cells[0].trimEnd(':', '：').trim().lowercase(Locale.US)
                val value = cells[1].trim()
                if (key.isNotBlank() && value.isNotBlank() && key.length <= 45 && value.length <= 100) {
                    result[key] = value
                }
            }
        }
        return result
    }

    private fun findValue(map: Map<String, String>, vararg candidateKeys: String): String? {
        for (candidate in candidateKeys) {
            map[candidate]?.let { return it }
        }
        for (candidate in candidateKeys) {
            map.entries.firstOrNull { it.key.contains(candidate) }?.value?.let { return it }
        }
        return null
    }

    private fun normalizeMac(raw: String): String {
        val clean = macRegex.find(raw)?.value ?: raw.trim()
        return clean.replace('-', ':').uppercase(Locale.US)
    }

    private fun cleanText(html: String): String {
        return html
            .replace(stripTagsRegex, " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#58;", ":")
            .replace(whitespaceRegex, " ")
            .trim()
    }
}
