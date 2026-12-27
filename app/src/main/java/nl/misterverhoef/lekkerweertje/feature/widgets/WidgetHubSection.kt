package nl.misterverhoef.lekkerweertje.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassStatusBanner
import nl.misterverhoef.lekkerweertje.core.ui.components.WeatherGlyph
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalLiquidGlassScene
import nl.misterverhoef.lekkerweertje.core.ui.theme.OledBlack

/**
 * In-app OLED Weather Widgets Hub inside Meer -> Weerwidgets.
 * Shows live OLED previews of all 3 widgets using real weather data for the active location,
 * one-tap home screen pinning via AppWidgetManager.requestPinAppWidget, and manual sync controls.
 */
@Composable
fun WidgetHubSection(
    activeLocation: SavedLocation,
    snapshot: WeatherSnapshot?,
    preferences: UserPreferences
) {
    val context = LocalContext.current
    val glass = LocalGlassPalette.current
    val scene = LocalLiquidGlassScene.current
    val scope = rememberCoroutineScope()
    val configStore = remember(context) { WidgetConfigStore(context.applicationContext) }
    val globalSettings by configStore.globalSettingsFlow.collectAsState(initial = WidgetGlobalSettings())

    var placedWidgets by remember { mutableStateOf<List<PlacedWidgetInfo>>(emptyList()) }
    var placedBindings by remember { mutableStateOf<Map<Int, WidgetBinding>>(emptyMap()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSyncing by remember { mutableStateOf(false) }
    var liveTransparencyPercent by remember { mutableIntStateOf(globalSettings.transparencyPercent) }

    LaunchedEffect(globalSettings.transparencyPercent) {
        liveTransparencyPercent = globalSettings.transparencyPercent
    }

    LaunchedEffect(Unit) {
        val placed = WidgetSyncManager.getPlacedWidgetsInfo(context)
        placedWidgets = placed
        placedBindings = configStore.getBindingsForIds(placed.map { it.appWidgetId })
    }

    val effectiveWidgetPrefs = remember(preferences, globalSettings) {
        WidgetSettingsResolver.resolveEffectivePreferences(preferences, globalSettings)
    }

    val liveAppearance = remember(
        liveTransparencyPercent,
        globalSettings.glassStyle,
        globalSettings.showBorder
    ) {
        WidgetAppearance(
            transparencyPercent = liveTransparencyPercent,
            glassStyle = globalSettings.glassStyle,
            showBorder = globalSettings.showBorder
        )
    }
    val liveSurface = remember(scene, liveAppearance) {
        WidgetOledBackdropRenderer.resolveSurface(scene, liveAppearance)
    }

    val rainSummary = remember(snapshot, effectiveWidgetPrefs) {
        WidgetRainSummaryCalculator.summarize(
            minutely15 = snapshot?.minutely15.orEmpty(),
            hourly = snapshot?.hourly.orEmpty(),
            prefs = effectiveWidgetPrefs
        )
    }

    fun updateGlobalWidgetSettings(updated: WidgetGlobalSettings, feedback: String) {
        scope.launch {
            configStore.saveGlobalSettings(updated)
            WidgetSyncManager.updateAllWidgets(context)
            WidgetRefreshScheduler.syncScheduleNow(context, forceUpdate = true)
            statusMessage = feedback
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
    // Status & auto-sync overview card
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Widgets,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "OLED Liquid Crystal Widgets",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = if (placedWidgets.isNotEmpty()) {
                        "${placedWidgets.size} actieve widget(s) · ${globalSettings.refreshInterval.labelNl.lowercase()}"
                    } else {
                        "Kies eenheden, update-interval en locatie per widget"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (globalSettings.refreshInterval.isAutomatic) {
                    "Automatische achtergrond-sync: ${globalSettings.refreshInterval.labelNl.lowercase()} + vernieuwknop op elke widget."
                } else {
                    "Achtergrond-sync staat op handmatig · ververs via de vernieuwknop op je widget."
                },
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = {
                if (isSyncing) return@OutlinedButton
                isSyncing = true
                scope.launch {
                    val refreshedPlaced = WidgetSyncManager.getPlacedWidgetsInfo(context)
                    if (refreshedPlaced.isNotEmpty()) {
                        WidgetFastSyncEngine.forceRefreshAllPlacedWidgets(context)
                    }
                    WidgetRefreshScheduler.syncScheduleNow(context, forceUpdate = true)
                    placedWidgets = refreshedPlaced
                    placedBindings = configStore.getBindingsForIds(refreshedPlaced.map { it.appWidgetId })
                    statusMessage = if (refreshedPlaced.isNotEmpty()) {
                        "Alle ${refreshedPlaced.size} geplaatste widget(s) zijn live bijgewerkt."
                    } else {
                        "Nog geen widgets geplaatst. Tik hieronder op 'Zet op startscherm'."
                    }
                    isSyncing = false
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("widget_hub_sync_all_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isSyncing) "Widgets bijwerken..." else "Ververs alle widgets nu",
                color = glass.textPrimary
            )
        }
    }

    val current = snapshot?.current
    val tempStr = current?.let { WeatherFormatters.formatTemperature(it.temperatureC, effectiveWidgetPrefs.temperatureUnit) } ?: "16°"
    val feelsStr = current?.let { WeatherFormatters.formatTemperature(it.apparentTemperatureC, effectiveWidgetPrefs.temperatureUnit) } ?: "15°"
    val descStr = current?.let { WeatherFormatters.wmoDescriptionNl(it.weatherCode) } ?: "Half bewolkt"
    val windStr = current?.let {
        WidgetWeatherLoader.formatCompactWind(it.windSpeedKmh, it.windGustsKmh, it.windDirectionDeg, effectiveWidgetPrefs)
    } ?: "ZW 18 km/u"

    // Widget glass transparency, style & border settings with live homescreen preview
    WidgetAppearanceCard(
        title = "Transparantie & glaseffect",
        subtitle = "Stem je weerwidgets af op je startscherm, klokwidget en dock.",
        appearance = liveAppearance,
        previewCity = activeLocation.name,
        previewTemp = tempStr,
        previewSubtitle = rainSummary.headlineNl,
        previewWeatherCode = current?.weatherCode ?: 2,
        previewIsDay = current?.isDay ?: true,
        allowFollowDefault = false,
        isFollowingDefault = false,
        defaultSummaryLabel = null,
        tagPrefix = "widget_hub",
        onToggleFollowDefault = {},
        onTransparencyPreviewChange = { pct ->
            liveTransparencyPercent = pct
        },
        onTransparencyCommit = { pct ->
            liveTransparencyPercent = pct
            updateGlobalWidgetSettings(
                globalSettings.copy(transparencyPercent = pct),
                "Widget-transparantie ingesteld op $pct%."
            )
        },
        onGlassStyleChange = { style ->
            updateGlobalWidgetSettings(
                globalSettings.copy(glassStyle = style),
                "Widgetstijl ingesteld op ${style.labelNl}."
            )
        },
        onShowBorderChange = { showBorder ->
            updateGlobalWidgetSettings(
                globalSettings.copy(showBorder = showBorder),
                if (showBorder) "Glasrand op widgets ingeschakeld." else "Glasrand op widgets uitgeschakeld."
            )
        }
    )

    // Widget display units & background refresh interval settings
    WidgetUnitsAndIntervalCard(
        title = "Widget-instellingen",
        subtitle = "Standaard weergave-eenheden en update-interval voor alle startschermwidgets.",
        appPreferences = preferences,
        defaultIntervalLabel = null,
        selectedTemperature = globalSettings.temperatureUnitOverride,
        selectedWind = globalSettings.windUnitOverride,
        selectedPrecipitation = globalSettings.precipitationUnitOverride,
        selectedInterval = globalSettings.refreshInterval,
        includeDefaultIntervalChip = false,
        tagPrefix = "widget_hub",
        onTemperatureChange = { unit ->
            updateGlobalWidgetSettings(
                globalSettings.copy(temperatureUnitOverride = unit),
                "Widget-temperatuur ingesteld op ${unit?.labelNl ?: "app-instelling"}."
            )
        },
        onWindChange = { unit ->
            updateGlobalWidgetSettings(
                globalSettings.copy(windUnitOverride = unit),
                "Widget-windsnelheid ingesteld op ${unit?.symbol ?: "app-instelling"}."
            )
        },
        onPrecipitationChange = { unit ->
            updateGlobalWidgetSettings(
                globalSettings.copy(precipitationUnitOverride = unit),
                "Widget-neerslag ingesteld op ${unit?.labelNl ?: "app-instelling"}."
            )
        },
        onIntervalChange = { interval ->
            val target = interval ?: WidgetRefreshInterval.MINUTES_30
            updateGlobalWidgetSettings(
                globalSettings.copy(refreshInterval = target),
                "Update-interval voor widgets ingesteld op: ${target.labelNl}."
            )
        }
    )

    // Direct per-widget configuration list for already placed widgets
    if (placedWidgets.isNotEmpty()) {
        GlassCard {
            Text(
                text = "Geplaatste widgets (${placedWidgets.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tik op een widget om locatie, transparantie, eenheden of update-interval afzonderlijk aan te passen.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                placedWidgets.forEach { info ->
                    val binding = placedBindings[info.appWidgetId]
                    val effPrefs = WidgetSettingsResolver.resolveEffectivePreferences(preferences, globalSettings, binding)
                    val effInterval = WidgetSettingsResolver.resolveEffectiveInterval(globalSettings, binding)
                    val effAppearance = WidgetSettingsResolver.resolveEffectiveAppearance(globalSettings, binding)
                    val locLabel = if (binding == null || binding.followActiveLocation) {
                        "Actieve stad"
                    } else {
                        "Vaste locatie"
                    }
                    val summary = "$locLabel · ${effAppearance.clampedTransparency}% transparant · ${effPrefs.temperatureUnit.symbol} · ${effInterval.shortLabelNl}"
                    PlacedWidgetConfigureRow(
                        typeLabel = info.typeLabelNl,
                        summaryLine = summary,
                        appWidgetId = info.appWidgetId,
                        onConfigure = {
                            val intent = Intent(context, WidgetConfigureActivity::class.java).apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, info.appWidgetId)
                            }
                            context.startActivity(intent)
                        }
                    )
                }
            }
        }
    }

    if (statusMessage != null) {
        GlassStatusBanner(
            message = statusMessage!!,
            icon = Icons.Outlined.Widgets,
            accentColor = glass.accent
        )
    }

    // Widget 1: Current Weather (2x2 & 4x1)
    WidgetPreviewOfferCard(
        title = "Actueel weer",
        sizeTag = "2×2 & 4×1 responsief",
        description = "Temperatuur, gevoelstemperatuur, wind/windstoten en actieve alerts. Schakelt automatisch tussen vierkante kaart en smalle 4×1 balk.",
        buttonTag = "pin_widget_current_button",
        onPin = {
            statusMessage = requestPinWidget(
                context = context,
                receiverClass = CurrentWeatherWidgetReceiver::class.java,
                widgetName = "Actueel weer"
            )
        }
    ) {
        WidgetWallpaperPreviewStage(
            scene = scene,
            appearance = liveAppearance,
            surface = liveSurface
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeLocation.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = AlertYellow,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = activeLocation.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = glass.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherGlyph(
                        weatherCode = current?.weatherCode ?: 2,
                        isDay = current?.isDay ?: true,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = tempStr,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "$descStr · Voelt als $feelsStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = windStr,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(liveSurface.innerCardColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }

    // Widget 2: Rain 2 hours & Hourly (4x2)
    WidgetPreviewOfferCard(
        title = "Regen 2 uur & Uurverwachting",
        sizeTag = "4×2",
        description = "15-minuten neerslagbalkjes voor de komende 2 uur, slimme buiensamenvatting (tik opent Radar) en de komende 5 uur.",
        buttonTag = "pin_widget_rain_hourly_button",
        onPin = {
            statusMessage = requestPinWidget(
                context = context,
                receiverClass = RainHourlyWidgetReceiver::class.java,
                widgetName = "Regen 2 uur & Uren"
            )
        }
    ) {
        WidgetWallpaperPreviewStage(
            scene = scene,
            appearance = liveAppearance,
            surface = liveSurface
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherGlyph(
                        weatherCode = current?.weatherCode ?: 61,
                        isDay = current?.isDay ?: true,
                        size = 24.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${activeLocation.name} · $tempStr",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = rainSummary.headlineNl,
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.accent
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Mini 8-bar 2-hour rain preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(liveSurface.innerCardColor)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    rainSummary.bars.forEach { bar ->
                        val heightDp = if (bar.intensityFraction <= 0f) 4.dp else (5f + bar.intensityFraction * 20f).dp
                        val color = when {
                            bar.intensityFraction <= 0f -> glass.borderSubtle
                            bar.isHeavy -> AlertOrange
                            else -> glass.accent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(heightDp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val sampleHours = snapshot?.hourly?.take(4).orEmpty()
                    if (sampleHours.isNotEmpty()) {
                        sampleHours.forEach { h ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(h.hourLabel, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                                Text(
                                    WeatherFormatters.formatTemperature(h.temperatureC, effectiveWidgetPrefs.temperatureUnit),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary
                                )
                            }
                        }
                    } else {
                        listOf("Nu", "+1u", "+2u", "+3u").forEach { lbl ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                                Text(tempStr, style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Widget 3: Extended 5-day (4x3)
    WidgetPreviewOfferCard(
        title = "Uitgebreid weer & 5-daags",
        sizeTag = "4×3",
        description = "Compleet OLED-overzicht met actueel weer, wind, regen- of waarschuwingspil en de 5-daagse verwachting met min/max temperaturen.",
        buttonTag = "pin_widget_extended_button",
        onPin = {
            statusMessage = requestPinWidget(
                context = context,
                receiverClass = ExtendedForecastWidgetReceiver::class.java,
                widgetName = "Uitgebreid 5-daags"
            )
        }
    ) {
        WidgetWallpaperPreviewStage(
            scene = scene,
            appearance = liveAppearance,
            surface = liveSurface
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherGlyph(
                        weatherCode = current?.weatherCode ?: 2,
                        isDay = current?.isDay ?: true,
                        size = 30.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tempStr,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${activeLocation.name} · $descStr",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.WaterDrop,
                                contentDescription = null,
                                tint = glass.accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = rainSummary.headlineNl,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accent
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(liveSurface.innerCardColor)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val previewDays = snapshot?.daily?.take(4).orEmpty()
                    if (previewDays.isNotEmpty()) {
                        previewDays.forEachIndexed { idx, day ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = WidgetWeatherLoader.formatCompactDayNl(day.dateIso, idx),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (idx == 0) glass.textPrimary else glass.textSecondary,
                                    modifier = Modifier.width(68.dp)
                                )
                                WeatherGlyph(weatherCode = day.weatherCode, isDay = true, size = 16.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (day.precipitationProbabilityMax >= 15) "${day.precipitationProbabilityMax}%" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accent,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${WeatherFormatters.formatTemperature(day.tempMinC, effectiveWidgetPrefs.temperatureUnit)} / ${WeatherFormatters.formatTemperature(day.tempMaxC, effectiveWidgetPrefs.temperatureUnit)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "5-daagse verwachting laadt zodra weerdata beschikbaar is.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun WidgetPreviewOfferCard(
    title: String,
    sizeTag: String,
    description: String,
    buttonTag: String,
    onPin: () -> Unit,
    previewContent: @Composable () -> Unit
) {
    val glass = LocalGlassPalette.current
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = sizeTag,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.activeChipBackground)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )
        Spacer(Modifier.height(12.dp))
        previewContent()
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onPin,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = glass.accent,
                contentColor = if (glass.isDark) OledBlack else Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag(buttonTag)
        ) {
            Icon(
                imageVector = Icons.Outlined.AddToHomeScreen,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Zet op startscherm", fontWeight = FontWeight.Bold)
        }
    }
}

private fun requestPinWidget(
    context: Context,
    receiverClass: Class<*>,
    widgetName: String
): String {
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, receiverClass)
    return if (appWidgetManager.isRequestPinAppWidgetSupported) {
        val launched = runCatching {
            appWidgetManager.requestPinAppWidget(provider, null, null)
        }.getOrDefault(false)
        if (launched) {
            "Systeemdialoog geopend om '$widgetName' op je startscherm te zetten."
        } else {
            "Kon '$widgetName' niet direct pinnen. Houd je startscherm lang ingedrukt → Widgets → Lekker Weertje?."
        }
    } else {
        "Je startscherm ondersteunt geen direct pinnen. Houd een lege plek op je startscherm lang ingedrukt → Widgets → Lekker Weertje?."
    }
}
