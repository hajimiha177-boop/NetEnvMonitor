package com.netenv.monitor.domain.consistency

import com.netenv.monitor.domain.model.ConsistencyFinding
import com.netenv.monitor.domain.model.ConsistencyLevel
import com.netenv.monitor.domain.model.ConsistencyReport
import com.netenv.monitor.domain.model.DeviceEnvironment
import com.netenv.monitor.domain.model.FindingSeverity
import com.netenv.monitor.domain.model.MergedIpIntel
import com.netenv.monitor.domain.parse.CountryCodes

object EnvironmentConsistency {

    fun evaluate(intel: MergedIpIntel?, device: DeviceEnvironment): ConsistencyReport {
        val findings = mutableListOf<ConsistencyFinding>()
        var score = 100
        val exitCode = intel?.countryCode?.uppercase()
        val exitName = intel?.country ?: CountryCodes.displayName(exitCode, exitCode) ?: "未知"
        val localeCountry = device.localeCountry.takeIf { it.isNotBlank() }?.uppercase()
        val simCountries = buildList {
            device.simCountryIso?.uppercase()?.takeIf { it.length == 2 }?.let { add(it) }
            device.simSlots.mapNotNull { it.countryIso?.uppercase()?.takeIf { iso -> iso.length == 2 } }.forEach { add(it) }
            mccCountry(device.simOperator)?.let { add(it) }
            device.simSlots.mapNotNull { mccCountry(it.operator) }.forEach { add(it) }
        }.distinct()

        if (intel == null || exitCode == null) {
            findings += ConsistencyFinding(
                FindingSeverity.INFO,
                "出口归属未知",
                "尚未获得可靠的出口 IP 国家信息，一致性检测不完整",
            )
            score -= 25
        }

        if (exitCode != null) {
            val ipTz = intel?.timezone
            if (!ipTz.isNullOrBlank() && ipTz != device.timeZoneId) {
                val ipTzCountry = timezoneCountry(ipTz)
                val deviceTzCountry = timezoneCountry(device.timeZoneId)
                if (ipTzCountry != null && deviceTzCountry != null && ipTzCountry != deviceTzCountry) {
                    score -= 30
                    findings += ConsistencyFinding(
                        FindingSeverity.BAD,
                        "时区与出口国家冲突",
                        "出口 IP 为${exitName}，但系统时区为${countryLabel(deviceTzCountry)} ${device.timeZoneId}",
                    )
                } else {
                    score -= 12
                    findings += ConsistencyFinding(
                        FindingSeverity.WARN,
                        "时区标识不一致",
                        "出口 IP 时区为 $ipTz，系统时区为 ${device.timeZoneId}",
                    )
                }
            } else if (!ipTz.isNullOrBlank()) {
                findings += ConsistencyFinding(
                    FindingSeverity.OK,
                    "时区一致",
                    "系统时区与出口 IP 时区均为 ${device.timeZoneId}",
                )
            }

            val deviceTzCountry = timezoneCountry(device.timeZoneId)
            if (deviceTzCountry != null && !sameRegion(deviceTzCountry, exitCode)) {
                if (findings.none { it.title == "时区与出口国家冲突" }) {
                    score -= 28
                    findings += ConsistencyFinding(
                        FindingSeverity.BAD,
                        "系统时区与出口国家不一致",
                        "出口 IP 为${exitName}，但系统时区为${countryLabel(deviceTzCountry)} ${device.timeZoneId}",
                    )
                }
            } else if (deviceTzCountry != null) {
                findings += ConsistencyFinding(
                    FindingSeverity.OK,
                    "时区国家匹配",
                    "系统时区 ${device.timeZoneId} 与出口国家 ${countryLabel(exitCode)} 相符",
                )
            }

            if (!localeCountry.isNullOrBlank()) {
                if (!sameRegion(localeCountry, exitCode)) {
                    score -= 18
                    findings += ConsistencyFinding(
                        FindingSeverity.WARN,
                        "系统地区与出口国家不一致",
                        "出口 IP 为${exitName}，但系统区域设置为 ${countryLabel(localeCountry)}（${device.localeTag}）",
                    )
                } else {
                    findings += ConsistencyFinding(
                        FindingSeverity.OK,
                        "系统地区匹配",
                        "系统区域 ${device.localeTag} 与出口国家相符",
                    )
                }
            } else if (device.localeLanguage.equals("zh", true) && exitCode !in chineseRegion) {
                score -= 10
                findings += ConsistencyFinding(
                    FindingSeverity.WARN,
                    "系统语言与出口地区可能不符",
                    "系统语言为中文，但出口 IP 位于 ${countryLabel(exitCode)}",
                )
            }

            if (simCountries.isNotEmpty()) {
                val matched = simCountries.any { sameRegion(it, exitCode) }
                if (!matched) {
                    score -= 26
                    val simText = simCountries.joinToString { countryLabel(it) }
                    findings += ConsistencyFinding(
                        FindingSeverity.BAD,
                        "SIM 卡国家与出口不一致",
                        "检测到 ${simText} SIM 卡 (${simCountries.joinToString()})，但出口 IP 为${exitName}",
                    )
                } else {
                    findings += ConsistencyFinding(
                        FindingSeverity.OK,
                        "SIM 卡国家匹配",
                        "SIM 卡国家 ${simCountries.joinToString()} 与出口国家相符",
                    )
                }
            } else {
                findings += ConsistencyFinding(
                    FindingSeverity.INFO,
                    "未读取到 SIM 国家",
                    device.simNote ?: "设备无 SIM 卡、飞行模式，或系统限制了电话信息读取",
                )
            }
        }

        if (device.simOperator?.startsWith("460") == true && exitCode != null && exitCode != "CN") {
            if (findings.none { it.title == "SIM 卡国家与出口不一致" }) {
                score -= 20
                findings += ConsistencyFinding(
                    FindingSeverity.BAD,
                    "检测到中国大陆 SIM 卡 (CN)",
                    "MCC/MNC 为 ${device.simOperator}，但出口 IP 不在中国大陆",
                )
            }
        }

        val clamped = score.coerceIn(0, 100)
        val level = when {
            intel == null || exitCode == null -> ConsistencyLevel.UNKNOWN
            clamped >= 85 && findings.none { it.severity == FindingSeverity.BAD } -> ConsistencyLevel.CONSISTENT
            clamped >= 60 -> ConsistencyLevel.PARTIAL
            else -> ConsistencyLevel.MISMATCH
        }
        val simSummary = when {
            simCountries.isNotEmpty() -> simCountries.joinToString { "${countryLabel(it)} ($it)" }
            !device.simOperatorName.isNullOrBlank() -> device.simOperatorName
            else -> device.simNote ?: "无 SIM 信息"
        }
        return ConsistencyReport(
            score = clamped,
            level = level,
            findings = findings,
            exitCountryCode = exitCode,
            exitCountryName = exitName,
            deviceTimeZone = device.timeZoneId,
            deviceLocale = device.localeTag,
            simSummary = simSummary,
        )
    }

    internal fun timezoneCountry(timeZoneId: String?): String? {
        if (timeZoneId.isNullOrBlank()) return null
        timezoneExact[timeZoneId]?.let { return it }
        return when {
            timeZoneId.startsWith("Asia/Shanghai") || timeZoneId.startsWith("Asia/Chongqing") ||
                timeZoneId.startsWith("Asia/Harbin") || timeZoneId.startsWith("Asia/Urumqi") ||
                timeZoneId.startsWith("Asia/Kashgar") || timeZoneId == "PRC" -> "CN"
            timeZoneId.startsWith("Asia/Hong_Kong") -> "HK"
            timeZoneId.startsWith("Asia/Taipei") -> "TW"
            timeZoneId.startsWith("Asia/Macau") || timeZoneId.startsWith("Asia/Macao") -> "MO"
            timeZoneId.startsWith("America/") -> americaCountry(timeZoneId)
            timeZoneId.startsWith("Europe/") -> europeCountry(timeZoneId)
            timeZoneId.startsWith("Australia/") -> "AU"
            timeZoneId.startsWith("Pacific/Auckland") -> "NZ"
            else -> null
        }
    }

    internal fun mccCountry(operator: String?): String? {
        if (operator.isNullOrBlank() || operator.length < 3) return null
        val mcc = operator.take(3)
        return mccMap[mcc]
    }

    private fun sameRegion(a: String, b: String): Boolean {
        return a.equals(b, true)
    }

    private fun countryLabel(code: String): String = CountryCodes.displayName(code, code) ?: code

    private fun americaCountry(id: String): String? = when {
        id in usZones -> "US"
        id.startsWith("America/Toronto") || id.startsWith("America/Vancouver") ||
            id.startsWith("America/Edmonton") || id.startsWith("America/Winnipeg") ||
            id.startsWith("America/Halifax") -> "CA"
        id.startsWith("America/Mexico") || id.startsWith("America/Cancun") ||
            id.startsWith("America/Monterrey") -> "MX"
        id.startsWith("America/Sao_Paulo") || id.startsWith("America/Fortaleza") -> "BR"
        else -> "US"
    }

    private fun europeCountry(id: String): String? = when (id) {
        "Europe/London" -> "GB"
        "Europe/Berlin", "Europe/Munich" -> "DE"
        "Europe/Paris" -> "FR"
        "Europe/Madrid" -> "ES"
        "Europe/Rome" -> "IT"
        "Europe/Amsterdam" -> "NL"
        "Europe/Dublin" -> "IE"
        "Europe/Moscow" -> "RU"
        "Europe/Zurich" -> "CH"
        "Europe/Stockholm" -> "SE"
        else -> null
    }

    private val chineseRegion = setOf("CN", "HK", "MO", "TW")

    private val timezoneExact = mapOf(
        "Asia/Shanghai" to "CN",
        "Asia/Chongqing" to "CN",
        "Asia/Harbin" to "CN",
        "Asia/Urumqi" to "CN",
        "Asia/Kashgar" to "CN",
        "Asia/Hong_Kong" to "HK",
        "Asia/Taipei" to "TW",
        "Asia/Macau" to "MO",
        "Asia/Tokyo" to "JP",
        "Asia/Seoul" to "KR",
        "Asia/Singapore" to "SG",
        "Asia/Kolkata" to "IN",
        "Asia/Dubai" to "AE",
        "Asia/Bangkok" to "TH",
        "Asia/Jakarta" to "ID",
        "Asia/Manila" to "PH",
        "Asia/Kuala_Lumpur" to "MY",
        "Asia/Ho_Chi_Minh" to "VN",
        "UTC" to "",
        "GMT" to "",
    ).filterValues { it.isNotEmpty() }

    private val usZones = setOf(
        "America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles",
        "America/Phoenix", "America/Detroit", "America/Anchorage", "America/Boise",
        "America/Indiana/Indianapolis", "Pacific/Honolulu",
    )

    private val mccMap = mapOf(
        "460" to "CN", "461" to "CN",
        "454" to "HK", "455" to "MO", "466" to "TW",
        "310" to "US", "311" to "US", "312" to "US", "313" to "US", "314" to "US", "315" to "US", "316" to "US",
        "440" to "JP", "441" to "JP",
        "450" to "KR",
        "525" to "SG",
        "234" to "GB", "235" to "GB",
        "262" to "DE",
        "208" to "FR",
        "302" to "CA",
        "505" to "AU",
        "250" to "RU",
        "404" to "IN", "405" to "IN",
        "510" to "ID",
        "520" to "TH",
        "452" to "VN",
        "502" to "MY",
        "515" to "PH",
    )
}
