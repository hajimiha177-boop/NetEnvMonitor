package com.netenv.monitor.domain.parse

import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.str(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val value = opt(key) ?: return null
    val text = value.toString().trim()
    return text.takeIf { it.isNotEmpty() && it != "null" && it != "undefined" }
}

internal fun JSONObject.bool(key: String): Boolean? {
    if (!has(key) || isNull(key)) return null
    return when (val value = opt(key)) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> when (value.trim().lowercase()) {
            "true", "yes", "1" -> true
            "false", "no", "0" -> false
            else -> null
        }
        else -> null
    }
}

internal fun JSONObject.num(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    return when (val value = opt(key)) {
        is Number -> value.toDouble()
        is String -> value.trim().toDoubleOrNull()
            ?: Regex("""-?\d+(?:\.\d+)?""").find(value)?.value?.toDoubleOrNull()
        else -> null
    }
}

internal fun JSONObject.obj(key: String): JSONObject? {
    if (!has(key) || isNull(key)) return null
    return optJSONObject(key)
}

internal fun JSONObject.arr(key: String): JSONArray? {
    if (!has(key) || isNull(key)) return null
    return optJSONArray(key)
}

internal fun looksLikeIpv4(ip: String?): Boolean =
    ip != null && ip.matches(Regex("""\d{1,3}(?:\.\d{1,3}){3}"""))

internal fun looksLikeIpv6(ip: String?): Boolean =
    ip != null && ip.contains(':') && !ip.contains(' ')

internal fun parseAsnNumber(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val match = Regex("""(?i)AS\s*(\d+)""").find(raw)
    if (match != null) return "AS${match.groupValues[1]}"
    val digits = raw.trim().removePrefix("AS").removePrefix("as")
    return digits.toIntOrNull()?.let { "AS$it" }
}

internal fun parseAsnName(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val stripped = raw.replace(Regex("""(?i)^AS\s*\d+\s*"""), "").trim()
    return stripped.takeIf { it.isNotEmpty() }
}

internal object CountryCodes {
    private val nameToCode = mapOf(
        "china" to "CN",
        "中国" to "CN",
        "united states" to "US",
        "united states of america" to "US",
        "usa" to "US",
        "hong kong" to "HK",
        "taiwan" to "TW",
        "japan" to "JP",
        "south korea" to "KR",
        "korea" to "KR",
        "singapore" to "SG",
        "united kingdom" to "GB",
        "great britain" to "GB",
        "germany" to "DE",
        "france" to "FR",
        "canada" to "CA",
        "australia" to "AU",
        "russia" to "RU",
        "india" to "IN",
        "brazil" to "BR",
        "netherlands" to "NL",
        "ireland" to "IE",
        "sweden" to "SE",
        "switzerland" to "CH",
        "italy" to "IT",
        "spain" to "ES",
        "mexico" to "MX",
        "turkey" to "TR",
        "vietnam" to "VN",
        "thailand" to "TH",
        "malaysia" to "MY",
        "indonesia" to "ID",
        "philippines" to "PH",
        "united arab emirates" to "AE",
        "macao" to "MO",
        "macau" to "MO",
    )

    fun normalize(codeOrName: String?): String? {
        if (codeOrName.isNullOrBlank()) return null
        val trimmed = codeOrName.trim()
        if (trimmed.length == 2 && trimmed.all { it.isLetter() }) {
            return trimmed.uppercase()
        }
        return nameToCode[trimmed.lowercase()]
    }

    fun displayName(code: String?, fallback: String?): String? {
        if (!fallback.isNullOrBlank() && fallback.length > 2) return fallback
        return when (code?.uppercase()) {
            "CN" -> "中国"
            "US" -> "美国"
            "HK" -> "中国香港"
            "TW" -> "中国台湾"
            "MO" -> "中国澳门"
            "JP" -> "日本"
            "KR" -> "韩国"
            "SG" -> "新加坡"
            "GB" -> "英国"
            "DE" -> "德国"
            "FR" -> "法国"
            "CA" -> "加拿大"
            "AU" -> "澳大利亚"
            "RU" -> "俄罗斯"
            "NL" -> "荷兰"
            "IE" -> "爱尔兰"
            else -> fallback ?: code
        }
    }
}
