package nl.misterverhoef.lekkerweertje.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private data class PrecipitationProbabilitySeries(val model: ModelForecast, val color: Color, val values: List<Double?>)

@Composable
fun HourlyPrecipitationComparisonChart(models: List<ModelForecast>) {
    val available = models.filter { it.selected && it.forecast?.hourly?.time?.isNotEmpty() == true }
    val forecastTimezone = available.firstNotNullOfOrNull { it.forecast?.timezone }
    val times = mergeNextHourlyChartTimes(available.map { it.forecast?.hourly }, forecastLocalNow(forecastTimezone))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Uurlijkse neerslagkans · komende 24 uur", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text("Kans op meer dan 0,1 mm in het voorafgaande uur; ontbrekende waarden blijven leeg.", color = hourlyPrecipMuted, fontSize = 12.sp)
        val series = available.map { model ->
            PrecipitationProbabilitySeries(model, hourlyPrecipColor(model.id), alignHourlyPrecipitationProbability(model.forecast?.hourly, times))
        }.filter { item -> item.values.any { value -> value != null && value.isFinite() } }
        if (times.isEmpty() || series.isEmpty()) {
            Text("Neerslagkans verschijnt zodra een geselecteerd model deze gegevens levert.", color = hourlyPrecipMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 16.dp))
        } else {
            var selectedHour by remember(times) { mutableIntStateOf(0) }
            val selectedIndex = selectedHour.coerceIn(0, times.lastIndex)
            val selectedTime = runCatching { LocalDateTime.parse(times[selectedIndex]).format(DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("--:--")
            val selectedValues = series.mapNotNull { item -> item.values.getOrNull(selectedIndex)?.takeIf { it.isFinite() } }
            val selectedMin = selectedValues.minOrNull()
            val selectedMax = selectedValues.maxOrNull()
            val selectedAverage = selectedValues.takeIf { it.isNotEmpty() }?.average()

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                series.forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("●", color = item.color, fontSize = 12.sp)
                        Text(precipModelLabel(item.model.title), color = hourlyPrecipMuted, fontSize = 10.sp)
                    }
                }
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.width(34.dp).height(180.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    listOf(100, 75, 50, 25, 0).forEach { Text("$it%", color = hourlyPrecipMuted, fontSize = 9.sp) }
                }
                Canvas(
                    Modifier.weight(1f).height(180.dp)
                        .pointerInput(times) {
                            detectTapGestures { tap ->
                                val plotLeft = 4.dp.toPx()
                                val plotRight = size.width - 4.dp.toPx()
                                val fraction = ((tap.x - plotLeft) / (plotRight - plotLeft)).coerceIn(0f, 1f)
                                selectedHour = (fraction * times.lastIndex).roundToInt()
                            }
                        }
                        .semantics {
                            contentDescription = hourlyPrecipitationAccessibilityDescription(selectedTime, series.map { item -> precipModelLabel(item.model.title) to item.values.getOrNull(selectedIndex) })
                            customActions = listOf(
                                CustomAccessibilityAction("Vorig uur") {
                                    if (selectedHour <= 0) false else { selectedHour -= 1; true }
                                },
                                CustomAccessibilityAction("Volgend uur") {
                                    if (selectedHour >= times.lastIndex) false else { selectedHour += 1; true }
                                }
                            )
                        }
                ) {
                    val left = 4.dp.toPx()
                    val right = size.width - 4.dp.toPx()
                    val top = 8.dp.toPx()
                    val bottom = size.height - 8.dp.toPx()
                    val chartW = right - left
                    val chartH = bottom - top
                    (0..4).forEach { tick ->
                        val y = top + chartH * tick / 4f
                        drawLine(Color.White.copy(alpha = .12f), androidx.compose.ui.geometry.Offset(left, y), androidx.compose.ui.geometry.Offset(right, y), 1.dp.toPx())
                    }
                    val selectedX = left + chartW * selectedIndex / (times.size - 1).coerceAtLeast(1)
                    drawLine(Color.White.copy(alpha = .38f), androidx.compose.ui.geometry.Offset(selectedX, top), androidx.compose.ui.geometry.Offset(selectedX, bottom), 1.dp.toPx())
                    series.forEach { item ->
                        val path = Path()
                        var started = false
                        item.values.forEachIndexed { index, value ->
                            if (value != null && value.isFinite()) {
                                val x = left + chartW * index / (times.size - 1).coerceAtLeast(1)
                                val y = bottom - chartH * value.coerceIn(0.0, 100.0).toFloat() / 100f
                                if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                            } else started = false
                        }
                        drawPath(path, item.color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                        item.values.getOrNull(selectedIndex)?.takeIf { it.isFinite() }?.let { value ->
                            val pointY = bottom - chartH * value.coerceIn(0.0, 100.0).toFloat() / 100f
                            drawCircle(Color(0xFF082844), 6.dp.toPx(), androidx.compose.ui.geometry.Offset(selectedX, pointY))
                            drawCircle(item.color, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(selectedX, pointY))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                hourlyChartLabelIndices(times.size).forEach { index ->
                    Text(runCatching { LocalDateTime.parse(times[index]).format(DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("--:--"), color = hourlyPrecipMuted, fontSize = 10.sp)
                }
            }
            Text("Geselecteerd uur: $selectedTime", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            series.forEach { item ->
                val value = item.values.getOrNull(selectedIndex)?.takeIf { it.isFinite() }
                    ?.let { "%.0f".format(java.util.Locale.getDefault(), it) + "%" } ?: "—"
                Text("${precipModelLabel(item.model.title)}: $value", color = item.color, fontSize = 11.sp)
            }
            if (selectedMin != null && selectedMax != null && selectedAverage != null) {
                Text(
                    "Modelspreiding om $selectedTime: ${"%.0f".format(java.util.Locale.getDefault(), selectedMin)}–${"%.0f".format(java.util.Locale.getDefault(), selectedMax)}% · gemiddeld ${"%.0f".format(java.util.Locale.getDefault(), selectedAverage)}% · ${selectedValues.size} modellen",
                    color = hourlyPrecipMuted, fontSize = 11.sp
                )
                Text("Dit is verschil tussen modellen, geen betrouwbaarheidsmarge.", color = hourlyPrecipMuted, fontSize = 10.sp)
            }
        }
        Text("Bron: Open-Meteo · ensemble-afgeleide kans, niet de zekerheid van één deterministisch model.", color = hourlyPrecipMuted.copy(alpha = .8f), fontSize = 10.sp)
    }
}

private val hourlyPrecipMuted = Color(0xFFD0E7F7)
private fun hourlyPrecipColor(id: String): Color = when (id) {
    "knmi_harmonie_arome_netherlands" -> Color(0xFF70D9FF)
    "icon_eu" -> Color(0xFFFFC46D)
    "ecmwf_ifs025" -> Color(0xFF83E5A8)
    "ncep_gfs_global" -> Color(0xFFB69CFF)
    else -> hourlyPrecipMuted
}
private fun precipModelLabel(title: String): String = when {
    title.startsWith("KNMI") -> "KNMI"
    title.contains("ICON") -> "ICON"
    title.contains("ECMWF") -> "ECMWF"
    title.contains("GFS") -> "GFS"
    else -> title.substringBefore(" ")
}
