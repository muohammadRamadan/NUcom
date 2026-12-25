package com.example

import com.example.data.NuComHtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NuComHtmlParserTest {

    @Test
    fun parsesExactNuComDeviceInfoTable() {
        val html = """
            <html>
              <body>
                <h1>NC-WR764TGV Home Gateway</h1>
                <table>
                  <tr><td>Product Type:</td><td>NC-WR764TGV</td></tr>
                  <tr><td>Device ID:</td><td>1907016844</td></tr>
                  <tr><td>Hardware Version:</td><td>V1.0.0</td></tr>
                  <tr><td>Software Version:</td><td>WR764TGVSTAD00</td></tr>
                  <tr><td>MAC Address:</td><td>4C:6E:6E:D3:39:5D</td></tr>
                  <tr><td>System Up Time:</td><td>1 hours, 19 mins, 2 secs</td></tr>
                </table>
              </body>
            </html>
        """.trimIndent()

        val parsed = NuComHtmlParser.parseDeviceInfo(html)
        assertNotNull(parsed)
        assertEquals("NC-WR764TGV", parsed?.productType)
        assertEquals("1907016844", parsed?.deviceId)
        assertEquals("V1.0.0", parsed?.hardwareVersion)
        assertEquals("WR764TGVSTAD00", parsed?.softwareVersion)
        assertEquals("4C:6E:6E:D3:39:5D", parsed?.macAddress)
        assertEquals("1 hours, 19 mins, 2 secs", parsed?.systemUpTime)
        assertTrue(parsed?.isLiveFromRouter == true)
    }

    @Test
    fun parsesConnectedDevicesTable() {
        val html = """
            <table>
              <tr><th>Hostname</th><th>IP</th><th>MAC</th><th>Interface</th></tr>
              <tr><td>LivingRoom-TV</td><td>192.168.1.25</td><td>aa-bb-cc-11-22-33</td><td>WLAN 5GHz</td></tr>
              <tr><td>Desktop-PC</td><td>192.168.1.12</td><td>11:22:33:44:55:66</td><td>Ethernet LAN</td></tr>
            </table>
        """.trimIndent()

        val devices = NuComHtmlParser.parseConnectedDevices(
            html = html,
            aliases = mapOf("AA:BB:CC:11:22:33" to "تلفاز الصالة"),
            blockedMacs = setOf("11:22:33:44:55:66"),
            gatewayIp = "192.168.1.1",
            localIp = "192.168.1.20"
        )

        assertEquals(2, devices.size)
        assertEquals("تلفاز الصالة", devices[0].displayName)
        assertEquals("AA:BB:CC:11:22:33", devices[0].macAddress)
        assertTrue(devices[1].isBlocked)
    }
}
