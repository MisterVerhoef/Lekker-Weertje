package nl.misterverhoef.lekkerweertje
import java.util.Locale
import kotlin.math.roundToInt
internal enum class TemperatureUnit { Celsius, Fahrenheit }
internal enum class WindUnit { Beaufort, Kmh, Mph, Ms }
internal fun isPlausibleTemperature(celsius: Double): Boolean =
    celsius.isFinite() && celsius in -100.0..100.0

// Open-Meteo's requested wind unit is km/h; values above this ceiling are unusable weather data.
internal const val MAX_PLAUSIBLE_WIND_SPEED_KMH = 500.0
internal fun isPlausibleWindSpeedKmh(kmh: Double): Boolean =
    kmh.isFinite() && kmh in 0.0..MAX_PLAUSIBLE_WIND_SPEED_KMH

internal fun formatTemp(celsius: Double, unit: TemperatureUnit): String {
    if (!isPlausibleTemperature(celsius)) return "—"
    val value = if (unit == TemperatureUnit.Fahrenheit) (celsius * 9 / 5) + 32 else celsius
    if (!value.isFinite()) return "—"
    return if (unit == TemperatureUnit.Fahrenheit) "${value.roundToInt()}°F" else "${value.roundToInt()}°C"
}
internal fun beaufort(kmh: Double): Int = when {
 !kmh.isFinite() || kmh < 0.0 -> 0
 kmh < 1.0 -> 0
 kmh < 6.0 -> 1
 kmh < 12.0 -> 2
 kmh < 20.0 -> 3
 kmh < 29.0 -> 4
 kmh < 39.0 -> 5
 kmh < 50.0 -> 6
 kmh < 62.0 -> 7
 kmh < 75.0 -> 8
 kmh < 89.0 -> 9
 kmh < 103.0 -> 10
 kmh < 118.0 -> 11
 else -> 12
}
internal fun formatWind(kmh: Double, unit: WindUnit): String {
 if (!isPlausibleWindSpeedKmh(kmh)) return "—"
 // Normalize negative zero so formatted decimal units don't display "-0.0".
 val normalizedKmh = if (kmh == 0.0) 0.0 else kmh
 val converted = when (unit) {
  WindUnit.Beaufort -> beaufort(normalizedKmh).toDouble()
  WindUnit.Kmh -> normalizedKmh
  WindUnit.Ms -> normalizedKmh / 3.6
  WindUnit.Mph -> normalizedKmh / 1.609344
 }
 if (!converted.isFinite()) return "—"
 return when (unit) {
  WindUnit.Beaufort -> "Bft ${converted.roundToInt()}"
  WindUnit.Kmh -> "${converted.roundToInt()} km/u"
  WindUnit.Ms -> String.format(Locale.getDefault(), "%.1f m/s", converted)
  WindUnit.Mph -> String.format(Locale.getDefault(), "%.1f mph", converted)
 }
}
internal fun windDir(deg: Int): String {
    val normalized = ((deg % 360) + 360) % 360
    val directions = listOf("N", "NNO", "NO", "ONO", "O", "OZO", "ZO", "ZZO", "Z", "ZZW", "ZW", "WZW", "W", "WNW", "NW", "NNW")
    return directions[((normalized + 11.25) / 22.5).toInt() % directions.size]
}

internal fun formatWindDirection(degrees: Int?): String =
    degrees?.takeIf { it in 0..360 }?.let { windDir(it % 360) } ?: "—"
internal fun formatPrecipitationProbability(percent: Int?): String =
    percent?.takeIf { it in 0..100 }?.let { "$it%" } ?: "—"

internal fun formatRelativeHumidity(percent: Int?): String =
    percent?.takeIf { it in 0..100 }?.let { "$it%" } ?: "—"

internal fun isValidWmoWeatherCode(code: Int): Boolean = code in VALID_WMO_WEATHER_CODES
private val VALID_WMO_WEATHER_CODES = setOf(
    0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67,
    71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99
)
internal fun wmoText(code:Int?):String = when(code?.takeIf(::isValidWmoWeatherCode)) {
 0->"Helder";1->"Overwegend helder";2->"Half bewolkt";3->"Bewolkt";45,48->"Mist"
 51,53,55->"Motregen";56,57->"IJzelmotregen";61,63,65->"Regen";66,67->"IJzel"
 71,73,75,77->"Sneeuw";80,81,82->"Regenbuien";85,86->"Sneeuwbuien";95,96,99->"Onweer";else->"Weer"
}
internal fun wmoEmoji(code:Int?):String = when(code?.takeIf(::isValidWmoWeatherCode)) {
 0->"☀️";1,2->"🌤️";3->"☁️";45,48->"🌫️";51,53,55,56,57->"🌦️"
 61,63,65,66,67,80,81,82->"🌧️";71,73,75,77,85,86->"🌨️";95,96,99->"⛈️";else->"🌡️"
}

internal fun formatModelWind(speedKmh: Double?, directionDegrees: Int?, unit: WindUnit): String? {
 if (speedKmh == null || !speedKmh.isFinite() || speedKmh < 0.0) return null
 val speed = formatWind(speedKmh, unit)
 if (speed == "—") return null
 val direction = formatWindDirection(directionDegrees).takeIf { it != "—" }
 return direction?.let { "$speed · $it" } ?: speed
}

internal fun formatDataAge(millis: Long?, nowMillis: Long = System.currentTimeMillis()): String = millis?.let {
    val elapsed = if (it >= nowMillis) 0L else runCatching { Math.subtractExact(nowMillis, it) }.getOrDefault(Long.MAX_VALUE)
    val age = when {
        elapsed < 60_000L -> "zojuist"
        elapsed < 3_600_000L -> "${elapsed / 60_000L} min geleden"
        elapsed < 86_400_000L -> "${elapsed / 3_600_000L} uur geleden"
        else -> {
            val days = elapsed / 86_400_000L
            "${days} ${if (days == 1L) "dag" else "dagen"} geleden"
        }
    }
    if (elapsed >= 12 * 3_600_000L) "$age · mogelijk verouderd" else age
} ?: "leeftijd onbekend"
