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
import nl.misterverhoef.lekkerweertje.WindUnit
import nl.misterverhoef.lekkerweertje.formatModelWind
import nl.misterverhoef.lekkerweertje.windDir
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

private data class WindSeries(val model: ModelForecast, val color: Color, val speeds: List<Double?>, val directions: List<Int?>)

@Composable
internal fun HourlyWindComparisonChart(models: List<ModelForecast>, windUnit: WindUnit) {
    val selectedModels = models.filter { it.selected && it.forecast?.hourly?.time?.isNotEmpty() == true }
    val forecastTimezone = selectedModels.firstNotNullOfOrNull { it.forecast?.timezone }
    val times = mergeNextHourlyChartTimes(selectedModels.map { it.forecast?.hourly }, forecastLocalNow(forecastTimezone))
    if (times.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("24-uurs windvergelijking", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("Uurlijkse winddata verschijnt zodra een geselecteerd model beschikbaar is.", color = windChartMuted, fontSize = 12.sp)
        }
        return
    }
    val series = selectedModels.map { model ->
        val hourly = model.forecast?.hourly
        WindSeries(
            model,
            windChartColor(model.id),
            alignHourlyWindSpeed(hourly, times),
            alignHourlyWindDirection(hourly, times)
        )
    }.filter { item -> item.speeds.any { it != null && it.isFinite() } }
    if (series.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("24-uurs windvergelijking", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("Geen geldige windsnelheden beschikbaar voor deze modellen.", color = windChartMuted, fontSize = 12.sp)
        }
        return
    }
    val converted = series.flatMap { it.speeds.filterNotNull().filter(Double::isFinite) }.map { convertWindSpeed(it, windUnit) }
    val minimum = floor((converted.minOrNull() ?: 0.0)).toInt().coerceAtLeast(0)
    val maximum = ceil((converted.maxOrNull() ?: 1.0) + 1.0).toInt().coerceAtLeast(minimum + 1)
    val unit = when (windUnit) { WindUnit.Beaufort -> "Bft"; WindUnit.Kmh -> "km/u"; WindUnit.Ms -> "m/s"; WindUnit.Mph -> "mph" }
    var selectedHour by remember(times) { mutableIntStateOf(0) }
    val selectedIndex = selectedHour.coerceIn(0, times.lastIndex)
    val timeLabel = runCatching { LocalDateTime.parse(times[selectedIndex]).format(DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("--:--")
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("Uurlijkse wind · komende 24 uur", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text("Snelheid en windrichting per model, uitgelijnd op lokale tijd.", color = windChartMuted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            series.forEach { item ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("●", color = item.color, fontSize = 12.sp)
                    Text(item.model.title.substringBefore(" "), color = windChartMuted, fontSize = 10.sp)
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(176.dp).pointerInput(times) {
            detectTapGestures { tap ->
                val left = 8.dp.toPx()
                val right = size.width - 8.dp.toPx()
                val fraction = ((tap.x - left) / (size.width - left - right)).coerceIn(0f, 1f)
                selectedHour = hourlyChartIndexFromFraction(fraction, times.size)
            }
        }.semantics {
            contentDescription = hourlyWindAccessibilityDescription(timeLabel, series.map { item -> item.model.title.substringBefore(" ") to formatModelWind(item.speeds.getOrNull(selectedIndex), item.directions.getOrNull(selectedIndex), windUnit) })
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
            val bottom = size.height - 22.dp.toPx()
            val chartH = bottom - top
            val range = (maximum - minimum).toFloat().coerceAtLeast(1f)
            repeat(3) { i ->
                val y = top + chartH * i / 2f
                drawLine(Color.White.copy(alpha = .13f), androidx.compose.ui.geometry.Offset(left, y), androidx.compose.ui.geometry.Offset(size.width - right, y), 1.dp.toPx())
            }
            val selectedX = left + (size.width - left - right) * selectedIndex / times.lastIndex.coerceAtLeast(1)
            drawLine(Color.White.copy(alpha = .35f), androidx.compose.ui.geometry.Offset(selectedX, top), androidx.compose.ui.geometry.Offset(selectedX, bottom), 1.dp.toPx())
            series.forEach { item ->
                val path = Path()
                var started = false
                var previousY = 0f
                item.speeds.forEachIndexed { index, raw ->
                    if (raw != null && raw.isFinite()) {
                        val value = convertWindSpeed(raw, windUnit)
                        val x = left + (size.width - left - right) * index / times.lastIndex.coerceAtLeast(1)
                        val y = bottom - (value - minimum).toFloat() / range * chartH
                        if (!started) { path.moveTo(x, y); started = true } else if (windUnit == WindUnit.Beaufort) { path.lineTo(x, previousY); path.lineTo(x, y) } else path.lineTo(x, y)
                        previousY = y
                    } else started = false
                }
                drawPath(path, item.color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                item.speeds.getOrNull(selectedIndex)?.takeIf { it.isFinite() }?.let { raw ->
                    val y = bottom - (convertWindSpeed(raw, windUnit) - minimum).toFloat() / range * chartH
                    drawCircle(Color(0xFF082844), 6.dp.toPx(), androidx.compose.ui.geometry.Offset(selectedX, y))
                    drawCircle(item.color, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(selectedX, y))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            hourlyChartLabelIndices(times.size).forEach { index ->
                Text(runCatching { LocalDateTime.parse(times[index]).format(DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("--:--"), color = windChartMuted, fontSize = 10.sp)
            }
        }
        Text("Schaal: $minimum–$maximum $unit", color = windChartMuted, fontSize = 10.sp)
        Text("Geselecteerd uur: $timeLabel", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        series.forEach { item ->
            val raw = item.speeds.getOrNull(selectedIndex)?.takeIf { it.isFinite() }
            val speed = raw?.let { if (windUnit == WindUnit.Beaufort) "Bft ${convertWindSpeed(it, windUnit).toInt()}" else "%.1f".format(Locale.getDefault(), convertWindSpeed(it, windUnit)) + " $unit" } ?: "—"
            val direction = item.directions.getOrNull(selectedIndex)?.let(::windDir) ?: "richting onbekend"
            Text("${item.model.title.substringBefore(" ")}: $speed · $direction", color = item.color, fontSize = 11.sp)
        }
        Text("Windrichting is de richting waaruit de wind waait. Modelverschillen zijn geen betrouwbaarheidsmarge.", color = windChartMuted, fontSize = 10.sp)
    }
}

private val windChartMuted = Color(0xFFD0E7F7)
private fun windChartColor(id: String): Color = when (id) {
    "knmi_harmonie_arome_netherlands" -> Color(0xFF70D9FF)
    "icon_eu" -> Color(0xFFFFC46D)
    "ecmwf_ifs025" -> Color(0xFF83E5A8)
    "ncep_gfs_global" -> Color(0xFFB69CFF)
    else -> windChartMuted
}
private fun convertWindSpeed(kmh: Double, unit: WindUnit): Double = when (unit) {
    WindUnit.Beaufort -> nl.misterverhoef.lekkerweertje.beaufort(kmh).toDouble()
    WindUnit.Kmh -> kmh
    WindUnit.Ms -> kmh / 3.6
    WindUnit.Mph -> kmh / 1.609344
}
