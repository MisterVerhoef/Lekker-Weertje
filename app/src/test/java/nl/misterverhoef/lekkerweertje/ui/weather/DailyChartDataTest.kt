package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.data.weather.DailyWeather
import nl.misterverhoef.lekkerweertje.data.weather.DailyUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyChartDataTest {
    private fun daily(
        maximum: List<Double?>? = listOf(10.0, 20.0),
        minimum: List<Double?>? = listOf(2.0, 8.0),
        precipitation: List<Double?>? = listOf(0.0, 4.25)
    ) = DailyWeather(null, null, maximum, minimum, null, precipitation)

    @Test fun selectsDailyMaxMinAndPrecipitationValues() {
        assertEquals(listOf(10.0, 20.0), dailyChartValues(daily(), DailyChartMetric.MaximumTemperature))
        assertEquals(listOf(2.0, 8.0), dailyChartValues(daily(), DailyChartMetric.MinimumTemperature))
        assertEquals(listOf(0.0, 4.25), dailyChartValues(daily(), DailyChartMetric.Precipitation))
    }

    @Test fun convertsOnlyTemperatureValuesToFahrenheit() {
        assertEquals(listOf(35.6, 46.4), dailyChartValues(daily(), DailyChartMetric.MinimumTemperature, fahrenheit = true))
        assertEquals(listOf(50.0, 68.0), dailyChartValues(daily(), DailyChartMetric.MaximumTemperature, fahrenheit = true))
        assertEquals(listOf(0.0, 4.25), dailyChartValues(daily(), DailyChartMetric.Precipitation, fahrenheit = true))
    }

    @Test fun filtersInvalidValuesAndNegativePrecipitation() {
        assertEquals(listOf(null, null, null), dailyChartValues(daily(maximum = listOf(null, Double.NaN, Double.POSITIVE_INFINITY)), DailyChartMetric.MaximumTemperature))
        assertEquals(listOf(1.0, null, null, null), dailyChartValues(daily(precipitation = listOf(1.0, -0.5, Double.NaN, Double.NEGATIVE_INFINITY)), DailyChartMetric.Precipitation))
    }

    @Test fun returnsEmptyForMissingDataAndUsesUnits() {
        assertEquals(emptyList<Double?>(), dailyChartValues(null, DailyChartMetric.Precipitation))
        assertEquals("mm", dailyChartUnit(null, DailyChartMetric.Precipitation))
        assertEquals("inch", dailyChartUnit(DailyUnits(null, null, "inch"), DailyChartMetric.Precipitation))
        assertEquals("°F", dailyChartUnit(null, DailyChartMetric.MaximumTemperature, fahrenheit = true))
        assertEquals("°C", dailyChartUnit(null, DailyChartMetric.MinimumTemperature))
    }
}
