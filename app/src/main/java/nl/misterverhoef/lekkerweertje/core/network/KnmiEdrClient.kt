package nl.misterverhoef.lekkerweertje.core.network

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.misterverhoef.lekkerweertje.core.domain.KnmiStationObservation
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class KnmiStationMeta(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

interface KnmiObservationsProvider {
    suspend fun fetchNearestObservation(location: SavedLocation): KnmiStationObservation?
}

class KnmiEdrClient(
    private val httpClient: OkHttpClient
) : KnmiObservationsProvider {

    @Volatile
    private var cachedStations: List<KnmiStationMeta>? = null

    override suspend fun fetchNearestObservation(location: SavedLocation): KnmiStationObservation? {
        if (!KnmiSecrets.hasEdrKey) return null
        if (!location.countryCode.equals("NL", ignoreCase = true)) return null

        val authHeaders = mapOf("Authorization" to KnmiSecrets.edrApiKey)
        val stations = cachedStations ?: run {
            val body = httpClient.getBodyString("$BASE_COLLECTION_URL/locations", authHeaders)
            KnmiEdrParser.parseLocationsGeoJson(body).also {
                if (it.isNotEmpty()) cachedStations = it
            }
        }
        if (stations.isEmpty()) return null

        val nearest = stations
            .map { st -> st to haversineKm(location.latitude, location.longitude, st.latitude, st.longitude) }
            .minByOrNull { it.second }
            ?: return null

        if (nearest.second > 65.0) return null

        val now = Instant.now().truncatedTo(ChronoUnit.MINUTES)
        val from = now.minus(40, ChronoUnit.MINUTES)
        val url = "$BASE_COLLECTION_URL/locations/${nearest.first.id}".toHttpUrl().newBuilder()
            .addQueryParameter("datetime", "$from/$now")
            .addQueryParameter("f", "coveragejson")
            .build()
            .toString()

        val coverageBody = httpClient.getBodyString(url, authHeaders)
        return KnmiEdrParser.parseCoverageObservation(
            jsonBody = coverageBody,
            station = nearest.first,
            distanceKm = nearest.second
        )
    }

    companion object {
        private const val BASE_COLLECTION_URL =
            "https://api.dataplatform.knmi.nl/edr/v1/collections/10-minute-in-situ-meteorological-observations"

        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}

/**
 * Pure Kotlin parser for KNMI EDR GeoJSON locations and CoverageJSON 10-minute observations.
 */
object KnmiEdrParser {
    private val json = NetworkConfig.json

    fun parseLocationsGeoJson(body: String): List<KnmiStationMeta> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val features = root["features"] as? JsonArray ?: return emptyList()
        return features.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val props = obj["properties"] as? JsonObject
            val rawName = props?.get("name")?.jsonPrimitive?.content
                ?: props?.get("stationName")?.jsonPrimitive?.content
                ?: id
            val coords = (obj["geometry"] as? JsonObject)?.get("coordinates") as? JsonArray
                ?: return@mapNotNull null
            val lon = coords.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lat = coords.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            KnmiStationMeta(
                id = id,
                name = formatStationName(rawName),
                latitude = lat,
                longitude = lon
            )
        }
    }

    fun parseCoverageObservation(
        jsonBody: String,
        station: KnmiStationMeta,
        distanceKm: Double
    ): KnmiStationObservation? {
        val root = runCatching { json.parseToJsonElement(jsonBody).jsonObject }.getOrNull() ?: return null
        val coverage = extractPrimaryCoverage(root) ?: return null

        val times = coverage["domain"]?.jsonObject
            ?.get("axes")?.jsonObject
            ?.get("t")?.jsonObject
            ?.get("values")?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.content.takeIf { s -> s.isNotBlank() } }
            .orEmpty()

        val ranges = coverage["ranges"] as? JsonObject ?: return null

        fun latestValue(vararg prefixes: String): Pair<Double, Int>? {
            val matchedEntry = ranges.entries.firstOrNull { (key, _) ->
                val lower = key.lowercase(Locale.ROOT)
                prefixes.any { p -> lower == p || lower.startsWith("$p:") || lower.startsWith("${p}_") }
            } ?: return null
            val values = matchedEntry.value.jsonObject["values"] as? JsonArray ?: return null
            for (idx in values.lastIndex downTo 0) {
                val num = values[idx].jsonPrimitive.doubleOrNull
                if (num != null && !num.isNaN()) {
                    return num to idx
                }
            }
            return null
        }

        val tempEntry = latestValue("ta", "air_temperature")
        val windMsEntry = latestValue("ff", "wind_speed")
        val gustMsEntry = latestValue("fx", "wind_speed_of_gust")
        val windDirEntry = latestValue("dd", "wind_from_direction")
        val humidityEntry = latestValue("rh", "relative_humidity")
        val pressureEntry = latestValue("pp", "air_pressure")
        val visibilityEntry = latestValue("vv", "visibility")

        val bestIdx = listOfNotNull(
            tempEntry?.second,
            windMsEntry?.second,
            humidityEntry?.second,
            pressureEntry?.second
        ).maxOrNull()

        val observedIso = bestIdx?.let { times.getOrNull(it) } ?: times.lastOrNull().orEmpty()
        if (tempEntry == null && windMsEntry == null && humidityEntry == null && pressureEntry == null) {
            return null
        }

        return KnmiStationObservation(
            stationId = station.id,
            stationName = station.name,
            distanceKm = (distanceKm * 10.0).roundToInt() / 10.0,
            observedAtIso = observedIso,
            temperatureC = tempEntry?.first,
            windSpeedKmh = windMsEntry?.first?.let { it * 3.6 },
            windGustsKmh = gustMsEntry?.first?.let { it * 3.6 },
            windDirectionDeg = windDirEntry?.first?.roundToInt(),
            humidityPercent = humidityEntry?.first?.roundToInt(),
            pressureHpa = pressureEntry?.first,
            visibilityMeters = visibilityEntry?.first?.roundToInt()
        )
    }

    private fun extractPrimaryCoverage(root: JsonObject): JsonObject? {
        val type = root["type"]?.jsonPrimitive?.content
        return when {
            type.equals("Coverage", ignoreCase = true) -> root
            type.equals("CoverageCollection", ignoreCase = true) -> {
                (root["coverages"] as? JsonArray)?.firstOrNull()?.jsonObject
            }
            root.containsKey("ranges") -> root
            else -> null
        }
    }

    private fun formatStationName(raw: String): String {
        val cleaned = raw.trim().replace("_", " ")
        return cleaned.lowercase(Locale("nl", "NL"))
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.titlecase(Locale("nl", "NL")) }
            }
    }
}
