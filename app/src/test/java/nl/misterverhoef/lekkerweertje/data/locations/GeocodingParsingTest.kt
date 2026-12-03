package nl.misterverhoef.lekkerweertje.data.locations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeocodingParsingTest {
    @Test fun mapsResultsAndDropsInvalidCoordinatesAndBlankNames() {
        val parsed = parseGeocodingResults(GeocodingResponse(listOf(
            GeocodingResult(1, "Rotterdam", 51.92, 4.48, "Nederland", "NL", "Zuid-Holland"),
            GeocodingResult(2, " ", 51.0, 4.0),
            GeocodingResult(3, "Invalid", 95.0, 4.0),
            GeocodingResult(4, "Invalid", 51.0, 190.0)
        )))
        assertEquals(1, parsed.size)
        assertEquals("Rotterdam, Zuid-Holland, Nederland", parsed.first().displayLabel())
    }

    @Test fun rejectsNonFiniteCoordinates() {
        val parsed = parseGeocodingResults(GeocodingResponse(listOf(
            GeocodingResult(1, "NaN latitude", Double.NaN, 4.0),
            GeocodingResult(2, "Infinite longitude", 51.0, Double.POSITIVE_INFINITY),
            GeocodingResult(3, "Valid", 51.0, 4.0)
        )))
        assertEquals(listOf("Valid"), parsed.map { it.name })
    }

    @Test fun labelsAvoidCaseInsensitiveDuplicates() {
        val place = GeoPlace(name="Springfield", latitude=39.8, longitude=-89.6, country="United States", admin1=" united states ")
        assertEquals("Springfield, United States", place.displayLabel())
        assertEquals("United States", place.secondaryLabel())
    }

    @Test fun deduplicatesAndLimitsResults() {
        val results=(1..10).map { GeocodingResult(it.toLong(), "Place " + it, 50.0+it, 4.0) } +
            GeocodingResult(1, "Duplicate", 51.0, 4.0)
        val parsed=parseGeocodingResults(GeocodingResponse(results))
        assertEquals(8, parsed.size)
        assertEquals(1, parsed.count { it.id==1L })
    }

    @Test fun labelAndKeyFallbacks() {
        val place=GeoPlace(name="Oslo",latitude=59.9,longitude=10.7,countryCode="NO")
        assertEquals("Oslo",place.displayLabel())
        assertEquals("NO",place.secondaryLabel())
        assertEquals("coord:59.90000,10.70000", place.favoriteKey())
    }

    @Test fun coordinateFavoriteKeysUseFiveDecimalPlacesToAvoidNearbyPlaceCollisions() {
        val first = GeoPlace(name="First", latitude=52.09071, longitude=5.12141)
        val nearby = GeoPlace(name="Nearby", latitude=52.09072, longitude=5.12142)
        val sameRounded = GeoPlace(name="Same rounded", latitude=52.090714, longitude=5.121414)

        assertTrue(first.favoriteKey() != nearby.favoriteKey())
        assertEquals(first.favoriteKey(), sameRounded.favoriteKey())
    }

    @Test fun coordinateFavoriteKeysNormalizeRoundedNegativeZero() {
        val positiveZero = GeoPlace(name="Positive zero", latitude=0.0, longitude=0.0)
        val negativeZero = GeoPlace(name="Negative zero", latitude=-0.0, longitude=-0.0)
        val roundedNegativeZero = GeoPlace(name="Rounded negative zero", latitude=-0.000004, longitude=-0.000004)

        assertEquals(positiveZero.favoriteKey(), negativeZero.favoriteKey())
        assertEquals(positiveZero.favoriteKey(), roundedNegativeZero.favoriteKey())
        assertEquals("coord:0.00000,0.00000", roundedNegativeZero.favoriteKey())
    }

    @Test fun countryCodesAreTrimmedAndNormalizedToUppercase() {
        val parsed = parseGeocodingResults(GeocodingResponse(listOf(
            GeocodingResult(1, "City", 52.0, 5.0, countryCode = " nl ")
        )))
        assertEquals("NL", parsed.single().countryCode)
        assertEquals("NL", parsed.single().secondaryLabel())
    }

    @Test fun absentResultsReturnEmpty() {
        assertTrue(parseGeocodingResults(GeocodingResponse()).isEmpty())
    }

    @Test fun sanitizesPersistedFavoritesAndDropsInvalidOrDuplicateEntries() {
        val parsed = sanitizeSavedPlaces(listOf(
            GeoPlace(1, "  Utrecht  ", 52.09, 5.12, " Nederland ", " nl ", " Utrecht "),
            GeoPlace(1, "Duplicate ID", 52.10, 5.13),
            GeoPlace(2, " ", 52.0, 5.0),
            GeoPlace(3, "Invalid latitude", 91.0, 5.0),
            GeoPlace(4, "Invalid longitude", 52.0, -181.0),
            GeoPlace(5, "NaN", Double.NaN, 5.0),
            null,
            GeoPlace(-1, "Coordinate fallback", -0.000004, -0.000004, countryCode = " xx ")
        ))

        assertEquals(2, parsed.size)
        assertEquals("Utrecht", parsed.first().name)
        assertEquals("Nederland", parsed.first().country)
        assertEquals("NL", parsed.first().countryCode)
        assertEquals("Utrecht", parsed.first().admin1)
        assertEquals("coord:0.00000,0.00000", parsed.last().favoriteKey())
        assertEquals(null, parsed.last().id)
    }

    @Test fun sanitizedFavoritesAreLimitedToTwentyAndKeepFirstOccurrence() {
        val places = (1..25).map { GeoPlace(it.toLong(), "Place $it", 50.0, 4.0 + it / 100.0) }
        val sanitized = sanitizeSavedPlaces(places)

        assertEquals(20, sanitized.size)
        assertEquals("Place 1", sanitized.first().name)
        assertEquals("Place 20", sanitized.last().name)
    }

    @Test fun invalidGeocodingIdsFallbackToCoordinatesAndDeduplicate() {
        val parsed = parseGeocodingResults(GeocodingResponse(listOf(
            GeocodingResult(-1, "First invalid ID", 52.0, 5.0),
            GeocodingResult(0, "Duplicate invalid ID", 52.0, 5.0),
            GeocodingResult(-2, "Second location", 52.01, 5.01)
        )))

        assertEquals(2, parsed.size)
        assertEquals(null, parsed.first().id)
        assertEquals("coord:52.00000,5.00000", parsed.first().favoriteKey())
        assertEquals("coord:52.01000,5.01000", parsed.last().favoriteKey())
    }

    @Test fun savedPlacesPreferenceRejectsUnexpectedTypesAndMalformedJson() {
        assertEquals(null, parseSavedPlacesPreference(42))
        assertEquals(null, parseSavedPlacesPreference("{"))
        assertEquals(null, parseSavedPlacesPreference("null"))
    }

    @Test fun savedPlacesPreferenceSanitizesDecodedFavorites() {
        val json = """[
            {"id":1,"name":" Utrecht ","latitude":52.09,"longitude":5.12},
            {"id":2,"name":" ","latitude":52.0,"longitude":5.0},
            null
        ]"""

        val parsed = parseSavedPlacesPreference(json)

        assertEquals(1, parsed?.size)
        assertEquals("Utrecht", parsed?.single()?.name)
        assertTrue(parseSavedPlacesPreference("[]")!!.isEmpty())
    }

    @Test fun acceptsCoordinatesAtGeographicBoundariesAndRejectsValuesOutsideThem() {
        val parsed = parseGeocodingResults(GeocodingResponse(listOf(
            GeocodingResult(1, "North Pole", 90.0, 0.0),
            GeocodingResult(2, "South Pole", -90.0, 0.0),
            GeocodingResult(3, "Date line east", 0.0, 180.0),
            GeocodingResult(4, "Date line west", 0.0, -180.0),
            GeocodingResult(5, "Beyond north", 90.000001, 0.0),
            GeocodingResult(6, "Beyond west", 0.0, -180.000001)
        )))

        assertEquals(
            listOf("North Pole", "South Pole", "Date line east", "Date line west"),
            parsed.map { it.name }
        )
    }
}
