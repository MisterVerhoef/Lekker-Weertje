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
    fun displayLabel(): String = listOfNotNull(
        name.trim().takeIf { it.isNotEmpty() },
        admin1?.trim()?.takeIf { it.isNotEmpty() && !it.equals(name, ignoreCase = true) },
        country?.trim()?.takeIf { it.isNotEmpty() && !it.equals(name, ignoreCase = true) }
    ).distinct().joinToString(", ")

    fun secondaryLabel(): String = listOfNotNull(
        admin1?.trim()?.takeIf { it.isNotEmpty() && !it.equals(name, ignoreCase = true) },
        country?.trim()?.takeIf { it.isNotEmpty() && !it.equals(name, ignoreCase = true) }
    ).distinct().joinToString(" · ").ifBlank { countryCode.orEmpty() }

    fun favoriteKey(): String = id?.let { "id:" + it }
        ?: "coord:" + "%.4f".format(java.util.Locale.US, latitude) + "," + "%.4f".format(java.util.Locale.US, longitude)
}
fun parseGeocodingResults(response: GeocodingResponse): List<GeoPlace> =
    response.results.orEmpty().mapNotNull { result ->
        val name = result.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val latitude = result.latitude?.takeIf { it in -90.0..90.0 } ?: return@mapNotNull null
        val longitude = result.longitude?.takeIf { it in -180.0..180.0 } ?: return@mapNotNull null
        GeoPlace(result.id, name, latitude, longitude,
            result.country?.trim()?.takeIf { it.isNotEmpty() },
            result.countryCode?.trim()?.takeIf { it.isNotEmpty() },
            result.admin1?.trim()?.takeIf { it.isNotEmpty() })
    }.distinctBy { it.favoriteKey() }.take(8)
