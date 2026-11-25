package nl.misterverhoef.lekkerweertje.ui.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
            alert("1", "Wind", "Severe"), alert("2", " ", "Moderate"),
            alert("3", "Fog", "Unknown"), alert("4", "Rain", "Minor")
        ))
        assertEquals(listOf("1", "4"), result.map { it.id })
    }

    @Test fun duplicateIdsAreRemovedAndSeveritySortIsDescending() {
        val result = AlertParsing.filterAndSort(listOf(
            alert("minor", "Minor warning", "Minor"), alert("extreme", "Extreme warning", "Extreme"),
            alert("extreme", "Duplicate", "Severe"), alert("moderate", "Moderate warning", "Moderate")
        ))
        assertEquals(listOf("extreme", "moderate", "minor"), result.map { it.id })
        assertEquals("Extreme warning", result.first().title)
    }

    @Test fun severityRankingIsCaseAndWhitespaceInsensitive() {
        assertEquals(AlertParsing.severityRank("severe"), AlertParsing.severityRank(" SEVERE "))
    }

    @Test fun parsesAtomCapFieldsAndPrefersCapLink() {
        val feed = """
            <feed xmlns="http://www.w3.org/2005/Atom" xmlns:cap="urn:oasis:names:tc:emergency:cap:1.2">
              <entry>
                <title>Storm warning</title><cap:identifier>id-123</cap:identifier>
                <cap:event>Thunderstorms</cap:event><cap:severity>Severe</cap:severity>
                <cap:certainty>Likely</cap:certainty><cap:urgency>Expected</cap:urgency>
                <cap:areadesc>Utrecht</cap:areadesc><cap:description>Heavy rain</cap:description>
                <cap:instruction>Stay indoors</cap:instruction><cap:expires>2026-11-25T18:00:00Z</cap:expires>
                <link href="https://example.test/atom" type="text/html"/>
                <link href="https://example.test/cap" type="application/cap+xml"/>
              </entry>
            </feed>
        """.trimIndent()
        val parsed = AlertParsing.parseFeed(feed)
        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals("id-123", item.id)
        assertEquals("Storm warning", item.title)
        assertEquals("Thunderstorms", item.event)
        assertEquals("Severe", item.severity)
        assertEquals("Utrecht", item.area)
        assertEquals("Heavy rain", item.description)
        assertEquals("Stay indoors", item.instruction)
        assertEquals("https://example.test/cap", item.link)
    }

    @Test fun parserSkipsInvalidEntriesAndDeduplicates() {
        val feed = """
          <feed xmlns="http://www.w3.org/2005/Atom" xmlns:cap="urn:cap">
            <entry><title>Valid</title><cap:identifier>x</cap:identifier><cap:severity>Moderate</cap:severity></entry>
            <entry><title> </title><cap:severity>Severe</cap:severity></entry>
            <entry><title>Unknown</title><cap:severity>Unknown</cap:severity></entry>
            <entry><title>Duplicate</title><cap:identifier>x</cap:identifier><cap:severity>Extreme</cap:severity></entry>
          </feed>
        """.trimIndent()
        val parsed = AlertParsing.parseFeed(feed)
        assertEquals(listOf("x"), parsed.map { it.id })
        assertEquals("Valid", parsed.single().title)
    }

    @Test fun rejectsDoctypeAndExternalEntityDeclarations() {
        val malicious = """<!DOCTYPE feed [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><feed><entry><title>&xxe;</title></entry></feed>"""
        try {
            AlertParsing.parseFeed(malicious)
            assertTrue("Expected unsafe XML to be rejected", false)
        } catch (_: Exception) {
            // Secure parser rejects the DOCTYPE.
        }
    }
}
