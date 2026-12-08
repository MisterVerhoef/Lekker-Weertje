package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.isPlausibleTemperature
import nl.misterverhoef.lekkerweertje.isPlausibleWindSpeedKmh
import nl.misterverhoef.lekkerweertje.data.weather.HourlyWeather
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import kotlin.math.roundToInt
import java.math.RoundingMode
import java.util.Locale

fun mergeHourlyChartTimes(hourlies: Iterable<HourlyWeather?>): List<String> =
    hourlies.flatMap { it?.time.orEmpty() }
        .filter { time -> runCatching { LocalDateTime.parse(time) }.isSuccess }
        .distinct()
        .sorted()


/** Returns safe, evenly distributed label indices for whatever hourly data is available. */
fun hourlyChartLabelIndices(timeCount: Int, labelCount: Int = 5): List<Int> {
    if (timeCount <= 0 || labelCount <= 0) return emptyList()
    val count = minOf(timeCount, labelCount)
    if (count == 1) return listOf(0)
    return (0 until count).map { index ->
        (index.toDouble() * (timeCount - 1) / (count - 1)).roundToInt()
    }.distinct()
}

/** Maps a tap's normalized plot fraction to the nearest available hourly point. */
fun hourlyChartIndexFromFraction(fraction: Float, timeCount: Int): Int {
    if (timeCount <= 1) return 0
    val safeFraction = fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    return (safeFraction * (timeCount - 1)).roundToInt().coerceIn(0, timeCount - 1)
}

/** Indexes only future hourly slots in the forecast location's local timezone. */
fun nextHourlyIndices(
    times: List<String>,
    timezone: String?,
    now: java.time.Instant = java.time.Instant.now(),
    limit: Int = 8
): List<Int> {
    if (limit <= 0) return emptyList()
    val zone = timezone?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
    val localNow = LocalDateTime.ofInstant(now, zone)
    val currentHour = localNow.truncatedTo(ChronoUnit.HOURS)
    val firstVisibleHour = if (localNow.isAfter(currentHour)) currentHour.plusHours(1) else currentHour
    return times.indices.filter { index ->
        runCatching { !LocalDateTime.parse(times[index]).isBefore(firstVisibleHour) }.getOrDefault(false)
    }.take(limit)
}

/** Returns the next forecast hours from the current hour in the forecast's local timezone. */
fun mergeNextHourlyChartTimes(
    hourlies: Iterable<HourlyWeather?>,
    currentLocalTime: LocalDateTime,
    limit: Int = 24
): List<String> {
    val start = currentLocalTime.truncatedTo(ChronoUnit.HOURS)
    return mergeHourlyChartTimes(hourlies)
        .filter { time -> runCatching { !LocalDateTime.parse(time).isBefore(start) }.getOrDefault(false) }
        .take(limit.coerceAtLeast(0))
}

/** Uses the forecast location's timezone; falls back to the device's local time if unavailable. */
fun forecastLocalNow(timezone: String?, fallback: LocalDateTime = LocalDateTime.now()): LocalDateTime =
    timezone?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { zone -> runCatching { LocalDateTime.now(ZoneId.of(zone)) }.getOrNull() }
        ?: fallback

fun alignHourlyTemperatureValues(
    hourly: HourlyWeather?,
    targetTimes: List<String>,
    fahrenheit: Boolean = false
): List<Double?> {
    val times = hourly?.time.orEmpty()
    val values = hourly?.temperature.orEmpty().map { value ->
        when {
            value == null || !isPlausibleTemperature(value) -> null
            fahrenheit -> (value * 9.0 / 5.0 + 32.0).takeIf { it.isFinite() }
            else -> value
        }
    }
    val byTime = linkedMapOf<String, Double?>()
    times.forEachIndexed { index, time ->
        if (runCatching { LocalDateTime.parse(time) }.isSuccess && time !in byTime) {
            values.getOrNull(index)?.let { value -> byTime[time] = value }
        }
    }
    return targetTimes.map { byTime[it] }
}


/** Aligns hourly precipitation probability by timestamp, excluding values outside 0–100%. */
fun alignHourlyPrecipitationProbability(hourly: HourlyWeather?, targetTimes: List<String>): List<Double?> {
    val times = hourly?.time.orEmpty()
    val values = hourly?.precipitationProbability.orEmpty().map { value -> value?.takeIf { it in 0..100 }?.toDouble() }
    val byTime = linkedMapOf<String, Double?>()
    times.forEachIndexed { index, time ->
        if (runCatching { LocalDateTime.parse(time) }.isSuccess && time !in byTime) {
            values.getOrNull(index)?.let { value -> byTime[time] = value }
        }
    }
    return targetTimes.map { byTime[it] }
}

fun calculateHourlyModelSpread(series: List<List<Double?>>, hourIndex: Int): ForecastSpread? =
    calculateForecastSpread(series.map { it.getOrNull(hourIndex) })

/** Builds a spoken summary of the selected hour for screen-reader users. */
fun hourlyPrecipitationAccessibilityDescription(
    selectedTime: String,
    modelValues: List<Pair<String, Double?>>
): String {
    val values = modelValues.joinToString("; ") { (model, value) ->
        val formatted = value?.takeIf { it.isFinite() && it in 0.0..100.0 }
            ?.roundToInt()?.let { "$it%" } ?: "geen gegevens"
        "$model: $formatted"
    }
    return "Uurlijkse neerslagkans. Geselecteerd: $selectedTime. $values. Tik om een uur te kiezen."
}

/** Includes selected temperature readings in the chart's screen-reader description. */
private fun isPlausibleHourlyTemperatureAccessibilityValue(value: Double, unit: String): Boolean {
    if (!value.isFinite()) return false
    return when (unit.trim().uppercase(Locale.ROOT)) {
        "°F", "F", "FAHRENHEIT" -> value in -148.0..212.0
        else -> isPlausibleTemperature(value)
    }
}

fun hourlyTemperatureAccessibilityDescription(
    selectedTime: String,
    unit: String,
    modelValues: List<Pair<String, Double?>>,
    locale: java.util.Locale = java.util.Locale.getDefault()
): String {
    val formatter = DecimalFormat("0.0", DecimalFormatSymbols(locale)).apply {
        isGroupingUsed = false
        roundingMode = RoundingMode.HALF_UP
    }
    val readings = modelValues.joinToString("; ") { (model, value) ->
        val formatted = value?.takeIf { isPlausibleHourlyTemperatureAccessibilityValue(it, unit) }
            ?.let { formatter.format(if (it == 0.0) 0.0 else it) + unit } ?: "geen gegevens"
        "$model: $formatted"
    }
    return "Uurlijkse temperatuur. Geselecteerd: $selectedTime. $readings. Gebruik vorige of volgende uur."
}

/** Includes selected wind readings in the chart's screen-reader description. */
fun hourlyWindAccessibilityDescription(selectedTime: String, modelReadings: List<Pair<String, String?>>): String {
    val missingPlaceholders = setOf("—", "–", "−", "-", "n/a", "na", "n.v.t.")
    val readings = modelReadings.joinToString("; ") { (model, reading) ->
        val normalized = reading?.trim()?.takeIf { it.isNotEmpty() && it.lowercase(java.util.Locale.ROOT) !in missingPlaceholders }
        "$model: ${normalized ?: "geen gegevens"}"
    }
    return "Uurlijkse wind. Geselecteerd: $selectedTime. $readings. Gebruik vorige of volgende uur."
}

/** Aligns hourly wind speeds by timestamp and rejects negative or non-finite readings. */
fun alignHourlyWindSpeed(hourly: HourlyWeather?, targetTimes: List<String>): List<Double?> {
    val byTime = linkedMapOf<String, Double?>()
    hourly?.time.orEmpty().forEachIndexed { index, time ->
        if (runCatching { LocalDateTime.parse(time) }.isSuccess && time !in byTime) {
            val speed = hourly?.windSpeed?.getOrNull(index)?.takeIf { isPlausibleWindSpeedKmh(it) }
            if (speed != null) byTime[time] = speed
        }
    }
    return targetTimes.map { byTime[it] }
}

/** Aligns wind directions by timestamp and accepts only the API's 0–360 degree range. */
fun alignHourlyWindDirection(hourly: HourlyWeather?, targetTimes: List<String>): List<Int?> {
    val byTime = linkedMapOf<String, Int?>()
    hourly?.time.orEmpty().forEachIndexed { index, time ->
        if (runCatching { LocalDateTime.parse(time) }.isSuccess && time !in byTime) {
            val direction = hourly?.windDirection?.getOrNull(index)?.takeIf { it in 0..360 }
            if (direction != null) byTime[time] = direction % 360
        }
    }
    return targetTimes.map { byTime[it] }
}
