package com.netenv.monitor.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager
import com.netenv.monitor.domain.model.NetworkTelemetry
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

class NetworkTelemetryReader(private val context: Context) {

    fun read(): NetworkTelemetry {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val link = network?.let { cm.getLinkProperties(it) }
        val transports = mutableListOf<String>()
        if (caps != null) {
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) transports += "Wi-Fi"
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) transports += cellularLabel()
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) transports += "以太网"
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) transports += "VPN"
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) transports += "蓝牙"
            if (Build.VERSION.SDK_INT >= 31 && caps.hasTransport(NetworkCapabilities.TRANSPORT_USB)) transports += "USB"
        }
        val vpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true ||
            cm.allNetworks.any { n ->
                cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        val wifi = readWifi(caps)
        val local4 = mutableListOf<String>()
        val local6 = mutableListOf<String>()
        link?.linkAddresses?.forEach { addr ->
            val host = addr.address.hostAddress?.substringBefore('%') ?: return@forEach
            when (addr.address) {
                is Inet4Address -> if (!addr.address.isLoopbackAddress) local4 += host
                is Inet6Address -> if (!addr.address.isLoopbackAddress && !addr.address.isLinkLocalAddress) local6 += host
            }
        }
        if (local4.isEmpty() && local6.isEmpty()) {
            collectInterfaceAddresses(local4, local6)
        }
        val dns = link?.dnsServers?.mapNotNull { it.hostAddress?.substringBefore('%') }.orEmpty()
        val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val label = when {
            transports.isEmpty() && !connected -> "无网络"
            transports.isEmpty() -> "已连接"
            else -> transports.joinToString(" + ")
        }
        return NetworkTelemetry(
            connected = connected,
            transportLabel = label,
            transports = transports,
            vpnActive = vpnActive,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            metered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true,
            localIpv4 = local4.distinct(),
            localIpv6 = local6.distinct(),
            dnsServers = dns.distinct(),
            wifiRssi = wifi.rssi,
            wifiLinkSpeedMbps = wifi.linkSpeed,
            wifiFrequencyMhz = wifi.frequency,
            wifiNote = wifi.note,
            interfaceName = link?.interfaceName,
            downstreamKbps = caps?.linkDownstreamBandwidthKbps,
            upstreamKbps = caps?.linkUpstreamBandwidthKbps,
        )
    }

    @SuppressLint("MissingPermission")
    private fun cellularLabel(): String {
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            val type = if (Build.VERSION.SDK_INT >= 30) tm.dataNetworkType else {
                @Suppress("DEPRECATION")
                tm.networkType
            }
            when (type) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G"
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA,
                TelephonyManager.NETWORK_TYPE_UMTS,
                TelephonyManager.NETWORK_TYPE_EVDO_0,
                TelephonyManager.NETWORK_TYPE_EVDO_A,
                TelephonyManager.NETWORK_TYPE_EVDO_B,
                TelephonyManager.NETWORK_TYPE_EHRPD,
                -> "3G"
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GPRS,
                TelephonyManager.NETWORK_TYPE_CDMA,
                TelephonyManager.NETWORK_TYPE_1xRTT,
                TelephonyManager.NETWORK_TYPE_IDEN,
                -> "2G"
                else -> "移动网络"
            }
        } catch (_: SecurityException) {
            "移动网络"
        } catch (_: Throwable) {
            "移动网络"
        }
    }

    private data class WifiSnapshot(
        val rssi: Int?,
        val linkSpeed: Int?,
        val frequency: Int?,
        val note: String?,
    )

    @SuppressLint("MissingPermission")
    private fun readWifi(caps: NetworkCapabilities?): WifiSnapshot {
        val wifiTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        if (!wifiTransport && caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true) {
            // Still try if Wi-Fi is the underlying network behind VPN.
        }
        return try {
            val infoFromCaps = if (Build.VERSION.SDK_INT >= 29) {
                caps?.transportInfo as? WifiInfo
            } else {
                null
            }
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val info = infoFromCaps ?: wifiManager.connectionInfo
            if (info == null || info.networkId == -1 && info.rssi <= -127) {
                WifiSnapshot(null, null, null, "当前未连接 Wi-Fi，或系统未提供无线详情")
            } else {
                val rssi = info.rssi.takeIf { it < 0 && it > -127 }
                val speed = info.linkSpeed.takeIf { it > 0 }
                val freq = if (Build.VERSION.SDK_INT >= 21) info.frequency.takeIf { it > 0 } else null
                val note = if (info.ssid.isNullOrBlank() || info.ssid.contains("unknown", true)) {
                    "未申请定位权限，SSID 可能隐藏；信号强度与速率仍可显示"
                } else {
                    null
                }
                WifiSnapshot(rssi, speed, freq, note)
            }
        } catch (_: SecurityException) {
            WifiSnapshot(null, null, null, "系统限制了 Wi-Fi 详情读取，已跳过定位权限")
        } catch (_: Throwable) {
            WifiSnapshot(null, null, null, "无法读取 Wi-Fi 详情")
        }
    }

    private fun collectInterfaceAddresses(local4: MutableList<String>, local6: MutableList<String>) {
        runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { nif ->
                if (!nif.isUp || nif.isLoopback) return@forEach
                nif.inetAddresses.toList().forEach { addr ->
                    val host = addr.hostAddress?.substringBefore('%') ?: return@forEach
                    when (addr) {
                        is Inet4Address -> if (!addr.isLoopbackAddress) local4 += host
                        is Inet6Address -> if (!addr.isLoopbackAddress && !addr.isLinkLocalAddress) local6 += host
                    }
                }
            }
        }
    }
}
