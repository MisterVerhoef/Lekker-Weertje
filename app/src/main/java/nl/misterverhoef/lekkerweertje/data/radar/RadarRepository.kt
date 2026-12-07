package nl.misterverhoef.lekkerweertje.data.radar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Context
import nl.misterverhoef.lekkerweertje.data.radar.KnmiApiKeyVault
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
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.QueryMap
import okhttp3.ResponseBody

private const val KNMI_DATASET = "nl_rdr_data_rtcor_5m_1.0"
private const val KNMI_WMS_BASE = "https://anonymous.api.dataplatform.knmi.nl/"
private const val KNMI_AUTH_HOST = "api.dataplatform.knmi.nl"
private const val RADAR_WMS_STYLE = RadarParsing.preferredRealtimeStyle
private const val RADAR_IMAGE_WIDTH = 1000
private const val RADAR_IMAGE_HEIGHT = 652

private interface KnmiRadarWms {
    @GET("wms/adaguc-server")
    suspend fun capabilities(
        @Query("DATASET") dataset: String = KNMI_DATASET,
        @Query("SERVICE") service: String = "WMS",
        @Query("REQUEST") request: String = "GetCapabilities",
        @Query("VERSION") version: String = "1.1.1"
    ): Response<ResponseBody>

    @GET("wms/adaguc-server")
    suspend fun getMap(@QueryMap parameters: Map<String, String>): Response<ResponseBody>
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

internal class RadarRepository(context: Context) {
    private val api = Retrofit.Builder()
        .client(OkHttpClient.Builder().addInterceptor { chain ->
            val apiKey = KnmiApiKeyVault.get(context)
            val original = chain.request()
            val builder = original.newBuilder()
                .header("User-Agent", "LekkerWeertje-Android (KNMI WMS client)")
            if (!apiKey.isNullOrBlank()) {
                builder.url(original.url.newBuilder().host(KNMI_AUTH_HOST).build())
                    .header("Authorization", apiKey)
            }
            chain.proceed(builder.build())
        }.build())
        .baseUrl(KNMI_WMS_BASE)
        .build()
        .create(KnmiRadarWms::class.java)

    private val requestMutex = Mutex()
    private var lastRequestStartedAt = 0L

    suspend fun discover(): RadarConfig = pacedRequest {
        val xml = readWmsResponse(api.capabilities(), "GetCapabilities").decodeToString()
        val layers = parseLayers(xml)
        // Use the proven operational precipitation product for the live radar screen.
        // Forecast/nowcast layers remain separate and must not outrank observations.
        val layer = layers.firstOrNull {
            it.name.equals("precipitation_real_time", ignoreCase = true)
        } ?: layers.maxByOrNull(::layerScore)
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
            "STYLES" to RADAR_WMS_STYLE,
            "SRS" to "EPSG:4326",
            "BBOX" to "0,48.895305,10.856454,55.973601",
            "WIDTH" to RADAR_IMAGE_WIDTH.toString(),
            "HEIGHT" to RADAR_IMAGE_HEIGHT.toString(),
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

        val response = api.getMap(params)
        val contentType = response.body()?.contentType()?.toString().orEmpty()
        val bytes = readWmsResponse(response, "GetMap")
        if (!contentType.startsWith("image/")) {
            val preview = bytes.decodeToString().take(180)
            throw IOException("KNMI gaf geen kaartafbeelding terug (${contentType.ifBlank { "onbekend formaat" }}). ${preview}")
        }
        // 500x326 is ample for the phone radar panel and halves bitmap memory.
        // Buffering all 25 KNMI steps then stays near 16 MiB instead of ~65 MiB.
        val options = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw IOException("KNMI WMS GetMap gaf geen geldige radarafbeelding terug.")
    }

    private fun readWmsResponse(response: Response<ResponseBody>, operation: String): ByteArray {
        if (!response.isSuccessful) {
            val detail = response.errorBody()?.use { it.string() }.orEmpty()
            throw IOException(RadarParsing.httpError(operation, response.code(), detail))
        }
        return response.body()?.use { it.bytes() }
            ?: throw IOException("KNMI WMS $operation gaf een lege response (HTTP ${response.code()}).")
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
                            stack.last().dimensions[RadarParsing.dimensionKey(name)] = RadarDimension(name, default, values)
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

    private fun layerScore(layer: RadarLayer) = RadarParsing.layerScore(layer)
    private fun dimensionPriority(name: String) = RadarParsing.dimensionPriority(name)
    private fun expandDimension(raw: String) = RadarParsing.expandDimension(raw)
    private fun initialFrameIndex(dimension: RadarDimension) = RadarParsing.initialFrameIndex(dimension)
    private fun frameLabel(dimension: RadarDimension, value: String, index: Int) = RadarParsing.frameLabel(dimension, value, index)
    private fun parseInstant(value: String) = RadarParsing.parseInstant(value)

}
