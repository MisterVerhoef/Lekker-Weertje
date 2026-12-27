package nl.misterverhoef.lekkerweertje

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import nl.misterverhoef.lekkerweertje.core.data.AppContainer
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect
import nl.misterverhoef.lekkerweertje.core.domain.SeasonalThemeResolver
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreviewOverride
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassBottomNavigationBar
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassIconButton
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassNavigationRail
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassStatusBanner
import nl.misterverhoef.lekkerweertje.core.ui.components.HybridUpdateBanner
import nl.misterverhoef.lekkerweertje.core.ui.components.NavTabSpec
import nl.misterverhoef.lekkerweertje.core.ui.components.WeatherAtmosphereBackdrop
import nl.misterverhoef.lekkerweertje.core.ui.components.liquidCrystalSurface
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LekkerWeertjeTheme
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.SkyAccent
import nl.misterverhoef.lekkerweertje.core.update.HybridUpdateChannel
import nl.misterverhoef.lekkerweertje.core.update.HybridUpdateSummary
import nl.misterverhoef.lekkerweertje.core.update.InAppCustomTabLauncher
import nl.misterverhoef.lekkerweertje.feature.alerts.AlertsScreen
import nl.misterverhoef.lekkerweertje.feature.alerts.AlertsViewModel
import nl.misterverhoef.lekkerweertje.feature.locations.LocationSearchSheet
import nl.misterverhoef.lekkerweertje.feature.models.ModelsScreen
import nl.misterverhoef.lekkerweertje.feature.models.ModelsViewModel
import nl.misterverhoef.lekkerweertje.feature.radar.RadarScreen
import nl.misterverhoef.lekkerweertje.feature.radar.RadarViewModel
import nl.misterverhoef.lekkerweertje.feature.settings.MoreScreen
import nl.misterverhoef.lekkerweertje.feature.weather.MainWeatherViewModel
import nl.misterverhoef.lekkerweertje.feature.weather.WeatherHomeScreen
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetDeepLinks
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetRefreshScheduler
import java.time.Instant

private data class WidgetLaunchRequest(
    val locationId: String?,
    val targetTab: String?,
    val requestNonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer by lazy { AppContainer.getInstance(applicationContext) }
    private var pendingWidgetLaunch by mutableStateOf<WidgetLaunchRequest?>(null)

    private val playUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { _ ->
        appContainer.playInAppUpdateController.refreshPendingInstallState()
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWidgetLaunchIntent(intent)
        WidgetRefreshScheduler.syncSchedule(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val useNavRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
            LekkerWeertjeRoot(
                container = appContainer,
                useNavigationRail = useNavRail,
                widgetLaunchRequest = pendingWidgetLaunch,
                onConsumeWidgetLaunch = { pendingWidgetLaunch = null },
                onTriggerHybridUpdate = ::handleHybridUpdateAction,
                onOpenUpdateUrlInApp = { url -> InAppCustomTabLauncher.openUrl(this, url) }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        appContainer.playInAppUpdateController.registerListener()
    }

    override fun onResume() {
        super.onResume()
        appContainer.playInAppUpdateController.refreshPendingInstallState()
    }

    override fun onStop() {
        appContainer.playInAppUpdateController.unregisterListener()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetLaunchIntent(intent)
    }

    private fun handleHybridUpdateAction(summary: HybridUpdateSummary) {
        when {
            summary.isReadyToRestart -> {
                appContainer.playInAppUpdateController.completeUpdate()
            }

            summary.activeChannel == HybridUpdateChannel.PLAY_STORE -> {
                appContainer.playInAppUpdateController.startFlexibleUpdate(playUpdateLauncher)
            }

            summary.activeChannel == HybridUpdateChannel.GITHUB -> {
                val targetUrl = summary.githubResult?.let { it.directApkUrl ?: it.downloadPageUrl }
                if (!targetUrl.isNullOrBlank()) {
                    InAppCustomTabLauncher.openUrl(this, targetUrl)
                }
            }
        }
    }

    private fun handleWidgetLaunchIntent(intent: Intent?) {
        val locId = intent?.getStringExtra(WidgetDeepLinks.EXTRA_WIDGET_LOCATION_ID)
        val tab = intent?.getStringExtra(WidgetDeepLinks.EXTRA_WIDGET_TARGET_TAB)
        if (!locId.isNullOrBlank() || !tab.isNullOrBlank()) {
            pendingWidgetLaunch = WidgetLaunchRequest(locationId = locId, targetTab = tab)
        }
    }
}

private object AppRoutes {
    const val WEATHER = "weather"
    const val MODELS = "models"
    const val RADAR = "radar"
    const val ALERTS = "alerts"
    const val MORE = "more"
}

@Composable
private fun LekkerWeertjeRoot(
    container: AppContainer,
    useNavigationRail: Boolean,
    widgetLaunchRequest: WidgetLaunchRequest?,
    onConsumeWidgetLaunch: () -> Unit,
    onTriggerHybridUpdate: (HybridUpdateSummary) -> Unit,
    onOpenUpdateUrlInApp: (String) -> Unit
) {
    val weatherVm: MainWeatherViewModel = viewModel(
        factory = simpleFactory {
            MainWeatherViewModel(
                appContext = container.appContext,
                locationRepository = container.locationRepository,
                weatherRepository = container.weatherRepository,
                alertsRepository = container.alertsRepository,
                preferencesStore = container.preferencesStore,
                deviceLocationProvider = container.deviceLocationProvider,
                appUpdateChecker = container.appUpdateChecker,
                playInAppUpdateController = container.playInAppUpdateController
            )
        }
    )
    val modelsVm: ModelsViewModel = viewModel(
        factory = simpleFactory {
            ModelsViewModel(
                locationRepository = container.locationRepository,
                weatherRepository = container.weatherRepository
            )
        }
    )
    val radarVm: RadarViewModel = viewModel(
        factory = simpleFactory {
            RadarViewModel(
                radarRepository = container.radarRepository,
                locationRepository = container.locationRepository,
                bufferManager = container.radarBufferManager
            )
        }
    )
    val alertsVm: AlertsViewModel = viewModel(
        factory = simpleFactory {
            AlertsViewModel(
                appContext = container.appContext,
                locationRepository = container.locationRepository,
                weatherRepository = container.weatherRepository,
                alertsRepository = container.alertsRepository,
                preferencesStore = container.preferencesStore
            )
        }
    )

    val weatherUiState by weatherVm.uiState.collectAsStateWithLifecycle()
    val searchState by weatherVm.searchState.collectAsStateWithLifecycle()
    val updateUiState by weatherVm.updateUiState.collectAsStateWithLifecycle()
    val hybridUpdateSummary by weatherVm.hybridUpdateSummary.collectAsStateWithLifecycle()
    val githubUpdateRepo by weatherVm.githubUpdateRepo.collectAsStateWithLifecycle()
    val modelsUiState by modelsVm.uiState.collectAsStateWithLifecycle()
    val radarUiState by radarVm.uiState.collectAsStateWithLifecycle()
    val alertsUiState by alertsVm.uiState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppRoutes.WEATHER) }
    var showLocationSheet by rememberSaveable { mutableStateOf(false) }
    var themePreview by remember { mutableStateOf(ThemePreviewOverride()) }
    var nowInstant by remember { mutableStateOf(Instant.now()) }

    // Keep solar phase live as dawn/sunset/twilight progresses
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowInstant = Instant.now()
        }
    }

    // Deep-link handling when launched from any home screen weather widget
    LaunchedEffect(widgetLaunchRequest?.requestNonce) {
        val req = widgetLaunchRequest ?: return@LaunchedEffect
        if (!req.locationId.isNullOrBlank()) {
            weatherVm.selectSavedLocation(req.locationId)
        }
        when (req.targetTab) {
            WidgetDeepLinks.TAB_RADAR -> currentTab = AppRoutes.RADAR
            WidgetDeepLinks.TAB_ALERTS -> currentTab = AppRoutes.ALERTS
            WidgetDeepLinks.TAB_WEATHER -> currentTab = AppRoutes.WEATHER
        }
        onConsumeWidgetLaunch()
    }

    // Return to main Weather tab on system Back before leaving app
    BackHandler(enabled = currentTab != AppRoutes.WEATHER) {
        currentTab = AppRoutes.WEATHER
    }

    val activeAlertCount = (weatherUiState.activeCountryAlerts?.alerts?.size ?: 0) + alertsUiState.localAlerts.size
    val liveSolarPhase = remember(
        weatherUiState.activeLocation.timezone,
        weatherUiState.snapshot?.daily,
        weatherUiState.snapshot?.current?.isDay,
        nowInstant
    ) {
        val today = weatherUiState.snapshot?.daily?.firstOrNull()
        SolarPhaseResolver.resolve(
            timezoneId = weatherUiState.activeLocation.timezone,
            sunriseIso = today?.sunriseIso,
            sunsetIso = today?.sunsetIso,
            fallbackIsDay = weatherUiState.snapshot?.current?.isDay,
            nowInstant = nowInstant
        )
    }

    val liveAtmosphere = remember(weatherUiState.snapshot, liveSolarPhase) {
        val current = weatherUiState.snapshot?.current
        if (current != null) {
            SolarPhaseResolver.normalizeAtmosphere(
                WeatherFormatters.wmoAtmosphere(current.weatherCode, current.isDay),
                liveSolarPhase
            )
        } else {
            WeatherAtmosphere.PARTLY_CLOUDY
        }
    }

    val liveSeasonalEffect = remember(weatherUiState.activeLocation.timezone, nowInstant) {
        SeasonalThemeResolver.resolve(
            timezoneId = weatherUiState.activeLocation.timezone,
            nowInstant = nowInstant
        )
    }

    val effectiveSolarPhase = themePreview.solarPhase ?: liveSolarPhase
    val effectiveAtmosphere = SolarPhaseResolver.normalizeAtmosphere(
        themePreview.atmosphere ?: liveAtmosphere,
        effectiveSolarPhase
    )
    val effectiveSeasonalEffect = themePreview.seasonalEffect
        ?: if (weatherUiState.preferences.seasonalEffectsEnabled) liveSeasonalEffect else SeasonalEffect.NONE

    val navTabs = remember(activeAlertCount, hybridUpdateSummary.hasUpdateBadge) {
        listOf(
            NavTabSpec(AppRoutes.WEATHER, "Weer", Icons.Filled.Home, Icons.Outlined.Home),
            NavTabSpec(AppRoutes.RADAR, "Radar", Icons.Filled.Radar, Icons.Outlined.Radar),
            NavTabSpec(AppRoutes.MODELS, "Modellen", Icons.Filled.BarChart, Icons.Outlined.BarChart),
            NavTabSpec(AppRoutes.ALERTS, "Alerts", Icons.Filled.Warning, Icons.Outlined.WarningAmber, badgeCount = activeAlertCount),
            NavTabSpec(
                AppRoutes.MORE,
                "Meer",
                Icons.Filled.MoreHoriz,
                Icons.Outlined.MoreHoriz,
                badgeCount = if (hybridUpdateSummary.hasUpdateBadge) 1 else 0,
                badgeColor = SkyAccent
            )
        )
    }

    LekkerWeertjeTheme(
        themePreference = weatherUiState.preferences.themePreference,
        solarPhase = effectiveSolarPhase,
        atmosphere = effectiveAtmosphere,
        seasonalEffect = effectiveSeasonalEffect,
        isPreviewActive = themePreview.isActive,
        reducedMotion = weatherUiState.preferences.reducedMotion
    ) {
        val glass = LocalGlassPalette.current
        WeatherAtmosphereBackdrop {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    GlassNavigationRail(
                        tabs = navTabs,
                        selectedId = currentTab,
                        onSelect = { currentTab = it }
                    )
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        if (!useNavigationRail) {
                            GlassBottomNavigationBar(
                                tabs = navTabs,
                                selectedId = currentTab,
                                onSelect = { currentTab = it }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 860.dp)
                                .statusBarsPadding()
                        ) {
                            val favoriteLocations = remember(weatherUiState.savedLocations) {
                                weatherUiState.savedLocations.filter { it.isFavorite }
                            }
                            PersistentAppHeader(
                                activeLocation = weatherUiState.activeLocation,
                                favoriteLocations = favoriteLocations,
                                activeAlertCount = activeAlertCount,
                                onSelectFavorite = weatherVm::selectSavedLocation,
                                onToggleActiveFavorite = {
                                    val loc = weatherUiState.activeLocation
                                    weatherVm.toggleFavorite(loc.id, !loc.isFavorite)
                                },
                                onOpenLocationPicker = { showLocationSheet = true },
                                onOpenAlerts = { currentTab = AppRoutes.ALERTS }
                            )

                            AnimatedVisibility(visible = themePreview.isActive) {
                                val seasonSuffix = if (themePreview.seasonalEffect != null) {
                                    " · ${effectiveSeasonalEffect.labelNl}"
                                } else {
                                    ""
                                }
                                GlassStatusBanner(
                                    message = "Sfeer-preview: ${effectiveSolarPhase.labelNl} · ${effectiveAtmosphere.labelNl}$seasonSuffix",
                                    icon = Icons.Outlined.AutoAwesome,
                                    accentColor = glass.accent,
                                    actionLabel = "Live weer",
                                    onAction = { themePreview = ThemePreviewOverride() },
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .testTag("active_theme_preview_banner")
                                )
                            }

                            AnimatedVisibility(
                                visible = currentTab == AppRoutes.WEATHER && hybridUpdateSummary.showHomeBanner
                            ) {
                                HybridUpdateBanner(
                                    summary = hybridUpdateSummary,
                                    onAction = { onTriggerHybridUpdate(hybridUpdateSummary) },
                                    onDismiss = weatherVm::dismissUpdateBanner,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                when (currentTab) {
                                    AppRoutes.WEATHER -> WeatherHomeScreen(
                                        uiState = weatherUiState,
                                        localAlerts = alertsUiState.localAlerts,
                                        onRefresh = { weatherVm.refreshActiveLocation() },
                                        onSelectLocation = weatherVm::selectSavedLocation,
                                        onOpenRadar = { currentTab = AppRoutes.RADAR },
                                        onOpenAlerts = { currentTab = AppRoutes.ALERTS },
                                        onOpenModels = { currentTab = AppRoutes.MODELS }
                                    )

                                    AppRoutes.MODELS -> ModelsScreen(
                                        uiState = modelsUiState,
                                        preferences = weatherUiState.preferences,
                                        onSelectDayOffset = modelsVm::selectDayOffset,
                                        onSelectHour = modelsVm::selectHour,
                                        onSelectParameter = modelsVm::selectParameter,
                                        onToggleModel = modelsVm::toggleModel,
                                        onRefresh = modelsVm::refresh
                                    )

                                    AppRoutes.RADAR -> RadarScreen(
                                        uiState = radarUiState,
                                        activeLocation = weatherUiState.activeLocation,
                                        favoriteLocations = favoriteLocations,
                                        minutelyPrecipitation = weatherUiState.snapshot?.minutely15.orEmpty(),
                                        preferences = weatherUiState.preferences,
                                        bufferManager = container.radarBufferManager,
                                        onSelectSource = radarVm::selectSource,
                                        onSelectFrame = radarVm::selectFrame,
                                        onTogglePlayback = radarVm::togglePlayback,
                                        onPausePlayback = radarVm::pausePlayback,
                                        onCyclePlaybackSpeed = radarVm::cyclePlaybackSpeed,
                                        onJumpToNow = radarVm::jumpToNowFrame,
                                        onOpacityChange = weatherVm::setRadarOpacity,
                                        onRefresh = { radarVm.refreshTimeline() }
                                    )

                                    AppRoutes.ALERTS -> AlertsScreen(
                                        uiState = alertsUiState,
                                        onSelectCountry = alertsVm::selectCountry,
                                        onRefresh = alertsVm::refresh,
                                        onNotificationsToggle = alertsVm::setNotificationsEnabled,
                                        onNotificationPermissionResult = alertsVm::onNotificationPermissionResult,
                                        onSendTestNotification = alertsVm::sendTestNotification,
                                        onRainAlertToggle = alertsVm::setRainAlertEnabled,
                                        onRainSensitivityChange = alertsVm::setRainSensitivity,
                                        onThunderstormToggle = alertsVm::setThunderstormAlertEnabled,
                                        onWindToggle = alertsVm::setWindAlertEnabled,
                                        onWindThresholdChange = alertsVm::setWindGustThreshold,
                                        onFrostSnowToggle = alertsVm::setFrostSnowAlertEnabled,
                                        onHeatUvToggle = alertsVm::setHeatUvAlertEnabled,
                                        onAirQualityToggle = alertsVm::setAirQualityAlertEnabled,
                                        onOfficialPushToggle = alertsVm::setOfficialWarningsPushEnabled,
                                        onQuietHoursToggle = alertsVm::setQuietHoursEnabled,
                                        onQuietHoursWindowChange = alertsVm::setQuietHoursWindow,
                                        onQuietHoursAllowRedToggle = alertsVm::setQuietHoursAllowRed,
                                        onMorningBriefingToggle = alertsVm::setMorningBriefingEnabled,
                                        onMorningBriefingTimeChange = alertsVm::setMorningBriefingTime,
                                        onSendTestMorningBriefing = alertsVm::sendTestMorningBriefing
                                    )

                                    AppRoutes.MORE -> MoreScreen(
                                        activeLocation = weatherUiState.activeLocation,
                                        snapshot = weatherUiState.snapshot,
                                        savedLocations = weatherUiState.savedLocations,
                                        activeLocationId = weatherUiState.activeLocation.id,
                                        searchState = searchState,
                                        preferences = weatherUiState.preferences,
                                        themePreview = themePreview,
                                        liveSolarPhase = liveSolarPhase,
                                        liveAtmosphere = liveAtmosphere,
                                        liveSeasonalEffect = liveSeasonalEffect,
                                        cachedLocationsCount = weatherUiState.cachedLocationsCount,
                                        hasLocationPermission = weatherVm::hasLocationPermission,
                                        onQueryChange = weatherVm::updateSearchQuery,
                                        onSelectSaved = weatherVm::selectSavedLocation,
                                        onAddAndSelect = weatherVm::addAndSelectLocation,
                                        onAddAsFavorite = weatherVm::addFavoriteAndSelectLocation,
                                        onToggleFavorite = weatherVm::toggleFavorite,
                                        onDeleteSaved = weatherVm::deleteLocation,
                                        onRequestGpsLocation = { weatherVm.useOptInDeviceLocation() },
                                        onPermissionDenied = weatherVm::onLocationPermissionDenied,
                                        onTemperatureUnitChange = weatherVm::setTemperatureUnit,
                                        onWindUnitChange = weatherVm::setWindUnit,
                                        onPrecipitationUnitChange = weatherVm::setPrecipitationUnit,
                                        onThemeChange = weatherVm::setThemePreference,
                                        onUpdateThemePreview = { themePreview = it },
                                        onClearThemePreview = { themePreview = ThemePreviewOverride() },
                                        onReducedMotionChange = weatherVm::setReducedMotion,
                                        onSeasonalEffectsChange = weatherVm::setSeasonalEffectsEnabled,
                                        onClearCache = weatherVm::clearOfflineCache,
                                        githubUpdateRepo = githubUpdateRepo,
                                        updateUiState = updateUiState,
                                        hybridUpdateSummary = hybridUpdateSummary,
                                        onCheckForUpdates = weatherVm::checkForAppUpdates,
                                        onSaveGithubUpdateRepo = weatherVm::saveGithubUpdateRepo,
                                        onTriggerHybridUpdate = onTriggerHybridUpdate,
                                        onOpenInAppUrl = onOpenUpdateUrlInApp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showLocationSheet) {
                LocationSearchSheet(
                    savedLocations = weatherUiState.savedLocations,
                    activeLocationId = weatherUiState.activeLocation.id,
                    searchState = searchState,
                    hasLocationPermission = weatherVm::hasLocationPermission,
                    onQueryChange = weatherVm::updateSearchQuery,
                    onSelectSaved = weatherVm::selectSavedLocation,
                    onAddAndSelect = weatherVm::addAndSelectLocation,
                    onAddAsFavorite = weatherVm::addFavoriteAndSelectLocation,
                    onToggleFavorite = weatherVm::toggleFavorite,
                    onDeleteSaved = weatherVm::deleteLocation,
                    onRequestGpsLocation = {
                        weatherVm.useOptInDeviceLocation { showLocationSheet = false }
                    },
                    onPermissionDenied = weatherVm::onLocationPermissionDenied,
                    onDismiss = {
                        weatherVm.clearSearch()
                        showLocationSheet = false
                    }
                )
            }
        }
    }
}

@Composable
private fun PersistentAppHeader(
    activeLocation: SavedLocation,
    favoriteLocations: List<SavedLocation>,
    activeAlertCount: Int,
    onSelectFavorite: (String) -> Unit,
    onToggleActiveFavorite: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onOpenAlerts: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_launcher_emblem_1796797255161),
                contentDescription = "Lekker Weertje logo",
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Lekker Weertje?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            GlassIconButton(
                icon = Icons.Outlined.Search,
                contentDescription = "Locatie zoeken",
                onClick = onOpenLocationPicker,
                modifier = Modifier.testTag("header_search_button")
            )
            Spacer(Modifier.width(8.dp))
            GlassIconButton(
                icon = Icons.Outlined.Notifications,
                contentDescription = "Weerwaarschuwingen bekijken",
                onClick = onOpenAlerts,
                badgeCount = activeAlertCount,
                modifier = Modifier.testTag("header_alerts_button")
            )
        }

        Spacer(Modifier.height(10.dp))

        // Quick one-tap Favorite Places strip + active location switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("header_favorites_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // If active location is not yet favorited, show it first with a 1-tap star toggle
            if (!activeLocation.isFavorite) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .liquidCrystalSurface(
                            glass = glass,
                            shape = CircleShape,
                            borderColorOverride = glass.borderHighlight
                        )
                        .clickable(role = Role.Button, onClick = onOpenLocationPicker)
                        .testTag("header_location_pill")
                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = glass.accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = activeLocation.displayTitle,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onToggleActiveFavorite)
                            .testTag("header_star_active_location"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.StarOutline,
                            contentDescription = "Zet ${activeLocation.name} in favorieten",
                            tint = AlertYellow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // One-tap chips for all Favorite Places
            favoriteLocations.forEach { fav ->
                val isSelected = fav.id == activeLocation.id
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .liquidCrystalSurface(
                            glass = glass,
                            shape = CircleShape,
                            borderColorOverride = if (isSelected) glass.accent else null
                        )
                        .clickable(role = Role.Button) {
                            if (isSelected) onOpenLocationPicker() else onSelectFavorite(fav.id)
                        }
                        .testTag(if (isSelected) "header_location_pill" else "header_favorite_${fav.id}")
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = AlertYellow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = fav.name,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) glass.textPrimary else glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isSelected) {
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Beheer favorieten",
                            tint = glass.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Quick add / manage favorite places pill
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .liquidCrystalSurface(glass = glass, shape = CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenLocationPicker)
                    .testTag("header_add_favorite_chip")
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Plaats toevoegen",
                    tint = glass.accent,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Plaats",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
            }
        }
    }
}

private inline fun <reified VM : ViewModel> simpleFactory(
    crossinline create: () -> VM
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
}
