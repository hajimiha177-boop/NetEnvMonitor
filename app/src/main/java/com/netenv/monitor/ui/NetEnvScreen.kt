package com.netenv.monitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netenv.monitor.domain.model.ConsistencyLevel
import com.netenv.monitor.domain.model.FindingSeverity
import com.netenv.monitor.domain.model.IpType
import com.netenv.monitor.domain.model.LatencyResult
import com.netenv.monitor.domain.model.MergedIpIntel
import com.netenv.monitor.domain.model.PurityGrade
import com.netenv.monitor.domain.report.ReportFormatter
import com.netenv.monitor.ui.theme.Amber
import com.netenv.monitor.ui.theme.Bg
import com.netenv.monitor.ui.theme.Cyan
import com.netenv.monitor.ui.theme.Red
import com.netenv.monitor.ui.theme.Stroke
import com.netenv.monitor.ui.theme.Surface
import com.netenv.monitor.ui.theme.SurfaceAlt
import com.netenv.monitor.ui.theme.Teal
import com.netenv.monitor.ui.theme.TextPrimary
import com.netenv.monitor.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetEnvScreen(
    viewModel: NetEnvViewModel,
    onCopyReport: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(containerColor = Bg) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refreshAll() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { HeaderBar(state, viewModel, onCopyReport) }
                if (state.loading) {
                    item { LoadingCard() }
                }
                state.error?.let { message ->
                    item { ErrorCard(message) { viewModel.refreshAll() } }
                }
                item { ExitIpCard(state.intel) }
                item { PurityCard(state.intel) }
                item { NetworkCard(state) }
                item { SpeedCard(state) }
                item { LatencyCard(state, viewModel) }
                item { ConsistencyCard(state) }
                item { SourceCard(state.intel) }
            }
        }
    }
}

@Composable
private fun HeaderBar(
    state: NetEnvUiState,
    viewModel: NetEnvViewModel,
    onCopyReport: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF102033), Color(0xFF0C1626))))
            .border(1.dp, Stroke, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF16324A)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = Cyan)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("网境通", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("网络环境监测", color = TextSecondary, fontSize = 13.sp)
            }
            StatusChip(state)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(if (state.liveMonitoring) "实时监测" else "已暂停", color = TextPrimary, fontWeight = FontWeight.Medium)
                Text(
                    state.lastUpdatedMs?.let { "更新于 ${formatTime(it)}" } ?: "等待首次检测",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }
            Switch(checked = state.liveMonitoring, onCheckedChange = viewModel::setLiveMonitoring)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.refreshAll() },
                colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color(0xFF003544)),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("重新检测")
            }
            FilledTonalButton(
                onClick = { onCopyReport(viewModel.buildReport()) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (state.copiedHint) "已复制" else "复制检测报告")
            }
        }
    }
}

@Composable
private fun StatusChip(state: NetEnvUiState) {
    val vpn = state.telemetry?.vpnActive == true
    val connected = state.telemetry?.connected == true
    val color = when {
        !connected -> Red
        vpn -> Amber
        else -> Teal
    }
    val label = when {
        state.telemetry == null -> "检测中"
        !connected -> "离线"
        vpn -> "VPN 活动"
        else -> state.telemetry.transportLabel
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LoadingCard() {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Cyan, strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Text("正在并发查询出口情报与本机网络…", color = TextPrimary)
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    CardBox {
        Text("检测遇到问题", color = Red, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(message, color = TextSecondary)
        TextButton(onClick = onRetry) { Text("重试") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExitIpCard(intel: MergedIpIntel?) {
    CardBox {
        SectionTitle("出口 IP 与归属", Icons.Outlined.Wifi)
        Spacer(Modifier.height(10.dp))
        InfoRow("IPv4", intel?.ipv4 ?: "未检测到")
        InfoRow("IPv6", intel?.ipv6 ?: "未检测到")
        InfoRow("国家 / 地区", listOfNotNull(intel?.country, intel?.countryCode?.let { "($it)" }).joinToString(" ").ifBlank { "未知" })
        InfoRow("省州 / 城市", listOfNotNull(intel?.region, intel?.city).joinToString(" / ").ifBlank { "未知" })
        InfoRow("ISP / 组织", intel?.isp ?: intel?.org ?: "未知")
        InfoRow("ASN", listOfNotNull(intel?.asn, intel?.asnName).joinToString("  ").ifBlank { "未知" })
        InfoRow("主机名", intel?.hostname ?: "未知")
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Badge(intel?.ipType?.labelZh ?: "类型未知", typeColor(intel?.ipType))
            Badge(intel?.nativeHint?.labelZh ?: "原生属性未知", if (intel?.nativeHint?.name == "NATIVE") Teal else Amber)
            if (intel?.flags?.proxy == true) Badge("Proxy", Red)
            if (intel?.flags?.vpn == true) Badge("VPN", Red)
            if (intel?.flags?.tor == true) Badge("Tor", Red)
            if (intel?.flags?.hosting == true || intel?.flags?.datacenter == true) Badge("Hosting", Amber)
            if (intel?.flags?.mobile == true) Badge("Mobile", Cyan)
            if (intel?.flags?.abuser == true) Badge("Abuser", Red)
        }
        intel?.nativeDetail?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PurityCard(intel: MergedIpIntel?) {
    CardBox {
        SectionTitle("纯净度评分", Icons.Outlined.Shield)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(intel?.purity?.score ?: 0, gradeColor(intel?.purity?.grade))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    "${intel?.purity?.score ?: "--"} / 100",
                    color = TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    intel?.purity?.grade?.let { "等级 ${it.label} · ${it.titleZh}" } ?: "等待评分",
                    color = gradeColor(intel?.purity?.grade),
                    fontWeight = FontWeight.SemiBold,
                )
                Text("分数越高表示出口越接近干净的住宅 / 原生网络", color = TextSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        intel?.purity?.reasons?.forEach { reason ->
            val color = when {
                reason.delta > 0 -> Teal
                reason.delta < 0 -> Red
                else -> TextSecondary
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    if (reason.delta > 0) "+${reason.delta}" else reason.delta.toString(),
                    color = color,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(42.dp),
                    fontFamily = FontFamily.Monospace,
                )
                Column {
                    Text(reason.title, color = TextPrimary, fontSize = 14.sp)
                    Text(reason.detail, color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun NetworkCard(state: NetEnvUiState) {
    val t = state.telemetry
    CardBox {
        SectionTitle("本机网络状态", Icons.Outlined.Wifi)
        Spacer(Modifier.height(10.dp))
        InfoRow("连接", if (t?.connected == true) "已连接" else "未连接")
        InfoRow("传输类型", t?.transportLabel ?: "读取中")
        InfoRow("VPN 隧道", if (t?.vpnActive == true) "活动（TRANSPORT_VPN）" else "未检测到")
        InfoRow("系统验证", if (t?.validated == true) "已验证可访问互联网" else "未验证")
        InfoRow("计费网络", if (t?.metered == true) "是" else "否")
        InfoRow("本地 IPv4", t?.localIpv4?.joinToString().orEmpty().ifBlank { "无" })
        InfoRow("本地 IPv6", t?.localIpv6?.joinToString().orEmpty().ifBlank { "无" })
        InfoRow("DNS", t?.dnsServers?.joinToString().orEmpty().ifBlank { "未知" })
        InfoRow("接口", t?.interfaceName ?: "未知")
        if (t?.wifiRssi != null || t?.wifiLinkSpeedMbps != null || t?.wifiFrequencyMhz != null) {
            InfoRow("Wi-Fi RSSI", t.wifiRssi?.let { "$it dBm" } ?: "未知")
            InfoRow("链路速率", t.wifiLinkSpeedMbps?.let { "$it Mbps" } ?: "未知")
            InfoRow("频率", t.wifiFrequencyMhz?.let { "$it MHz" } ?: "未知")
        }
        t?.wifiNote?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SpeedCard(state: NetEnvUiState) {
    CardBox {
        SectionTitle("实时速率", Icons.Outlined.Speed)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SpeedMetric("下载", state.speed?.rxBytesPerSec ?: 0.0, Teal)
            SpeedMetric("上传", state.speed?.txBytesPerSec ?: 0.0, Cyan)
        }
        Spacer(Modifier.height(10.dp))
        Sparkline(
            down = state.speedHistory.map { it.rxBytesPerSec },
            up = state.speedHistory.map { it.txBytesPerSec },
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceAlt),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (state.liveMonitoring) "每秒采样 TrafficStats，绿色为下载、青色为上传" else "实时监测已暂停，速率曲线停止更新",
            color = TextSecondary,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun LatencyCard(state: NetEnvUiState, viewModel: NetEnvViewModel) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("延迟探测", Icons.Outlined.Speed, Modifier.weight(1f))
            Text("自动刷新", color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.width(6.dp))
            Switch(checked = state.latencyAutoRefresh, onCheckedChange = viewModel::setLatencyAutoRefresh)
        }
        Spacer(Modifier.height(8.dp))
        if (state.latency.isEmpty()) {
            Text(if (state.latencyRunning || state.loading) "正在并发探测…" else "尚未测试", color = TextSecondary)
        } else {
            state.latency.forEach { LatencyRow(it) }
        }
        if (state.latencyRunning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = Cyan)
        }
        TextButton(onClick = viewModel::retestLatency) { Text("手动重测") }
    }
}

@Composable
private fun LatencyRow(item: LatencyResult) {
    val color = when {
        !item.success -> Red
        (item.latencyMs ?: 999) < 80 -> Teal
        (item.latencyMs ?: 999) < 180 -> Amber
        else -> Red
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("${item.target.name}  ·  ${item.target.region}", color = TextPrimary, fontSize = 14.sp)
            Text(item.target.host, color = TextSecondary, fontSize = 12.sp)
        }
        Text(
            item.latencyMs?.let { "$it ms" } ?: "--",
            color = color,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
        Spacer(Modifier.width(8.dp))
        Badge(item.statusLabel, color)
    }
}

@Composable
private fun ConsistencyCard(state: NetEnvUiState) {
    val report = state.consistency
    CardBox {
        SectionTitle("环境一致性检测", Icons.Outlined.Shield)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                report?.level?.labelZh ?: "等待检测",
                color = consistencyColor(report?.level),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Text("${report?.score ?: "--"} 分", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        InfoRow("系统时区", report?.deviceTimeZone ?: "读取中")
        InfoRow("系统区域", report?.deviceLocale ?: "读取中")
        InfoRow("SIM / 运营商", report?.simSummary ?: "读取中")
        Spacer(Modifier.height(8.dp))
        report?.findings?.forEach { finding ->
            val color = when (finding.severity) {
                FindingSeverity.OK -> Teal
                FindingSeverity.WARN -> Amber
                FindingSeverity.BAD -> Red
                FindingSeverity.INFO -> TextSecondary
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.08f))
                    .padding(10.dp),
            ) {
                Text(finding.title, color = color, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(finding.detail, color = TextPrimary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun SourceCard(intel: MergedIpIntel?) {
    CardBox {
        SectionTitle("情报源明细", Icons.Outlined.Refresh)
        Spacer(Modifier.height(8.dp))
        Text(
            "成功 ${intel?.successfulSources ?: 0} · 失败 ${intel?.failedSources ?: 0}。单一来源超时或被阻断时会自动回退到其余来源。",
            color = TextSecondary,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(8.dp))
        intel?.sources?.forEach { source ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape).background(if (source.success) Teal else Red),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(source.sourceName, color = TextPrimary, fontSize = 14.sp)
                    Text(
                        if (source.success) {
                            listOfNotNull(source.ip, source.countryCode, source.isp ?: source.org).joinToString(" · ")
                        } else {
                            source.error ?: "失败"
                        },
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                Text("${source.elapsedMs} ms", color = TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .border(1.dp, Stroke, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Cyan, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = TextSecondary, modifier = Modifier.width(92.dp), fontSize = 13.sp)
        Text(value, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun SpeedMetric(label: String, bytesPerSec: Double, color: Color) {
    Column {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Text(ReportFormatter.formatSpeed(bytesPerSec), color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScoreRing(score: Int, color: Color) {
    Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            drawArc(
                color = Stroke,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * (score.coerceIn(0, 100) / 100f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Text("$score", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

@Composable
private fun Sparkline(down: List<Double>, up: List<Double>, modifier: Modifier = Modifier) {
    Canvas(modifier.padding(8.dp)) {
        fun drawSeries(values: List<Double>, color: Color) {
            if (values.size < 2) return
            val max = (down + up).maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
            val path = Path()
            values.forEachIndexed { index, value ->
                val x = size.width * index / (values.size - 1).coerceAtLeast(1)
                val y = size.height - (value / max * size.height).toFloat()
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }
        drawLine(Stroke, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
        drawSeries(down, Teal)
        drawSeries(up, Cyan)
    }
}

private fun typeColor(type: IpType?): Color = when (type) {
    IpType.RESIDENTIAL -> Teal
    IpType.MOBILE -> Cyan
    IpType.BUSINESS -> Amber
    IpType.DATACENTER -> Red
    else -> TextSecondary
}

private fun gradeColor(grade: PurityGrade?): Color = when (grade) {
    PurityGrade.S, PurityGrade.A -> Teal
    PurityGrade.B -> Cyan
    PurityGrade.C -> Amber
    PurityGrade.D -> Red
    null -> TextSecondary
}

private fun consistencyColor(level: ConsistencyLevel?): Color = when (level) {
    ConsistencyLevel.CONSISTENT -> Teal
    ConsistencyLevel.PARTIAL -> Amber
    ConsistencyLevel.MISMATCH -> Red
    else -> TextSecondary
}

private fun formatTime(ms: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(Date(ms))
