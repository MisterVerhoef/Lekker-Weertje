package nl.misterverhoef.lekkerweertje.data.locations

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Decodes persisted favorites without trusting the SharedPreferences value type or JSON. */
internal fun parseSavedPlacesPreference(value: Any?, gson: Gson = Gson()): List<GeoPlace>? {
    val json = value as? String ?: return null
    val type = object : TypeToken<List<GeoPlace?>>() {}.type
    val decoded = runCatching { gson.fromJson<List<GeoPlace?>>(json, type) }.getOrNull() ?: return null
    return sanitizeSavedPlaces(decoded)
}

class LocationRepository(context: Context) {
    private val api = Retrofit.Builder().baseUrl("https://geocoding-api.open-meteo.com/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(GeocodingApi::class.java)
    private val preferences = context.getSharedPreferences("saved_locations", Context.MODE_PRIVATE)
    private val gson = Gson()

    suspend fun search(query: String): List<GeoPlace> =
        parseGeocodingResults(api.search(name = query.trim(), count = 8, language = "nl"))

    fun savedPlaces(): List<GeoPlace> {
        val storedValue = preferences.all["places"] ?: return emptyList()
        val decoded = parseSavedPlacesPreference(storedValue, gson)
        if (decoded == null) {
            // Remove corrupt JSON and unexpected preference types so later saves can recover cleanly.
            preferences.edit().remove("places").apply()
            return emptyList()
        }
        return decoded
    }

    fun savePlaces(places: List<GeoPlace>) {
        preferences.edit().putString("places", gson.toJson(sanitizeSavedPlaces(places))).apply()
    }
}
