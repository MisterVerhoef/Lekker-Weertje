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
    return ForecastSpread(
        modelCount = available.size,
        minimum = available.minOrNull()!!,
        maximum = available.maxOrNull()!!,
        average = available.average()
    )
}
