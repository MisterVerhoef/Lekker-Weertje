package nl.misterverhoef.lekkerweertje.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private data class HourlySeries(val model: ModelForecast, val color: Color, val values: List<Double?>)

@Composable
fun HourlyModelComparisonChart(models: List<ModelForecast>, fahrenheit: Boolean) {
    val available = models.filter { it.selected && it.forecast?.hourly?.time?.isNotEmpty() == true }
    val forecastTimezone = available.firstNotNullOfOrNull { it.forecast?.timezone }
    val times = mergeNextHourlyChartTimes(available.map { it.forecast?.hourly }, forecastLocalNow(forecastTimezone))
    if (times.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("24-uurs temperatuurvergelijking", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("Uurlijkse data verschijnt zodra een geselecteerd model beschikbaar is.", color = hourlyMuted, fontSize = 12.sp)
        }
        return
    }
    val series = available.map { model ->
        HourlySeries(model, hourlyColor(model.id), alignHourlyTemperatureValues(model.forecast?.hourly, times, fahrenheit))
    }.filter { it.values.any { value -> value != null && value.isFinite() } }
    val valid = series.flatMap { it.values.filterNotNull().filter(Double::isFinite) }
    if (valid.isEmpty()) return
    val min = kotlin.math.floor((valid.minOrNull() ?: 0.0) - 1).toInt()
    val max = kotlin.math.ceil((valid.maxOrNull() ?: 1.0) + 1).toInt().coerceAtLeast(min + 2)
    val unit = if (fahrenheit) "°F" else "°C"
    var selectedHour by remember(times) { mutableIntStateOf(0) }
    val selectedIndex = selectedHour.coerceIn(0, times.lastIndex)
    val spread = calculateHourlyModelSpread(series.map { it.values }, selectedIndex)
    val selectedTime = runCatching { LocalDateTime.parse(times[selectedIndex]).format(DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("--:--")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Uurlijkse temperatuur · komende 24 uur", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text("Per uur uitgelijnd op lokale tijd; ontbrekende waarden blijven leeg.", color = hourlyMuted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            series.forEach { item ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("●", color = item.color, fontSize = 12.sp)
                    Text(item.model.title.substringBefore(" "), color = hourlyMuted, fontSize = 10.sp)
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(180.dp).pointerInput(times) { detectTapGestures { tap ->
                val plotLeft = 8.dp.toPx()
                val plotRight = size.width - 8.dp.toPx()
                val fraction = ((tap.x - plotLeft) / (plotRight - plotLeft)).coerceIn(0f, 1f)
                selectedHour = hourlyChartIndexFromFraction(fraction, times.size)
            } }.semantics {
            contentDescription = hourlyTemperatureAccessibilityDescription(selectedTime, unit, series.map { item -> item.model.title.substringBefore(" ") to item.values.getOrNull(selectedIndex) })
            customActions = listOf(
                CustomAccessibilityAction("Vorig uur") {
                    if (selectedHour <= 0) false else { selectedHour -= 1; true }
                },
                CustomAccessibilityAction("Volgend uur") {
                    if (selectedHour >= times.lastIndex) false else { selectedHour += 1; true }
                }
            )
        }) {
            val left = 8.dp.toPx()
            val right = 8.dp.toPx()
            val top = 8.dp.toPx()
            val bottom = 22.dp.toPx()
            val chartW = size.width - left - right
            val chartH = size.height - top - bottom
            val range = (max - min).toFloat().coerceAtLeast(1f)
            repeat(4) { i ->
                val y = top + chartH * i / 3f
                drawLine(Color.White.copy(alpha = .12f), androidx.compose.ui.geometry.Offset(left, y), androidx.compose.ui.geometry.Offset(size.width-right, y), 1.dp.toPx())
            }
            val selectedX = left + chartW * selectedIndex / (times.size - 1).coerceAtLeast(1)
            drawLine(Color.White.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(selectedX, top), androidx.compose.ui.geometry.Offset(selectedX, top + chartH), 1.dp.toPx())
            series.forEach { item ->
                val path = Path()
                var started = false
                item.values.forEachIndexed { index, value ->
                    if (value != null && value.isFinite()) {
                        val x = left + chartW * index / (times.size - 1).coerceAtLeast(1)
                        val y = top + chartH * (max - value).toFloat() / range
                        if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                    } else started = false
                }
                drawPath(path, item.color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                item.values.getOrNull(selectedIndex)?.takeIf { it.isFinite() }?.let { value ->
                    val pointY = top + chartH * (max - value).toFloat() / range
                    drawCircle(Color(0xFF082844), 6.dp.toPx(), androidx.compose.ui.geometry.Offset(selectedX, pointY))
                    drawCircle(item.color, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(selectedX, pointY))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            hourlyChartLabelIndices(times.size).forEach { index ->
                val label = runCatching { LocalDateTime.parse(times[index]).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("--:--")
                Text(label, color = hourlyMuted, fontSize = 10.sp)
            }
        }
        Text("Schaal: ${min}${unit} – ${max}${unit}", color = hourlyMuted, fontSize = 10.sp)
        Text("Geselecteerd uur: $selectedTime", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        series.forEach { item ->
            val value = item.values.getOrNull(selectedIndex)?.takeIf { it.isFinite() }?.let { "%.1f".format(java.util.Locale.getDefault(), it) + unit } ?: "—"
            Text("${item.model.title.substringBefore(" ")}: $value", color = item.color, fontSize = 11.sp)
        }
        spread?.let {
            Text("Modelspreiding om $selectedTime: ${"%.1f".format(java.util.Locale.getDefault(), it.minimum)}–${"%.1f".format(java.util.Locale.getDefault(), it.maximum)}$unit · gemiddeld ${"%.1f".format(java.util.Locale.getDefault(), it.average)}$unit · ${it.modelCount} modellen", color = hourlyMuted, fontSize = 11.sp)
            Text("Dit is verschil tussen modellen, geen betrouwbaarheidsmarge.", color = hourlyMuted, fontSize = 10.sp)
        }
    }
}

private val hourlyMuted = Color(0xFFD0E7F7)
private fun hourlyColor(id: String): Color = when (id) {
    "knmi_harmonie_arome_netherlands" -> Color(0xFF70D9FF)
    "icon_eu" -> Color(0xFFFFC46D)
    "ecmwf_ifs025" -> Color(0xFF83E5A8)
    "ncep_gfs_global" -> Color(0xFFB69CFF)
    else -> hourlyMuted
}
