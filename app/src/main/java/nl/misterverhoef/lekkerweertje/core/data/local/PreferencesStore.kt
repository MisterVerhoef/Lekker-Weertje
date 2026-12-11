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
        val LAST_ALERT_SIGNATURE = stringPreferencesKey("last_notified_alert_signature")
        val LAST_ALERT_EPOCH_MS = longPreferencesKey("last_notified_alert_epoch_ms")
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
            officialWarningsPushEnabled = prefs[Keys.ALERT_OFFICIAL_PUSH] ?: true
        )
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
