package nl.misterverhoef.lekkerweertje.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

private val chartBlue = Color(0xFF70D9FF)
private val chartOrange = Color(0xFFFFC46D)
private val chartGreen = Color(0xFF83E5A8)
private val chartPurple = Color(0xFFB69CFF)
private val chartMuted = Color(0xFFD0E7F7)

private data class ChartSeries(
    val model: ModelForecast,
    val color: Color,
    val values: List<Double?>
)

@Composable
fun ModelComparisonChart(models: List<ModelForecast>, fahrenheit: Boolean = false) {
    // Do not let disabled models' cached values silently remain part of the comparison.
    val usableModels = models.filter { it.selected && it.forecast?.daily?.time?.isNotEmpty() == true }
    val chartDates = mergeDailyChartDates(usableModels.map { it.forecast?.daily })
    val dayCount = chartDates.size
    if (dayCount == 0) {
        ChartSurface {
            Text("De 5-daagse vergelijking verschijnt zodra data van een geselecteerd model beschikbaar is.", color = chartMuted, fontSize = 13.sp)
        }
        return
    }

    var selectedMetric by remember { mutableStateOf(DailyChartMetric.MaximumTemperature) }
    var selectedDay by remember { mutableIntStateOf(0) }
    val modelIds = usableModels.map { it.id }
    var visibleIds by remember(modelIds) { mutableStateOf(modelIds.toSet()) }
    val safeSelectedDay = selectedDay.coerceIn(0, dayCount - 1)
    val series = usableModels.map { model ->
        val daily = model.forecast?.daily
        val color = when (model.id) {
            "knmi_harmonie_arome_netherlands" -> chartBlue
            "icon_eu" -> chartOrange
            "ecmwf_ifs025" -> chartGreen
            "ncep_gfs_global" -> chartPurple
            else -> chartMuted
        }
        ChartSeries(model, color, alignDailyChartValues(daily, selectedMetric, chartDates, fahrenheit))
    }
    val visibleSeries = series.filter { it.model.id in visibleIds }
    val values = visibleSeries.flatMap { it.values.filterNotNull().filter { value -> value.isFinite() } }
    val lower = if (selectedMetric == DailyChartMetric.Precipitation || selectedMetric == DailyChartMetric.PrecipitationProbability) 0 else floor((values.minOrNull() ?: 0.0) - 1.0).toInt()
    val upper = when (selectedMetric) {
        DailyChartMetric.PrecipitationProbability -> 100
        DailyChartMetric.Precipitation -> ceil((values.maxOrNull() ?: 0.0) * 1.15).toInt().coerceAtLeast(1)
        else -> ceil((values.maxOrNull() ?: 1.0) + 1.0).toInt()
    }
    val unit = dailyChartUnit(visibleSeries.firstOrNull()?.model?.forecast?.dailyUnits, selectedMetric, fahrenheit)
    val selectedDate = chartDates.getOrNull(safeSelectedDay)
    val dateLabel = selectedDate?.let { formatDate(it, "EEEE d MMMM") } ?: "Dag ${safeSelectedDay + 1}"
    val spread = calculateForecastSpread(visibleSeries.map { it.values.getOrNull(safeSelectedDay) })

    ChartSurface {
        Text("5-daagse vergelijking", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Text("Kalenderdagen worden op datum uitgelijnd tussen modellen. Vergelijk temperatuur, neerslagsom en maximale neerslagkans.", color = chartMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .06f)).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            MetricOption("Max", selectedMetric == DailyChartMetric.MaximumTemperature) { selectedMetric = DailyChartMetric.MaximumTemperature }
            MetricOption("Min", selectedMetric == DailyChartMetric.MinimumTemperature) { selectedMetric = DailyChartMetric.MinimumTemperature }
            MetricOption("Neerslag", selectedMetric == DailyChartMetric.Precipitation) { selectedMetric = DailyChartMetric.Precipitation }
            MetricOption("Kans", selectedMetric == DailyChartMetric.PrecipitationProbability) { selectedMetric = DailyChartMetric.PrecipitationProbability }
        }

        if (visibleSeries.isEmpty() || values.isEmpty()) {
            Text("Geen waarden voor deze selectie. Kies een ander model of meettype.", color = chartMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 24.dp))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.width(42.dp).height(184.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${upper}${unit}", color = chartMuted, fontSize = 9.sp)
                    Text("${(upper + lower) / 2}${if (selectedMetric == DailyChartMetric.PrecipitationProbability) "%" else ""}", color = chartMuted, fontSize = 9.sp)
                    Text("${lower}", color = chartMuted, fontSize = 9.sp)
                }
                Canvas(
                    modifier = Modifier.weight(1f).height(184.dp)
                        .pointerInput(dayCount) {
                            detectTapGestures { tap ->
                                val fraction = (tap.x / size.width).coerceIn(0f, 1f)
                                selectedDay = (fraction * (dayCount - 1)).roundToInt()
                            }
                        }
                        .semantics {
                            contentDescription = dailyChartAccessibilityDescription(dateLabel, selectedMetric, unit, visibleSeries.map { shortModelName(it.model.title) to it.values.getOrNull(safeSelectedDay) }) + " Tik op de grafiek of gebruik de dagknoppen eronder om de dag te kiezen."
                            customActions = listOf(
                                CustomAccessibilityAction("Vorige dag") {
                                    if (safeSelectedDay <= 0) false else { selectedDay = safeSelectedDay - 1; true }
                                },
                                CustomAccessibilityAction("Volgende dag") {
                                    if (safeSelectedDay >= dayCount - 1) false else { selectedDay = safeSelectedDay + 1; true }
                                }
                            )
                        }
                ) {
                    val left = 8.dp.toPx()
                    val right = size.width - 8.dp.toPx()
                    val top = 12.dp.toPx()
                    val bottom = size.height - 12.dp.toPx()
                    val usableHeight = bottom - top
                    val range = (upper - lower).coerceAtLeast(1)
                    fun x(index: Int): Float = if (dayCount <= 1) (left + right) / 2f else left + (right - left) * index / (dayCount - 1)
                    fun y(value: Double): Float = bottom - ((value - lower) / range).toFloat() * usableHeight

                    for (tick in 0..2) {
                        val tickY = top + usableHeight * tick / 2f
                        drawLine(Color.White.copy(alpha = .12f), androidx.compose.ui.geometry.Offset(left, tickY), androidx.compose.ui.geometry.Offset(right, tickY), strokeWidth = 1.dp.toPx())
                    }
                    val selectedX = x(safeSelectedDay)
                    drawLine(Color.White.copy(alpha = .28f), androidx.compose.ui.geometry.Offset(selectedX, top), androidx.compose.ui.geometry.Offset(selectedX, bottom), strokeWidth = 1.dp.toPx())

                    if (selectedMetric == DailyChartMetric.Precipitation || selectedMetric == DailyChartMetric.PrecipitationProbability) {
                        val cellWidth = (right - left) / dayCount.coerceAtLeast(1)
                        val maxGroupWidth = cellWidth * .72f
                        val barWidth = min(maxGroupWidth / visibleSeries.size.coerceAtLeast(1), 12.dp.toPx()).coerceAtLeast(1f)
                        val groupWidth = barWidth * visibleSeries.size
                        visibleSeries.forEachIndexed { modelIndex, line ->
                            line.values.forEachIndexed { dayIndex, value ->
                                if (dayIndex < dayCount && value != null && value.isFinite() && value >= 0.0) {
                                    val barX = x(dayIndex) - groupWidth / 2f + modelIndex * barWidth
                                    val barTop = y(value).coerceIn(top, bottom)
                                    drawRect(
                                        color = line.color,
                                        topLeft = androidx.compose.ui.geometry.Offset(barX, barTop),
                                        size = androidx.compose.ui.geometry.Size(barWidth * .82f, (bottom - barTop).coerceAtLeast(0f))
                                    )
                                }
                            }
                        }
                    } else {
                        visibleSeries.forEach { line ->
                            val points = line.values.mapIndexedNotNull { index, value ->
                                if (index < dayCount && value != null && value.isFinite()) androidx.compose.ui.geometry.Offset(x(index), y(value)) else null
                            }
                            if (points.size >= 2) {
                                val path = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    points.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(path, line.color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                            }
                            line.values.forEachIndexed { index, value ->
                                if (index < dayCount && value != null && value.isFinite()) {
                                    val point = androidx.compose.ui.geometry.Offset(x(index), y(value))
                                    val isSelected = index == safeSelectedDay
                                    drawCircle(Color(0xFF082844), radius = (if (isSelected) 7.dp else 5.dp).toPx(), center = point)
                                    drawCircle(line.color, radius = (if (isSelected) 5.dp else 3.5.dp).toPx(), center = point)
                                }
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                (0 until dayCount).forEach { day ->
                    val label = chartDates.getOrNull(day)?.let { formatDate(it, "EEE d") } ?: "Dag ${day + 1}"
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (day == safeSelectedDay) chartBlue.copy(alpha = .18f) else Color.Transparent)
                            .selectable(selected = day == safeSelectedDay, role = Role.RadioButton, onClick = { selectedDay = day })
                            .heightIn(min = 48.dp).padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (day == safeSelectedDay) chartBlue else chartMuted, fontSize = 10.sp, fontWeight = if (day == safeSelectedDay) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            series.forEach { line ->
                val active = line.model.id in visibleIds
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (active) line.color.copy(alpha = .12f) else Color.Transparent)
                        .toggleable(value = active, role = Role.Checkbox) {
                            visibleIds = if (active) visibleIds - line.model.id else visibleIds + line.model.id
                        }.heightIn(min = 48.dp).padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (active) line.color else line.color.copy(alpha = .3f)))
                    Spacer(Modifier.width(3.dp))
                    Text(shortModelName(line.model.title), color = if (active) Color.White else chartMuted, fontSize = 9.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(dateLabel.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("nl", "NL")) else it.toString() }, color = chartMuted, fontSize = 12.sp)
        spread?.let { summary ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .05f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Modelrange voor deze dag", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                val differenceUnit = if (selectedMetric == DailyChartMetric.PrecipitationProbability) " pp" else unit
                Text("${chartSummaryValue(summary.minimum, selectedMetric)}–${chartSummaryValue(summary.maximum, selectedMetric)}${unit} · verschil ${chartSummaryValue(summary.range, selectedMetric)}${differenceUnit}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Gemiddelde ${chartSummaryValue(summary.average, selectedMetric)}${unit} van ${summary.modelCount} ${if (summary.modelCount == 1) "model" else "modellen"}", color = chartMuted, fontSize = 11.sp)
                Text("De spreiding toont modelverschillen, geen betrouwbaarheidsscore.", color = chartMuted, fontSize = 10.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            visibleSeries.forEach { line ->
                val value = line.values.getOrNull(safeSelectedDay)?.let { chartSummaryValue(it, selectedMetric) + unit } ?: "—"
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .05f)).padding(9.dp)
                ) {
                    Text(shortModelName(line.model.title), color = line.color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            "Bron: Open-Meteo · neerslagsom is per dag; kans is de dagelijkse maximumkans. Modelverschil is geen zekerheid.",
            color = chartMuted.copy(alpha = .8f),
            fontSize = 10.sp
        )
    }
}

@Composable
private fun MetricOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) chartBlue.copy(alpha = .16f) else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) chartBlue else chartMuted, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun ChartSurface(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = .07f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

private fun chartMetricDescription(metric: DailyChartMetric): String = when (metric) {
    DailyChartMetric.MaximumTemperature -> "Dagmaximumtemperatuur"
    DailyChartMetric.MinimumTemperature -> "Dagminimumtemperatuur"
    DailyChartMetric.Precipitation -> "Dagelijkse neerslagsom"
    DailyChartMetric.PrecipitationProbability -> "Dagelijkse maximale neerslagkans"
}

private fun shortModelName(name: String): String = when {
    name.contains("HARMONIE") -> "KNMI"
    name.contains("ICON-EU") -> "ICON"
    name.contains("ECMWF") -> "ECMWF"
    name.contains("GFS") -> "GFS"
    else -> name.substringBefore(" ")
}

private fun chartSummaryValue(value: Double, metric: DailyChartMetric): String =
    if (metric == DailyChartMetric.Precipitation) String.format(Locale.getDefault(), "%.1f", value)
    else value.roundToInt().toString()

private fun formatDate(date: String, pattern: String): String = runCatching {
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern(pattern, Locale("nl", "NL")))
}.getOrDefault(date)
