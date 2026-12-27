package nl.misterverhoef.lekkerweertje.core.network

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nl.misterverhoef.lekkerweertje.core.domain.AirQualityInfo
import nl.misterverhoef.lekkerweertje.core.domain.CurrentWeather
import nl.misterverhoef.lekkerweertje.core.domain.DailyForecast
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation
import nl.misterverhoef.lekkerweertje.core.domain.ModelComparisonSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.ModelForecastSeries
import nl.misterverhoef.lekkerweertje.core.domain.ModelHourlyPoint
import nl.misterverhoef.lekkerweertje.core.domain.PollenInfo
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WeatherModelId
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.time.LocalDateTime
import java.util.Locale

interface WeatherDataProvider {
    suspend fun fetchWeather(location: SavedLocation): WeatherSnapshot
    suspend fun fetchWidgetWeather(location: SavedLocation): WeatherSnapshot = fetchWeather(location)
    suspend fun fetchModelComparison(location: SavedLocation): ModelComparisonSnapshot
    suspend fun searchLocations(query: String): List<SavedLocation>
}

class OpenMeteoClient(
    private val httpClient: OkHttpClient
) : WeatherDataProvider {

    private val json = NetworkConfig.json

    override suspend fun fetchWidgetWeather(location: SavedLocation): WeatherSnapshot {
        val forecast = fetchForecastDto(location.latitude, location.longitude)
        return buildWeatherSnapshot(location = location, forecast = forecast, airQualityDto = null)
    }

    override suspend fun fetchWeather(location: SavedLocation): WeatherSnapshot = supervisorScope {
        val forecastDeferred = async { fetchForecastDto(location.latitude, location.longitude) }
        val airQualityDeferred = async {
            withTimeoutOrNull(4_500L) {
                runCatching { fetchAirQualityDto(location.latitude, location.longitude) }.getOrNull()
            }
        }

        val forecast = forecastDeferred.await()
        val airQualityDto = airQualityDeferred.await()
        buildWeatherSnapshot(location = location, forecast = forecast, airQualityDto = airQualityDto)
    }

    private fun buildWeatherSnapshot(
        location: SavedLocation,
        forecast: OpenMeteoForecastDto,
        airQualityDto: OpenMeteoAirQualityDto?
    ): WeatherSnapshot {
        val nowMs = System.currentTimeMillis()

        val currentDto = forecast.current
            ?: throw IllegalStateException("Geen actuele weerdata ontvangen van Open-Meteo")

        val hourlyList = buildHourlyList(forecast.hourly, currentDto.time)
        val extendedHourlyList = buildExtendedHourlyList(forecast.hourly)
        val minutelyList = buildMinutelyList(forecast.minutely15, currentDto.time)
        val dailyList = buildDailyList(forecast.daily)

        val currentUv = hourlyList.firstOrNull()?.uvIndex ?: dailyList.firstOrNull()?.uvIndexMax ?: 0.0

        val current = CurrentWeather(
            temperatureC = currentDto.temperature2m ?: 0.0,
            apparentTemperatureC = currentDto.apparentTemperature ?: currentDto.temperature2m ?: 0.0,
            weatherCode = currentDto.weatherCode ?: 0,
            isDay = (currentDto.isDay ?: 1) == 1,
            windSpeedKmh = currentDto.windSpeed10m ?: 0.0,
            windGustsKmh = currentDto.windGusts10m ?: currentDto.windSpeed10m ?: 0.0,
            windDirectionDeg = currentDto.windDirection10m ?: 0,
            precipitationMm = currentDto.precipitation ?: 0.0,
            humidityPercent = currentDto.relativeHumidity2m ?: 0,
            pressureHpa = currentDto.surfacePressure ?: 1013.0,
            cloudCoverPercent = currentDto.cloudCover ?: 0,
            uvIndex = currentUv,
            observationTimeIso = currentDto.time
        )

        val aqiCurrent = airQualityDto?.current
        val aqi = aqiCurrent?.europeanAqi?.let { value ->
            AirQualityInfo(
                europeanAqi = value,
                pm25 = aqiCurrent.pm25,
                pm10 = aqiCurrent.pm10,
                nitrogenDioxide = aqiCurrent.nitrogenDioxide,
                ozone = aqiCurrent.ozone,
                measuredTimeIso = aqiCurrent.time
            )
        }

        val pollen = aqiCurrent?.let { curr ->
            val hasAnyReading = listOf(
                curr.alderPollen,
                curr.birchPollen,
                curr.grassPollen,
                curr.mugwortPollen,
                curr.olivePollen,
                curr.ragweedPollen
            ).any { it != null }
            if (hasAnyReading) {
                PollenInfo(
                    alder = curr.alderPollen,
                    birch = curr.birchPollen,
                    grass = curr.grassPollen,
                    mugwort = curr.mugwortPollen,
                    olive = curr.olivePollen,
                    ragweed = curr.ragweedPollen,
                    measuredTimeIso = curr.time
                )
            } else {
                null
            }
        }

        return WeatherSnapshot(
            locationId = location.id,
            current = current,
            hourly = hourlyList,
            extendedHourly = extendedHourlyList,
            minutely15 = minutelyList,
            daily = dailyList,
            airQuality = aqi,
            pollen = pollen,
            fetchedAtEpochMs = nowMs
        )
    }

    override suspend fun fetchModelComparison(location: SavedLocation): ModelComparisonSnapshot = supervisorScope {
        val jobs = WeatherModelId.entries.map { modelId ->
            async { fetchSingleModelSeries(location, modelId) }
        }
        val series = jobs.awaitAll()
        ModelComparisonSnapshot(
            locationId = location.id,
            series = series,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
    }

    override suspend fun searchLocations(query: String): List<SavedLocation> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()

        val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", trimmed)
            .addQueryParameter("count", "12")
            .addQueryParameter("language", "nl")
            .addQueryParameter("format", "json")
            .build()
            .toString()

        val body = httpClient.getBodyString(url)
        val dto = json.decodeFromString<GeocodingResponseDto>(body)
        return dto.results.orEmpty().map { item ->
            SavedLocation(
                id = "om_${item.id}",
                name = item.name,
                adminRegion = item.admin1.orEmpty(),
                countryName = item.country.orEmpty(),
                countryCode = item.countryCode.orEmpty().uppercase(Locale.ROOT),
                latitude = item.latitude,
                longitude = item.longitude,
                timezone = item.timezone ?: "Europe/Amsterdam"
            )
        }
    }

    private suspend fun fetchForecastDto(lat: Double, lon: Double): OpenMeteoForecastDto {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", formatCoord(lat))
            .addQueryParameter("longitude", formatCoord(lon))
            .addQueryParameter(
                "current",
                "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m"
            )
            .addQueryParameter(
                "hourly",
                "temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,wind_speed_10m,wind_direction_10m,cloud_cover,uv_index,is_day"
            )
            .addQueryParameter("minutely_15", "precipitation")
            .addQueryParameter("forecast_minutely_15", "16")
            .addQueryParameter(
                "daily",
                "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_sum,precipitation_probability_max,wind_speed_10m_max"
            )
            .addQueryParameter("forecast_days", "7")
            .addQueryParameter("timezone", "auto")
            .build()
            .toString()

        val body = httpClient.getBodyString(url)
        return json.decodeFromString(body)
    }

    private suspend fun fetchAirQualityDto(lat: Double, lon: Double): OpenMeteoAirQualityDto {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", formatCoord(lat))
            .addQueryParameter("longitude", formatCoord(lon))
            .addQueryParameter(
                "current",
                "european_aqi,pm2_5,pm10,nitrogen_dioxide,ozone,alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen"
            )
            .addQueryParameter("domains", "cams_europe")
            .addQueryParameter("timezone", "auto")
            .build()
            .toString()

        val body = httpClient.getBodyString(url)
        return json.decodeFromString(body)
    }

    private suspend fun fetchSingleModelSeries(
        location: SavedLocation,
        modelId: WeatherModelId
    ): ModelForecastSeries {
        val primaryKey = when {
            modelId == WeatherModelId.KNMI && location.countryCode !in setOf("NL", "BE", "LU") ->
                "knmi_harmonie_arome_europe"
            else -> modelId.apiKey
        }

        val primaryResult = runCatching {
            queryModelPoints(location.latitude, location.longitude, primaryKey)
        }

        val primaryPoints = primaryResult.getOrNull().orEmpty()
        val hasValidPrimary = primaryPoints.any { it.temperatureC != null || it.precipitationMm != null }

        if (hasValidPrimary) {
            val note = when {
                modelId == WeatherModelId.KNMI && primaryKey == "knmi_harmonie_arome_netherlands" ->
                    "KNMI HARMONIE-AROME NL (~2 km · tot ~48u)"
                modelId == WeatherModelId.KNMI ->
                    "KNMI HARMONIE-AROME Europa (~5,5 km · tot ~60u)"
                else -> "${modelId.resolutionLabel} · ${modelId.horizonLabel}"
            }
            return ModelForecastSeries(
                modelId = modelId,
                resolvedApiKey = primaryKey,
                isAvailableForLocation = true,
                availabilityNote = note,
                points = primaryPoints
            )
        }

        // Secondary fallback for KNMI NL -> KNMI Europe
        if (modelId == WeatherModelId.KNMI && primaryKey == "knmi_harmonie_arome_netherlands") {
            val euPoints = runCatching {
                queryModelPoints(location.latitude, location.longitude, "knmi_harmonie_arome_europe")
            }.getOrNull().orEmpty()
            if (euPoints.any { it.temperatureC != null || it.precipitationMm != null }) {
                return ModelForecastSeries(
                    modelId = modelId,
                    resolvedApiKey = "knmi_harmonie_arome_europe",
                    isAvailableForLocation = true,
                    availabilityNote = "KNMI HARMONIE-AROME Europa (~5,5 km · tot ~60u)",
                    points = euPoints
                )
            }
        }

        val reason = if (modelId == WeatherModelId.KNMI) {
            "Buiten KNMI HARMONIE-domein voor deze locatie"
        } else {
            primaryResult.exceptionOrNull()?.message ?: "Tijdelijk geen modeldata beschikbaar"
        }
        return ModelForecastSeries(
            modelId = modelId,
            resolvedApiKey = primaryKey,
            isAvailableForLocation = false,
            availabilityNote = reason,
            points = emptyList()
        )
    }

    private suspend fun queryModelPoints(
        lat: Double,
        lon: Double,
        modelApiKey: String
    ): List<ModelHourlyPoint> {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", formatCoord(lat))
            .addQueryParameter("longitude", formatCoord(lon))
            .addQueryParameter("hourly", "temperature_2m,precipitation,wind_speed_10m,cloud_cover")
            .addQueryParameter("models", modelApiKey)
            .addQueryParameter("forecast_days", "6")
            .addQueryParameter("timezone", "auto")
            .build()
            .toString()

        val body = httpClient.getBodyString(url)
        val dto = json.decodeFromString<OpenMeteoModelDto>(body)
        val hourly = dto.hourly ?: return emptyList()
        return hourly.time.indices.map { i ->
            ModelHourlyPoint(
                timeIso = hourly.time[i],
                temperatureC = hourly.temperature2m.getOrNull(i),
                precipitationMm = hourly.precipitation.getOrNull(i),
                windSpeedKmh = hourly.windSpeed10m.getOrNull(i),
                cloudCoverPercent = hourly.cloudCover.getOrNull(i)
            )
        }
    }

    private fun buildHourlyList(hourly: HourlyDto?, currentTimeIso: String): List<HourlyForecast> {
        if (hourly == null || hourly.time.isEmpty()) return emptyList()
        val startIndex = findStartIndex(hourly.time, currentTimeIso)
        val endIndex = (startIndex + 24).coerceAtMost(hourly.time.size)
        return (startIndex until endIndex).mapIndexed { offset, idx ->
            val timeIso = hourly.time[idx]
            HourlyForecast(
                timeIso = timeIso,
                hourLabel = if (offset == 0) "Nu" else WeatherFormatters.formatIsoHour(timeIso),
                temperatureC = hourly.temperature2m.getOrNull(idx) ?: 0.0,
                apparentTemperatureC = hourly.apparentTemperature.getOrNull(idx)
                    ?: hourly.temperature2m.getOrNull(idx) ?: 0.0,
                precipitationProbability = hourly.precipitationProbability.getOrNull(idx) ?: 0,
                precipitationMm = hourly.precipitation.getOrNull(idx) ?: 0.0,
                weatherCode = hourly.weatherCode.getOrNull(idx) ?: 0,
                isDay = (hourly.isDay.getOrNull(idx) ?: 1) == 1,
                windSpeedKmh = hourly.windSpeed10m.getOrNull(idx) ?: 0.0,
                windDirectionDeg = hourly.windDirection10m.getOrNull(idx) ?: 0,
                cloudCoverPercent = hourly.cloudCover.getOrNull(idx) ?: 0,
                uvIndex = hourly.uvIndex.getOrNull(idx) ?: 0.0
            )
        }
    }

    private fun buildExtendedHourlyList(hourly: HourlyDto?): List<HourlyForecast> {
        if (hourly == null || hourly.time.isEmpty()) return emptyList()
        return hourly.time.indices.map { idx ->
            val timeIso = hourly.time[idx]
            HourlyForecast(
                timeIso = timeIso,
                hourLabel = WeatherFormatters.formatIsoHour(timeIso),
                temperatureC = hourly.temperature2m.getOrNull(idx) ?: 0.0,
                apparentTemperatureC = hourly.apparentTemperature.getOrNull(idx)
                    ?: hourly.temperature2m.getOrNull(idx) ?: 0.0,
                precipitationProbability = hourly.precipitationProbability.getOrNull(idx) ?: 0,
                precipitationMm = hourly.precipitation.getOrNull(idx) ?: 0.0,
                weatherCode = hourly.weatherCode.getOrNull(idx) ?: 0,
                isDay = (hourly.isDay.getOrNull(idx) ?: 1) == 1,
                windSpeedKmh = hourly.windSpeed10m.getOrNull(idx) ?: 0.0,
                windDirectionDeg = hourly.windDirection10m.getOrNull(idx) ?: 0,
                cloudCoverPercent = hourly.cloudCover.getOrNull(idx) ?: 0,
                uvIndex = hourly.uvIndex.getOrNull(idx) ?: 0.0
            )
        }
    }

    private fun buildMinutelyList(minutely: Minutely15Dto?, currentTimeIso: String): List<MinutelyPrecipitation> {
        if (minutely == null || minutely.time.isEmpty()) return emptyList()
        val startIdx = findStartIndex(minutely.time, currentTimeIso)
        val endIdx = (startIdx + 12).coerceAtMost(minutely.time.size)
        return (startIdx until endIdx).map { idx ->
            val iso = minutely.time[idx]
            MinutelyPrecipitation(
                timeIso = iso,
                timeLabel = WeatherFormatters.formatIsoHour(iso),
                precipitationMm = minutely.precipitation.getOrNull(idx) ?: 0.0
            )
        }
    }

    private fun buildDailyList(daily: DailyDto?): List<DailyForecast> {
        if (daily == null || daily.time.isEmpty()) return emptyList()
        return daily.time.indices.map { i ->
            val dateIso = daily.time[i]
            DailyForecast(
                dateIso = dateIso,
                dayName = WeatherFormatters.formatDayLabelNl(dateIso, i),
                weatherCode = daily.weatherCode.getOrNull(i) ?: 0,
                tempMaxC = daily.tempMax.getOrNull(i) ?: 0.0,
                tempMinC = daily.tempMin.getOrNull(i) ?: 0.0,
                precipitationSumMm = daily.precipitationSum.getOrNull(i) ?: 0.0,
                precipitationProbabilityMax = daily.precipitationProbMax.getOrNull(i) ?: 0,
                windSpeedMaxKmh = daily.windSpeedMax.getOrNull(i) ?: 0.0,
                uvIndexMax = daily.uvIndexMax.getOrNull(i) ?: 0.0,
                sunriseIso = daily.sunrise.getOrNull(i).orEmpty(),
                sunsetIso = daily.sunset.getOrNull(i).orEmpty()
            )
        }
    }

    private fun findStartIndex(times: List<String>, currentTimeIso: String): Int {
        val current = runCatching { LocalDateTime.parse(currentTimeIso) }.getOrNull() ?: return 0
        val idx = times.indexOfFirst { raw ->
            val parsed = runCatching { LocalDateTime.parse(raw) }.getOrNull()
            parsed != null && !parsed.isBefore(current.withMinute(0))
        }
        return if (idx >= 0) idx else 0
    }

    private fun formatCoord(value: Double): String = String.format(Locale.US, "%.4f", value)
}

@Serializable
private data class OpenMeteoForecastDto(
    val current: CurrentDto? = null,
    val hourly: HourlyDto? = null,
    @SerialName("minutely_15") val minutely15: Minutely15Dto? = null,
    val daily: DailyDto? = null
)

@Serializable
private data class CurrentDto(
    val time: String = "",
    @SerialName("temperature_2m") val temperature2m: Double? = null,
    @SerialName("relative_humidity_2m") val relativeHumidity2m: Int? = null,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerialName("is_day") val isDay: Int? = null,
    val precipitation: Double? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("cloud_cover") val cloudCover: Int? = null,
    @SerialName("surface_pressure") val surfacePressure: Double? = null,
    @SerialName("wind_speed_10m") val windSpeed10m: Double? = null,
    @SerialName("wind_direction_10m") val windDirection10m: Int? = null,
    @SerialName("wind_gusts_10m") val windGusts10m: Double? = null
)

@Serializable
private data class HourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature2m: List<Double?> = emptyList(),
    @SerialName("apparent_temperature") val apparentTemperature: List<Double?> = emptyList(),
    @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    @SerialName("wind_direction_10m") val windDirection10m: List<Int?> = emptyList(),
    @SerialName("cloud_cover") val cloudCover: List<Int?> = emptyList(),
    @SerialName("uv_index") val uvIndex: List<Double?> = emptyList(),
    @SerialName("is_day") val isDay: List<Int?> = emptyList()
)

@Serializable
private data class Minutely15Dto(
    val time: List<String> = emptyList(),
    val precipitation: List<Double?> = emptyList()
)

@Serializable
private data class DailyDto(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("temperature_2m_max") val tempMax: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min") val tempMin: List<Double?> = emptyList(),
    val sunrise: List<String?> = emptyList(),
    val sunset: List<String?> = emptyList(),
    @SerialName("uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
    @SerialName("precipitation_sum") val precipitationSum: List<Double?> = emptyList(),
    @SerialName("precipitation_probability_max") val precipitationProbMax: List<Int?> = emptyList(),
    @SerialName("wind_speed_10m_max") val windSpeedMax: List<Double?> = emptyList()
)

@Serializable
private data class OpenMeteoAirQualityDto(
    val current: AirQualityCurrentDto? = null
)

@Serializable
private data class AirQualityCurrentDto(
    val time: String = "",
    @SerialName("european_aqi") val europeanAqi: Int? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    val pm10: Double? = null,
    @SerialName("nitrogen_dioxide") val nitrogenDioxide: Double? = null,
    val ozone: Double? = null,
    @SerialName("alder_pollen") val alderPollen: Double? = null,
    @SerialName("birch_pollen") val birchPollen: Double? = null,
    @SerialName("grass_pollen") val grassPollen: Double? = null,
    @SerialName("mugwort_pollen") val mugwortPollen: Double? = null,
    @SerialName("olive_pollen") val olivePollen: Double? = null,
    @SerialName("ragweed_pollen") val ragweedPollen: Double? = null
)

@Serializable
private data class OpenMeteoModelDto(
    val hourly: ModelHourlyDto? = null
)

@Serializable
private data class ModelHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature2m: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    @SerialName("cloud_cover") val cloudCover: List<Double?> = emptyList()
)

@Serializable
private data class GeocodingResponseDto(
    val results: List<GeocodingItemDto>? = null
)

@Serializable
private data class GeocodingItemDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    @SerialName("country_code") val countryCode: String? = null,
    val country: String? = null,
    val admin1: String? = null,
    val timezone: String? = null
)
