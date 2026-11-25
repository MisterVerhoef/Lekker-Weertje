package nl.misterverhoef.lekkerweertje.ui.weather

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import nl.misterverhoef.lekkerweertje.data.weather.ForecastResponse
import nl.misterverhoef.lekkerweertje.data.weather.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ModelForecast(
    val id: String,
    val title: String,
    val description: String,
    val forecast: ForecastResponse? = null,
    val error: String? = null,
    val usingCache: Boolean = false,
    val updatedAtMillis: Long? = null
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
    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()
    private var latitude = 52.0907
    private var longitude = 5.1214

    private val modelCatalog = listOf(
        Triple("knmi_harmonie_arome_netherlands", "KNMI HARMONIE", "Nederland · hoge resolutie"),
        Triple("icon_eu", "DWD ICON-EU", "Europees regionaal model"),
        Triple("ecmwf_ifs025", "ECMWF IFS", "Europees weermodel · 0,25°"),
        Triple("ncep_gfs_global", "NOAA GFS", "Wereldwijd model · circa 13 km · 6-uurlijkse runs")
    )

    fun refresh(latitude: Double = this.latitude, longitude: Double = this.longitude, label: String = _state.value.locationLabel) {
        this.latitude = latitude
        this.longitude = longitude
        viewModelScope.launch {
            val cachedMain = repository.cached(latitude, longitude)
            val cachedModels = modelCatalog.map { (id, title, description) ->
                val cached = repository.cached(latitude, longitude, id)
                ModelForecast(id, title, description, cached?.forecast, usingCache = cached != null, updatedAtMillis = cached?.savedAtMillis)
            }
            _state.value = WeatherUiState(
                loading = true,
                forecast = cachedMain?.forecast,
                locationLabel = label,
                modelsLoading = true,
                models = cachedModels,
                usingCache = cachedMain != null,
                lastUpdatedMillis = cachedMain?.savedAtMillis
            )

            val modelJobs = modelCatalog.map { (id, title, description) -> async {
                try {
                    val result = repository.loadModel(latitude, longitude, id)
                    ModelForecast(id, title, description, result, updatedAtMillis = System.currentTimeMillis())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val cached = repository.cached(latitude, longitude, id)
                    ModelForecast(
                        id, title, description, cached?.forecast,
                        error = e.localizedMessage ?: "Model niet beschikbaar",
                        usingCache = cached != null,
                        updatedAtMillis = cached?.savedAtMillis
                    )
                }
            } }

            try {
                val result = repository.load(latitude, longitude)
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
                _state.value = _state.value.copy(
                    loading = false,
                    error = e.localizedMessage ?: "Verbinding maken is niet gelukt.",
                    usingCache = cachedMain != null,
                    lastUpdatedMillis = cachedMain?.savedAtMillis
                )
            }

            _state.value = _state.value.copy(modelsLoading = false, models = modelJobs.awaitAll())
        }
    }
}
