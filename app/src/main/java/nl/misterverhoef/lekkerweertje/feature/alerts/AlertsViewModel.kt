package nl.misterverhoef.lekkerweertje.feature.alerts

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.core.data.AlertsRepository
import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.data.WeatherRepository
import nl.misterverhoef.lekkerweertje.core.data.local.PreferencesStore
import nl.misterverhoef.lekkerweertje.core.domain.AlertPreferences
import nl.misterverhoef.lekkerweertje.core.domain.AlertsSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlert
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlertEvaluator
import nl.misterverhoef.lekkerweertje.core.domain.OfficialAlertLocationMatcher
import nl.misterverhoef.lekkerweertje.core.domain.RainSensitivity
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.notifications.WeatherAlertNotifier
import nl.misterverhoef.lekkerweertje.core.notifications.WeatherAlertScheduler

data class AlertsUiState(
    val activeLocationName: String = "Utrecht",
    val activeLocationScopeLabel: String = "Utrecht",
    val isFilteredToActiveLocation: Boolean = true,
    val selectedCountryCode: String = "NL",
    val activeLocationCountryCode: String = "NL",
    val localAlerts: List<LocalWeatherAlert> = emptyList(),
    val alertPreferences: AlertPreferences = AlertPreferences(),
    val hasNotificationPermission: Boolean = false,
    val notificationFeedback: String? = null,
    val snapshot: AlertsSnapshot? = null,
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AlertsViewModel(
    private val appContext: Context,
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository,
    private val alertsRepository: AlertsRepository,
    private val preferencesStore: PreferencesStore
) : ViewModel() {

    private val _selectedCountryCode = MutableStateFlow("NL")
    private val _isLoading = MutableStateFlow(false)
    private val _isOffline = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _notificationFeedback = MutableStateFlow<String?>(null)
    private val _permissionVersion = MutableStateFlow(0)

    private val cachedAlertsFlow = _selectedCountryCode
        .flatMapLatest { code -> alertsRepository.observeCachedAlerts(code) }

    private val cachedWeatherFlow = locationRepository.activeLocation
        .distinctUntilChanged { a, b -> a.id == b.id }
        .flatMapLatest { loc -> weatherRepository.observeCachedWeather(loc.id) }

    private val localAlertsBundleFlow = combine(
        locationRepository.activeLocation,
        cachedWeatherFlow,
        preferencesStore.alertPreferencesFlow,
        preferencesStore.preferencesFlow
    ) { activeLoc, weatherSnap, alertPrefs, userPrefs ->
        LocalBundle(
            location = activeLoc,
            alertPrefs = alertPrefs,
            localAlerts = if (weatherSnap != null) {
                LocalWeatherAlertEvaluator.evaluate(activeLoc, weatherSnap, alertPrefs, userPrefs)
            } else {
                emptyList()
            }
        )
    }

    private val statusFlow = combine(
        _isLoading,
        _isOffline,
        _errorMessage,
        _notificationFeedback,
        _permissionVersion
    ) { loading, offline, error, feedback, _ ->
        StatusBundle(
            loading = loading,
            offline = offline,
            error = error,
            feedback = feedback,
            hasPermission = WeatherAlertNotifier.hasNotificationPermission(appContext)
        )
    }

    val uiState: StateFlow<AlertsUiState> = combine(
        _selectedCountryCode,
        localAlertsBundleFlow,
        cachedAlertsFlow,
        statusFlow
    ) { selectedCode, localBundle, officialSnap, status ->
        val activeCountry = localBundle.location.countryCode.ifBlank { "NL" }.uppercase()
        val isOwnCountry = selectedCode.equals(activeCountry, ignoreCase = true)
        val scopedSnapshot = if (isOwnCountry) {
            OfficialAlertLocationMatcher.filterSnapshotForLocation(officialSnap, localBundle.location)
        } else {
            officialSnap
        }
        AlertsUiState(
            activeLocationName = localBundle.location.name,
            activeLocationScopeLabel = OfficialAlertLocationMatcher.formatLocationScopeLabel(localBundle.location),
            isFilteredToActiveLocation = isOwnCountry,
            selectedCountryCode = selectedCode,
            activeLocationCountryCode = activeCountry,
            localAlerts = localBundle.localAlerts,
            alertPreferences = localBundle.alertPrefs,
            hasNotificationPermission = status.hasPermission,
            notificationFeedback = status.feedback,
            snapshot = scopedSnapshot,
            isLoading = status.loading && officialSnap == null,
            isOffline = status.offline,
            errorMessage = status.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlertsUiState())

    init {
        viewModelScope.launch {
            locationRepository.activeLocation
                .distinctUntilChanged { a, b -> a.countryCode == b.countryCode }
                .collectLatest { loc ->
                    val code = loc.countryCode.ifBlank { "NL" }.uppercase()
                    _selectedCountryCode.value = code
                }
        }

        viewModelScope.launch {
            _selectedCountryCode.collectLatest { code ->
                refreshCountry(code)
            }
        }

        // Keep WorkManager schedule in sync with saved notification preference
        viewModelScope.launch {
            preferencesStore.alertPreferencesFlow
                .distinctUntilChanged { a, b -> a.notificationsEnabled == b.notificationsEnabled }
                .collectLatest { prefs ->
                    val canNotify = prefs.notificationsEnabled &&
                        WeatherAlertNotifier.hasNotificationPermission(appContext)
                    WeatherAlertScheduler.syncSchedule(appContext, canNotify)
                }
        }
    }

    fun selectCountry(countryCode: String) {
        _selectedCountryCode.value = countryCode.uppercase()
    }

    fun refresh() {
        viewModelScope.launch {
            val activeLoc = locationRepository.activeLocation.first()
            weatherRepository.refreshWeather(activeLoc)
            refreshCountry(_selectedCountryCode.value)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && !WeatherAlertNotifier.hasNotificationPermission(appContext)) {
                _notificationFeedback.value = "Geef eerst meldingstoestemming om achtergrondalerts te ontvangen."
                _permissionVersion.value++
                return@launch
            }
            preferencesStore.updateAlertPreferences { it.copy(notificationsEnabled = enabled) }
            WeatherAlertScheduler.syncSchedule(appContext, enabled)
            _permissionVersion.value++
            _notificationFeedback.value = if (enabled) {
                "Meldingen ingeschakeld · controleert automatisch op regen en weeralerts."
            } else {
                "Achtergrondmeldingen uitgeschakeld."
            }
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        _permissionVersion.value++
        if (granted) {
            setNotificationsEnabled(true)
        } else {
            viewModelScope.launch {
                preferencesStore.updateAlertPreferences { it.copy(notificationsEnabled = false) }
                WeatherAlertScheduler.syncSchedule(appContext, false)
                _notificationFeedback.value = "Meldingstoestemming geweigerd. Lokale alerts blijven wel zichtbaar in de app."
            }
        }
    }

    fun sendTestNotification() {
        val state = uiState.value
        val sent = WeatherAlertNotifier.sendTestNotification(
            context = appContext,
            locationName = state.activeLocationName,
            activeLocalAlerts = state.localAlerts
        )
        _permissionVersion.value++
        _notificationFeedback.value = if (sent) {
            "Testmelding verzonden voor ${state.activeLocationName}."
        } else {
            "Geen meldingstoestemming. Schakel meldingen eerst in."
        }
    }

    fun sendTestMorningBriefing() {
        viewModelScope.launch {
            val activeLoc = locationRepository.activeLocation.first()
            val userPrefs = preferencesStore.preferencesFlow.first()
            val snapshot = weatherRepository.observeCachedWeather(activeLoc.id).first()
                ?: weatherRepository.refreshWeather(activeLoc).getOrNull()
            if (snapshot == null) {
                _notificationFeedback.value = "Geen actuele weerdata beschikbaar voor voorbeeld-briefing."
                return@launch
            }
            val sent = WeatherAlertNotifier.notifyMorningBriefing(
                context = appContext,
                locationName = activeLoc.name,
                snapshot = snapshot,
                userPrefs = userPrefs
            )
            _permissionVersion.value++
            _notificationFeedback.value = if (sent) {
                "Voorbeeld-ochtendbriefing verzonden voor ${activeLoc.name}."
            } else {
                "Geen meldingstoestemming. Schakel meldingen eerst in."
            }
        }
    }

    fun setRainAlertEnabled(enabled: Boolean) = updatePrefs { it.copy(rainEnabled = enabled) }
    fun setRainSensitivity(sensitivity: RainSensitivity) = updatePrefs { it.copy(rainSensitivity = sensitivity) }
    fun setThunderstormAlertEnabled(enabled: Boolean) = updatePrefs { it.copy(thunderstormEnabled = enabled) }
    fun setWindAlertEnabled(enabled: Boolean) = updatePrefs { it.copy(windEnabled = enabled) }
    fun setWindGustThreshold(kmh: Int) = updatePrefs { it.copy(windGustThresholdKmh = kmh) }
    fun setFrostSnowAlertEnabled(enabled: Boolean) = updatePrefs { it.copy(frostSnowEnabled = enabled) }
    fun setHeatUvAlertEnabled(enabled: Boolean) = updatePrefs { it.copy(heatUvEnabled = enabled) }
    fun setAirQualityAlertEnabled(enabled: Boolean) = updatePrefs { it.copy(airQualityEnabled = enabled) }
    fun setOfficialWarningsPushEnabled(enabled: Boolean) = updatePrefs { it.copy(officialWarningsPushEnabled = enabled) }

    fun setQuietHoursEnabled(enabled: Boolean) = updatePrefs { it.copy(quietHoursEnabled = enabled) }
    fun setQuietHoursWindow(startHour: Int, endHour: Int) = updatePrefs {
        it.copy(quietStartHour = startHour.coerceIn(0, 23), quietEndHour = endHour.coerceIn(0, 23))
    }
    fun setQuietHoursAllowRed(allow: Boolean) = updatePrefs { it.copy(quietHoursAllowRed = allow) }
    fun setMorningBriefingEnabled(enabled: Boolean) = updatePrefs { it.copy(morningBriefingEnabled = enabled) }
    fun setMorningBriefingTime(hour: Int, minute: Int) = updatePrefs {
        it.copy(morningBriefingHour = hour.coerceIn(0, 23), morningBriefingMinute = minute.coerceIn(0, 59))
    }

    private fun updatePrefs(transform: (AlertPreferences) -> AlertPreferences) {
        viewModelScope.launch {
            preferencesStore.updateAlertPreferences(transform)
        }
    }

    private suspend fun refreshCountry(code: String) {
        _isLoading.value = true
        _errorMessage.value = null
        val result = alertsRepository.refreshAlerts(code)
        result.onSuccess {
            _isOffline.value = false
            _errorMessage.value = null
        }.onFailure { err ->
            _isOffline.value = true
            _errorMessage.value = "Kon MeteoAlarm-feed voor $code niet laden (${err.message ?: "geen verbinding"})."
        }
        _isLoading.value = false
    }

    private data class LocalBundle(
        val location: SavedLocation,
        val alertPrefs: AlertPreferences,
        val localAlerts: List<LocalWeatherAlert>
    )

    private data class StatusBundle(
        val loading: Boolean,
        val offline: Boolean,
        val error: String?,
        val feedback: String?,
        val hasPermission: Boolean
    )
}
