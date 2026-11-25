package nl.misterverhoef.lekkerweertje.ui.alerts

import org.junit.Assert.assertEquals
import org.junit.Test

class AlertParsingTest {
    private fun alert(id: String, title: String, severity: String) = WeatherAlert(
        id, title, "", "", severity, "", "", "", "", "", "", "", "", ""
    )

    @Test fun severityRankingOrdersAlertsFromExtremeToMinor() {
        assertEquals(4, AlertParsing.severityRank("Extreme"))
        assertEquals(3, AlertParsing.severityRank("SEVERE"))
        assertEquals(2, AlertParsing.severityRank("Moderate"))
        assertEquals(1, AlertParsing.severityRank("Minor"))
        assertEquals(0, AlertParsing.severityRank("Unknown"))
        assertEquals(0, AlertParsing.severityRank("n/a"))
    }

    @Test fun filteringRemovesBlankTitlesAndUnknownSeverity() {
        val result = AlertParsing.filterAndSort(listOf(
            alert("1", "Wind", "Severe"),
            alert("2", " ", "Moderate"),
            alert("3", "Fog", "Unknown"),
            alert("4", "Rain", "Minor")
        ))
        assertEquals(listOf("1", "4"), result.map { it.id })
    }

    @Test fun duplicateIdsAreRemovedAndSeveritySortIsDescending() {
        val result = AlertParsing.filterAndSort(listOf(
            alert("minor", "Minor warning", "Minor"),
            alert("extreme", "Extreme warning", "Extreme"),
            alert("extreme", "Duplicate", "Severe"),
            alert("moderate", "Moderate warning", "Moderate")
        ))
        assertEquals(listOf("extreme", "moderate", "minor"), result.map { it.id })
        assertEquals("Extreme warning", result.first().title)
    }

    @Test fun severityRankingIsCaseAndWhitespaceInsensitive() {
        assertEquals(AlertParsing.severityRank("severe"), AlertParsing.severityRank(" SEVERE "))
    }
}
