package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.data.weather.DailyWeather
import nl.misterverhoef.lekkerweertje.data.weather.DailyUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class DailyChartDataTest {
    private fun daily(
        maximum: List<Double?>? = listOf(10.0, 20.0),
        minimum: List<Double?>? = listOf(2.0, 8.0),
        precipitation: List<Double?>? = listOf(0.0, 4.25),
        probability: List<Int?>? = listOf(10, 85)
    ) = DailyWeather(null, null, maximum, minimum, probability, precipitation)

    @Test fun selectsDailyMaxMinAndPrecipitationValues() {
        assertEquals(listOf(10.0, 20.0), dailyChartValues(daily(), DailyChartMetric.MaximumTemperature))
        assertEquals(listOf(2.0, 8.0), dailyChartValues(daily(), DailyChartMetric.MinimumTemperature))
        assertEquals(listOf(0.0, 4.25), dailyChartValues(daily(), DailyChartMetric.Precipitation))
        assertEquals(listOf(10.0, 85.0), dailyChartValues(daily(), DailyChartMetric.PrecipitationProbability))
    }

    @Test fun convertsOnlyTemperatureValuesToFahrenheit() {
        assertEquals(listOf(35.6, 46.4), dailyChartValues(daily(), DailyChartMetric.MinimumTemperature, fahrenheit = true))
        assertEquals(listOf(50.0, 68.0), dailyChartValues(daily(), DailyChartMetric.MaximumTemperature, fahrenheit = true))
        assertEquals(listOf(0.0, 4.25), dailyChartValues(daily(), DailyChartMetric.Precipitation, fahrenheit = true))
        assertEquals(listOf(10.0, 85.0), dailyChartValues(daily(), DailyChartMetric.PrecipitationProbability, fahrenheit = true))
    }

    @Test fun filtersInvalidAndImplausibleValuesAndNegativePrecipitation() {
        assertEquals(listOf(null, null, null), dailyChartValues(daily(maximum = listOf(null, Double.NaN, Double.POSITIVE_INFINITY)), DailyChartMetric.MaximumTemperature))
        assertEquals(listOf(null, -100.0, 100.0, null), dailyChartValues(
            daily(maximum = listOf(101.0, -100.0, 100.0, -101.0), minimum = null), DailyChartMetric.MaximumTemperature
        ))
        assertEquals(listOf(1.0, null, null, null), dailyChartValues(daily(precipitation = listOf(1.0, -0.5, Double.NaN, Double.NEGATIVE_INFINITY)), DailyChartMetric.Precipitation))
        assertEquals(listOf(0.0, 100.0, null, null), dailyChartValues(daily(probability = listOf(0, 100, -1, 101)), DailyChartMetric.PrecipitationProbability))
    }

    @Test fun dailyPrecipitationNormalizesNegativeZeroForChartLabels() {
        val values = daily(precipitation = listOf(-0.0)).let { dailyChartValues(it, DailyChartMetric.Precipitation) }
        assertEquals(0L, java.lang.Double.doubleToRawLongBits(values.single()!!))
    }

    @Test fun returnsEmptyForMissingDataAndUsesUnits() {
        assertEquals(emptyList<Double?>(), dailyChartValues(null, DailyChartMetric.Precipitation))
        assertEquals("mm", dailyChartUnit(null, DailyChartMetric.Precipitation))
        assertEquals("inch", dailyChartUnit(DailyUnits(null, null, "inch"), DailyChartMetric.Precipitation))
        assertEquals("%", dailyChartUnit(null, DailyChartMetric.PrecipitationProbability))
        assertEquals("°F", dailyChartUnit(null, DailyChartMetric.MaximumTemperature, fahrenheit = true))
        assertEquals("°C", dailyChartUnit(null, DailyChartMetric.MinimumTemperature))
    }

    @Test fun mergesModelDatesChronologicallyAndIgnoresInvalidDates() {
        val first = daily().copy(time = listOf("2026-11-27", "2026-11-26", "bad"))
        val second = daily().copy(time = listOf("2026-11-28", "2026-11-26"))
        assertEquals(listOf("2026-11-26", "2026-11-27", "2026-11-28"), mergeDailyChartDates(listOf(first, second)))
    }

    @Test fun alignsValuesByDateAcrossDifferentOffsetsAndMissingDays() {
        val first = daily(maximum = listOf(10.0, 20.0, 30.0)).copy(time = listOf("2026-11-26", "2026-11-27", "2026-11-28"))
        val second = daily(maximum = listOf(99.0, 11.0)).copy(time = listOf("2026-11-27", "2026-11-26"))
        assertEquals(listOf(10.0, 20.0, 30.0), alignDailyChartValues(first, DailyChartMetric.MaximumTemperature, listOf("2026-11-26", "2026-11-27", "2026-11-28")))
        assertEquals(listOf(11.0, 99.0, null), alignDailyChartValues(second, DailyChartMetric.MaximumTemperature, listOf("2026-11-26", "2026-11-27", "2026-11-28")))
    }

    @Test fun duplicateDatesPreferFirstValidValueInsteadOfMissingOrInvalid() {
        val model = daily(maximum = listOf(null, 12.0, Double.NaN, 14.0), minimum = listOf(Double.NEGATIVE_INFINITY, 3.0, 1.0, 2.0))
            .copy(time = listOf("2026-11-26", "2026-11-26", "2026-11-27", "2026-11-27"))
        val dates = listOf("2026-11-26", "2026-11-27")
        assertEquals(listOf(12.0, 14.0), alignDailyChartValues(model, DailyChartMetric.MaximumTemperature, dates))
        assertEquals(listOf(3.0, 1.0), alignDailyChartValues(model, DailyChartMetric.MinimumTemperature, dates))
    }

    @Test fun filtersDailyTemperatureValuesWhenMaximumIsBelowMinimum() {
        val model = daily(
            maximum = listOf(10.0, 5.0, null, 100.0),
            minimum = listOf(2.0, 8.0, 3.0, -100.0)
        )
        assertEquals(listOf(10.0, null, null, 100.0), dailyChartValues(model, DailyChartMetric.MaximumTemperature))
        assertEquals(listOf(2.0, null, 3.0, -100.0), dailyChartValues(model, DailyChartMetric.MinimumTemperature))
        assertEquals(listOf(50.0, null, null, 212.0), dailyChartValues(model, DailyChartMetric.MaximumTemperature, fahrenheit = true))
    }

    @Test fun fahrenheitConversionOverflowIsFiltered() {
        val model = daily(maximum = listOf(Double.MAX_VALUE, -Double.MAX_VALUE))
        assertEquals(listOf(null, null), dailyChartValues(model, DailyChartMetric.MaximumTemperature, fahrenheit = true))
    }

    @Test fun dailyAccessibilityDescriptionIncludesSelectedValuesAndMissingModels() {
        assertEquals(
            "5-daagse maximale temperatuur. Geselecteerde dag: vrijdag 27 november. KNMI: 12,5°C; ICON: geen gegevens; ECMWF: 55,0°C. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription(
                "vrijdag 27 november",
                DailyChartMetric.MaximumTemperature,
                "°C",
                listOf("KNMI" to 12.5, "ICON" to null, "ECMWF" to 55.0),
                Locale.forLanguageTag("nl-NL")
            )
        )
    }

    @Test fun dailyAccessibilityFormatsProbabilityAsIntegerAndUsesLocaleForOtherMetrics() {
        assertEquals(
            "5-daagse maximale neerslagkans. Geselecteerde dag: zaterdag 28 november. Model: 80%. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("zaterdag 28 november", DailyChartMetric.PrecipitationProbability, "%", listOf("Model" to 80.4), Locale.US)
        )
        assertEquals(
            "5-daagse neerslag. Geselecteerde dag: maandag. Model: 4.3 inch. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("maandag", DailyChartMetric.Precipitation, " inch", listOf("Model" to 4.25), Locale.US)
        )
    }

    @Test fun dailyAccessibilityRejectsNonFiniteValues() {
        assertEquals(
            "5-daagse minimale temperatuur. Geselecteerde dag: zondag. Model: geen gegevens. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("zondag", DailyChartMetric.MinimumTemperature, "°C", listOf("Model" to Double.NaN), Locale.US)
        )
    }

    @Test fun dailyAccessibilityRejectsValuesOutsideMetricRanges() {
        assertEquals(
            "5-daagse maximale neerslagkans. Geselecteerde dag: maandag. Model: geen gegevens. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("maandag", DailyChartMetric.PrecipitationProbability, "%", listOf("Model" to 101.0), Locale.US)
        )
        assertEquals(
            "5-daagse neerslag. Geselecteerde dag: dinsdag. Model: geen gegevens. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("dinsdag", DailyChartMetric.Precipitation, " mm", listOf("Model" to -0.1), Locale.US)
        )
        assertEquals(
            "5-daagse maximale temperatuur. Geselecteerde dag: woensdag. Model: geen gegevens. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("woensdag", DailyChartMetric.MaximumTemperature, "°C", listOf("Model" to 101.0), Locale.US)
        )
        assertEquals(
            "5-daagse minimale temperatuur. Geselecteerde dag: donderdag. Model: geen gegevens. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("donderdag", DailyChartMetric.MinimumTemperature, "°F", listOf("Model" to -149.0), Locale.US)
        )
        assertEquals(
            "5-daagse maximale temperatuur. Geselecteerde dag: vrijdag. Model: 212.0°F. Gebruik vorige of volgende dag.",
            dailyChartAccessibilityDescription("vrijdag", DailyChartMetric.MaximumTemperature, "°F", listOf("Model" to 212.0), Locale.US)
        )
    }

    @Test fun dailyProbabilityAlignmentMatchesCalendarDates() {
        val model = daily(probability = listOf(40, 90)).copy(time = listOf("2026-11-27", "2026-11-26"))
        assertEquals(listOf(90.0, 40.0, null), alignDailyChartValues(model, DailyChartMetric.PrecipitationProbability, listOf("2026-11-26", "2026-11-27", "2026-11-28")))
    }

    @Test fun alignmentHandlesNullsInvalidDatesAndUnitConversion() {
        val model = daily(maximum = listOf(5.0, null, Double.NaN)).copy(time = listOf("2026-11-26", "invalid", "2026-11-28"))
        assertEquals(listOf(41.0, null, null), alignDailyChartValues(model, DailyChartMetric.MaximumTemperature, listOf("2026-11-26", "2026-11-27", "2026-11-28"), fahrenheit = true))
        assertEquals(listOf(null, null), alignDailyChartValues(null, DailyChartMetric.Precipitation, listOf("2026-11-26", "2026-11-27")))
    }
}
