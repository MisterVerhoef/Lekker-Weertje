package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetBinding
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetRainSummaryCalculator
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetWeatherLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
