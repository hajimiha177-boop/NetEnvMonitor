package com.netenv.monitor.score

import com.netenv.monitor.domain.model.IpIntelSourceResult
import com.netenv.monitor.domain.model.IpType
import com.netenv.monitor.domain.model.PrivacyFlags
import com.netenv.monitor.domain.score.IpTypeConsensus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IpTypeConsensusTest {

    @Test
    fun hostingSignalsWinDatacenterConsensus() {
        val sources = listOf(
            IpIntelSourceResult(
                sourceId = "ip-api.com",
                sourceName = "ip-api.com",
                success = true,
                isp = "Amazon Technologies Inc.",
                org = "AWS EC2 (us-east-1)",
                flags = PrivacyFlags(hosting = true, datacenter = true),
            ),
            IpIntelSourceResult(
                sourceId = "ipwho.is",
                sourceName = "ipwho.is",
                success = true,
                isp = "Amazon.com, Inc.",
                org = "Amazon Data Services Ireland Limited",
                connectionType = "hosting",
                flags = PrivacyFlags(hosting = true),
            ),
            IpIntelSourceResult(
                sourceId = "ipinfo.io",
                sourceName = "ipinfo.io",
                success = true,
                org = "Amazon.com, Inc.",
                hostname = "ec2-3-41-220-102.compute-1.amazonaws.com",
            ),
        )
        val (type, votes) = IpTypeConsensus.classify(sources)
        assertEquals(IpType.DATACENTER, type)
        assertTrue((votes[IpType.DATACENTER] ?: 0) >= 3)
    }

    @Test
    fun mobileFlagBeatsGenericIsp() {
        val sources = listOf(
            IpIntelSourceResult(
                sourceId = "ip-api.com",
                sourceName = "ip-api.com",
                success = true,
                isp = "China Mobile",
                flags = PrivacyFlags(mobile = true),
            ),
            IpIntelSourceResult(
                sourceId = "ipwho.is",
                sourceName = "ipwho.is",
                success = true,
                connectionType = "isp",
                isp = "China Mobile Communications",
            ),
        )
        val (type, _) = IpTypeConsensus.classify(sources)
        assertEquals(IpType.MOBILE, type)
    }

    @Test
    fun residentialBroadbandConsensus() {
        val sources = listOf(
            IpIntelSourceResult(
                sourceId = "ip-api.com",
                sourceName = "ip-api.com",
                success = true,
                isp = "China Telecom",
                org = "Chinanet Guangdong",
            ),
            IpIntelSourceResult(
                sourceId = "ipwho.is",
                sourceName = "ipwho.is",
                success = true,
                isp = "China Telecom",
                connectionType = "isp",
                companyType = "isp",
            ),
            IpIntelSourceResult(
                sourceId = "ipapi.is",
                sourceName = "ipapi.is",
                success = true,
                companyType = "isp",
                asnType = "isp",
                isp = "China Telecom",
            ),
        )
        val (type, _) = IpTypeConsensus.classify(sources)
        assertEquals(IpType.RESIDENTIAL, type)
    }

    @Test
    fun businessTypeWhenEnterpriseKeywordsPresent() {
        val source = IpIntelSourceResult(
            sourceId = "ipwho.is",
            sourceName = "ipwho.is",
            success = true,
            isp = "Example Enterprise Network",
            connectionType = "business",
            companyType = "business",
        )
        assertEquals(IpType.BUSINESS, IpTypeConsensus.guess(source))
    }
}
