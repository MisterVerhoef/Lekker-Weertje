package nl.misterverhoef.lekkerweertje.data.locations
import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class LocationRepository(context: Context) {
    private val api = Retrofit.Builder().baseUrl("https://geocoding-api.open-meteo.com/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(GeocodingApi::class.java)
    private val preferences = context.getSharedPreferences("saved_locations", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val savedType = object : TypeToken<List<GeoPlace?>>() {}.type

    suspend fun search(query: String): List<GeoPlace> =
        parseGeocodingResults(api.search(name = query.trim(), count = 8, language = "nl"))

    fun savedPlaces(): List<GeoPlace> = runCatching {
        sanitizeSavedPlaces(gson.fromJson<List<GeoPlace?>>(preferences.getString("places", null), savedType).orEmpty())
    }.getOrDefault(emptyList())

    fun savePlaces(places: List<GeoPlace>) {
        preferences.edit().putString("places", gson.toJson(sanitizeSavedPlaces(places))).apply()
    }
}
