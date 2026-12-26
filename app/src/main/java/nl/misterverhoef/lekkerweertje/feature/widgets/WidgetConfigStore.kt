package nl.misterverhoef.lekkerweertje.feature.widgets

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit

private val Context.widgetConfigDataStore by preferencesDataStore(name = "lekker_weertje_widget_bindings")

/**
 * Supported automatic background sync intervals for Glance home screen widgets.
 * Android WorkManager enforces a 15-minute minimum for periodic background jobs.
 */
enum class WidgetRefreshInterval(
    val minutes: Long,
    val labelNl: String,
    val shortLabelNl: String
) {
    MINUTES_15(15L, "Elke 15 minuten", "15 min"),
    MINUTES_30(30L, "Elke 30 minuten", "30 min"),
    HOURS_1(60L, "Elk uur", "1 uur"),
    HOURS_2(120L, "Elke 2 uur", "2 uur"),
    MANUAL(0L, "Alleen handmatig", "Handmatig");

    val isAutomatic: Boolean
        get() = minutes >= 15L
}

/**
 * Default widget display units & refresh cadence configured in Meer -> Weerwidgets.
 * Null unit fields follow the main app's [UserPreferences].
 */
data class WidgetGlobalSettings(
    val refreshInterval: WidgetRefreshInterval = WidgetRefreshInterval.MINUTES_30,
    val temperatureUnitOverride: TemperatureUnit? = null,
    val windUnitOverride: WindUnit? = null,
    val precipitationUnitOverride: PrecipitationUnit? = null
)

/**
 * Per-widget instance configuration stored cleanly in DataStore keyed by [appWidgetId].
 * Null unit or interval overrides fall back to [WidgetGlobalSettings] and then app [UserPreferences].
 */
data class WidgetBinding(
    val appWidgetId: Int,
    val followActiveLocation: Boolean = true,
    val pinnedLocationId: String? = null,
    val temperatureUnitOverride: TemperatureUnit? = null,
    val windUnitOverride: WindUnit? = null,
    val precipitationUnitOverride: PrecipitationUnit? = null,
    val refreshIntervalOverride: WidgetRefreshInterval? = null,
    val isRefreshing: Boolean = false,
    val lastSyncError: String? = null,
    val revision: Long = 0L
)

/**
 * Pure, testable resolution logic layering app defaults -> widget defaults -> per-widget overrides.
 */
object WidgetSettingsResolver {

    fun resolveEffectivePreferences(
        appPrefs: UserPreferences,
        globalSettings: WidgetGlobalSettings,
        binding: WidgetBinding? = null
    ): UserPreferences = appPrefs.copy(
        temperatureUnit = binding?.temperatureUnitOverride
            ?: globalSettings.temperatureUnitOverride
            ?: appPrefs.temperatureUnit,
        windUnit = binding?.windUnitOverride
            ?: globalSettings.windUnitOverride
            ?: appPrefs.windUnit,
        precipitationUnit = binding?.precipitationUnitOverride
            ?: globalSettings.precipitationUnitOverride
            ?: appPrefs.precipitationUnit
    )

    fun resolveEffectiveInterval(
        globalSettings: WidgetGlobalSettings,
        binding: WidgetBinding? = null
    ): WidgetRefreshInterval = binding?.refreshIntervalOverride ?: globalSettings.refreshInterval

    /**
     * Computes the periodic WorkManager interval in minutes across all placed widgets.
     * Picks the shortest automatic interval among active widgets, or null if all widgets are MANUAL.
     */
    fun resolveWorkManagerIntervalMinutes(
        globalSettings: WidgetGlobalSettings,
        bindings: Collection<WidgetBinding>
    ): Long? {
        if (bindings.isEmpty()) {
            return globalSettings.refreshInterval.takeIf { it.isAutomatic }?.minutes
        }
        return bindings
            .map { resolveEffectiveInterval(globalSettings, it) }
            .filter { it.isAutomatic }
            .minOfOrNull { it.minutes }
    }

    /**
     * Dynamic stale-data threshold in minutes so longer user-selected intervals (e.g. 2h)
     * do not falsely flag cached weather as offline.
     */
    fun staleThresholdMinutes(interval: WidgetRefreshInterval): Long = when (interval) {
        WidgetRefreshInterval.MANUAL -> 240L
        else -> maxOf(75L, interval.minutes * 2L + 15L)
    }
}

class WidgetConfigStore(private val context: Context) {

    private object GlobalKeys {
        val REFRESH_INTERVAL = stringPreferencesKey("global_widget_refresh_interval")
        val TEMP_UNIT = stringPreferencesKey("global_widget_temp_unit")
        val WIND_UNIT = stringPreferencesKey("global_widget_wind_unit")
        val PRECIP_UNIT = stringPreferencesKey("global_widget_precip_unit")
        val SCHEDULED_INTERVAL_MINUTES = longPreferencesKey("global_widget_scheduled_interval_min")
    }

    private fun followKey(id: Int) = booleanPreferencesKey("w_${id}_follow_active")
    private fun pinnedLocationKey(id: Int) = stringPreferencesKey("w_${id}_pinned_loc")
    private fun tempUnitKey(id: Int) = stringPreferencesKey("w_${id}_temp_unit")
    private fun windUnitKey(id: Int) = stringPreferencesKey("w_${id}_wind_unit")
    private fun precipUnitKey(id: Int) = stringPreferencesKey("w_${id}_precip_unit")
    private fun refreshIntervalKey(id: Int) = stringPreferencesKey("w_${id}_refresh_interval")
    private fun refreshingKey(id: Int) = booleanPreferencesKey("w_${id}_refreshing")
    private fun errorKey(id: Int) = stringPreferencesKey("w_${id}_error")
    private fun revisionKey(id: Int) = longPreferencesKey("w_${id}_rev")

    val globalSettingsFlow: Flow<WidgetGlobalSettings> = context.widgetConfigDataStore.data.map { prefs ->
        decodeGlobalSettings(prefs)
    }

    suspend fun getGlobalSettings(): WidgetGlobalSettings {
        val prefs = context.widgetConfigDataStore.data.first()
        return decodeGlobalSettings(prefs)
    }

    suspend fun saveGlobalSettings(settings: WidgetGlobalSettings) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs[GlobalKeys.REFRESH_INTERVAL] = settings.refreshInterval.name
            if (settings.temperatureUnitOverride != null) {
                prefs[GlobalKeys.TEMP_UNIT] = settings.temperatureUnitOverride.name
            } else {
                prefs.remove(GlobalKeys.TEMP_UNIT)
            }
            if (settings.windUnitOverride != null) {
                prefs[GlobalKeys.WIND_UNIT] = settings.windUnitOverride.name
            } else {
                prefs.remove(GlobalKeys.WIND_UNIT)
            }
            if (settings.precipitationUnitOverride != null) {
                prefs[GlobalKeys.PRECIP_UNIT] = settings.precipitationUnitOverride.name
            } else {
                prefs.remove(GlobalKeys.PRECIP_UNIT)
            }
        }
    }

    suspend fun getLastScheduledIntervalMinutes(): Long {
        return context.widgetConfigDataStore.data.first()[GlobalKeys.SCHEDULED_INTERVAL_MINUTES] ?: -1L
    }

    suspend fun setLastScheduledIntervalMinutes(minutes: Long) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs[GlobalKeys.SCHEDULED_INTERVAL_MINUTES] = minutes
        }
    }

    suspend fun getBinding(appWidgetId: Int): WidgetBinding {
        val prefs = context.widgetConfigDataStore.data.first()
        return decodeBinding(prefs, appWidgetId)
    }

    suspend fun saveWidgetConfiguration(
        appWidgetId: Int,
        followActiveLocation: Boolean,
        pinnedLocationId: String?,
        temperatureUnitOverride: TemperatureUnit?,
        windUnitOverride: WindUnit?,
        precipitationUnitOverride: PrecipitationUnit?,
        refreshIntervalOverride: WidgetRefreshInterval?
    ) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs[followKey(appWidgetId)] = followActiveLocation
            if (followActiveLocation || pinnedLocationId.isNullOrBlank()) {
                prefs.remove(pinnedLocationKey(appWidgetId))
            } else {
                prefs[pinnedLocationKey(appWidgetId)] = pinnedLocationId
            }

            if (temperatureUnitOverride != null) {
                prefs[tempUnitKey(appWidgetId)] = temperatureUnitOverride.name
            } else {
                prefs.remove(tempUnitKey(appWidgetId))
            }
            if (windUnitOverride != null) {
                prefs[windUnitKey(appWidgetId)] = windUnitOverride.name
            } else {
                prefs.remove(windUnitKey(appWidgetId))
            }
            if (precipitationUnitOverride != null) {
                prefs[precipUnitKey(appWidgetId)] = precipitationUnitOverride.name
            } else {
                prefs.remove(precipUnitKey(appWidgetId))
            }
            if (refreshIntervalOverride != null) {
                prefs[refreshIntervalKey(appWidgetId)] = refreshIntervalOverride.name
            } else {
                prefs.remove(refreshIntervalKey(appWidgetId))
            }

            prefs.remove(errorKey(appWidgetId))
            prefs[revisionKey(appWidgetId)] = (prefs[revisionKey(appWidgetId)] ?: 0L) + 1L
        }
    }

    suspend fun saveLocationBinding(
        appWidgetId: Int,
        followActiveLocation: Boolean,
        pinnedLocationId: String?
    ) {
        val existing = getBinding(appWidgetId)
        saveWidgetConfiguration(
            appWidgetId = appWidgetId,
            followActiveLocation = followActiveLocation,
            pinnedLocationId = pinnedLocationId,
            temperatureUnitOverride = existing.temperatureUnitOverride,
            windUnitOverride = existing.windUnitOverride,
            precipitationUnitOverride = existing.precipitationUnitOverride,
            refreshIntervalOverride = existing.refreshIntervalOverride
        )
    }

    suspend fun setRefreshing(
        appWidgetId: Int,
        isRefreshing: Boolean,
        errorMessage: String? = null
    ) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs[refreshingKey(appWidgetId)] = isRefreshing
            if (errorMessage.isNullOrBlank()) {
                prefs.remove(errorKey(appWidgetId))
            } else {
                prefs[errorKey(appWidgetId)] = errorMessage
            }
            prefs[revisionKey(appWidgetId)] = (prefs[revisionKey(appWidgetId)] ?: 0L) + 1L
        }
    }

    suspend fun bumpRevision(appWidgetIds: Collection<Int>) {
        if (appWidgetIds.isEmpty()) return
        context.widgetConfigDataStore.edit { prefs ->
            appWidgetIds.forEach { id ->
                prefs[refreshingKey(id)] = false
                prefs[revisionKey(id)] = (prefs[revisionKey(id)] ?: 0L) + 1L
            }
        }
    }

    suspend fun removeBindings(appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        context.widgetConfigDataStore.edit { prefs ->
            appWidgetIds.forEach { id ->
                prefs.remove(followKey(id))
                prefs.remove(pinnedLocationKey(id))
                prefs.remove(tempUnitKey(id))
                prefs.remove(windUnitKey(id))
                prefs.remove(precipUnitKey(id))
                prefs.remove(refreshIntervalKey(id))
                prefs.remove(refreshingKey(id))
                prefs.remove(errorKey(id))
                prefs.remove(revisionKey(id))
            }
        }
    }

    suspend fun getBindingsForIds(appWidgetIds: Collection<Int>): Map<Int, WidgetBinding> {
        val prefs = context.widgetConfigDataStore.data.first()
        return appWidgetIds.associateWith { decodeBinding(prefs, it) }
    }

    private fun decodeGlobalSettings(prefs: Preferences): WidgetGlobalSettings {
        val interval = prefs[GlobalKeys.REFRESH_INTERVAL]
            ?.let { runCatching { WidgetRefreshInterval.valueOf(it) }.getOrNull() }
            ?: WidgetRefreshInterval.MINUTES_30
        val temp = prefs[GlobalKeys.TEMP_UNIT]
            ?.let { runCatching { TemperatureUnit.valueOf(it) }.getOrNull() }
        val wind = prefs[GlobalKeys.WIND_UNIT]
            ?.let { runCatching { WindUnit.valueOf(it) }.getOrNull() }
        val precip = prefs[GlobalKeys.PRECIP_UNIT]
            ?.let { runCatching { PrecipitationUnit.valueOf(it) }.getOrNull() }
        return WidgetGlobalSettings(
            refreshInterval = interval,
            temperatureUnitOverride = temp,
            windUnitOverride = wind,
            precipitationUnitOverride = precip
        )
    }

    private fun decodeBinding(prefs: Preferences, appWidgetId: Int): WidgetBinding {
        val pinned = prefs[pinnedLocationKey(appWidgetId)]
        val follow = prefs[followKey(appWidgetId)] ?: pinned.isNullOrBlank()
        val temp = prefs[tempUnitKey(appWidgetId)]
            ?.let { runCatching { TemperatureUnit.valueOf(it) }.getOrNull() }
        val wind = prefs[windUnitKey(appWidgetId)]
            ?.let { runCatching { WindUnit.valueOf(it) }.getOrNull() }
        val precip = prefs[precipUnitKey(appWidgetId)]
            ?.let { runCatching { PrecipitationUnit.valueOf(it) }.getOrNull() }
        val interval = prefs[refreshIntervalKey(appWidgetId)]
            ?.let { runCatching { WidgetRefreshInterval.valueOf(it) }.getOrNull() }
        return WidgetBinding(
            appWidgetId = appWidgetId,
            followActiveLocation = follow,
            pinnedLocationId = pinned,
            temperatureUnitOverride = temp,
            windUnitOverride = wind,
            precipitationUnitOverride = precip,
            refreshIntervalOverride = interval,
            isRefreshing = prefs[refreshingKey(appWidgetId)] ?: false,
            lastSyncError = prefs[errorKey(appWidgetId)],
            revision = prefs[revisionKey(appWidgetId)] ?: 0L
        )
    }
}
