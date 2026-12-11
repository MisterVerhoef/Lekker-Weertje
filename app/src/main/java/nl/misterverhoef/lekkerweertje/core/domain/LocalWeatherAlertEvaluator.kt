package nl.misterverhoef.lekkerweertje.core.domain

import kotlin.math.roundToInt

/**
 * Evaluates live weather data for the user's active location and derives actionable
 * Dutch local alerts (approaching rain, thunderstorm, wind gusts, frost/snow, heat/UV, air quality).
 */
object LocalWeatherAlertEvaluator {

    private val THUNDERSTORM_CODES = setOf(95, 96, 99)
    private val FREEZING_RAIN_CODES = setOf(56, 57, 66, 67)
    private val SNOW_CODES = setOf(71, 73, 75, 77, 85, 86)

    fun evaluate(
        location: SavedLocation,
        snapshot: WeatherSnapshot,
        alertPrefs: AlertPreferences,
        userPrefs: UserPreferences = UserPreferences()
    ): List<LocalWeatherAlert> {
        val alerts = mutableListOf<LocalWeatherAlert>()

        if (alertPrefs.rainEnabled) {
            evaluateRain(location, snapshot, alertPrefs.rainSensitivity, userPrefs)?.let(alerts::add)
        }
        if (alertPrefs.thunderstormEnabled) {
            evaluateThunderstorm(location, snapshot)?.let(alerts::add)
        }
        if (alertPrefs.windEnabled) {
            evaluateWind(location, snapshot, alertPrefs.windGustThresholdKmh, userPrefs)?.let(alerts::add)
        }
        if (alertPrefs.frostSnowEnabled) {
            evaluateFrostAndSnow(location, snapshot, userPrefs)?.let(alerts::add)
        }
        if (alertPrefs.heatUvEnabled) {
            evaluateHeatAndUv(location, snapshot, userPrefs)?.let(alerts::add)
        }
        if (alertPrefs.airQualityEnabled) {
            evaluateAirQuality(location, snapshot)?.let(alerts::add)
        }

        return alerts.sortedWith(
            compareByDescending<LocalWeatherAlert> { it.severity.priority }
                .thenBy { typePriority(it.type) }
        )
    }

    private fun evaluateRain(
        location: SavedLocation,
        snapshot: WeatherSnapshot,
        sensitivity: RainSensitivity,
        userPrefs: UserPreferences
    ): LocalWeatherAlert? {
        val minutely = snapshot.minutely15.take(8) // next ~2 hours in 15-min steps
        val firstWetIndex = minutely.indexOfFirst { it.precipitationMm >= sensitivity.min15ThresholdMm }
        val peakMinutelyMm = minutely.maxOfOrNull { it.precipitationMm } ?: 0.0
        val currentRainMm = snapshot.current.precipitationMm

        if (currentRainMm >= sensitivity.min15ThresholdMm || firstWetIndex == 0) {
            val peakMm = maxOf(currentRainMm, peakMinutelyMm)
            val dryIndex = if (minutely.isNotEmpty()) {
                minutely.drop(1).indexOfFirst { it.precipitationMm < 0.1 }.let { if (it >= 0) it + 1 else -1 }
            } else {
                -1
            }
            val timing = if (dryIndex > 0) {
                "Nu nat · droog rond ${minutely[dryIndex].timeLabel}"
            } else {
                "Nu actief · komende 2 uur neerslag"
            }
            val severity = if (peakMm >= 1.5) AlertSeverity.ORANGE else AlertSeverity.YELLOW
            val peakFormatted = WeatherFormatters.formatPrecipitation(peakMm, userPrefs.precipitationUnit)
            return LocalWeatherAlert(
                id = "local_rain_${location.id}",
                type = LocalAlertType.RAIN,
                severity = severity,
                title = if (severity == AlertSeverity.ORANGE) "Flinke regen in ${location.name}" else "Regen actief in ${location.name}",
                summary = "$timing (piek $peakFormatted / 15 min)",
                detail = "Volgens de 15-minuten neerslagverwachting valt er momenteel neerslag op jouw locatie (${location.displayTitle}).",
                timingLabel = timing,
                locationName = location.name
            )
        }

        if (firstWetIndex > 0) {
            val startStep = minutely[firstWetIndex]
            val minutesAway = firstWetIndex * 15
            val severity = if (peakMinutelyMm >= 1.5) AlertSeverity.ORANGE else AlertSeverity.YELLOW
            val peakFormatted = WeatherFormatters.formatPrecipitation(peakMinutelyMm, userPrefs.precipitationUnit)
            return LocalWeatherAlert(
                id = "local_rain_${location.id}",
                type = LocalAlertType.RAIN,
                severity = severity,
                title = "Regen over ~$minutesAway min in ${location.name}",
                summary = "Verwacht rond ${startStep.timeLabel} · piek $peakFormatted / 15 min",
                detail = "Er trekt neerslag richting ${location.displayTitle} binnen de komende 2 uur (drempel: ${sensitivity.labelNl}).",
                timingLabel = "Vanaf ${startStep.timeLabel} (~$minutesAway min)",
                locationName = location.name
            )
        }

        // Check upcoming 6 hours hourly forecast
        val upcomingWetHour = snapshot.hourly.take(6).firstOrNull {
            it.precipitationMm >= sensitivity.hourlyThresholdMm ||
                (sensitivity == RainSensitivity.LIGHT && it.precipitationProbability >= 70 && it.precipitationMm >= 0.3)
        }
        if (upcomingWetHour != null) {
            val severity = if (upcomingWetHour.precipitationMm >= 4.0) AlertSeverity.ORANGE else AlertSeverity.YELLOW
            val amount = WeatherFormatters.formatPrecipitation(upcomingWetHour.precipitationMm, userPrefs.precipitationUnit)
            return LocalWeatherAlert(
                id = "local_rain_${location.id}",
                type = LocalAlertType.RAIN,
                severity = severity,
                title = "Regen verwacht rond ${upcomingWetHour.hourLabel}",
                summary = "${upcomingWetHour.precipitationProbability}% kans · ~$amount/u in ${location.name}",
                detail = "In de komende 6 uur wordt neerslag verwacht voor ${location.displayTitle}.",
                timingLabel = "Rond ${upcomingWetHour.hourLabel}",
                locationName = location.name
            )
        }

        return null
    }

    private fun evaluateThunderstorm(
        location: SavedLocation,
        snapshot: WeatherSnapshot
    ): LocalWeatherAlert? {
        if (snapshot.current.weatherCode in THUNDERSTORM_CODES) {
            val isHail = snapshot.current.weatherCode == 99 || snapshot.current.weatherCode == 96
            return LocalWeatherAlert(
                id = "local_storm_${location.id}",
                type = LocalAlertType.THUNDERSTORM,
                severity = if (isHail) AlertSeverity.RED else AlertSeverity.ORANGE,
                title = if (isHail) "Onweer met hagel in ${location.name}" else "Onweer actief in ${location.name}",
                summary = "Houd rekening met bliksem, windstoten en zware regenval.",
                detail = "De actuele weercode voor ${location.displayTitle} geeft onweersbuien aan.",
                timingLabel = "Nu actief",
                locationName = location.name
            )
        }

        val stormHour = snapshot.hourly.take(12).firstOrNull { it.weatherCode in THUNDERSTORM_CODES }
        if (stormHour != null) {
            val isHail = stormHour.weatherCode == 99 || stormHour.weatherCode == 96
            return LocalWeatherAlert(
                id = "local_storm_${location.id}",
                type = LocalAlertType.THUNDERSTORM,
                severity = AlertSeverity.ORANGE,
                title = if (isHail) "Kans op onweer & hagel (${stormHour.hourLabel})" else "Onweer verwacht rond ${stormHour.hourLabel}",
                summary = "Onweersbuien voorzien voor ${location.name} in de komende 12 uur.",
                detail = "Lokale buien met onweer kunnen gepaard gaan met plotselinge windstoten en felle neerslag.",
                timingLabel = "Rond ${stormHour.hourLabel}",
                locationName = location.name
            )
        }
        return null
    }

    private fun evaluateWind(
        location: SavedLocation,
        snapshot: WeatherSnapshot,
        gustThresholdKmh: Int,
        userPrefs: UserPreferences
    ): LocalWeatherAlert? {
        val currentGust = maxOf(
            snapshot.current.windGustsKmh,
            snapshot.knmiObservation?.windGustsKmh ?: 0.0
        )
        val peakHourlyWind = snapshot.hourly.take(12).maxByOrNull { it.windSpeedKmh }
        val sustainedThreshold = gustThresholdKmh * 0.72

        if (currentGust >= gustThresholdKmh) {
            val severity = if (currentGust >= 75.0) AlertSeverity.ORANGE else AlertSeverity.YELLOW
            val gustText = WeatherFormatters.formatWind(currentGust, userPrefs.windUnit)
            val bft = WeatherFormatters.kmhToBeaufort(snapshot.current.windSpeedKmh)
            val dir = WeatherFormatters.windDirectionCompassNl(snapshot.current.windDirectionDeg)
            return LocalWeatherAlert(
                id = "local_wind_${location.id}",
                type = LocalAlertType.WIND,
                severity = severity,
                title = "Harde windstoten ($gustText) in ${location.name}",
                summary = "Nu windkracht $bft Bft ($dir) met stoten tot $gustText.",
                detail = "Overschrijdt jouw ingestelde winddrempel (${WeatherFormatters.formatWind(gustThresholdKmh.toDouble(), userPrefs.windUnit)}).",
                timingLabel = "Nu actief",
                locationName = location.name
            )
        }

        if (peakHourlyWind != null && peakHourlyWind.windSpeedKmh >= sustainedThreshold) {
            val severity = if (peakHourlyWind.windSpeedKmh >= 55.0) AlertSeverity.ORANGE else AlertSeverity.YELLOW
            val windText = WeatherFormatters.formatWind(peakHourlyWind.windSpeedKmh, userPrefs.windUnit)
            return LocalWeatherAlert(
                id = "local_wind_${location.id}",
                type = LocalAlertType.WIND,
                severity = severity,
                title = "Stevige wind ($windText) rond ${peakHourlyWind.hourLabel}",
                summary = "Harde wind en windstoten verwacht in ${location.name}.",
                detail = "Gebaseerd op de 12-uurs verwachting voor ${location.displayTitle}.",
                timingLabel = "Piek rond ${peakHourlyWind.hourLabel}",
                locationName = location.name
            )
        }

        return null
    }

    private fun evaluateFrostAndSnow(
        location: SavedLocation,
        snapshot: WeatherSnapshot,
        userPrefs: UserPreferences
    ): LocalWeatherAlert? {
        val next12 = snapshot.hourly.take(12)
        val freezingRainNow = snapshot.current.weatherCode in FREEZING_RAIN_CODES
        val freezingRainHour = next12.firstOrNull { it.weatherCode in FREEZING_RAIN_CODES }

        if (freezingRainNow || freezingRainHour != null) {
            val timing = if (freezingRainNow) "Nu actief" else "Rond ${freezingRainHour!!.hourLabel}"
            return LocalWeatherAlert(
                id = "local_frost_${location.id}",
                type = LocalAlertType.FROST_SNOW,
                severity = AlertSeverity.ORANGE,
                title = "IJzel & gladheid in ${location.name}",
                summary = "Aanvriezende regen voorzien ($timing). Wees extra voorzichtig op de weg.",
                detail = "Kans op verraderlijke gladheid door ijzel in ${location.displayTitle}.",
                timingLabel = timing,
                locationName = location.name
            )
        }

        val snowNow = snapshot.current.weatherCode in SNOW_CODES
        val snowHour = next12.firstOrNull { it.weatherCode in SNOW_CODES }
        if (snowNow || snowHour != null) {
            val timing = if (snowNow) "Nu actief" else "Rond ${snowHour!!.hourLabel}"
            val heavy = snapshot.current.weatherCode in setOf(75, 86) || snowHour?.weatherCode in setOf(75, 86)
            return LocalWeatherAlert(
                id = "local_frost_${location.id}",
                type = LocalAlertType.FROST_SNOW,
                severity = if (heavy) AlertSeverity.ORANGE else AlertSeverity.YELLOW,
                title = "Sneeuwval & kans op gladheid",
                summary = "Sneeuw verwacht in ${location.name} ($timing).",
                detail = "Houd rekening met gladde wegen en verminderd zicht in ${location.displayTitle}.",
                timingLabel = timing,
                locationName = location.name
            )
        }

        val minHour = next12.minByOrNull { it.temperatureC }
        val minTemp = minOf(snapshot.current.temperatureC, minHour?.temperatureC ?: snapshot.current.temperatureC)
        if (minTemp <= 0.0) {
            val tempStr = WeatherFormatters.formatTemperature(minTemp, userPrefs.temperatureUnit, includeUnit = true)
            val timing = if (snapshot.current.temperatureC <= 0.0) "Nu onder nul" else "Rond ${minHour?.hourLabel ?: "komende uren"}"
            return LocalWeatherAlert(
                id = "local_frost_${location.id}",
                type = LocalAlertType.FROST_SNOW,
                severity = if (minTemp <= -5.0) AlertSeverity.ORANGE else AlertSeverity.YELLOW,
                title = "Vorst ($tempStr) in ${location.name}",
                summary = "Temperatuur zakt tot $tempStr · kans op bevriezing en gladheid.",
                detail = "Bescherm gevoelige planten en houd rekening met lokale gladheid.",
                timingLabel = timing,
                locationName = location.name
            )
        }

        return null
    }

    private fun evaluateHeatAndUv(
        location: SavedLocation,
        snapshot: WeatherSnapshot,
        userPrefs: UserPreferences
    ): LocalWeatherAlert? {
        val next12 = snapshot.hourly.take(12)
        val maxTempHour = next12.maxByOrNull { it.temperatureC }
        val maxTemp = maxOf(snapshot.current.temperatureC, maxTempHour?.temperatureC ?: snapshot.current.temperatureC)
        if (maxTemp >= 28.0) {
            val tempStr = WeatherFormatters.formatTemperature(maxTemp, userPrefs.temperatureUnit, includeUnit = true)
            return LocalWeatherAlert(
                id = "local_heat_uv_${location.id}",
                type = LocalAlertType.HEAT_UV,
                severity = if (maxTemp >= 32.0) AlertSeverity.ORANGE else AlertSeverity.YELLOW,
                title = "Hitte ($tempStr) in ${location.name}",
                summary = "Hoge temperaturen verwacht · drink voldoende en zoek schaduw op.",
                detail = "Temperatuurpiek rond ${maxTempHour?.hourLabel ?: "middag"} in ${location.displayTitle}.",
                timingLabel = "Piek rond ${maxTempHour?.hourLabel ?: "middag"}",
                locationName = location.name
            )
        }

        val maxUvHour = next12.maxByOrNull { it.uvIndex }
        val maxUv = maxOf(snapshot.current.uvIndex, maxUvHour?.uvIndex ?: snapshot.current.uvIndex)
        if (maxUv >= 6.0) {
            val uvRounded = maxUv.roundToInt()
            return LocalWeatherAlert(
                id = "local_heat_uv_${location.id}",
                type = LocalAlertType.HEAT_UV,
                severity = if (maxUv >= 8.0) AlertSeverity.ORANGE else AlertSeverity.YELLOW,
                title = "Sterke UV-straling (UV $uvRounded)",
                summary = "${WeatherFormatters.uvLabelNl(maxUv)} zonkracht in ${location.name} · gebruik zonnebescherming.",
                detail = "Hoogste UV-index verwacht rond ${maxUvHour?.hourLabel ?: "middaguur"}.",
                timingLabel = "Piek rond ${maxUvHour?.hourLabel ?: "middag"}",
                locationName = location.name
            )
        }

        return null
    }

    private fun evaluateAirQuality(
        location: SavedLocation,
        snapshot: WeatherSnapshot
    ): LocalWeatherAlert? {
        val aqi = snapshot.airQuality ?: return null
        if (aqi.europeanAqi >= 61) {
            val label = WeatherFormatters.aqiLabelNl(aqi.europeanAqi)
            return LocalWeatherAlert(
                id = "local_aqi_${location.id}",
                type = LocalAlertType.AIR_QUALITY,
                severity = if (aqi.europeanAqi >= 81) AlertSeverity.ORANGE else AlertSeverity.YELLOW,
                title = "Luchtkwaliteit $label (AQI ${aqi.europeanAqi})",
                summary = "Verhoogde luchtvervuiling gemeten voor ${location.name} (CAMS Europa).",
                detail = "Mensen met luchtwegklachten kunnen zware inspanning buiten beter beperken.",
                timingLabel = "Actueel",
                locationName = location.name
            )
        }
        return null
    }

    private fun typePriority(type: LocalAlertType): Int = when (type) {
        LocalAlertType.RAIN -> 0
        LocalAlertType.THUNDERSTORM -> 1
        LocalAlertType.WIND -> 2
        LocalAlertType.FROST_SNOW -> 3
        LocalAlertType.HEAT_UV -> 4
        LocalAlertType.AIR_QUALITY -> 5
    }
}
