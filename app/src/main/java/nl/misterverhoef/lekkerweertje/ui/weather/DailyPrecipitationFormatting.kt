package nl.misterverhoef.lekkerweertje.ui.weather

import java.util.Locale

fun formatDailyPrecipitation(amount: Double?, unit: String? = "mm"): String? {
    if (amount == null || !amount.isFinite() || amount < 0.0) return null
    val normalizedUnit = unit?.trim()?.takeIf { it.isNotEmpty() } ?: "mm"
    return String.format(Locale.getDefault(), "%.1f %s", amount, normalizedUnit)
}
