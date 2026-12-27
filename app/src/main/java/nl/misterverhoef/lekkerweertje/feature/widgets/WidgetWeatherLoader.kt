package nl.misterverhoef.lekkerweertje.feature.widgets

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import nl.misterverhoef.lekkerweertje.MainActivity
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.data.AppContainer
import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import nl.misterverhoef.lekkerweertje.core.domain.DailyForecast
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlertEvaluator
import nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation
import nl.misterverhoef.lekkerweertje.core.domain.OfficialAlertLocationMatcher
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.ui.theme.OledLiquidGlassScene
import nl.misterverhoef.lekkerweertje.core.ui.theme.resolveOledLiquidGlassScene
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object WidgetDeepLinks {
    const val EXTRA_WIDGET_LOCATION_ID = "nl.misterverhoef.lekkerweertje.EXTRA_WIDGET_LOCATION_ID"
    const val EXTRA_WIDGET_TARGET_TAB = "nl.misterverhoef.lekkerweertje.EXTRA_WIDGET_TARGET_TAB"

    const val TAB_WEATHER = "weather"
    const val TAB_RADAR = "radar"
    const val TAB_ALERTS = "alerts"

    fun createOpenAppIntent(
        context: Context,
        locationId: String,
        targetTab: String = TAB_WEATHER
    ): Intent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_WIDGET_LOCATION_ID, locationId)
        putExtra(EXTRA_WIDGET_TARGET_TAB, targetTab)
    }
}

data class WidgetAlertBadge(
    val label: String,
    val severity: AlertSeverity,
    val isOfficial: Boolean
)

data class WidgetRainBar(
    val timeLabel: String,
    val mmPer15Min: Double,
    val intensityFraction: Float, // 0f..1f
    val isHeavy: Boolean
)

data class WidgetRainSummary(
    val headlineNl: String,
    val isWet: Boolean,
    val peakMmPer15Min: Double,
    val bars: List<WidgetRainBar>
)

data class WidgetWeatherData(
    val appWidgetId: Int,
    val location: SavedLocation,
    val isFollowingActive: Boolean,
    val snapshot: WeatherSnapshot?,
    val scene: OledLiquidGlassScene,
    val appearance: WidgetAppearance,
    val surface: ResolvedWidgetSurface,
    val preferences: UserPreferences,
    val topAlert: WidgetAlertBadge?,
    val rainSummary: WidgetRainSummary,
    val upcomingHours: List<HourlyForecast>,
    val upcomingDays: List<DailyForecast>,
    val updatedTimeLabel: String,
    val isRefreshing: Boolean,
    val isStaleOffline: Boolean,
    val lastSyncError: String?,
    val revision: Long
)

object WidgetIconMapper {
    @DrawableRes
    fun iconResForWmo(weatherCode: Int, isDay: Boolean): Int = when {
        weatherCode in listOf(95, 96, 99) -> R.drawable.ic_widget_storm
        weatherCode in listOf(71, 73, 75, 77, 85, 86) -> R.drawable.ic_widget_snow
        weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) -> R.drawable.ic_widget_rain
        weatherCode in listOf(45, 48) -> R.drawable.ic_widget_fog
        weatherCode == 0 -> if (isDay) R.drawable.ic_widget_sun else R.drawable.ic_widget_moon
        weatherCode in listOf(1, 2) -> if (isDay) R.drawable.ic_widget_partly_cloudy else R.drawable.ic_widget_cloudy
        else -> R.drawable.ic_widget_cloudy
    }
}

/**
 * Pure, unit-testable 2-hour precipitation summarizer for widgets (8 quarter-hour steps).
 */
object WidgetRainSummaryCalculator {
    private val nlLocale = Locale("nl", "NL")

    fun summarize(
        minutely15: List<MinutelyPrecipitation>,
        hourly: List<HourlyForecast>,
        prefs: UserPreferences = UserPreferences()
    ): WidgetRainSummary {
        val steps = minutely15.take(8)
        if (steps.isEmpty()) {
            // Fallback to first 2 hours when 15-min data is unavailable
            val nextTwoHours = hourly.take(2)
            val maxHourMm = nextTwoHours.maxOfOrNull { it.precipitationMm } ?: 0.0
            val maxProb = nextTwoHours.maxOfOrNull { it.precipitationProbability } ?: 0
            val bars = (0 until 8).map { idx ->
                val hourSample = nextTwoHours.getOrNull(idx / 4)
                val mm15 = (hourSample?.precipitationMm ?: 0.0) / 4.0
                WidgetRainBar(
                    timeLabel = when (idx) {
                        0 -> "Nu"
                        2 -> "+30m"
                        4 -> "+1u"
                        7 -> "+2u"
                        else -> ""
                    },
                    mmPer15Min = mm15,
                    intensityFraction = normalizeBarFraction(mm15),
                    isHeavy = mm15 >= 0.8
                )
            }
            val headline = when {
                maxHourMm >= 0.2 -> "Neerslag verwacht · ${WeatherFormatters.formatPrecipitation(maxHourMm, prefs.precipitationUnit)}/u"
                maxProb >= 50 -> "Kans op bui ($maxProb%) komende 2 uur"
                else -> "Droog komende 2 uur"
            }
            return WidgetRainSummary(
                headlineNl = headline,
                isWet = maxHourMm >= 0.2 || maxProb >= 50,
                peakMmPer15Min = maxHourMm / 4.0,
                bars = bars
            )
        }

        val maxMm = steps.maxOfOrNull { it.precipitationMm } ?: 0.0
        val scaleMax = max(1.6, maxMm)
        val bars = steps.mapIndexed { idx, step ->
            WidgetRainBar(
                timeLabel = when (idx) {
                    0 -> "Nu"
                    2 -> "+30m"
                    4 -> "+1u"
                    steps.lastIndex -> "+2u"
                    else -> ""
                },
                mmPer15Min = step.precipitationMm,
                intensityFraction = if (step.precipitationMm < 0.05) {
                    0f
                } else {
                    (step.precipitationMm / scaleMax).toFloat().coerceIn(0.18f, 1f)
                },
                isHeavy = step.precipitationMm >= 0.8
            )
        }

        val firstWetIdx = steps.indexOfFirst { it.precipitationMm >= 0.1 }
        if (firstWetIdx < 0) {
            return WidgetRainSummary(
                headlineNl = "Droog komende 2 uur",
                isWet = false,
                peakMmPer15Min = 0.0,
                bars = bars
            )
        }

        val peakPerHour = maxMm * 4.0
        val peakStr = String.format(nlLocale, "%.1f mm/u", peakPerHour)

        val headline = if (firstWetIdx == 0) {
            val dryAfterIdx = steps.drop(1).indexOfFirst { it.precipitationMm < 0.08 }
            val intensity = when {
                maxMm >= 1.2 -> "Flinke regen"
                maxMm >= 0.4 -> "Regen nu"
                else -> "Lichte regen"
            }
            if (dryAfterIdx >= 0) {
                val dryTime = steps[dryAfterIdx + 1].timeLabel
                "$intensity · droog rond $dryTime"
            } else {
                "$intensity · piek $peakStr"
            }
        } else {
            val minsAway = firstWetIdx * 15
            val label = if (maxMm >= 0.8) "Buien" else "Regen"
            "$label over $minsAway min · $peakStr"
        }

        return WidgetRainSummary(
            headlineNl = headline,
            isWet = true,
            peakMmPer15Min = maxMm,
            bars = bars
        )
    }

    private fun normalizeBarFraction(mm15: Double): Float {
        if (mm15 < 0.05) return 0f
        return (mm15 / 1.6).toFloat().coerceIn(0.18f, 1f)
    }
}

object WidgetWeatherLoader {
    private val nlLocale = Locale("nl", "NL")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", nlLocale)

    suspend fun loadForWidget(
        context: Context,
        appWidgetId: Int,
        nowInstant: Instant = Instant.now()
    ): WidgetWeatherData = withContext(Dispatchers.IO) {
        val container = AppContainer.getInstance(context)
        val configStore = WidgetConfigStore(context)

        container.locationRepository.ensureDefaultLocations()
        val binding = configStore.getBinding(appWidgetId)
        val globalSettings = configStore.getGlobalSettings()
        val savedLocations = container.locationRepository.savedLocations.first()
        val activeLocation = container.locationRepository.activeLocation.first()
        val appPrefs = container.preferencesStore.preferencesFlow.first()
        val userPrefs = WidgetSettingsResolver.resolveEffectivePreferences(appPrefs, globalSettings, binding)
        val effectiveInterval = WidgetSettingsResolver.resolveEffectiveInterval(globalSettings, binding)
        val effectiveAppearance = WidgetSettingsResolver.resolveEffectiveAppearance(globalSettings, binding)
        val alertPrefs = container.preferencesStore.alertPreferencesFlow.first()

        val resolvedLocation = resolveBoundLocation(
            binding = binding,
            savedLocations = savedLocations,
            activeLocation = activeLocation
        )

        val snapshot = container.weatherRepository.observeCachedWeather(resolvedLocation.id).first()
        val needsRefresh = WidgetSettingsResolver.shouldAutoRefreshSnapshot(
            fetchedAtEpochMs = snapshot?.fetchedAtEpochMs,
            interval = effectiveInterval,
            nowEpochMs = nowInstant.toEpochMilli()
        )
        if (needsRefresh && !binding.isRefreshing) {
            // Never block provideGlance on network I/O; trigger deduplicated expedited sync instead
            WidgetRefreshScheduler.triggerImmediateSync(context, replaceExisting = false)
        }

        val officialAlerts = container.alertsRepository.observeCachedAlerts(resolvedLocation.countryCode).first()

        val today = snapshot?.daily?.firstOrNull()
        val solarPhase = SolarPhaseResolver.resolve(
            timezoneId = resolvedLocation.timezone,
            sunriseIso = today?.sunriseIso,
            sunsetIso = today?.sunsetIso,
            fallbackIsDay = snapshot?.current?.isDay,
            nowInstant = nowInstant
        )
        val rawAtmosphere = snapshot?.current?.let {
            WeatherFormatters.wmoAtmosphere(it.weatherCode, it.isDay)
        } ?: WeatherAtmosphere.PARTLY_CLOUDY

        // Always keep OLED Liquid Crystal aesthetic vibrant on home screen while respecting user theme
        val scene = resolveOledLiquidGlassScene(
            themePreference = userPrefs.themePreference,
            systemDark = true,
            solarPhase = solarPhase,
            rawAtmosphere = rawAtmosphere
        )
        val surface = WidgetOledBackdropRenderer.resolveSurface(scene, effectiveAppearance)

        val localAlerts = if (snapshot != null) {
            LocalWeatherAlertEvaluator.evaluate(
                location = resolvedLocation,
                snapshot = snapshot,
                alertPrefs = alertPrefs,
                userPrefs = userPrefs
            )
        } else {
            emptyList()
        }

        val topOfficial = officialAlerts?.alerts
            ?.let { OfficialAlertLocationMatcher.filterForLocation(it, resolvedLocation) }
            ?.maxByOrNull { it.severity.priority }
        val topLocal = localAlerts.firstOrNull()
        val topAlert = when {
            topOfficial != null && (topLocal == null || topOfficial.severity.priority >= topLocal.severity.priority) ->
                WidgetAlertBadge(
                    label = "${topOfficial.severity.codeLabelNl}: ${topOfficial.eventType}",
                    severity = topOfficial.severity,
                    isOfficial = true
                )
            topLocal != null ->
                WidgetAlertBadge(
                    label = topLocal.title.substringBefore(" in "),
                    severity = topLocal.severity,
                    isOfficial = false
                )
            else -> null
        }

        val rainSummary = WidgetRainSummaryCalculator.summarize(
            minutely15 = snapshot?.minutely15.orEmpty(),
            hourly = snapshot?.hourly.orEmpty(),
            prefs = userPrefs
        )

        val zoneId = runCatching { ZoneId.of(resolvedLocation.timezone) }.getOrElse { ZoneId.systemDefault() }
        val updatedLabel = snapshot?.fetchedAtEpochMs?.let { epoch ->
            Instant.ofEpochMilli(epoch).atZone(zoneId).format(timeFormatter)
        } ?: "--:--"

        val ageMinutes = snapshot?.let { ((nowInstant.toEpochMilli() - it.fetchedAtEpochMs) / 60_000L) } ?: Long.MAX_VALUE
        val staleThreshold = WidgetSettingsResolver.staleThresholdMinutes(effectiveInterval)
        val isStaleOffline = snapshot != null && (ageMinutes > staleThreshold || !binding.lastSyncError.isNullOrBlank())

        WidgetWeatherData(
            appWidgetId = appWidgetId,
            location = resolvedLocation,
            isFollowingActive = binding.followActiveLocation,
            snapshot = snapshot,
            scene = scene,
            appearance = effectiveAppearance,
            surface = surface,
            preferences = userPrefs,
            topAlert = topAlert,
            rainSummary = rainSummary,
            upcomingHours = snapshot?.hourly?.take(5).orEmpty(),
            upcomingDays = snapshot?.daily?.take(5).orEmpty(),
            updatedTimeLabel = updatedLabel,
            isRefreshing = binding.isRefreshing,
            isStaleOffline = isStaleOffline,
            lastSyncError = binding.lastSyncError,
            revision = binding.revision
        )
    }

    fun resolveBoundLocation(
        binding: WidgetBinding,
        savedLocations: List<SavedLocation>,
        activeLocation: SavedLocation
    ): SavedLocation {
        if (!binding.followActiveLocation && !binding.pinnedLocationId.isNullOrBlank()) {
            savedLocations.firstOrNull { it.id == binding.pinnedLocationId }?.let { return it }
        }
        return activeLocation
    }

    fun formatCompactDayNl(dateIso: String, index: Int): String {
        if (index == 0) return "Vandaag"
        if (index == 1) return "Morgen"
        return WeatherFormatters.formatDayLabelNl(dateIso, index).substringBefore(" ").replace(".", "")
    }

    fun formatCompactWind(speedKmh: Double, gustsKmh: Double, dirDeg: Int, prefs: UserPreferences): String {
        val dir = WeatherFormatters.windDirectionCompassNl(dirDeg)
        val speed = WeatherFormatters.formatWind(speedKmh, prefs.windUnit)
        return if (gustsKmh >= speedKmh + 14.0 && gustsKmh >= 40.0) {
            val gustLabel = WeatherFormatters.formatWind(gustsKmh, prefs.windUnit)
            "$dir $speed (stoten $gustLabel)"
        } else {
            "$dir $speed"
        }
    }
}
