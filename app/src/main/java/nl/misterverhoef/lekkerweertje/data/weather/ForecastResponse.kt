package nl.misterverhoef.lekkerweertje.data.weather

import com.google.gson.annotations.SerializedName

data class ForecastResponse(
    val current: CurrentWeather?,
    val hourly: HourlyWeather?,
    val daily: DailyWeather?,
    @SerializedName("current_units") val currentUnits: CurrentUnits?,
    @SerializedName("hourly_units") val hourlyUnits: HourlyUnits?,
    @SerializedName("daily_units") val dailyUnits: DailyUnits?,
    val timezone: String?
)

data class CurrentWeather(
    val time: String?,
    @SerializedName("temperature_2m") val temperature: Double?,
    @SerializedName("apparent_temperature") val apparentTemperature: Double?,
    val precipitation: Double?,
    @SerializedName("weather_code") val weatherCode: Int?,
    @SerializedName("wind_speed_10m") val windSpeed: Double?,
    @SerializedName("wind_direction_10m") val windDirection: Int?,
    @SerializedName("relative_humidity_2m") val relativeHumidity: Int? = null
)

data class HourlyWeather(
    val time: List<String>?,
    @SerializedName("temperature_2m") val temperature: List<Double?>?,
    @SerializedName("precipitation_probability") val precipitationProbability: List<Int?>?,
    val precipitation: List<Double?>?,
    @SerializedName("weather_code") val weatherCode: List<Int?>?,
    @SerializedName("wind_speed_10m") val windSpeed: List<Double?>?,
    @SerializedName("wind_direction_10m") val windDirection: List<Int?>?
)

data class DailyWeather(
    val time: List<String>?,
    @SerializedName("weather_code") val weatherCode: List<Int?>?,
    @SerializedName("temperature_2m_max") val maxTemperature: List<Double?>?,
    @SerializedName("temperature_2m_min") val minTemperature: List<Double?>?,
    @SerializedName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?>?,
    @SerializedName("precipitation_sum") val precipitationSum: List<Double?>?
)

data class CurrentUnits(
    val temperature: String?,
    @SerializedName("wind_speed_10m") val windSpeed: String?,
    @SerializedName("relative_humidity_2m") val relativeHumidity: String? = null
)
data class HourlyUnits(val temperature: String?)
data class DailyUnits(
    @SerializedName("temperature_2m_max") val maxTemperature: String?,
    @SerializedName("temperature_2m_min") val minTemperature: String?,
    @SerializedName("precipitation_sum") val precipitationSum: String?
)
