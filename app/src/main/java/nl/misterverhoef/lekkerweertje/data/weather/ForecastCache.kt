package nl.misterverhoef.lekkerweertje.data.weather

import nl.misterverhoef.lekkerweertje.isPlausibleTemperature
import nl.misterverhoef.lekkerweertje.isPlausibleWindSpeedKmh
import nl.misterverhoef.lekkerweertje.isValidWmoWeatherCode
import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.util.Locale
import java.time.LocalDate
import java.time.LocalDateTime
import java.io.IOException

data class CachedForecast(
    val forecast: ForecastResponse,
    val savedAtMillis: Long
)

internal fun hasUsableForecastData(forecast: ForecastResponse): Boolean {
    val current = forecast.current
    val hasValidCurrentTime = current?.time?.let {
        runCatching { LocalDateTime.parse(it) }.isSuccess
    } ?: true
    val hasCurrent = current != null && hasValidCurrentTime && (
        current.temperature?.let { isPlausibleTemperature(it) } == true ||
            current.apparentTemperature?.let { isPlausibleTemperature(it) } == true ||
            current.precipitation?.let { it.isFinite() && it >= 0.0 } == true ||
            current.weatherCode?.let { isValidWmoWeatherCode(it) } == true ||
            current.windSpeed?.let { isPlausibleWindSpeedKmh(it) } == true ||
            current.windDirection?.let { it in 0..360 } == true ||
            current.relativeHumidity?.let { it in 0..100 } == true
        )
    val hasHourly = forecast.hourly?.let { hourly ->
        hourly.time.orEmpty().indices.any { index ->
            val timestamp = hourly.time?.getOrNull(index)
            val validTime = timestamp?.let { runCatching { LocalDateTime.parse(it) }.isSuccess } == true
            validTime && (
                hourly.temperature?.getOrNull(index)?.let { isPlausibleTemperature(it) } == true ||
                    hourly.precipitationProbability?.getOrNull(index)?.let { it in 0..100 } == true ||
                    hourly.precipitation?.getOrNull(index)?.let { it.isFinite() && it >= 0.0 } == true ||
                    hourly.weatherCode?.getOrNull(index)?.let { isValidWmoWeatherCode(it) } == true ||
                    hourly.windSpeed?.getOrNull(index)?.let { isPlausibleWindSpeedKmh(it) } == true ||
                    hourly.windDirection?.getOrNull(index)?.let { it in 0..360 } == true
                )
        }
    } == true
    val hasDaily = forecast.daily?.let { daily ->
        daily.time.orEmpty().indices.any { index ->
            val date = daily.time?.getOrNull(index)
            val validDate = date?.let { runCatching { LocalDate.parse(it) }.isSuccess } == true
            val maximum = daily.maxTemperature?.getOrNull(index)?.takeIf { isPlausibleTemperature(it) }
            val minimum = daily.minTemperature?.getOrNull(index)?.takeIf { isPlausibleTemperature(it) }
            val hasConsistentTemperature = (maximum == null || minimum == null || minimum <= maximum) &&
                (maximum != null || minimum != null)
            validDate && (
                daily.weatherCode?.getOrNull(index)?.let { isValidWmoWeatherCode(it) } == true ||
                    hasConsistentTemperature ||
                    daily.precipitationProbabilityMax?.getOrNull(index)?.let { it in 0..100 } == true ||
                    daily.precipitationSum?.getOrNull(index)?.let { it.isFinite() && it >= 0.0 } == true
                )
        }
    } == true
    return hasCurrent || hasHourly || hasDaily
}

internal fun requireUsableForecastData(forecast: ForecastResponse): ForecastResponse {
    if (!hasUsableForecastData(forecast)) throw IOException("Open-Meteo gaf geen bruikbare weergegevens terug.")
    return forecast
}

internal const val CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS = 5 * 60 * 1000L

internal fun isValidCacheTimestamp(savedAtMillis: Long, nowMillis: Long): Boolean {
    if (savedAtMillis <= 0L) return false
    if (savedAtMillis <= nowMillis) return true
    val futureDelta = runCatching { Math.subtractExact(savedAtMillis, nowMillis) }
        .getOrDefault(Long.MAX_VALUE)
    return futureDelta <= CACHE_FUTURE_TIMESTAMP_TOLERANCE_MILLIS
}

internal fun parseCachedForecast(
    json: String,
    gson: Gson = Gson(),
    nowMillis: Long = System.currentTimeMillis()
): CachedForecast? {
    val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
    val forecastJson = root.get("forecast")?.takeIf { it.isJsonObject } ?: return null
    val savedAt = root.get("savedAtMillis")
        ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
        ?.let { it.asString.toLongOrNull() }
        ?.takeIf { isValidCacheTimestamp(it, nowMillis) } ?: return null
    val forecast = runCatching { gson.fromJson(forecastJson, ForecastResponse::class.java) }.getOrNull() ?: return null
    if (!hasUsableForecastData(forecast)) return null
    return CachedForecast(forecast, savedAt)
}

/** Safely decodes a preference value without assuming SharedPreferences stored a String. */
internal fun parseCachedForecastPreference(
    value: Any?,
    gson: Gson = Gson(),
    nowMillis: Long = System.currentTimeMillis()
): CachedForecast? =
    (value as? String)?.let { parseCachedForecast(it, gson, nowMillis) }

internal const val MAX_FORECAST_CACHE_ENTRIES = 100

/**
 * Evicts malformed entries and the oldest saved forecasts so local storage stays bounded.
 * The newest 100 valid entries cover 20 saved places across the default and four model caches.
 */
internal fun forecastCacheKeysToEvict(
    entries: Map<String, Any?>,
    maxEntries: Int = MAX_FORECAST_CACHE_ENTRIES,
    nowMillis: Long = System.currentTimeMillis(),
    gson: Gson = Gson()
): Set<String> {
    // This helper may receive the full preferences map in future callers. Never
    // classify unrelated settings as malformed forecast entries or evict them.
    val cacheEntries = entries.filterKeys { it.startsWith("forecast_") }
    val validEntries = cacheEntries.mapNotNull { (key, value) ->
        (value as? String)?.let { parseCachedForecast(it, gson, nowMillis) }
            ?.let { key to it.savedAtMillis }
    }
    val validKeys = validEntries.map { it.first }.toSet()
    val invalidKeys = cacheEntries.keys - validKeys
    val retainedKeys = validEntries
        .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
        .take(maxEntries.coerceAtLeast(0))
        .map { it.first }
        .toSet()
    return invalidKeys + (validKeys - retainedKeys)
}

internal fun isValidForecastCoordinates(latitude: Double, longitude: Double): Boolean =
    latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0

private fun cacheCoordinateKey(value: Double): String {
    val formatted = String.format(Locale.US, "%.5f", value)
    // Values rounded to zero should not keep a negative sign in cache keys.
    return if (formatted == "-0.00000") "0.00000" else formatted
}

internal fun forecastCacheKey(latitude: Double, longitude: Double, model: String?): String {
    // Five decimal places keeps cache entries distinct to roughly one-meter precision.
    val lat = cacheCoordinateKey(latitude)
    val lon = cacheCoordinateKey(longitude)
    val modelKey = model?.trim()?.takeIf { it.isNotEmpty() } ?: "best"
    return "forecast_${lat}_${lon}_${modelKey}"
}

internal class ForecastCache(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("forecast_cache_v1", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun read(latitude: Double, longitude: Double, model: String?): CachedForecast? {
        if (!isValidForecastCoordinates(latitude, longitude)) return null
        val key = forecastCacheKey(latitude, longitude, model)
        // Read through the untyped preference map: getString() throws when a damaged
        // or older entry was stored with a different SharedPreferences value type.
        val entries = preferences.all
        val cached = parseCachedForecastPreference(entries[key], gson)
        if (key in entries && cached == null) preferences.edit().remove(key).apply()
        return cached
    }

    fun write(latitude: Double, longitude: Double, model: String?, forecast: ForecastResponse) {
        if (!isValidForecastCoordinates(latitude, longitude) || !hasUsableForecastData(forecast)) return
        val entry = CachedForecast(forecast, System.currentTimeMillis())
        val key = forecastCacheKey(latitude, longitude, model)
        val json = gson.toJson(entry)
        val entries = preferences.all.filterKeys { it.startsWith("forecast_") } + (key to json)
        val keysToEvict = forecastCacheKeysToEvict(entries, nowMillis = entry.savedAtMillis, gson = gson)
        val editor = preferences.edit().putString(key, json)
        keysToEvict.forEach(editor::remove)
        editor.apply()
    }
}