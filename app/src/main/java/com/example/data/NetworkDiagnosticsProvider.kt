package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.model.NetworkDiagnostics
import java.net.Inet4Address

class NetworkDiagnosticsProvider(private val context: Context) {

    private fun connectivityManager(): ConnectivityManager? =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    /**
     * Finds an active local Wi-Fi or Ethernet network even when mobile data or VPN
     * is currently set as the system default route (common on Samsung dual-SIM phones).
     */
    @Suppress("DEPRECATION")
    fun findLocalLanNetwork(): Network? {
        val cm = connectivityManager() ?: return null
        val active = cm.activeNetwork
        if (active != null) {
            val caps = cm.getNetworkCapabilities(active)
            if (caps != null && (
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    )
            ) {
                return active
            }
        }
        return cm.allNetworks.firstOrNull { net ->
            val caps = cm.getNetworkCapabilities(net) ?: return@firstOrNull false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }
    }

    fun bindProcessToWifiIfAvailable(): Boolean {
        val cm = connectivityManager() ?: return false
        val wifi = findLocalLanNetwork() ?: return false
        return runCatching { cm.bindProcessToNetwork(wifi) }.getOrDefault(false)
    }

    fun unbindProcessNetwork() {
        val cm = connectivityManager() ?: return
        runCatching { cm.bindProcessToNetwork(null) }
    }

    fun getCurrentDiagnostics(): NetworkDiagnostics {
        val cm = connectivityManager() ?: return NetworkDiagnostics()

        val lanNetwork = findLocalLanNetwork()
        val targetNetwork = lanNetwork ?: cm.activeNetwork ?: return NetworkDiagnostics(
            isConnected = false,
            transportLabel = "غير متصل بالإنترنت"
        )
        val caps = cm.getNetworkCapabilities(targetNetwork) ?: return NetworkDiagnostics(
            isConnected = false,
            transportLabel = "غير متصل"
        )
        val linkProps = cm.getLinkProperties(targetNetwork)

        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val hasVpn = cm.activeNetwork?.let {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } ?: false

        val transportLabel = when {
            isWifi && hasVpn -> "Wi-Fi (VPN نشط)"
            isWifi -> "Wi-Fi"
            isEthernet -> "Ethernet LAN"
            isCellular -> "بيانات الجوال"
            else -> "شبكة أخرى"
        }

        val localIp = linkProps?.linkAddresses
            ?.mapNotNull { it.address as? Inet4Address }
            ?.firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
            ?: ""

        val gatewayIp = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway
            ?.hostAddress
            ?: ""

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?: emptyList()

        return NetworkDiagnostics(
            isConnected = true,
            isWifi = isWifi || isEthernet,
            transportLabel = transportLabel,
            localIp = localIp,
            gatewayIp = gatewayIp,
            dnsServers = dnsServers,
            downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            upstreamKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)
        )
    }
}
