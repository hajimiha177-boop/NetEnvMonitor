package com.netenv.monitor.score

import com.netenv.monitor.domain.model.IpIntelSourceResult
import com.netenv.monitor.domain.model.IpType
import com.netenv.monitor.domain.model.NativeHint
import com.netenv.monitor.domain.model.PrivacyFlags
import com.netenv.monitor.domain.model.PurityGrade
import com.netenv.monitor.domain.score.PurityScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PurityScorerTest {

    @Test
    fun residentialNativeScoresHigh() {
        val sources = listOf(
            ok("ip-api.com", "CN"),
            ok("ipwho.is", "CN"),
            ok("ipinfo.io", "CN"),
        )
        val score = PurityScorer.score(
            ipType = IpType.RESIDENTIAL,
            flags = PrivacyFlags(),
            nativeHint = NativeHint.NATIVE,
            sources = sources,
        )
        assertTrue(score.score >= 90)
        assertEquals(PurityGrade.S, score.grade)
        assertTrue(score.reasons.any { it.title.contains("家宽") })
    }

    @Test
    fun datacenterProxyTorDropsToLowGrade() {
        val sources = listOf(ok("ip-api.com", "US"), ok("ipwho.is", "US"))
        val score = PurityScorer.score(
            ipType = IpType.DATACENTER,
            flags = PrivacyFlags(proxy = true, vpn = true, tor = true, hosting = true),
            nativeHint = NativeHint.BROADCAST,
            sources = sources,
        )
        assertTrue(score.score < 50)
        assertEquals(PurityGrade.D, score.grade)
        assertTrue(score.reasons.any { it.delta < 0 && it.title.contains("Tor") })
        assertTrue(score.reasons.any { it.title.contains("机房") })
    }

    @Test
    fun vpnTunnelAndSparseSourcesDeductPoints() {
        val sources = listOf(ok("cloudflare", "US"))
        val withVpn = PurityScorer.score(
            IpType.UNKNOWN,
            PrivacyFlags(),
            NativeHint.UNKNOWN,
            sources,
            vpnTunnelActive = true,
        )
        val withoutVpn = PurityScorer.score(
            IpType.UNKNOWN,
            PrivacyFlags(),
            NativeHint.UNKNOWN,
            sources,
            vpnTunnelActive = false,
        )
        assertTrue(withVpn.score < withoutVpn.score)
        assertTrue(withVpn.reasons.any { it.title.contains("VPN 隧道") })
        assertTrue(withVpn.reasons.any { it.title.contains("情报源不足") })
    }

    @Test
    fun scoreIsClampedBetweenZeroAndHundred() {
        val score = PurityScorer.score(
            IpType.DATACENTER,
            PrivacyFlags(proxy = true, vpn = true, tor = true, hosting = true, abuser = true, crawler = true),
            NativeHint.BROADCAST,
            emptyList(),
            vpnTunnelActive = true,
        )
        assertTrue(score.score in 0..100)
    }

    private fun ok(id: String, country: String) = IpIntelSourceResult(
        sourceId = id,
        sourceName = id,
        success = true,
        countryCode = country,
    )
}
