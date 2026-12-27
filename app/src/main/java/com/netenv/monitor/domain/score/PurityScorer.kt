package com.netenv.monitor.domain.score

import com.netenv.monitor.domain.model.IpIntelSourceResult
import com.netenv.monitor.domain.model.IpType
import com.netenv.monitor.domain.model.NativeHint
import com.netenv.monitor.domain.model.PrivacyFlags
import com.netenv.monitor.domain.model.PurityGrade
import com.netenv.monitor.domain.model.PurityScore
import com.netenv.monitor.domain.model.ScoreReason

object PurityScorer {

    fun score(
        ipType: IpType,
        flags: PrivacyFlags,
        nativeHint: NativeHint,
        sources: List<IpIntelSourceResult>,
        vpnTunnelActive: Boolean = false,
    ): PurityScore {
        val reasons = mutableListOf<ScoreReason>()
        var score = 72
        reasons += ScoreReason(72, "基础分", "以中性网络环境作为起点，再按类型、隐私标记与一致性加减分")

        when (ipType) {
            IpType.RESIDENTIAL -> {
                score += 22
                reasons += ScoreReason(22, "家宽住宅", "出口更接近家庭宽带，纯净度通常更高")
            }
            IpType.MOBILE -> {
                score += 12
                reasons += ScoreReason(12, "移动网络", "运营商移动出口可用，但共享与动态特征更明显")
            }
            IpType.BUSINESS -> {
                score += 8
                reasons += ScoreReason(8, "商业宽带", "企业或商业接入，共享程度高于家宽")
            }
            IpType.DATACENTER -> {
                score -= 28
                reasons += ScoreReason(-28, "机房 / 数据中心", "托管、云厂商或机房出口会被大量风控系统重点标记")
            }
            IpType.UNKNOWN -> {
                reasons += ScoreReason(0, "类型未知", "情报源未能稳定判定接入类型，未额外加减分")
            }
        }

        if (flags.tor) {
            score -= 40
            reasons += ScoreReason(-40, "Tor 出口", "检测到 Tor 节点，匿名网络风险极高")
        }
        if (flags.proxy) {
            score -= 22
            reasons += ScoreReason(-22, "代理标记", "至少一家情报源将出口标记为代理")
        }
        if (flags.vpn) {
            score -= 18
            reasons += ScoreReason(-18, "VPN 标记", "至少一家情报源将出口标记为 VPN")
        }
        if (flags.hosting && ipType != IpType.DATACENTER) {
            score -= 16
            reasons += ScoreReason(-16, "Hosting 标记", "出口带有托管 / 主机托管特征")
        }
        if (flags.abuser) {
            score -= 14
            reasons += ScoreReason(-14, "滥用记录", "情报源提示该地址存在滥用或高风险行为")
        }
        if (flags.crawler) {
            score -= 8
            reasons += ScoreReason(-8, "爬虫标记", "出口被识别为爬虫或自动化流量")
        }
        if (flags.satellite) {
            score -= 6
            reasons += ScoreReason(-6, "卫星网络", "卫星接入延迟与共享特征更明显")
        }
        if (nativeHint == NativeHint.BROADCAST) {
            score -= 10
            reasons += ScoreReason(-10, "广播 / 任播", "地址呈现广播或共享出口特征，原生属性偏弱")
        } else if (nativeHint == NativeHint.NATIVE) {
            score += 6
            reasons += ScoreReason(6, "原生倾向", "地理归属集中，未见明显广播特征")
        }

        val abuse = sources.mapNotNull { it.abuseScore }.maxOrNull()
        if (abuse != null && abuse >= 0.01) {
            val penalty = when {
                abuse >= 0.2 -> 16
                abuse >= 0.05 -> 10
                else -> 5
            }
            score -= penalty
            reasons += ScoreReason(-penalty, "滥用评分偏高", "最高滥用评分约为 ${"%.4f".format(abuse)}")
        }

        val ok = sources.filter { it.success }
        val countries = ok.mapNotNull { it.countryCode?.uppercase() }.distinct()
        if (ok.size >= 3 && countries.size == 1) {
            score += 5
            reasons += ScoreReason(5, "多源一致", "多家情报源对国家归属判断一致")
        } else if (countries.size >= 2) {
            score -= 6
            reasons += ScoreReason(-6, "多源分歧", "情报源对国家归属存在分歧：${countries.joinToString()}")
        }

        if (ok.size <= 1) {
            score -= 8
            reasons += ScoreReason(-8, "情报源不足", "成功返回的情报源过少，评分可信度下降")
        }

        if (vpnTunnelActive) {
            score -= 8
            reasons += ScoreReason(-8, "本机 VPN 隧道", "系统检测到活动 VPN 传输，出口可能经过隧道封装")
        }

        val clamped = score.coerceIn(0, 100)
        if (clamped != score) {
            reasons += ScoreReason(clamped - score, "分数截断", "最终分数限制在 0–100")
        }
        return PurityScore(
            score = clamped,
            grade = PurityGrade.fromScore(clamped),
            reasons = reasons,
        )
    }
}
