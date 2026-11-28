package nl.misterverhoef.lekkerweertje.ui.locations
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.misterverhoef.lekkerweertje.data.locations.GeoPlace
import nl.misterverhoef.lekkerweertje.data.locations.LocationRepository

data class LocationPickerUiState(
    val searching: Boolean = false,
    val results: List<GeoPlace> = emptyList(),
    val favorites: List<GeoPlace> = emptyList(),
    val error: String? = null,
    val lastQuery: String? = null
)
internal class LatestLocationSearchRequest {
    private var generation = 0

    fun begin(): Int = ++generation

    fun isCurrent(requestId: Int): Boolean = requestId == generation
}

class LocationViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LocationRepository(application)
    private val _state = MutableStateFlow(LocationPickerUiState(favorites = repository.savedPlaces()))
    val state: StateFlow<LocationPickerUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    private val latestSearchRequest = LatestLocationSearchRequest()

    fun search(query: String) {
        val term = query.trim()
        val requestId = latestSearchRequest.begin()
        searchJob?.cancel()
        if (term.length < 2) {
            _state.value = _state.value.copy(searching = false, results = emptyList(),
                error = "Voer minimaal twee tekens in.", lastQuery = term)
            return
        }
        _state.value = _state.value.copy(searching = true, results = emptyList(), error = null, lastQuery = term)
        searchJob = viewModelScope.launch {
            try {
                val found = repository.search(term)
                if (latestSearchRequest.isCurrent(requestId)) {
                    _state.value = _state.value.copy(searching = false, results = found, error = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (latestSearchRequest.isCurrent(requestId)) {
                    _state.value = _state.value.copy(searching = false, results = emptyList(),
                        error = "Locaties zoeken is niet gelukt. Controleer je verbinding en probeer opnieuw.")
                }
            }
        }
    }

    fun toggleFavorite(place: GeoPlace) {
        val current = _state.value.favorites
        val key = place.favoriteKey()
        val updated = if (current.any { it.favoriteKey() == key }) current.filterNot { it.favoriteKey() == key }
            else (listOf(place) + current).take(20)
        repository.savePlaces(updated)
        _state.value = _state.value.copy(favorites = updated)
    }

    fun removeFavorite(place: GeoPlace) {
        val updated = _state.value.favorites.filterNot { it.favoriteKey() == place.favoriteKey() }
        repository.savePlaces(updated)
        _state.value = _state.value.copy(favorites = updated)
    }
}
