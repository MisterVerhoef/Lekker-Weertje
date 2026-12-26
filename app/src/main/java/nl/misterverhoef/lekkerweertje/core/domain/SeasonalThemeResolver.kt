package nl.misterverhoef.lekkerweertje.core.domain

import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId

/**
 * Dutch seasonal & holiday graphical atmosphere overlays rendered behind the Liquid Crystal Glass UI.
 */
enum class SeasonalEffect(
    val labelNl: String,
    val descriptionNl: String
) {
    NONE("Uit", "Geen seizoenseffect"),
    SPRING("Lente · Bloesem", "Zwevende bloesemblaadjes en tulpenhorizon"),
    KONINGSDAG("Koningsdag", "Oranje vlaggetjes, confetti en gouden glinstering"),
    SUMMER("Zomer · Zee & Strand", "Zacht rollende Noordzeegolven, duinzand en meeuwen"),
    AUTUMN("Herfst · Bladeren", "Dwarrelende herfstbladeren in warme najaarstinten"),
    SINTERKLAAS("Sinterklaas", "Grachtenpanden, mijtergloed, pepernoten en pakjes"),
    CHRISTMAS("Kerst · Cadeaus", "Vallende kerstcadeaus, kerstverlichting en dennen"),
    NEW_YEAR("Oud & Nieuw", "Subtiel vuurwerk en champagnesprankels aan de nachthemel"),
    WINTER("Winter · Vorst", "Fijne ijskristallen en vorstpatronen langs de randen")
}

/**
 * Resolves the active Dutch seasonal or holiday effect from the current local calendar date.
 * Priority: Dutch holidays (Koningsdag, Sinterklaas, Kerst, Oud & Nieuw) override base astronomical seasons.
 */
object SeasonalThemeResolver {

    fun resolve(
        timezoneId: String = "Europe/Amsterdam",
        nowInstant: Instant = Instant.now()
    ): SeasonalEffect {
        val zone = runCatching { ZoneId.of(timezoneId) }.getOrElse { ZoneId.systemDefault() }
        return resolve(nowInstant.atZone(zone).toLocalDate())
    }

    fun resolve(date: LocalDate): SeasonalEffect {
        val month = date.month
        val day = date.dayOfMonth

        // Dutch Holidays take priority over base seasons
        if (month == Month.APRIL && (day == 26 || day == 27)) {
            return SeasonalEffect.KONINGSDAG
        }
        if ((month == Month.NOVEMBER && day >= 15) || (month == Month.DECEMBER && day <= 5)) {
            return SeasonalEffect.SINTERKLAAS
        }
        if (month == Month.DECEMBER && day in 6..26) {
            return SeasonalEffect.CHRISTMAS
        }
        if ((month == Month.DECEMBER && day >= 27) || (month == Month.JANUARY && day <= 2)) {
            return SeasonalEffect.NEW_YEAR
        }

        // Astronomical seasons for the Northern Hemisphere
        return when (month) {
            Month.MARCH -> if (day >= 20) SeasonalEffect.SPRING else SeasonalEffect.WINTER
            Month.APRIL, Month.MAY -> SeasonalEffect.SPRING
            Month.JUNE -> if (day >= 21) SeasonalEffect.SUMMER else SeasonalEffect.SPRING
            Month.JULY, Month.AUGUST -> SeasonalEffect.SUMMER
            Month.SEPTEMBER -> if (day >= 22) SeasonalEffect.AUTUMN else SeasonalEffect.SUMMER
            Month.OCTOBER, Month.NOVEMBER -> SeasonalEffect.AUTUMN
            Month.DECEMBER, Month.JANUARY, Month.FEBRUARY -> SeasonalEffect.WINTER
        }
    }

    /**
     * All selectable seasonal/holiday themes shown in the Settings live preview picker.
     */
    val selectableEffects: List<SeasonalEffect> = listOf(
        SeasonalEffect.SPRING,
        SeasonalEffect.KONINGSDAG,
        SeasonalEffect.SUMMER,
        SeasonalEffect.AUTUMN,
        SeasonalEffect.SINTERKLAAS,
        SeasonalEffect.CHRISTMAS,
        SeasonalEffect.NEW_YEAR,
        SeasonalEffect.WINTER
    )
}
