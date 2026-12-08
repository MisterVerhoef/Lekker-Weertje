package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.data.weather.HourlyWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class HourlyChartDataTest {

    @Test fun nextHourlyWindowExcludesPastHoursStartsAtCurrentHourAndCapsLength() {
        val hourly = HourlyWeather(
            listOf("2026-11-26T08:00", "2026-11-26T10:00", "2026-11-26T09:00", "invalid", "2026-11-26T11:00", "2026-11-27T09:00"),
            null, null, null, null, null, null
        )
        assertEquals(
            listOf("2026-11-26T10:00", "2026-11-26T11:00", "2026-11-27T09:00"),
            mergeNextHourlyChartTimes(listOf(hourly), LocalDateTime.parse("2026-11-26T10:37"), limit = 3)
        )
        assertEquals(emptyList<String>(), mergeNextHourlyChartTimes(listOf(hourly), LocalDateTime.parse("2026-11-27T10:00")))
    }

    @Test fun nextHourlyWindowAcceptsCurrentHourAndLimitCannotBeNegative() {
        val hourly = HourlyWeather(listOf("2026-11-26T10:00", "2026-11-26T11:00"), null, null, null, null, null, null)
        assertEquals(listOf("2026-11-26T10:00"), mergeNextHourlyChartTimes(listOf(hourly), LocalDateTime.parse("2026-11-26T10:00"), 1))
        assertEquals(emptyList<String>(), mergeNextHourlyChartTimes(listOf(hourly), LocalDateTime.parse("2026-11-26T09:00"), -1))
    }

    @Test fun hourlyChartLabelIndicesRemainSafeForShortOrPartialForecasts() {
        assertEquals(emptyList<Int>(), hourlyChartLabelIndices(0))
        assertEquals(listOf(0), hourlyChartLabelIndices(1))
        assertEquals(listOf(0, 1), hourlyChartLabelIndices(2))
        assertEquals(listOf(0, 1, 2), hourlyChartLabelIndices(3))
        assertEquals(listOf(0, 6, 12, 17, 23), hourlyChartLabelIndices(24))
        assertEquals(listOf(0, 3), hourlyChartLabelIndices(4, 2))
        assertEquals(emptyList<Int>(), hourlyChartLabelIndices(24, 0))
    }

    @Test fun labelIndicesRoundToEvenPositionsWhenIntervalsDoNotDivideExactly() {
        assertEquals(listOf(0, 1, 3, 4), hourlyChartLabelIndices(5, 4))
        assertEquals(listOf(0, 2, 4, 6), hourlyChartLabelIndices(7, 4))
    }

    @Test fun hourlyTapFractionSelectsNearestPointAndClampsToPlotEdges() {
        assertEquals(0, hourlyChartIndexFromFraction(-0.2f, 5))
        assertEquals(0, hourlyChartIndexFromFraction(0f, 5))
        assertEquals(1, hourlyChartIndexFromFraction(0.125f, 5))
        assertEquals(2, hourlyChartIndexFromFraction(0.375f, 5))
        assertEquals(3, hourlyChartIndexFromFraction(0.625f, 5))
        assertEquals(4, hourlyChartIndexFromFraction(0.875f, 5))
        assertEquals(4, hourlyChartIndexFromFraction(1.2f, 5))
        assertEquals(0, hourlyChartIndexFromFraction(Float.NaN, 5))
        assertEquals(0, hourlyChartIndexFromFraction(0.5f, 0))
        assertEquals(0, hourlyChartIndexFromFraction(0.5f, 1))
    }

    @Test fun forecastLocalNowUsesFallbackForInvalidOrMissingTimezoneAndTrimsValidZones() {
        val fallback = LocalDateTime.parse("2026-11-26T12:00")
        assertEquals(fallback, forecastLocalNow("not/a_timezone", fallback))
        assertEquals(fallback, forecastLocalNow(null, fallback))

        val zone = ZoneId.of("Europe/Amsterdam")
        val before = LocalDateTime.now(zone)
        val result = forecastLocalNow(" Europe/Amsterdam ")
        val after = LocalDateTime.now(zone)
        assertTrue(!result.isBefore(before) && !result.isAfter(after))
    }

    @Test fun mergesTimesChronologicallyAndIgnoresInvalidEntries() {
        val a = HourlyWeather(listOf("2026-11-26T12:00", "bad", "2026-11-26T10:00"), listOf(12.0, 99.0, 10.0), null, null, null, null, null)
        val b = HourlyWeather(listOf("2026-11-26T11:00", "2026-11-26T10:00"), listOf(11.0, 8.0), null, null, null, null, null)
        assertEquals(listOf("2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00"), mergeHourlyChartTimes(listOf(a, b)))
    }

    @Test fun alignsHourlyValuesByTimestampAndPreservesMissingHours() {
        val hourly = HourlyWeather(listOf("2026-11-26T11:00", "2026-11-26T09:00"), listOf(11.0, 9.0), null, null, null, null, null)
        assertEquals(listOf(9.0, null, 11.0), alignHourlyTemperatureValues(hourly, listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00")))
    }

    @Test fun filtersInvalidAndImplausibleHourlyTemperaturesAndConvertsToFahrenheit() {
        val hourly = HourlyWeather(
            listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00", "invalid"),
            listOf(0.0, Double.NaN, 101.0, 4.0), null, null, null, null, null
        )
        val targets = listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00")
        assertEquals(listOf(32.0, null, null, null), alignHourlyTemperatureValues(hourly, targets, fahrenheit = true))
        assertEquals(listOf(-100.0, 100.0), alignHourlyTemperatureValues(
            HourlyWeather(listOf("2026-11-26T09:00", "2026-11-26T10:00"), listOf(-100.0, 100.0), null, null, null, null, null),
            targets.take(2)
        ))
        assertEquals(listOf(null, null), alignHourlyTemperatureValues(null, targets.take(2)))
    }


    @Test fun selectedHourlyPrecipitationAccessibilitySummaryIncludesValidValuesAndMissingData() {
        assertEquals(
            "Uurlijkse neerslagkans. Geselecteerd: 14:00. KNMI: 42%; ICON: geen gegevens; ECMWF: 100%. Tik om een uur te kiezen.",
            hourlyPrecipitationAccessibilityDescription("14:00", listOf("KNMI" to 42.0, "ICON" to null, "ECMWF" to 100.0))
        )
    }

    @Test fun accessibilitySummaryRejectsOutOfRangeAndNonFiniteProbabilities() {
        assertEquals(
            "Uurlijkse neerslagkans. Geselecteerd: 09:00. A: geen gegevens; B: geen gegevens. Tik om een uur te kiezen.",
            hourlyPrecipitationAccessibilityDescription("09:00", listOf("A" to -1.0, "B" to Double.NaN))
        )
    }

    @Test fun alignsPrecipitationProbabilityByTimeAndKeepsMissingHours() {
        val hourly = HourlyWeather(
            listOf("2026-11-26T11:00", "2026-11-26T09:00", "2026-11-26T10:00"),
            null, listOf(65, 20, null), null, null, null, null
        )
        assertEquals(listOf(20.0, null, 65.0), alignHourlyPrecipitationProbability(hourly, listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00")))
    }

    @Test fun ignoresInvalidPrecipitationProbabilityValuesAndTimes() {
        val hourly = HourlyWeather(
            listOf("2026-11-26T09:00", "2026-11-26T10:00", "invalid", "2026-11-26T11:00"),
            null, listOf(-1, 101, 80, 0), null, null, null, null
        )
        assertEquals(listOf(null, null, 0.0), alignHourlyPrecipitationProbability(hourly, listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00")))
        assertEquals(listOf(null, null), alignHourlyPrecipitationProbability(null, listOf("2026-11-26T09:00", "2026-11-26T10:00")))
    }

    @Test fun duplicateHourlyTimestampsPreferFirstValidValue() {
        val hourly = HourlyWeather(
            listOf("2026-11-26T10:00", "2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T11:00"),
            listOf(null, 12.0, Double.NaN, 14.0),
            listOf(null, 60, 101, 70),
            null, null, null, null
        )
        val targets = listOf("2026-11-26T10:00", "2026-11-26T11:00")
        assertEquals(listOf(12.0, 14.0), alignHourlyTemperatureValues(hourly, targets))
        assertEquals(listOf(60.0, 70.0), alignHourlyPrecipitationProbability(hourly, targets))
    }

    @Test fun calculatesSpreadForRequestedHourAndIgnoresMissingOrNonFiniteValues() {
        val spread = calculateHourlyModelSpread(listOf(listOf(10.0, 11.0), listOf(14.0, 12.0), listOf(null, 13.0), listOf(Double.NaN)), 0)
        assertEquals(2, spread?.modelCount)
        assertEquals(10.0, spread?.minimum ?: Double.NaN, 0.0)
        assertEquals(14.0, spread?.maximum ?: Double.NaN, 0.0)
        assertEquals(12.0, spread?.average ?: Double.NaN, 0.0)
        assertNull(calculateHourlyModelSpread(listOf(listOf(null)), 0))
    }

    @Test fun temperatureAccessibilitySummaryIncludesSelectedReadingsAndMissingData() {
        assertEquals(
            "Uurlijkse temperatuur. Geselecteerd: 16:00. KNMI: 12,5°C; ICON: geen gegevens; ECMWF: 55,0°C. Gebruik vorige of volgende uur.",
            hourlyTemperatureAccessibilityDescription("16:00", "°C", listOf("KNMI" to 12.5, "ICON" to null, "ECMWF" to 55.0), Locale.forLanguageTag("nl-NL"))
        )
    }

    @Test fun temperatureAccessibilityUsesLocaleSpecificDecimalSeparators() {
        assertEquals(
            "Uurlijkse temperatuur. Geselecteerd: 16:00. Model: 12.5°C. Gebruik vorige of volgende uur.",
            hourlyTemperatureAccessibilityDescription("16:00", "°C", listOf("Model" to 12.5), Locale.US)
        )
    }

    @Test fun temperatureAccessibilitySummaryRejectsNonFiniteValues() {
        assertEquals(
            "Uurlijkse temperatuur. Geselecteerd: 08:00. Model: geen gegevens. Gebruik vorige of volgende uur.",
            hourlyTemperatureAccessibilityDescription("08:00", "°F", listOf("Model" to Double.NaN), Locale.forLanguageTag("nl-NL"))
        )
    }

    @Test fun windAccessibilitySummaryIncludesSelectedModelReadingsAndMissingData() {
        assertEquals(
            "Uurlijkse wind. Geselecteerd: 15:00. KNMI: 12 km/u · ZW; ICON: geen gegevens. Gebruik vorige of volgende uur.",
            hourlyWindAccessibilityDescription("15:00", listOf("KNMI" to "12 km/u · ZW", "ICON" to null))
        )
    }

    @Test fun windAccessibilitySummaryTreatsBlankReadingsAsMissing() {
        assertEquals(
            "Uurlijkse wind. Geselecteerd: 10:00. Model: geen gegevens; Model2: geen gegevens. Gebruik vorige of volgende uur.",
            hourlyWindAccessibilityDescription("10:00", listOf("Model" to "", "Model2" to "   "))
        )
    }

    @Test fun windAccessibilitySummaryTreatsDashAndTextPlaceholdersAsMissing() {
        assertEquals(
            "Uurlijkse wind. Geselecteerd: 10:00. Em-dash: geen gegevens; En-dash: geen gegevens; Hyphen: geen gegevens; N/A: geen gegevens; Model: 12 km/u. Gebruik vorige of volgende uur.",
            hourlyWindAccessibilityDescription("10:00", listOf(
                "Em-dash" to "—",
                "En-dash" to " – ",
                "Hyphen" to "-",
                "N/A" to " n/a ",
                "Model" to " 12 km/u "
            ))
        )
    }

    @Test fun alignsWindByTimestampAndRejectsInvalidReadings() {
        val hourly = HourlyWeather(
            listOf("2026-11-26T09:00", "invalid", "2026-11-26T10:00", "2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00"),
            null, null, null, null,
            listOf(5.0, 99.0, -1.0, 7.0, Double.NaN, Double.POSITIVE_INFINITY),
            listOf(360, 100, 361, 90, -1, null)
        )
        val targets = listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00", "2026-11-26T13:00")
        assertEquals(listOf(5.0, 7.0, null, null, null), alignHourlyWindSpeed(hourly, targets))
        assertEquals(listOf(0, 90, null, null, null), alignHourlyWindDirection(hourly, targets))
    }

    @Test fun hourlyWindAlignmentEnforcesPlausibleSpeedRangeAndKeepsBoundary() {
        val hourly = HourlyWeather(
            listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00"),
            null, null, null, null,
            listOf(0.0, 500.0, 500.01, -1.0), null
        )
        val targets = listOf("2026-11-26T09:00", "2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00")
        assertEquals(listOf(0.0, 500.0, null, null), alignHourlyWindSpeed(hourly, targets))
    }

    @Test fun windAlignmentReturnsMissingValuesForNullForecast() {
        val targets = listOf("2026-11-26T09:00", "2026-11-26T10:00")
        assertEquals(listOf(null, null), alignHourlyWindSpeed(null, targets))
        assertEquals(listOf(null, null), alignHourlyWindDirection(null, targets))
    }
    @Test fun hourlyTemperatureAccessibilityRejectsImplausibleCelsiusValues() {
        assertEquals(
            "Uurlijkse temperatuur. Geselecteerd: 09:00. Minimum: -100.0°C; Maximum: 100.0°C; Too cold: geen gegevens; Too hot: geen gegevens. Gebruik vorige of volgende uur.",
            hourlyTemperatureAccessibilityDescription("09:00", "°C", listOf(
                "Minimum" to -100.0,
                "Maximum" to 100.0,
                "Too cold" to -100.01,
                "Too hot" to 100.01
            ), Locale.US)
        )
    }

    @Test fun hourlyTemperatureAccessibilityUsesFahrenheitBoundsAndNormalizesNegativeZero() {
        assertEquals(
            "Uurlijkse temperatuur. Geselecteerd: 10:00. Minimum: -148.0°F; Maximum: 212.0°F; Too cold: geen gegevens; Too hot: geen gegevens; Zero: 0.0°F. Gebruik vorige of volgende uur.",
            hourlyTemperatureAccessibilityDescription("10:00", "°F", listOf(
                "Minimum" to -148.0,
                "Maximum" to 212.0,
                "Too cold" to -148.01,
                "Too hot" to 212.01,
                "Zero" to -0.0
            ), Locale.US)
        )
    }

    @Test fun upcomingHomeForecastStartsAtNextLocalHourAndUsesIndicesForAlignedValues() {
        val times = listOf("2026-11-26T00:00", "2026-11-26T12:00", "2026-11-26T13:00", "2026-11-26T14:00", "2026-11-26T15:00")
        val now = java.time.Instant.parse("2026-11-26T11:38:00Z") // 12:38 in Amsterdam
        assertEquals(listOf(2, 3, 4), nextHourlyIndices(times, "Europe/Amsterdam", now, 8))
    }

    @Test fun upcomingHomeForecastIncludesCurrentHourOnlyAtItsExactBoundaryAndHonorsLimit() {
        val times = listOf("2026-11-26T12:00", "2026-11-26T13:00", "2026-11-26T14:00", "2026-11-26T15:00")
        val exactHour = java.time.Instant.parse("2026-11-26T11:00:00Z") // 12:00 Amsterdam
        assertEquals(listOf(0, 1), nextHourlyIndices(times, "Europe/Amsterdam", exactHour, 2))
        assertEquals(emptyList<Int>(), nextHourlyIndices(times, "Europe/Amsterdam", exactHour, 0))
    }


    @Test fun upcomingHomeForecastSkipsMalformedAndPastEntriesWithoutChangingSourceIndexes() {
        val now = java.time.Instant.parse("2026-11-26T11:38:00Z")
        val times = listOf("2026-11-26T11:00", "bad-time", "2026-11-26T14:00", "2026-11-26T12:00", "2026-11-26T13:00")
        assertEquals(listOf(2, 3, 4), nextHourlyIndices(times, "Europe/Amsterdam", now, 8))
    }

    @Test fun upcomingHomeForecastReturnsEmptyWhenAllEntriesArePastOrMalformed() {
        val now = java.time.Instant.parse("2026-11-26T11:38:00Z")
        assertEquals(emptyList<Int>(), nextHourlyIndices(listOf("bad", "2026-11-26T10:00", "2026-11-26T12:00"), "Europe/Amsterdam", now))
    }

    @Test fun upcomingHomeForecastFallsBackSafelyForInvalidTimezone() {
        val now = java.time.Instant.parse("2026-11-26T11:38:00Z")
        val localNow = java.time.LocalDateTime.ofInstant(now, ZoneId.systemDefault())
        val first = localNow.truncatedTo(java.time.temporal.ChronoUnit.HOURS).plusHours(1)
        val times = listOf(first.minusHours(1).toString(), first.toString(), first.plusHours(1).toString())
        assertEquals(listOf(1, 2), nextHourlyIndices(times, "invalid/zone", now, 8))
    }

    @Test fun upcomingHomeForecastUsesActualZoneRulesAcrossDstSpringTransition() {
        val zone = ZoneId.of("Europe/Amsterdam")
        val now = java.time.Instant.parse("2026-03-29T00:38:00Z") // 01:38 CET; next local hour is 03:00 CEST
        val times = listOf("2026-03-29T01:00", "2026-03-29T03:00", "2026-03-29T04:00")
        assertEquals(listOf(1, 2), nextHourlyIndices(times, zone.id, now, 8))
    }

}
