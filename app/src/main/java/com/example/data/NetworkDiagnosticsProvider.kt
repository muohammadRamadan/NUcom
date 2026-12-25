package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.model.NetworkDiagnostics
import java.net.Inet4Address

class NetworkDiagnosticsProvider(private val context: Context) {

    fun getCurrentDiagnostics(): NetworkDiagnostics {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkDiagnostics()

        val activeNetwork = cm.activeNetwork ?: return NetworkDiagnostics(
            isConnected = false,
            transportLabel = "غير متصل بالإنترنت"
        )
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkDiagnostics(
            isConnected = false,
            transportLabel = "غير متصل"
        )
        val linkProps = cm.getLinkProperties(activeNetwork)

        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)

        val transportLabel = when {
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
