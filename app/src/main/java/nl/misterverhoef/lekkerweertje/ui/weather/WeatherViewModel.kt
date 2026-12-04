package nl.misterverhoef.lekkerweertje.ui.weather

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import nl.misterverhoef.lekkerweertje.data.weather.ForecastResponse
import nl.misterverhoef.lekkerweertje.data.weather.WeatherRepository
import nl.misterverhoef.lekkerweertje.data.weather.forecastCacheKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class LatestForecastRequest {
    private var generation = 0

    fun begin(): Int = ++generation

    fun isCurrent(requestId: Int): Boolean = requestId == generation
}

internal class LatestModelRequest {
    private var generation = 0

    fun begin(): Int = ++generation

    fun invalidate() {
        generation++
    }

    fun isCurrent(requestId: Int): Boolean = requestId == generation
}

internal fun shouldRefreshModelsAfterLocationRefresh(
    previousLatitude: Double,
    previousLongitude: Double,
    newLatitude: Double,
    newLongitude: Double,
    hasExistingModelState: Boolean
): Boolean {
    if (!hasExistingModelState) return true
    // Match the forecast cache's coordinate precision so sub-meter GPS jitter
    // does not trigger redundant model requests for the same cache entry.
    return forecastCacheKey(previousLatitude, previousLongitude, null) !=
        forecastCacheKey(newLatitude, newLongitude, null)
}

data class ModelForecast(
    val id: String,
    val title: String,
    val description: String,
    val forecast: ForecastResponse? = null,
    val error: String? = null,
    val usingCache: Boolean = false,
    val updatedAtMillis: Long? = null,
    val selected: Boolean = true
)

data class WeatherUiState(
    val loading: Boolean = true,
    val forecast: ForecastResponse? = null,
    val error: String? = null,
    val locationLabel: String = "Utrecht, NL",
    val modelsLoading: Boolean = false,
    val models: List<ModelForecast> = emptyList(),
    val usingCache: Boolean = false,
    val lastUpdatedMillis: Long? = null
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = WeatherRepository(application)
    private val modelPreferences = application.getSharedPreferences("weather_model_preferences", Application.MODE_PRIVATE)
    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()
    private var latitude = 52.0907
    private var longitude = 5.1214
    private val latestForecastRequest = LatestForecastRequest()
    private val latestModelRequest = LatestModelRequest()
    private var forecastRefreshJob: Job? = null
    private var modelRefreshJob: Job? = null

    private val modelCatalog = listOf(
        Triple("knmi_harmonie_arome_netherlands", "KNMI HARMONIE", "Nederland · hoge resolutie"),
        Triple("icon_eu", "DWD ICON-EU", "Europees regionaal model"),
        Triple("ecmwf_ifs025", "ECMWF IFS", "Europees weermodel · 0,25°"),
        Triple("ncep_gfs_global", "NOAA GFS", "Wereldwijd model · circa 13 km · 6-uurlijkse runs")
    )

    private fun persistSelectedModelIds(selected: Set<String>) {
        modelPreferences.edit().apply {
            modelCatalog.forEach { (id, _, _) -> putBoolean(id, id in selected) }
        }.apply()
    }

    private fun selectedModelIds(): Set<String> {
        val availableIds = modelCatalog.map { it.first }
        val selection = readModelPreferenceSelection(modelPreferences.all, availableIds)
        if (selection.requiresRepair) persistSelectedModelIds(selection.selectedIds)
        return selection.selectedIds
    }

    fun setModelEnabled(id: String, enabled: Boolean) {
        val selected = updateSelectedModelIds(
            current = _state.value.models.filter { it.selected }.map { it.id }.toSet().ifEmpty { selectedModelIds() },
            modelId = id,
            enabled = enabled,
            availableModelIds = modelCatalog.map { it.first }.toSet()
        )
        persistSelectedModelIds(selected)
        _state.value = _state.value.copy(models = _state.value.models.map { it.copy(selected = it.id in selected) })
        refreshModels()
    }

    fun refresh(latitude: Double = this.latitude, longitude: Double = this.longitude, label: String = _state.value.locationLabel) {
        val previousLatitude = this.latitude
        val previousLongitude = this.longitude
        val previousState = _state.value
        val refreshModelsForLocation = shouldRefreshModelsAfterLocationRefresh(
            previousLatitude = previousLatitude,
            previousLongitude = previousLongitude,
            newLatitude = latitude,
            newLongitude = longitude,
            hasExistingModelState = previousState.models.isNotEmpty()
        )
        if (refreshModelsForLocation) {
            // Invalidate the previous location's model response before any cache I/O can suspend.
            latestModelRequest.invalidate()
            modelRefreshJob?.cancel()
        }
        this.latitude = latitude
        this.longitude = longitude
        val requestId = latestForecastRequest.begin()
        forecastRefreshJob?.cancel()
        forecastRefreshJob = viewModelScope.launch {
            val cachedMain = repository.cached(latitude, longitude)
            val cachedModels = if (refreshModelsForLocation) modelCatalog.map { (id, title, description) ->
                val cached = repository.cached(latitude, longitude, id)
                ModelForecast(id, title, description, cached?.forecast, usingCache = cached != null, updatedAtMillis = cached?.savedAtMillis, selected = id in selectedModelIds())
            } else previousState.models
            if (!latestForecastRequest.isCurrent(requestId)) return@launch
            _state.value = WeatherUiState(
                loading = true,
                forecast = cachedMain?.forecast,
                locationLabel = label,
                modelsLoading = refreshModelsForLocation || previousState.modelsLoading,
                models = cachedModels,
                usingCache = cachedMain != null,
                lastUpdatedMillis = cachedMain?.savedAtMillis
            )
            if (refreshModelsForLocation) refreshModels()
            try {
                val result = repository.load(latitude, longitude)
                if (!latestForecastRequest.isCurrent(requestId)) return@launch
                _state.value = _state.value.copy(
                    loading = false,
                    forecast = result,
                    error = null,
                    usingCache = false,
                    lastUpdatedMillis = System.currentTimeMillis()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (latestForecastRequest.isCurrent(requestId)) {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = e.localizedMessage ?: "Verbinding maken is niet gelukt.",
                        usingCache = cachedMain != null,
                        lastUpdatedMillis = cachedMain?.savedAtMillis
                    )
                }
            }
        }
    }

    fun refreshSelectedModels() = refreshModels()

    private fun refreshModels() {
        val requestId = latestModelRequest.begin()
        val requestLatitude = latitude
        val requestLongitude = longitude
        modelRefreshJob?.cancel()
        modelRefreshJob = viewModelScope.launch {
            val selectedIds = selectedModelIds()
            val cachedModels = modelCatalog.map { (id, title, description) ->
                val cached = repository.cached(requestLatitude, requestLongitude, id)
                ModelForecast(id, title, description, cached?.forecast, usingCache = cached != null, updatedAtMillis = cached?.savedAtMillis, selected = id in selectedIds)
            }
            if (!latestModelRequest.isCurrent(requestId)) return@launch
            _state.value = _state.value.copy(modelsLoading = true, models = cachedModels)
            val jobs = modelCatalog.map { (id, title, description) ->
                async {
                    val cached = cachedModels.first { it.id == id }
                    if (id !in selectedIds) return@async cached
                    try {
                        val result = repository.loadModel(requestLatitude, requestLongitude, id)
                        ModelForecast(id, title, description, result, updatedAtMillis = System.currentTimeMillis(), selected = true)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        cached.copy(error = e.localizedMessage ?: "Model niet beschikbaar", selected = true)
                    }
                }
            }
            try {
                val updated = jobs.awaitAll()
                if (latestModelRequest.isCurrent(requestId)) {
                    _state.value = _state.value.copy(modelsLoading = false, models = updated)
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }
}
