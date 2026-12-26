package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.domain.ActivityRating
import nl.misterverhoef.lekkerweertje.core.domain.ClothingIconType
import nl.misterverhoef.lekkerweertje.core.domain.CurrentWeather
import nl.misterverhoef.lekkerweertje.core.domain.DailyForecast
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherBriefingEngine
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.feature.weather.WeatherUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherBriefingEngineTest {

    @Test
    fun freezingWindyWeatherRecommendsWinterCoatAndScarf() {
        val snapshot = sampleSnapshot(
            tempC = 2.0,
            feelsLikeC = -2.0,
            windKmh = 30.0,
            gustsKmh = 48.0,
            weatherCode = 3,
            uvIndex = 1.0,
            minutelyMm = listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        )

        val briefing = WeatherBriefingEngine.buildBriefing(snapshot, UserPreferences())

        assertTrue(briefing.clothingItems.any { it.iconType == ClothingIconType.WINTER_COAT })
        assertTrue(briefing.clothingItems.any { it.iconType == ClothingIconType.SCARF_GLOVES })
        assertEquals(ActivityRating.POOR, briefing.cyclingVerdict.rating)
        assertTrue(briefing.summary.contains("gevoel") || briefing.summary.contains("voelt"))
    }

    @Test
    fun upcomingTwoHourRainDetectsExactStartTimeAndRecommendsRainGear() {
        val snapshot = sampleSnapshot(
            tempC = 14.0,
            feelsLikeC = 13.0,
            windKmh = 34.0,
            gustsKmh = 52.0,
            weatherCode = 3,
            uvIndex = 2.0,
            minutelyMm = listOf(0.0, 0.0, 0.4, 1.3, 0.6, 0.0, 0.0, 0.0)
        )

        val overview = WeatherBriefingEngine.buildTwoHourRainOverview(snapshot, UserPreferences())
        val briefing = WeatherBriefingEngine.buildBriefing(snapshot, UserPreferences())

        assertTrue(overview.hasRain)
        assertTrue(overview.headline.contains("14:30"))
        assertEquals("Matige regen", overview.statusBadge)
        assertTrue(briefing.clothingItems.any { it.iconType == ClothingIconType.RAIN_GEAR })
    }

    @Test
    fun dryTwoHourWindowReportsDryStatus() {
        val snapshot = sampleSnapshot(
            tempC = 22.0,
            feelsLikeC = 22.0,
            windKmh = 12.0,
            gustsKmh = 18.0,
            weatherCode = 0,
            uvIndex = 6.0,
            minutelyMm = listOf(0.0, 0.0, 0.02, 0.0, 0.0, 0.0, 0.0, 0.0)
        )

        val overview = WeatherBriefingEngine.buildTwoHourRainOverview(snapshot, UserPreferences())
        val briefing = WeatherBriefingEngine.buildBriefing(snapshot, UserPreferences())

        assertFalse(overview.hasRain)
        assertEquals("Droog", overview.statusBadge)
        assertEquals("Komende 2 uur droog", overview.headline)
        assertTrue(briefing.clothingItems.any { it.iconType == ClothingIconType.SUNSCREEN })
        assertEquals(ActivityRating.GOOD, briefing.cyclingVerdict.rating)
    }

    @Test
    fun daylightDurationCalculatesHoursAndMinutesCleanly() {
        val duration = WeatherBriefingEngine.formatDaylightDurationNl(
            sunriseIso = "2026-06-21T05:18",
            sunsetIso = "2026-06-21T22:04"
        )
        assertEquals("16u 46m", duration)
    }

    @Test
    fun pagerLocationsAlwaysIncludesActiveLocationPlusFavorites() {
        val fav1 = SavedLocation("f1", "Utrecht", "Utrecht", "Nederland", "NL", 52.09, 5.12, isFavorite = true)
        val fav2 = SavedLocation("f2", "Amsterdam", "Noord-Holland", "Nederland", "NL", 52.36, 4.90, isFavorite = true)
        val nonFav = SavedLocation("n1", "Brussel", "Brussel", "België", "BE", 50.85, 4.35, isFavorite = false)

        val stateWithFavActive = WeatherUiState(activeLocation = fav2, savedLocations = listOf(fav1, fav2, nonFav))
        assertEquals(listOf("f1", "f2"), stateWithFavActive.pagerLocations.map { it.id })

        val stateWithNonFavActive = WeatherUiState(activeLocation = nonFav, savedLocations = listOf(fav1, fav2, nonFav))
        assertEquals(listOf("n1", "f1", "f2"), stateWithNonFavActive.pagerLocations.map { it.id })
    }

    private fun sampleSnapshot(
        tempC: Double,
        feelsLikeC: Double,
        windKmh: Double,
        gustsKmh: Double,
        weatherCode: Int,
        uvIndex: Double,
        minutelyMm: List<Double>
    ): WeatherSnapshot {
        val labels = listOf("14:00", "14:15", "14:30", "14:45", "15:00", "15:15", "15:30", "15:45")
        val slots = minutelyMm.mapIndexed { idx, mm ->
            MinutelyPrecipitation(
                timeIso = "2026-06-21T${labels[idx]}",
                timeLabel = labels[idx],
                precipitationMm = mm
            )
        }
        val hourly = (0 until 6).map { offset ->
            HourlyForecast(
                timeIso = "2026-06-21T${14 + offset}:00",
                hourLabel = if (offset == 0) "Nu" else "${14 + offset}:00",
                temperatureC = tempC,
                apparentTemperatureC = feelsLikeC,
                precipitationProbability = if (minutelyMm.any { it >= 0.2 }) 70 else 5,
                precipitationMm = if (minutelyMm.any { it >= 0.2 } && offset == 1) 1.5 else 0.0,
                weatherCode = weatherCode,
                isDay = true,
                windSpeedKmh = windKmh,
                windDirectionDeg = 240,
                cloudCoverPercent = if (weatherCode == 0) 10 else 80,
                uvIndex = uvIndex
            )
        }
        val daily = listOf(
            DailyForecast(
                dateIso = "2026-06-21",
                dayName = "Vandaag",
                weatherCode = weatherCode,
                tempMaxC = tempC + 2.0,
                tempMinC = tempC - 4.0,
                precipitationSumMm = minutelyMm.sum(),
                precipitationProbabilityMax = if (minutelyMm.any { it >= 0.2 }) 70 else 10,
                windSpeedMaxKmh = windKmh,
                uvIndexMax = uvIndex,
                sunriseIso = "2026-06-21T05:18",
                sunsetIso = "2026-06-21T22:04"
            )
        )
        return WeatherSnapshot(
            locationId = "test_loc",
            current = CurrentWeather(
                temperatureC = tempC,
                apparentTemperatureC = feelsLikeC,
                weatherCode = weatherCode,
                isDay = true,
                windSpeedKmh = windKmh,
                windGustsKmh = gustsKmh,
                windDirectionDeg = 240,
                precipitationMm = minutelyMm.firstOrNull() ?: 0.0,
                humidityPercent = 68,
                pressureHpa = 1015.0,
                cloudCoverPercent = if (weatherCode == 0) 10 else 80,
                uvIndex = uvIndex,
                observationTimeIso = "2026-06-21T14:00"
            ),
            hourly = hourly,
            extendedHourly = hourly,
            minutely15 = slots,
            daily = daily,
            airQuality = null,
            fetchedAtEpochMs = 1_700_000_000_000L
        )
    }
}
