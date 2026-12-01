package nl.misterverhoef.lekkerweertje.data.weather

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class WeatherRepository(context: Context) {
    private val api: OpenMeteoApi = Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(OpenMeteoApi::class.java)
    private val cache = ForecastCache(context)

    suspend fun cached(latitude: Double, longitude: Double, model: String? = null): CachedForecast? =
        withContext(Dispatchers.IO) { cache.read(latitude, longitude, model) }

    suspend fun load(latitude: Double, longitude: Double): ForecastResponse =
        requireUsableForecastData(api.forecast(latitude = latitude, longitude = longitude)).also {
            withContext(Dispatchers.IO) { cache.write(latitude, longitude, null, it) }
        }

    suspend fun loadModel(latitude: Double, longitude: Double, model: String): ForecastResponse =
        requireUsableForecastData(api.forecast(latitude = latitude, longitude = longitude, models = model)).also {
            withContext(Dispatchers.IO) { cache.write(latitude, longitude, model, it) }
        }
}
