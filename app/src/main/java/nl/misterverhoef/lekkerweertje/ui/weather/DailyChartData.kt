package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.isPlausibleTemperature
import java.util.Locale
import nl.misterverhoef.lekkerweertje.data.weather.DailyWeather
import nl.misterverhoef.lekkerweertje.data.weather.DailyUnits
import java.time.LocalDate
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt
import java.math.RoundingMode

enum class DailyChartMetric {
    MaximumTemperature,
    MinimumTemperature,
    Precipitation,
    PrecipitationProbability
}

fun dailyChartValues(daily: DailyWeather?, metric: DailyChartMetric, fahrenheit: Boolean = false): List<Double?> {
    val source = when (metric) {
        DailyChartMetric.MaximumTemperature -> daily?.maxTemperature
        DailyChartMetric.MinimumTemperature -> daily?.minTemperature
        DailyChartMetric.Precipitation -> daily?.precipitationSum
        DailyChartMetric.PrecipitationProbability -> daily?.precipitationProbabilityMax?.map { it?.toDouble() }
    }.orEmpty()
    val isTemperatureMetric = metric == DailyChartMetric.MaximumTemperature || metric == DailyChartMetric.MinimumTemperature
    val maximums = daily?.maxTemperature.orEmpty()
    val minimums = daily?.minTemperature.orEmpty()
    return source.mapIndexed { index, value ->
        val maximum = maximums.getOrNull(index)?.takeIf { isPlausibleTemperature(it) }
        val minimum = minimums.getOrNull(index)?.takeIf { isPlausibleTemperature(it) }
        val inconsistentTemperatureRange = isTemperatureMetric && maximum != null && minimum != null && minimum > maximum
        when {
            value == null || !value.isFinite() -> null
            inconsistentTemperatureRange -> null
            isTemperatureMetric && !isPlausibleTemperature(value) -> null
            metric == DailyChartMetric.Precipitation && value < 0.0 -> null
            metric == DailyChartMetric.PrecipitationProbability && (value < 0.0 || value > 100.0) -> null
            isTemperatureMetric && fahrenheit -> (value * 9.0 / 5.0 + 32.0).takeIf { it.isFinite() }
            else -> if (value == 0.0) 0.0 else value
        }
    }
}

fun dailyChartUnit(units: DailyUnits?, metric: DailyChartMetric, fahrenheit: Boolean = false): String = when (metric) {
    DailyChartMetric.MaximumTemperature, DailyChartMetric.MinimumTemperature -> if (fahrenheit) "°F" else "°C"
    DailyChartMetric.Precipitation -> units?.precipitationSum?.takeIf { it.isNotBlank() } ?: "mm"
    DailyChartMetric.PrecipitationProbability -> "%"
}


/** ISO calendar dates shared by all model series, sorted chronologically. */
fun mergeDailyChartDates(dailies: Iterable<DailyWeather?>): List<String> =
    dailies.flatMap { daily -> daily?.time.orEmpty() }
        .filter { date -> runCatching { LocalDate.parse(date) }.isSuccess }
        .distinct()
        .sorted()

/** Aligns a model's values by calendar date instead of assuming all APIs share index offsets. */
fun alignDailyChartValues(
    daily: DailyWeather?,
    metric: DailyChartMetric,
    targetDates: List<String>,
    fahrenheit: Boolean = false
): List<Double?> {
    val dates = daily?.time.orEmpty()
    val values = dailyChartValues(daily, metric, fahrenheit)
    val byDate = linkedMapOf<String, Double?>()
    dates.forEachIndexed { index, date ->
        if (runCatching { LocalDate.parse(date) }.isSuccess && date !in byDate && index < values.size) {
            values[index]?.let { value -> byDate[date] = value }
        }
    }
    return targetDates.map { byDate[it] }
}

/** Reads the selected day and each visible model's value for screen-reader users. */
fun dailyChartAccessibilityDescription(
    selectedDate: String,
    metric: DailyChartMetric,
    unit: String,
    modelValues: List<Pair<String, Double?>>,
    locale: Locale = Locale.getDefault()
): String {
    val metricLabel = when (metric) {
        DailyChartMetric.MaximumTemperature -> "maximale temperatuur"
        DailyChartMetric.MinimumTemperature -> "minimale temperatuur"
        DailyChartMetric.Precipitation -> "neerslag"
        DailyChartMetric.PrecipitationProbability -> "maximale neerslagkans"
    }
    val formatter = DecimalFormat("0.0", DecimalFormatSymbols(locale)).apply { isGroupingUsed = false; roundingMode = RoundingMode.HALF_UP }
    val readings = modelValues.joinToString("; ") { (model, value) ->
        val formatted = value?.takeIf { isValidDailyAccessibilityValue(it, metric, unit) }?.let {
            when (metric) {
                DailyChartMetric.PrecipitationProbability -> "${it.roundToInt()}%"
                else -> formatter.format(if (it == 0.0) 0.0 else it) + unit
            }
        } ?: "geen gegevens"
        "$model: $formatted"
    }
    return "5-daagse $metricLabel. Geselecteerde dag: $selectedDate. $readings. Gebruik vorige of volgende dag."
}


private fun isValidDailyAccessibilityValue(value: Double, metric: DailyChartMetric, unit: String): Boolean {
    if (!value.isFinite()) return false
    return when (metric) {
        DailyChartMetric.MaximumTemperature, DailyChartMetric.MinimumTemperature ->
            if (unit.trim().uppercase(Locale.ROOT) in setOf("°F", "F", "FAHRENHEIT")) value in -148.0..212.0
            else isPlausibleTemperature(value)
        DailyChartMetric.Precipitation -> value >= 0.0
        DailyChartMetric.PrecipitationProbability -> value in 0.0..100.0
    }
}
