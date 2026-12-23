package com.lynk03.dash.vehicle

import android.os.Build
import java.util.Locale

/**
 * Identifies the 2025 Lynk & Co 03 head unit (`DesaySV CS11_A4`, `geely_fx11`, Android 11, 8155).
 */
object LynkHeadUnit {
    private val CS11_TOKEN = Regex("(?:^|[/._-])cs11_?a4(?:$|[/.:_-])")

    data class Info(
        val isLynk03: Boolean,
        val displayLabel: String,
        val summary: String,
    )

    fun current(): Info = inspect(
        brand = Build.BRAND.orEmpty(),
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
        product = Build.PRODUCT.orEmpty(),
        device = Build.DEVICE.orEmpty(),
        fingerprint = Build.FINGERPRINT.orEmpty(),
        release = Build.VERSION.RELEASE.orEmpty(),
    )

    fun inspect(
        brand: String,
        manufacturer: String,
        model: String,
        product: String,
        device: String,
        fingerprint: String,
        release: String,
    ): Info {
        val fields = listOf(brand, manufacturer, model, product, device)
            .map { it.lowercase(Locale.ROOT) }
        val isCs11 = fields.any { it == "cs11_a4" || it == "cs11a4" } ||
            CS11_TOKEN.containsMatchIn(fingerprint.lowercase(Locale.ROOT))
        val isLynk = fields.any { it.contains("lynk") || it.contains("desaysv") || it.contains("geely") }
        val label = when {
            isCs11 -> "领克 03 (CS11_A4)"
            isLynk -> "吉利/领克车机 (${model.ifBlank { product }})"
            else -> "通用 Android (${model.ifBlank { "Device" }})"
        }
        val summary = "Model=$model Product=$product Manufacturer=$manufacturer Android=$release"
        return Info(isLynk03 = isCs11, displayLabel = label, summary = summary)
    }
}
