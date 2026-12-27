package com.netenv.monitor.domain.parse

import com.netenv.monitor.domain.model.IpIntelSourceResult
import com.netenv.monitor.domain.model.PrivacyFlags
import org.json.JSONObject

object IpIntelParsers {

    fun parseIpApiIs(body: String, elapsedMs: Long = 0): IpIntelSourceResult {
        return runCatching {
            val json = JSONObject(body)
            if (json.has("error") && json.opt("error") != false) {
                return fail("ipapi.is", "ipapi.is", json.str("error") ?: json.str("message") ?: "接口返回错误", elapsedMs)
            }
            val ip = json.str("ip")
            val companyObj = json.obj("company")
            val asnObj = json.obj("asn")
            val location = json.obj("location")
            val companyName = companyObj?.str("name") ?: json.str("company")
            val asnRaw = asnObj?.let { obj ->
                val num = obj.str("asn")
                val org = obj.str("org")
                listOfNotNull(num?.let { if (it.startsWith("AS", true)) it else "AS$it" }, org).joinToString(" ")
            } ?: json.str("asn")
            val countryName = location?.str("country") ?: json.str("country")
            val countryCode = CountryCodes.normalize(location?.str("country_code") ?: countryName)
            val flags = PrivacyFlags(
                proxy = json.bool("is_proxy") == true,
                vpn = json.bool("is_vpn") == true,
                tor = json.bool("is_tor") == true,
                hosting = json.bool("is_datacenter") == true ||
                    companyObj?.str("type").equals("hosting", true) ||
                    asnObj?.str("type").equals("hosting", true),
                mobile = json.bool("is_mobile") == true,
                datacenter = json.bool("is_datacenter") == true,
                abuser = json.bool("is_abuser") == true,
                crawler = json.bool("is_crawler") == true,
                satellite = json.bool("is_satellite") == true,
                anycast = json.bool("is_anycast") == true,
            )
            val abuse = companyObj?.num("abuser_score") ?: asnObj?.num("abuser_score")
            IpIntelSourceResult(
                sourceId = "ipapi.is",
                sourceName = "ipapi.is",
                success = ip != null,
                error = if (ip == null) "未返回 IP" else null,
                elapsedMs = elapsedMs,
                ip = ip,
                ipv4 = ip.takeIf { looksLikeIpv4(it) },
                ipv6 = ip.takeIf { looksLikeIpv6(it) },
                country = countryName,
                countryCode = countryCode,
                region = location?.str("state") ?: json.str("region"),
                city = location?.str("city") ?: json.str("city"),
                isp = companyName,
                org = companyName ?: asnObj?.str("org"),
                asn = parseAsnNumber(asnRaw) ?: asnObj?.str("asn")?.let { parseAsnNumber(it) ?: it },
                asnName = asnObj?.str("org") ?: parseAsnName(asnRaw) ?: companyName,
                timezone = location?.str("timezone") ?: json.str("timezone"),
                hostname = json.str("hostname"),
                companyType = companyObj?.str("type"),
                asnType = asnObj?.str("type"),
                flags = flags,
                abuseScore = abuse,
                rawNote = if (json.has("is_proxy") || json.has("is_vpn")) "完整隐私字段" else "免费层精简字段",
            )
        }.getOrElse { fail("ipapi.is", "ipapi.is", it.message ?: "解析失败", elapsedMs) }
    }

    fun parseIpWhoIs(body: String, elapsedMs: Long = 0): IpIntelSourceResult {
        return runCatching {
            val json = JSONObject(body)
            if (json.bool("success") == false) {
                return fail("ipwho.is", "ipwho.is", json.str("message") ?: "查询失败", elapsedMs)
            }
            val ip = json.str("ip")
            val connection = json.obj("connection")
            val timezone = json.obj("timezone")
            val type = connection?.str("type")
            val flags = PrivacyFlags(
                hosting = type.equals("hosting", true),
                datacenter = type.equals("hosting", true),
                mobile = type.equals("mobile", true) || type.equals("cellular", true),
            )
            IpIntelSourceResult(
                sourceId = "ipwho.is",
                sourceName = "ipwho.is",
                success = ip != null,
                error = if (ip == null) "未返回 IP" else null,
                elapsedMs = elapsedMs,
                ip = ip,
                ipv4 = ip.takeIf { looksLikeIpv4(it) },
                ipv6 = ip.takeIf { looksLikeIpv6(it) },
                country = json.str("country"),
                countryCode = CountryCodes.normalize(json.str("country_code") ?: json.str("country")),
                region = json.str("region"),
                city = json.str("city"),
                isp = connection?.str("isp"),
                org = connection?.str("org") ?: connection?.str("isp"),
                asn = connection?.str("asn")?.let { parseAsnNumber(it) ?: "AS$it" },
                asnName = connection?.str("org") ?: connection?.str("isp"),
                timezone = timezone?.str("id") ?: json.str("timezone"),
                connectionType = type,
                companyType = type,
                flags = flags,
            )
        }.getOrElse { fail("ipwho.is", "ipwho.is", it.message ?: "解析失败", elapsedMs) }
    }

    fun parseIpApiCom(body: String, elapsedMs: Long = 0): IpIntelSourceResult {
        return runCatching {
            val json = JSONObject(body)
            if (json.str("status") == "fail") {
                return fail("ip-api.com", "ip-api.com", json.str("message") ?: "查询失败", elapsedMs)
            }
            val ip = json.str("query") ?: json.str("ip")
            val asRaw = json.str("as")
            val flags = PrivacyFlags(
                proxy = json.bool("proxy") == true,
                vpn = json.bool("proxy") == true,
                hosting = json.bool("hosting") == true,
                datacenter = json.bool("hosting") == true,
                mobile = json.bool("mobile") == true,
            )
            IpIntelSourceResult(
                sourceId = "ip-api.com",
                sourceName = "ip-api.com",
                success = ip != null,
                error = if (ip == null) "未返回 IP" else null,
                elapsedMs = elapsedMs,
                ip = ip,
                ipv4 = ip.takeIf { looksLikeIpv4(it) },
                ipv6 = ip.takeIf { looksLikeIpv6(it) },
                country = json.str("country"),
                countryCode = CountryCodes.normalize(json.str("countryCode") ?: json.str("country")),
                region = json.str("regionName") ?: json.str("region"),
                city = json.str("city"),
                isp = json.str("isp"),
                org = json.str("org") ?: json.str("isp"),
                asn = parseAsnNumber(asRaw),
                asnName = json.str("asname") ?: parseAsnName(asRaw),
                timezone = json.str("timezone"),
                hostname = json.str("reverse"),
                flags = flags,
            )
        }.getOrElse { fail("ip-api.com", "ip-api.com", it.message ?: "解析失败", elapsedMs) }
    }

    fun parseIpInfo(body: String, elapsedMs: Long = 0): IpIntelSourceResult {
        return runCatching {
            val json = JSONObject(body)
            if (json.bool("error") == true || json.has("status") && json.optInt("status") >= 400) {
                return fail("ipinfo.io", "ipinfo.io", json.str("error") ?: json.str("title") ?: "查询失败", elapsedMs)
            }
            val ip = json.str("ip")
            val org = json.str("org")
            val privacy = json.obj("privacy")
            val flags = PrivacyFlags(
                proxy = privacy?.bool("proxy") == true,
                vpn = privacy?.bool("vpn") == true,
                tor = privacy?.bool("tor") == true,
                hosting = privacy?.bool("hosting") == true,
                datacenter = privacy?.bool("hosting") == true,
            )
            IpIntelSourceResult(
                sourceId = "ipinfo.io",
                sourceName = "ipinfo.io",
                success = ip != null,
                error = if (ip == null) "未返回 IP" else null,
                elapsedMs = elapsedMs,
                ip = ip,
                ipv4 = ip.takeIf { looksLikeIpv4(it) },
                ipv6 = ip.takeIf { looksLikeIpv6(it) },
                country = CountryCodes.displayName(json.str("country"), json.str("country")),
                countryCode = CountryCodes.normalize(json.str("country")),
                region = json.str("region"),
                city = json.str("city"),
                isp = parseAsnName(org) ?: org,
                org = parseAsnName(org) ?: org,
                asn = parseAsnNumber(org),
                asnName = parseAsnName(org),
                timezone = json.str("timezone"),
                hostname = json.str("hostname"),
                flags = flags,
            )
        }.getOrElse { fail("ipinfo.io", "ipinfo.io", it.message ?: "解析失败", elapsedMs) }
    }

    fun parseCloudflareTrace(body: String, elapsedMs: Long = 0): IpIntelSourceResult {
        return runCatching {
            val map = body.lineSequence()
                .map { it.trim() }
                .filter { it.contains('=') }
                .associate {
                    val idx = it.indexOf('=')
                    it.substring(0, idx) to it.substring(idx + 1)
                }
            val ip = map["ip"]
            if (ip.isNullOrBlank()) {
                return fail("cloudflare", "Cloudflare Trace", "未返回 IP", elapsedMs)
            }
            val loc = map["loc"]
            val warp = map["warp"]
            IpIntelSourceResult(
                sourceId = "cloudflare",
                sourceName = "Cloudflare Trace",
                success = true,
                elapsedMs = elapsedMs,
                ip = ip,
                ipv4 = ip.takeIf { looksLikeIpv4(it) },
                ipv6 = ip.takeIf { looksLikeIpv6(it) },
                countryCode = CountryCodes.normalize(loc),
                country = CountryCodes.displayName(loc, loc),
                flags = PrivacyFlags(vpn = warp.equals("on", true)),
                rawNote = buildString {
                    map["colo"]?.let { append("节点 $it") }
                    if (warp.equals("on", true)) {
                        if (isNotEmpty()) append(" · ")
                        append("WARP 已开启")
                    }
                }.ifBlank { null },
            )
        }.getOrElse { fail("cloudflare", "Cloudflare Trace", it.message ?: "解析失败", elapsedMs) }
    }

    fun parseIpify(body: String, sourceId: String, sourceName: String, elapsedMs: Long = 0): IpIntelSourceResult {
        return runCatching {
            val json = JSONObject(body)
            val ip = json.str("ip")
            if (ip.isNullOrBlank()) {
                return fail(sourceId, sourceName, "未返回 IP", elapsedMs)
            }
            IpIntelSourceResult(
                sourceId = sourceId,
                sourceName = sourceName,
                success = true,
                elapsedMs = elapsedMs,
                ip = ip,
                ipv4 = ip.takeIf { looksLikeIpv4(it) },
                ipv6 = ip.takeIf { looksLikeIpv6(it) },
            )
        }.getOrElse { fail(sourceId, sourceName, it.message ?: "解析失败", elapsedMs) }
    }

    fun parseGeoJs(body: String, elapsedMs: Long = 0): IpIntelSourceResult {
        return runCatching {
            val json = JSONObject(body)
            val ip = json.str("ip")
            val org = json.str("organization") ?: json.str("organization_name")
            IpIntelSourceResult(
                sourceId = "geojs.io",
                sourceName = "geojs.io",
                success = ip != null,
                error = if (ip == null) "未返回 IP" else null,
                elapsedMs = elapsedMs,
                ip = ip,
                ipv4 = ip.takeIf { looksLikeIpv4(it) },
                ipv6 = ip.takeIf { looksLikeIpv6(it) },
                country = json.str("country"),
                countryCode = CountryCodes.normalize(json.str("country_code") ?: json.str("country")),
                region = json.str("region"),
                city = json.str("city"),
                isp = json.str("organization_name") ?: parseAsnName(org),
                org = json.str("organization_name") ?: org,
                asn = json.str("asn")?.let { parseAsnNumber(it) ?: "AS$it" } ?: parseAsnNumber(org),
                asnName = json.str("organization_name") ?: parseAsnName(org),
                timezone = json.str("timezone"),
            )
        }.getOrElse { fail("geojs.io", "geojs.io", it.message ?: "解析失败", elapsedMs) }
    }

    fun fail(sourceId: String, sourceName: String, error: String, elapsedMs: Long = 0) = IpIntelSourceResult(
        sourceId = sourceId,
        sourceName = sourceName,
        success = false,
        error = error,
        elapsedMs = elapsedMs,
    )
}
