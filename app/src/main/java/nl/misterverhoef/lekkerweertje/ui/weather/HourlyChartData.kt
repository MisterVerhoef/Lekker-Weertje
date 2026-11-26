package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.data.weather.HourlyWeather
import java.time.LocalDateTime

fun mergeHourlyChartTimes(hourlies: Iterable<HourlyWeather?>): List<String> =
    hourlies.flatMap { it?.time.orEmpty() }
        .filter { time -> runCatching { LocalDateTime.parse(time) }.isSuccess }
        .distinct()
        .sorted()

fun alignHourlyTemperatureValues(
    hourly: HourlyWeather?,
    targetTimes: List<String>,
    fahrenheit: Boolean = false
): List<Double?> {
    val times = hourly?.time.orEmpty()
    val values = hourly?.temperature.orEmpty().map { value ->
        when {
            value == null || !value.isFinite() -> null
            fahrenheit -> value * 9.0 / 5.0 + 32.0
            else -> value
        }
    }
    val byTime = linkedMapOf<String, Double?>()
    times.forEachIndexed { index, time ->
        if (runCatching { LocalDateTime.parse(time) }.isSuccess && time !in byTime && index < values.size) {
            byTime[time] = values[index]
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
        if (runCatching { LocalDateTime.parse(time) }.isSuccess && time !in byTime && index < values.size) {
            byTime[time] = values[index]
        }
    }
    return targetTimes.map { byTime[it] }
}

fun calculateHourlyModelSpread(series: List<List<Double?>>, hourIndex: Int): ForecastSpread? =
    calculateForecastSpread(series.map { it.getOrNull(hourIndex) })
