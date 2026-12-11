package nl.misterverhoef.lekkerweertje.core.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Resolves the local solar phase (dawn, morning, midday, golden hour, twilight, night)
 * from the active European location's timezone and today's Open-Meteo sunrise/sunset ISO timestamps.
 */
object SolarPhaseResolver {

    fun resolve(
        timezoneId: String?,
        sunriseIso: String?,
        sunsetIso: String?,
        fallbackIsDay: Boolean? = null,
        nowInstant: Instant = Instant.now()
    ): SolarPhase {
        val zone = resolveZone(timezoneId)
        val localNow = nowInstant.atZone(zone).toLocalDateTime()
        val nowMin = localNow.hour * 60 + localNow.minute

        val sunriseMin = parseMinuteOfDay(sunriseIso)
        val sunsetMin = parseMinuteOfDay(sunsetIso)

        if (sunriseMin != null && sunsetMin != null && sunsetMin > sunriseMin + 60) {
            val dayLength = sunsetMin - sunriseMin
            val preDawnStart = (sunriseMin - 90).coerceAtLeast(0)
            val dawnStart = (sunriseMin - 45).coerceAtLeast(0)
            val dawnEnd = (sunriseMin + min(50, (dayLength * 0.16).roundToInt())).coerceAtMost(sunsetMin)

            val goldenStart = (sunsetMin - min(80, (dayLength * 0.22).roundToInt())).coerceAtLeast(dawnEnd)
            val morningEnd = min(
                11 * 60 + 30,
                sunriseMin + (dayLength * 0.32).roundToInt().coerceAtLeast(75)
            ).coerceIn(dawnEnd, goldenStart)

            val goldenEnd = (sunsetMin + 35).coerceAtMost(24 * 60)
            val twilightEnd = (sunsetMin + 95).coerceAtMost(24 * 60)

            return when {
                nowMin in preDawnStart until dawnStart -> SolarPhase.TWILIGHT
                nowMin in dawnStart until dawnEnd -> SolarPhase.DAWN
                nowMin in dawnEnd until morningEnd -> SolarPhase.MORNING
                nowMin in morningEnd until goldenStart -> SolarPhase.MIDDAY
                nowMin in goldenStart until goldenEnd -> SolarPhase.GOLDEN_HOUR
                nowMin in goldenEnd until twilightEnd -> SolarPhase.TWILIGHT
                else -> SolarPhase.NIGHT
            }
        }

        // Fallback when daily sunrise/sunset hasn't loaded yet
        if (fallbackIsDay == false && nowMin in (7 * 60)..(17 * 60)) {
            return SolarPhase.TWILIGHT
        }
        return when {
            nowMin in (5 * 60 + 30) until (7 * 60) -> SolarPhase.DAWN
            nowMin in (7 * 60) until (11 * 60) -> SolarPhase.MORNING
            nowMin in (11 * 60) until (17 * 60) -> SolarPhase.MIDDAY
            nowMin in (17 * 60) until (19 * 60 + 30) -> SolarPhase.GOLDEN_HOUR
            nowMin in (19 * 60 + 30) until (21 * 60) -> SolarPhase.TWILIGHT
            else -> SolarPhase.NIGHT
        }
    }

    /**
     * Normalizes weather atmosphere with the active solar phase so e.g.
     * CLEAR_DAY + NIGHT renders a clear starry night sky cleanly.
     */
    fun normalizeAtmosphere(
        atmosphere: WeatherAtmosphere,
        solarPhase: SolarPhase
    ): WeatherAtmosphere = when {
        atmosphere == WeatherAtmosphere.CLEAR_NIGHT &&
            solarPhase in setOf(SolarPhase.DAWN, SolarPhase.MORNING, SolarPhase.MIDDAY, SolarPhase.GOLDEN_HOUR) ->
            WeatherAtmosphere.CLEAR_DAY

        atmosphere == WeatherAtmosphere.CLEAR_DAY &&
            solarPhase in setOf(SolarPhase.TWILIGHT, SolarPhase.NIGHT) ->
            WeatherAtmosphere.CLEAR_NIGHT

        else -> atmosphere
    }

    private fun resolveZone(timezoneId: String?): ZoneId {
        if (!timezoneId.isNullOrBlank()) {
            runCatching { return ZoneId.of(timezoneId) }
        }
        return runCatching { ZoneId.of("Europe/Amsterdam") }.getOrElse { ZoneId.systemDefault() }
    }

    private fun parseMinuteOfDay(iso: String?): Int? {
        if (iso.isNullOrBlank()) return null
        return runCatching {
            val ldt = LocalDateTime.parse(iso)
            ldt.hour * 60 + ldt.minute
        }.recoverCatching {
            val timePart = iso.substringAfter("T", "")
            val parts = timePart.split(":")
            if (parts.size >= 2) {
                val h = parts[0].toInt()
                val m = parts[1].take(2).toInt()
                if (h in 0..23 && m in 0..59) h * 60 + m else null
            } else {
                null
            }
        }.getOrNull()
    }
}
