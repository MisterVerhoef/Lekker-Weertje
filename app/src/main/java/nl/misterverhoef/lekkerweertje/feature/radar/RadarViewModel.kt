package nl.misterverhoef.lekkerweertje.feature.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.data.RadarRepository
import nl.misterverhoef.lekkerweertje.core.domain.RadarSource
import nl.misterverhoef.lekkerweertje.core.domain.RadarTimeline
import nl.misterverhoef.lekkerweertje.core.network.KnmiSecrets

enum class RadarPlaybackSpeed(
    val multiplier: Float,
    val label: String,
    val frameDelayMs: Long,
    val loopPauseMs: Long
) {
    SLOW(0.5f, "0.5×", 860L, 1450L),
    NORMAL(1.0f, "1×", 460L, 1000L),
    FAST(2.0f, "2×", 230L, 620L);

    fun next(): RadarPlaybackSpeed = when (this) {
        SLOW -> NORMAL
        NORMAL -> FAST
        FAST -> SLOW
    }
}

data class RadarUiState(
    val selectedSource: RadarSource = if (KnmiSecrets.hasWmsKey) RadarSource.KNMI_WMS else RadarSource.RAINVIEWER,
    val isKnmiWmsConfigured: Boolean = KnmiSecrets.hasWmsKey,
    val timeline: RadarTimeline? = null,
    val selectedFrameIndex: Int = 0,
    val isPlaying: Boolean = false,
    val playbackSpeed: RadarPlaybackSpeed = RadarPlaybackSpeed.NORMAL,
    val isLoading: Boolean = true,
    val fallbackNotice: String? = null,
    val errorMessage: String? = null,
    val bufferSnapshot: RadarBufferSnapshot = RadarBufferSnapshot()
)

class RadarViewModel(
    private val radarRepository: RadarRepository,
    private val locationRepository: LocationRepository,
    private val bufferManager: RadarBufferManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(RadarUiState())
    val uiState: StateFlow<RadarUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null

    init {
        // Observe app-wide radar buffer readiness & cache invalidations
        viewModelScope.launch {
            bufferManager.bufferState.collect { snapshot ->
                _uiState.update { it.copy(bufferSnapshot = snapshot) }
            }
        }

        // Silent startup pre-warm: fetch timeline + first 6 frames for active location in background
        viewModelScope.launch {
            delay(450L) // Let Weather tab render first with full priority
            refreshTimeline(prewarmOnSuccess = true)
        }

        // When user switches active location on Weather tab, quietly pre-warm key frames if timeline exists
        viewModelScope.launch {
            locationRepository.activeLocation
                .distinctUntilChanged { a, b -> a.id == b.id }
                .collectLatest { loc ->
                    val state = _uiState.value
                    val timeline = state.timeline ?: return@collectLatest
                    bufferManager.prewarmForLocation(
                        timeline = timeline,
                        location = loc,
                        activeIndex = state.selectedFrameIndex,
                        maxFrames = 6
                    )
                }
        }
    }

    fun selectSource(source: RadarSource) {
        if (source == RadarSource.KNMI_WMS && !KnmiSecrets.hasWmsKey) return
        if (source == _uiState.value.selectedSource && _uiState.value.timeline != null) return
        pausePlayback()
        _uiState.update {
            it.copy(
                selectedSource = source,
                timeline = null,
                selectedFrameIndex = 0,
                fallbackNotice = null,
                errorMessage = null
            )
        }
        refreshTimeline(prewarmOnSuccess = false)
    }

    fun refreshTimeline(prewarmOnSuccess: Boolean = false) {
        val targetSource = _uiState.value.selectedSource
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.timeline == null, errorMessage = null, fallbackNotice = null) }
            val result = radarRepository.fetchTimeline(targetSource)
            result.onSuccess { timeline ->
                applyLoadedTimeline(timeline, notice = null, prewarm = prewarmOnSuccess)
            }.onFailure { err ->
                // Automatic graceful fallback from KNMI WMS to RainViewer if KNMI WMS fails
                if (targetSource == RadarSource.KNMI_WMS) {
                    val fallback = radarRepository.fetchTimeline(RadarSource.RAINVIEWER)
                    fallback.onSuccess { rvTimeline ->
                        applyLoadedTimeline(
                            rvTimeline,
                            notice = "KNMI WMS tijdelijk niet bereikbaar (${err.message ?: "fout"}); RainViewer actief.",
                            prewarm = prewarmOnSuccess
                        )
                        return@launch
                    }
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Kon radartijdlijn niet ophalen."
                    )
                }
            }
        }
    }

    private suspend fun applyLoadedTimeline(
        timeline: RadarTimeline,
        notice: String?,
        prewarm: Boolean
    ) {
        val latestPastIndex = timeline.frames.indexOfLast { !it.isNowcast }
            .takeIf { it >= 0 } ?: 0
        _uiState.update {
            it.copy(
                selectedSource = timeline.source,
                timeline = timeline,
                selectedFrameIndex = latestPastIndex,
                isLoading = false,
                fallbackNotice = notice,
                errorMessage = null
            )
        }
        if (prewarm) {
            val activeLoc = runCatching { locationRepository.activeLocation.first() }.getOrNull()
            if (activeLoc != null) {
                bufferManager.prewarmForLocation(
                    timeline = timeline,
                    location = activeLoc,
                    activeIndex = latestPastIndex,
                    maxFrames = 6
                )
            }
        }
    }

    fun selectFrame(index: Int) {
        val frames = _uiState.value.timeline?.frames.orEmpty()
        if (frames.isEmpty()) return
        val clamped = index.coerceIn(0, frames.lastIndex)
        _uiState.update { it.copy(selectedFrameIndex = clamped) }
        bufferManager.prioritizeFrame(clamped)
    }

    fun togglePlayback() {
        if (_uiState.value.isPlaying) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    fun cyclePlaybackSpeed() {
        _uiState.update { it.copy(playbackSpeed = it.playbackSpeed.next()) }
    }

    fun setPlaybackSpeed(speed: RadarPlaybackSpeed) {
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun jumpToNowFrame() {
        val frames = _uiState.value.timeline?.frames.orEmpty()
        if (frames.isEmpty()) return
        val nowIdx = frames.indexOfLast { !it.isNowcast }.takeIf { it >= 0 } ?: 0
        selectFrame(nowIdx)
    }

    fun pausePlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlaying = false) }
    }

    private fun startPlayback() {
        val frames = _uiState.value.timeline?.frames.orEmpty()
        if (frames.size < 2) return
        playbackJob?.cancel()
        _uiState.update { it.copy(isPlaying = true) }
        playbackJob = viewModelScope.launch {
            while (isActive) {
                val state = _uiState.value
                val count = state.timeline?.frames?.size ?: 0
                if (count < 2) {
                    _uiState.update { it.copy(isPlaying = false) }
                    break
                }
                val readySet = state.bufferSnapshot.readyFrameIndices
                val sortedReady = if (readySet.size >= 2) readySet.sorted() else null
                val loopEndIdx = sortedReady?.lastOrNull() ?: (count - 1)
                val stepDelayMs = if (state.selectedFrameIndex >= loopEndIdx) {
                    state.playbackSpeed.loopPauseMs
                } else {
                    state.playbackSpeed.frameDelayMs
                }
                delay(stepDelayMs)

                _uiState.update { current ->
                    val frameCount = current.timeline?.frames?.size ?: 0
                    if (frameCount < 2) {
                        current.copy(isPlaying = false)
                    } else {
                        val nextIdx = RadarFramePriorityOrderer.nextBufferedFrameIndex(
                            currentIndex = current.selectedFrameIndex,
                            totalFrames = frameCount,
                            readyFrameIndices = current.bufferSnapshot.readyFrameIndices
                        )
                        current.copy(selectedFrameIndex = nextIdx)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        playbackJob?.cancel()
        super.onCleared()
    }
}
