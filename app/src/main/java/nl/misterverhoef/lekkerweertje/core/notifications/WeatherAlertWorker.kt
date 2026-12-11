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
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlertEvaluator
import java.util.concurrent.TimeUnit

/**
 * Play-compliant periodic background worker that refreshes live weather & official alerts
 * for the user's active location and notifies on newly triggered rain or severe weather alerts.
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

        val weatherSnapshot = container.weatherRepository.refreshWeather(activeLocation).getOrNull()
        val officialSnapshot = if (alertPrefs.officialWarningsPushEnabled) {
            container.alertsRepository.refreshAlerts(activeLocation.countryCode).getOrNull()
        } else {
            null
        }

        if (weatherSnapshot != null) {
            nl.misterverhoef.lekkerweertje.feature.widgets.WidgetSyncManager.updateAllWidgets(applicationContext)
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

        val topOfficial = officialSnapshot?.alerts?.firstOrNull()
        if (localAlerts.isEmpty() && topOfficial == null) {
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
