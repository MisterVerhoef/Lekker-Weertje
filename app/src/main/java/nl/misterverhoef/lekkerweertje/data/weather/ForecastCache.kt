package nl.misterverhoef.lekkerweertje.data.weather

import android.content.Context
import com.google.gson.Gson
import java.util.Locale

data class CachedForecast(
    val forecast: ForecastResponse,
    val savedAtMillis: Long
)

internal fun isValidForecastCoordinates(latitude: Double, longitude: Double): Boolean =
    latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0

internal fun forecastCacheKey(latitude: Double, longitude: Double, model: String?): String {
    // Five decimal places keeps cache entries distinct to roughly one-meter precision.
    val lat = String.format(Locale.US, "%.5f", latitude)
    val lon = String.format(Locale.US, "%.5f", longitude)
    return "forecast_${lat}_${lon}_${model ?: "best"}"
}

internal class ForecastCache(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("forecast_cache_v1", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun read(latitude: Double, longitude: Double, model: String?): CachedForecast? {
        if (!isValidForecastCoordinates(latitude, longitude)) return null
        val json = preferences.getString(forecastCacheKey(latitude, longitude, model), null) ?: return null
        return runCatching { gson.fromJson(json, CachedForecast::class.java) }.getOrNull()
    }

    fun write(latitude: Double, longitude: Double, model: String?, forecast: ForecastResponse) {
        if (!isValidForecastCoordinates(latitude, longitude)) return
        val entry = CachedForecast(forecast, System.currentTimeMillis())
        preferences.edit().putString(forecastCacheKey(latitude, longitude, model), gson.toJson(entry)).apply()
    }
}
