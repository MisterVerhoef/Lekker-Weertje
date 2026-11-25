package nl.misterverhoef.lekkerweertje.data.weather
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
class WeatherRepository {
 private val api: OpenMeteoApi = Retrofit.Builder().baseUrl("https://api.open-meteo.com/").addConverterFactory(GsonConverterFactory.create()).build().create(OpenMeteoApi::class.java)
 suspend fun load(latitude: Double, longitude: Double): ForecastResponse = api.forecast(latitude = latitude, longitude = longitude)
 suspend fun loadModel(latitude: Double, longitude: Double, model: String): ForecastResponse = api.forecast(latitude = latitude, longitude = longitude, models = model)
}
