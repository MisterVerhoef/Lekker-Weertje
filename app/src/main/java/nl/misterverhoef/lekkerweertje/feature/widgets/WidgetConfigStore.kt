package nl.misterverhoef.lekkerweertje.feature.widgets

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
 * Visual glass tint style for Glance home screen widgets.
 */
enum class WidgetGlassStyle(
    val labelNl: String,
    val subtitleNl: String
) {
    HOMESCREEN_GLASS(
        labelNl = "Homescreen-glas",
        subtitleNl = "Neutraal donker rookglas zoals klok- en systeemwidgets"
    ),
    WEATHER_GLASS(
        labelNl = "Weersfeer",
        subtitleNl = "Kleurt subtiel mee met het actuele weer en dagdeel"
    )
}

/**
 * Effective visual appearance applied to a Glance home screen widget.
 * [transparencyPercent] ranges from 0 (fully solid OLED card) to 100 (fully clear floating text).
 */
data class WidgetAppearance(
    val transparencyPercent: Int = 35,
    val glassStyle: WidgetGlassStyle = WidgetGlassStyle.WEATHER_GLASS,
    val showBorder: Boolean = true
) {
    val clampedTransparency: Int
        get() = transparencyPercent.coerceIn(0, 100)

    /**
     * Background fill alpha derived continuously from [transparencyPercent]:
     * 0% transparency -> 0.94 alpha, 50% -> 0.47 alpha, 100% -> 0.00 alpha.
     */
    val backgroundAlpha: Float
        get() = ((100 - clampedTransparency) / 100f * 0.94f).coerceIn(0f, 0.94f)
}

/**
 * Default widget display units, refresh cadence, and glass transparency configured in Meer -> Weerwidgets.
 * Null unit fields follow the main app's [UserPreferences].
 */
data class WidgetGlobalSettings(
    val refreshInterval: WidgetRefreshInterval = WidgetRefreshInterval.MINUTES_30,
    val temperatureUnitOverride: TemperatureUnit? = null,
    val windUnitOverride: WindUnit? = null,
    val precipitationUnitOverride: PrecipitationUnit? = null,
    val transparencyPercent: Int = 35,
    val glassStyle: WidgetGlassStyle = WidgetGlassStyle.WEATHER_GLASS,
    val showBorder: Boolean = true
)

/**
 * Per-widget instance configuration stored cleanly in DataStore keyed by [appWidgetId].
 * Null unit, interval, or visual overrides fall back to [WidgetGlobalSettings] and then app [UserPreferences].
 */
data class WidgetBinding(
    val appWidgetId: Int,
    val followActiveLocation: Boolean = true,
    val pinnedLocationId: String? = null,
    val temperatureUnitOverride: TemperatureUnit? = null,
    val windUnitOverride: WindUnit? = null,
    val precipitationUnitOverride: PrecipitationUnit? = null,
    val refreshIntervalOverride: WidgetRefreshInterval? = null,
    val transparencyPercentOverride: Int? = null,
    val glassStyleOverride: WidgetGlassStyle? = null,
    val showBorderOverride: Boolean? = null,
    val isRefreshing: Boolean = false,
    val refreshingSinceEpochMs: Long = 0L,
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

    fun resolveEffectiveAppearance(
        globalSettings: WidgetGlobalSettings,
        binding: WidgetBinding? = null
    ): WidgetAppearance = WidgetAppearance(
        transparencyPercent = (binding?.transparencyPercentOverride ?: globalSettings.transparencyPercent).coerceIn(0, 100),
        glassStyle = binding?.glassStyleOverride ?: globalSettings.glassStyle,
        showBorder = binding?.showBorderOverride ?: globalSettings.showBorder
    )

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

    const val REFRESHING_STALE_TIMEOUT_MS: Long = 20_000L

    /**
     * Prevents widgets from staying permanently stuck on "Verversen..." if the OS/OEM launcher
     * kills the background process mid-refresh.
     */
    fun isRefreshingEffective(
        isRefreshing: Boolean,
        refreshingSinceEpochMs: Long,
        nowEpochMs: Long
    ): Boolean {
        if (!isRefreshing || refreshingSinceEpochMs <= 0L) return false
        val elapsed = nowEpochMs - refreshingSinceEpochMs
        return elapsed in 0L..REFRESHING_STALE_TIMEOUT_MS
    }

    /**
     * Returns true when a widget's cached weather snapshot is missing or older than the
     * user's configured automatic refresh interval (with a 1-minute tolerance).
     */
    fun shouldAutoRefreshSnapshot(
        fetchedAtEpochMs: Long?,
        interval: WidgetRefreshInterval,
        nowEpochMs: Long
    ): Boolean {
        if (fetchedAtEpochMs == null) return true
        if (!interval.isAutomatic) return false
        val thresholdMs = (interval.minutes * 60_000L - 60_000L).coerceAtLeast(120_000L)
        return (nowEpochMs - fetchedAtEpochMs) >= thresholdMs
    }
}

class WidgetConfigStore(private val context: Context) {

    private object GlobalKeys {
        val REFRESH_INTERVAL = stringPreferencesKey("global_widget_refresh_interval")
        val TEMP_UNIT = stringPreferencesKey("global_widget_temp_unit")
        val WIND_UNIT = stringPreferencesKey("global_widget_wind_unit")
        val PRECIP_UNIT = stringPreferencesKey("global_widget_precip_unit")
        val TRANSPARENCY_PERCENT = intPreferencesKey("global_widget_transparency_pct")
        val GLASS_STYLE = stringPreferencesKey("global_widget_glass_style")
        val SHOW_BORDER = booleanPreferencesKey("global_widget_show_border")
        val SCHEDULED_INTERVAL_MINUTES = longPreferencesKey("global_widget_scheduled_interval_min")
    }

    private fun followKey(id: Int) = booleanPreferencesKey("w_${id}_follow_active")
    private fun pinnedLocationKey(id: Int) = stringPreferencesKey("w_${id}_pinned_loc")
    private fun tempUnitKey(id: Int) = stringPreferencesKey("w_${id}_temp_unit")
    private fun windUnitKey(id: Int) = stringPreferencesKey("w_${id}_wind_unit")
    private fun precipUnitKey(id: Int) = stringPreferencesKey("w_${id}_precip_unit")
    private fun refreshIntervalKey(id: Int) = stringPreferencesKey("w_${id}_refresh_interval")
    private fun transparencyKey(id: Int) = intPreferencesKey("w_${id}_transparency_pct")
    private fun glassStyleKey(id: Int) = stringPreferencesKey("w_${id}_glass_style")
    private fun showBorderKey(id: Int) = booleanPreferencesKey("w_${id}_show_border")
    private fun refreshingKey(id: Int) = booleanPreferencesKey("w_${id}_refreshing")
    private fun refreshingSinceKey(id: Int) = longPreferencesKey("w_${id}_refreshing_since")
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
            prefs[GlobalKeys.TRANSPARENCY_PERCENT] = settings.transparencyPercent.coerceIn(0, 100)
            prefs[GlobalKeys.GLASS_STYLE] = settings.glassStyle.name
            prefs[GlobalKeys.SHOW_BORDER] = settings.showBorder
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
        refreshIntervalOverride: WidgetRefreshInterval?,
        transparencyPercentOverride: Int? = null,
        glassStyleOverride: WidgetGlassStyle? = null,
        showBorderOverride: Boolean? = null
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
            if (transparencyPercentOverride != null) {
                prefs[transparencyKey(appWidgetId)] = transparencyPercentOverride.coerceIn(0, 100)
            } else {
                prefs.remove(transparencyKey(appWidgetId))
            }
            if (glassStyleOverride != null) {
                prefs[glassStyleKey(appWidgetId)] = glassStyleOverride.name
            } else {
                prefs.remove(glassStyleKey(appWidgetId))
            }
            if (showBorderOverride != null) {
                prefs[showBorderKey(appWidgetId)] = showBorderOverride
            } else {
                prefs.remove(showBorderKey(appWidgetId))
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
            refreshIntervalOverride = existing.refreshIntervalOverride,
            transparencyPercentOverride = existing.transparencyPercentOverride,
            glassStyleOverride = existing.glassStyleOverride,
            showBorderOverride = existing.showBorderOverride
        )
    }

    suspend fun setRefreshing(
        appWidgetId: Int,
        isRefreshing: Boolean,
        errorMessage: String? = null
    ) {
        val nowMs = System.currentTimeMillis()
        context.widgetConfigDataStore.edit { prefs ->
            prefs[refreshingKey(appWidgetId)] = isRefreshing
            if (isRefreshing) {
                prefs[refreshingSinceKey(appWidgetId)] = nowMs
            } else {
                prefs.remove(refreshingSinceKey(appWidgetId))
            }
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
                prefs.remove(refreshingSinceKey(id))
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
                prefs.remove(transparencyKey(id))
                prefs.remove(glassStyleKey(id))
                prefs.remove(showBorderKey(id))
                prefs.remove(refreshingKey(id))
                prefs.remove(refreshingSinceKey(id))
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
        val transparency = (prefs[GlobalKeys.TRANSPARENCY_PERCENT] ?: 35).coerceIn(0, 100)
        val glassStyle = prefs[GlobalKeys.GLASS_STYLE]
            ?.let { runCatching { WidgetGlassStyle.valueOf(it) }.getOrNull() }
            ?: WidgetGlassStyle.WEATHER_GLASS
        val showBorder = prefs[GlobalKeys.SHOW_BORDER] ?: true
        return WidgetGlobalSettings(
            refreshInterval = interval,
            temperatureUnitOverride = temp,
            windUnitOverride = wind,
            precipitationUnitOverride = precip,
            transparencyPercent = transparency,
            glassStyle = glassStyle,
            showBorder = showBorder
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
        val transparency = prefs[transparencyKey(appWidgetId)]?.coerceIn(0, 100)
        val glassStyle = prefs[glassStyleKey(appWidgetId)]
            ?.let { runCatching { WidgetGlassStyle.valueOf(it) }.getOrNull() }
        val showBorder = prefs[showBorderKey(appWidgetId)]
        val rawRefreshing = prefs[refreshingKey(appWidgetId)] ?: false
        val refreshingSince = prefs[refreshingSinceKey(appWidgetId)] ?: 0L
        val effectiveRefreshing = WidgetSettingsResolver.isRefreshingEffective(
            isRefreshing = rawRefreshing,
            refreshingSinceEpochMs = refreshingSince,
            nowEpochMs = System.currentTimeMillis()
        )
        return WidgetBinding(
            appWidgetId = appWidgetId,
            followActiveLocation = follow,
            pinnedLocationId = pinned,
            temperatureUnitOverride = temp,
            windUnitOverride = wind,
            precipitationUnitOverride = precip,
            refreshIntervalOverride = interval,
            transparencyPercentOverride = transparency,
            glassStyleOverride = glassStyle,
            showBorderOverride = showBorder,
            isRefreshing = effectiveRefreshing,
            refreshingSinceEpochMs = if (effectiveRefreshing) refreshingSince else 0L,
            lastSyncError = prefs[errorKey(appWidgetId)],
            revision = prefs[revisionKey(appWidgetId)] ?: 0L
        )
    }
}
