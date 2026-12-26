package nl.misterverhoef.lekkerweertje.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.misterverhoef.lekkerweertje.core.data.AppContainer
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import java.util.concurrent.TimeUnit

object WidgetActionKeys {
    val APP_WIDGET_ID = ActionParameters.Key<Int>("app_widget_id")
    val LOCATION_ID = ActionParameters.Key<String>("location_id")
}

/**
 * Zero-argument Glance ActionCallback triggered by tapping the refresh icon on any weather widget.
 * Refreshes weather & official alerts for the widget's bound location and pushes updates to all
 * active widgets showing that city.
 */
class RefreshWeatherWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { manager.getAppWidgetId(glanceId) }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val configStore = WidgetConfigStore(context)

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            configStore.setRefreshing(appWidgetId, isRefreshing = true)
            WidgetSyncManager.updateWidgetInstance(context, glanceId)
        }

        val container = AppContainer.getInstance(context)
        var syncError: String? = null
        withContext(Dispatchers.IO) {
            container.locationRepository.ensureDefaultLocations()
            val savedLocations = container.locationRepository.savedLocations.first()
            val activeLocation = container.locationRepository.activeLocation.first()
            val requestedLocId = parameters[WidgetActionKeys.LOCATION_ID]
            val binding = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                configStore.getBinding(appWidgetId)
            } else {
                null
            }

            val targetLocation = when {
                !requestedLocId.isNullOrBlank() ->
                    savedLocations.firstOrNull { it.id == requestedLocId } ?: activeLocation
                binding != null ->
                    WidgetWeatherLoader.resolveBoundLocation(binding, savedLocations, activeLocation)
                else -> activeLocation
            }

            val weatherResult = container.weatherRepository.refreshWeather(targetLocation)
            if (weatherResult.isFailure) {
                syncError = "Offline · cache"
            }
            // Refresh official country alerts independently
            runCatching { container.alertsRepository.refreshAlerts(targetLocation.countryCode) }
        }

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            configStore.setRefreshing(appWidgetId, isRefreshing = false, errorMessage = syncError)
        }

        WidgetSyncManager.updateAllWidgets(context)
        WidgetRefreshScheduler.syncSchedule(context)
    }
}

/**
 * Periodic 30-minute background worker that deduplicates all unique locations bound across
 * placed widgets, refreshes weather & alerts once per unique city, and updates all widgets.
 */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val allIds = WidgetSyncManager.getAllPlacedAppWidgetIds(applicationContext)
        if (allIds.isEmpty()) {
            WidgetRefreshScheduler.cancel(applicationContext)
            return Result.success()
        }

        val container = AppContainer.getInstance(applicationContext)
        val configStore = WidgetConfigStore(applicationContext)

        withContext(Dispatchers.IO) {
            container.locationRepository.ensureDefaultLocations()
            val savedLocations = container.locationRepository.savedLocations.first()
            val activeLocation = container.locationRepository.activeLocation.first()
            val bindings = configStore.getBindingsForIds(allIds)

            // Deduplicate unique locations across all placed widgets to save battery & data
            val uniqueLocations = linkedMapOf<String, SavedLocation>()
            allIds.forEach { widgetId ->
                val binding = bindings[widgetId] ?: WidgetBinding(widgetId)
                val loc = WidgetWeatherLoader.resolveBoundLocation(binding, savedLocations, activeLocation)
                uniqueLocations[loc.id] = loc
            }

            val refreshedCountries = mutableSetOf<String>()
            uniqueLocations.values.forEach { location ->
                runCatching { container.weatherRepository.refreshWeather(location) }
                if (refreshedCountries.add(location.countryCode.uppercase())) {
                    runCatching { container.alertsRepository.refreshAlerts(location.countryCode) }
                }
            }

            configStore.bumpRevision(allIds)
        }

        WidgetSyncManager.updateAllWidgets(applicationContext)
        return Result.success()
    }
}

object WidgetRefreshScheduler {
    private const val PERIODIC_WORK_NAME = "lekker_weertje_widget_refresh_30m"
    private const val IMMEDIATE_WORK_NAME = "lekker_weertje_widget_refresh_now"

    fun syncSchedule(context: Context, forceUpdate: Boolean = false) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            syncScheduleNow(appContext, forceUpdate = forceUpdate)
        }
    }

    suspend fun syncScheduleNow(context: Context, forceUpdate: Boolean = false) {
        val appContext = context.applicationContext
        val allIds = WidgetSyncManager.getAllPlacedAppWidgetIds(appContext)
        val configStore = WidgetConfigStore(appContext)
        if (allIds.isEmpty()) {
            cancel(appContext)
            configStore.setLastScheduledIntervalMinutes(-1L)
            return
        }

        val globalSettings = configStore.getGlobalSettings()
        val bindings = configStore.getBindingsForIds(allIds).values
        val intervalMinutes = WidgetSettingsResolver.resolveWorkManagerIntervalMinutes(globalSettings, bindings)
        if (intervalMinutes == null || intervalMinutes < 15L) {
            cancel(appContext)
            configStore.setLastScheduledIntervalMinutes(0L)
            return
        }

        val lastScheduled = configStore.getLastScheduledIntervalMinutes()
        val policy = if (forceUpdate || lastScheduled != intervalMinutes) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(intervalMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            policy,
            request
        )
        configStore.setLastScheduledIntervalMinutes(intervalMinutes)
    }

    fun triggerImmediateSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(PERIODIC_WORK_NAME)
    }
}

data class PlacedWidgetInfo(
    val appWidgetId: Int,
    val typeLabelNl: String
)

object WidgetSyncManager {
    private val allWidgets: List<GlanceAppWidget> = listOf(
        CurrentWeatherGlanceWidget(),
        RainHourlyGlanceWidget(),
        ExtendedForecastGlanceWidget()
    )

    fun getPlacedWidgetsInfo(context: Context): List<PlacedWidgetInfo> {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            ComponentName(context, CurrentWeatherWidgetReceiver::class.java) to "Actueel weer (2×2 / 4×1)",
            ComponentName(context, RainHourlyWidgetReceiver::class.java) to "Regen & uren (4×2)",
            ComponentName(context, ExtendedForecastWidgetReceiver::class.java) to "5-daags overzicht (4×3)"
        )
        return providers.flatMap { (component, label) ->
            runCatching { appWidgetManager.getAppWidgetIds(component).toList() }
                .getOrDefault(emptyList())
                .map { id -> PlacedWidgetInfo(appWidgetId = id, typeLabelNl = label) }
        }
    }

    fun getAllPlacedAppWidgetIds(context: Context): List<Int> =
        getPlacedWidgetsInfo(context).map { it.appWidgetId }

    fun getPlacedWidgetCount(context: Context): Int = getAllPlacedAppWidgetIds(context).size

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val pairs: List<Pair<Class<*>, GlanceAppWidget>> = listOf(
            CurrentWeatherWidgetReceiver::class.java to CurrentWeatherGlanceWidget(),
            RainHourlyWidgetReceiver::class.java to RainHourlyGlanceWidget(),
            ExtendedForecastWidgetReceiver::class.java to ExtendedForecastGlanceWidget()
        )
        pairs.forEach { (receiverClass, widget) ->
            val ids = runCatching {
                appWidgetManager.getAppWidgetIds(ComponentName(appContext, receiverClass))
            }.getOrNull()
            if (ids != null && ids.isNotEmpty()) {
                runCatching { widget.updateAll(appContext) }
            }
        }
    }

    suspend fun updateWidgetInstance(context: Context, glanceId: GlanceId) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        allWidgets.forEach { widget ->
            val ids = runCatching { manager.getGlanceIds(widget::class.java) }.getOrDefault(emptyList())
            if (glanceId in ids) {
                runCatching { widget.update(appContext, glanceId) }
            }
        }
    }

    suspend fun updateByAppWidgetId(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val glanceId = runCatching { manager.getGlanceIdBy(appWidgetId) }.getOrNull() ?: return
        updateWidgetInstance(appContext, glanceId)
    }
}
