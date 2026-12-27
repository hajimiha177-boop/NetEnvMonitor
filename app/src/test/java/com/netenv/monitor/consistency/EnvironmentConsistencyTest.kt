package com.netenv.monitor.consistency

import com.netenv.monitor.domain.consistency.EnvironmentConsistency
import com.netenv.monitor.domain.model.ConsistencyLevel
import com.netenv.monitor.domain.model.DeviceEnvironment
import com.netenv.monitor.domain.model.FindingSeverity
import com.netenv.monitor.domain.model.IpType
import com.netenv.monitor.domain.model.MergedIpIntel
import com.netenv.monitor.domain.model.NativeHint
import com.netenv.monitor.domain.model.PrivacyFlags
import com.netenv.monitor.domain.model.PurityGrade
import com.netenv.monitor.domain.model.PurityScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvironmentConsistencyTest {

    @Test
    fun matchingChinaEnvironmentIsConsistent() {
        val report = EnvironmentConsistency.evaluate(
            intel = intel(country = "中国", code = "CN", timezone = "Asia/Shanghai"),
            device = DeviceEnvironment(
                timeZoneId = "Asia/Shanghai",
                localeTag = "zh-CN",
                localeLanguage = "zh",
                localeCountry = "CN",
                simCountryIso = "cn",
                simOperator = "46000",
                simOperatorName = "中国移动",
            ),
        )
        assertEquals(ConsistencyLevel.CONSISTENT, report.level)
        assertTrue(report.score >= 85)
        assertTrue(report.findings.any { it.severity == FindingSeverity.OK })
    }

    @Test
    fun usExitWithShanghaiTimezoneAndChinaSimIsMismatch() {
        val report = EnvironmentConsistency.evaluate(
            intel = intel(country = "美国", code = "US", timezone = "America/New_York"),
            device = DeviceEnvironment(
                timeZoneId = "Asia/Shanghai",
                localeTag = "zh-CN",
                localeLanguage = "zh",
                localeCountry = "CN",
                simCountryIso = "cn",
                simOperator = "46001",
                simOperatorName = "中国联通",
            ),
        )
        assertEquals(ConsistencyLevel.MISMATCH, report.level)
        assertTrue(report.score < 60)
        assertTrue(report.findings.any { it.detail.contains("出口 IP 为美国") && it.detail.contains("Asia/Shanghai") })
        assertTrue(report.findings.any { it.detail.contains("CN") || it.title.contains("SIM") })
    }

    @Test
    fun missingSimDoesNotCrashAndAddsInfo() {
        val report = EnvironmentConsistency.evaluate(
            intel = intel(country = "日本", code = "JP", timezone = "Asia/Tokyo"),
            device = DeviceEnvironment(
                timeZoneId = "Asia/Tokyo",
                localeTag = "ja-JP",
                localeLanguage = "ja",
                localeCountry = "JP",
                simCountryIso = null,
                simOperator = null,
                simOperatorName = null,
                simNote = "未检测到 SIM 卡",
            ),
        )
        assertTrue(report.findings.any { it.title.contains("SIM") && it.severity == FindingSeverity.INFO })
        assertTrue(report.level == ConsistencyLevel.CONSISTENT || report.level == ConsistencyLevel.PARTIAL)
    }

    @Test
    fun timezoneAndMccHelpers() {
        assertEquals("CN", EnvironmentConsistency.timezoneCountry("Asia/Shanghai"))
        assertEquals("US", EnvironmentConsistency.timezoneCountry("America/Los_Angeles"))
        assertEquals("CN", EnvironmentConsistency.mccCountry("46011"))
        assertEquals("US", EnvironmentConsistency.mccCountry("310260"))
    }

    private fun intel(country: String, code: String, timezone: String) = MergedIpIntel(
        ipv4 = "1.2.3.4",
        ipv6 = null,
        country = country,
        countryCode = code,
        region = null,
        city = null,
        isp = "Example",
        org = "Example",
        asn = "AS1",
        asnName = "Example",
        timezone = timezone,
        hostname = null,
        ipType = IpType.RESIDENTIAL,
        typeVotes = emptyMap(),
        flags = PrivacyFlags(),
        nativeHint = NativeHint.NATIVE,
        nativeDetail = "test",
        purity = PurityScore(90, PurityGrade.S, emptyList()),
        sources = emptyList(),
        successfulSources = 3,
        failedSources = 0,
    )
}
