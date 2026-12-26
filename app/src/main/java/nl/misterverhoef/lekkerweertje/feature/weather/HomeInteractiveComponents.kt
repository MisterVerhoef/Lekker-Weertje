package nl.misterverhoef.lekkerweertje.feature.weather

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.ActivityRating
import nl.misterverhoef.lekkerweertje.core.domain.ActivityVerdict
import nl.misterverhoef.lekkerweertje.core.domain.ClothingIconType
import nl.misterverhoef.lekkerweertje.core.domain.DailyForecast
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherBriefing
import nl.misterverhoef.lekkerweertje.core.domain.WeatherBriefingEngine
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.WeatherGlyph
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import kotlin.math.roundToInt

/**
 * Instant, deterministic Dutch weather & clothing briefing card shown on the Weather Home screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeWeatherAdviceCard(
    briefing: WeatherBriefing,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    GlassCard(
        modifier = modifier.testTag("home_weather_advice_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(glass.accent.copy(alpha = 0.16f))
                    .border(1.dp, glass.accent.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Checkroom,
                    contentDescription = null,
                    tint = glass.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Weer- & kledingadvies",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accent
                )
                Text(
                    text = briefing.headline,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = briefing.summary,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )

        if (briefing.clothingItems.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                briefing.clothingItems.forEach { item ->
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(glass.activeChipBackground.copy(alpha = 0.65f))
                            .border(1.dp, glass.borderSubtle, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = clothingIconFor(item.iconType),
                            contentDescription = null,
                            tint = glass.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = glass.borderSubtle)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActivityVerdictPill(
                verdict = briefing.cyclingVerdict,
                icon = Icons.AutoMirrored.Outlined.DirectionsBike,
                modifier = Modifier.weight(1f)
            )
            ActivityVerdictPill(
                verdict = briefing.outdoorVerdict,
                icon = Icons.Outlined.Park,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ActivityVerdictPill(
    verdict: ActivityVerdict,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val statusColor = when (verdict.rating) {
        ActivityRating.GOOD -> StatusGreen
        ActivityRating.MODERATE -> AlertYellow
        ActivityRating.POOR -> AlertOrange
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(statusColor.copy(alpha = 0.11f))
            .border(1.dp, statusColor.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "${verdict.title} · ${verdict.rating.labelNl}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = verdict.shortNote,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun clothingIconFor(type: ClothingIconType): ImageVector = when (type) {
    ClothingIconType.WINTER_COAT,
    ClothingIconType.SCARF_GLOVES -> Icons.Outlined.AcUnit
    ClothingIconType.RAIN_GEAR,
    ClothingIconType.UMBRELLA -> Icons.Outlined.Umbrella
    ClothingIconType.WINDPROOF -> Icons.Outlined.Air
    ClothingIconType.SUNGLASSES,
    ClothingIconType.SUNSCREEN -> Icons.Outlined.WbSunny
    ClothingIconType.WARM_JACKET,
    ClothingIconType.LIGHT_JACKET,
    ClothingIconType.LAYERS,
    ClothingIconType.TSHIRT -> Icons.Outlined.Checkroom
}

/**
 * Interactive 2-hour rain nowcast graph directly on the Weather Home screen.
 * Tap any 15-minute bar to inspect exact timing and precipitation intensity.
 */
@Composable
fun HomeTwoHourRainCard(
    snapshot: WeatherSnapshot,
    prefs: UserPreferences,
    onOpenRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val overview = remember(snapshot, prefs) {
        WeatherBriefingEngine.buildTwoHourRainOverview(snapshot, prefs)
    }
    if (overview.slots.isEmpty()) return

    var selectedIndex by remember(snapshot.locationId, snapshot.fetchedAtEpochMs) {
        mutableStateOf<Int?>(null)
    }

    val statusColor = when {
        !overview.hasRain -> StatusGreen
        overview.peakMm >= 2.5 -> AlertOrange
        overview.peakMm >= 0.8 -> AlertYellow
        else -> glass.accent
    }
    val chartScaleMax = maxOf(overview.peakMm, 1.5)

    GlassCard(
        modifier = modifier.testTag("home_two_hour_rain_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.WaterDrop,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (overview.isFallbackFromHourly) "Regenverwachting (komende uren)" else "Regengrafiek · komende 2 uur",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                Text(
                    text = overview.headline,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.18f))
                    .border(1.dp, statusColor.copy(alpha = 0.50f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = overview.statusBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = overview.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )

        Spacer(Modifier.height(12.dp))

        // Interactive bar chart with dashed intensity guide lines
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 6.dp, bottom = 22.dp)
            ) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val lineColor = glass.borderSubtle
                listOf(0.25f, 0.60f, 1.0f).forEach { frac ->
                    val y = size.height * (1f - frac)
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                overview.slots.forEachIndexed { idx, slot ->
                    val isSelected = selectedIndex == idx
                    val hasDrop = slot.precipitationMm >= 0.08
                    val heightFrac = if (hasDrop) {
                        (slot.precipitationMm / chartScaleMax).toFloat().coerceIn(0.18f, 1.0f)
                    } else {
                        0.09f
                    }
                    val barBrush = when {
                        !hasDrop -> Brush.verticalGradient(
                            listOf(glass.borderSubtle, glass.borderSubtle)
                        )
                        slot.precipitationMm >= 1.8 -> Brush.verticalGradient(
                            listOf(AlertOrange, AlertYellow)
                        )
                        else -> Brush.verticalGradient(
                            listOf(glass.accent, glass.accent.copy(alpha = 0.45f))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) glass.activeChipBackground.copy(alpha = 0.55f) else Color.Transparent)
                            .clickable(role = Role.Button) {
                                selectedIndex = if (isSelected) null else idx
                            }
                            .testTag("home_rain_bar_$idx")
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .fillMaxHeight(heightFrac)
                                    .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(barBrush)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                1.dp,
                                                glass.textPrimary.copy(alpha = 0.75f),
                                                RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val showLabel = idx == 0 || idx == overview.slots.lastIndex || idx % 2 == 0 || isSelected
                        Text(
                            text = if (showLabel) slot.timeLabel else "",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) glass.textPrimary else glass.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Interactive detail pill when a user taps a bar
        val activeSlot = selectedIndex?.let { overview.slots.getOrNull(it) }
        AnimatedVisibility(visible = activeSlot != null) {
            if (activeSlot != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.activeChipBackground.copy(alpha = 0.55f))
                        .border(1.dp, glass.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${activeSlot.timeLabel} · ${WeatherBriefingEngine.formatRainIntensityLabelNl(activeSlot.precipitationMm)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = WeatherFormatters.formatPrecipitation(activeSlot.precipitationMm, prefs.precipitationUnit),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.accent
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Tik op een balk voor kwartierdetail",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenRadar)
                    .testTag("home_rain_open_radar_button")
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Radar,
                    contentDescription = null,
                    tint = glass.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Open radar ›",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.accent
                )
            }
        }
    }
}

/**
 * Interactive 7-day forecast detail bottom sheet showing full day stats, daylight duration,
 * practical Dutch advice, and per-hour breakdown for the selected day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayForecastDetailSheet(
    day: DailyForecast,
    dayHours: List<HourlyForecast>,
    locationName: String,
    prefs: UserPreferences,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val conditionText = WeatherFormatters.wmoDescriptionNl(day.weatherCode)
    val dayAdvice = remember(day, prefs) { WeatherBriefingEngine.buildDayDetailAdvice(day, prefs) }
    val sunrise = day.sunriseIso.takeIf { it.isNotBlank() }?.let { WeatherFormatters.formatIsoHour(it) } ?: "—"
    val sunset = day.sunsetIso.takeIf { it.isNotBlank() }?.let { WeatherFormatters.formatIsoHour(it) } ?: "—"
    val daylight = remember(day.sunriseIso, day.sunsetIso) {
        WeatherBriefingEngine.formatDaylightDurationNl(day.sunriseIso, day.sunsetIso)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glass.surfaceElevated,
        contentColor = glass.textPrimary,
        modifier = Modifier.testTag("day_detail_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WeatherGlyph(
                    weatherCode = day.weatherCode,
                    isDay = true,
                    size = 54.dp,
                    contentDescriptionText = conditionText
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${day.dayName} · $locationName",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = "$conditionText · ${WeatherFormatters.formatTemperature(day.tempMinC, prefs.temperatureUnit)} / ${WeatherFormatters.formatTemperature(day.tempMaxC, prefs.temperatureUnit, includeUnit = true)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("day_detail_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Sluit dagdetails",
                        tint = glass.textSecondary
                    )
                }
            }

            // Practical Dutch day advice callout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.activeChipBackground.copy(alpha = 0.48f))
                    .border(1.dp, glass.borderSubtle, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = dayAdvice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textPrimary
                )
            }

            // 2x2 Key Metrics Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DayDetailMetricTile(
                        icon = Icons.Outlined.WaterDrop,
                        label = "Neerslag",
                        value = WeatherFormatters.formatPrecipitation(day.precipitationSumMm, prefs.precipitationUnit),
                        subtitle = "Max kans ${day.precipitationProbabilityMax}%",
                        modifier = Modifier.weight(1f)
                    )
                    DayDetailMetricTile(
                        icon = Icons.Outlined.Air,
                        label = "Wind (max)",
                        value = WeatherFormatters.formatWind(day.windSpeedMaxKmh, prefs.windUnit),
                        subtitle = "Dagmaximum",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DayDetailMetricTile(
                        icon = Icons.Outlined.WbSunny,
                        label = "UV-index (max)",
                        value = day.uvIndexMax.roundToInt().toString(),
                        subtitle = WeatherFormatters.uvLabelNl(day.uvIndexMax),
                        modifier = Modifier.weight(1f)
                    )
                    DayDetailMetricTile(
                        icon = Icons.Outlined.WbTwilight,
                        label = "Zon & daglicht",
                        value = "$sunrise – $sunset",
                        subtitle = "Daglicht: $daylight",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Per-hour breakdown for the clicked day
            if (dayHours.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Verloop per uur",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "${dayHours.size} uur",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier.testTag("day_detail_hourly_row")
                    ) {
                        items(dayHours, key = { it.timeIso }) { hour ->
                            Column(
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.surfaceTop)
                                    .border(1.dp, glass.borderSubtle, RoundedCornerShape(16.dp))
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = hour.hourLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textSecondary
                                )
                                Spacer(Modifier.height(6.dp))
                                WeatherGlyph(
                                    weatherCode = hour.weatherCode,
                                    isDay = hour.isDay,
                                    size = 26.dp
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = WeatherFormatters.formatTemperature(hour.temperatureC, prefs.temperatureUnit),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "${hour.precipitationProbability}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hour.precipitationProbability >= 40) glass.accent else glass.textSecondary
                                )
                                Text(
                                    text = WeatherFormatters.formatWind(hour.windSpeedKmh, prefs.windUnit),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DayDetailMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(glass.surfaceTop)
            .border(1.dp, glass.borderSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
