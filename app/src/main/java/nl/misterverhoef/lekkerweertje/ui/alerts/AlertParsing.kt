package nl.misterverhoef.lekkerweertje.ui.alerts

internal object AlertParsing {
    fun severityRank(severity: String): Int = when (severity.trim().lowercase()) {
        "extreme" -> 4
        "severe" -> 3
        "moderate" -> 2
        "minor" -> 1
        else -> 0
    }

    fun filterAndSort(alerts: List<WeatherAlert>): List<WeatherAlert> =
        alerts.filter { it.title.isNotBlank() && it.severity.trim().lowercase() != "unknown" }
            .distinctBy { it.id }
            .sortedByDescending { severityRank(it.severity) }
}
