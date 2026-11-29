package nl.misterverhoef.lekkerweertje.data.weather
import retrofit2.http.GET
import retrofit2.http.Query
interface OpenMeteoApi {
 @GET("v1/forecast")
 suspend fun forecast(
  @Query("latitude") latitude: Double,
  @Query("longitude") longitude: Double,
  @Query("current") current: String = "temperature_2m,apparent_temperature,precipitation,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m",
  @Query("hourly") hourly: String = "temperature_2m,precipitation_probability,precipitation,weather_code,wind_speed_10m,wind_direction_10m",
  @Query("daily") daily: String = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum",
  @Query("forecast_days") forecastDays: Int = 5,
  @Query("timezone") timezone: String = "auto",
  @Query("wind_speed_unit") windSpeedUnit: String = "kmh",
  @Query("models") models: String? = null
 ): ForecastResponse
}
