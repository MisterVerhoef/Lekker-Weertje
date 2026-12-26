package nl.misterverhoef.lekkerweertje.core.domain

import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

enum class ClothingIconType {
    WINTER_COAT,
    WARM_JACKET,
    LIGHT_JACKET,
    LAYERS,
    TSHIRT,
    RAIN_GEAR,
    UMBRELLA,
    WINDPROOF,
    SCARF_GLOVES,
    SUNGLASSES,
    SUNSCREEN
}

data class ClothingAdviceItem(
    val label: String,
    val iconType: ClothingIconType
)

enum class ActivityRating(val labelNl: String) {
    GOOD("Goed"),
    MODERATE("Matig"),
    POOR("Minder geschikt")
}

data class ActivityVerdict(
    val title: String,
    val rating: ActivityRating,
    val shortNote: String
)

data class TwoHourRainOverview(
    val slots: List<MinutelyPrecipitation>,
    val isFallbackFromHourly: Boolean,
    val totalMm: Double,
    val peakMm: Double,
    val headline: String,
    val subtitle: String,
    val statusBadge: String,
    val hasRain: Boolean
)

data class WeatherBriefing(
    val headline: String,
    val summary: String,
    val clothingItems: List<ClothingAdviceItem>,
    val cyclingVerdict: ActivityVerdict,
    val outdoorVerdict: ActivityVerdict
)

/**
 * Pure, deterministic Dutch weather & clothing briefing calculator.
 * Instant, offline-safe, and zero-latency on the Weather Home screen.
 */
object WeatherBriefingEngine {

    private const val RAIN_SLOT_THRESHOLD_MM = 0.08

    fun buildBriefing(
        snapshot: WeatherSnapshot,
        preferences: UserPreferences
    ): WeatherBriefing {
        val current = snapshot.current
        val next6Hours = snapshot.hourly.take(6)
        val today = snapshot.daily.firstOrNull()
        val twoHourRain = buildTwoHourRainOverview(snapshot, preferences)

        val feelsLikeC = current.apparentTemperatureC
        val windKmh = maxOf(current.windSpeedKmh, next6Hours.maxOfOrNull { it.windSpeedKmh } ?: 0.0)
        val gustsKmh = current.windGustsKmh
        val maxRainProb6h = next6Hours.maxOfOrNull { it.precipitationProbability } ?: 0
        val totalRain6h = next6Hours.sumOf { it.precipitationMm }
        val isStorm = current.weatherCode in setOf(95, 96, 99) ||
            next6Hours.any { it.weatherCode in setOf(95, 96, 99) }
        val isSnow = current.weatherCode in setOf(71, 73, 75, 77, 85, 86) ||
            next6Hours.any { it.weatherCode in setOf(71, 73, 75, 77, 85, 86) }
        val isRainingNow = current.precipitationMm >= 0.1 ||
            current.weatherCode in setOf(51, 53, 55, 61, 63, 65, 80, 81, 82)
        val rainComingSoon = twoHourRain.hasRain || totalRain6h >= 0.6 || maxRainProb6h >= 55
        val peakUv = maxOf(current.uvIndex, next6Hours.maxOfOrNull { it.uvIndex } ?: 0.0)
        val isSunny = current.isDay && current.cloudCoverPercent <= 45 && !isRainingNow && !isStorm

        val clothing = buildList {
            when {
                feelsLikeC <= 3.0 -> {
                    add(ClothingAdviceItem("Dikke winterjas", ClothingIconType.WINTER_COAT))
                    add(ClothingAdviceItem("Sjaal & handschoenen", ClothingIconType.SCARF_GLOVES))
                }
                feelsLikeC <= 9.0 -> {
                    add(ClothingAdviceItem("Warme jas", ClothingIconType.WARM_JACKET))
                    if (windKmh >= 24.0 || feelsLikeC <= 6.0) {
                        add(ClothingAdviceItem("Sjaal of muts", ClothingIconType.SCARF_GLOVES))
                    }
                }
                feelsLikeC <= 15.0 -> {
                    add(ClothingAdviceItem("Tussenjas", ClothingIconType.LIGHT_JACKET))
                    add(ClothingAdviceItem("Laagjes", ClothingIconType.LAYERS))
                }
                feelsLikeC <= 20.0 -> {
                    add(ClothingAdviceItem("Trui of vest", ClothingIconType.LAYERS))
                }
                else -> {
                    add(ClothingAdviceItem("Luchtige kleding", ClothingIconType.TSHIRT))
                }
            }

            if (isRainingNow || rainComingSoon || isStorm) {
                if (windKmh >= 30.0 || gustsKmh >= 45.0) {
                    add(ClothingAdviceItem("Regenjas", ClothingIconType.RAIN_GEAR))
                } else {
                    add(ClothingAdviceItem("Paraplu of regenjas", ClothingIconType.UMBRELLA))
                }
            } else if (windKmh >= 32.0 || gustsKmh >= 48.0) {
                add(ClothingAdviceItem("Winddichte jas", ClothingIconType.WINDPROOF))
            }

            if (isSunny && peakUv >= 3.0) {
                add(ClothingAdviceItem("Zonnebril", ClothingIconType.SUNGLASSES))
            }
            if (peakUv >= 4.5 && current.isDay) {
                add(ClothingAdviceItem("Zonnebrand", ClothingIconType.SUNSCREEN))
            }
        }.distinctBy { it.label }.take(4)

        val headline = when {
            isStorm -> "Onweerskans · blijf alert en pak regenkleding"
            isSnow -> "Winters met sneeuw · kleed je extra warm aan"
            isRainingNow && gustsKmh >= 45.0 -> "Nat en winderig · regenjas beter dan paraplu"
            isRainingNow -> "Nu regen · neem regenkleding of paraplu mee"
            twoHourRain.hasRain -> "${twoHourRain.headline} · houd regenjas bij de hand"
            feelsLikeC <= 2.0 -> "Koud en guur · winterjas, sjaal en handschoenen"
            feelsLikeC <= 9.0 && windKmh >= 28.0 -> "Fris met stevige wind · winddichte warme jas"
            feelsLikeC <= 10.0 -> "Fris en droog · warme jas aan voor buiten"
            feelsLikeC in 11.0..18.0 && isSunny -> "Aangenaam en zonnig · fijn weer voor laagjes"
            feelsLikeC in 11.0..18.0 && rainComingSoon -> "Wisselvallig · tussenjas en paraplu handig"
            feelsLikeC in 11.0..18.0 -> "Mild en grotendeels droog · lichte jas volstaat"
            feelsLikeC >= 24.0 && isSunny -> "Zomers warm · luchtig kleden en goed insmeren"
            isSunny -> "Zonnig en zacht · lekker weer om naar buiten te gaan"
            else -> "Zacht weer · licht vest voor als het afkoelt"
        }

        val summaryParts = mutableListOf<String>()
        val tempText = WeatherFormatters.formatTemperature(current.temperatureC, preferences.temperatureUnit, includeUnit = true)
        val feelsText = WeatherFormatters.formatTemperature(feelsLikeC, preferences.temperatureUnit, includeUnit = true)
        val diff = kotlin.math.abs(current.temperatureC - feelsLikeC)
        if (diff >= 2.5) {
            summaryParts += "Het is $tempText, maar door de wind voelt het aan als $feelsText."
        } else {
            summaryParts += "Het is nu $tempText met een gevoelstemperatuur van $feelsText."
        }

        when {
            isStorm -> summaryParts += "Komende uren kans op onweer en stevige buien."
            twoHourRain.hasRain -> summaryParts += "${twoHourRain.subtitle}."
            rainComingSoon -> {
                val firstWetHour = next6Hours.firstOrNull { it.precipitationMm >= 0.2 || it.precipitationProbability >= 55 }
                if (firstWetHour != null && firstWetHour.hourLabel != "Nu") {
                    summaryParts += "Later rond ${firstWetHour.hourLabel} neemt de kans op buien toe (${firstWetHour.precipitationProbability}%)."
                } else {
                    summaryParts += "Er trekken verspreide buien over in de komende uren."
                }
            }
            else -> {
                val tempDrop = if (today != null) current.temperatureC - today.tempMinC else 0.0
                if (current.isDay && tempDrop >= 5.0) {
                    val minStr = WeatherFormatters.formatTemperature(today!!.tempMinC, preferences.temperatureUnit, includeUnit = true)
                    summaryParts += "Het blijft voorlopig droog, maar later koelt het af naar $minStr."
                } else {
                    summaryParts += "Voor de komende uren wordt er geen noemenswaardige neerslag verwacht."
                }
            }
        }

        val cyclingVerdict = evaluateCycling(
            isStorm = isStorm,
            isSnow = isSnow,
            isRaining = isRainingNow || twoHourRain.hasRain,
            windKmh = windKmh,
            gustsKmh = gustsKmh,
            feelsLikeC = feelsLikeC
        )

        val outdoorVerdict = evaluateOutdoor(
            isStorm = isStorm,
            isRaining = isRainingNow || twoHourRain.hasRain,
            windKmh = windKmh,
            feelsLikeC = feelsLikeC,
            isSunny = isSunny
        )

        return WeatherBriefing(
            headline = headline,
            summary = summaryParts.joinToString(" "),
            clothingItems = clothing,
            cyclingVerdict = cyclingVerdict,
            outdoorVerdict = outdoorVerdict
        )
    }

    fun buildTwoHourRainOverview(
        snapshot: WeatherSnapshot,
        preferences: UserPreferences
    ): TwoHourRainOverview {
        val rawMinutely = snapshot.minutely15.take(8)
        val isFallback = rawMinutely.isEmpty()
        val slots = if (!isFallback) {
            rawMinutely
        } else {
            snapshot.hourly.take(3).map { hour ->
                MinutelyPrecipitation(
                    timeIso = hour.timeIso,
                    timeLabel = hour.hourLabel,
                    precipitationMm = hour.precipitationMm
                )
            }
        }

        if (slots.isEmpty()) {
            return TwoHourRainOverview(
                slots = emptyList(),
                isFallbackFromHourly = true,
                totalMm = 0.0,
                peakMm = 0.0,
                headline = "Geen neerslagdata",
                subtitle = "Ververs om de 2-uurs neerslagverwachting op te halen",
                statusBadge = "Onbekend",
                hasRain = false
            )
        }

        val totalMm = slots.sumOf { it.precipitationMm }
        val peakSlot = slots.maxByOrNull { it.precipitationMm }
        val peakMm = peakSlot?.precipitationMm ?: 0.0
        val wetIndices = slots.mapIndexedNotNull { idx, slot ->
            if (slot.precipitationMm >= RAIN_SLOT_THRESHOLD_MM) idx else null
        }
        val hasRain = wetIndices.isNotEmpty() || totalMm >= 0.15

        val statusBadge = when {
            !hasRain -> "Droog"
            peakMm >= 2.5 -> "Zware regen"
            peakMm >= 0.8 -> "Matige regen"
            else -> "Lichte regen"
        }

        val totalStr = WeatherFormatters.formatPrecipitation(totalMm, preferences.precipitationUnit)
        val peakStr = WeatherFormatters.formatPrecipitation(peakMm, preferences.precipitationUnit)

        val (headline, subtitle) = when {
            !hasRain -> {
                "Komende 2 uur droog" to "Geen meetbare neerslag verwacht tot ${slots.last().timeLabel}"
            }
            wetIndices.firstOrNull() == 0 -> {
                val firstDryAfterRain = (1 until slots.size).firstOrNull { idx ->
                    slots[idx].precipitationMm < RAIN_SLOT_THRESHOLD_MM
                }
                if (firstDryAfterRain != null) {
                    val dryTime = slots[firstDryAfterRain].timeLabel
                    "Nu regen · droog rond $dryTime" to "Totaal ca. $totalStr (piek $peakStr rond ${peakSlot?.timeLabel ?: "nu"})"
                } else {
                    "Aanhoudende neerslag" to "Blijft nat tot zeker ${slots.last().timeLabel} · totaal ca. $totalStr"
                }
            }
            else -> {
                val startSlot = slots[wetIndices.first()]
                "Regen verwacht vanaf ${startSlot.timeLabel}" to "Piek $peakStr rond ${peakSlot?.timeLabel ?: startSlot.timeLabel} · totaal ca. $totalStr"
            }
        }

        return TwoHourRainOverview(
            slots = slots,
            isFallbackFromHourly = isFallback,
            totalMm = totalMm,
            peakMm = peakMm,
            headline = headline,
            subtitle = subtitle,
            statusBadge = statusBadge,
            hasRain = hasRain
        )
    }

    fun buildDayDetailAdvice(
        day: DailyForecast,
        preferences: UserPreferences
    ): String {
        val maxStr = WeatherFormatters.formatTemperature(day.tempMaxC, preferences.temperatureUnit, includeUnit = true)
        val minStr = WeatherFormatters.formatTemperature(day.tempMinC, preferences.temperatureUnit, includeUnit = true)
        val windStr = WeatherFormatters.formatWind(day.windSpeedMaxKmh, preferences.windUnit)
        val rainStr = WeatherFormatters.formatPrecipitation(day.precipitationSumMm, preferences.precipitationUnit)

        val tempAdvice = when {
            day.tempMaxC <= 4.0 -> "Koude dag ($minStr tot $maxStr) — warme winterjas en sjaal aanbevolen."
            day.tempMaxC <= 11.0 -> "Frisse dag ($minStr tot $maxStr) — trek een warme jas aan."
            day.tempMaxC <= 18.0 -> "Milde temperatuur ($minStr tot $maxStr) — ideaal voor laagjes of een tussenjas."
            day.tempMaxC <= 24.0 -> "Aangenaam warm ($minStr tot $maxStr) — lichte kleding volstaat overdag."
            else -> "Zomers warm ($minStr tot $maxStr) — kleed je luchtig en drink voldoende."
        }

        val weatherAdvice = when {
            day.weatherCode in setOf(95, 96, 99) -> "Kans op onweer met ca. $rainStr neerslag en wind tot $windStr."
            day.precipitationSumMm >= 4.0 || day.precipitationProbabilityMax >= 65 ->
                "Flinke regenkans (${day.precipitationProbabilityMax}%, ca. $rainStr) — regenkleding meenemen."
            day.precipitationSumMm >= 0.8 || day.precipitationProbabilityMax >= 35 ->
                "Mogelijk een bui (${day.precipitationProbabilityMax}%, ca. $rainStr) bij een maximale wind van $windStr."
            day.windSpeedMaxKmh >= 38.0 ->
                "Grotendeels droog, maar houd rekening met stevige wind tot $windStr."
            day.uvIndexMax >= 5.0 ->
                "Grotendeels droog met krachtige zon (UV ${day.uvIndexMax.roundToInt()}) — vergeet zonnebrand niet."
            else ->
                "Grotendeels droog met rustige wind tot $windStr."
        }

        return "$tempAdvice $weatherAdvice"
    }

    fun formatDaylightDurationNl(sunriseIso: String, sunsetIso: String): String {
        val rise = runCatching { LocalDateTime.parse(sunriseIso) }.getOrNull() ?: return "—"
        val set = runCatching { LocalDateTime.parse(sunsetIso) }.getOrNull() ?: return "—"
        val minutes = Duration.between(rise, set).toMinutes()
        if (minutes <= 0) return "—"
        val hours = minutes / 60
        val remMin = minutes % 60
        return String.format(Locale.forLanguageTag("nl-NL"), "%du %02dm", hours, remMin)
    }

    fun formatRainIntensityLabelNl(mmPer15Min: Double): String = when {
        mmPer15Min < RAIN_SLOT_THRESHOLD_MM -> "Droog"
        mmPer15Min < 0.4 -> "Lichte regen"
        mmPer15Min < 1.2 -> "Matige regen"
        else -> "Zware regen"
    }

    private fun evaluateCycling(
        isStorm: Boolean,
        isSnow: Boolean,
        isRaining: Boolean,
        windKmh: Double,
        gustsKmh: Double,
        feelsLikeC: Double
    ): ActivityVerdict = when {
        isStorm || gustsKmh >= 65.0 -> ActivityVerdict("Fietsweer", ActivityRating.POOR, "Wind/onweer")
        isSnow || feelsLikeC <= -1.0 -> ActivityVerdict("Fietsweer", ActivityRating.POOR, "Glad/koud")
        isRaining && windKmh >= 28.0 -> ActivityVerdict("Fietsweer", ActivityRating.POOR, "Nat & wind")
        isRaining -> ActivityVerdict("Fietsweer", ActivityRating.MODERATE, "Regenpak aan")
        windKmh >= 32.0 -> ActivityVerdict("Fietsweer", ActivityRating.MODERATE, "Tegenwind")
        feelsLikeC <= 5.0 -> ActivityVerdict("Fietsweer", ActivityRating.MODERATE, "Fris, handschoenen")
        else -> ActivityVerdict("Fietsweer", ActivityRating.GOOD, "Prima te doen")
    }

    private fun evaluateOutdoor(
        isStorm: Boolean,
        isRaining: Boolean,
        windKmh: Double,
        feelsLikeC: Double,
        isSunny: Boolean
    ): ActivityVerdict = when {
        isStorm -> ActivityVerdict("Buitenkans", ActivityRating.POOR, "Onweer")
        isRaining -> ActivityVerdict("Buitenkans", ActivityRating.MODERATE, "Kans op bui")
        windKmh >= 40.0 -> ActivityVerdict("Buitenkans", ActivityRating.MODERATE, "Veel wind")
        isSunny && feelsLikeC >= 12.0 -> ActivityVerdict("Buitenkans", ActivityRating.GOOD, "Heerlijk buiten")
        feelsLikeC >= 6.0 -> ActivityVerdict("Buitenkans", ActivityRating.GOOD, "Droog buiten")
        else -> ActivityVerdict("Buitenkans", ActivityRating.MODERATE, "Warm aankleden")
    }
}
