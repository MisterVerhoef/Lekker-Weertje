package nl.misterverhoef.lekkerweertje.feature.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.data.WeatherRepository
import nl.misterverhoef.lekkerweertje.core.domain.ModelComparisonSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.ModelParameter
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.WeatherModelId

data class ModelsUiState(
    val activeLocation: SavedLocation = LocationRepository.DEFAULT_UTRECHT,
    val snapshot: ModelComparisonSnapshot? = null,
    val selectedDayOffset: Int = 0,
    val selectedHour: Int = 12,
    val selectedParameter: ModelParameter = ModelParameter.TEMPERATURE,
    val enabledModels: Set<WeatherModelId> = WeatherModelId.entries.toSet(),
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ModelsViewModel(
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository
) : ViewModel() {

    private val _selectedDayOffset = MutableStateFlow(0)
    private val _selectedHour = MutableStateFlow(12)
    private val _selectedParameter = MutableStateFlow(ModelParameter.TEMPERATURE)
    private val _enabledModels = MutableStateFlow(WeatherModelId.entries.toSet())
    private val _isLoading = MutableStateFlow(false)
    private val _isOffline = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val cachedModelsFlow = locationRepository.activeLocation
        .distinctUntilChanged { a, b -> a.id == b.id }
        .flatMapLatest { loc -> weatherRepository.observeCachedModels(loc.id) }

    val uiState: StateFlow<ModelsUiState> = combine(
        combine(
            locationRepository.activeLocation,
            cachedModelsFlow,
            _selectedDayOffset,
            _selectedHour,
            _selectedParameter
        ) { loc, snap, day, hour, param ->
            FilterTuple(loc, snap, day, hour, param)
        },
        combine(
            _enabledModels,
            _isLoading,
            _isOffline,
            _errorMessage
        ) { enabled, loading, offline, err ->
            StatusTuple(enabled, loading, offline, err)
        }
    ) { filter, status ->
        ModelsUiState(
            activeLocation = filter.location,
            snapshot = filter.snapshot,
            selectedDayOffset = filter.dayOffset,
            selectedHour = filter.hour,
            selectedParameter = filter.parameter,
            enabledModels = status.enabledModels,
            isLoading = status.isLoading && filter.snapshot == null,
            isOffline = status.isOffline,
            errorMessage = status.errorMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ModelsUiState())

    init {
        viewModelScope.launch {
            locationRepository.activeLocation
                .distinctUntilChanged { a, b -> a.id == b.id && a.latitude == b.latitude && a.longitude == b.longitude }
                .collectLatest { loc ->
                    refreshModels(loc)
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            refreshModels(uiState.value.activeLocation)
        }
    }

    private suspend fun refreshModels(location: SavedLocation) {
        _isLoading.value = true
        _errorMessage.value = null
        val result = weatherRepository.refreshModels(location)
        result.onSuccess {
            _isOffline.value = false
            _errorMessage.value = null
        }.onFailure { err ->
            _isOffline.value = true
            _errorMessage.value = "Kon modelruns niet ophalen (${err.message ?: "geen verbinding"})."
        }
        _isLoading.value = false
    }

    fun selectDayOffset(offset: Int) {
        _selectedDayOffset.value = offset.coerceIn(0, 5)
    }

    fun selectHour(hour: Int) {
        _selectedHour.value = hour.coerceIn(0, 23)
    }

    fun selectParameter(parameter: ModelParameter) {
        _selectedParameter.value = parameter
    }

    fun toggleModel(modelId: WeatherModelId) {
        _enabledModels.update { current ->
            if (modelId in current && current.size > 1) current - modelId
            else current + modelId
        }
    }
}

private data class FilterTuple(
    val location: SavedLocation,
    val snapshot: ModelComparisonSnapshot?,
    val dayOffset: Int,
    val hour: Int,
    val parameter: ModelParameter
)

private data class StatusTuple(
    val enabledModels: Set<WeatherModelId>,
    val isLoading: Boolean,
    val isOffline: Boolean,
    val errorMessage: String?
)
