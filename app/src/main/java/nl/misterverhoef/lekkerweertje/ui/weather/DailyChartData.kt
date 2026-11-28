package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.data.weather.DailyWeather
import nl.misterverhoef.lekkerweertje.data.weather.DailyUnits
import java.time.LocalDate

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
    return source.map { value ->
        when {
            value == null || !value.isFinite() -> null
            metric == DailyChartMetric.Precipitation && value < 0.0 -> null
            metric == DailyChartMetric.PrecipitationProbability && (value < 0.0 || value > 100.0) -> null
            metric != DailyChartMetric.Precipitation && metric != DailyChartMetric.PrecipitationProbability && fahrenheit -> (value * 9.0 / 5.0 + 32.0).takeIf { it.isFinite() }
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
