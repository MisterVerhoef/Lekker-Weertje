package nl.misterverhoef.lekkerweertje.core.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import nl.misterverhoef.lekkerweertje.core.data.AppContainer
import nl.misterverhoef.lekkerweertje.core.domain.AlertSchedulePolicy
import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlertEvaluator
import nl.misterverhoef.lekkerweertje.core.domain.OfficialAlertLocationMatcher
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Play-compliant periodic background worker that refreshes live weather & official alerts
 * for the user's active location, respects quiet hours at night, sends the optional daily
 * morning briefing, and notifies on newly triggered rain or severe weather alerts.
 */
class WeatherAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = AppContainer.getInstance(applicationContext)
        val alertPrefs = container.preferencesStore.alertPreferencesFlow.first()
        if (!alertPrefs.notificationsEnabled || !WeatherAlertNotifier.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val userPrefs = container.preferencesStore.preferencesFlow.first()
        val activeLocation = container.locationRepository.activeLocation.first()
        val zoneId = runCatching { ZoneId.of(activeLocation.timezone) }.getOrElse { ZoneId.of("Europe/Amsterdam") }
        val localNow = ZonedDateTime.now(zoneId)
        val todayDateIso = localNow.toLocalDate().toString()

        val weatherSnapshot = container.weatherRepository.refreshWeather(activeLocation).getOrNull()
        val officialSnapshot = if (alertPrefs.officialWarningsPushEnabled) {
            container.alertsRepository.refreshAlerts(activeLocation.countryCode).getOrNull()
        } else {
            null
        }

        if (weatherSnapshot != null) {
            nl.misterverhoef.lekkerweertje.feature.widgets.WidgetSyncManager.updateAllWidgets(applicationContext)

            // Daily morning weather briefing (at most once per calendar date)
            val lastBriefingDate = container.preferencesStore.getLastMorningBriefingDate()
            if (AlertSchedulePolicy.isMorningBriefingDue(
                    localTime = localNow.toLocalTime(),
                    todayDateIso = todayDateIso,
                    lastSentDateIso = lastBriefingDate,
                    prefs = alertPrefs
                )
            ) {
                val posted = WeatherAlertNotifier.notifyMorningBriefing(
                    context = applicationContext,
                    locationName = activeLocation.name,
                    snapshot = weatherSnapshot,
                    userPrefs = userPrefs
                )
                if (posted) {
                    container.preferencesStore.markMorningBriefingSent(todayDateIso)
                }
            }
        }

        val localAlerts = if (weatherSnapshot != null) {
            LocalWeatherAlertEvaluator.evaluate(
                location = activeLocation,
                snapshot = weatherSnapshot,
                alertPrefs = alertPrefs,
                userPrefs = userPrefs
            )
        } else {
            emptyList()
        }

        val topOfficial = officialSnapshot?.alerts
            ?.let { OfficialAlertLocationMatcher.filterForLocation(it, activeLocation) }
            ?.firstOrNull()
        if (localAlerts.isEmpty() && topOfficial == null) {
            return Result.success()
        }

        val maxSeverity = (localAlerts.map { it.severity } + listOfNotNull(topOfficial?.severity))
            .maxByOrNull { it.priority } ?: AlertSeverity.GREEN

        if (AlertSchedulePolicy.shouldSuppressAlertInQuietHours(localNow.hour, maxSeverity, alertPrefs)) {
            return Result.success()
        }

        val signature = buildString {
            append(activeLocation.id)
            append("|")
            append(localAlerts.joinToString(",") { "${it.type.name}:${it.severity.name}" })
            append("|")
            append(topOfficial?.id.orEmpty())
        }

        if (container.preferencesStore.shouldNotifyForSignature(signature)) {
            if (localAlerts.isNotEmpty()) {
                WeatherAlertNotifier.notifyLocalAlerts(applicationContext, activeLocation.name, localAlerts)
            }
            if (topOfficial != null) {
                WeatherAlertNotifier.notifyOfficialAlert(applicationContext, topOfficial)
            }
            container.preferencesStore.markNotifiedSignature(signature)
        }

        return Result.success()
    }
}

object WeatherAlertScheduler {
    private const val UNIQUE_WORK_NAME = "lekker_weertje_location_alerts"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<WeatherAlertWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
