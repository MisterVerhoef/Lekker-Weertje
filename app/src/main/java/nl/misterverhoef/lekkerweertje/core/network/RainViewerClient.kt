package nl.misterverhoef.lekkerweertje.core.network

import kotlinx.serialization.Serializable
import nl.misterverhoef.lekkerweertje.core.domain.RadarFrame
import nl.misterverhoef.lekkerweertje.core.domain.RadarTimeline
import okhttp3.OkHttpClient

interface RadarDataProvider {
    suspend fun fetchRadarTimeline(): RadarTimeline
}

class RainViewerClient(
    private val httpClient: OkHttpClient
) : RadarDataProvider {

    private val json = NetworkConfig.json

    override suspend fun fetchRadarTimeline(): RadarTimeline {
        val body = httpClient.getBodyString("https://api.rainviewer.com/public/weather-maps.json")
        val dto = json.decodeFromString<RainViewerMapsDto>(body)
        val pastFrames = dto.radar?.past.orEmpty().map {
            RadarFrame(timestampSec = it.time, path = it.path, isNowcast = false)
        }
        val nowcastFrames = dto.radar?.nowcast.orEmpty().map {
            RadarFrame(timestampSec = it.time, path = it.path, isNowcast = true)
        }
        return RadarTimeline(
            host = dto.host.ifBlank { "https://tilecache.rainviewer.com" },
            generatedEpochSec = dto.generated,
            frames = pastFrames + nowcastFrames,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
    }

    companion object {
        fun buildRadarTileUrl(
            host: String,
            framePath: String,
            z: Int,
            x: Int,
            y: Int,
            colorScheme: Int = 2,
            smooth: Int = 1,
            snow: Int = 1
        ): String {
            val safeZoom = z.coerceIn(1, 7)
            return "$host$framePath/256/$safeZoom/$x/$y/$colorScheme/${smooth}_${snow}.png"
        }

        fun buildBaseMapTileUrl(z: Int, x: Int, y: Int): String {
            return "https://tile.openstreetmap.org/$z/$x/$y.png"
        }
    }
}

@Serializable
private data class RainViewerMapsDto(
    val generated: Long = 0L,
    val host: String = "https://tilecache.rainviewer.com",
    val radar: RainViewerRadarDto? = null
)

@Serializable
private data class RainViewerRadarDto(
    val past: List<RainViewerFrameDto> = emptyList(),
    val nowcast: List<RainViewerFrameDto> = emptyList()
)

@Serializable
private data class RainViewerFrameDto(
    val time: Long,
    val path: String
)
