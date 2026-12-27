package com.netenv.monitor.domain.report

import com.netenv.monitor.domain.model.ConsistencyReport
import com.netenv.monitor.domain.model.LatencyResult
import com.netenv.monitor.domain.model.MergedIpIntel
import com.netenv.monitor.domain.model.NetworkTelemetry
import com.netenv.monitor.domain.model.SpeedSample
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportFormatter {

    fun format(
        intel: MergedIpIntel?,
        telemetry: NetworkTelemetry?,
        consistency: ConsistencyReport?,
        latency: List<LatencyResult>,
        speed: SpeedSample?,
        generatedAt: Long = System.currentTimeMillis(),
    ): String {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date(generatedAt))
        return buildString {
            appendLine("网境通 · 网络环境检测报告")
            appendLine("生成时间：$time")
            appendLine()
            appendLine("【出口 IP 与纯净度】")
            if (intel == null) {
                appendLine("尚未完成出口检测")
            } else {
                appendLine("IPv4：${intel.ipv4 ?: "未检测到"}")
                appendLine("IPv6：${intel.ipv6 ?: "未检测到"}")
                appendLine("位置：${listOfNotNull(intel.country, intel.region, intel.city).joinToString(" / ").ifBlank { "未知" }}")
                appendLine("ISP / 组织：${intel.isp ?: intel.org ?: "未知"}")
                appendLine("ASN：${listOfNotNull(intel.asn, intel.asnName).joinToString(" ").ifBlank { "未知" }}")
                appendLine("IP 类型：${intel.ipType.labelZh}")
                appendLine("原生属性：${intel.nativeHint.labelZh}（${intel.nativeDetail}）")
                appendLine("纯净度：${intel.purity.score} / 100 · 等级 ${intel.purity.grade.label}（${intel.purity.grade.titleZh}）")
                appendLine("风险标记：${flagLine(intel)}")
                appendLine("情报源：成功 ${intel.successfulSources} / 失败 ${intel.failedSources}")
                appendLine("评分说明：")
                intel.purity.reasons.forEach { reason ->
                    val sign = if (reason.delta > 0) "+${reason.delta}" else reason.delta.toString()
                    appendLine("  $sign  ${reason.title} — ${reason.detail}")
                }
            }
            appendLine()
            appendLine("【本机网络状态】")
            if (telemetry == null) {
                appendLine("尚未读取本机网络")
            } else {
                appendLine("连接：${if (telemetry.connected) "已连接" else "未连接"} · ${telemetry.transportLabel}")
                appendLine("VPN 隧道：${if (telemetry.vpnActive) "活动" else "未检测到"}")
                appendLine("本地 IPv4：${telemetry.localIpv4.joinToString().ifBlank { "无" }}")
                appendLine("本地 IPv6：${telemetry.localIpv6.joinToString().ifBlank { "无" }}")
                appendLine("DNS：${telemetry.dnsServers.joinToString().ifBlank { "未知" }}")
                if (telemetry.wifiRssi != null || telemetry.wifiLinkSpeedMbps != null) {
                    appendLine(
                        "Wi-Fi：RSSI ${telemetry.wifiRssi ?: "-"} dBm · 速率 ${telemetry.wifiLinkSpeedMbps ?: "-"} Mbps · 频率 ${telemetry.wifiFrequencyMhz ?: "-"} MHz",
                    )
                }
                telemetry.wifiNote?.let { appendLine("Wi-Fi 备注：$it") }
            }
            speed?.let {
                appendLine("实时速率：下行 ${formatSpeed(it.rxBytesPerSec)} · 上行 ${formatSpeed(it.txBytesPerSec)}")
            }
            appendLine()
            appendLine("【延迟探测】")
            if (latency.isEmpty()) {
                appendLine("尚未测试")
            } else {
                latency.forEach { item ->
                    val ms = item.latencyMs?.let { "$it ms" } ?: "超时/失败"
                    appendLine("${item.target.name}（${item.target.host}）：$ms · ${item.statusLabel}")
                }
            }
            appendLine()
            appendLine("【环境一致性】")
            if (consistency == null) {
                appendLine("尚未检测")
            } else {
                appendLine("结论：${consistency.level.labelZh} · 得分 ${consistency.score}")
                appendLine("系统时区：${consistency.deviceTimeZone}")
                appendLine("系统区域：${consistency.deviceLocale}")
                appendLine("SIM：${consistency.simSummary}")
                consistency.findings.forEach { finding ->
                    appendLine("- ${finding.title}：${finding.detail}")
                }
            }
            appendLine()
            appendLine("本报告由网境通在本机生成，仅供网络环境自检参考。")
        }
    }

    fun formatSpeed(bytesPerSec: Double): String {
        val value = bytesPerSec.coerceAtLeast(0.0)
        return when {
            value >= 1024 * 1024 -> String.format(Locale.US, "%.2f MB/s", value / (1024 * 1024))
            value >= 1024 -> String.format(Locale.US, "%.1f KB/s", value / 1024)
            else -> String.format(Locale.US, "%.0f B/s", value)
        }
    }

    private fun flagLine(intel: MergedIpIntel): String {
        val flags = intel.flags
        val parts = buildList {
            if (flags.proxy) add("Proxy")
            if (flags.vpn) add("VPN")
            if (flags.tor) add("Tor")
            if (flags.hosting || flags.datacenter) add("Hosting")
            if (flags.mobile) add("Mobile")
            if (flags.abuser) add("Abuser")
            if (flags.anycast) add("Anycast")
        }
        return parts.joinToString(" / ").ifBlank { "未发现 Proxy / VPN / Tor / Hosting 标记" }
    }
}
