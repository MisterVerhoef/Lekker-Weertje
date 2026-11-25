package nl.misterverhoef.lekkerweertje.ui.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import nl.misterverhoef.lekkerweertje.data.weather.ForecastResponse
import nl.misterverhoef.lekkerweertje.data.weather.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WeatherUiState(
    val loading: Boolean = true,
    val forecast: ForecastResponse? = null,
    val error: String? = null,
    val locationLabel: String = "Utrecht, NL"
)

class WeatherViewModel : ViewModel() {
    private val repository = WeatherRepository()
    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    // MVP uses a fixed location. Device location is planned as an explicit opt-in.
    fun refresh(latitude: Double = 52.0907, longitude: Double = 5.1214, label: String = "Utrecht, NL") {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, locationLabel = label)
            try {
                val result = repository.load(latitude, longitude)
                _state.value = WeatherUiState(loading = false, forecast = result, locationLabel = label)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.localizedMessage ?: "Verbinding maken is niet gelukt.")
            }
        }
    }
}
