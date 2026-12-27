package nl.misterverhoef.lekkerweertje.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import nl.misterverhoef.lekkerweertje.core.data.AppContainer
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import java.util.concurrent.TimeUnit

object WidgetActionKeys {
    val APP_WIDGET_ID = ActionParameters.Key<Int>("app_widget_id")
    val LOCATION_ID = ActionParameters.Key<String>("location_id")
}

private const val WIDGET_WEATHER_TIMEOUT_MS = 7_000L
private const val WIDGET_ALERTS_TIMEOUT_MS = 3_500L
private const val RECEIVER_SYNC_BUDGET_MS = 7_500L

/**
 * Shared base receiver for all 3 Glance widgets.
 * Bridges Android's native AppWidgetService periodic wakeups (updatePeriodMillis=30m)
 * directly into a fast, bounded refresh so aggressive OEM battery managers (Honor MagicOS,
 * Xiaomi, Samsung) still update widgets reliably even when WorkManager is deferred.
 */
abstract class BaseWeatherGlanceWidgetReceiver : GlanceAppWidgetReceiver() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        if (appWidgetIds.isEmpty()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val idsList = appWidgetIds.toList()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WidgetRefreshScheduler.syncScheduleNow(appContext)
                val synced = withTimeoutOrNull(RECEIVER_SYNC_BUDGET_MS) {
                    WidgetFastSyncEngine.refreshWidgetsIfDue(
                        context = appContext,
                        appWidgetIds = idsList
                    )
                }
                if (synced == null) {
                    // Network took longer than receiver budget — hand off to expedited WorkManager
                    WidgetRefreshScheduler.triggerImmediateSync(appContext, replaceExisting = false)
                }
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshScheduler.syncSchedule(context, forceUpdate = true)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WidgetConfigStore(appContext).removeBindings(appWidgetIds)
                WidgetRefreshScheduler.syncScheduleNow(appContext)
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefreshScheduler.syncSchedule(context)
    }
}

/**
 * Re-arms periodic widget updates and triggers an expedited catch-up sync after device reboot
 * or app update without requiring the user to open the app first.
 */
class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val allIds = WidgetSyncManager.getAllPlacedAppWidgetIds(appContext)
                if (allIds.isNotEmpty()) {
                    WidgetRefreshScheduler.syncScheduleNow(appContext, forceUpdate = true)
                    WidgetRefreshScheduler.triggerImmediateSync(appContext, replaceExisting = false)
                }
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }
}

/**
 * Shared fast parallel widget data refresh engine used by manual taps, native onUpdate wakeups,
 * and WorkManager background syncs.
 */
internal object WidgetFastSyncEngine {

    /**
     * Checks whether any of [appWidgetIds] have missing or overdue cached snapshots according
     * to their effective refresh interval. Refreshes only the overdue unique locations in parallel
     * and pushes updated RemoteViews.
     *
     * Returns true if up-to-date or refreshed cleanly; false if a refresh failed (offline).
     */
    suspend fun refreshWidgetsIfDue(
        context: Context,
        appWidgetIds: Collection<Int>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        if (appWidgetIds.isEmpty()) return@withContext true

        val container = AppContainer.getInstance(context)
        val configStore = WidgetConfigStore(context)
        container.locationRepository.ensureDefaultLocations()

        val globalSettings = configStore.getGlobalSettings()
        val savedLocations = container.locationRepository.savedLocations.first()
        val activeLocation = container.locationRepository.activeLocation.first()
        val bindings = configStore.getBindingsForIds(appWidgetIds)

        val dueLocations = linkedMapOf<String, SavedLocation>()
        val dueWidgetIds = mutableListOf<Int>()

        for (widgetId in appWidgetIds) {
            val binding = bindings[widgetId] ?: WidgetBinding(widgetId)
            val effectiveInterval = WidgetSettingsResolver.resolveEffectiveInterval(globalSettings, binding)
            val loc = WidgetWeatherLoader.resolveBoundLocation(binding, savedLocations, activeLocation)
            val cached = container.weatherRepository.observeCachedWeather(loc.id).first()
            val isDue = WidgetSettingsResolver.shouldAutoRefreshSnapshot(
                fetchedAtEpochMs = cached?.fetchedAtEpochMs,
                interval = effectiveInterval,
                nowEpochMs = nowEpochMs
            )
            if (isDue) {
                dueLocations[loc.id] = loc
                dueWidgetIds += widgetId
            }
        }

        if (dueLocations.isEmpty()) return@withContext true

        val anySuccess = refreshLocationsFastInParallel(
            container = container,
            locations = dueLocations.values
        )

        configStore.bumpRevision(dueWidgetIds)
        WidgetSyncManager.updateAllWidgets(context)
        anySuccess
    }

    /**
     * Immediately fetches fresh weather & alerts in parallel for all currently placed widgets
     * regardless of cache age, then updates all widgets.
     */
    suspend fun forceRefreshAllPlacedWidgets(context: Context): Boolean = withContext(Dispatchers.IO) {
        val allIds = WidgetSyncManager.getAllPlacedAppWidgetIds(context)
        if (allIds.isEmpty()) return@withContext false

        val container = AppContainer.getInstance(context)
        val configStore = WidgetConfigStore(context)
        container.locationRepository.ensureDefaultLocations()

        val savedLocations = container.locationRepository.savedLocations.first()
        val activeLocation = container.locationRepository.activeLocation.first()
        val bindings = configStore.getBindingsForIds(allIds)

        val uniqueLocations = linkedMapOf<String, SavedLocation>()
        allIds.forEach { widgetId ->
            val binding = bindings[widgetId] ?: WidgetBinding(widgetId)
            val loc = WidgetWeatherLoader.resolveBoundLocation(binding, savedLocations, activeLocation)
            uniqueLocations[loc.id] = loc
        }

        val anySuccess = refreshLocationsFastInParallel(
            container = container,
            locations = uniqueLocations.values
        )
        configStore.bumpRevision(allIds)
        WidgetSyncManager.updateAllWidgets(context)
        anySuccess
    }

    /**
     * Fetches core forecast data for all [locations] and country alerts in parallel with strict
     * cancellation-aware timeouts so widget refreshes complete in ~0.4s–1.5s instead of hanging.
     */
    suspend fun refreshLocationsFastInParallel(
        container: AppContainer,
        locations: Collection<SavedLocation>
    ): Boolean = supervisorScope {
        if (locations.isEmpty()) return@supervisorScope true

        val uniqueCountries = locations.map { it.countryCode.uppercase() }.distinct()
        val weatherJobs = locations.map { location ->
            async {
                withTimeoutOrNull(WIDGET_WEATHER_TIMEOUT_MS) {
                    container.weatherRepository.refreshWeatherFastForWidget(location)
                }?.isSuccess == true
            }
        }
        val alertJobs = uniqueCountries.map { countryCode ->
            async {
                withTimeoutOrNull(WIDGET_ALERTS_TIMEOUT_MS) {
                    runCatching { container.alertsRepository.refreshAlerts(countryCode) }
                }
            }
        }

        val weatherResults = weatherJobs.awaitAll()
        alertJobs.awaitAll()
        weatherResults.any { it }
    }
}

/**
 * Zero-argument Glance ActionCallback triggered by tapping the refresh icon on any weather widget.
 * Uses fast parallel fetching with strict timeouts and a NonCancellable finally block so the
 * widget refreshes in <1s and can never stay stuck on "Verversen...".
 */
class RefreshWeatherWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val appWidgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { manager.getAppWidgetId(glanceId) }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val configStore = WidgetConfigStore(appContext)

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            configStore.setRefreshing(appWidgetId, isRefreshing = true)
            WidgetSyncManager.updateWidgetInstance(appContext, glanceId)
        }

        val container = AppContainer.getInstance(appContext)
        var syncError: String? = null
        var weatherSucceeded = false

        try {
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

                supervisorScope {
                    val weatherDeferred = async {
                        withTimeoutOrNull(WIDGET_WEATHER_TIMEOUT_MS) {
                            container.weatherRepository.refreshWeatherFastForWidget(targetLocation)
                        }
                    }
                    val alertsDeferred = async {
                        withTimeoutOrNull(WIDGET_ALERTS_TIMEOUT_MS) {
                            runCatching { container.alertsRepository.refreshAlerts(targetLocation.countryCode) }
                        }
                    }

                    val weatherResult = weatherDeferred.await()
                    weatherSucceeded = weatherResult?.isSuccess == true
                    if (!weatherSucceeded) {
                        syncError = "Offline · cache"
                    }
                    alertsDeferred.await()
                }
            }
        } catch (_: Throwable) {
            syncError = "Offline · cache"
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    configStore.setRefreshing(appWidgetId, isRefreshing = false, errorMessage = syncError)
                }
                WidgetSyncManager.updateWidgetInstance(appContext, glanceId)
                WidgetSyncManager.updateAllWidgets(appContext)
                if (!weatherSucceeded) {
                    // Queue an expedited background sync once connectivity recovers
                    WidgetRefreshScheduler.triggerImmediateSync(appContext, replaceExisting = false)
                }
                WidgetRefreshScheduler.syncScheduleNow(appContext)
            }
        }
    }
}

/**
 * Periodic & expedited background worker that deduplicates all unique locations bound across
 * placed widgets, refreshes weather & alerts in parallel, and pushes updates to all widgets.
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

        val anySuccess = withContext(Dispatchers.IO) {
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

            val succeeded = WidgetFastSyncEngine.refreshLocationsFastInParallel(
                container = container,
                locations = uniqueLocations.values
            )
            configStore.bumpRevision(allIds)
            succeeded
        }

        WidgetSyncManager.updateAllWidgets(applicationContext)
        return if (!anySuccess && runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}

object WidgetRefreshScheduler {
    private const val PERIODIC_WORK_NAME = "lekker_weertje_widget_refresh_30m"
    private const val IMMEDIATE_WORK_NAME = "lekker_weertje_widget_refresh_now"

    fun syncSchedule(context: Context, forceUpdate: Boolean = false) {
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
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

        val flexMinutes = (intervalMinutes / 3L).coerceAtLeast(5L)
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(
            intervalMinutes,
            TimeUnit.MINUTES,
            flexMinutes,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            policy,
            request
        )
        configStore.setLastScheduledIntervalMinutes(intervalMinutes)
    }

    fun triggerImmediateSync(
        context: Context,
        replaceExisting: Boolean = true
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val builder = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setConstraints(constraints)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }

        val policy = if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            policy,
            builder.build()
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
        supervisorScope {
            pairs.map { (receiverClass, widget) ->
                async {
                    val ids = runCatching {
                        appWidgetManager.getAppWidgetIds(ComponentName(appContext, receiverClass))
                    }.getOrNull()
                    if (ids != null && ids.isNotEmpty()) {
                        runCatching { widget.updateAll(appContext) }
                    }
                }
            }.awaitAll()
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
