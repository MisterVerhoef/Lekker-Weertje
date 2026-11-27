package nl.misterverhoef.lekkerweertje.data.locations
import com.google.gson.annotations.SerializedName

data class GeocodingResponse(val results: List<GeocodingResult>? = null)
data class GeocodingResult(
    val id: Long? = null,
    val name: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val country: String? = null,
    @SerializedName("country_code") val countryCode: String? = null,
    val admin1: String? = null
)
data class GeoPlace(
    val id: Long? = null,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val countryCode: String? = null,
    val admin1: String? = null
) {
    private fun distinctLabels(vararg labels: String?): List<String> {
        val seen = mutableSetOf<String>()
        return labels.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
            .filter { seen.add(it.lowercase(java.util.Locale.ROOT)) }
    }

    fun displayLabel(): String = distinctLabels(name, admin1, country).joinToString(", ")

    fun secondaryLabel(): String = distinctLabels(admin1, country)
        .joinToString(" · ").ifBlank { countryCode?.trim().orEmpty() }

    fun favoriteKey(): String = id?.let { "id:" + it }
        ?: "coord:" + "%.4f".format(java.util.Locale.US, latitude) + "," + "%.4f".format(java.util.Locale.US, longitude)
}

fun parseGeocodingResults(response: GeocodingResponse): List<GeoPlace> =
    response.results.orEmpty().mapNotNull { result ->
        val name = result.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val latitude = result.latitude?.takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val longitude = result.longitude?.takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        GeoPlace(result.id, name, latitude, longitude,
            result.country?.trim()?.takeIf { it.isNotEmpty() },
            result.countryCode?.trim()?.takeIf { it.isNotEmpty() },
            result.admin1?.trim()?.takeIf { it.isNotEmpty() })
    }.distinctBy { it.favoriteKey() }.take(8)
