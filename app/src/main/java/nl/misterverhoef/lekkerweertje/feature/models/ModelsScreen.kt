package nl.misterverhoef.lekkerweertje.feature.models

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.ModelComparisonSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.ModelForecastSeries
import nl.misterverhoef.lekkerweertje.core.domain.ModelHourlyPoint
import nl.misterverhoef.lekkerweertje.core.domain.ModelParameter
import nl.misterverhoef.lekkerweertje.core.domain.ModelSpreadCalculator
import nl.misterverhoef.lekkerweertje.core.domain.SpreadAgreement
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WeatherModelId
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassErrorCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassShimmerCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassStatusBanner
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRed
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.ModelColorEcmwf
import nl.misterverhoef.lekkerweertje.core.ui.theme.ModelColorGfs
import nl.misterverhoef.lekkerweertje.core.ui.theme.ModelColorIcon
import nl.misterverhoef.lekkerweertje.core.ui.theme.ModelColorKnmi
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ModelsScreen(
    uiState: ModelsUiState,
    preferences: UserPreferences,
    onSelectDayOffset: (Int) -> Unit,
    onSelectHour: (Int) -> Unit,
    onSelectParameter: (ModelParameter) -> Unit,
    onToggleModel: (WeatherModelId) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val snapshot = uiState.snapshot

    val targetDate = remember(uiState.selectedDayOffset) {
        LocalDate.now().plusDays(uiState.selectedDayOffset.toLong())
    }
    val targetDatePrefix = remember(targetDate) { targetDate.toString() }
    val targetHourPrefix = remember(targetDatePrefix, uiState.selectedHour) {
        "${targetDatePrefix}T${uiState.selectedHour.toString().padStart(2, '0')}:00"
    }
    val dayDisplayLabel = remember(uiState.selectedDayOffset, targetDate) {
        when (uiState.selectedDayOffset) {
            0 -> "Vandaag"
            1 -> "Morgen"
            else -> targetDate.format(DateTimeFormatter.ofPattern("EEEE d MMM", Locale("nl", "NL")))
                .replaceFirstChar { it.titlecase(Locale("nl", "NL")) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("models_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Weermodellen",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Vergelijking voor ${uiState.activeLocation.displayTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("models_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Modelruns vernieuwen",
                        tint = glass.accent
                    )
                }
            }
        }

        if (uiState.isOffline && snapshot != null) {
            item(key = "offline") {
                GlassStatusBanner(
                    message = "Offline · opgeslagen modelruns (${WeatherFormatters.formatRelativeAgeNl(snapshot.fetchedAtEpochMs)})",
                    actionLabel = "Ververs",
                    onAction = onRefresh
                )
            }
        }

        // Parameter filter chips
        item(key = "param_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModelParameter.entries.forEach { param ->
                    val selected = param == uiState.selectedParameter
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(CircleShape)
                            .background(if (selected) glass.activeChipBackground else glass.surfaceBottom)
                            .border(
                                1.dp,
                                if (selected) glass.accent else glass.border,
                                CircleShape
                            )
                            .clickable { onSelectParameter(param) }
                            .testTag("model_param_${param.name}")
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = param.labelNl,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) glass.textPrimary else glass.textSecondary
                        )
                    }
                }
            }
        }

        // Day & Time selector card
        item(key = "time_selector") {
            GlassCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onSelectDayOffset(uiState.selectedDayOffset - 1) },
                        enabled = uiState.selectedDayOffset > 0,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("models_prev_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Vorige dag",
                            tint = if (uiState.selectedDayOffset > 0) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                    Text(
                        text = "$dayDisplayLabel · ${uiState.selectedHour.toString().padStart(2, '0')}:00",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onSelectDayOffset(uiState.selectedDayOffset + 1) },
                        enabled = uiState.selectedDayOffset < 5,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("models_next_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Volgende dag",
                            tint = if (uiState.selectedDayOffset < 5) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(6, 9, 12, 15, 18, 21).forEach { hour ->
                        val active = uiState.selectedHour == hour
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) glass.activeChipBackground else glass.surfaceBottom)
                                .border(1.dp, if (active) glass.accent else glass.borderSubtle, RoundedCornerShape(12.dp))
                                .clickable { onSelectHour(hour) }
                                .testTag("model_hour_$hour"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${hour.toString().padStart(2, '0')}u",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) glass.textPrimary else glass.textSecondary
                            )
                        }
                    }
                }
            }
        }

        if (snapshot == null) {
            if (uiState.errorMessage != null && !uiState.isLoading) {
                item(key = "error") {
                    GlassErrorCard(
                        title = "Modeldata niet beschikbaar",
                        message = uiState.errorMessage,
                        onRetry = onRefresh
                    )
                }
            } else {
                item(key = "shimmer_1") { GlassShimmerCard(height = 220.dp) }
                item(key = "shimmer_2") { GlassShimmerCard(height = 190.dp) }
                item(key = "shimmer_3") { GlassShimmerCard(height = 120.dp) }
            }
            return@LazyColumn
        }

        // Interactive 24h multi-model spread chart
        item(key = "spread_chart") {
            MultiModelChartCard(
                snapshot = snapshot,
                dayDatePrefix = targetDatePrefix,
                selectedHour = uiState.selectedHour,
                parameter = uiState.selectedParameter,
                enabledModels = uiState.enabledModels,
                preferences = preferences,
                onToggleModel = onToggleModel
            )
        }

        // Tabular comparison for selected day + hour
        item(key = "comparison_table") {
            ModelComparisonTableCard(
                snapshot = snapshot,
                targetHourIso = targetHourPrefix,
                enabledModels = uiState.enabledModels,
                preferences = preferences
            )
        }

        // Honest Spread & Consensus card
        item(key = "spread_summary") {
            ModelSpreadSummaryCard(
                snapshot = snapshot,
                targetHourIso = targetHourPrefix,
                parameter = uiState.selectedParameter,
                enabledModels = uiState.enabledModels,
                preferences = preferences
            )
        }

        // Model metadata & source transparency
        item(key = "source_footer") {
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = glass.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Over deze modelvergelijking",
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Alle waarden komen rechtstreeks uit Open-Meteo modelruns. Consensus is een ongewogen gemiddelde en geen zekerheidspercentage. KNMI HARMONIE-AROME heeft hoge resolutie (~2 km in NL) voor de korte termijn (~48 uur); op langere termijn vullen ECMWF, ICON en GFS het beeld aan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(8.dp))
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
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MultiModelChartCard(
    snapshot: ModelComparisonSnapshot,
    dayDatePrefix: String,
    selectedHour: Int,
    parameter: ModelParameter,
    enabledModels: Set<WeatherModelId>,
    preferences: UserPreferences,
    onToggleModel: (WeatherModelId) -> Unit
) {
    val glass = LocalGlassPalette.current

    // Map each enabled model to 24 hourly values (0..23) for the selected day
    val daySeries: List<Pair<ModelForecastSeries, List<Double?>>> = remember(
        snapshot, dayDatePrefix, parameter, enabledModels, preferences
    ) {
        snapshot.series.filter { it.modelId in enabledModels }.map { series ->
            val byHour = series.points
                .filter { it.timeIso.startsWith(dayDatePrefix) }
                .associateBy { it.timeIso.substringAfter("T").take(2).toIntOrNull() }
            val values = (0..23).map { hour ->
                val raw = byHour[hour]?.let { ModelSpreadCalculator.extractValue(it, parameter) }
                raw?.let { convertForDisplay(it, parameter, preferences) }
            }
            series to values
        }
    }

    val allValidValues = daySeries.flatMap { it.second.filterNotNull() }
    val rawMin = allValidValues.minOrNull() ?: 0.0
    val rawMax = allValidValues.maxOrNull() ?: 10.0
    val yMin = if (parameter == ModelParameter.PRECIPITATION || parameter == ModelParameter.CLOUD_COVER) {
        0.0
    } else {
        (rawMin - 1.5)
    }
    val yMax = when (parameter) {
        ModelParameter.CLOUD_COVER -> 100.0
        ModelParameter.PRECIPITATION -> (rawMax * 1.2).coerceAtLeast(1.0)
        else -> (rawMax + 1.5).coerceAtLeast(yMin + 2.0)
    }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "24-uurs modelverloop · ${parameter.labelNl}",
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
            )
            Text(
                text = parameterUnitLabel(parameter, preferences),
                style = MaterialTheme.typography.labelMedium,
                color = glass.accent
            )
        }
        Spacer(Modifier.height(10.dp))

        // Interactive model legend toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            snapshot.series.forEach { series ->
                val active = series.modelId in enabledModels
                val color = modelColor(series.modelId)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) color.copy(alpha = 0.20f) else glass.surfaceBottom)
                        .border(1.dp, if (active) color else glass.borderSubtle, CircleShape)
                        .clickable { onToggleModel(series.modelId) }
                        .testTag("toggle_model_${series.modelId.name}")
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (active) color else glass.textSecondary.copy(alpha = 0.4f))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = series.modelId.shortName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) glass.textPrimary else glass.textSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (allValidValues.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Geen modelpunten beschikbaar voor deze dag.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                // Y-axis min/mid/max labels
                Column(
                    modifier = Modifier
                        .width(38.dp)
                        .height(160.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatAxisValue(yMax, parameter),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = formatAxisValue((yMax + yMin) / 2.0, parameter),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = formatAxisValue(yMin, parameter),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val spanY = (yMax - yMin).coerceAtLeast(0.1)

                        fun xForHour(hour: Int): Float = (hour / 23f) * w
                        fun yForVal(value: Double): Float {
                            val norm = ((value - yMin) / spanY).toFloat().coerceIn(0f, 1f)
                            return h - (norm * h)
                        }

                        // Horizontal guide lines
                        val gridColor = glass.borderSubtle
                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, h * frac),
                                end = Offset(w, h * frac),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Shaded min-max spread envelope across enabled models
                        val minPoints = mutableListOf<Offset>()
                        val maxPoints = mutableListOf<Offset>()
                        for (hr in 0..23) {
                            val vals = daySeries.mapNotNull { it.second[hr] }
                            if (vals.size >= 2) {
                                minPoints += Offset(xForHour(hr), yForVal(vals.min()))
                                maxPoints += Offset(xForHour(hr), yForVal(vals.max()))
                            }
                        }
                        if (minPoints.size >= 2) {
                            val envelopePath = Path().apply {
                                moveTo(maxPoints.first().x, maxPoints.first().y)
                                maxPoints.drop(1).forEach { lineTo(it.x, it.y) }
                                minPoints.reversed().forEach { lineTo(it.x, it.y) }
                                close()
                            }
                            drawPath(
                                path = envelopePath,
                                color = glass.accent.copy(alpha = 0.16f)
                            )
                        }

                        // Selected hour vertical marker
                        val selX = xForHour(selectedHour)
                        drawLine(
                            color = glass.accent.copy(alpha = 0.65f),
                            start = Offset(selX, 0f),
                            end = Offset(selX, h),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )

                        // Individual model lines
                        daySeries.forEach { (series, values) ->
                            val lineColor = modelColor(series.modelId)
                            val path = Path()
                            var started = false
                            values.forEachIndexed { hr, value ->
                                if (value != null) {
                                    val pt = Offset(xForHour(hr), yForVal(value))
                                    if (!started) {
                                        path.moveTo(pt.x, pt.y)
                                        started = true
                                    } else {
                                        path.lineTo(pt.x, pt.y)
                                    }
                                } else {
                                    started = false
                                }
                            }
                            drawPath(
                                path = path,
                                color = lineColor,
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            // Highlight dot at selected hour
                            values.getOrNull(selectedHour)?.let { selVal ->
                                drawCircle(
                                    color = lineColor,
                                    radius = 4.5.dp.toPx(),
                                    center = Offset(selX, yForVal(selVal))
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("00:00", "06:00", "12:00", "18:00", "23:00").forEach { tick ->
                            Text(tick, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelComparisonTableCard(
    snapshot: ModelComparisonSnapshot,
    targetHourIso: String,
    enabledModels: Set<WeatherModelId>,
    preferences: UserPreferences
) {
    val glass = LocalGlassPalette.current

    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MODEL", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, modifier = Modifier.weight(1.25f))
            Text("TEMP", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, modifier = Modifier.weight(0.75f))
            Text("REGEN", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, modifier = Modifier.weight(0.95f))
            Text("WIND", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, modifier = Modifier.weight(1.0f))
        }
        HorizontalDivider(color = glass.border)

        snapshot.series.filter { it.modelId in enabledModels }.forEachIndexed { idx, series ->
            val point: ModelHourlyPoint? = series.points.firstOrNull { it.timeIso == targetHourIso }
            val hasData = series.isAvailableForLocation && point != null &&
                (point.temperatureC != null || point.precipitationMm != null || point.windSpeedKmh != null)

            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1.25f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(modelColor(series.modelId))
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = series.modelId.shortName,
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Text(
                                text = series.modelId.provider,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                    if (hasData && point != null) {
                        Text(
                            text = point.temperatureC?.let {
                                WeatherFormatters.formatTemperature(it, preferences.temperatureUnit)
                            } ?: "—",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(0.75f)
                        )
                        Text(
                            text = point.precipitationMm?.let {
                                WeatherFormatters.formatPrecipitation(it, preferences.precipitationUnit)
                            } ?: "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(0.95f)
                        )
                        Text(
                            text = point.windSpeedKmh?.let {
                                WeatherFormatters.formatWind(it, preferences.windUnit)
                            } ?: "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1.0f)
                        )
                    } else {
                        Text(
                            text = if (!series.isAvailableForLocation) {
                                series.availabilityNote ?: "Buiten modeldomein"
                            } else {
                                "Buiten modelhorizon voor dit tijdstip"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            modifier = Modifier.weight(2.7f)
                        )
                    }
                }
            }
            if (idx < enabledModels.size - 1) {
                HorizontalDivider(color = glass.borderSubtle)
            }
        }
    }
}

@Composable
private fun ModelSpreadSummaryCard(
    snapshot: ModelComparisonSnapshot,
    targetHourIso: String,
    parameter: ModelParameter,
    enabledModels: Set<WeatherModelId>,
    preferences: UserPreferences
) {
    val glass = LocalGlassPalette.current
    val valuesAtHour = remember(snapshot, targetHourIso, parameter, enabledModels) {
        snapshot.series
            .filter { it.modelId in enabledModels && it.isAvailableForLocation }
            .mapNotNull { series ->
                series.points.firstOrNull { it.timeIso == targetHourIso }
                    ?.let { ModelSpreadCalculator.extractValue(it, parameter) }
            }
    }
    val summary = remember(valuesAtHour, parameter) {
        ModelSpreadCalculator.summarize(parameter, valuesAtHour)
    }

    val badgeColor = when (summary.agreement) {
        SpreadAgreement.HIGH -> StatusGreen
        SpreadAgreement.MODERATE -> AlertYellow
        SpreadAgreement.LOW -> AlertOrange
        SpreadAgreement.INSUFFICIENT -> glass.textSecondary
    }

    GlassCard(borderColor = badgeColor.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Layers,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Modelspreiding (${summary.modelCount} modellen)",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = summary.agreement.labelNl,
                    style = MaterialTheme.typography.labelLarge,
                    color = badgeColor
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (summary.mean != null && summary.min != null && summary.max != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SpreadMetric("Ongewogen gem.", formatParamValue(summary.mean, parameter, preferences))
                SpreadMetric("Bandbreedte", "${formatParamValue(summary.min, parameter, preferences)} – ${formatParamValue(summary.max, parameter, preferences)}")
            }
            Spacer(Modifier.height(8.dp))
        }

        Text(
            text = summary.agreement.explanationNl,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )
    }
}

@Composable
private fun SpreadMetric(label: String, value: String) {
    val glass = LocalGlassPalette.current
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = glass.textPrimary)
    }
}

private fun modelColor(id: WeatherModelId): Color = when (id) {
    WeatherModelId.ECMWF -> ModelColorEcmwf
    WeatherModelId.ICON -> ModelColorIcon
    WeatherModelId.KNMI -> ModelColorKnmi
    WeatherModelId.GFS -> ModelColorGfs
}

private fun convertForDisplay(value: Double, parameter: ModelParameter, prefs: UserPreferences): Double = when (parameter) {
    ModelParameter.TEMPERATURE -> WeatherFormatters.convertTemperature(value, prefs.temperatureUnit)
    ModelParameter.PRECIPITATION -> WeatherFormatters.convertPrecipitationValue(value, prefs.precipitationUnit)
    ModelParameter.WIND -> WeatherFormatters.convertWindValue(value, prefs.windUnit)
    ModelParameter.CLOUD_COVER -> value
}

private fun parameterUnitLabel(parameter: ModelParameter, prefs: UserPreferences): String = when (parameter) {
    ModelParameter.TEMPERATURE -> prefs.temperatureUnit.symbol
    ModelParameter.PRECIPITATION -> prefs.precipitationUnit.symbol
    ModelParameter.WIND -> prefs.windUnit.symbol
    ModelParameter.CLOUD_COVER -> "%"
}

private fun formatAxisValue(value: Double, parameter: ModelParameter): String = when (parameter) {
    ModelParameter.PRECIPITATION -> String.format(Locale("nl", "NL"), "%.1f", value)
    else -> value.roundToInt().toString()
}

private fun formatParamValue(rawMetric: Double, parameter: ModelParameter, prefs: UserPreferences): String = when (parameter) {
    ModelParameter.TEMPERATURE -> WeatherFormatters.formatTemperature(rawMetric, prefs.temperatureUnit, includeUnit = true)
    ModelParameter.PRECIPITATION -> WeatherFormatters.formatPrecipitation(rawMetric, prefs.precipitationUnit)
    ModelParameter.WIND -> WeatherFormatters.formatWind(rawMetric, prefs.windUnit)
    ModelParameter.CLOUD_COVER -> "${rawMetric.roundToInt()}%"
}
