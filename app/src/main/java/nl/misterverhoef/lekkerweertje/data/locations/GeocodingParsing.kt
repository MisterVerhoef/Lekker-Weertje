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
internal const val MAX_SAVED_GEO_PLACES = 20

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
        val result = mutableListOf<String>()
        val indices = mutableMapOf<String, Int>()
        labels.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.forEach { label ->
            val key = label.lowercase(java.util.Locale.ROOT)
            val index = indices[key]
            if (index == null) {
                indices[key] = result.size
                result += label
            } else {
                // Keep the more naturally capitalized duplicate without changing its position.
                if (label.count(Char::isUpperCase) > result[index].count(Char::isUpperCase)) {
                    result[index] = label
                }
            }
        }
        return result
    }

    fun displayLabel(): String = distinctLabels(name, admin1, country).joinToString(", ")

    fun secondaryLabel(): String = distinctLabels(admin1, country)
        .joinToString(" · ").ifBlank { countryCode?.trim().orEmpty() }

    private fun coordinateKey(value: Double): String {
        val formatted = "%.5f".format(java.util.Locale.US, value)
        // Values rounded to zero should not retain a negative sign in their key.
        return if (formatted == "-0.00000") "0.00000" else formatted
    }

    fun favoriteKey(): String = id?.let { "id:" + it }
        // Keep coordinate-only favorites at the same ~meter precision as forecast cache keys.
        ?: "coord:" + coordinateKey(latitude) + "," + coordinateKey(longitude)
}

fun parseGeocodingResults(response: GeocodingResponse): List<GeoPlace> =
    response.results.orEmpty().mapNotNull { result ->
        val name = result.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val latitude = result.latitude?.takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val longitude = result.longitude?.takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        GeoPlace(result.id?.takeIf { it > 0L }, name, latitude, longitude,
            result.country?.trim()?.takeIf { it.isNotEmpty() },
            result.countryCode?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(java.util.Locale.ROOT),
            result.admin1?.trim()?.takeIf { it.isNotEmpty() })
    }.distinctBy { it.favoriteKey() }.take(8)


/** Validates and normalizes locally persisted favorites before exposing them to the UI. */
internal fun sanitizeSavedPlaces(places: List<GeoPlace?>): List<GeoPlace> {
    val seen = mutableSetOf<String>()
    return places.mapNotNull { place ->
        runCatching {
            if (place == null) return@mapNotNull null
            val name = place.name.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val latitude = place.latitude.takeIf { it.isFinite() && it in -90.0..90.0 }
                ?: return@mapNotNull null
            val longitude = place.longitude.takeIf { it.isFinite() && it in -180.0..180.0 }
                ?: return@mapNotNull null
            val normalized = place.copy(
                id = place.id?.takeIf { it > 0 },
                name = name,
                latitude = latitude,
                longitude = longitude,
                country = place.country?.trim()?.takeIf { it.isNotEmpty() },
                countryCode = place.countryCode?.trim()?.takeIf { it.isNotEmpty() }
                    ?.uppercase(java.util.Locale.ROOT),
                admin1 = place.admin1?.trim()?.takeIf { it.isNotEmpty() }
            )
            normalized.takeIf { seen.add(it.favoriteKey()) }
        }.getOrNull()
    }.take(MAX_SAVED_GEO_PLACES)
}
