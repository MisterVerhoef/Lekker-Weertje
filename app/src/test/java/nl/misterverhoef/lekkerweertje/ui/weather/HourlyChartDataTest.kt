package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.data.weather.HourlyWeather
import org.junit.Assert.assertEquals
import org.junit.Test

class HourlyChartDataTest {
    @Test fun mergesTimesChronologicallyAndIgnoresInvalidEntries() {
        val a = HourlyWeather(listOf("2026-11-26T12:00", "bad", "2026-11-26T10:00"), listOf(12.0, 99.0, 10.0), null, null, null)
        val b = HourlyWeather(listOf("2026-11-26T11:00", "2026-11-26T10:00"), listOf(11.0, 8.0), null, null, null)
        assertEquals(listOf("2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00"), mergeHourlyChartTimes(listOf(a, b)))
    }

    @Test fun alignsHourlyValuesByTimestampAndPreservesMissingHours() {
        val hourly = HourlyWeather(listOf("2026-11-26T11:00", "2026-11-26T09:00"), listOf(11.0, 9.0), null, null, null)
        assertEquals(listOf(9.0, null, 11.0), alignHourlyTemperatureValues(hourly, listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00")))
    }

    @Test fun filtersInvalidValuesAndConvertsToFahrenheit() {
        val hourly = HourlyWeather(listOf("2026-11-26T09:00", "2026-11-26T10:00", "invalid"), listOf(0.0, Double.NaN, 4.0), null, null, null)
        assertEquals(listOf(32.0, null, null), alignHourlyTemperatureValues(hourly, listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00"), fahrenheit = true))
        assertEquals(listOf(null, null), alignHourlyTemperatureValues(null, listOf("2026-11-26T09:00", "2026-11-26T10:00")))
    }
}
