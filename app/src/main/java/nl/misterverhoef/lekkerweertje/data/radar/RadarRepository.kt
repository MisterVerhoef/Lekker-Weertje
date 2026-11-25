package nl.misterverhoef.lekkerweertje.data.radar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Xml
import java.io.IOException
import java.io.StringReader
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.xmlpull.v1.XmlPullParser
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.QueryMap
import okhttp3.ResponseBody

private const val KNMI_DATASET = "radar_forecast_2.0a"
private const val KNMI_WMS_BASE = "https://anonymous.api.dataplatform.knmi.nl/"

private interface KnmiRadarWms {
    @GET("wms/adaguc-server")
    suspend fun capabilities(
        @Query("DATASET") dataset: String = KNMI_DATASET,
        @Query("SERVICE") service: String = "WMS",
        @Query("REQUEST") request: String = "GetCapabilities",
        @Query("VERSION") version: String = "1.1.1"
    ): ResponseBody

    @GET("wms/adaguc-server")
    suspend fun getMap(@QueryMap parameters: Map<String, String>): ResponseBody
}

internal data class RadarDimension(
    val name: String,
    val defaultValue: String?,
    val values: List<String>
)

internal data class RadarLayer(
    val name: String,
    val title: String,
    val dimensions: Map<String, RadarDimension>,
    val styleName: String?
)

internal data class RadarFrame(
    val value: String?,
    val label: String
)

internal data class RadarConfig(
    val layer: RadarLayer,
    val timeline: RadarDimension?,
    val frames: List<RadarFrame>,
    val initialFrame: Int
)

internal class RadarRepository {
    private val api = Retrofit.Builder()
        .baseUrl(KNMI_WMS_BASE)
        .build()
        .create(KnmiRadarWms::class.java)

    private val requestMutex = Mutex()
    private var lastRequestStartedAt = 0L

    suspend fun discover(): RadarConfig = pacedRequest {
        val xml = api.capabilities().use { it.string() }
        val layers = parseLayers(xml)
        val layer = layers.maxByOrNull(::layerScore)
            ?.takeIf { layerScore(it) > 0 }
            ?: layers.singleOrNull()
            ?: throw IOException("KNMI WMS geeft geen herkenbare radarlaag terug.")

        val timeline = layer.dimensions.values
            .filter { it.values.size > 1 && !it.name.equals("reference_time", ignoreCase = true) }
            .maxWithOrNull(compareBy<RadarDimension>({ dimensionPriority(it.name) }, { it.values.size }))
        val frames = timeline?.values?.mapIndexed { index, value -> RadarFrame(value, frameLabel(timeline, value, index)) }
            ?: listOf(RadarFrame(null, "Actueel"))
        val initialFrame = timeline?.let { initialFrameIndex(it) }?.coerceIn(frames.indices) ?: 0
        RadarConfig(layer, timeline, frames, initialFrame)
    }

    suspend fun loadImage(config: RadarConfig, frameIndex: Int): Bitmap = pacedRequest {
        val selected = config.frames.getOrNull(frameIndex) ?: config.frames.first()
        val params = linkedMapOf(
            "DATASET" to KNMI_DATASET,
            "SERVICE" to "WMS",
            "REQUEST" to "GetMap",
            "VERSION" to "1.1.1",
            "LAYERS" to config.layer.name,
            "STYLES" to (config.layer.styleName ?: ""),
            "SRS" to "EPSG:4326",
            "BBOX" to "2.0,49.8,8.0,54.5",
            "WIDTH" to "1000",
            "HEIGHT" to "760",
            "FORMAT" to "image/png",
            "TRANSPARENT" to "true"
        )
        config.layer.dimensions.values.forEach { dimension ->
            val value = if (config.timeline?.name.equals(dimension.name, ignoreCase = true)) {
                selected.value
            } else {
                dimension.defaultValue ?: dimension.values.lastOrNull()
            }
            if (!value.isNullOrBlank()) {
                val key = if (dimension.name.equals("time", ignoreCase = true)) "TIME" else "DIM_${dimension.name}"
                params[key] = value
            }
        }

        api.getMap(params).use { response ->
            val contentType = response.contentType()?.toString().orEmpty()
            val bytes = response.bytes()
            if (!contentType.startsWith("image/")) {
                val preview = bytes.decodeToString().take(180)
                throw IOException("KNMI gaf geen kaartafbeelding terug (${contentType.ifBlank { "onbekend formaat" }}). ${preview}")
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IOException("De radarafbeelding kon niet worden gelezen.")
        }
    }

    private suspend fun <T> pacedRequest(block: suspend () -> T): T = requestMutex.withLock {
        val elapsed = SystemClock.elapsedRealtime() - lastRequestStartedAt
        if (lastRequestStartedAt > 0L && elapsed < 1_100L) delay(1_100L - elapsed)
        lastRequestStartedAt = SystemClock.elapsedRealtime()
        block()
    }

    private fun parseLayers(xml: String): List<RadarLayer> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(xml))
        }
        val stack = mutableListOf<LayerBuilder>()
        val layers = mutableListOf<RadarLayer>()
        var styleDepth = 0
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "Layer" -> stack.add(LayerBuilder(stack.lastOrNull()?.dimensions.orEmpty()))
                    "Style" -> if (stack.isNotEmpty()) styleDepth++
                    "Name" -> if (stack.isNotEmpty()) {
                        val value = parser.nextText().trim()
                        if (styleDepth > 0) {
                            if (stack.last().styleName == null) stack.last().styleName = value
                        } else {
                            stack.last().name = value
                        }
                    }
                    "Title" -> if (stack.isNotEmpty() && styleDepth == 0) stack.last().title = parser.nextText().trim()
                    "Dimension", "Extent" -> if (stack.isNotEmpty()) {
                        val name = parser.getAttributeValue(null, "name")
                        if (!name.isNullOrBlank()) {
                            val default = parser.getAttributeValue(null, "default")
                            val values = expandDimension(parser.nextText().trim())
                            stack.last().dimensions[name.lowercase()] = RadarDimension(name, default, values)
                        }
                    }
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "Style" -> if (styleDepth > 0) styleDepth--
                    "Layer" -> if (stack.isNotEmpty()) {
                        val completed = stack.removeAt(stack.lastIndex)
                        if (completed.name.isNotBlank()) {
                            layers += RadarLayer(completed.name, completed.title.ifBlank { completed.name }, completed.dimensions.toMap(), completed.styleName)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return layers
    }

    private class LayerBuilder(parentDimensions: Map<String, RadarDimension>) {
        var name: String = ""
        var title: String = ""
        var styleName: String? = null
        val dimensions = parentDimensions.toMutableMap()
    }

    private fun layerScore(layer: RadarLayer): Int {
        val text = "${layer.name} ${layer.title}".lowercase()
        var score = 0
        if ("precip" in text || "rain" in text || "neerslag" in text) score += 4
        if ("radar" in text) score += 3
        if ("forecast" in text || "nowcast" in text || "verwach" in text) score += 5
        if ("archive" in text || "histor" in text) score -= 8
        return score
    }

    private fun dimensionPriority(name: String): Int = when (name.lowercase()) {
        "time" -> 5
        "leadtime", "lead_time", "forecast_time", "step", "forecast_period" -> 4
        else -> 1
    }

    private fun expandDimension(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        if (raw.contains(',')) return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val parts = raw.split('/')
        if (parts.size == 3) {
            val start = parseInstant(parts[0]) ?: return listOf(raw)
            val end = parseInstant(parts[1]) ?: return listOf(raw)
            val step = runCatching { Duration.parse(parts[2]) }.getOrNull()
                ?: return listOf(raw)
            if (step.isZero || step.isNegative) return listOf(raw)

            val values = mutableListOf<String>()
            var current: Instant = start
            while (!current.isAfter(end) && values.size < 500) {
                values += current.toString()
                current = current.plus(step)
            }
            if (values.isNotEmpty()) return values
        }
        return listOf(raw)
    }

    private fun initialFrameIndex(dimension: RadarDimension): Int {
        dimension.defaultValue?.let { default ->
            dimension.values.indexOf(default).takeIf { it >= 0 }?.let { return it }
        }
        if (dimension.name.equals("time", ignoreCase = true)) {
            val now = Instant.now()
            val parsed = dimension.values.mapIndexedNotNull { index, value -> parseInstant(value)?.let { index to it } }
            if (parsed.isNotEmpty()) return parsed.minBy { (_, instant) -> kotlin.math.abs(Duration.between(now, instant).toMillis()) }.first
        }
        return 0
    }

    private fun frameLabel(dimension: RadarDimension, value: String, index: Int): String {
        val instant = parseInstant(value)
        if (instant != null) {
            val minutes = Duration.between(Instant.now(), instant).toMinutes()
            return when {
                kotlin.math.abs(minutes) <= 2 -> "Nu"
                minutes > 0 -> "+$minutes min"
                else -> instant.atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
            }
        }
        val duration = runCatching { Duration.parse(value) }.getOrNull()
        if (duration != null) return if (duration.toMinutes() == 0L) "Nu" else "+${duration.toMinutes()} min"
        val numeric = value.toLongOrNull()
        if (numeric != null) return if (numeric == 0L) "Nu" else "+$numeric min"
        if (dimension.values.size == 25) return if (index == 0) "Nu" else "+${index * 5} min"
        return "Stap ${index + 1}"
    }

    private fun parseInstant(value: String): Instant? {
        return runCatching { Instant.parse(value) }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(value).toInstant(ZoneOffset.UTC) }.getOrNull()
    }
}
