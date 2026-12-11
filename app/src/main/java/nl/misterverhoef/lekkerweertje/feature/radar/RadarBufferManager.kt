package nl.misterverhoef.lekkerweertje.feature.radar

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil.ImageLoader
import coil.disk.DiskCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import nl.misterverhoef.lekkerweertje.core.domain.RadarFrame
import nl.misterverhoef.lekkerweertje.core.domain.RadarSource
import nl.misterverhoef.lekkerweertje.core.domain.RadarTimeline
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.network.KnmiWmsClient
import nl.misterverhoef.lekkerweertje.core.network.RainViewerClient
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

data class RadarTileCoord(
    val z: Int,
    val x: Int,
    val y: Int,
    val drawX: Int
)

data class RadarViewport(
    val zoom: Int,
    val minTx: Int,
    val maxTx: Int,
    val minTy: Int,
    val maxTy: Int,
    val tiles: List<RadarTileCoord>
) {
    val spanX: Int get() = (maxTx - minTx + 1).coerceAtLeast(1)
    val spanY: Int get() = (maxTy - minTy + 1).coerceAtLeast(1)
    val key: String get() = "$zoom:$minTx..$maxTx:$minTy..$maxTy"

    /**
     * Compact composite resolution for KNMI single-BBOX WMS GetMap requests (max 640px wide).
     */
    fun wmsCompositeSizePx(): Pair<Int, Int> {
        val baseW = spanX * 224
        val baseH = spanY * 224
        val scale = minOf(1.0, 640.0 / maxOf(baseW, baseH).toDouble())
        val w = (baseW * scale).toInt().coerceIn(256, 640)
        val h = (baseH * scale).toInt().coerceIn(256, 640)
        return w to h
    }

    companion object {
        fun compute(
            centerLat: Double,
            centerLon: Double,
            zoom: Int,
            widthPx: Float,
            heightPx: Float,
            tileSizePx: Float
        ): RadarViewport {
            val (centerTileX, centerTileY) = radarLatLonToTileDouble(centerLat, centerLon, zoom)
            val tileCount = 1 shl zoom
            val minTx = floor(centerTileX - (widthPx / 2f) / tileSizePx).toInt()
            val maxTx = ceil(centerTileX + (widthPx / 2f) / tileSizePx).toInt() - 1
            val minTy = floor(centerTileY - (heightPx / 2f) / tileSizePx).toInt().coerceAtLeast(0)
            val maxTy = (ceil(centerTileY + (heightPx / 2f) / tileSizePx).toInt() - 1).coerceAtMost(tileCount - 1)

            val tiles = buildList {
                for (tx in minTx..maxTx) {
                    for (ty in minTy..maxTy) {
                        val wrappedX = ((tx % tileCount) + tileCount) % tileCount
                        add(RadarTileCoord(zoom, wrappedX, ty, tx))
                    }
                }
            }
            return RadarViewport(
                zoom = zoom,
                minTx = minTx,
                maxTx = maxTx,
                minTy = minTy,
                maxTy = maxTy,
                tiles = tiles
            )
        }

        /**
         * Predicts the default phone viewport around [location] for silent startup pre-warming.
         */
        fun estimateForLocation(location: SavedLocation, source: RadarSource): RadarViewport {
            val zoom = if (source == RadarSource.KNMI_WMS) 7 else 6
            // Standard phone radar container is ~360dp x 360dp => ~1.4 x 1.4 tiles around center
            return compute(
                centerLat = location.latitude,
                centerLon = location.longitude,
                zoom = zoom,
                widthPx = 380f,
                heightPx = 360f,
                tileSizePx = 256f
            )
        }
    }
}

data class RadarBufferSnapshot(
    val viewportKey: String = "",
    val source: RadarSource? = null,
    val totalFrames: Int = 0,
    val readyFrameIndices: Set<Int> = emptySet(),
    val isBuffering: Boolean = false,
    val cacheGeneration: Long = 0L
) {
    val readyCount: Int get() = readyFrameIndices.size
    val isPlayable: Boolean get() = totalFrames > 1 && readyFrameIndices.size >= 2
    val isFullyBuffered: Boolean get() = totalFrames > 0 && readyFrameIndices.size >= totalFrames
}

/**
 * Pure, testable priority ordering & adaptive playback stepping for progressive radar buffering.
 */
object RadarFramePriorityOrderer {

    /**
     * Orders all frame indices so the user gets an instant active frame (Wave 0),
     * immediate forward nowcast + recent past neighbors (Wave 1), and the rest of the
     * full timeline streamed outward with zero missing/duplicate indices (Wave 2).
     */
    fun orderIndices(totalFrames: Int, activeIndex: Int): List<Int> {
        if (totalFrames <= 0) return emptyList()
        val safeActive = activeIndex.coerceIn(0, totalFrames - 1)
        val ordered = LinkedHashSet<Int>(totalFrames)

        // Wave 0: active frame first
        ordered.add(safeActive)

        // Wave 1: immediate forward nowcast (next 5) + recent past (prev 2)
        for (offset in 1..5) {
            if (safeActive + offset < totalFrames) ordered.add(safeActive + offset)
        }
        for (offset in 1..2) {
            if (safeActive - offset >= 0) ordered.add(safeActive - offset)
        }

        // Wave 2: remaining frames expanding outward from active frame (forward favored)
        var step = 3
        while (ordered.size < totalFrames) {
            val forward = safeActive + step + 3
            val backward = safeActive - step
            if (forward < totalFrames) ordered.add(forward)
            if (backward >= 0) ordered.add(backward)
            step++
            if (step > totalFrames + 10) break
        }
        for (i in 0 until totalFrames) {
            ordered.add(i)
        }
        return ordered.toList()
    }

    /**
     * Picks the next frame to display during streaming playback while remaining frames are still loading.
     * Cycles smoothly across currently buffered frames without blinking onto unloaded frames.
     */
    fun nextBufferedFrameIndex(
        currentIndex: Int,
        totalFrames: Int,
        readyFrameIndices: Set<Int>
    ): Int {
        if (totalFrames <= 1) return 0
        if (readyFrameIndices.size >= totalFrames || readyFrameIndices.size < 2) {
            return (currentIndex + 1) % totalFrames
        }
        val sortedReady = readyFrameIndices.filter { it in 0 until totalFrames }.sorted()
        if (sortedReady.size < 2) return (currentIndex + 1) % totalFrames
        val nextHigher = sortedReady.firstOrNull { it > currentIndex }
        return nextHigher ?: sortedReady.first()
    }
}

/**
 * App-wide persistent radar tile & overlay buffer manager living in [AppContainer].
 * - Survives tab switches with a memory-bounded LRU ImageBitmap cache (~48 MB) + 64 MB DiskCache
 * - Uses single-BBOX composite requests for KNMI WMS (6x fewer HTTP requests!)
 * - Streams RainViewer & KNMI frames via a sliding-window Semaphore pool (no chunk barriers)
 * - Supports silent startup pre-warming of key frames and instant frame promotion on scrub
 */
class RadarBufferManager(
    private val appContext: Context,
    okHttpClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val imageLoader: ImageLoader = ImageLoader.Builder(appContext)
        .okHttpClient(okHttpClient)
        .diskCache {
            DiskCache.Builder()
                .directory(File(appContext.cacheDir, "radar_tile_cache"))
                .maxSizeBytes(64L * 1024L * 1024L)
                .build()
        }
        .crossfade(false)
        .build()

    // Bounded in-memory LRU cache (~48 MB) surviving tab switches
    private val bitmapCache = object : LruCache<String, ImageBitmap>(48 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // Kilobytes (ARGB_8888 = 4 bytes/px)
            return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
        }
    }

    // Deduplicate concurrent network fetches for the same URL
    private val inFlightKeys = ConcurrentHashMap<String, Boolean>()
    private val networkSemaphore = Semaphore(12)

    private var activeBufferJob: Job? = null
    private var prewarmJob: Job? = null
    private var currentTimeline: RadarTimeline? = null
    private var currentViewport: RadarViewport? = null

    private val _bufferState = MutableStateFlow(RadarBufferSnapshot())
    val bufferState: StateFlow<RadarBufferSnapshot> = _bufferState.asStateFlow()

    fun getBaseTile(z: Int, x: Int, y: Int): ImageBitmap? =
        bitmapCache.get(baseTileKey(z, x, y))

    fun getKnmiOverlay(timeline: RadarTimeline, frame: RadarFrame, viewport: RadarViewport): ImageBitmap? =
        bitmapCache.get(knmiCompositeKey(timeline, frame, viewport))

    fun getRainViewerTile(timeline: RadarTimeline, frame: RadarFrame, tile: RadarTileCoord): ImageBitmap? =
        bitmapCache.get(rainViewerTileKey(timeline, frame, tile))

    fun isFrameReady(timeline: RadarTimeline, frame: RadarFrame, viewport: RadarViewport): Boolean {
        return when (timeline.source) {
            RadarSource.KNMI_WMS ->
                bitmapCache.get(knmiCompositeKey(timeline, frame, viewport)) != null
            RadarSource.RAINVIEWER ->
                viewport.tiles.isNotEmpty() && viewport.tiles.all { tile ->
                    bitmapCache.get(rainViewerTileKey(timeline, frame, tile)) != null
                }
        }
    }

    /**
     * Silently pre-warms basemap tiles + first 6 priority frames for the active city on app launch.
     */
    fun prewarmForLocation(
        timeline: RadarTimeline,
        location: SavedLocation,
        activeIndex: Int,
        maxFrames: Int = 6
    ) {
        if (timeline.frames.isEmpty()) return
        // Do not compete with an active user-opened Radar screen buffer
        if (activeBufferJob?.isActive == true) return

        val viewport = RadarViewport.estimateForLocation(location, timeline.source)
        prewarmJob?.cancel()
        prewarmJob = scope.launch {
            loadBasemapTiles(viewport)
            val priorityIndices = RadarFramePriorityOrderer
                .orderIndices(timeline.frames.size, activeIndex)
                .take(maxFrames)

            // Active frame first, then remaining 5 in parallel
            priorityIndices.firstOrNull()?.let { firstIdx ->
                fetchFrameForViewport(timeline, timeline.frames[firstIdx], viewport)
            }
            coroutineScope {
                priorityIndices.drop(1).map { idx ->
                    async {
                        fetchFrameForViewport(timeline, timeline.frames[idx], viewport)
                    }
                }.awaitAll()
            }
            bumpCacheGeneration()
        }
    }

    /**
     * Streams the full radar timeline for the active visible viewport with sliding-window parallelism:
     * Wave 0 (active frame alone) -> Wave 1 & Wave 2 (continuous semaphore pool, zero batch stalls).
     */
    fun startBuffering(
        timeline: RadarTimeline,
        viewport: RadarViewport,
        activeIndex: Int
    ) {
        currentTimeline = timeline
        currentViewport = viewport
        prewarmJob?.cancel()
        activeBufferJob?.cancel()

        val initialReady = computeReadyIndices(timeline, viewport)
        _bufferState.update {
            it.copy(
                viewportKey = viewport.key,
                source = timeline.source,
                totalFrames = timeline.frames.size,
                readyFrameIndices = initialReady,
                isBuffering = initialReady.size < timeline.frames.size
            )
        }

        // Launch basemap fetch immediately alongside radar frames
        scope.launch {
            loadBasemapTiles(viewport)
        }

        if (timeline.frames.isEmpty()) return

        activeBufferJob = scope.launch {
            val priorityOrder = RadarFramePriorityOrderer.orderIndices(timeline.frames.size, activeIndex)

            // Wave 0: Fetch the active frame first with zero contention so map appears in < 1s
            val firstIdx = priorityOrder.firstOrNull()
            if (firstIdx != null && firstIdx !in initialReady) {
                fetchFrameForViewport(timeline, timeline.frames[firstIdx], viewport)
                publishFrameReady(timeline, viewport, firstIdx)
            }

            // Wave 1 + Wave 2: Stream ALL remaining frames through sliding Semaphore(12) pool
            val remaining = priorityOrder.drop(1).filter { !isFrameReady(timeline, timeline.frames[it], viewport) }
            coroutineScope {
                remaining.map { idx ->
                    async {
                        fetchFrameForViewport(timeline, timeline.frames[idx], viewport)
                        publishFrameReady(timeline, viewport, idx)
                    }
                }.awaitAll()
            }

            val finalReady = computeReadyIndices(timeline, viewport)
            _bufferState.update {
                if (it.viewportKey == viewport.key) {
                    it.copy(
                        readyFrameIndices = finalReady,
                        isBuffering = false,
                        cacheGeneration = it.cacheGeneration + 1L
                    )
                } else {
                    it
                }
            }
        }
    }

    /**
     * Immediately promotes a manually scrubbed frame to highest priority if not yet cached.
     */
    fun prioritizeFrame(index: Int) {
        val timeline = currentTimeline ?: return
        val viewport = currentViewport ?: return
        val frame = timeline.frames.getOrNull(index) ?: return
        if (isFrameReady(timeline, frame, viewport)) return

        scope.launch {
            fetchFrameForViewport(timeline, frame, viewport)
            publishFrameReady(timeline, viewport, index)
        }
    }

    fun loadBasemapForViewport(viewport: RadarViewport) {
        scope.launch {
            loadBasemapTiles(viewport)
        }
    }

    private suspend fun loadBasemapTiles(viewport: RadarViewport) {
        val missing = viewport.tiles.filter { bitmapCache.get(baseTileKey(it.z, it.x, it.y)) == null }
        if (missing.isEmpty()) return
        coroutineScope {
            missing.map { tile ->
                async {
                    val key = baseTileKey(tile.z, tile.x, tile.y)
                    val url = RainViewerClient.buildBaseMapTileUrl(tile.z, tile.x, tile.y)
                    fetchAndCacheBitmap(key, url)
                }
            }.awaitAll()
        }
        bumpCacheGeneration()
    }

    private suspend fun fetchFrameForViewport(
        timeline: RadarTimeline,
        frame: RadarFrame,
        viewport: RadarViewport
    ) {
        when (timeline.source) {
            RadarSource.KNMI_WMS -> {
                val key = knmiCompositeKey(timeline, frame, viewport)
                if (bitmapCache.get(key) != null) return
                val (w, h) = viewport.wmsCompositeSizePx()
                val url = KnmiWmsClient.buildWmsViewportUrl(
                    dataset = timeline.wmsDataset,
                    layer = timeline.wmsLayer,
                    timeIso = frame.wmsTimeIso,
                    z = viewport.zoom,
                    minTx = viewport.minTx,
                    maxTx = viewport.maxTx,
                    minTy = viewport.minTy,
                    maxTy = viewport.maxTy,
                    widthPx = w,
                    heightPx = h
                )
                fetchAndCacheBitmap(key, url)
            }

            RadarSource.RAINVIEWER -> {
                coroutineScope {
                    viewport.tiles.map { tile ->
                        async {
                            val key = rainViewerTileKey(timeline, frame, tile)
                            if (bitmapCache.get(key) == null) {
                                val url = RainViewerClient.buildRadarTileUrl(
                                    host = timeline.host,
                                    framePath = frame.path,
                                    z = tile.z,
                                    x = tile.x,
                                    y = tile.y
                                )
                                fetchAndCacheBitmap(key, url)
                            }
                        }
                    }.awaitAll()
                }
            }
        }
    }

    private suspend fun fetchAndCacheBitmap(cacheKey: String, url: String) {
        if (bitmapCache.get(cacheKey) != null) return
        if (inFlightKeys.putIfAbsent(cacheKey, true) != null) return
        try {
            val bmp = networkSemaphore.withPermit {
                decodeBitmap(url)
            }
            if (bmp != null) {
                bitmapCache.put(cacheKey, bmp)
            }
        } finally {
            inFlightKeys.remove(cacheKey)
        }
    }

    private suspend fun decodeBitmap(url: String): ImageBitmap? = runCatching {
        val request = ImageRequest.Builder(appContext)
            .data(url)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
        val result = imageLoader.execute(request)
        if (result is SuccessResult) {
            (result.drawable as? BitmapDrawable)?.bitmap?.asImageBitmap()
        } else {
            null
        }
    }.getOrNull()

    private fun publishFrameReady(timeline: RadarTimeline, viewport: RadarViewport, frameIndex: Int) {
        val frame = timeline.frames.getOrNull(frameIndex) ?: return
        val readyNow = isFrameReady(timeline, frame, viewport)
        _bufferState.update { state ->
            if (state.viewportKey != viewport.key) return@update state
            val updatedSet = if (readyNow) state.readyFrameIndices + frameIndex else state.readyFrameIndices
            state.copy(
                readyFrameIndices = updatedSet,
                isBuffering = updatedSet.size < timeline.frames.size,
                cacheGeneration = state.cacheGeneration + 1L
            )
        }
    }

    private fun computeReadyIndices(timeline: RadarTimeline, viewport: RadarViewport): Set<Int> {
        val ready = mutableSetOf<Int>()
        timeline.frames.forEachIndexed { idx, frame ->
            if (isFrameReady(timeline, frame, viewport)) {
                ready.add(idx)
            }
        }
        return ready
    }

    private fun bumpCacheGeneration() {
        _bufferState.update { it.copy(cacheGeneration = it.cacheGeneration + 1L) }
    }

    private fun baseTileKey(z: Int, x: Int, y: Int): String = "base/$z/$x/$y"

    private fun knmiCompositeKey(
        timeline: RadarTimeline,
        frame: RadarFrame,
        viewport: RadarViewport
    ): String = "knmi_bbox/${timeline.wmsLayer}/${frame.path}/${viewport.key}"

    private fun rainViewerTileKey(
        timeline: RadarTimeline,
        frame: RadarFrame,
        tile: RadarTileCoord
    ): String = "rv/${frame.path}/${tile.z}/${tile.x}/${tile.y}"
}

internal fun radarLatLonToTileDouble(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val x = (lon + 180.0) / 360.0 * n
    val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x to y
}

internal fun radarTileDoubleToLatLon(tileX: Double, tileY: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val lon = tileX / n * 360.0 - 180.0
    val latRad = atan(sinh(PI * (1.0 - 2.0 * tileY / n)))
    val lat = Math.toDegrees(latRad)
    return lat to lon
}
