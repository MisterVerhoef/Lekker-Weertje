package nl.misterverhoef.lekkerweertje.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.BuildConfig
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreference
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreviewOverride
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.feature.locations.LocationManagerContent
import nl.misterverhoef.lekkerweertje.feature.weather.LocationSearchState
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetHubSection

private enum class MoreDestination {
    MENU,
    LOCATIONS,
    WIDGETS,
    SETTINGS,
    SOURCES,
    ABOUT
}

@Composable
fun MoreScreen(
    activeLocation: SavedLocation,
    snapshot: WeatherSnapshot?,
    savedLocations: List<SavedLocation>,
    activeLocationId: String,
    searchState: LocationSearchState,
    preferences: UserPreferences,
    themePreview: ThemePreviewOverride,
    liveSolarPhase: SolarPhase,
    liveAtmosphere: WeatherAtmosphere,
    cachedLocationsCount: Int,
    hasLocationPermission: () -> Boolean,
    onQueryChange: (String) -> Unit,
    onSelectSaved: (String) -> Unit,
    onAddAndSelect: (SavedLocation) -> Unit,
    onAddAsFavorite: (SavedLocation) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onRequestGpsLocation: () -> Unit,
    onPermissionDenied: () -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onWindUnitChange: (WindUnit) -> Unit,
    onPrecipitationUnitChange: (PrecipitationUnit) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUpdateThemePreview: (ThemePreviewOverride) -> Unit,
    onClearThemePreview: () -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    var destination by remember { mutableStateOf(MoreDestination.MENU) }

    BackHandler(enabled = destination != MoreDestination.MENU) {
        destination = MoreDestination.MENU
    }

    when (destination) {
        MoreDestination.MENU -> MoreMenuHub(
            savedCount = savedLocations.size,
            favoriteCount = savedLocations.count { it.isFavorite },
            preferences = preferences,
            cachedLocationsCount = cachedLocationsCount,
            onNavigate = { destination = it },
            modifier = modifier
        )

        MoreDestination.LOCATIONS -> SubScreenScaffold(
            title = "Favorieten & Locaties",
            onBack = { destination = MoreDestination.MENU },
            modifier = modifier
        ) {
            LocationManagerContent(
                savedLocations = savedLocations,
                activeLocationId = activeLocationId,
                searchState = searchState,
                hasLocationPermission = hasLocationPermission,
                onQueryChange = onQueryChange,
                onSelectSaved = onSelectSaved,
                onAddAndSelect = onAddAndSelect,
                onAddAsFavorite = onAddAsFavorite,
                onToggleFavorite = onToggleFavorite,
                onDeleteSaved = onDeleteSaved,
                onRequestGpsLocation = onRequestGpsLocation,
                onPermissionDenied = onPermissionDenied
            )
        }

        MoreDestination.WIDGETS -> SubScreenScaffold(
            title = "Weerwidgets",
            onBack = { destination = MoreDestination.MENU },
            modifier = modifier
        ) {
            WidgetHubSection(
                activeLocation = activeLocation,
                snapshot = snapshot,
                preferences = preferences
            )
        }

        MoreDestination.SETTINGS -> SubScreenScaffold(
            title = "Instellingen",
            onBack = { destination = MoreDestination.MENU },
            modifier = modifier
        ) {
            SettingsSection(
                preferences = preferences,
                themePreview = themePreview,
                liveSolarPhase = liveSolarPhase,
                liveAtmosphere = liveAtmosphere,
                onTemperatureUnitChange = onTemperatureUnitChange,
                onWindUnitChange = onWindUnitChange,
                onPrecipitationUnitChange = onPrecipitationUnitChange,
                onThemeChange = onThemeChange,
                onUpdateThemePreview = onUpdateThemePreview,
                onClearThemePreview = onClearThemePreview,
                onReducedMotionChange = onReducedMotionChange
            )
        }

        MoreDestination.SOURCES -> SubScreenScaffold(
            title = "Databronnen & Methodiek",
            onBack = { destination = MoreDestination.MENU },
            modifier = modifier
        ) {
            SourcesTransparencySection()
        }

        MoreDestination.ABOUT -> SubScreenScaffold(
            title = "Over & Offline Cache",
            onBack = { destination = MoreDestination.MENU },
            modifier = modifier
        ) {
            AboutAndCacheSection(
                cachedLocationsCount = cachedLocationsCount,
                onClearCache = onClearCache
            )
        }
    }
}

@Composable
private fun MoreMenuHub(
    savedCount: Int,
    favoriteCount: Int,
    preferences: UserPreferences,
    cachedLocationsCount: Int,
    onNavigate: (MoreDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("more_menu_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Meer",
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
            )
            Text(
                text = "Favorieten, eenheden, thema en bronverantwoording",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }

        item {
            MoreMenuItemCard(
                icon = Icons.Outlined.LocationOn,
                title = "Favoriete plaatsen & locaties",
                subtitle = "$favoriteCount favorieten · $savedCount opgeslagen plaatsen · optionele GPS",
                tag = "more_item_locations",
                onClick = { onNavigate(MoreDestination.LOCATIONS) }
            )
        }

        item {
            MoreMenuItemCard(
                icon = Icons.Outlined.Widgets,
                title = "Weerwidgets (OLED Glass)",
                subtitle = "Actueel (2×2 & 4×1), Regen 2 uur & Uren (4×2) en 5-daags (4×3)",
                tag = "more_item_widgets",
                onClick = { onNavigate(MoreDestination.WIDGETS) }
            )
        }

        item {
            MoreMenuItemCard(
                icon = Icons.Outlined.Tune,
                title = "Instellingen & Eenheden",
                subtitle = "${preferences.temperatureUnit.symbol} · ${preferences.windUnit.symbol} · ${preferences.precipitationUnit.symbol} · ${preferences.themePreference.labelNl}",
                tag = "more_item_settings",
                onClick = { onNavigate(MoreDestination.SETTINGS) }
            )
        }

        item {
            MoreMenuItemCard(
                icon = Icons.Outlined.Public,
                title = "Databronnen & Methodiek",
                subtitle = "Open-Meteo, ECMWF, ICON, KNMI, GFS, RainViewer, MeteoAlarm",
                tag = "more_item_sources",
                onClick = { onNavigate(MoreDestination.SOURCES) }
            )
        }

        item {
            MoreMenuItemCard(
                icon = Icons.Outlined.Info,
                title = "Over Lekker Weertje? & Cache",
                subtitle = "Versie ${BuildConfig.VERSION_NAME} · $cachedLocationsCount locaties offline opgeslagen",
                tag = "more_item_about",
                onClick = { onNavigate(MoreDestination.ABOUT) }
            )
        }
    }
}

@Composable
private fun MoreMenuItemCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassPalette.current
    GlassCard(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.textSecondary
            )
        }
    }
}

@Composable
private fun SubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val glass = LocalGlassPalette.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("more_subscreen_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Terug naar Meer",
                        tint = glass.textPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
            }
        }
        item {
            content()
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsSection(
    preferences: UserPreferences,
    themePreview: ThemePreviewOverride,
    liveSolarPhase: SolarPhase,
    liveAtmosphere: WeatherAtmosphere,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onWindUnitChange: (WindUnit) -> Unit,
    onPrecipitationUnitChange: (PrecipitationUnit) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUpdateThemePreview: (ThemePreviewOverride) -> Unit,
    onClearThemePreview: () -> Unit,
    onReducedMotionChange: (Boolean) -> Unit
) {
    val glass = LocalGlassPalette.current
    val previewWeathers = remember {
        listOf(
            WeatherAtmosphere.CLEAR_DAY,
            WeatherAtmosphere.PARTLY_CLOUDY,
            WeatherAtmosphere.OVERCAST,
            WeatherAtmosphere.RAIN,
            WeatherAtmosphere.STORM,
            WeatherAtmosphere.SNOW,
            WeatherAtmosphere.FOG
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            Text("Weergavethema (OLED Liquid Glass)", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Dynamisch past kleurdiepte, lichtreflecties en subtiele weer-effecten aan op zonnestand en weer, geoptimaliseerd voor OLED-schermen.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePreference.entries.forEach { theme ->
                    ChoiceChip(
                        label = theme.labelNl,
                        selected = preferences.themePreference == theme,
                        tag = "pref_theme_${theme.name}",
                        onClick = { onThemeChange(theme) }
                    )
                }
            }
        }

        GlassCard(
            borderColor = if (themePreview.isActive) glass.accent.copy(alpha = 0.65f) else null,
            modifier = Modifier.testTag("theme_preview_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Live Sfeer-preview", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                    Text(
                        text = "Actueel live: ${liveSolarPhase.labelNl} · ${liveAtmosphere.labelNl}",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                if (themePreview.isActive) {
                    ChoiceChip(
                        label = "Reset live",
                        selected = true,
                        tag = "theme_preview_reset",
                        onClick = onClearThemePreview
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Dagdeel (zonnestand)", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(
                    label = "Live",
                    selected = themePreview.solarPhase == null,
                    tag = "preview_phase_LIVE",
                    onClick = { onUpdateThemePreview(themePreview.copy(solarPhase = null)) }
                )
                SolarPhase.entries.forEach { phase ->
                    ChoiceChip(
                        label = phase.labelNl,
                        selected = themePreview.solarPhase == phase,
                        tag = "preview_phase_${phase.name}",
                        onClick = { onUpdateThemePreview(themePreview.copy(solarPhase = phase)) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Weertype", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(
                    label = "Live",
                    selected = themePreview.atmosphere == null,
                    tag = "preview_weather_LIVE",
                    onClick = { onUpdateThemePreview(themePreview.copy(atmosphere = null)) }
                )
                previewWeathers.forEach { weather ->
                    ChoiceChip(
                        label = weather.labelNl,
                        selected = themePreview.atmosphere == weather,
                        tag = "preview_weather_${weather.name}",
                        onClick = { onUpdateThemePreview(themePreview.copy(atmosphere = weather)) }
                    )
                }
            }
        }

        GlassCard {
            Text("Temperatuur", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TemperatureUnit.entries.forEach { unit ->
                    ChoiceChip(
                        label = unit.labelNl,
                        selected = preferences.temperatureUnit == unit,
                        tag = "pref_temp_${unit.name}",
                        onClick = { onTemperatureUnitChange(unit) }
                    )
                }
            }
        }

        GlassCard {
            Text("Windsnelheid", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WindUnit.entries.forEach { unit ->
                    ChoiceChip(
                        label = unit.symbol,
                        selected = preferences.windUnit == unit,
                        tag = "pref_wind_${unit.name}",
                        onClick = { onWindUnitChange(unit) }
                    )
                }
            }
        }

        GlassCard {
            Text("Neerslag", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrecipitationUnit.entries.forEach { unit ->
                    ChoiceChip(
                        label = unit.labelNl,
                        selected = preferences.precipitationUnit == unit,
                        tag = "pref_precip_${unit.name}",
                        onClick = { onPrecipitationUnitChange(unit) }
                    )
                }
            }
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Verminderde beweging", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                    Text(
                        text = "Bevriest achtergrondsanimaties, weer-effecten en kleurovergangen voor rustiger OLED-beeld.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = preferences.reducedMotion,
                    onCheckedChange = onReducedMotionChange,
                    modifier = Modifier.testTag("pref_reduced_motion")
                )
            }
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(CircleShape)
            .background(if (selected) glass.activeChipBackground else glass.surfaceBottom)
            .border(
                width = 1.dp,
                color = if (selected) glass.borderHighlight else glass.border,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) glass.textPrimary else glass.textSecondary
        )
    }
}

@Composable
private fun SourcesTransparencySection() {
    val glass = LocalGlassPalette.current
    val uriHandler = LocalUriHandler.current

    val knmiStatus = buildList {
        if (nl.misterverhoef.lekkerweertje.core.network.KnmiSecrets.hasEdrKey) add("EDR actief")
        if (nl.misterverhoef.lekkerweertje.core.network.KnmiSecrets.hasWmsKey) add("WMS actief")
    }.joinToString(" · ").ifBlank { "Optioneel via Secrets (standaard Open-Meteo/RainViewer)" }

    val providers = listOf(
        Triple(
            "KNMI Data Platform (EDR & WMS · $knmiStatus)",
            "Officiële 10-minuten metingen van Nederlandse KNMI-weerstations (EDR API) en 5-minuten neerslagradar + 2-uurs nowcast (WMS ADAGUC) wanneer gekoppeld via het Secrets panel.",
            "https://developer.dataplatform.knmi.nl/"
        ),
        Triple(
            "Open-Meteo (Weer, Modellen & Geocoding)",
            "Actuele verwachtingen, 15-minuten neerslag, Europese plaatszoekfunctie en directe modelruns van ECMWF IFS, DWD ICON, KNMI HARMONIE-AROME en NOAA GFS.",
            "https://open-meteo.com/"
        ),
        Triple(
            "CAMS Europe (Luchtkwaliteit)",
            "Europese luchtkwaliteitsindex (AQI), fijnstof (PM2.5/PM10), NO₂ en ozon op ~11 km resolutie via Open-Meteo Air Quality.",
            "https://atmosphere.copernicus.eu/"
        ),
        Triple(
            "RainViewer Weather Maps API",
            "Live neerslagradar voor heel Europa (afgelopen ~2 uur, tot zoom 7) weergegeven als tegel-overlay.",
            "https://www.rainviewer.com/"
        ),
        Triple(
            "MeteoAlarm & KNMI (Officiële Waarschuwingen)",
            "Europese Atom/CAP waarschuwingsfeeds van nationale meteorologische diensten, waaronder het KNMI (Nederland), KMI (België) en DWD (Duitsland).",
            "https://meteoalarm.org/"
        ),
        Triple(
            "OpenStreetMap Basiskaarten",
            "Sleutelvrije kaarttegels voor de interactieve radarweergave onder © OpenStreetMap-bijdragers, met donker oceaanblauw kleurfilter in donkere modus.",
            "https://www.openstreetmap.org/copyright"
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            Text(
                text = "Eerlijke verwachtingsinterpretatie",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Consensus tussen weermodellen is géén zekerheid. Lekker Weertje? verzint geen betrouwbaarheidspercentages of niet-geverifieerde vaardigheidsscores. In plaats daarvan toont de app het ongewogen gemiddelde én de exacte min–max spreiding tussen ECMWF, ICON, KNMI HARMONIE en GFS.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }

        GlassCard {
            providers.forEachIndexed { index, (name, desc, url) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(url) }
                        .padding(vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = "Open $name",
                            tint = glass.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                if (index < providers.lastIndex) {
                    HorizontalDivider(color = glass.borderSubtle)
                }
            }
        }
    }
}

@Composable
private fun AboutAndCacheSection(
    cachedLocationsCount: Int,
    onClearCache: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            Text(
                text = "Lekker Weertje? v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Een Android-native Europese weerapp zonder accounts, zonder tracking en zonder verborgen betaalde API's. Locatietoegang wordt uitsluitend op jouw expliciete verzoek gebruikt.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }

        GlassCard {
            Text(
                text = "Lokale offline Room-cache",
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Momenteel opgeslagen voor offline gebruik: $cachedLocationsCount locatie(s) met bijbehorende modelruns en landwaarschuwingen.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onClearCache,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = glass.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("clear_cache_button")
            ) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cache wissen en opnieuw verversen")
            }
        }
    }
}
