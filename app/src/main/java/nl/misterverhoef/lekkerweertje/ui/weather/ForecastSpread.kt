package nl.misterverhoef.lekkerweertje.ui.weather

import kotlin.math.abs

data class ForecastSpread(
    val modelCount: Int,
    val minimum: Double,
    val maximum: Double,
    val average: Double
) {
    val range: Double get() = (maximum - minimum).takeIf { it.isFinite() } ?: Double.MAX_VALUE
}

fun calculateForecastSpread(values: List<Double?>): ForecastSpread? {
    val available = values.filterNotNull().filter { it.isFinite() }
    if (available.isEmpty()) return null
    // Scale by the largest magnitude so neither summing large inputs nor
    // dividing tiny subnormal inputs can overflow or underflow the average.
    val scale = available.maxOf { abs(it) }
    val average = if (scale == 0.0) 0.0 else {
        (available.fold(0.0) { sum, value -> sum + value / scale } / available.size)
            .coerceIn(-1.0, 1.0) * scale
    }
    return ForecastSpread(
        modelCount = available.size,
        minimum = available.minOrNull()!!,
        maximum = available.maxOrNull()!!,
        average = average
    )
}
