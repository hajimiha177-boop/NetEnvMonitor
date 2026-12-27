package com.netenv.monitor.domain.model

enum class IpType(val labelZh: String) {
    RESIDENTIAL("家宽（住宅）"),
    MOBILE("移动网络"),
    BUSINESS("商业宽带"),
    DATACENTER("机房（数据中心）"),
    UNKNOWN("类型未知"),
}

enum class PurityGrade(val label: String, val titleZh: String) {
    S("S", "极佳"),
    A("A", "良好"),
    B("B", "一般"),
    C("C", "较差"),
    D("D", "高风险"),
    ;

    companion object {
        fun fromScore(score: Int): PurityGrade = when {
            score >= 90 -> S
            score >= 80 -> A
            score >= 70 -> B
            score >= 50 -> C
            else -> D
        }
    }
}

enum class NativeHint(val labelZh: String) {
    NATIVE("原生 IP"),
    BROADCAST("广播 / 任播 IP"),
    UNKNOWN("原生属性未知"),
}

enum class ConsistencyLevel(val labelZh: String) {
    CONSISTENT("环境一致"),
    PARTIAL("部分一致"),
    MISMATCH("明显不一致"),
    UNKNOWN("信息不足"),
}

data class ScoreReason(
    val delta: Int,
    val title: String,
    val detail: String,
)

data class PurityScore(
    val score: Int,
    val grade: PurityGrade,
    val reasons: List<ScoreReason>,
)

data class PrivacyFlags(
    val proxy: Boolean = false,
    val vpn: Boolean = false,
    val tor: Boolean = false,
    val hosting: Boolean = false,
    val mobile: Boolean = false,
    val datacenter: Boolean = false,
    val abuser: Boolean = false,
    val crawler: Boolean = false,
    val satellite: Boolean = false,
    val anycast: Boolean = false,
)

data class IpIntelSourceResult(
    val sourceId: String,
    val sourceName: String,
    val success: Boolean,
    val error: String? = null,
    val elapsedMs: Long = 0,
    val ip: String? = null,
    val ipv4: String? = null,
    val ipv6: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val region: String? = null,
    val city: String? = null,
    val isp: String? = null,
    val org: String? = null,
    val asn: String? = null,
    val asnName: String? = null,
    val timezone: String? = null,
    val hostname: String? = null,
    val companyType: String? = null,
    val asnType: String? = null,
    val connectionType: String? = null,
    val flags: PrivacyFlags = PrivacyFlags(),
    val abuseScore: Double? = null,
    val rawNote: String? = null,
)

data class MergedIpIntel(
    val ipv4: String?,
    val ipv6: String?,
    val country: String?,
    val countryCode: String?,
    val region: String?,
    val city: String?,
    val isp: String?,
    val org: String?,
    val asn: String?,
    val asnName: String?,
    val timezone: String?,
    val hostname: String?,
    val ipType: IpType,
    val typeVotes: Map<IpType, Int>,
    val flags: PrivacyFlags,
    val nativeHint: NativeHint,
    val nativeDetail: String,
    val purity: PurityScore,
    val sources: List<IpIntelSourceResult>,
    val successfulSources: Int,
    val failedSources: Int,
)

data class DeviceEnvironment(
    val timeZoneId: String,
    val localeTag: String,
    val localeLanguage: String,
    val localeCountry: String,
    val simCountryIso: String?,
    val simOperator: String?,
    val simOperatorName: String?,
    val simSlots: List<SimSlotInfo> = emptyList(),
    val simNote: String? = null,
)

data class SimSlotInfo(
    val slotIndex: Int,
    val countryIso: String?,
    val operator: String?,
    val operatorName: String?,
)

data class ConsistencyFinding(
    val severity: FindingSeverity,
    val title: String,
    val detail: String,
)

enum class FindingSeverity { OK, WARN, BAD, INFO }

data class ConsistencyReport(
    val score: Int,
    val level: ConsistencyLevel,
    val findings: List<ConsistencyFinding>,
    val exitCountryCode: String?,
    val exitCountryName: String?,
    val deviceTimeZone: String,
    val deviceLocale: String,
    val simSummary: String,
)

data class NetworkTelemetry(
    val connected: Boolean,
    val transportLabel: String,
    val transports: List<String>,
    val vpnActive: Boolean,
    val validated: Boolean,
    val metered: Boolean,
    val localIpv4: List<String>,
    val localIpv6: List<String>,
    val dnsServers: List<String>,
    val wifiRssi: Int?,
    val wifiLinkSpeedMbps: Int?,
    val wifiFrequencyMhz: Int?,
    val wifiNote: String?,
    val interfaceName: String?,
    val downstreamKbps: Int?,
    val upstreamKbps: Int?,
)

data class SpeedSample(
    val timestampMs: Long,
    val rxBytesPerSec: Double,
    val txBytesPerSec: Double,
)

data class LatencyTarget(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 443,
    val region: String,
)

data class LatencyResult(
    val target: LatencyTarget,
    val latencyMs: Long?,
    val success: Boolean,
    val statusLabel: String,
    val error: String? = null,
)
