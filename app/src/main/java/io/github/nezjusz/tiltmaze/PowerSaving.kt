package io.github.nezjusz.tiltmaze

import android.content.Context
import android.os.Build
import android.os.PowerManager

/** Makers high on dontkillmyapp.com's list, with the name of their page there. */
private val GUIDES = mapOf(
    "xiaomi" to "xiaomi", "redmi" to "xiaomi", "poco" to "xiaomi",
    "huawei" to "huawei", "honor" to "huawei",
    "samsung" to "samsung", "oneplus" to "oneplus", "oppo" to "oppo", "realme" to "realme", "vivo" to "vivo", "iqoo" to "vivo",
    "ulefone" to "ulefone", "meizu" to "meizu", "asus" to "asus", "wiko" to "wiko", "lenovo" to "lenovo", "blackview" to "blackview",
    "tecno" to "tecno", "infinix" to "tecno", "itel" to "tecno",
)

/** The guide for a phone known to stop apps in the background, or null for other phones. */
fun powerGuide(manufacturer: String, brand: String, model: String): String? {
    // Made by these companies, but with Google's own Android.
    if (brand.equals("google", true) || model.startsWith("Mi A")) return null
    val page = GUIDES[brand.lowercase()] ?: GUIDES[manufacturer.lowercase().substringBefore(' ')] ?: return null
    return "https://dontkillmyapp.com/$page"
}

/** Null as well if the user already lifted the battery limits for this app. */
fun powerGuide(context: Context): String? {
    if (context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) return null
    return powerGuide(Build.MANUFACTURER, Build.BRAND, Build.MODEL)
}

const val MAX_POWER_TIPS = 2

/** Once when reminders are on, and once more only if a reminder did not come. */
fun powerTipDue(shown: Int, missed: Boolean) = shown == 0 || shown < MAX_POWER_TIPS && missed
