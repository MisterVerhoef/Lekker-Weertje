package nl.misterverhoef.lekkerweertje.core.data

import android.content.Context
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import nl.misterverhoef.lekkerweertje.core.data.local.AlertCacheEntity
import nl.misterverhoef.lekkerweertje.core.data.local.AppDatabase
import nl.misterverhoef.lekkerweertje.core.data.local.CacheDao
import nl.misterverhoef.lekkerweertje.core.data.local.LocationDao
import nl.misterverhoef.lekkerweertje.core.data.local.ModelCacheEntity
import nl.misterverhoef.lekkerweertje.core.data.local.PreferencesStore
import nl.misterverhoef.lekkerweertje.core.data.local.SavedLocationEntity
import nl.misterverhoef.lekkerweertje.core.data.local.WeatherCacheEntity
import nl.misterverhoef.lekkerweertje.core.domain.AlertsSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.ModelComparisonSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.RadarTimeline
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.location.DeviceLocationProvider
import nl.misterverhoef.lekkerweertje.core.network.AlertsDataProvider
import nl.misterverhoef.lekkerweertje.core.network.MeteoAlarmClient
import nl.misterverhoef.lekkerweertje.core.network.NetworkConfig
import nl.misterverhoef.lekkerweertje.core.network.OpenMeteoClient
import nl.misterverhoef.lekkerweertje.core.network.RadarDataProvider
import nl.misterverhoef.lekkerweertje.core.network.RainViewerClient
import nl.misterverhoef.lekkerweertje.core.network.WeatherDataProvider
import okhttp3.OkHttpClient

class LocationRepository(
    private val locationDao: LocationDao,
    private val weatherProvider: WeatherDataProvider
) {
    val savedLocations: Flow<List<SavedLocation>> = locationDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val activeLocation: Flow<SavedLocation> = savedLocations.map { list ->
        list.firstOrNull { it.isActive } ?: list.firstOrNull() ?: DEFAULT_UTRECHT
    }

    suspend fun ensureDefaultLocations() {
        if (locationDao.count() == 0) {
            locationDao.upsertAll(
                listOf(
                    SavedLocationEntity.fromDomain(DEFAULT_UTRECHT),
                    SavedLocationEntity.fromDomain(DEFAULT_BRUSSEL),
                    SavedLocationEntity.fromDomain(DEFAULT_AMSTERDAM)
                )
            )
        }
    }

    suspend fun setActiveLocation(locationId: String) {
        locationDao.clearActive()
        locationDao.markActive(locationId)
    }

    suspend fun saveAndActivate(location: SavedLocation) {
        locationDao.clearActive()
        locationDao.upsert(SavedLocationEntity.fromDomain(location.copy(isActive = true)))
    }

    suspend fun toggleFavorite(locationId: String, isFavorite: Boolean) {
        locationDao.setFavorite(locationId, isFavorite)
    }

    suspend fun saveFavoriteAndActivate(location: SavedLocation) {
        locationDao.clearActive()
        locationDao.upsert(SavedLocationEntity.fromDomain(location.copy(isActive = true, isFavorite = true)))
    }

    suspend fun deleteLocation(locationId: String) {
        locationDao.deleteById(locationId)
        val remaining = locationDao.getFirst()
        if (remaining == null) {
            locationDao.upsert(SavedLocationEntity.fromDomain(DEFAULT_UTRECHT))
        } else if (!remaining.isActive) {
            locationDao.markActive(remaining.id)
        }
    }

    suspend fun searchEuropeanLocations(query: String): Result<List<SavedLocation>> = runCatching {
        weatherProvider.searchLocations(query)
    }

    companion object {
        val DEFAULT_UTRECHT = SavedLocation(
            id = "default_utrecht",
            name = "Utrecht",
            adminRegion = "Utrecht",
            countryName = "Nederland",
            countryCode = "NL",
            latitude = 52.0907,
            longitude = 5.1214,
            timezone = "Europe/Amsterdam",
            isActive = true,
            isFavorite = true,
            sortOrder = 0
        )

        val DEFAULT_AMSTERDAM = SavedLocation(
            id = "default_amsterdam",
            name = "Amsterdam",
            adminRegion = "Noord-Holland",
            countryName = "Nederland",
            countryCode = "NL",
            latitude = 52.3676,
            longitude = 4.9041,
            timezone = "Europe/Amsterdam",
            isActive = false,
            isFavorite = true,
            sortOrder = 1
        )

        val DEFAULT_BRUSSEL = SavedLocation(
            id = "default_brussel",
            name = "Brussel",
            adminRegion = "Brussel",
            countryName = "België",
            countryCode = "BE",
            latitude = 50.8503,
            longitude = 4.3517,
            timezone = "Europe/Brussels",
            isActive = false,
            isFavorite = false,
            sortOrder = 2
        )
    }
}

class WeatherRepository(
    private val cacheDao: CacheDao,
    private val provider: WeatherDataProvider,
    private val knmiObservationsProvider: nl.misterverhoef.lekkerweertje.core.network.KnmiObservationsProvider
) {
    private val json = NetworkConfig.json

    fun observeCachedWeather(locationId: String): Flow<WeatherSnapshot?> =
        cacheDao.observeWeather(locationId).map { entity ->
            entity?.let { runCatching { json.decodeFromString<WeatherSnapshot>(it.payloadJson) }.getOrNull() }
        }

    fun observeAllCachedWeather(): Flow<Map<String, WeatherSnapshot>> =
        cacheDao.observeAllWeather().map { entities ->
            buildMap {
                entities.forEach { entity ->
                    runCatching { json.decodeFromString<WeatherSnapshot>(entity.payloadJson) }
                        .getOrNull()
                        ?.let { put(entity.locationId, it) }
                }
            }
        }

    fun observeCachedModels(locationId: String): Flow<ModelComparisonSnapshot?> =
        cacheDao.observeModels(locationId).map { entity ->
            entity?.let { runCatching { json.decodeFromString<ModelComparisonSnapshot>(it.payloadJson) }.getOrNull() }
        }

    fun observeCachedLocationCount(): Flow<Int> = cacheDao.observeWeatherCacheCount()

    suspend fun refreshWeather(location: SavedLocation): Result<WeatherSnapshot> = runCatching {
        supervisorScope {
            val baseDeferred = async { provider.fetchWeather(location) }
            val knmiDeferred = async {
                withTimeoutOrNull(4_000L) {
                    runCatching { knmiObservationsProvider.fetchNearestObservation(location) }.getOrNull()
                }
            }
            val base = baseDeferred.await()
            val knmiObs = knmiDeferred.await()
            val enriched = if (knmiObs != null) {
                base.copy(
                    knmiObservation = knmiObs,
                    sourceAttribution = "Open-Meteo, KNMI EDR (${knmiObs.stationName}) & CAMS Europe"
                )
            } else {
                base
            }
            val encoded = json.encodeToString(WeatherSnapshot.serializer(), enriched)
            cacheDao.upsertWeather(
                WeatherCacheEntity(
                    locationId = location.id,
                    payloadJson = encoded,
                    fetchedAtEpochMs = enriched.fetchedAtEpochMs
                )
            )
            enriched
        }
    }

    /**
     * Single-request fast refresh tailored for Android Home Screen Widgets.
     * Skips secondary air-quality/pollen/KNMI station calls so updates finish in <1s
     * inside short Glance BroadcastReceiver and expedited WorkManager budgets, while
     * preserving previously cached pollen, AQI, and KNMI station readings for the main app.
     */
    suspend fun refreshWeatherFastForWidget(location: SavedLocation): Result<WeatherSnapshot> = runCatching {
        val existing = observeCachedWeather(location.id).first()
        val fresh = provider.fetchWidgetWeather(location)
        val merged = fresh.copy(
            airQuality = fresh.airQuality ?: existing?.airQuality,
            pollen = fresh.pollen ?: existing?.pollen,
            knmiObservation = fresh.knmiObservation ?: existing?.knmiObservation,
            sourceAttribution = existing?.knmiObservation?.let {
                "Open-Meteo, KNMI EDR (${it.stationName}) & CAMS Europe"
            } ?: fresh.sourceAttribution
        )
        val encoded = json.encodeToString(WeatherSnapshot.serializer(), merged)
        cacheDao.upsertWeather(
            WeatherCacheEntity(
                locationId = location.id,
                payloadJson = encoded,
                fetchedAtEpochMs = merged.fetchedAtEpochMs
            )
        )
        merged
    }

    suspend fun refreshModels(location: SavedLocation): Result<ModelComparisonSnapshot> = runCatching {
        val fresh = provider.fetchModelComparison(location)
        val encoded = json.encodeToString(ModelComparisonSnapshot.serializer(), fresh)
        cacheDao.upsertModels(
            ModelCacheEntity(
                locationId = location.id,
                payloadJson = encoded,
                fetchedAtEpochMs = fresh.fetchedAtEpochMs
            )
        )
        fresh
    }

    suspend fun clearAllCaches() {
        cacheDao.clearWeatherCache()
        cacheDao.clearModelCache()
        cacheDao.clearAlertCache()
    }
}

class RadarRepository(
    private val rainViewerProvider: RadarDataProvider,
    private val knmiWmsProvider: nl.misterverhoef.lekkerweertje.core.network.KnmiWmsRadarProvider
) {
    suspend fun fetchTimeline(source: nl.misterverhoef.lekkerweertje.core.domain.RadarSource): Result<RadarTimeline> =
        runCatching {
            when (source) {
                nl.misterverhoef.lekkerweertje.core.domain.RadarSource.KNMI_WMS ->
                    knmiWmsProvider.fetchKnmiRadarTimeline()
                nl.misterverhoef.lekkerweertje.core.domain.RadarSource.RAINVIEWER ->
                    rainViewerProvider.fetchRadarTimeline()
            }
        }
}

class AlertsRepository(
    private val cacheDao: CacheDao,
    private val provider: AlertsDataProvider
) {
    private val json = NetworkConfig.json

    fun observeCachedAlerts(countryCode: String): Flow<AlertsSnapshot?> =
        cacheDao.observeAlerts(countryCode.uppercase()).map { entity ->
            entity?.let { runCatching { json.decodeFromString<AlertsSnapshot>(it.payloadJson) }.getOrNull() }
        }

    suspend fun refreshAlerts(countryCode: String): Result<AlertsSnapshot> = runCatching {
        val upper = countryCode.uppercase()
        val fresh = provider.fetchAlertsForCountry(upper)
        val encoded = json.encodeToString(AlertsSnapshot.serializer(), fresh)
        cacheDao.upsertAlerts(
            AlertCacheEntity(
                countryCode = upper,
                payloadJson = encoded,
                fetchedAtEpochMs = fresh.fetchedAtEpochMs
            )
        )
        fresh
    }
}

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val okHttpClient: OkHttpClient = NetworkConfig.createOkHttpClient()
    val database: AppDatabase = AppDatabase.create(appContext)
    val preferencesStore: PreferencesStore = PreferencesStore(appContext)
    val deviceLocationProvider: DeviceLocationProvider = DeviceLocationProvider(appContext)

    private val openMeteoClient = OpenMeteoClient(okHttpClient)
    private val knmiEdrClient = nl.misterverhoef.lekkerweertje.core.network.KnmiEdrClient(okHttpClient)
    private val knmiWmsClient = nl.misterverhoef.lekkerweertje.core.network.KnmiWmsClient(okHttpClient)
    private val rainViewerClient = RainViewerClient(okHttpClient)
    private val meteoAlarmClient = MeteoAlarmClient(okHttpClient)

    val locationRepository = LocationRepository(database.locationDao(), openMeteoClient)
    val weatherRepository = WeatherRepository(database.cacheDao(), openMeteoClient, knmiEdrClient)
    val radarRepository = RadarRepository(rainViewerClient, knmiWmsClient)
    val alertsRepository = AlertsRepository(database.cacheDao(), meteoAlarmClient)
    val radarBufferManager = nl.misterverhoef.lekkerweertje.feature.radar.RadarBufferManager(appContext, okHttpClient)
    val appUpdateChecker = nl.misterverhoef.lekkerweertje.core.network.AppUpdateChecker(okHttpClient)
    val playInAppUpdateController = nl.misterverhoef.lekkerweertje.core.update.PlayInAppUpdateController(appContext)

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun getInstance(context: Context): AppContainer =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppContainer(context.applicationContext).also { INSTANCE = it }
            }
    }
}
