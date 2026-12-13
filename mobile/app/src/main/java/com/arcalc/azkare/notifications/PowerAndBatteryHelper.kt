package com.arcalc.azkare.notifications

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

data class PowerHealthState(
    val isIgnoringBatteryOptimizations: Boolean,
    val isPowerSaveMode: Boolean,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val isLowBattery: Boolean,
    val oemName: String,
    val oemGuidanceTitle: String,
    val oemGuidanceSteps: List<String>
)

object PowerAndBatteryHelper {

    fun getPowerHealthState(context: Context): PowerHealthState {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

        val ignoringOptimizations = pm.isIgnoringBatteryOptimizations(context.packageName)
        val isPowerSave = pm.isPowerSaveMode
        val batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).let {
            if (it in 0..100) it else 100
        }
        val status = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val isLowBattery = !isCharging && batteryPct < 15

        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val (title, steps) = when {
            manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco") -> {
                "إعدادات شاومي (MIUI / HyperOS)" to listOf(
                    "افتح معلومات التطبيق ← موفر البطارية ← اختر «لا توجد قيود» (No restrictions).",
                    "فعّل خيار «التشغيل التلقائي» (Autostart) من تطبيق الحماية.",
                    "ثبّت التطبيق في شاشة التطبيقات الحديثة (قفل التطبيق) لتجنب إغلاقه."
                )
            }
            manufacturer.contains("samsung") -> {
                "إعدادات سامسونج (OneUI)" to listOf(
                    "افتح معلومات التطبيق ← البطارية ← اختر «غير مقيد» (Unrestricted).",
                    "تأكد من عدم وجود «أذكاري» ضمن قائمة «التطبيقات في وضع السكون» أو «السكون العميق»."
                )
            }
            manufacturer.contains("oppo") || manufacturer.contains("realme") || manufacturer.contains("oneplus") -> {
                "إعدادات أوبو / ريلمي / ون بلس" to listOf(
                    "افتح معلومات التطبيق ← استخدام البطارية ← فعّل «السماح بالنشاط في الخلفية» و«السماح بالتشغيل التلقائي».",
                    "عطّل تحسين البطارية التلقائي للتطبيق."
                )
            }
            manufacturer.contains("huawei") || manufacturer.contains("honor") -> {
                "إعدادات هواوي / هونر (EMUI / MagicOS)" to listOf(
                    "افتح الإعدادات ← البطارية ← تشغيل التطبيقات ← حوّل «أذكاري» إلى «إدارة يدوياً».",
                    "فعّل جميع الخيارات الثلاثة: التشغيل التلقائي، التشغيل الثانوي، والعمل في الخلفية."
                )
            }
            else -> {
                "إعدادات نظام أندرويد" to listOf(
                    "اضغط على زر «استثناء من تحسين البطارية» أدناه واختر «السماح» لضمان دقة التنبيهات.",
                    "تحقق من منح إذن الإشعارات ومنبهات الوقت الدقيق عند الحاجة."
                )
            }
        }

        return PowerHealthState(
            isIgnoringBatteryOptimizations = ignoringOptimizations,
            isPowerSaveMode = isPowerSave,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            isLowBattery = isLowBattery,
            oemName = Build.MANUFACTURER.orEmpty().ifBlank { "Android" },
            oemGuidanceTitle = title,
            oemGuidanceSteps = steps
        )
    }

    fun buildIgnoreBatteryOptimizationIntent(context: Context): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun shouldDeferBackgroundNetworkSync(context: Context, wifiOnly: Boolean): String? {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batteryPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val status = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        if (pm.isPowerSaveMode) {
            return "تم تأجيل المزامنة: وضع توفير البطارية نشط"
        }
        if (!isCharging && batteryPct in 1..14) {
            return "تم تأجيل المزامنة: البطارية منخفضة ($batteryPct%)"
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return "لا يوجد اتصال بالإنترنت"
        val caps = cm.getNetworkCapabilities(network) ?: return "لا يوجد اتصال بالإنترنت"
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return "لا يوجد اتصال بالإنترنت"
        }
        if (wifiOnly && !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return "تم تأجيل المزامنة: وضع Wi-Fi فقط مفعّل"
        }
        return null
    }
}
