package nl.misterverhoef.lekkerweertje.ui.weather

/** Stable Dutch relative labels for the five-day forecast strip. */
fun dailyForecastLabel(index: Int, date: String): String {
    when (index) {
        0 -> return "Vandaag"
        1 -> return "Morgen"
        2 -> return "Overmorgen"
    }
    return runCatching {
        java.time.LocalDate.parse(date)
            .dayOfWeek
            .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale("nl", "NL"))
            .removeSuffix(".")
            .replaceFirstChar { it.uppercase(java.util.Locale("nl", "NL")) }
    }.getOrElse { "Dag ${index + 1}" }
}

/** A concise single announcement for screen-reader users navigating forecast cards. */
fun dailyForecastAccessibilityLabel(label: String, maximum: String, minimum: String, precipitation: String): String =
    "$label, maximum $maximum, minimum $minimum, neerslagkans $precipitation"
