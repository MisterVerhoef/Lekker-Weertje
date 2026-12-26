package nl.misterverhoef.lekkerweertje.core.domain

import kotlinx.serialization.Serializable

@Serializable
data class SavedLocation(
    val id: String,
    val name: String,
    val adminRegion: String = "",
    val countryName: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String = "Europe/Amsterdam",
    val isActive: Boolean = false,
    val isCurrentGps: Boolean = false,
    val isFavorite: Boolean = false,
    val sortOrder: Int = 0
) {
    val displayTitle: String
        get() = "$name, $countryCode"

    val subtitle: String
        get() = listOfNotNull(
            adminRegion.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) },
            countryName.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
}

@Serializable
data class CurrentWeather(
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val windDirectionDeg: Int,
    val precipitationMm: Double,
    val humidityPercent: Int,
    val pressureHpa: Double,
    val cloudCoverPercent: Int,
    val uvIndex: Double,
    val observationTimeIso: String
)

@Serializable
data class HourlyForecast(
    val timeIso: String,
    val hourLabel: String,
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val precipitationProbability: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int,
    val cloudCoverPercent: Int,
    val uvIndex: Double
)

@Serializable
data class MinutelyPrecipitation(
    val timeIso: String,
    val timeLabel: String,
    val precipitationMm: Double
)

@Serializable
data class DailyForecast(
    val dateIso: String,
    val dayName: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val precipitationSumMm: Double,
    val precipitationProbabilityMax: Int,
    val windSpeedMaxKmh: Double,
    val uvIndexMax: Double,
    val sunriseIso: String,
    val sunsetIso: String
)

@Serializable
data class AirQualityInfo(
    val europeanAqi: Int,
    val pm25: Double?,
    val pm10: Double?,
    val nitrogenDioxide: Double?,
    val ozone: Double?,
    val measuredTimeIso: String
)

@Serializable
data class KnmiStationObservation(
    val stationId: String,
    val stationName: String,
    val distanceKm: Double,
    val observedAtIso: String,
    val temperatureC: Double? = null,
    val windSpeedKmh: Double? = null,
    val windGustsKmh: Double? = null,
    val windDirectionDeg: Int? = null,
    val humidityPercent: Int? = null,
    val pressureHpa: Double? = null,
    val visibilityMeters: Int? = null
)

@Serializable
data class PollenInfo(
    val alder: Double? = null,
    val birch: Double? = null,
    val grass: Double? = null,
    val mugwort: Double? = null,
    val olive: Double? = null,
    val ragweed: Double? = null,
    val measuredTimeIso: String = ""
)

@Serializable
data class WeatherSnapshot(
    val locationId: String,
    val current: CurrentWeather,
    val hourly: List<HourlyForecast>,
    val extendedHourly: List<HourlyForecast> = emptyList(),
    val minutely15: List<MinutelyPrecipitation>,
    val daily: List<DailyForecast>,
    val airQuality: AirQualityInfo?,
    val pollen: PollenInfo? = null,
    val knmiObservation: KnmiStationObservation? = null,
    val fetchedAtEpochMs: Long,
    val sourceAttribution: String = "Open-Meteo (best_match) & CAMS Europe"
)

@Serializable
enum class WeatherModelId(
    val apiKey: String,
    val shortName: String,
    val fullName: String,
    val provider: String,
    val resolutionLabel: String,
    val horizonLabel: String
) {
    ECMWF(
        apiKey = "ecmwf_ifs025",
        shortName = "ECMWF",
        fullName = "ECMWF IFS 0.25°",
        provider = "ECMWF (Europa)",
        resolutionLabel = "~9–25 km globaal",
        horizonLabel = "Tot 10 dagen"
    ),
    ICON(
        apiKey = "icon_seamless",
        shortName = "ICON",
        fullName = "DWD ICON Seamless",
        provider = "Deutscher Wetterdienst",
        resolutionLabel = "~2,2 km (D2) / 7 km (EU)",
        horizonLabel = "Tot 7 dagen"
    ),
    KNMI(
        apiKey = "knmi_harmonie_arome_netherlands",
        shortName = "KNMI",
        fullName = "KNMI HARMONIE-AROME",
        provider = "KNMI (Nederland)",
        resolutionLabel = "~2 km (NL/Benelux) / 5,5 km (EU)",
        horizonLabel = "Korte termijn (~48–60 uur)"
    ),
    GFS(
        apiKey = "gfs_seamless",
        shortName = "GFS",
        fullName = "NOAA GFS",
        provider = "NOAA (VS)",
        resolutionLabel = "~13–25 km globaal",
        horizonLabel = "Tot 16 dagen"
    )
}

@Serializable
enum class ModelParameter(val labelNl: String) {
    TEMPERATURE("Temperatuur"),
    PRECIPITATION("Neerslag"),
    WIND("Wind"),
    CLOUD_COVER("Bewolking")
}

@Serializable
data class ModelHourlyPoint(
    val timeIso: String,
    val temperatureC: Double?,
    val precipitationMm: Double?,
    val windSpeedKmh: Double?,
    val cloudCoverPercent: Double?
)

@Serializable
data class ModelForecastSeries(
    val modelId: WeatherModelId,
    val resolvedApiKey: String,
    val isAvailableForLocation: Boolean,
    val availabilityNote: String? = null,
    val points: List<ModelHourlyPoint>
)

enum class SpreadAgreement(val labelNl: String, val explanationNl: String) {
    HIGH(
        "Grote overeenstemming",
        "De beschikbare weermodellen liggen dicht bij elkaar voor dit tijdstip."
    ),
    MODERATE(
        "Matige spreiding",
        "Modellen tonen merkbare verschillen; houd rekening met variatie in timing of intensiteit."
    ),
    LOW(
        "Grote onenigheid",
        "Weermodellen wijken sterk van elkaar af. De verwachting is voor dit moment onzekerder."
    ),
    INSUFFICIENT(
        "Beperkte dekking",
        "Te weinig modellen hebben een waarde voor dit tijdstip om spreiding te berekenen."
    )
}

data class ModelSpreadSummary(
    val parameter: ModelParameter,
    val modelCount: Int,
    val mean: Double?,
    val min: Double?,
    val max: Double?,
    val spread: Double?,
    val agreement: SpreadAgreement
)

@Serializable
data class ModelComparisonSnapshot(
    val locationId: String,
    val series: List<ModelForecastSeries>,
    val fetchedAtEpochMs: Long,
    val sourceAttribution: String = "Open-Meteo Multi-Model API (ECMWF, DWD ICON, KNMI HARMONIE, NOAA GFS)"
)

@Serializable
enum class RadarSource(val labelNl: String, val maxZoom: Int) {
    RAINVIEWER("RainViewer · Europa", 7),
    KNMI_WMS("KNMI · NL Nowcast", 9)
}

@Serializable
data class RadarFrame(
    val timestampSec: Long,
    val path: String,
    val isNowcast: Boolean,
    val wmsTimeIso: String = ""
)

@Serializable
data class RadarTimeline(
    val source: RadarSource = RadarSource.RAINVIEWER,
    val host: String,
    val wmsDataset: String = "",
    val wmsLayer: String = "",
    val generatedEpochSec: Long,
    val frames: List<RadarFrame>,
    val fetchedAtEpochMs: Long
)

@Serializable
enum class AlertSeverity(val labelNl: String, val codeLabelNl: String, val priority: Int) {
    GREEN("Geen waarschuwing", "Code Groen", 0),
    YELLOW("Wees alert", "Code Geel", 1),
    ORANGE("Wees voorbereid", "Code Oranje", 2),
    RED("Onderneem actie", "Code Rood", 3)
}

@Serializable
data class WeatherAlert(
    val id: String,
    val countryCode: String,
    val title: String,
    val eventType: String,
    val severity: AlertSeverity,
    val areaDesc: String,
    val senderName: String,
    val effectiveIso: String,
    val expiresIso: String,
    val description: String,
    val instruction: String,
    val webUrl: String = ""
)

@Serializable
data class AlertsSnapshot(
    val countryCode: String,
    val countryNameNl: String,
    val alerts: List<WeatherAlert>,
    val fetchedAtEpochMs: Long,
    val sourceName: String
)

enum class TemperatureUnit(val symbol: String, val labelNl: String) {
    CELSIUS("°C", "Celsius (°C)"),
    FAHRENHEIT("°F", "Fahrenheit (°F)")
}

enum class WindUnit(val symbol: String, val labelNl: String) {
    KMH("km/u", "Kilometer per uur (km/u)"),
    MS("m/s", "Meter per seconde (m/s)"),
    BEAUFORT("Bft", "Beaufort (Bft)"),
    KNOTS("kn", "Knopen (kn)")
}

enum class PrecipitationUnit(val symbol: String, val labelNl: String) {
    MM("mm", "Millimeter (mm)"),
    INCH("in", "Inch (in)")
}

enum class ThemePreference(val labelNl: String) {
    DYNAMIC("Dynamisch · OLED Glass"),
    DARK("Puur OLED Donker"),
    LIGHT("Licht dagglas"),
    SYSTEM("Systeemvoorkeur")
}

data class UserPreferences(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val precipitationUnit: PrecipitationUnit = PrecipitationUnit.MM,
    val themePreference: ThemePreference = ThemePreference.DYNAMIC,
    val reducedMotion: Boolean = false,
    val seasonalEffectsEnabled: Boolean = true,
    val radarOpacity: Float = 0.72f
)

enum class SolarPhase(val labelNl: String) {
    DAWN("Ochtendgloren"),
    MORNING("Ochtend"),
    MIDDAY("Dag"),
    GOLDEN_HOUR("Avondgloed"),
    TWILIGHT("Schemering"),
    NIGHT("Nacht")
}

enum class WeatherAtmosphere(val labelNl: String) {
    CLEAR_DAY("Helder"),
    PARTLY_CLOUDY("Half bewolkt"),
    OVERCAST("Bewolkt"),
    RAIN("Regen"),
    STORM("Onweer"),
    SNOW("Sneeuw"),
    FOG("Mist"),
    CLEAR_NIGHT("Heldere nacht")
}

data class ThemePreviewOverride(
    val solarPhase: SolarPhase? = null,
    val atmosphere: WeatherAtmosphere? = null,
    val seasonalEffect: SeasonalEffect? = null
) {
    val isActive: Boolean
        get() = solarPhase != null || atmosphere != null || seasonalEffect != null
}

enum class LocalAlertType(val labelNl: String) {
    RAIN("Regenalarm"),
    THUNDERSTORM("Onweer"),
    WIND("Harde wind"),
    FROST_SNOW("Vorst & gladheid"),
    HEAT_UV("Hitte & UV"),
    AIR_QUALITY("Luchtkwaliteit")
}

enum class RainSensitivity(
    val labelNl: String,
    val min15ThresholdMm: Double,
    val hourlyThresholdMm: Double
) {
    LIGHT("Licht (0,2 mm)", 0.2, 0.5),
    MODERATE("Normaal (0,5 mm)", 0.5, 1.5),
    HEAVY("Flink (1,5 mm)", 1.5, 4.0)
}

data class LocalWeatherAlert(
    val id: String,
    val type: LocalAlertType,
    val severity: AlertSeverity,
    val title: String,
    val summary: String,
    val detail: String,
    val timingLabel: String,
    val locationName: String
)

data class AlertPreferences(
    val notificationsEnabled: Boolean = false,
    val rainEnabled: Boolean = true,
    val rainSensitivity: RainSensitivity = RainSensitivity.LIGHT,
    val thunderstormEnabled: Boolean = true,
    val windEnabled: Boolean = true,
    val windGustThresholdKmh: Int = 55,
    val frostSnowEnabled: Boolean = true,
    val heatUvEnabled: Boolean = true,
    val airQualityEnabled: Boolean = true,
    val officialWarningsPushEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val quietHoursAllowRed: Boolean = true,
    val morningBriefingEnabled: Boolean = false,
    val morningBriefingHour: Int = 7,
    val morningBriefingMinute: Int = 30
)
