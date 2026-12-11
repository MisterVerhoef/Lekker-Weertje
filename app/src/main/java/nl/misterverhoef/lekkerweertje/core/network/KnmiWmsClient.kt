package nl.misterverhoef.lekkerweertje.core.network

import nl.misterverhoef.lekkerweertje.core.domain.RadarFrame
import nl.misterverhoef.lekkerweertje.core.domain.RadarSource
import nl.misterverhoef.lekkerweertje.core.domain.RadarTimeline
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.time.Duration
import java.time.Instant
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.pow

interface KnmiWmsRadarProvider {
    suspend fun fetchKnmiRadarTimeline(): RadarTimeline
}

class KnmiWmsClient(
    private val httpClient: OkHttpClient
) : KnmiWmsRadarProvider {

    override suspend fun fetchKnmiRadarTimeline(): RadarTimeline {
        if (!KnmiSecrets.hasWmsKey) {
            throw IllegalStateException("KNMI WMS API key is niet ingesteld.")
        }

        val url = WMS_BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("DATASET", DEFAULT_DATASET)
            .addQueryParameter("SERVICE", "WMS")
            .addQueryParameter("VERSION", "1.3.0")
            .addQueryParameter("REQUEST", "GetCapabilities")
            .build()
            .toString()

        val xml = httpClient.getBodyString(url, mapOf("Authorization" to KnmiSecrets.wmsApiKey))
        return KnmiWmsCapabilitiesParser.parseCapabilities(
            xml = xml,
            dataset = DEFAULT_DATASET,
            nowEpochSec = Instant.now().epochSecond
        )
    }

    companion object {
        const val WMS_BASE_URL = "https://api.dataplatform.knmi.nl/wms/adaguc-server"
        const val DEFAULT_DATASET = "radar_forecast_2.0"
        private const val ORIGIN_SHIFT_METERS = 20037508.342789244

        /**
         * Builds an EPSG:3857 Web Mercator WMS GetMap tile URL aligned pixel-for-pixel
         * with standard slippy map tile coordinates (z, x, y).
         */
        fun buildWmsTileUrl(
            dataset: String,
            layer: String,
            timeIso: String,
            z: Int,
            x: Int,
            y: Int
        ): String {
            val n = 2.0.pow(z)
            val tileMeters = (2.0 * ORIGIN_SHIFT_METERS) / n
            val minX = -ORIGIN_SHIFT_METERS + x * tileMeters
            val maxX = -ORIGIN_SHIFT_METERS + (x + 1) * tileMeters
            val maxY = ORIGIN_SHIFT_METERS - y * tileMeters
            val minY = ORIGIN_SHIFT_METERS - (y + 1) * tileMeters
            val bbox = String.format(Locale.US, "%.2f,%.2f,%.2f,%.2f", minX, minY, maxX, maxY)

            return WMS_BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("DATASET", dataset.ifBlank { DEFAULT_DATASET })
                .addQueryParameter("SERVICE", "WMS")
                .addQueryParameter("VERSION", "1.3.0")
                .addQueryParameter("REQUEST", "GetMap")
                .addQueryParameter("LAYERS", layer)
                .addQueryParameter("STYLES", "")
                .addQueryParameter("CRS", "EPSG:3857")
                .addQueryParameter("BBOX", bbox)
                .addQueryParameter("WIDTH", "256")
                .addQueryParameter("HEIGHT", "256")
                .addQueryParameter("FORMAT", "image/png")
                .addQueryParameter("TRANSPARENT", "TRUE")
                .apply {
                    if (timeIso.isNotBlank()) addQueryParameter("TIME", timeIso)
                }
                .build()
                .toString()
        }

        /**
         * Builds ONE composite EPSG:3857 Web Mercator WMS GetMap request spanning an entire
         * visible tile range [minTx..maxTx, minTy..maxTy]. Cuts KNMI WMS calls by ~6x per frame
         * while aligning pixel-for-pixel with the OSM Web Mercator basemap.
         */
        fun buildWmsViewportUrl(
            dataset: String,
            layer: String,
            timeIso: String,
            z: Int,
            minTx: Int,
            maxTx: Int,
            minTy: Int,
            maxTy: Int,
            widthPx: Int,
            heightPx: Int
        ): String {
            val n = 2.0.pow(z)
            val tileMeters = (2.0 * ORIGIN_SHIFT_METERS) / n
            val minX = -ORIGIN_SHIFT_METERS + minTx * tileMeters
            val maxX = -ORIGIN_SHIFT_METERS + (maxTx + 1) * tileMeters
            val maxY = ORIGIN_SHIFT_METERS - minTy * tileMeters
            val minY = ORIGIN_SHIFT_METERS - (maxTy + 1) * tileMeters
            val bbox = String.format(Locale.US, "%.2f,%.2f,%.2f,%.2f", minX, minY, maxX, maxY)

            val safeW = widthPx.coerceIn(256, 768)
            val safeH = heightPx.coerceIn(256, 768)

            return WMS_BASE_URL.toHttpUrl().newBuilder()
                .addQueryParameter("DATASET", dataset.ifBlank { DEFAULT_DATASET })
                .addQueryParameter("SERVICE", "WMS")
                .addQueryParameter("VERSION", "1.3.0")
                .addQueryParameter("REQUEST", "GetMap")
                .addQueryParameter("LAYERS", layer)
                .addQueryParameter("STYLES", "")
                .addQueryParameter("CRS", "EPSG:3857")
                .addQueryParameter("BBOX", bbox)
                .addQueryParameter("WIDTH", safeW.toString())
                .addQueryParameter("HEIGHT", safeH.toString())
                .addQueryParameter("FORMAT", "image/png")
                .addQueryParameter("TRANSPARENT", "TRUE")
                .apply {
                    if (timeIso.isNotBlank()) addQueryParameter("TIME", timeIso)
                }
                .build()
                .toString()
        }
    }
}

/**
 * XXE-safe pure Kotlin XML parser for KNMI ADAGUC WMS GetCapabilities documents.
 * Dynamically discovers the precipitation layer name and expands ISO-8601 time dimensions.
 */
object KnmiWmsCapabilitiesParser {

    fun parseCapabilities(
        xml: String,
        dataset: String,
        nowEpochSec: Long
    ): RadarTimeline {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            isExpandEntityReferences = false
        }

        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val layerNodes = doc.getElementsByTagNameNS("*", "Layer")

        var selectedLayerName = ""
        var rawTimeSpec = ""

        for (i in 0 until layerNodes.length) {
            val layerEl = layerNodes.item(i) as? Element ?: continue
            val directName = directChildText(layerEl, "Name")
            if (directName.isBlank()) continue

            val timeDim = findTimeDimension(layerEl)
            val isPreferred = directName.lowercase(Locale.ROOT).let {
                "precip" in it || "rain" in it || "radar" in it || "forecast" in it || "nowcast" in it
            }

            if (selectedLayerName.isBlank() || (isPreferred && timeDim.isNotBlank())) {
                selectedLayerName = directName
                if (timeDim.isNotBlank()) rawTimeSpec = timeDim
                if (isPreferred && timeDim.isNotBlank()) break
            }
        }

        if (selectedLayerName.isBlank()) {
            throw IllegalStateException("Geen geschikte KNMI WMS radarlaag gevonden in GetCapabilities.")
        }

        val timeStrings = expandTimeDimension(rawTimeSpec)
        val frames = timeStrings
            .mapNotNull { iso ->
                val epoch = runCatching { Instant.parse(iso).epochSecond }.getOrNull() ?: return@mapNotNull null
                RadarFrame(
                    timestampSec = epoch,
                    path = "knmi_${selectedLayerName}_$epoch",
                    isNowcast = epoch > nowEpochSec,
                    wmsTimeIso = iso
                )
            }
            .sortedBy { it.timestampSec }
            .let { list -> selectLatestWindow(list, nowEpochSec) }

        return RadarTimeline(
            source = RadarSource.KNMI_WMS,
            host = KnmiWmsClient.WMS_BASE_URL,
            wmsDataset = dataset,
            wmsLayer = selectedLayerName,
            generatedEpochSec = nowEpochSec,
            frames = frames,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
    }

    private const val MAX_TIMELINE_FRAMES = 25
    private const val MAX_INTERVAL_STEPS = 120L

    private fun selectLatestWindow(frames: List<RadarFrame>, nowEpochSec: Long): List<RadarFrame> {
        if (frames.size <= MAX_TIMELINE_FRAMES) return frames
        // Normal KNMI radar_forecast_2.0 ends at ~now + 2h: take the latest 25 frames (current + 2h nowcast).
        if (frames.last().timestampSec <= nowEpochSec + 3L * 3600L) {
            return frames.takeLast(MAX_TIMELINE_FRAMES)
        }
        // Fallback if a WMS layer advertises a much longer future horizon: anchor around now (-30m .. forward).
        val anchorStart = frames.indexOfFirst { it.timestampSec >= nowEpochSec - 1800L }
            .takeIf { it >= 0 }
            ?: (frames.size - MAX_TIMELINE_FRAMES)
        return frames.drop(anchorStart).take(MAX_TIMELINE_FRAMES)
    }

    internal fun expandTimeDimension(spec: String): List<String> {
        if (spec.isBlank()) return emptyList()
        val result = mutableListOf<String>()
        spec.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
            if (token.contains("/")) {
                val parts = token.split("/")
                if (parts.size == 3) {
                    val start = runCatching { Instant.parse(parts[0]) }.getOrNull()
                    val end = runCatching { Instant.parse(parts[1]) }.getOrNull()
                    val step = runCatching { Duration.parse(parts[2]) }.getOrNull()
                    if (start != null && end != null && step != null && !step.isZero && !step.isNegative) {
                        val totalMs = Duration.between(start, end).toMillis()
                        val stepMs = step.toMillis()
                        if (totalMs >= 0L && stepMs > 0L) {
                            val totalSteps = totalMs / stepMs
                            val firstStep = maxOf(0L, totalSteps - (MAX_INTERVAL_STEPS - 1L))
                            for (k in firstStep..totalSteps) {
                                result += start.plusMillis(k * stepMs).toString()
                            }
                        }
                    }
                }
            } else {
                result += token
            }
        }
        return result.distinct()
    }

    private fun directChildText(parent: Element, localName: String): String {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            val name = node.localName ?: node.nodeName
            if (name == localName) {
                return node.textContent?.trim().orEmpty()
            }
        }
        return ""
    }

    private fun findTimeDimension(layerEl: Element): String {
        val dims = layerEl.getElementsByTagNameNS("*", "Dimension")
        for (i in 0 until dims.length) {
            val dim = dims.item(i) as? Element ?: continue
            if (dim.getAttribute("name").equals("time", ignoreCase = true)) {
                val text = dim.textContent?.trim().orEmpty()
                if (text.isNotEmpty()) return text
            }
        }
        return ""
    }
}
