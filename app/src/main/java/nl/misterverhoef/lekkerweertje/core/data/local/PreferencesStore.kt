package nl.misterverhoef.lekkerweertje.core.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import nl.misterverhoef.lekkerweertje.core.domain.AlertPreferences
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.RainSensitivity
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreference
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lekker_weertje_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val PRECIP_UNIT = stringPreferencesKey("precip_unit")
        val THEME_PREF = stringPreferencesKey("theme_pref")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SEASONAL_EFFECTS = booleanPreferencesKey("seasonal_effects_enabled")
        val RADAR_OPACITY = floatPreferencesKey("radar_opacity")

        // Location weather alert preferences
        val ALERT_NOTIFICATIONS = booleanPreferencesKey("alert_notifications_enabled")
        val ALERT_RAIN = booleanPreferencesKey("alert_rain_enabled")
        val ALERT_RAIN_SENSITIVITY = stringPreferencesKey("alert_rain_sensitivity")
        val ALERT_THUNDERSTORM = booleanPreferencesKey("alert_thunderstorm_enabled")
        val ALERT_WIND = booleanPreferencesKey("alert_wind_enabled")
        val ALERT_WIND_THRESHOLD = intPreferencesKey("alert_wind_gust_threshold_kmh")
        val ALERT_FROST_SNOW = booleanPreferencesKey("alert_frost_snow_enabled")
        val ALERT_HEAT_UV = booleanPreferencesKey("alert_heat_uv_enabled")
        val ALERT_AIR_QUALITY = booleanPreferencesKey("alert_air_quality_enabled")
        val ALERT_OFFICIAL_PUSH = booleanPreferencesKey("alert_official_push_enabled")
        val ALERT_QUIET_HOURS_ENABLED = booleanPreferencesKey("alert_quiet_hours_enabled")
        val ALERT_QUIET_START_HOUR = intPreferencesKey("alert_quiet_start_hour")
        val ALERT_QUIET_END_HOUR = intPreferencesKey("alert_quiet_end_hour")
        val ALERT_QUIET_ALLOW_RED = booleanPreferencesKey("alert_quiet_allow_red")
        val ALERT_MORNING_BRIEFING_ENABLED = booleanPreferencesKey("alert_morning_briefing_enabled")
        val ALERT_MORNING_BRIEFING_HOUR = intPreferencesKey("alert_morning_briefing_hour")
        val ALERT_MORNING_BRIEFING_MINUTE = intPreferencesKey("alert_morning_briefing_minute")
        val LAST_MORNING_BRIEFING_DATE = stringPreferencesKey("last_morning_briefing_date")
        val LAST_ALERT_SIGNATURE = stringPreferencesKey("last_notified_alert_signature")
        val LAST_ALERT_EPOCH_MS = longPreferencesKey("last_notified_alert_epoch_ms")

        // App update repository setting (owner/repo) & hybrid auto-check state
        val GITHUB_UPDATE_REPO = stringPreferencesKey("github_update_repo")
        val LAST_AUTO_UPDATE_CHECK_EPOCH_MS = longPreferencesKey("last_auto_update_check_epoch_ms")
        val DISMISSED_UPDATE_KEY = stringPreferencesKey("dismissed_update_key")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            temperatureUnit = prefs[Keys.TEMP_UNIT]
                ?.let { runCatching { TemperatureUnit.valueOf(it) }.getOrNull() }
                ?: TemperatureUnit.CELSIUS,
            windUnit = prefs[Keys.WIND_UNIT]
                ?.let { runCatching { WindUnit.valueOf(it) }.getOrNull() }
                ?: WindUnit.KMH,
            precipitationUnit = prefs[Keys.PRECIP_UNIT]
                ?.let { runCatching { PrecipitationUnit.valueOf(it) }.getOrNull() }
                ?: PrecipitationUnit.MM,
            themePreference = prefs[Keys.THEME_PREF]
                ?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.DYNAMIC,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            seasonalEffectsEnabled = prefs[Keys.SEASONAL_EFFECTS] ?: true,
            radarOpacity = prefs[Keys.RADAR_OPACITY] ?: 0.72f
        )
    }

    val alertPreferencesFlow: Flow<AlertPreferences> = context.dataStore.data.map { prefs ->
        AlertPreferences(
            notificationsEnabled = prefs[Keys.ALERT_NOTIFICATIONS] ?: false,
            rainEnabled = prefs[Keys.ALERT_RAIN] ?: true,
            rainSensitivity = prefs[Keys.ALERT_RAIN_SENSITIVITY]
                ?.let { runCatching { RainSensitivity.valueOf(it) }.getOrNull() }
                ?: RainSensitivity.LIGHT,
            thunderstormEnabled = prefs[Keys.ALERT_THUNDERSTORM] ?: true,
            windEnabled = prefs[Keys.ALERT_WIND] ?: true,
            windGustThresholdKmh = prefs[Keys.ALERT_WIND_THRESHOLD] ?: 55,
            frostSnowEnabled = prefs[Keys.ALERT_FROST_SNOW] ?: true,
            heatUvEnabled = prefs[Keys.ALERT_HEAT_UV] ?: true,
            airQualityEnabled = prefs[Keys.ALERT_AIR_QUALITY] ?: true,
            officialWarningsPushEnabled = prefs[Keys.ALERT_OFFICIAL_PUSH] ?: true,
            quietHoursEnabled = prefs[Keys.ALERT_QUIET_HOURS_ENABLED] ?: true,
            quietStartHour = prefs[Keys.ALERT_QUIET_START_HOUR] ?: 22,
            quietEndHour = prefs[Keys.ALERT_QUIET_END_HOUR] ?: 7,
            quietHoursAllowRed = prefs[Keys.ALERT_QUIET_ALLOW_RED] ?: true,
            morningBriefingEnabled = prefs[Keys.ALERT_MORNING_BRIEFING_ENABLED] ?: false,
            morningBriefingHour = prefs[Keys.ALERT_MORNING_BRIEFING_HOUR] ?: 7,
            morningBriefingMinute = prefs[Keys.ALERT_MORNING_BRIEFING_MINUTE] ?: 30
        )
    }

    val githubUpdateRepoFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.GITHUB_UPDATE_REPO]?.trim().orEmpty()
    }

    val dismissedUpdateKeyFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.DISMISSED_UPDATE_KEY]?.trim().orEmpty()
    }

    suspend fun setGithubUpdateRepo(repo: String) {
        context.dataStore.edit { it[Keys.GITHUB_UPDATE_REPO] = repo.trim() }
    }

    suspend fun getLastAutoUpdateCheckEpochMs(): Long {
        return context.dataStore.data.first()[Keys.LAST_AUTO_UPDATE_CHECK_EPOCH_MS] ?: 0L
    }

    suspend fun markAutoUpdateCheck(nowEpochMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[Keys.LAST_AUTO_UPDATE_CHECK_EPOCH_MS] = nowEpochMs }
    }

    suspend fun setDismissedUpdateKey(key: String) {
        context.dataStore.edit { it[Keys.DISMISSED_UPDATE_KEY] = key.trim() }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.dataStore.edit { it[Keys.TEMP_UNIT] = unit.name }
    }

    suspend fun setWindUnit(unit: WindUnit) {
        context.dataStore.edit { it[Keys.WIND_UNIT] = unit.name }
    }

    suspend fun setPrecipitationUnit(unit: PrecipitationUnit) {
        context.dataStore.edit { it[Keys.PRECIP_UNIT] = unit.name }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME_PREF] = theme.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setSeasonalEffectsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SEASONAL_EFFECTS] = enabled }
    }

    suspend fun setRadarOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.RADAR_OPACITY] = opacity.coerceIn(0.2f, 1.0f) }
    }

    suspend fun updateAlertPreferences(transform: (AlertPreferences) -> AlertPreferences) {
        val current = alertPreferencesFlow.first()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[Keys.ALERT_NOTIFICATIONS] = updated.notificationsEnabled
            prefs[Keys.ALERT_RAIN] = updated.rainEnabled
            prefs[Keys.ALERT_RAIN_SENSITIVITY] = updated.rainSensitivity.name
            prefs[Keys.ALERT_THUNDERSTORM] = updated.thunderstormEnabled
            prefs[Keys.ALERT_WIND] = updated.windEnabled
            prefs[Keys.ALERT_WIND_THRESHOLD] = updated.windGustThresholdKmh
            prefs[Keys.ALERT_FROST_SNOW] = updated.frostSnowEnabled
            prefs[Keys.ALERT_HEAT_UV] = updated.heatUvEnabled
            prefs[Keys.ALERT_AIR_QUALITY] = updated.airQualityEnabled
            prefs[Keys.ALERT_OFFICIAL_PUSH] = updated.officialWarningsPushEnabled
            prefs[Keys.ALERT_QUIET_HOURS_ENABLED] = updated.quietHoursEnabled
            prefs[Keys.ALERT_QUIET_START_HOUR] = updated.quietStartHour.coerceIn(0, 23)
            prefs[Keys.ALERT_QUIET_END_HOUR] = updated.quietEndHour.coerceIn(0, 23)
            prefs[Keys.ALERT_QUIET_ALLOW_RED] = updated.quietHoursAllowRed
            prefs[Keys.ALERT_MORNING_BRIEFING_ENABLED] = updated.morningBriefingEnabled
            prefs[Keys.ALERT_MORNING_BRIEFING_HOUR] = updated.morningBriefingHour.coerceIn(0, 23)
            prefs[Keys.ALERT_MORNING_BRIEFING_MINUTE] = updated.morningBriefingMinute.coerceIn(0, 59)
        }
    }

    suspend fun getLastMorningBriefingDate(): String? {
        return context.dataStore.data.first()[Keys.LAST_MORNING_BRIEFING_DATE]
    }

    suspend fun markMorningBriefingSent(dateIso: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_MORNING_BRIEFING_DATE] = dateIso
        }
    }

    suspend fun shouldNotifyForSignature(
        signature: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = 60L * 60L * 1000L
    ): Boolean {
        val prefs = context.dataStore.data.first()
        val lastSig = prefs[Keys.LAST_ALERT_SIGNATURE]
        val lastTs = prefs[Keys.LAST_ALERT_EPOCH_MS] ?: 0L
        return lastSig != signature || (nowEpochMs - lastTs) >= cooldownMs
    }

    suspend fun markNotifiedSignature(signature: String, nowEpochMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_ALERT_SIGNATURE] = signature
            prefs[Keys.LAST_ALERT_EPOCH_MS] = nowEpochMs
        }
    }
}
