package nl.misterverhoef.lekkerweertje.feature.weather

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.AirQualityInfo
import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import nl.misterverhoef.lekkerweertje.core.domain.DailyForecast
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.KnmiStationObservation
import nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlert
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassErrorCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassShimmerCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassStatusBanner
import nl.misterverhoef.lekkerweertje.core.ui.components.WeatherGlyph
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRed
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherHomeScreen(
    uiState: WeatherUiState,
    localAlerts: List<LocalWeatherAlert> = emptyList(),
    onRefresh: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenModels: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val snapshot = uiState.snapshot
    val prefs = uiState.preferences

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("weather_home_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Offline or stale data banner
            if (uiState.isOffline && snapshot != null) {
                item(key = "offline_banner") {
                    GlassStatusBanner(
                        message = "Offline · opgeslagen gegevens (${WeatherFormatters.formatRelativeAgeNl(snapshot.fetchedAtEpochMs)})",
                        actionLabel = "Ververs",
                        onAction = onRefresh
                    )
                }
            }

            // Active official warning banner for the location's country
            val topAlert = uiState.activeCountryAlerts?.alerts?.firstOrNull()
            if (topAlert != null) {
                item(key = "alert_banner") {
                    val accent = when (topAlert.severity) {
                        AlertSeverity.RED -> AlertRed
                        AlertSeverity.ORANGE -> AlertOrange
                        AlertSeverity.YELLOW -> AlertYellow
                        AlertSeverity.GREEN -> StatusGreen
                    }
                    GlassStatusBanner(
                        message = "${topAlert.severity.codeLabelNl} (${uiState.activeLocation.countryCode}): ${topAlert.eventType} — ${topAlert.areaDesc}",
                        icon = Icons.Outlined.WarningAmber,
                        accentColor = accent,
                        actionLabel = "Bekijk",
                        onAction = onOpenAlerts,
                        modifier = Modifier.testTag("home_alert_banner")
                    )
                }
            }

            // Active location-specific rain / wind / storm / frost alert banner
            val topLocalAlert = localAlerts.firstOrNull()
            if (topLocalAlert != null) {
                item(key = "local_alert_banner") {
                    val accent = when {
                        topLocalAlert.severity == AlertSeverity.RED -> AlertRed
                        topLocalAlert.severity == AlertSeverity.ORANGE -> AlertOrange
                        topLocalAlert.type == LocalAlertType.RAIN -> glass.accent
                        else -> AlertYellow
                    }
                    val icon = if (topLocalAlert.type == LocalAlertType.RAIN) {
                        Icons.Outlined.WaterDrop
                    } else {
                        Icons.Outlined.WarningAmber
                    }
                    val extraCount = localAlerts.size - 1
                    val suffix = if (extraCount > 0) " (+$extraCount meer)" else ""
                    GlassStatusBanner(
                        message = "${topLocalAlert.title} · ${topLocalAlert.timingLabel}$suffix",
                        icon = icon,
                        accentColor = accent,
                        actionLabel = "Alerts",
                        onAction = onOpenAlerts,
                        modifier = Modifier.testTag("home_local_alert_banner")
                    )
                }
            }

            // Initial loading shimmer or error without cache
            if (snapshot == null) {
                if (uiState.errorMessage != null && !uiState.isRefreshing) {
                    item(key = "empty_error") {
                        GlassErrorCard(
                            title = "Weerdata niet beschikbaar",
                            message = uiState.errorMessage,
                            onRetry = onRefresh
                        )
                    }
                } else {
                    item(key = "shimmer_hero") { GlassShimmerCard(height = 170.dp) }
                    item(key = "shimmer_metrics") { GlassShimmerCard(height = 104.dp) }
                    item(key = "shimmer_hourly") { GlassShimmerCard(height = 148.dp) }
                    item(key = "shimmer_daily") { GlassShimmerCard(height = 220.dp) }
                }
                return@LazyColumn
            }

            // Hero Current Weather
            item(key = "hero") {
                HeroCurrentSection(snapshot = snapshot, prefs = prefs)
            }

            // Primary 3-column metrics
            item(key = "primary_metrics") {
                PrimaryMetricsCard(snapshot = snapshot, prefs = prefs)
            }

            // Live KNMI EDR 10-minute weather station observation (NL, when KNMI_EDR_API_KEY is configured)
            snapshot.knmiObservation?.let { knmiObs ->
                item(key = "knmi_station_observation") {
                    KnmiStationObservationCard(observation = knmiObs, prefs = prefs)
                }
            }

            // Secondary atmospheric details (humidity, pressure, sunrise/sunset)
            item(key = "secondary_metrics") {
                SecondaryAtmosphereCard(snapshot = snapshot)
            }

            // 24-hour forecast strip
            if (snapshot.hourly.isNotEmpty()) {
                item(key = "hourly_forecast") {
                    HourlyForecastCard(hourly = snapshot.hourly, prefs = prefs)
                }
            }

            // 7-day forecast with temperature range bars
            if (snapshot.daily.isNotEmpty()) {
                item(key = "daily_forecast") {
                    DailyForecastCard(daily = snapshot.daily, prefs = prefs)
                }
            }

            // Air Quality (CAMS Europe)
            snapshot.airQuality?.let { aqi ->
                item(key = "air_quality") {
                    AirQualityCard(aqi = aqi)
                }
            }

            // Quick jump to Multi-Model comparison
            item(key = "models_teaser") {
                GlassCard(
                    onClick = onOpenModels,
                    modifier = Modifier.testTag("home_open_models_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Hoe zeker is deze verwachting?",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Vergelijk ECMWF, ICON, KNMI HARMONIE en GFS en bekijk de modelspreiding.",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Modellen ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.accent
                        )
                    }
                }
            }

            // Source & Timestamp Transparency Footer
            item(key = "source_footer") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = glass.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = WeatherFormatters.formatRelativeAgeNl(snapshot.fetchedAtEpochMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                    }
                    Text(
                        text = if (snapshot.knmiObservation != null) {
                            "Bron: Open-Meteo, KNMI EDR & CAMS"
                        } else {
                            "Bron: Open-Meteo & CAMS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HeroCurrentSection(
    snapshot: WeatherSnapshot,
    prefs: UserPreferences
) {
    val glass = LocalGlassPalette.current
    val current = snapshot.current
    val today = snapshot.daily.firstOrNull()
    val conditionText = WeatherFormatters.wmoDescriptionNl(current.weatherCode)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = WeatherFormatters.formatTemperature(current.temperatureC, prefs.temperatureUnit),
                style = MaterialTheme.typography.displayLarge.copy(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = if (glass.isDark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.65f),
                        offset = androidx.compose.ui.geometry.Offset(0f, 3f),
                        blurRadius = 14f
                    )
                ),
                color = glass.textPrimary,
                modifier = Modifier.testTag("hero_temperature")
            )
            Text(
                text = conditionText,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Voelt als ${WeatherFormatters.formatTemperature(current.apparentTemperatureC, prefs.temperatureUnit, includeUnit = true)}",
                style = MaterialTheme.typography.bodyLarge,
                color = glass.textSecondary
            )
            if (today != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Max ${WeatherFormatters.formatTemperature(today.tempMaxC, prefs.temperatureUnit)}  ·  Min ${WeatherFormatters.formatTemperature(today.tempMinC, prefs.temperatureUnit)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
            }
        }
        WeatherGlyph(
            weatherCode = current.weatherCode,
            isDay = current.isDay,
            size = 96.dp,
            contentDescriptionText = conditionText
        )
    }
}

@Composable
private fun PrimaryMetricsCard(
    snapshot: WeatherSnapshot,
    prefs: UserPreferences
) {
    val glass = LocalGlassPalette.current
    val current = snapshot.current
    val nextHourProb = snapshot.hourly.firstOrNull()?.precipitationProbability ?: 0

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricColumn(
                icon = Icons.Outlined.Air,
                label = "Wind",
                value = WeatherFormatters.formatWind(current.windSpeedKmh, prefs.windUnit),
                detail = "${WeatherFormatters.windDirectionCompassNl(current.windDirectionDeg)} · stoten ${WeatherFormatters.formatWind(current.windGustsKmh, prefs.windUnit)}"
            )
            Box(
                Modifier
                    .width(1.dp)
                    .height(54.dp)
                    .background(glass.borderSubtle)
            )
            MetricColumn(
                icon = Icons.Outlined.WaterDrop,
                label = "Neerslag",
                value = "$nextHourProb%",
                detail = WeatherFormatters.formatPrecipitation(current.precipitationMm, prefs.precipitationUnit)
            )
            Box(
                Modifier
                    .width(1.dp)
                    .height(54.dp)
                    .background(glass.borderSubtle)
            )
            MetricColumn(
                icon = Icons.Outlined.WbSunny,
                label = "UV-index",
                value = current.uvIndex.roundToInt().toString(),
                detail = WeatherFormatters.uvLabelNl(current.uvIndex)
            )
        }
    }
}

@Composable
private fun RowScope.MetricColumn(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String
) {
    val glass = LocalGlassPalette.current
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = glass.accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = glass.textPrimary,
            maxLines = 1
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KnmiStationObservationCard(
    observation: KnmiStationObservation,
    prefs: UserPreferences
) {
    val glass = LocalGlassPalette.current
    val measuredTime = WeatherFormatters.formatIsoHour(observation.observedAtIso)

    GlassCard(
        borderColor = StatusGreen.copy(alpha = 0.45f),
        modifier = Modifier.testTag("knmi_station_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "KNMI Meetstation · ${observation.stationName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = "10-min waarneming om $measuredTime · ${observation.distanceKm} km afstand",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(StatusGreen.copy(alpha = 0.20f))
                    .border(1.dp, StatusGreen.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "LIVE METING",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = StatusGreen
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = glass.borderSubtle)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            observation.temperatureC?.let { temp ->
                PollutantItem("Gemeten", WeatherFormatters.formatTemperature(temp, prefs.temperatureUnit, includeUnit = true))
            }
            observation.windSpeedKmh?.let { wind ->
                val dir = observation.windDirectionDeg?.let { " ${WeatherFormatters.windDirectionCompassNl(it)}" }.orEmpty()
                PollutantItem("Wind", "${WeatherFormatters.formatWind(wind, prefs.windUnit)}$dir")
            }
            observation.windGustsKmh?.let { gust ->
                PollutantItem("Windstoot", WeatherFormatters.formatWind(gust, prefs.windUnit))
            }
            observation.visibilityMeters?.let { vis ->
                val visText = if (vis >= 1000) "${(vis / 1000.0).roundToInt()} km" else "$vis m"
                PollutantItem("Zicht", visText)
            } ?: observation.pressureHpa?.let { hpa ->
                PollutantItem("Luchtdruk", "${hpa.roundToInt()} hPa")
            }
        }
    }
}

@Composable
private fun SecondaryAtmosphereCard(snapshot: WeatherSnapshot) {
    val glass = LocalGlassPalette.current
    val current = snapshot.current
    val today = snapshot.daily.firstOrNull()
    val sunrise = today?.sunriseIso?.takeIf { it.isNotBlank() }?.let { WeatherFormatters.formatIsoHour(it) } ?: "—"
    val sunset = today?.sunsetIso?.takeIf { it.isNotBlank() }?.let { WeatherFormatters.formatIsoHour(it) } ?: "—"

    GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CompactStatChip(
                icon = Icons.Outlined.Opacity,
                label = "Vocht",
                value = "${current.humidityPercent}%"
            )
            CompactStatChip(
                icon = Icons.Outlined.Compress,
                label = "Druk",
                value = "${current.pressureHpa.roundToInt()} hPa"
            )
            CompactStatChip(
                icon = Icons.Outlined.WbTwilight,
                label = "Zon",
                value = "$sunrise / $sunset"
            )
        }
    }
}

@Composable
private fun CompactStatChip(
    icon: ImageVector,
    label: String,
    value: String
) {
    val glass = LocalGlassPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = glass.accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
            Text(value, style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
        }
    }
}

@Composable
private fun AirQualityCard(aqi: AirQualityInfo) {
    val glass = LocalGlassPalette.current
    var expanded by remember { mutableStateOf(false) }
    val statusColor = when {
        aqi.europeanAqi <= 20 -> StatusGreen
        aqi.europeanAqi <= 40 -> glass.accent
        aqi.europeanAqi <= 60 -> AlertYellow
        aqi.europeanAqi <= 80 -> AlertOrange
        else -> AlertRed
    }
    val label = WeatherFormatters.aqiLabelNl(aqi.europeanAqi)

    GlassCard(
        onClick = { expanded = !expanded },
        modifier = Modifier.testTag("air_quality_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudQueue,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Luchtkwaliteit (CAMS Europa)",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = "Europese AQI ${aqi.europeanAqi} · $label",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.20f))
                    .border(1.dp, statusColor.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Inklappen" else "Details bekijken",
                tint = glass.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 12.dp)) {
                HorizontalDivider(color = glass.borderSubtle)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PollutantItem("PM2.5", aqi.pm25?.let { "${it.roundToInt()} µg/m³" } ?: "—")
                    PollutantItem("PM10", aqi.pm10?.let { "${it.roundToInt()} µg/m³" } ?: "—")
                    PollutantItem("NO₂", aqi.nitrogenDioxide?.let { "${it.roundToInt()} µg/m³" } ?: "—")
                    PollutantItem("O₃", aqi.ozone?.let { "${it.roundToInt()} µg/m³" } ?: "—")
                }
            }
        }
    }
}

@Composable
private fun PollutantItem(label: String, value: String) {
    val glass = LocalGlassPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
    }
}

@Composable
private fun HourlyForecastCard(
    hourly: List<HourlyForecast>,
    prefs: UserPreferences
) {
    val glass = LocalGlassPalette.current
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Komende 24 uur",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Text(
                text = "Per uur",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag("hourly_forecast_row")
        ) {
            itemsIndexed(hourly) { index, item ->
                val isNow = index == 0
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isNow) glass.activeChipBackground else glass.surfaceBottom)
                        .border(
                            1.dp,
                            if (isNow) glass.accent.copy(alpha = 0.55f) else glass.borderSubtle,
                            RoundedCornerShape(18.dp)
                        )
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = item.hourLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isNow) glass.textPrimary else glass.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    WeatherGlyph(
                        weatherCode = item.weatherCode,
                        isDay = item.isDay,
                        size = 30.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = WeatherFormatters.formatTemperature(item.temperatureC, prefs.temperatureUnit),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${item.precipitationProbability}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.precipitationProbability >= 40) glass.accent else glass.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyForecastCard(
    daily: List<DailyForecast>,
    prefs: UserPreferences
) {
    val glass = LocalGlassPalette.current
    val weekMin = daily.minOfOrNull { it.tempMinC } ?: 0.0
    val weekMax = daily.maxOfOrNull { it.tempMaxC } ?: 20.0
    val rangeSpan = (weekMax - weekMin).coerceAtLeast(1.0)
    var expandedIndex by remember { mutableStateOf<Int?>(null) }

    GlassCard {
        Text(
            text = "Komende 7 dagen",
            style = MaterialTheme.typography.titleMedium,
            color = glass.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        daily.forEachIndexed { idx, day ->
            val isExpanded = expandedIndex == idx
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { expandedIndex = if (isExpanded) null else idx }
                    .padding(vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = day.dayName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = glass.textPrimary,
                        modifier = Modifier.width(86.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    WeatherGlyph(
                        weatherCode = day.weatherCode,
                        isDay = true,
                        size = 26.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (day.precipitationProbabilityMax >= 15) "${day.precipitationProbabilityMax}%" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accent,
                        modifier = Modifier.width(34.dp)
                    )
                    Text(
                        text = WeatherFormatters.formatTemperature(day.tempMinC, prefs.temperatureUnit),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary,
                        modifier = Modifier.width(32.dp)
                    )
                    // Normalized temperature range bar
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(glass.borderSubtle)
                    ) {
                        val startFrac = ((day.tempMinC - weekMin) / rangeSpan).toFloat().coerceIn(0f, 0.9f)
                        val widthFrac = ((day.tempMaxC - day.tempMinC) / rangeSpan).toFloat().coerceIn(0.1f, 1f - startFrac)
                        Row(Modifier.fillMaxSize()) {
                            if (startFrac > 0f) Spacer(Modifier.weight(startFrac))
                            Box(
                                modifier = Modifier
                                    .weight(widthFrac)
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(glass.accent, AlertYellow)
                                        )
                                    )
                            )
                            val rem = (1f - startFrac - widthFrac).coerceAtLeast(0f)
                            if (rem > 0f) Spacer(Modifier.weight(rem))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = WeatherFormatters.formatTemperature(day.tempMaxC, prefs.temperatureUnit),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        modifier = Modifier.width(32.dp)
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = WeatherFormatters.wmoDescriptionNl(day.weatherCode),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Text(
                            text = "Regen ${WeatherFormatters.formatPrecipitation(day.precipitationSumMm, prefs.precipitationUnit)} · Wind max ${WeatherFormatters.formatWind(day.windSpeedMaxKmh, prefs.windUnit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                    }
                }
            }
            if (idx < daily.lastIndex) {
                HorizontalDivider(color = glass.borderSubtle)
            }
        }
    }
}
