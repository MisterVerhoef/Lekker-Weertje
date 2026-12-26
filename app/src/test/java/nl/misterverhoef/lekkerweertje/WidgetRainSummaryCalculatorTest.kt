package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetBinding
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetGlobalSettings
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetRainSummaryCalculator
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetRefreshInterval
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetSettingsResolver
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetWeatherLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRainSummaryCalculatorTest {

    @Test
    fun `dry 2 hours produces dry Dutch headline and zero bars`() {
        val drySteps = (0 until 8).map { idx ->
            MinutelyPrecipitation("2026-12-09T14:${(idx * 15) % 60}", "14:00", 0.0)
        }

        val summary = WidgetRainSummaryCalculator.summarize(drySteps, emptyList())

        assertFalse(summary.isWet)
        assertEquals("Droog komende 2 uur", summary.headlineNl)
        assertEquals(8, summary.bars.size)
        assertTrue(summary.bars.all { it.intensityFraction == 0f })
    }

    @Test
    fun `rain starting in 30 minutes reports timing and intensity`() {
        val steps = listOf(
            MinutelyPrecipitation("t0", "14:00", 0.0),
            MinutelyPrecipitation("t1", "14:15", 0.0),
            MinutelyPrecipitation("t2", "14:30", 0.5),
            MinutelyPrecipitation("t3", "14:45", 1.0),
            MinutelyPrecipitation("t4", "15:00", 0.4),
            MinutelyPrecipitation("t5", "15:15", 0.0),
            MinutelyPrecipitation("t6", "15:30", 0.0),
            MinutelyPrecipitation("t7", "15:45", 0.0)
        )

        val summary = WidgetRainSummaryCalculator.summarize(steps, emptyList())

        assertTrue(summary.isWet)
        assertTrue(summary.headlineNl.contains("over 30 min"))
        assertTrue(summary.bars[3].isHeavy)
        assertEquals(0f, summary.bars[0].intensityFraction, 0.001f)
    }

    @Test
    fun `active rain ending within 2 hours shows dry time`() {
        val steps = listOf(
            MinutelyPrecipitation("t0", "14:00", 0.6),
            MinutelyPrecipitation("t1", "14:15", 0.3),
            MinutelyPrecipitation("t2", "14:30", 0.0),
            MinutelyPrecipitation("t3", "14:45", 0.0),
            MinutelyPrecipitation("t4", "15:00", 0.0),
            MinutelyPrecipitation("t5", "15:15", 0.0),
            MinutelyPrecipitation("t6", "15:30", 0.0),
            MinutelyPrecipitation("t7", "15:45", 0.0)
        )

        val summary = WidgetRainSummaryCalculator.summarize(steps, emptyList())

        assertTrue(summary.isWet)
        assertTrue(summary.headlineNl.contains("droog rond 14:30"))
    }

    @Test
    fun `fallback to hourly forecast when 15-min data is missing`() {
        val hours = listOf(
            HourlyForecast("2026-12-09T14:00", "14:00", 12.0, 11.0, 75, 1.2, 61, true, 18.0, 220, 80, 1.0)
        )

        val summary = WidgetRainSummaryCalculator.summarize(emptyList(), hours)

        assertTrue(summary.isWet)
        assertEquals(8, summary.bars.size)
        assertTrue(summary.headlineNl.contains("Neerslag verwacht"))
    }

    @Test
    fun `resolveBoundLocation honors pinned favorite and falls back to active if deleted`() {
        val utrecht = LocationRepository.DEFAULT_UTRECHT
        val amsterdam = LocationRepository.DEFAULT_AMSTERDAM
        val saved = listOf(utrecht, amsterdam)

        val followBinding = WidgetBinding(appWidgetId = 1, followActiveLocation = true, pinnedLocationId = null)
        assertEquals(utrecht.id, WidgetWeatherLoader.resolveBoundLocation(followBinding, saved, utrecht).id)

        val pinnedBinding = WidgetBinding(appWidgetId = 2, followActiveLocation = false, pinnedLocationId = amsterdam.id)
        assertEquals(amsterdam.id, WidgetWeatherLoader.resolveBoundLocation(pinnedBinding, saved, utrecht).id)

        val deletedBinding = WidgetBinding(appWidgetId = 3, followActiveLocation = false, pinnedLocationId = "non_existent")
        assertEquals(utrecht.id, WidgetWeatherLoader.resolveBoundLocation(deletedBinding, saved, utrecht).id)
    }

    @Test
    fun `widget settings resolver layers app defaults, global widget overrides, and per-widget overrides`() {
        val appPrefs = UserPreferences(
            temperatureUnit = TemperatureUnit.CELSIUS,
            windUnit = WindUnit.KMH,
            precipitationUnit = PrecipitationUnit.MM
        )
        val global = WidgetGlobalSettings(
            refreshInterval = WidgetRefreshInterval.HOURS_1,
            temperatureUnitOverride = null,
            windUnitOverride = WindUnit.BEAUFORT,
            precipitationUnitOverride = PrecipitationUnit.INCH
        )
        val perWidget = WidgetBinding(
            appWidgetId = 10,
            temperatureUnitOverride = TemperatureUnit.FAHRENHEIT,
            windUnitOverride = null,
            precipitationUnitOverride = null,
            refreshIntervalOverride = WidgetRefreshInterval.MINUTES_15
        )

        val resolved = WidgetSettingsResolver.resolveEffectivePreferences(appPrefs, global, perWidget)
        assertEquals(TemperatureUnit.FAHRENHEIT, resolved.temperatureUnit)
        assertEquals(WindUnit.BEAUFORT, resolved.windUnit)
        assertEquals(PrecipitationUnit.INCH, resolved.precipitationUnit)
        assertEquals(WidgetRefreshInterval.MINUTES_15, WidgetSettingsResolver.resolveEffectiveInterval(global, perWidget))
    }

    @Test
    fun `work manager interval picks shortest automatic cadence or cancels when all manual`() {
        val globalHour = WidgetGlobalSettings(refreshInterval = WidgetRefreshInterval.HOURS_1)
        val bindings = listOf(
            WidgetBinding(appWidgetId = 1, refreshIntervalOverride = WidgetRefreshInterval.HOURS_2),
            WidgetBinding(appWidgetId = 2, refreshIntervalOverride = WidgetRefreshInterval.MINUTES_15),
            WidgetBinding(appWidgetId = 3, refreshIntervalOverride = WidgetRefreshInterval.MANUAL)
        )
        assertEquals(15L, WidgetSettingsResolver.resolveWorkManagerIntervalMinutes(globalHour, bindings))

        val globalManual = WidgetGlobalSettings(refreshInterval = WidgetRefreshInterval.MANUAL)
        val allManualBindings = listOf(
            WidgetBinding(appWidgetId = 1, refreshIntervalOverride = null),
            WidgetBinding(appWidgetId = 2, refreshIntervalOverride = WidgetRefreshInterval.MANUAL)
        )
        assertNull(WidgetSettingsResolver.resolveWorkManagerIntervalMinutes(globalManual, allManualBindings))
        assertTrue(WidgetSettingsResolver.staleThresholdMinutes(WidgetRefreshInterval.HOURS_2) >= 240L)
    }
}
