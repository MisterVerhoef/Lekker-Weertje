package nl.misterverhoef.lekkerweertje.ui.weather

import nl.misterverhoef.lekkerweertje.data.weather.DailyWeather
import nl.misterverhoef.lekkerweertje.data.weather.DailyUnits

enum class DailyChartMetric {
    MaximumTemperature,
    MinimumTemperature,
    Precipitation
}

fun dailyChartValues(daily: DailyWeather?, metric: DailyChartMetric, fahrenheit: Boolean = false): List<Double?> {
    val source = when (metric) {
        DailyChartMetric.MaximumTemperature -> daily?.maxTemperature
        DailyChartMetric.MinimumTemperature -> daily?.minTemperature
        DailyChartMetric.Precipitation -> daily?.precipitationSum
    }.orEmpty()
    return source.map { value ->
        when {
            value == null || !value.isFinite() -> null
            metric == DailyChartMetric.Precipitation && value < 0.0 -> null
            metric != DailyChartMetric.Precipitation && fahrenheit -> value * 9.0 / 5.0 + 32.0
            else -> value
        }
    }
}

fun dailyChartUnit(units: DailyUnits?, metric: DailyChartMetric, fahrenheit: Boolean = false): String = when (metric) {
    DailyChartMetric.MaximumTemperature, DailyChartMetric.MinimumTemperature -> if (fahrenheit) "°F" else "°C"
    DailyChartMetric.Precipitation -> units?.precipitationSum?.takeIf { it.isNotBlank() } ?: "mm"
}
