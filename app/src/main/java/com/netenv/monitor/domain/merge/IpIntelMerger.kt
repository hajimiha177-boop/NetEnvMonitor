package com.netenv.monitor.domain.merge

import com.netenv.monitor.domain.model.IpIntelSourceResult
import com.netenv.monitor.domain.model.MergedIpIntel
import com.netenv.monitor.domain.parse.CountryCodes
import com.netenv.monitor.domain.parse.looksLikeIpv4
import com.netenv.monitor.domain.parse.looksLikeIpv6
import com.netenv.monitor.domain.score.IpTypeConsensus
import com.netenv.monitor.domain.score.PurityScorer

object IpIntelMerger {

    fun merge(sources: List<IpIntelSourceResult>, vpnTunnelActive: Boolean = false): MergedIpIntel {
        val ok = sources.filter { it.success }
        val ipv4 = majority(ok.mapNotNull { it.ipv4 ?: it.ip.takeIf { ip -> looksLikeIpv4(ip) } })
        val ipv6 = majority(ok.mapNotNull { it.ipv6 ?: it.ip.takeIf { ip -> looksLikeIpv6(ip) } })
        val countryCode = majority(ok.mapNotNull { it.countryCode?.uppercase() })
        val country = CountryCodes.displayName(countryCode, majority(ok.mapNotNull { it.country }))
        val region = majority(ok.mapNotNull { it.region })
        val city = majority(ok.mapNotNull { it.city })
        val isp = majority(ok.mapNotNull { it.isp })
        val org = majority(ok.mapNotNull { it.org })
        val asn = majority(ok.mapNotNull { it.asn })
        val asnName = majority(ok.mapNotNull { it.asnName })
        val timezone = majority(ok.mapNotNull { it.timezone })
        val hostname = majority(ok.mapNotNull { it.hostname })
        val (ipType, votes) = IpTypeConsensus.classify(ok)
        val flags = IpTypeConsensus.mergeFlags(ok)
        val (nativeHint, nativeDetail) = IpTypeConsensus.nativeHint(ok, flags, ipType, asn, hostname)
        val purity = PurityScorer.score(ipType, flags, nativeHint, sources, vpnTunnelActive)
        return MergedIpIntel(
            ipv4 = ipv4,
            ipv6 = ipv6,
            country = country,
            countryCode = countryCode,
            region = region,
            city = city,
            isp = isp,
            org = org,
            asn = asn,
            asnName = asnName,
            timezone = timezone,
            hostname = hostname,
            ipType = ipType,
            typeVotes = votes,
            flags = flags,
            nativeHint = nativeHint,
            nativeDetail = nativeDetail,
            purity = purity,
            sources = sources,
            successfulSources = ok.size,
            failedSources = sources.size - ok.size,
        )
    }

    private fun majority(values: List<String>): String? {
        if (values.isEmpty()) return null
        return values.groupingBy { it }.eachCount().maxBy { it.value }.key
    }
}
