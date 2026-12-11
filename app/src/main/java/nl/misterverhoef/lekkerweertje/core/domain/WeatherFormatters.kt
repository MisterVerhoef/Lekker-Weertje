package nl.misterverhoef.lekkerweertje.core.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object WeatherFormatters {
    private val nlLocale = Locale("nl", "NL")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", nlLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE d MMM", nlLocale)

    fun formatTemperature(tempC: Double, unit: TemperatureUnit, includeUnit: Boolean = false): String {
        val converted = convertTemperature(tempC, unit)
        val rounded = converted.roundToInt()
        return if (includeUnit) "$rounded${unit.symbol}" else "$rounded°"
    }

    fun convertTemperature(tempC: Double, unit: TemperatureUnit): Double = when (unit) {
        TemperatureUnit.CELSIUS -> tempC
        TemperatureUnit.FAHRENHEIT -> (tempC * 9.0 / 5.0) + 32.0
    }

    fun formatWind(speedKmh: Double, unit: WindUnit): String = when (unit) {
        WindUnit.KMH -> "${speedKmh.roundToInt()} km/u"
        WindUnit.MS -> String.format(nlLocale, "%.1f m/s", speedKmh / 3.6)
        WindUnit.BEAUFORT -> "${kmhToBeaufort(speedKmh)} Bft"
        WindUnit.KNOTS -> "${(speedKmh * 0.539957).roundToInt()} kn"
    }

    fun convertWindValue(speedKmh: Double, unit: WindUnit): Double = when (unit) {
        WindUnit.KMH -> speedKmh
        WindUnit.MS -> speedKmh / 3.6
        WindUnit.BEAUFORT -> kmhToBeaufort(speedKmh).toDouble()
        WindUnit.KNOTS -> speedKmh * 0.539957
    }

    /**
     * Standard KNMI/WMO Beaufort wind scale thresholds in km/h.
     */
    fun kmhToBeaufort(kmh: Double): Int = when {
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

    fun formatPrecipitation(mm: Double, unit: PrecipitationUnit): String = when (unit) {
        PrecipitationUnit.MM -> String.format(nlLocale, "%.1f mm", mm.coerceAtLeast(0.0))
        PrecipitationUnit.INCH -> String.format(nlLocale, "%.2f in", (mm / 25.4).coerceAtLeast(0.0))
    }

    fun convertPrecipitationValue(mm: Double, unit: PrecipitationUnit): Double = when (unit) {
        PrecipitationUnit.MM -> mm
        PrecipitationUnit.INCH -> mm / 25.4
    }

    fun windDirectionCompassNl(degrees: Int): String {
        val dirs = listOf("N", "NO", "O", "ZO", "Z", "ZW", "W", "NW")
        val normalized = ((degrees % 360) + 360) % 360
        val index = ((normalized + 22.5) / 45.0).toInt() % 8
        return dirs[index]
    }

    fun uvLabelNl(uv: Double): String = when {
        uv < 1.0 -> "Geen"
        uv < 3.0 -> "Zwak"
        uv < 6.0 -> "Matig"
        uv < 8.0 -> "Sterk"
        uv < 11.0 -> "Zeer sterk"
        else -> "Extreem"
    }

    fun aqiLabelNl(aqi: Int): String = when {
        aqi <= 20 -> "Goed"
        aqi <= 40 -> "Redelijk"
        aqi <= 60 -> "Matig"
        aqi <= 80 -> "Matig slecht"
        aqi <= 100 -> "Slecht"
        else -> "Zeer slecht"
    }

    fun wmoDescriptionNl(code: Int): String = when (code) {
        0 -> "Onbewolkt"
        1 -> "Licht bewolkt"
        2 -> "Half bewolkt"
        3 -> "Zwaar bewolkt"
        45, 48 -> "Mist"
        51 -> "Lichte motregen"
        53 -> "Motregen"
        55 -> "Dichte motregen"
        56, 57 -> "IJzel"
        61 -> "Lichte regen"
        63 -> "Matige regen"
        65 -> "Zware regen"
        66, 67 -> "Aanvriezende regen"
        71 -> "Lichte sneeuw"
        73 -> "Sneeuwval"
        75 -> "Zware sneeuwval"
        77 -> "Sneeuwkorrels"
        80 -> "Lichte regenbui"
        81 -> "Regenbui"
        82 -> "Zware regenbui"
        85, 86 -> "Sneeuwbui"
        95 -> "Onweer"
        96, 99 -> "Onweer met hagel"
        else -> "Wisselvallig"
    }

    fun wmoAtmosphere(code: Int, isDay: Boolean): WeatherAtmosphere = when {
        code in listOf(95, 96, 99) -> WeatherAtmosphere.STORM
        code in listOf(71, 73, 75, 77, 85, 86) -> WeatherAtmosphere.SNOW
        code in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) -> WeatherAtmosphere.RAIN
        code in listOf(45, 48) -> WeatherAtmosphere.FOG
        !isDay && code in listOf(0, 1) -> WeatherAtmosphere.CLEAR_NIGHT
        code == 0 -> WeatherAtmosphere.CLEAR_DAY
        code in listOf(1, 2) -> WeatherAtmosphere.PARTLY_CLOUDY
        else -> WeatherAtmosphere.OVERCAST
    }

    fun formatRelativeAgeNl(fetchedAtEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
        val diffMinutes = ((nowEpochMs - fetchedAtEpochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMinutes < 1L -> "Zojuist bijgewerkt"
            diffMinutes == 1L -> "1 min geleden"
            diffMinutes < 60L -> "$diffMinutes min geleden"
            diffMinutes < 1440L -> "${diffMinutes / 60L} uur geleden"
            else -> "${diffMinutes / 1440L} d geleden"
        }
    }

    fun formatEpochTimeNl(epochSec: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochSecond(epochSec).atZone(zoneId).format(timeFormatter)
    }

    fun formatIsoHour(iso: String): String = runCatching {
        LocalDateTime.parse(iso).format(timeFormatter)
    }.getOrElse {
        iso.substringAfter("T", iso).take(5)
    }

    fun formatDayLabelNl(dateIso: String, index: Int): String {
        if (index == 0) return "Vandaag"
        if (index == 1) return "Morgen"
        return runCatching {
            val date = LocalDate.parse(dateIso)
            date.format(shortDateFormatter).replaceFirstChar { it.titlecase(nlLocale) }
        }.getOrElse { dateIso }
    }

    fun formatAlertTimeWindowNl(effectiveIso: String, expiresIso: String): String {
        val start = parseFlexibleIso(effectiveIso)
        val end = parseFlexibleIso(expiresIso)
        return when {
            start != null && end != null -> "$start – $end"
            start != null -> "Vanaf $start"
            end != null -> "Tot $end"
            else -> "Geldigheid onbekend"
        }
    }

    private fun parseFlexibleIso(raw: String): String? {
        if (raw.isBlank()) return null
        return runCatching {
            val instant = Instant.parse(raw)
            val zdt = instant.atZone(ZoneId.systemDefault())
            "${zdt.format(shortDateFormatter)} ${zdt.format(timeFormatter)}"
        }.recoverCatching {
            val odt = java.time.OffsetDateTime.parse(raw)
            val zdt = odt.atZoneSameInstant(ZoneId.systemDefault())
            "${zdt.format(shortDateFormatter)} ${zdt.format(timeFormatter)}"
        }.recoverCatching {
            val ldt = LocalDateTime.parse(raw)
            "${ldt.format(shortDateFormatter)} ${ldt.format(timeFormatter)}"
        }.getOrNull()
    }
}

/**
 * Transparent, documented, unweighted multi-model spread analyzer.
 * Consensus is explicitly NOT certainty: spread is reported mathematically
 * using documented thresholds per meteorological variable.
 */
object ModelSpreadCalculator {
    fun summarize(
        parameter: ModelParameter,
        values: List<Double>
    ): ModelSpreadSummary {
        if (values.isEmpty()) {
            return ModelSpreadSummary(
                parameter = parameter,
                modelCount = 0,
                mean = null,
                min = null,
                max = null,
                spread = null,
                agreement = SpreadAgreement.INSUFFICIENT
            )
        }
        val minVal = values.min()
        val maxVal = values.max()
        val meanVal = values.average()
        val spread = abs(maxVal - minVal)

        if (values.size < 2) {
            return ModelSpreadSummary(
                parameter = parameter,
                modelCount = values.size,
                mean = meanVal,
                min = minVal,
                max = maxVal,
                spread = 0.0,
                agreement = SpreadAgreement.INSUFFICIENT
            )
        }

        val agreement = when (parameter) {
            ModelParameter.TEMPERATURE -> when {
                spread <= 1.5 -> SpreadAgreement.HIGH
                spread <= 3.5 -> SpreadAgreement.MODERATE
                else -> SpreadAgreement.LOW
            }
            ModelParameter.PRECIPITATION -> when {
                spread <= 0.5 -> SpreadAgreement.HIGH
                spread <= 2.5 -> SpreadAgreement.MODERATE
                else -> SpreadAgreement.LOW
            }
            ModelParameter.WIND -> when {
                spread <= 6.0 -> SpreadAgreement.HIGH
                spread <= 15.0 -> SpreadAgreement.MODERATE
                else -> SpreadAgreement.LOW
            }
            ModelParameter.CLOUD_COVER -> when {
                spread <= 20.0 -> SpreadAgreement.HIGH
                spread <= 45.0 -> SpreadAgreement.MODERATE
                else -> SpreadAgreement.LOW
            }
        }

        return ModelSpreadSummary(
            parameter = parameter,
            modelCount = values.size,
            mean = meanVal,
            min = minVal,
            max = maxVal,
            spread = spread,
            agreement = agreement
        )
    }

    fun extractValue(point: ModelHourlyPoint, parameter: ModelParameter): Double? = when (parameter) {
        ModelParameter.TEMPERATURE -> point.temperatureC
        ModelParameter.PRECIPITATION -> point.precipitationMm
        ModelParameter.WIND -> point.windSpeedKmh
        ModelParameter.CLOUD_COVER -> point.cloudCoverPercent
    }
}
