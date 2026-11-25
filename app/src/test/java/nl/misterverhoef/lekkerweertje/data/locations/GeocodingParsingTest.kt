package nl.misterverhoef.lekkerweertje.data.locations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
class GeocodingParsingTest {
    @Test fun mapsResultsAndDropsInvalidCoordinatesAndBlankNames() {
        val parsed = parseGeocodingResults(GeocodingResponse(listOf(
            GeocodingResult(1, "Rotterdam", 51.92, 4.48, "Nederland", "NL", "Zuid-Holland"),
            GeocodingResult(2, " ", 51.0, 4.0), GeocodingResult(3, "Invalid", 95.0, 4.0),
            GeocodingResult(4, "Invalid", 51.0, 190.0))))
        assertEquals(1, parsed.size)
        assertEquals("Rotterdam, Zuid-Holland, Nederland", parsed.first().displayLabel())
    }
    @Test fun deduplicatesAndLimitsResults() {
        val results=(1..10).map { GeocodingResult(it.toLong(), "Place " + it, 50.0+it, 4.0) } +
            GeocodingResult(1, "Duplicate", 51.0, 4.0)
        val parsed=parseGeocodingResults(GeocodingResponse(results))
        assertEquals(8, parsed.size); assertEquals(1, parsed.count { it.id==1L })
    }
    @Test fun labelAndKeyFallbacks() {
        val place=GeoPlace(name="Oslo",latitude=59.9,longitude=10.7,countryCode="NO")
        assertEquals("Oslo",place.displayLabel()); assertEquals("NO",place.secondaryLabel())
        assertTrue(place.favoriteKey().startsWith("coord:"))
    }
    @Test fun absentResultsReturnEmpty() { assertTrue(parseGeocodingResults(GeocodingResponse()).isEmpty()) }
}
