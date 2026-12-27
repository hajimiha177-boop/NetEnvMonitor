package com.netenv.monitor.domain.score

import com.netenv.monitor.domain.model.IpIntelSourceResult
import com.netenv.monitor.domain.model.IpType
import com.netenv.monitor.domain.model.NativeHint
import com.netenv.monitor.domain.model.PrivacyFlags

object IpTypeConsensus {

    private val datacenterKeywords = listOf(
        "amazon", "aws", "google cloud", "gcp", "microsoft", "azure", "digitalocean",
        "linode", "akamai", "vultr", "ovh", "hetzner", "contabo", "choopa", "leaseweb",
        "alibaba", "aliyun", "tencent cloud", "huawei cloud", "ucloud", "oracle cloud",
        "cloudflare", "fastly", "datacamp", "m247", "psychz", "colocrossing", "quadranet",
        "hostinger", "godaddy", "namecheap", "rackspace", "softlayer", "ibm cloud",
        "data center", "datacenter", "hosting", "vps", "dedicated", "colo", "cdn77",
        "kamatera", "bandwagon", "搬瓦工", "阿里云", "腾讯云", "华为云", "ucloud",
    )

    private val mobileKeywords = listOf(
        "mobile", "wireless", "cellular", "lte", "5g", "cmcc", "china mobile",
        "china unicom", "chinamobile", "t-mobile", "vodafone", "orange mobile",
        "中国移动", "中国联通", "中国电信.*无线", "移动通信",
    )

    private val businessKeywords = listOf(
        "business", "enterprise", "corporate", "company", "llc", "ltd", "inc",
        "commercial", "office", "专线", "企业", "商业",
    )

    private val residentialKeywords = listOf(
        "residential", "broadband", "cable", "dsl", "fiber", "ftth", "home",
        "comcast", "verizon fios", "spectrum", "cox", "charter", "家庭", "宽带",
        "中国电信", "中国联通", "长城宽带", "歌华", "鹏博士", "chinanet", "telecom",
    )

    private val broadcastAsns = setOf(
        "AS13335", "AS20940", "AS54113", "AS16509", "AS15169", "AS8075", "AS32934",
    )

    fun classify(sources: List<IpIntelSourceResult>): Pair<IpType, Map<IpType, Int>> {
        val votes = mutableMapOf(
            IpType.RESIDENTIAL to 0,
            IpType.MOBILE to 0,
            IpType.BUSINESS to 0,
            IpType.DATACENTER to 0,
        )
        sources.filter { it.success }.forEach { source ->
            val guessed = guess(source)
            if (guessed != IpType.UNKNOWN) {
                votes[guessed] = (votes[guessed] ?: 0) + weight(source)
            }
        }
        val winner = votes.maxByOrNull { it.value }
        val type = if (winner == null || winner.value <= 0) IpType.UNKNOWN else winner.key
        return type to votes.filterValues { it > 0 }
    }

    fun mergeFlags(sources: List<IpIntelSourceResult>): PrivacyFlags {
        val ok = sources.filter { it.success }
        return PrivacyFlags(
            proxy = ok.any { it.flags.proxy },
            vpn = ok.any { it.flags.vpn },
            tor = ok.any { it.flags.tor },
            hosting = ok.any { it.flags.hosting },
            mobile = ok.any { it.flags.mobile },
            datacenter = ok.any { it.flags.datacenter },
            abuser = ok.any { it.flags.abuser },
            crawler = ok.any { it.flags.crawler },
            satellite = ok.any { it.flags.satellite },
            anycast = ok.any { it.flags.anycast },
        )
    }

    fun nativeHint(
        sources: List<IpIntelSourceResult>,
        flags: PrivacyFlags,
        ipType: IpType,
        asn: String?,
        hostname: String?,
    ): Pair<NativeHint, String> {
        val countries = sources.filter { it.success }.mapNotNull { it.countryCode?.uppercase() }.distinct()
        val anycast = flags.anycast ||
            (asn != null && asn.uppercase() in broadcastAsns) ||
            hostname.orEmpty().contains("anycast", ignoreCase = true)
        return when {
            anycast -> NativeHint.BROADCAST to "检测到任播 / 广播特征（多地区宣告或 CDN/DNS 任播 ASN）"
            countries.size >= 3 -> NativeHint.BROADCAST to "多家情报源给出不同国家（${countries.joinToString()}），更像广播地址"
            ipType == IpType.DATACENTER || flags.hosting -> NativeHint.BROADCAST to "机房或托管网络常见广播 / 共享出口，原生住宅属性较弱"
            ipType == IpType.RESIDENTIAL && countries.size <= 1 -> NativeHint.NATIVE to "住宅接入且地理归属集中，倾向原生 IP"
            ipType == IpType.MOBILE && countries.size <= 1 -> NativeHint.NATIVE to "移动网络出口且归属集中，倾向运营商原生地址"
            countries.size == 1 -> NativeHint.NATIVE to "多家来源国家一致（${countries.first()}），未见明显广播特征"
            else -> NativeHint.UNKNOWN to "可用信号不足，暂无法判断原生或广播属性"
        }
    }

    internal fun guess(source: IpIntelSourceResult): IpType {
        val blob = listOfNotNull(
            source.isp, source.org, source.asnName, source.hostname,
            source.companyType, source.asnType, source.connectionType,
        ).joinToString(" ").lowercase()

        if (source.flags.datacenter || source.flags.hosting ||
            source.companyType.equals("hosting", true) ||
            source.asnType.equals("hosting", true) ||
            source.connectionType.equals("hosting", true) ||
            datacenterKeywords.any { blob.contains(it) }
        ) {
            return IpType.DATACENTER
        }
        if (source.flags.mobile ||
            source.connectionType.equals("mobile", true) ||
            source.companyType.equals("mobile", true) ||
            mobileKeywords.any { Regex(it).containsMatchIn(blob) }
        ) {
            return IpType.MOBILE
        }
        if (source.companyType.equals("business", true) ||
            source.asnType.equals("business", true) ||
            source.connectionType.equals("business", true) ||
            source.connectionType.equals("corporate", true) ||
            (businessKeywords.any { blob.contains(it) } && residentialKeywords.none { blob.contains(it) })
        ) {
            return IpType.BUSINESS
        }
        if (source.companyType.equals("isp", true) ||
            source.asnType.equals("isp", true) ||
            source.connectionType.equals("isp", true) ||
            residentialKeywords.any { blob.contains(it) }
        ) {
            return IpType.RESIDENTIAL
        }
        if (source.connectionType.equals("education", true) || source.companyType.equals("education", true)) {
            return IpType.BUSINESS
        }
        return IpType.UNKNOWN
    }

    private fun weight(source: IpIntelSourceResult): Int = when (source.sourceId) {
        "ip-api.com", "ipapi.is", "ipwho.is" -> 3
        "ipinfo.io", "geojs.io" -> 2
        else -> 1
    }
}
