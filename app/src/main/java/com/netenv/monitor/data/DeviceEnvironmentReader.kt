package com.netenv.monitor.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.netenv.monitor.domain.model.DeviceEnvironment
import com.netenv.monitor.domain.model.SimSlotInfo
import java.util.Locale
import java.util.TimeZone

class DeviceEnvironmentReader(private val context: Context) {

    @SuppressLint("MissingPermission")
    fun read(): DeviceEnvironment {
        val locale = Locale.getDefault()
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        var simIso: String? = null
        var simOp: String? = null
        var simName: String? = null
        var note: String? = null
        val slots = mutableListOf<SimSlotInfo>()
        try {
            simIso = tm?.simCountryIso?.takeIf { it.isNotBlank() }
            simOp = tm?.simOperator?.takeIf { it.isNotBlank() }
            simName = tm?.simOperatorName?.takeIf { it.isNotBlank() }
            if (tm?.simState == TelephonyManager.SIM_STATE_ABSENT) {
                note = "未检测到 SIM 卡"
            }
        } catch (_: SecurityException) {
            note = "系统限制了 SIM 信息读取"
        } catch (_: Throwable) {
            note = "无法读取 SIM 信息"
        }

        try {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val list = if (Build.VERSION.SDK_INT >= 22) sm?.activeSubscriptionInfoList else null
            list?.forEach { info ->
                slots += SimSlotInfo(
                    slotIndex = info.simSlotIndex,
                    countryIso = info.countryIso?.takeIf { it.isNotBlank() },
                    operator = listOfNotNull(
                        info.mccStringOrNull(),
                        info.mncStringOrNull(),
                    ).joinToString("").ifBlank { null },
                    operatorName = info.carrierName?.toString()?.takeIf { it.isNotBlank() },
                )
            }
        } catch (_: SecurityException) {
            if (note == null) note = "双卡详情需要电话权限，已使用默认 SIM 信息"
        } catch (_: Throwable) {
            // Dual-SIM listing is optional.
        }

        if (simIso.isNullOrBlank() && simOp.isNullOrBlank() && slots.isEmpty() && note == null) {
            note = "未读取到 SIM 国家或运营商"
        }

        return DeviceEnvironment(
            timeZoneId = TimeZone.getDefault().id,
            localeTag = locale.toLanguageTag(),
            localeLanguage = locale.language.orEmpty(),
            localeCountry = locale.country.orEmpty(),
            simCountryIso = simIso,
            simOperator = simOp,
            simOperatorName = simName,
            simSlots = slots,
            simNote = note,
        )
    }
}

private fun android.telephony.SubscriptionInfo.mccStringOrNull(): String? {
    return if (Build.VERSION.SDK_INT >= 29) {
        mccString
    } else {
        @Suppress("DEPRECATION")
        mcc.takeIf { it > 0 }?.toString()
    }
}

private fun android.telephony.SubscriptionInfo.mncStringOrNull(): String? {
    return if (Build.VERSION.SDK_INT >= 29) {
        mncString
    } else {
        @Suppress("DEPRECATION")
        mnc.takeIf { it >= 0 }?.toString()?.padStart(2, '0')
    }
}
