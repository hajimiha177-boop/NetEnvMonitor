package com.netenv.monitor.merge

import com.netenv.monitor.domain.merge.IpIntelMerger
import com.netenv.monitor.domain.model.IpType
import com.netenv.monitor.domain.parse.IpIntelParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IpIntelMergerTest {

    @Test
    fun mergeFallsBackWhenSomeSourcesFail() {
        val sources = listOf(
            IpIntelParsers.parseIpWhoIs(
                """{"ip":"8.8.8.8","success":true,"country":"United States","country_code":"US","region":"California","city":"Mountain View","connection":{"asn":15169,"org":"Google LLC","isp":"Google LLC","type":"hosting"},"timezone":{"id":"America/Los_Angeles"}}""",
            ),
            IpIntelParsers.fail("ip-api.com", "ip-api.com", "timeout"),
            IpIntelParsers.parseCloudflareTrace("ip=8.8.8.8\nloc=US\ncolo=SJC\nwarp=off\n"),
            IpIntelParsers.parseIpify("""{"ip":"2001:db8::8"}""", "ipify6", "ipify IPv6"),
        )
        val merged = IpIntelMerger.merge(sources)
        assertEquals("8.8.8.8", merged.ipv4)
        assertEquals("2001:db8::8", merged.ipv6)
        assertEquals("US", merged.countryCode)
        assertEquals(IpType.DATACENTER, merged.ipType)
        assertEquals(3, merged.successfulSources)
        assertEquals(1, merged.failedSources)
        assertTrue(merged.purity.score in 0..100)
    }
}
