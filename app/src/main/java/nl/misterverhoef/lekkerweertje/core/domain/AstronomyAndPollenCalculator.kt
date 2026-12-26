package nl.misterverhoef.lekkerweertje.core.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

enum class PollenRiskLevel(
    val labelNl: String,
    val badgeNl: String,
    val adviceNl: String
) {
    NONE(
        labelNl = "Geen / buiten seizoen",
        badgeNl = "LAAG",
        adviceNl = "Nauwelijks stuifmeel gemeten in de lucht — vrijwel geen hooikoortsklachten verwacht."
    ),
    LOW(
        labelNl = "Laag",
        badgeNl = "LAAG",
        adviceNl = "Lichte pollenbelasting; voor de meeste mensen goed te doen buiten."
    ),
    MODERATE(
        labelNl = "Matig",
        badgeNl = "MATIG",
        adviceNl = "Merkbare pollenconcentratie. Houd bij gevoeligheid ramen op winderige momenten dicht."
    ),
    HIGH(
        labelNl = "Hoog",
        badgeNl = "HOOG",
        adviceNl = "Hoge pollenbelasting — draag buiten een zonnebril en neem eventuele medicatie tijdig in."
    ),
    VERY_HIGH(
        labelNl = "Zeer hoog",
        badgeNl = "ZEER HOOG",
        adviceNl = "Zeer hoge pollenbelasting. Vermijd intensief buiten sporten tijdens droge, winderige uren."
    )
}

data class PollenSpeciesReading(
    val id: String,
    val nameNl: String,
    val grainsPerCubicMeter: Double,
    val level: PollenRiskLevel,
    val fillFraction: Float
)

data class PollenSummary(
    val overallLevel: PollenRiskLevel,
    val dominantSpecies: PollenSpeciesReading?,
    val species: List<PollenSpeciesReading>,
    val headlineNl: String,
    val adviceNl: String,
    val isOffSeason: Boolean
)

data class SunMoonSummary(
    val sunriseLabel: String,
    val sunsetLabel: String,
    val sunProgress: Float, // <0 before sunrise, 0..1 daylight, >1 after sunset
    val isSunUp: Boolean,
    val daylightDurationLabel: String,
    val statusLabelNl: String,
    val morningGoldenHourLabel: String,
    val eveningGoldenHourLabel: String,
    val duskLabel: String,
    val moonPhaseFraction: Float, // 0 = new moon, 0.5 = full moon
    val moonIlluminationPercent: Int,
    val moonPhaseNameNl: String,
    val moonAgeDays: Double
)

object AstronomyAndPollenCalculator {

    private const val SYNODIC_MONTH_DAYS = 29.53058867
    // Known astronomical New Moon reference: 2000-01-06T18:14:00Z
    private const val REFERENCE_NEW_MOON_EPOCH_SEC = 947182440L
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun evaluatePollen(pollen: PollenInfo): PollenSummary {
        val rawItems = listOf(
            Triple("grass", "Gras", pollen.grass),
            Triple("birch", "Berk", pollen.birch),
            Triple("alder", "Els", pollen.alder),
            Triple("mugwort", "Bijvoet", pollen.mugwort),
            Triple("ragweed", "Ambrosia", pollen.ragweed),
            Triple("olive", "Olijf", pollen.olive)
        )

        val readings = rawItems.map { (id, nameNl, value) ->
            val grains = (value ?: 0.0).coerceAtLeast(0.0)
            val level = classifySpeciesPollen(id, grains)
            val maxScale = when (id) {
                "birch", "alder" -> 120.0
                "grass" -> 80.0
                else -> 50.0
            }
            PollenSpeciesReading(
                id = id,
                nameNl = nameNl,
                grainsPerCubicMeter = grains,
                level = level,
                fillFraction = (grains / maxScale).toFloat().coerceIn(0f, 1f)
            )
        }.sortedByDescending { it.grainsPerCubicMeter }

        val dominant = readings.firstOrNull { it.grainsPerCubicMeter >= 0.5 }
        val maxGrains = readings.maxOfOrNull { it.grainsPerCubicMeter } ?: 0.0
        val overallLevel = if (maxGrains < 1.0) {
            PollenRiskLevel.NONE
        } else {
            readings.maxByOrNull { it.level.ordinal }?.level ?: PollenRiskLevel.LOW
        }

        val isOffSeason = maxGrains < 1.0
        val headline = when {
            isOffSeason -> "Nauwelijks stuifmeel actief (< 1 korrel/m³)"
            dominant != null -> "${overallLevel.labelNl} · vooral ${dominant.nameNl.lowercase()} (${formatGrains(dominant.grainsPerCubicMeter)})"
            else -> "${overallLevel.labelNl} pollenniveau"
        }

        return PollenSummary(
            overallLevel = overallLevel,
            dominantSpecies = dominant,
            species = readings,
            headlineNl = headline,
            adviceNl = overallLevel.adviceNl,
            isOffSeason = isOffSeason
        )
    }

    internal fun classifySpeciesPollen(speciesId: String, grains: Double): PollenRiskLevel {
        if (grains < 1.0) return PollenRiskLevel.NONE
        return when (speciesId) {
            "birch", "alder" -> when {
                grains < 15.0 -> PollenRiskLevel.LOW
                grains < 50.0 -> PollenRiskLevel.MODERATE
                grains < 120.0 -> PollenRiskLevel.HIGH
                else -> PollenRiskLevel.VERY_HIGH
            }
            "grass" -> when {
                grains < 10.0 -> PollenRiskLevel.LOW
                grains < 30.0 -> PollenRiskLevel.MODERATE
                grains < 70.0 -> PollenRiskLevel.HIGH
                else -> PollenRiskLevel.VERY_HIGH
            }
            else -> when {
                grains < 8.0 -> PollenRiskLevel.LOW
                grains < 25.0 -> PollenRiskLevel.MODERATE
                grains < 50.0 -> PollenRiskLevel.HIGH
                else -> PollenRiskLevel.VERY_HIGH
            }
        }
    }

    fun formatGrains(grains: Double): String {
        return when {
            grains < 0.1 -> "0 korrels/m³"
            grains < 10.0 -> "${String.format(java.util.Locale("nl", "NL"), "%.1f", grains)} korrels/m³"
            else -> "${grains.roundToInt()} korrels/m³"
        }
    }

    fun buildSunMoonSummary(
        sunriseIso: String,
        sunsetIso: String,
        observationTimeIso: String,
        timezoneId: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): SunMoonSummary {
        val zone = runCatching { ZoneId.of(timezoneId) }.getOrElse { ZoneId.of("Europe/Amsterdam") }
        val nowLocal = runCatching { LocalDateTime.parse(observationTimeIso) }
            .getOrElse { Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDateTime() }
        val sunrise = runCatching { LocalDateTime.parse(sunriseIso) }.getOrNull()
        val sunset = runCatching { LocalDateTime.parse(sunsetIso) }.getOrNull()

        val instantForMoon = runCatching {
            nowLocal.atZone(zone).toInstant()
        }.getOrElse { Instant.ofEpochMilli(nowEpochMs) }
        val moon = calculateMoonPhase(instantForMoon)

        if (sunrise == null || sunset == null || !sunset.isAfter(sunrise)) {
            return SunMoonSummary(
                sunriseLabel = sunrise?.format(timeFormatter) ?: "—",
                sunsetLabel = sunset?.format(timeFormatter) ?: "—",
                sunProgress = 0.5f,
                isSunUp = true,
                daylightDurationLabel = "—",
                statusLabelNl = "Zontijden worden bijgewerkt",
                morningGoldenHourLabel = "—",
                eveningGoldenHourLabel = "—",
                duskLabel = "—",
                moonPhaseFraction = moon.fraction,
                moonIlluminationPercent = moon.illuminationPercent,
                moonPhaseNameNl = moon.nameNl,
                moonAgeDays = moon.ageDays
            )
        }

        val totalMinutes = Duration.between(sunrise, sunset).toMinutes().coerceAtLeast(1L)
        val elapsedMinutes = Duration.between(sunrise, nowLocal).toMinutes()
        val progress = elapsedMinutes.toFloat() / totalMinutes.toFloat()
        val isSunUp = !nowLocal.isBefore(sunrise) && !nowLocal.isAfter(sunset)

        val daylightHours = totalMinutes / 60
        val daylightRemMin = totalMinutes % 60
        val daylightLabel = "${daylightHours}u ${daylightRemMin.toString().padStart(2, '0')}m daglicht"

        val statusLabel = when {
            nowLocal.isBefore(sunrise) -> {
                val minsToRise = Duration.between(nowLocal, sunrise).toMinutes().coerceAtLeast(1L)
                "Zon op over ${formatDurationShortNl(minsToRise)}"
            }
            nowLocal.isAfter(sunset) -> {
                val minsSinceSet = Duration.between(sunset, nowLocal).toMinutes().coerceAtLeast(1L)
                "Zon ${formatDurationShortNl(minsSinceSet)} geleden onder"
            }
            else -> {
                val minsLeft = Duration.between(nowLocal, sunset).toMinutes().coerceAtLeast(1L)
                "Nog ${formatDurationShortNl(minsLeft)} daglicht"
            }
        }

        val morningGoldenEnd = sunrise.plusMinutes(50)
        val eveningGoldenStart = sunset.minusMinutes(50)
        val duskEnd = sunset.plusMinutes(35)

        return SunMoonSummary(
            sunriseLabel = sunrise.format(timeFormatter),
            sunsetLabel = sunset.format(timeFormatter),
            sunProgress = progress,
            isSunUp = isSunUp,
            daylightDurationLabel = daylightLabel,
            statusLabelNl = statusLabel,
            morningGoldenHourLabel = "${sunrise.format(timeFormatter)}–${morningGoldenEnd.format(timeFormatter)}",
            eveningGoldenHourLabel = "${eveningGoldenStart.format(timeFormatter)}–${sunset.format(timeFormatter)}",
            duskLabel = "${sunset.format(timeFormatter)}–${duskEnd.format(timeFormatter)}",
            moonPhaseFraction = moon.fraction,
            moonIlluminationPercent = moon.illuminationPercent,
            moonPhaseNameNl = moon.nameNl,
            moonAgeDays = moon.ageDays
        )
    }

    internal data class MoonPhaseData(
        val fraction: Float,
        val illuminationPercent: Int,
        val nameNl: String,
        val ageDays: Double
    )

    internal fun calculateMoonPhase(instant: Instant): MoonPhaseData {
        val elapsedDays = (instant.epochSecond - REFERENCE_NEW_MOON_EPOCH_SEC) / 86400.0
        val cycles = elapsedDays / SYNODIC_MONTH_DAYS
        val rawFraction = cycles - floor(cycles)
        val fraction = rawFraction.toFloat().coerceIn(0f, 1f)
        val ageDays = rawFraction * SYNODIC_MONTH_DAYS
        val illumination = ((1.0 - cos(2.0 * PI * rawFraction)) / 2.0 * 100.0)
            .roundToInt()
            .coerceIn(0, 100)

        val nameNl = when {
            rawFraction < 0.03 || rawFraction >= 0.97 -> "Nieuwe maan"
            rawFraction < 0.22 -> "Wassende sikkel"
            rawFraction < 0.28 -> "Eerste kwartier"
            rawFraction < 0.47 -> "Wassende maan"
            rawFraction < 0.53 -> "Volle maan"
            rawFraction < 0.72 -> "Afnemende maan"
            rawFraction < 0.78 -> "Laatste kwartier"
            else -> "Afnemende sikkel"
        }

        return MoonPhaseData(
            fraction = fraction,
            illuminationPercent = illumination,
            nameNl = nameNl,
            ageDays = ageDays
        )
    }

    private fun formatDurationShortNl(totalMinutes: Long): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0L -> "${minutes}m"
            minutes == 0L -> "${hours}u"
            else -> "${hours}u ${minutes}m"
        }
    }
}
