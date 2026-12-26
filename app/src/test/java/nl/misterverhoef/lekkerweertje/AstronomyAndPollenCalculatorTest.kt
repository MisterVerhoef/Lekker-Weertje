package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.domain.AstronomyAndPollenCalculator
import nl.misterverhoef.lekkerweertje.core.domain.PollenInfo
import nl.misterverhoef.lekkerweertje.core.domain.PollenRiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AstronomyAndPollenCalculatorTest {

    @Test
    fun evaluatePollen_handlesOffSeasonZeroReadingsGracefully() {
        val winterPollen = PollenInfo(
            alder = 0.0,
            birch = 0.0,
            grass = 0.0,
            mugwort = 0.0,
            olive = 0.0,
            ragweed = 0.0
        )
        val summary = AstronomyAndPollenCalculator.evaluatePollen(winterPollen)

        assertTrue(summary.isOffSeason)
        assertEquals(PollenRiskLevel.NONE, summary.overallLevel)
        assertEquals(6, summary.species.size)
        assertTrue(summary.headlineNl.contains("Nauwelijks stuifmeel"))
    }

    @Test
    fun evaluatePollen_identifiesDominantHighGrassPollen() {
        val springPollen = PollenInfo(
            alder = 2.0,
            birch = 18.0,
            grass = 75.0,
            mugwort = 0.0,
            olive = 0.0,
            ragweed = 0.0
        )
        val summary = AstronomyAndPollenCalculator.evaluatePollen(springPollen)

        assertFalse(summary.isOffSeason)
        assertEquals(PollenRiskLevel.VERY_HIGH, summary.overallLevel)
        assertEquals("Gras", summary.dominantSpecies?.nameNl)
        assertTrue(summary.headlineNl.contains("gras", ignoreCase = true))
    }

    @Test
    fun buildSunMoonSummary_computesMiddayProgressAndGoldenHours() {
        val summary = AstronomyAndPollenCalculator.buildSunMoonSummary(
            sunriseIso = "2026-06-21T05:18",
            sunsetIso = "2026-06-21T22:04",
            observationTimeIso = "2026-06-21T13:41",
            timezoneId = "Europe/Amsterdam"
        )

        assertTrue(summary.isSunUp)
        assertTrue("Expected midday progress ~0.5, got ${summary.sunProgress}", summary.sunProgress in 0.45f..0.55f)
        assertEquals("05:18", summary.sunriseLabel)
        assertEquals("22:04", summary.sunsetLabel)
        assertEquals("05:18–06:08", summary.morningGoldenHourLabel)
        assertEquals("21:14–22:04", summary.eveningGoldenHourLabel)
        assertTrue(summary.statusLabelNl.startsWith("Nog "))
    }

    @Test
    fun buildSunMoonSummary_marksNightAfterSunset() {
        val summary = AstronomyAndPollenCalculator.buildSunMoonSummary(
            sunriseIso = "2026-12-21T08:47",
            sunsetIso = "2026-12-21T16:28",
            observationTimeIso = "2026-12-21T22:00",
            timezoneId = "Europe/Amsterdam"
        )

        assertFalse(summary.isSunUp)
        assertTrue(summary.sunProgress > 1f)
        assertTrue(summary.statusLabelNl.contains("geleden onder"))
    }

    @Test
    fun calculateMoonPhase_returnsValidIlluminationAtReferenceNewAndFullMoon() {
        val newMoon = AstronomyAndPollenCalculator.calculateMoonPhase(Instant.parse("2000-01-06T18:14:00Z"))
        assertEquals("Nieuwe maan", newMoon.nameNl)
        assertTrue(newMoon.illuminationPercent <= 2)

        // Half a synodic month later (~14.765 days) -> Full Moon
        val fullMoonInstant = Instant.parse("2000-01-06T18:14:00Z").plusSeconds((14.765 * 86400).toLong())
        val fullMoon = AstronomyAndPollenCalculator.calculateMoonPhase(fullMoonInstant)
        assertEquals("Volle maan", fullMoon.nameNl)
        assertTrue(fullMoon.illuminationPercent >= 98)
    }
}
