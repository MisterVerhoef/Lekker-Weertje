package nl.misterverhoef.lekkerweertje.ui.radar

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.data.radar.RadarConfig
import nl.misterverhoef.lekkerweertje.data.radar.RadarRepository

data class RadarUiState(
    val loading: Boolean = true,
    val image: ImageBitmap? = null,
    val error: String? = null,
    val layerTitle: String = "KNMI radar",
    val frames: List<String> = listOf("Actueel"),
    val frameIndex: Int = 0,
    val updatedAt: String? = null
)

class RadarViewModel : ViewModel() {
    private val repository = RadarRepository()
    private var config: RadarConfig? = null
    private val _state = kotlinx.coroutines.flow.MutableStateFlow(RadarUiState())
    val state = _state

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val firstLoad = config == null
                val radarConfig = config ?: repository.discover().also { config = it }
                val selectedIndex = if (firstLoad) radarConfig.initialFrame else _state.value.frameIndex
                val safeIndex = selectedIndex.coerceIn(radarConfig.frames.indices)
                val map = repository.loadImage(radarConfig, safeIndex)
                _state.value = _state.value.copy(
                    loading = false,
                    image = map.asImageBitmap(),
                    error = null,
                    layerTitle = radarConfig.layer.title,
                    frames = radarConfig.frames.map { it.label },
                    frameIndex = safeIndex,
                    updatedAt = LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.value = _state.value.copy(loading = false, error = error.message ?: "Radar ophalen is niet gelukt.")
            }
        }
    }

    fun selectFrame(index: Int) {
        val radarConfig = config ?: return
        val safeIndex = index.coerceIn(radarConfig.frames.indices)
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val map = repository.loadImage(radarConfig, safeIndex)
                _state.value = _state.value.copy(
                    loading = false,
                    image = map.asImageBitmap(),
                    error = null,
                    frameIndex = safeIndex,
                    updatedAt = LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.value = _state.value.copy(loading = false, error = error.message ?: "Radarframe laden is niet gelukt.")
            }
        }
    }

    fun nextFrame() {
        val current = _state.value.frameIndex
        val count = config?.frames?.size ?: 0
        if (count > 1) selectFrame((current + 1) % count)
    }
}
