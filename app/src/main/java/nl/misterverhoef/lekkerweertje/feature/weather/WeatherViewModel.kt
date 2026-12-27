package nl.misterverhoef.lekkerweertje.feature.weather

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.core.data.AlertsRepository
import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.data.WeatherRepository
import nl.misterverhoef.lekkerweertje.core.data.local.PreferencesStore
import nl.misterverhoef.lekkerweertje.core.domain.AlertsSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.OfficialAlertLocationMatcher
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreference
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit
import nl.misterverhoef.lekkerweertje.BuildConfig
import nl.misterverhoef.lekkerweertje.core.location.DeviceLocationProvider
import nl.misterverhoef.lekkerweertje.core.network.AppUpdateChecker
import nl.misterverhoef.lekkerweertje.core.network.AppUpdateUiState
import nl.misterverhoef.lekkerweertje.core.update.HybridUpdatePolicy
import nl.misterverhoef.lekkerweertje.core.update.HybridUpdateSummary
import nl.misterverhoef.lekkerweertje.core.update.PlayInAppUpdateController
import nl.misterverhoef.lekkerweertje.core.update.PlayUpdateState
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetSyncManager
import kotlinx.coroutines.flow.first

data class WeatherUiState(
    val activeLocation: SavedLocation = LocationRepository.DEFAULT_UTRECHT,
    val savedLocations: List<SavedLocation> = emptyList(),
    val snapshot: WeatherSnapshot? = null,
    val cachedSnapshotsByLocationId: Map<String, WeatherSnapshot> = emptyMap(),
    val activeCountryAlerts: AlertsSnapshot? = null,
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val preferences: UserPreferences = UserPreferences(),
    val cachedLocationsCount: Int = 0
) {
    /**
     * Ordered list of locations navigable by horizontal swipe on the Weather Home screen.
     * Always includes the active location alongside all favorite locations.
     */
    val pagerLocations: List<SavedLocation>
        get() {
            val favorites = savedLocations.filter { it.isFavorite }
            return when {
                favorites.isEmpty() -> listOf(activeLocation)
                favorites.any { it.id == activeLocation.id } -> favorites
                else -> listOf(activeLocation) + favorites
            }
        }
}

data class LocationSearchState(
    val query: String = "",
    val results: List<SavedLocation> = emptyList(),
    val isSearching: Boolean = false,
    val isLocatingGps: Boolean = false,
    val errorMessage: String? = null,
    val gpsStatusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainWeatherViewModel(
    private val appContext: Context,
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
    private val alertsRepository: AlertsRepository,
    private val preferencesStore: PreferencesStore,
    private val deviceLocationProvider: DeviceLocationProvider,
    private val appUpdateChecker: AppUpdateChecker,
    private val playInAppUpdateController: PlayInAppUpdateController
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    private val _isOffline = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _searchState = MutableStateFlow(LocationSearchState())
    val searchState: StateFlow<LocationSearchState> = _searchState.asStateFlow()

    private val _updateUiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateUiState: StateFlow<AppUpdateUiState> = _updateUiState.asStateFlow()

    val githubUpdateRepo: StateFlow<String> = preferencesStore.githubUpdateRepoFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            BuildConfig.GITHUB_UPDATE_REPO.ifBlank { "MisterVerhoef/Lekker-Weertje" }
        )

    val hybridUpdateSummary: StateFlow<HybridUpdateSummary> = combine(
        playInAppUpdateController.state,
        _updateUiState,
        preferencesStore.dismissedUpdateKeyFlow
    ) { playState, githubState, dismissedKey ->
        HybridUpdatePolicy.resolveSummary(
            playState = playState,
            githubState = githubState,
            dismissedUpdateKey = dismissedKey
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HybridUpdateSummary())

    val activeLocation: StateFlow<SavedLocation> = locationRepository.activeLocation
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocationRepository.DEFAULT_UTRECHT)

    val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val cachedWeatherFlow = locationRepository.activeLocation
        .distinctUntilChanged { a, b -> a.id == b.id }
        .flatMapLatest { loc -> weatherRepository.observeCachedWeather(loc.id) }

    private val cachedAlertsFlow = locationRepository.activeLocation
        .distinctUntilChanged { a, b -> a.countryCode == b.countryCode }
        .flatMapLatest { loc -> alertsRepository.observeCachedAlerts(loc.countryCode) }

    val uiState: StateFlow<WeatherUiState> = combine(
        combine(
            locationRepository.activeLocation,
            locationRepository.savedLocations,
            cachedWeatherFlow,
            cachedAlertsFlow,
            weatherRepository.observeAllCachedWeather()
        ) { active, saved, weather, alerts, allCached ->
            Quint(active, saved, weather, alerts, allCached)
        },
        combine(
            _isRefreshing,
            _isOffline,
            _errorMessage,
            preferencesStore.preferencesFlow,
            weatherRepository.observeCachedLocationCount()
        ) { refreshing, offline, error, prefs, cacheCount ->
            Quint(refreshing, offline, error, prefs, cacheCount)
        }
    ) { left, right ->
        WeatherUiState(
            activeLocation = left.first,
            savedLocations = left.second,
            snapshot = left.third,
            cachedSnapshotsByLocationId = left.fifth,
            activeCountryAlerts = OfficialAlertLocationMatcher.filterSnapshotForLocation(left.fourth, left.first),
            isRefreshing = right.first,
            isInitialLoading = left.third == null && right.first,
            isOffline = right.second,
            errorMessage = right.third,
            preferences = right.fourth,
            cachedLocationsCount = right.fifth
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeatherUiState())

    init {
        viewModelScope.launch {
            locationRepository.ensureDefaultLocations()
        }

        // Automatically refresh weather & country alerts when active location changes
        viewModelScope.launch {
            locationRepository.activeLocation
                .distinctUntilChanged { a, b -> a.id == b.id && a.latitude == b.latitude && a.longitude == b.longitude }
                .collectLatest { location ->
                    refreshForLocation(location)
                }
        }

        // Debounced live European location search
        viewModelScope.launch {
            _searchQuery
                .debounce(350L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    if (query.trim().length < 2) {
                        _searchState.update { it.copy(results = emptyList(), isSearching = false, errorMessage = null) }
                        return@collectLatest
                    }
                    _searchState.update { it.copy(isSearching = true, errorMessage = null) }
                    val res = locationRepository.searchEuropeanLocations(query)
                    res.onSuccess { list ->
                        _searchState.update { it.copy(results = list, isSearching = false, errorMessage = null) }
                    }.onFailure { err ->
                        _searchState.update {
                            it.copy(
                                isSearching = false,
                                errorMessage = err.message ?: "Kon locaties niet ophalen"
                            )
                        }
                    }
                }
        }

        // Quiet throttled hybrid update check on app startup
        checkForUpdatesOnLaunch()
    }

    fun refreshActiveLocation() {
        viewModelScope.launch {
            refreshForLocation(activeLocation.value)
        }
    }

    private suspend fun refreshForLocation(location: SavedLocation) {
        _isRefreshing.value = true
        _errorMessage.value = null

        val weatherResult = weatherRepository.refreshWeather(location)
        weatherResult.onSuccess {
            _isOffline.value = false
            _errorMessage.value = null
        }.onFailure { err ->
            _isOffline.value = true
            _errorMessage.value = "Kon live weerdata niet verversen (${err.message ?: "geen verbinding"})."
        }

        // Refresh country alerts independently so failures never block weather
        alertsRepository.refreshAlerts(location.countryCode)
        _isRefreshing.value = false
        WidgetSyncManager.updateAllWidgets(appContext)
    }

    fun selectSavedLocation(locationId: String) {
        viewModelScope.launch {
            locationRepository.setActiveLocation(locationId)
            WidgetSyncManager.updateAllWidgets(appContext)
        }
    }

    fun addAndSelectLocation(location: SavedLocation) {
        viewModelScope.launch {
            locationRepository.saveAndActivate(location)
            clearSearch()
            WidgetSyncManager.updateAllWidgets(appContext)
        }
    }

    fun addFavoriteAndSelectLocation(location: SavedLocation) {
        viewModelScope.launch {
            locationRepository.saveFavoriteAndActivate(location)
            clearSearch()
            WidgetSyncManager.updateAllWidgets(appContext)
        }
    }

    fun toggleFavorite(locationId: String, isFavorite: Boolean) {
        viewModelScope.launch {
            locationRepository.toggleFavorite(locationId, isFavorite)
            WidgetSyncManager.updateAllWidgets(appContext)
        }
    }

    fun deleteLocation(locationId: String) {
        viewModelScope.launch {
            locationRepository.deleteLocation(locationId)
            WidgetSyncManager.updateAllWidgets(appContext)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        _searchState.update { it.copy(query = query, gpsStatusMessage = null) }
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _searchState.value = LocationSearchState()
    }

    fun hasLocationPermission(): Boolean = deviceLocationProvider.hasLocationPermission()

    fun useOptInDeviceLocation(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _searchState.update { it.copy(isLocatingGps = true, gpsStatusMessage = null) }
            val result = deviceLocationProvider.fetchCurrentOptInLocation()
            result.onSuccess { gpsLocation ->
                locationRepository.saveAndActivate(gpsLocation)
                _searchState.update {
                    it.copy(
                        isLocatingGps = false,
                        gpsStatusMessage = "Locatie ingesteld op ${gpsLocation.displayTitle}"
                    )
                }
                onComplete()
            }.onFailure { err ->
                _searchState.update {
                    it.copy(
                        isLocatingGps = false,
                        gpsStatusMessage = err.message ?: "Locatiebepaling mislukt"
                    )
                }
            }
        }
    }

    fun onLocationPermissionDenied() {
        _searchState.update {
            it.copy(
                isLocatingGps = false,
                gpsStatusMessage = "Locatietoestemming geweigerd. Zoek handmatig een stad in Europa."
            )
        }
    }

    // Settings mutations
    fun setTemperatureUnit(unit: TemperatureUnit) = viewModelScope.launch {
        preferencesStore.setTemperatureUnit(unit)
        WidgetSyncManager.updateAllWidgets(appContext)
    }

    fun setWindUnit(unit: WindUnit) = viewModelScope.launch {
        preferencesStore.setWindUnit(unit)
        WidgetSyncManager.updateAllWidgets(appContext)
    }

    fun setPrecipitationUnit(unit: PrecipitationUnit) = viewModelScope.launch {
        preferencesStore.setPrecipitationUnit(unit)
        WidgetSyncManager.updateAllWidgets(appContext)
    }

    fun setThemePreference(theme: ThemePreference) = viewModelScope.launch {
        preferencesStore.setThemePreference(theme)
        WidgetSyncManager.updateAllWidgets(appContext)
    }

    fun setReducedMotion(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setReducedMotion(enabled)
    }

    fun setSeasonalEffectsEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesStore.setSeasonalEffectsEnabled(enabled)
    }

    fun setRadarOpacity(opacity: Float) = viewModelScope.launch {
        preferencesStore.setRadarOpacity(opacity)
    }

    fun clearOfflineCache() = viewModelScope.launch {
        weatherRepository.clearAllCaches()
        refreshActiveLocation()
    }

    fun saveGithubUpdateRepo(repo: String) = viewModelScope.launch {
        preferencesStore.setGithubUpdateRepo(repo.trim())
        _updateUiState.value = AppUpdateUiState.Idle
    }

    fun dismissUpdateBanner() = viewModelScope.launch {
        val key = hybridUpdateSummary.value.updateKey
        if (!key.isNullOrBlank() && hybridUpdateSummary.value.canDismissBanner) {
            preferencesStore.setDismissedUpdateKey(key)
        }
    }

    /**
     * Quiet startup check:
     * 1. Queries Google Play In-App Updates first (fast local Play IPC, catches ready-to-restart downloads).
     * 2. If not managed by Google Play (or no Play update), runs a throttled (1x per 6h) GitHub check
     *    without showing loading spinners or error messages to the user.
     */
    fun checkForUpdatesOnLaunch() = viewModelScope.launch {
        val playState = playInAppUpdateController.checkForPlayUpdate()
        if (playState is PlayUpdateState.Available ||
            playState is PlayUpdateState.Downloading ||
            playState is PlayUpdateState.Downloaded ||
            playState is PlayUpdateState.Installing
        ) {
            return@launch
        }

        val now = System.currentTimeMillis()
        val lastCheck = preferencesStore.getLastAutoUpdateCheckEpochMs()
        if (!HybridUpdatePolicy.shouldRunAutoCheck(lastCheck, now)) {
            return@launch
        }

        val storedRepo = preferencesStore.githubUpdateRepoFlow.first()
        val candidateRepo = storedRepo
            .ifBlank { BuildConfig.GITHUB_UPDATE_REPO }
            .ifBlank { "MisterVerhoef/Lekker-Weertje" }

        val result = appUpdateChecker.checkForUpdate(
            repoInput = candidateRepo,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentBuildNumber = BuildConfig.APP_BUILD_NUMBER
        )
        result.onSuccess { info ->
            preferencesStore.markAutoUpdateCheck(now)
            _updateUiState.value = if (info.isUpdateAvailable) {
                AppUpdateUiState.UpdateAvailable(info)
            } else {
                AppUpdateUiState.UpToDate(info)
            }
        }
    }

    fun checkForAppUpdates(repoOverride: String? = null) = viewModelScope.launch {
        val storedRepo = preferencesStore.githubUpdateRepoFlow.first()
        val candidateRepo = (repoOverride ?: storedRepo)
            .ifBlank { BuildConfig.GITHUB_UPDATE_REPO }
            .ifBlank { "MisterVerhoef/Lekker-Weertje" }
        if (!repoOverride.isNullOrBlank()) {
            preferencesStore.setGithubUpdateRepo(repoOverride.trim())
        }
        _updateUiState.value = AppUpdateUiState.Checking

        // 1. Check Google Play In-App Updates first
        val playState = playInAppUpdateController.checkForPlayUpdate()
        if (playState is PlayUpdateState.Available ||
            playState is PlayUpdateState.Downloading ||
            playState is PlayUpdateState.Downloaded ||
            playState is PlayUpdateState.Installing
        ) {
            preferencesStore.markAutoUpdateCheck()
            _updateUiState.value = AppUpdateUiState.Idle
            return@launch
        }

        // 2. Check GitHub Pages / Releases for sideloaded or GitHub APK builds
        val result = appUpdateChecker.checkForUpdate(
            repoInput = candidateRepo,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentBuildNumber = BuildConfig.APP_BUILD_NUMBER
        )
        result.onSuccess { info ->
            preferencesStore.markAutoUpdateCheck()
            _updateUiState.value = if (info.isUpdateAvailable) {
                AppUpdateUiState.UpdateAvailable(info)
            } else {
                AppUpdateUiState.UpToDate(info)
            }
        }.onFailure { err ->
            _updateUiState.value = AppUpdateUiState.Error(
                err.message ?: "Kon niet controleren op updates. Controleer of GitHub Pages of Releases is gepubliceerd."
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
private data class Quint<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
