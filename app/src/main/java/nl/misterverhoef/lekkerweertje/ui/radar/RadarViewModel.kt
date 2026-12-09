package nl.misterverhoef.lekkerweertje.ui.radar

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.data.radar.RadarConfig
import nl.misterverhoef.lekkerweertje.data.radar.RadarRepository

data class RadarUiState(
    val loading: Boolean = false,
    val image: ImageBitmap? = null,
    val error: String? = null,
    val layerTitle: String = "KNMI radar",
    val frames: List<String> = listOf("Actueel"),
    val frameIndex: Int = 0,
    val updatedAt: String? = null,
    val playbackLoading: Boolean = false,
    val playbackProgress: Int = 0,
    val playbackReady: Boolean = false
)

internal class LatestRadarRequest {
    private var generation = 0

    fun begin(): Int = ++generation

    fun isCurrent(requestId: Int): Boolean = requestId > 0 && requestId == generation
}

class RadarViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RadarRepository(application)
    private val latestRequest = LatestRadarRequest()
    private var config: RadarConfig? = null
    private var loadJob: Job? = null
    private var playbackJob: Job? = null
    private var playbackBitmaps: Array<Bitmap?> = emptyArray()
    private var playbackBuffer: RadarPlaybackBuffer? = null
    private val _state = kotlinx.coroutines.flow.MutableStateFlow(RadarUiState())
    val state = _state

    private fun startRequest(): Int {
        val requestId = latestRequest.begin()
        loadJob?.cancel()
        return requestId
    }

    fun refresh() {
        cancelPlaybackPreparation()
        val requestId = startRequest()
        _state.value = _state.value.copy(loading = true, error = null)
        loadJob = viewModelScope.launch {
            try {
                val firstLoad = config == null
                val radarConfig = config ?: repository.discover().also {
                    config = it
                    playbackBitmaps = arrayOfNulls(it.frames.size)
                    playbackBuffer = RadarPlaybackBuffer(it.frames.size)
                }
                if (!latestRequest.isCurrent(requestId)) return@launch
                val selectedIndex = if (firstLoad) radarConfig.initialFrame else _state.value.frameIndex
                val safeIndex = selectedIndex.coerceIn(radarConfig.frames.indices)
                val map = repository.loadImage(radarConfig, safeIndex)
                if (!latestRequest.isCurrent(requestId)) return@launch
                cacheFrame(safeIndex, map)
                _state.value = _state.value.copy(
                    loading = false,
                    image = map.asImageBitmap(),
                    error = null,
                    layerTitle = radarConfig.layer.title,
                    frames = radarConfig.frames.map { it.label },
                    frameIndex = safeIndex,
                    updatedAt = nowLabel(),
                    playbackProgress = playbackBuffer?.loadedCount ?: 0,
                    playbackReady = playbackBuffer?.isComplete == true
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (latestRequest.isCurrent(requestId)) {
                    _state.value = _state.value.copy(loading = false, error = error.message ?: "Radar ophalen is niet gelukt.")
                }
            }
        }
    }

    fun selectFrame(index: Int) {
        cancelPlaybackPreparation()
        val radarConfig = config ?: return
        val safeIndex = index.coerceIn(radarConfig.frames.indices)
        val requestId = startRequest()
        val cached = playbackBitmaps.getOrNull(safeIndex)
        if (cached != null) {
            _state.value = _state.value.copy(
                loading = false, image = cached.asImageBitmap(), error = null, frameIndex = safeIndex,
                updatedAt = nowLabel(), playbackProgress = playbackBuffer?.loadedCount ?: 0,
                playbackReady = playbackBuffer?.isComplete == true
            )
            return
        }
        _state.value = _state.value.copy(loading = true, error = null)
        loadJob = viewModelScope.launch {
            try {
                val map = repository.loadImage(radarConfig, safeIndex)
                if (!latestRequest.isCurrent(requestId)) return@launch
                cacheFrame(safeIndex, map)
                _state.value = _state.value.copy(
                    loading = false,
                    image = map.asImageBitmap(),
                    error = null,
                    frameIndex = safeIndex,
                    updatedAt = nowLabel(),
                    playbackProgress = playbackBuffer?.loadedCount ?: 0,
                    playbackReady = playbackBuffer?.isComplete == true
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (latestRequest.isCurrent(requestId)) {
                    _state.value = _state.value.copy(loading = false, error = error.message ?: "Radarframe laden is niet gelukt.")
                }
            }
        }
    }

    fun preparePlayback() {
        val radarConfig = config ?: return
        val buffer = playbackBuffer ?: RadarPlaybackBuffer(radarConfig.frames.size).also { playbackBuffer = it }
        if (playbackJob?.isActive == true) return
        if (buffer.isComplete) {
            _state.value = _state.value.copy(playbackLoading = false, playbackReady = true, playbackProgress = buffer.loadedCount)
            return
        }
        _state.value = _state.value.copy(playbackLoading = true, playbackReady = false, playbackProgress = buffer.loadedCount)
        playbackJob = viewModelScope.launch {
            try {
                for (index in radarConfig.frames.indices) {
                    if (playbackBitmaps[index] == null) {
                        val bitmap = repository.loadImage(radarConfig, index)
                        cacheFrame(index, bitmap)
                    }
                    _state.value = _state.value.copy(playbackProgress = buffer.loadedCount)
                }
                _state.value = _state.value.copy(playbackLoading = false, playbackReady = buffer.isComplete, playbackProgress = buffer.loadedCount)
            } catch (error: CancellationException) {
                _state.value = _state.value.copy(playbackLoading = false, playbackReady = buffer.isComplete, playbackProgress = buffer.loadedCount)
                throw error
            } catch (error: Exception) {
                _state.value = _state.value.copy(playbackLoading = false, playbackReady = buffer.isComplete, error = error.message ?: "Radarframes bufferen is niet gelukt.")
            }
        }
    }

    fun cancelPlaybackPreparation() {
        playbackJob?.cancel()
        playbackJob = null
        _state.value = _state.value.copy(playbackLoading = false)
    }

    private fun cacheFrame(index: Int, bitmap: Bitmap) {
        if (index !in playbackBitmaps.indices) return
        playbackBitmaps[index] = bitmap
        playbackBuffer?.markLoaded(index)
    }

    private fun nowLabel() = LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))

    fun nextFrame() {
        val current = _state.value.frameIndex
        val count = config?.frames?.size ?: 0
        if (count > 1) selectFrame((current + 1) % count)
    }
}
