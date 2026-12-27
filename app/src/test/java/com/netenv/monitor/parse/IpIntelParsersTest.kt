package com.netenv.monitor.parse

import com.netenv.monitor.domain.parse.IpIntelParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IpIntelParsersTest {

    @Test
    fun parseIpApiIsFreeTier() {
        val body = """
            {"ip":"3.41.220.95","hostname":"ec2-3-41-220-95.compute-1.amazonaws.com","is_bogon":false,
            "company":"Amazon Data Services Ireland Limited","asn":"AS14618 Amazon.com, Inc.",
            "city":"Ashburn","region":"Virginia","country":"United States","timezone":"America/New_York"}
        """.trimIndent()
        val result = IpIntelParsers.parseIpApiIs(body, 12)
        assertTrue(result.success)
        assertEquals("3.41.220.95", result.ipv4)
        assertEquals("US", result.countryCode)
        assertEquals("AS14618", result.asn)
        assertEquals("Ashburn", result.city)
        assertEquals("免费层精简字段", result.rawNote)
    }

    @Test
    fun parseIpApiIsFullPrivacyFlags() {
        val body = """
            {
              "ip":"203.0.113.10",
              "is_proxy": true,
              "is_vpn": true,
              "is_tor": false,
              "is_datacenter": true,
              "is_mobile": false,
              "is_abuser": true,
              "is_anycast": false,
              "company": {"name":"Example Hosting","type":"hosting","abuser_score":"0.12 (High)"},
              "asn": {"asn": 64500, "org":"Example Hosting LLC","type":"hosting"},
              "location": {"country":"United States","country_code":"US","state":"California","city":"Los Angeles","timezone":"America/Los_Angeles"}
            }
        """.trimIndent()
        val result = IpIntelParsers.parseIpApiIs(body)
        assertTrue(result.success)
        assertTrue(result.flags.proxy)
        assertTrue(result.flags.vpn)
        assertTrue(result.flags.datacenter)
        assertTrue(result.flags.abuser)
        assertEquals("hosting", result.companyType)
        assertEquals("AS64500", result.asn)
        assertEquals(0.12, result.abuseScore!!, 0.0001)
    }

    @Test
    fun parseIpWhoIsHosting() {
        val body = """
            {
              "ip":"3.41.220.103","success":true,"country":"United States","country_code":"US",
              "region":"District of Columbia","city":"Washington",
              "connection":{"asn":14618,"org":"Amazon Data Services Ireland Limited","isp":"Amazon.com, Inc.","type":"hosting"},
              "timezone":{"id":"America/New_York"}
            }
        """.trimIndent()
        val result = IpIntelParsers.parseIpWhoIs(body)
        assertTrue(result.success)
        assertEquals("hosting", result.connectionType)
        assertTrue(result.flags.hosting)
        assertEquals("AS14618", result.asn)
        assertEquals("America/New_York", result.timezone)
    }

    @Test
    fun parseIpApiComMobileAndProxy() {
        val body = """
            {"status":"success","country":"China","countryCode":"CN","regionName":"Guangdong","city":"Shenzhen",
             "timezone":"Asia/Shanghai","isp":"China Mobile","org":"China Mobile Communications",
             "as":"AS9808 China Mobile","asname":"CMNET","mobile":true,"proxy":false,"hosting":false,"query":"120.196.1.2"}
        """.trimIndent()
        val result = IpIntelParsers.parseIpApiCom(body)
        assertTrue(result.success)
        assertEquals("CN", result.countryCode)
        assertTrue(result.flags.mobile)
        assertFalse(result.flags.proxy)
        assertEquals("AS9808", result.asn)
    }

    @Test
    fun parseIpApiComFailure() {
        val result = IpIntelParsers.parseIpApiCom("""{"status":"fail","message":"quota"}""")
        assertFalse(result.success)
        assertEquals("quota", result.error)
    }

    @Test
    fun parseIpInfoAndCloudflareAndIpify() {
        val info = IpIntelParsers.parseIpInfo(
            """{"ip":"8.8.8.8","hostname":"dns.google","city":"Mountain View","region":"California","country":"US","org":"AS15169 Google LLC","timezone":"America/Los_Angeles"}""",
        )
        assertTrue(info.success)
        assertEquals("AS15169", info.asn)
        assertEquals("Google LLC", info.asnName)

        val trace = IpIntelParsers.parseCloudflareTrace(
            """
            fl=1
            ip=1.2.3.4
            loc=CN
            colo=HKG
            warp=off
            """.trimIndent(),
        )
        assertTrue(trace.success)
        assertEquals("CN", trace.countryCode)
        assertEquals("1.2.3.4", trace.ipv4)

        val v6 = IpIntelParsers.parseIpify("""{"ip":"2001:db8::1"}""", "ipify6", "ipify IPv6")
        assertEquals("2001:db8::1", v6.ipv6)
        assertEquals(null, v6.ipv4)
    }

    @Test
    fun parseGeoJs() {
        val result = IpIntelParsers.parseGeoJs(
            """{"ip":"3.41.220.82","country":"United States","country_code":"US","city":"Ashburn","region":"Virginia","asn":14618,"organization_name":"Amazon.com, Inc.","timezone":"America/New_York"}""",
        )
        assertTrue(result.success)
        assertEquals("AS14618", result.asn)
        assertEquals("US", result.countryCode)
    }
}
