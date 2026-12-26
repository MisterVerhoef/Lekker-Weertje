package nl.misterverhoef.lekkerweertje.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.core.data.AppContainer
import nl.misterverhoef.lekkerweertje.core.data.LocationRepository
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreference
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.WeatherAtmosphereBackdrop
import nl.misterverhoef.lekkerweertje.core.ui.components.liquidCrystalSurface
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LekkerWeertjeTheme
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.OledBlack

/**
 * Per-widget OLED Liquid Crystal Glass configuration activity.
 * Launched when placing a widget or reconfiguring an existing widget on the home screen.
 * Allows choosing between following the active app city or pinning a favorite / saved place.
 */
class WidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Default to RESULT_CANCELED in case the user backs out before confirming
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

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

        val container = AppContainer.getInstance(applicationContext)
        val configStore = WidgetConfigStore(applicationContext)

        setContent {
            var appPreferences by remember { mutableStateOf(UserPreferences()) }
            var globalSettings by remember { mutableStateOf(WidgetGlobalSettings()) }
            var savedLocations by remember { mutableStateOf<List<SavedLocation>>(emptyList()) }
            var activeLocation by remember { mutableStateOf(LocationRepository.DEFAULT_UTRECHT) }
            var followActive by remember { mutableStateOf(true) }
            var selectedLocationId by remember { mutableStateOf<String?>(null) }
            var tempOverride by remember { mutableStateOf<TemperatureUnit?>(null) }
            var windOverride by remember { mutableStateOf<WindUnit?>(null) }
            var precipOverride by remember { mutableStateOf<PrecipitationUnit?>(null) }
            var intervalOverride by remember { mutableStateOf<WidgetRefreshInterval?>(null) }
            var transparencyOverride by remember { mutableStateOf<Int?>(null) }
            var glassStyleOverride by remember { mutableStateOf<WidgetGlassStyle?>(null) }
            var showBorderOverride by remember { mutableStateOf<Boolean?>(null) }
            var isLoading by remember { mutableStateOf(true) }
            var isSaving by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                container.locationRepository.ensureDefaultLocations()
                appPreferences = container.preferencesStore.preferencesFlow.first()
                globalSettings = configStore.getGlobalSettings()
                savedLocations = container.locationRepository.savedLocations.first()
                activeLocation = container.locationRepository.activeLocation.first()
                val existing = configStore.getBinding(appWidgetId)
                followActive = existing.followActiveLocation
                selectedLocationId = existing.pinnedLocationId
                tempOverride = existing.temperatureUnitOverride
                windOverride = existing.windUnitOverride
                precipOverride = existing.precipitationUnitOverride
                intervalOverride = existing.refreshIntervalOverride
                transparencyOverride = existing.transparencyPercentOverride
                glassStyleOverride = existing.glassStyleOverride
                showBorderOverride = existing.showBorderOverride
                isLoading = false
            }

            val isFollowingDefaultAppearance = transparencyOverride == null &&
                glassStyleOverride == null &&
                showBorderOverride == null
            val effectiveAppearance = WidgetAppearance(
                transparencyPercent = transparencyOverride ?: globalSettings.transparencyPercent,
                glassStyle = glassStyleOverride ?: globalSettings.glassStyle,
                showBorder = showBorderOverride ?: globalSettings.showBorder
            )

            LekkerWeertjeTheme(
                themePreference = appPreferences.themePreference,
                solarPhase = SolarPhase.TWILIGHT,
                atmosphere = WeatherAtmosphere.PARTLY_CLOUDY
            ) {
                WeatherAtmosphereBackdrop {
                    WidgetConfigureContent(
                        activeLocation = activeLocation,
                        savedLocations = savedLocations,
                        appPreferences = appPreferences,
                        globalSettings = globalSettings,
                        followActive = followActive,
                        selectedLocationId = selectedLocationId,
                        selectedTemperature = tempOverride,
                        selectedWind = windOverride,
                        selectedPrecipitation = precipOverride,
                        selectedInterval = intervalOverride,
                        effectiveAppearance = effectiveAppearance,
                        isFollowingDefaultAppearance = isFollowingDefaultAppearance,
                        isLoading = isLoading,
                        isSaving = isSaving,
                        onSelectFollowActive = {
                            followActive = true
                            selectedLocationId = null
                        },
                        onSelectLocation = { locId ->
                            followActive = false
                            selectedLocationId = locId
                        },
                        onTemperatureChange = { tempOverride = it },
                        onWindChange = { windOverride = it },
                        onPrecipitationChange = { precipOverride = it },
                        onIntervalChange = { intervalOverride = it },
                        onToggleFollowDefaultAppearance = { followDefault ->
                            if (followDefault) {
                                transparencyOverride = null
                                glassStyleOverride = null
                                showBorderOverride = null
                            } else {
                                transparencyOverride = globalSettings.transparencyPercent
                                glassStyleOverride = globalSettings.glassStyle
                                showBorderOverride = globalSettings.showBorder
                            }
                        },
                        onTransparencyChange = { pct ->
                            transparencyOverride = pct
                            if (glassStyleOverride == null) glassStyleOverride = globalSettings.glassStyle
                            if (showBorderOverride == null) showBorderOverride = globalSettings.showBorder
                        },
                        onGlassStyleChange = { style ->
                            glassStyleOverride = style
                            if (transparencyOverride == null) transparencyOverride = globalSettings.transparencyPercent
                            if (showBorderOverride == null) showBorderOverride = globalSettings.showBorder
                        },
                        onShowBorderChange = { show ->
                            showBorderOverride = show
                            if (transparencyOverride == null) transparencyOverride = globalSettings.transparencyPercent
                            if (glassStyleOverride == null) glassStyleOverride = globalSettings.glassStyle
                        },
                        onCancel = { finish() },
                        onConfirm = {
                            if (isSaving) return@WidgetConfigureContent
                            isSaving = true
                            scope.launch {
                                configStore.saveWidgetConfiguration(
                                    appWidgetId = appWidgetId,
                                    followActiveLocation = followActive,
                                    pinnedLocationId = selectedLocationId,
                                    temperatureUnitOverride = tempOverride,
                                    windUnitOverride = windOverride,
                                    precipitationUnitOverride = precipOverride,
                                    refreshIntervalOverride = intervalOverride,
                                    transparencyPercentOverride = transparencyOverride,
                                    glassStyleOverride = glassStyleOverride,
                                    showBorderOverride = showBorderOverride
                                )

                                // Never block configuration exit on network I/O; sync asynchronously if cache is missing
                                val chosenLoc = if (!followActive && !selectedLocationId.isNullOrBlank()) {
                                    savedLocations.firstOrNull { it.id == selectedLocationId } ?: activeLocation
                                } else {
                                    activeLocation
                                }
                                val cached = container.weatherRepository.observeCachedWeather(chosenLoc.id).first()
                                if (cached == null) {
                                    WidgetRefreshScheduler.triggerImmediateSync(applicationContext)
                                }

                                WidgetSyncManager.updateByAppWidgetId(applicationContext, appWidgetId)
                                WidgetRefreshScheduler.syncScheduleNow(applicationContext, forceUpdate = true)

                                val resultValue = Intent().putExtra(
                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                    appWidgetId
                                )
                                setResult(RESULT_OK, resultValue)
                                finish()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigureContent(
    activeLocation: SavedLocation,
    savedLocations: List<SavedLocation>,
    appPreferences: UserPreferences,
    globalSettings: WidgetGlobalSettings,
    followActive: Boolean,
    selectedLocationId: String?,
    selectedTemperature: TemperatureUnit?,
    selectedWind: WindUnit?,
    selectedPrecipitation: PrecipitationUnit?,
    selectedInterval: WidgetRefreshInterval?,
    effectiveAppearance: WidgetAppearance,
    isFollowingDefaultAppearance: Boolean,
    isLoading: Boolean,
    isSaving: Boolean,
    onSelectFollowActive: () -> Unit,
    onSelectLocation: (String) -> Unit,
    onTemperatureChange: (TemperatureUnit?) -> Unit,
    onWindChange: (WindUnit?) -> Unit,
    onPrecipitationChange: (PrecipitationUnit?) -> Unit,
    onIntervalChange: (WidgetRefreshInterval?) -> Unit,
    onToggleFollowDefaultAppearance: (Boolean) -> Unit,
    onTransparencyChange: (Int) -> Unit,
    onGlassStyleChange: (WidgetGlassStyle) -> Unit,
    onShowBorderChange: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val favorites = remember(savedLocations) { savedLocations.filter { it.isFavorite } }
    val others = remember(savedLocations) { savedLocations.filter { !it.isFavorite } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Widgets,
                    contentDescription = null,
                    tint = glass.accent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Widget instellen",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Kies locatie, weergave-eenheden en update-interval voor deze widget.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("widget_config_cancel_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Annuleren",
                        tint = glass.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = glass.accent)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("widget_config_location_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item(key = "follow_active") {
                        WidgetLocationChoiceRow(
                            title = "Volg actieve stad in de app",
                            subtitle = "Nu actief: ${activeLocation.displayTitle} · wisselt automatisch mee",
                            isSelected = followActive,
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.MyLocation,
                                    contentDescription = null,
                                    tint = glass.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = onSelectFollowActive,
                            modifier = Modifier.testTag("widget_config_follow_active")
                        )
                    }

                    if (favorites.isNotEmpty()) {
                        item(key = "favorites_header") {
                            Text(
                                text = "Favoriete plaatsen (${favorites.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = glass.textSecondary,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }
                        items(favorites, key = { "fav_${it.id}" }) { loc ->
                            WidgetLocationChoiceRow(
                                title = loc.name,
                                subtitle = loc.subtitle.ifBlank { loc.countryName },
                                isSelected = !followActive && selectedLocationId == loc.id,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = AlertYellow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                onClick = { onSelectLocation(loc.id) },
                                modifier = Modifier.testTag("widget_config_loc_${loc.id}")
                            )
                        }
                    }

                    if (others.isNotEmpty()) {
                        item(key = "others_header") {
                            Text(
                                text = "Overige opgeslagen plaatsen",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = glass.textSecondary,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }
                        items(others, key = { "other_${it.id}" }) { loc ->
                            WidgetLocationChoiceRow(
                                title = loc.name,
                                subtitle = loc.subtitle.ifBlank { loc.countryName },
                                isSelected = !followActive && selectedLocationId == loc.id,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = glass.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                onClick = { onSelectLocation(loc.id) },
                                modifier = Modifier.testTag("widget_config_loc_${loc.id}")
                            )
                        }
                    }

                    item(key = "appearance") {
                        Spacer(Modifier.height(4.dp))
                        val previewLocationName = if (!followActive && !selectedLocationId.isNullOrBlank()) {
                            savedLocations.firstOrNull { it.id == selectedLocationId }?.name ?: activeLocation.name
                        } else {
                            activeLocation.name
                        }
                        WidgetAppearanceCard(
                            title = "Transparantie & glaseffect",
                            subtitle = "Kies transparantie, rookglas-stijl en glasrand voor deze widget.",
                            appearance = effectiveAppearance,
                            previewCity = previewLocationName,
                            previewTemp = "12°",
                            previewSubtitle = "Droog komende 2 uur",
                            previewWeatherCode = 2,
                            previewIsDay = true,
                            allowFollowDefault = true,
                            isFollowingDefault = isFollowingDefaultAppearance,
                            defaultSummaryLabel = "${globalSettings.transparencyPercent}% · ${globalSettings.glassStyle.labelNl}",
                            tagPrefix = "widget_cfg",
                            onToggleFollowDefault = onToggleFollowDefaultAppearance,
                            onTransparencyPreviewChange = onTransparencyChange,
                            onTransparencyCommit = onTransparencyChange,
                            onGlassStyleChange = onGlassStyleChange,
                            onShowBorderChange = onShowBorderChange
                        )
                    }

                    item(key = "units_and_interval") {
                        Spacer(Modifier.height(4.dp))
                        WidgetUnitsAndIntervalCard(
                            title = "Eenheden & update-interval",
                            subtitle = "Pas weergave-eenheden en verversingstijd specifiek voor deze widget aan.",
                            appPreferences = appPreferences,
                            defaultIntervalLabel = globalSettings.refreshInterval.shortLabelNl,
                            selectedTemperature = selectedTemperature,
                            selectedWind = selectedWind,
                            selectedPrecipitation = selectedPrecipitation,
                            selectedInterval = selectedInterval,
                            includeDefaultIntervalChip = true,
                            tagPrefix = "widget_cfg",
                            onTemperatureChange = onTemperatureChange,
                            onWindChange = onWindChange,
                            onPrecipitationChange = onPrecipitationChange,
                            onIntervalChange = onIntervalChange
                        )
                    }

                    item(key = "tip_card") {
                        GlassCard {
                            Text(
                                text = "Tip: je kunt deze instellingen altijd opnieuw openen via Meer → Weerwidgets of door de widget op je startscherm lang in te drukken.",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onConfirm,
                enabled = !isLoading && !isSaving,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.accent,
                    contentColor = if (glass.isDark) OledBlack else Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("widget_config_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = if (glass.isDark) OledBlack else Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Widget bijwerken...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Opslaan op startscherm", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun WidgetLocationChoiceRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .liquidCrystalSurface(
                glass = glass,
                shape = RoundedCornerShape(18.dp),
                borderColorOverride = if (isSelected) glass.accent else null
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = glass.textPrimary
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = if (isSelected) "Geselecteerd" else "Niet geselecteerd",
            tint = if (isSelected) glass.accent else glass.textSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}
