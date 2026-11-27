package nl.misterverhoef.lekkerweertje.ui.weather

data class ForecastSpread(
    val modelCount: Int,
    val minimum: Double,
    val maximum: Double,
    val average: Double
) {
    val range: Double get() = maximum - minimum
}

fun calculateForecastSpread(values: List<Double?>): ForecastSpread? {
    val available = values.filterNotNull().filter { it.isFinite() }
    if (available.isEmpty()) return null
    // Divide before summing so a collection of finite, very large values cannot
    // overflow the intermediate sum even when its average is still representable.
    val divisor = available.size.toDouble()
    val average = available.fold(0.0) { sum, value -> sum + value / divisor }
    return ForecastSpread(
        modelCount = available.size,
        minimum = available.minOrNull()!!,
        maximum = available.maxOrNull()!!,
        average = average
    )
}
