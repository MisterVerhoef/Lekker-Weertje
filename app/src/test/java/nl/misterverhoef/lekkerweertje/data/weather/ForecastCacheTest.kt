package nl.misterverhoef.lekkerweertje.data.weather

import com.google.gson.Gson
import nl.misterverhoef.lekkerweertje.MAX_PLAUSIBLE_WIND_SPEED_KMH
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastCacheTest {
    @Test
    fun cacheTimestampRejectsValuesTooFarInTheFuture() {
        val now = 1_000_000L
        assertTrue(isValidCacheTimestamp(now, now))
        assertTrue(isValidCacheTimestamp(now + CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS, now))
        assertFalse(isValidCacheTimestamp(now + CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS + 1L, now))
        assertFalse(isValidCacheTimestamp(0L, now))
        assertFalse(isValidCacheTimestamp(-1L, now))
    }

    @Test
    fun cacheTimestampValidationDoesNotOverflowNearLongMax() {
        assertTrue(isValidCacheTimestamp(Long.MAX_VALUE, Long.MAX_VALUE))
        assertTrue(isValidCacheTimestamp(Long.MAX_VALUE, Long.MAX_VALUE - CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS))
        assertTrue(isValidCacheTimestamp(Long.MAX_VALUE - 1L, Long.MAX_VALUE))
        assertFalse(isValidCacheTimestamp(1L, Long.MIN_VALUE))
        assertFalse(isValidCacheTimestamp(Long.MAX_VALUE, Long.MIN_VALUE))
    }

    @Test
    fun cachedForecastWithFutureTimestampBeyondToleranceIsRejected() {
        val now = 2_000_000L
        val futureTimestamp = now + CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS + 1L
        val json = Gson().toJson(CachedForecast(
            ForecastResponse(
                current = CurrentWeather("2026-11-25T16:00", 12.4, 11.1, 0.2, 3, 14.0, 210),
                hourly = null,
                daily = null,
                currentUnits = null,
                hourlyUnits = null,
                dailyUnits = null,
                timezone = "Europe/Amsterdam"
            ),
            futureTimestamp
        ))
        assertNull(parseCachedForecast(json, nowMillis = now))
    }

    @Test
    fun cachedForecastAtFutureToleranceBoundaryIsAccepted() {
        val now = 2_000_000L
        val timestamp = now + CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS
        val forecast = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", 12.4, 11.1, 0.2, 3, 14.0, 210),
            hourly = null,
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )
        val json = Gson().toJson(CachedForecast(forecast, timestamp))
        assertEquals(timestamp, parseCachedForecast(json, nowMillis = now)?.savedAtMillis)
    }

    @Test
    fun cachedForecastJsonRoundTripsForecastAndTimestamp() {
        val response = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", 12.4, 11.1, 0.2, 3, 14.0, 210),
            hourly = null,
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )
        val original = CachedForecast(response, 1_795_620_000_000L)
        val restored = parseCachedForecast(Gson().toJson(original))

        assertEquals(original.savedAtMillis, restored?.savedAtMillis)
        assertEquals(original.forecast.current?.time, restored?.forecast?.current?.time)
        assertEquals(12.4, restored?.forecast?.current?.temperature ?: 0.0, 0.001)
        assertEquals("Europe/Amsterdam", restored?.forecast?.timezone)
    }

    @Test
    fun cacheAcceptsValidHumidityAsTheOnlyCurrentObservation() {
        val forecast = ForecastResponse(
            current = CurrentWeather(
                time = null,
                temperature = null,
                apparentTemperature = null,
                precipitation = null,
                weatherCode = null,
                windSpeed = null,
                windDirection = null,
                relativeHumidity = 47
            ),
            hourly = null,
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )

        assertTrue(hasUsableForecastData(forecast))
        val json = Gson().toJson(CachedForecast(forecast, 123L))
        assertEquals(47, parseCachedForecast(json, nowMillis = 123L)?.forecast?.current?.relativeHumidity)
    }

    @Test
    fun cacheRejectsOutOfRangeHumidityAsTheOnlyCurrentObservation() {
        val forecast = ForecastResponse(
            current = CurrentWeather(
                time = null,
                temperature = null,
                apparentTemperature = null,
                precipitation = null,
                weatherCode = null,
                windSpeed = null,
                windDirection = null,
                relativeHumidity = 101
            ),
            hourly = null,
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheTimestampMustBeAnIntegerJsonNumber() {
        val usableForecast = """{"current":{"time":"2026-11-25T16:00","temperature_2m":12.4}}"""
        assertNull(parseCachedForecast("""{"forecast":$usableForecast,"savedAtMillis":"123"}""", nowMillis = 1_000L))
        assertNull(parseCachedForecast("""{"forecast":$usableForecast,"savedAtMillis":123.5}""", nowMillis = 1_000L))
        assertNull(parseCachedForecast("""{"forecast":$usableForecast,"savedAtMillis":1e3}""", nowMillis = 1_000L))
        assertEquals(123L, parseCachedForecast("""{"forecast":$usableForecast,"savedAtMillis":123}""", nowMillis = 1_000L)?.savedAtMillis)
    }

    @Test
    fun malformedIncompleteAndEmptyForecastCacheJsonIsRejected() {
        assertNull(parseCachedForecast("not json"))
        assertNull(parseCachedForecast("{}"))
        assertNull(parseCachedForecast("""{"forecast":null,"savedAtMillis":123}"""))
        assertNull(parseCachedForecast("""{"forecast":{},"savedAtMillis":123}"""))
        assertNull(parseCachedForecast("""{"forecast":{"current":{},"hourly":{"time":[]},"daily":{"time":[]}},"savedAtMillis":123}"""))
        assertNull(parseCachedForecast("""{"forecast":{},"savedAtMillis":0}"""))
        assertNull(parseCachedForecast("""{"forecast":{},"savedAtMillis":"invalid"}"""))
    }


    @Test
    fun cacheRejectsInvalidCurrentObservationValuesWhenTheyAreTheOnlyData() {
        val invalid = ForecastResponse(
            current = CurrentWeather(
                time = "not-a-timestamp",
                temperature = Double.NaN,
                apparentTemperature = Double.POSITIVE_INFINITY,
                precipitation = -0.1,
                weatherCode = 100,
                windSpeed = -1.0,
                windDirection = 361,
                relativeHumidity = 101
            ),
            hourly = null,
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )

        assertFalse(hasUsableForecastData(invalid))
        assertNull(parseCachedForecast(GsonBuilder().serializeSpecialFloatingPointValues().create().toJson(CachedForecast(invalid, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheRejectsCurrentObservationWithMalformedTimestampEvenWhenMeasurementsAreValid() {
        val forecast = ForecastResponse(
            current = CurrentWeather(
                time = "not-a-timestamp",
                temperature = 12.4,
                apparentTemperature = null,
                precipitation = null,
                weatherCode = null,
                windSpeed = null,
                windDirection = null,
                relativeHumidity = null
            ),
            hourly = null,
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
        assertTrue(runCatching { requireUsableForecastData(forecast) }.isFailure)
    }

    @Test
    fun cacheAcceptsFiniteTemperatureAndNonNegativePrecipitationOrWindIndividually() {
        val observations = listOf(
            CurrentWeather(null, 12.5, null, null, null, null, null),
            CurrentWeather(null, null, -2.0, null, null, null, null),
            CurrentWeather(null, null, null, 0.0, null, null, null),
            CurrentWeather(null, null, null, null, 99, null, null),
            CurrentWeather(null, null, null, null, null, 0.0, null),
            CurrentWeather(null, null, null, null, null, MAX_PLAUSIBLE_WIND_SPEED_KMH, null),
            CurrentWeather(null, null, null, null, null, null, 360),
        )
        observations.forEach { observation ->
            val forecast = ForecastResponse(observation, null, null, null, null, null, null)
            assertTrue(hasUsableForecastData(forecast))
        }
    }

    @Test
    fun cacheRejectsImplausibleWindSpeedsWhenTheyAreTheOnlyData() {
        val invalidCurrent = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", null, null, null, null, MAX_PLAUSIBLE_WIND_SPEED_KMH + 0.01, null),
            hourly = null, daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )
        val invalidHourly = ForecastResponse(
            current = null,
            hourly = HourlyWeather(listOf("2026-11-25T16:00"), null, null, null, null, listOf(MAX_PLAUSIBLE_WIND_SPEED_KMH + 0.01), null),
            daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )
        val validCurrentBoundary = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", null, null, null, null, MAX_PLAUSIBLE_WIND_SPEED_KMH, null),
            hourly = null, daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )

        listOf(invalidCurrent, invalidHourly).forEach { forecast ->
            assertFalse(hasUsableForecastData(forecast))
            assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
        }
        assertTrue(hasUsableForecastData(validCurrentBoundary))
    }

    @Test
    fun cacheRejectsUnknownWmoCodesWhenTheyAreTheOnlyMeasurement() {
        val invalidCurrent = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", null, null, null, 4, null, null),
            hourly = null, daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )
        val invalidHourly = ForecastResponse(
            current = null,
            hourly = HourlyWeather(listOf("2026-11-25T16:00"), null, null, null, listOf(4), null, null),
            daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )
        val invalidDaily = ForecastResponse(
            current = null, hourly = null,
            daily = DailyWeather(listOf("2026-11-25"), listOf(4), null, null, null, null),
            currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )
        val validBoundary = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", null, null, null, 99, null, null),
            hourly = null, daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )

        listOf(invalidCurrent, invalidHourly, invalidDaily).forEach { forecast ->
            assertFalse(hasUsableForecastData(forecast))
            assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
        }
        assertTrue(hasUsableForecastData(validBoundary))
    }

    @Test
    fun cacheAcceptsForecastWithHourlyOrDailyMeasurementsAndValidTimeData() {
        val hourlyForecast = ForecastResponse(
            current = null,
            hourly = HourlyWeather(listOf("2026-11-25T16:00"), listOf(12.5), null, null, null, null, null),
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )
        assertTrue(hasUsableForecastData(hourlyForecast))
        assertNotEquals(null, parseCachedForecast(Gson().toJson(CachedForecast(hourlyForecast, 123L))))

        val dailyForecast = hourlyForecast.copy(
            hourly = null,
            daily = DailyWeather(listOf("2026-11-25"), null, listOf(15.0), null, null, null)
        )
        assertTrue(hasUsableForecastData(dailyForecast))
    }

    @Test
    fun cacheRejectsTemperaturesOutsidePlausibleWeatherRangeWhenTheyAreTheOnlyData() {
        val invalidCurrent = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", 101.0, null, null, null, null, null),
            hourly = null, daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )
        val invalidHourly = ForecastResponse(
            current = null,
            hourly = HourlyWeather(listOf("2026-11-25T16:00"), listOf(-101.0), null, null, null, null, null),
            daily = null, currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )
        val invalidDaily = ForecastResponse(
            current = null, hourly = null,
            daily = DailyWeather(listOf("2026-11-25"), null, listOf(101.0), null, null, null),
            currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )

        listOf(invalidCurrent, invalidHourly, invalidDaily).forEach { forecast ->
            assertFalse(hasUsableForecastData(forecast))
            assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
        }
    }

    @Test
    fun cacheRejectsDailyTemperatureRangeWhenMinimumExceedsMaximumAndTheyAreOnlyData() {
        val forecast = ForecastResponse(
            current = null,
            hourly = null,
            daily = DailyWeather(
                time = listOf("2026-11-25"),
                weatherCode = null,
                maxTemperature = listOf(5.0),
                minTemperature = listOf(8.0),
                precipitationProbabilityMax = null,
                precipitationSum = null
            ),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
        assertTrue(runCatching { requireUsableForecastData(forecast) }.isFailure)
    }

    @Test
    fun cacheRejectsForecastsWithTimestampsButNoMeasurements() {
        val forecast = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", null, null, null, null, null, null),
            hourly = HourlyWeather(listOf("2026-11-25T16:00"), null, null, null, null, null, null),
            daily = DailyWeather(listOf("2026-11-25"), null, null, null, null, null),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
        assertTrue(runCatching { requireUsableForecastData(forecast) }.isFailure)
    }

    @Test
    fun cacheRejectsMeasurementsWithMalformedTimeValues() {
        val forecast = ForecastResponse(
            current = null,
            hourly = HourlyWeather(listOf("invalid timestamp"), listOf(12.5), null, null, null, null, null),
            daily = DailyWeather(listOf("2026-99-99"), null, listOf(15.0), null, null, null),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheKeySeparatesLocationsAndModelRunsAtFiveDecimalPrecision() {
        val main = forecastCacheKey(52.0907, 5.1214, null)
        val sameRoundedLocation = forecastCacheKey(52.090704, 5.121404, null)
        val nearbyLocation = forecastCacheKey(52.09076, 5.12146, null)
        val icon = forecastCacheKey(52.0907, 5.1214, "icon_eu")
        val brussels = forecastCacheKey(50.8503, 4.3517, null)

        assertEquals(main, sameRoundedLocation)
        assertNotEquals(main, nearbyLocation)
        assertNotEquals(main, icon)
        assertNotEquals(main, brussels)
    }

    @Test
    fun cacheKeyTreatsMissingAndBlankModelNamesAsDefaultAndTrimsModelNames() {
        val defaultModel = forecastCacheKey(52.0907, 5.1214, null)
        assertEquals(defaultModel, forecastCacheKey(52.0907, 5.1214, ""))
        assertEquals(defaultModel, forecastCacheKey(52.0907, 5.1214, "   "))
        assertEquals(
            forecastCacheKey(52.0907, 5.1214, "icon_eu"),
            forecastCacheKey(52.0907, 5.1214, " icon_eu ")
        )
    }

    @Test
    fun cacheKeysNormalizeNegativeZeroAndCoordinatesRoundedToZero() {
        val zero = forecastCacheKey(0.0, 0.0, null)
        val negativeZero = forecastCacheKey(-0.0, -0.0, null)
        val roundedNegativeZero = forecastCacheKey(-0.000004, -0.000004, null)

        assertEquals(zero, negativeZero)
        assertEquals(zero, roundedNegativeZero)
        assertEquals("forecast_0.00000_0.00000_best", roundedNegativeZero)
    }


    @Test
    fun cacheKeyUsesUsDecimalFormattingRegardlessOfDeviceLocale() {
        val originalLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertEquals(
                "forecast_52.09070_5.12140_best",
                forecastCacheKey(52.0907, 5.1214, null)
            )
        } finally {
            java.util.Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun cacheKeyRoundsCoordinatesIntoStableFiveDecimalBuckets() {
        assertEquals(
            forecastCacheKey(12.345671, -7.654321, null),
            forecastCacheKey(12.345674, -7.654324, null)
        )
        assertNotEquals(
            forecastCacheKey(12.345674, -7.654324, null),
            forecastCacheKey(12.345676, -7.654326, null)
        )
    }

    @Test
    fun cacheKeyKeepsDistinctNamedModelsSeparateAfterTrimming() {
        assertNotEquals(
            forecastCacheKey(52.0907, 5.1214, "icon_eu"),
            forecastCacheKey(52.0907, 5.1214, "ncep_gfs_global")
        )
        assertEquals(
            forecastCacheKey(52.0907, 5.1214, "ncep_gfs_global"),
            forecastCacheKey(52.0907, 5.1214, " ncep_gfs_global ")
        )
    }

    @Test
    fun cacheReadDecodingRejectsUnexpectedPreferenceTypesAndAcceptsValidJson() {
        assertNull(parseCachedForecastPreference(42, nowMillis = 300L))
        assertNull(parseCachedForecastPreference(true, nowMillis = 300L))
        assertNull(parseCachedForecastPreference(null, nowMillis = 300L))
        assertEquals(200L, parseCachedForecastPreference(cacheEntry(200L), nowMillis = 300L)?.savedAtMillis)
    }

    @Test
    fun cacheEvictionKeepsNewestValidEntriesAndRemovesMalformedOrFutureEntries() {
        val now = 500L
        val entries = mapOf(
            "forecast_old" to cacheEntry(100L),
            "forecast_middle" to cacheEntry(200L),
            "forecast_recent" to cacheEntry(300L),
            "forecast_newest" to cacheEntry(400L),
            "forecast_malformed" to "not json",
            "forecast_future" to cacheEntry(now + CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS + 1L)
        )

        assertEquals(
            setOf("forecast_old", "forecast_middle", "forecast_malformed", "forecast_future"),
            forecastCacheKeysToEvict(entries, maxEntries = 2, nowMillis = now)
        )
    }

    @Test
    fun cacheEvictionRemovesEntriesWithUnexpectedPreferenceTypes() {
        val entries: Map<String, Any?> = mapOf(
            "forecast_valid" to cacheEntry(200L),
            "forecast_wrong_type" to 42,
            "forecast_null" to null
        )

        assertEquals(
            setOf("forecast_wrong_type", "forecast_null"),
            forecastCacheKeysToEvict(entries, maxEntries = 1, nowMillis = 300L)
        )
    }

    @Test
    fun cacheEvictionWithZeroCapacityRemovesAllEntries() {
        val entries = mapOf("forecast_a" to cacheEntry(100L), "forecast_b" to cacheEntry(200L))
        assertEquals(setOf("forecast_a", "forecast_b"), forecastCacheKeysToEvict(entries, maxEntries = 0, nowMillis = 300L))
    }


    @Test
    fun cacheEvictionBreaksEqualTimestampTiesDeterministicallyByKey() {
        val entries = mapOf(
            "forecast_zeta" to cacheEntry(200L),
            "forecast_alpha" to cacheEntry(200L),
            "forecast_beta" to cacheEntry(200L)
        )

        assertEquals(setOf("forecast_beta", "forecast_zeta"),
            forecastCacheKeysToEvict(entries, maxEntries = 1, nowMillis = 300L))
    }

    @Test
    fun cacheEvictionTieBreakIsIndependentOfMapInsertionOrder() {
        val firstOrder = linkedMapOf(
            "forecast_zeta" to cacheEntry(200L),
            "forecast_alpha" to cacheEntry(200L),
            "forecast_beta" to cacheEntry(200L)
        )
        val reverseOrder = linkedMapOf(
            "forecast_beta" to cacheEntry(200L),
            "forecast_alpha" to cacheEntry(200L),
            "forecast_zeta" to cacheEntry(200L)
        )

        val expectedEvictions = setOf("forecast_beta", "forecast_zeta")
        assertEquals(expectedEvictions, forecastCacheKeysToEvict(firstOrder, maxEntries = 1, nowMillis = 300L))
        assertEquals(expectedEvictions, forecastCacheKeysToEvict(reverseOrder, maxEntries = 1, nowMillis = 300L))
    }

    @Test
    fun cacheEvictionTreatsNegativeCapacityAsZero() {
        val entries = mapOf(
            "forecast_valid_a" to cacheEntry(100L),
            "forecast_valid_b" to cacheEntry(200L)
        )

        assertEquals(
            entries.keys,
            forecastCacheKeysToEvict(entries, maxEntries = -1, nowMillis = 300L)
        )
    }

    @Test
    fun cacheAcceptsHourlyPrecipitationProbabilityAtBothValidBoundaries() {
        val forecast = ForecastResponse(
            current = null,
            hourly = HourlyWeather(
                time = listOf("2026-11-25T16:00", "2026-11-25T17:00"),
                temperature = null,
                precipitation = null,
                precipitationProbability = listOf(0, 100),
                weatherCode = null,
                windSpeed = null,
                windDirection = null
            ),
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )

        assertTrue(hasUsableForecastData(forecast))
    }

    @Test
    fun cacheRejectsHourlyPrecipitationProbabilityOutsideZeroToHundred() {
        listOf(-1, 101).forEach { probability ->
            val forecast = ForecastResponse(
                current = null,
                hourly = HourlyWeather(
                    time = listOf("2026-11-25T16:00"),
                    temperature = null,
                    precipitation = null,
                    precipitationProbability = listOf(probability),
                    weatherCode = null,
                    windSpeed = null,
                    windDirection = null
                ),
                daily = null,
                currentUnits = null,
                hourlyUnits = null,
                dailyUnits = null,
                timezone = null
            )
            assertFalse("probability=$probability", hasUsableForecastData(forecast))
        }
    }

    @Test
    fun cacheAcceptsDailyPrecipitationProbabilityAndZeroAccumulationAsUsableData() {
        val probabilityOnly = ForecastResponse(
            current = null,
            hourly = null,
            daily = DailyWeather(
                time = listOf("2026-11-25"),
                weatherCode = null,
                maxTemperature = null,
                minTemperature = null,
                precipitationProbabilityMax = listOf(100),
                precipitationSum = null
            ),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )
        val zeroAccumulation = probabilityOnly.copy(
            daily = probabilityOnly.daily?.copy(
                precipitationProbabilityMax = null,
                precipitationSum = listOf(0.0)
            )
        )

        assertTrue(hasUsableForecastData(probabilityOnly))
        assertTrue(hasUsableForecastData(zeroAccumulation))
    }

    @Test
    fun forecastCoordinateValidationRejectsNonFiniteLatitude() {
        assertFalse(isValidForecastCoordinates(Double.NaN, 0.0))
        assertFalse(isValidForecastCoordinates(Double.POSITIVE_INFINITY, 0.0))
        assertFalse(isValidForecastCoordinates(Double.NEGATIVE_INFINITY, 0.0))
    }

    @Test
    fun forecastCoordinateValidationRejectsNonFiniteLongitude() {
        assertFalse(isValidForecastCoordinates(0.0, Double.NaN))
        assertFalse(isValidForecastCoordinates(0.0, Double.POSITIVE_INFINITY))
        assertFalse(isValidForecastCoordinates(0.0, Double.NEGATIVE_INFINITY))
    }

    @Test
    fun forecastCoordinateValidationAcceptsEquatorAndPrimeMeridian() {
        assertTrue(isValidForecastCoordinates(0.0, 0.0))
        assertTrue(isValidForecastCoordinates(-0.0, -0.0))
    }

    @Test
    fun forecastCoordinateValidationRejectsBothSidesOfEachGeographicLimit() {
        assertFalse(isValidForecastCoordinates(-90.000001, 0.0))
        assertFalse(isValidForecastCoordinates(90.000001, 0.0))
        assertFalse(isValidForecastCoordinates(0.0, -180.000001))
        assertFalse(isValidForecastCoordinates(0.0, 180.000001))
    }


    @Test
    fun cacheRejectsHourlyMeasurementsWithoutAValidMatchingTimestamp() {
        val forecast = ForecastResponse(
            current = null,
            hourly = HourlyWeather(
                time = emptyList(),
                temperature = listOf(12.5),
                precipitation = null,
                precipitationProbability = null,
                weatherCode = null,
                windSpeed = null,
                windDirection = null
            ),
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheRejectsDailyMeasurementsWithoutAValidMatchingDate() {
        val forecast = ForecastResponse(
            current = null,
            hourly = null,
            daily = DailyWeather(
                time = listOf("2026-02-30"),
                weatherCode = null,
                maxTemperature = listOf(15.0),
                minTemperature = null,
                precipitationProbabilityMax = null,
                precipitationSum = null
            ),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheDoesNotTreatContradictoryDailyTemperaturePairAsUsableByItself() {
        val forecast = ForecastResponse(
            current = null,
            hourly = null,
            daily = DailyWeather(
                time = listOf("2026-11-25"),
                weatherCode = null,
                maxTemperature = listOf(5.0),
                minTemperature = listOf(8.0),
                precipitationProbabilityMax = null,
                precipitationSum = null
            ),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheStillAcceptsValidDailyProbabilityWhenTemperaturePairIsContradictory() {
        val forecast = ForecastResponse(
            current = null,
            hourly = null,
            daily = DailyWeather(
                time = listOf("2026-11-25"),
                weatherCode = null,
                maxTemperature = listOf(5.0),
                minTemperature = listOf(8.0),
                precipitationProbabilityMax = listOf(40),
                precipitationSum = null
            ),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertTrue(hasUsableForecastData(forecast))
        assertEquals(123L, parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L)?.savedAtMillis)
    }

    @Test
    fun cacheDoesNotPairHourlyMeasurementWithAnotherRowsValidTimestamp() {
        val forecast = ForecastResponse(
            current = null,
            hourly = HourlyWeather(
                time = listOf("2026-11-25T16:00", "not-a-timestamp"),
                temperature = listOf(null, 12.5),
                precipitation = null,
                precipitationProbability = null,
                weatherCode = null,
                windSpeed = null,
                windDirection = null
            ),
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheDoesNotPairDailyMeasurementWithAnotherRowsValidDate() {
        val forecast = ForecastResponse(
            current = null,
            hourly = null,
            daily = DailyWeather(
                time = listOf("2026-02-28", "2026-02-30"),
                weatherCode = null,
                maxTemperature = listOf(null, 15.0),
                minTemperature = null,
                precipitationProbabilityMax = null,
                precipitationSum = null
            ),
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertFalse(hasUsableForecastData(forecast))
        assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
    }

    @Test
    fun cacheKeepsValidHourlyRowUsableWhenNeighboringTimestampIsMalformed() {
        val forecast = ForecastResponse(
            current = null,
            hourly = HourlyWeather(
                time = listOf("2026-11-25T16:00", "not-a-timestamp"),
                temperature = listOf(12.5, 99.0),
                precipitation = null,
                precipitationProbability = null,
                weatherCode = null,
                windSpeed = null,
                windDirection = null
            ),
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = null
        )

        assertTrue(hasUsableForecastData(forecast))
        assertEquals(123L, parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L)?.savedAtMillis)
    }

    @Test
    fun cacheKeepsValidCurrentObservationWhenHourlyAndDailyRowsAreMalformed() {
        val forecast = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", 12.5, null, null, null, null, null),
            hourly = HourlyWeather(listOf("bad-time"), listOf(14.0), null, null, null, null, null),
            daily = DailyWeather(listOf("2026-02-30"), null, listOf(15.0), null, null, null),
            currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )

        assertTrue(hasUsableForecastData(forecast))
    }

    @Test
    fun cacheKeepsValidHourlyObservationWhenCurrentAndDailyRowsAreMalformed() {
        val forecast = ForecastResponse(
            current = CurrentWeather("bad-time", 12.5, null, null, null, null, null),
            hourly = HourlyWeather(listOf("2026-11-25T16:00"), listOf(14.0), null, null, null, null, null),
            daily = DailyWeather(listOf("2026-02-30"), null, listOf(15.0), null, null, null),
            currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )

        assertTrue(hasUsableForecastData(forecast))
    }

    @Test
    fun cacheKeepsValidDailyObservationWhenCurrentAndHourlyRowsAreMalformed() {
        val forecast = ForecastResponse(
            current = CurrentWeather("bad-time", 12.5, null, null, null, null, null),
            hourly = HourlyWeather(listOf("bad-time"), listOf(14.0), null, null, null, null, null),
            daily = DailyWeather(listOf("2026-11-25"), null, null, null, null, listOf(0.0)),
            currentUnits = null, hourlyUnits = null, dailyUnits = null, timezone = null
        )

        assertTrue(hasUsableForecastData(forecast))
    }


    @Test
    fun cacheParserRejectsNonObjectJsonRoots() {
        listOf("null", "[]", "123", "\"forecast\"").forEach { json ->
            assertNull("root=$json", parseCachedForecast(json, nowMillis = 1_000L))
        }
    }

    @Test
    fun cacheParserRejectsNonObjectForecastPayloads() {
        val payloads = listOf("null", "[]", "\"weather\"", "123")
        payloads.forEach { payload ->
            assertNull(
                "forecast=$payload",
                parseCachedForecast("""{"forecast":$payload,"savedAtMillis":123}""", nowMillis = 1_000L)
            )
        }
    }

    @Test
    fun cacheParserRejectsSavedAtMillisOutsideSignedLongRange() {
        val usableForecast = """{"current":{"time":"2026-11-25T16:00","temperature_2m":12.4}}"""
        assertNull(
            parseCachedForecast(
                """{"forecast":$usableForecast,"savedAtMillis":9223372036854775808}""",
                nowMillis = 1_000L
            )
        )
        assertNull(
            parseCachedForecast(
                """{"forecast":$usableForecast,"savedAtMillis":-9223372036854775809}""",
                nowMillis = 1_000L
            )
        )
    }

    @Test
    fun cacheEvictionIgnoresUnrelatedPreferenceKeys() {
        val entries: Map<String, Any?> = mapOf(
            "theme" to "dark",
            "last_location_label" to 42,
            "forecast_valid" to cacheEntry(200L),
            "forecast_corrupt" to "not json"
        )

        assertEquals(
            setOf("forecast_corrupt"),
            forecastCacheKeysToEvict(entries, maxEntries = 5, nowMillis = 300L)
        )
    }

    @Test
    fun unrelatedPreferencesDoNotConsumeForecastCacheCapacity() {
        val entries: Map<String, Any?> = mapOf(
            "settings_blob" to "not a forecast",
            "forecast_older" to cacheEntry(100L),
            "forecast_newer" to cacheEntry(200L)
        )

        assertEquals(
            setOf("forecast_older"),
            forecastCacheKeysToEvict(entries, maxEntries = 1, nowMillis = 300L)
        )
    }

    @Test
    fun mapContainingOnlyUnrelatedPreferencesProducesNoEvictions() {
        val entries: Map<String, Any?> = mapOf("theme" to "dark", "onboarding_complete" to true)
        assertTrue(forecastCacheKeysToEvict(entries, maxEntries = 0, nowMillis = 300L).isEmpty())
    }

    private fun cacheEntry(savedAtMillis: Long): String {
        val forecast = ForecastResponse(
            current = CurrentWeather("2026-11-25T16:00", 12.4, null, null, null, null, null),
            hourly = null,
            daily = null,
            currentUnits = null,
            hourlyUnits = null,
            dailyUnits = null,
            timezone = "Europe/Amsterdam"
        )
        return Gson().toJson(CachedForecast(forecast, savedAtMillis))
    }

    @Test
    fun forecastCoordinatesMustBeFiniteAndWithinGeographicBounds() {
        assertTrue(isValidForecastCoordinates(52.1, 5.2))
        assertTrue(isValidForecastCoordinates(-90.0, -180.0))
        assertTrue(isValidForecastCoordinates(90.0, 180.0))
        assertFalse(isValidForecastCoordinates(Double.NaN, 5.2))
        assertFalse(isValidForecastCoordinates(52.1, Double.POSITIVE_INFINITY))
        assertFalse(isValidForecastCoordinates(90.1, 5.2))
        assertFalse(isValidForecastCoordinates(52.1, -180.1))
    }

    @Test
    fun cacheRejectsDailyPrecipitationProbabilityOutsideZeroToHundred() {
        listOf(-1, 101).forEach { probability ->
            val forecast = ForecastResponse(
                current = null,
                hourly = null,
                daily = DailyWeather(
                    time = listOf("2026-11-25"),
                    weatherCode = null,
                    maxTemperature = null,
                    minTemperature = null,
                    precipitationProbabilityMax = listOf(probability),
                    precipitationSum = null
                ),
                currentUnits = null,
                hourlyUnits = null,
                dailyUnits = null,
                timezone = null
            )
            assertFalse("probability=$probability", hasUsableForecastData(forecast))
            assertNull(parseCachedForecast(Gson().toJson(CachedForecast(forecast, 123L)), nowMillis = 123L))
        }
    }

    @Test
    fun cacheRejectsNegativeOrNonFiniteDailyPrecipitationAccumulation() {
        listOf(-0.01, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { amount ->
            val forecast = ForecastResponse(
                current = null,
                hourly = null,
                daily = DailyWeather(
                    time = listOf("2026-11-25"),
                    weatherCode = null,
                    maxTemperature = null,
                    minTemperature = null,
                    precipitationProbabilityMax = null,
                    precipitationSum = listOf(amount)
                ),
                currentUnits = null,
                hourlyUnits = null,
                dailyUnits = null,
                timezone = null
            )
            assertFalse("amount=$amount", hasUsableForecastData(forecast))
            val json = GsonBuilder().serializeSpecialFloatingPointValues()
                .create().toJson(CachedForecast(forecast, 123L))
            assertNull(parseCachedForecast(json, nowMillis = 123L))
        }
    }

    @Test
    fun cacheAcceptsFiniteNonNegativeDailyPrecipitationAccumulation() {
        listOf(0.0, 0.1, 250.0).forEach { amount ->
            val forecast = ForecastResponse(
                current = null,
                hourly = null,
                daily = DailyWeather(
                    time = listOf("2026-11-25"),
                    weatherCode = null,
                    maxTemperature = null,
                    minTemperature = null,
                    precipitationProbabilityMax = null,
                    precipitationSum = listOf(amount)
                ),
                currentUnits = null,
                hourlyUnits = null,
                dailyUnits = null,
                timezone = null
            )
            assertTrue("amount=$amount", hasUsableForecastData(forecast))
        }
    }

}
