package nl.misterverhoef.lekkerweertje.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private data class PrecipitationProbabilitySeries(val model: ModelForecast, val color: Color, val values: List<Double?>)

@Composable
fun HourlyPrecipitationComparisonChart(models: List<ModelForecast>) {
    val available = models.filter { it.selected && it.forecast?.hourly?.time?.isNotEmpty() == true }
    val times = mergeHourlyChartTimes(available.map { it.forecast?.hourly }).take(24)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Uurlijkse neerslagkans · komende 24 uur", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text("Kans op meer dan 0,1 mm in het voorafgaande uur; ontbrekende waarden blijven leeg.", color = hourlyPrecipMuted, fontSize = 12.sp)
        val series = available.map { model ->
            PrecipitationProbabilitySeries(model, hourlyPrecipColor(model.id), alignHourlyPrecipitationProbability(model.forecast?.hourly, times))
        }.filter { item -> item.values.any { value -> value != null && value.isFinite() } }
        if (times.isEmpty() || series.isEmpty()) {
            Text("Neerslagkans verschijnt zodra een geselecteerd model deze gegevens levert.", color = hourlyPrecipMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 16.dp))
        } else {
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
                Canvas(Modifier.weight(1f).height(180.dp).semantics { contentDescription = "Uurlijkse neerslagkans tussen 0 en 100 procent, uitgelijnd op lokale tijden." }) {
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
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(0, 6, 12, 18, times.lastIndex).distinct().forEach { index ->
                    Text(runCatching { LocalDateTime.parse(times[index]).format(DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("--:--"), color = hourlyPrecipMuted, fontSize = 10.sp)
                }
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
