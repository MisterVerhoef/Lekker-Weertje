package nl.misterverhoef.lekkerweertje.ui.weather

import java.util.Locale

fun formatDailyPrecipitation(amount: Double?, unit: String? = "mm"): String? {
    if (amount == null || !amount.isFinite() || amount < 0.0) return null
    val normalizedUnit = unit?.trim()?.takeIf { it.isNotEmpty() } ?: "mm"
    // Avoid displaying negative zero after rounding tiny negative values is prevented above.
    val normalizedAmount = if (amount == 0.0) 0.0 else amount
    return String.format(Locale.getDefault(), "%.1f %s", normalizedAmount, normalizedUnit)
}


/** Formats the current precipitation amount in millimeters, hiding invalid API values. */
fun formatCurrentPrecipitation(amount: Double?): String =
    formatDailyPrecipitation(amount, "mm")?.let { "Nu $it" } ?: "—"
