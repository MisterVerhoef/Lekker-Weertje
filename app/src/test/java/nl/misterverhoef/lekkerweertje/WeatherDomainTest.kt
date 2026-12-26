package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import nl.misterverhoef.lekkerweertje.core.domain.ModelParameter
import nl.misterverhoef.lekkerweertje.core.domain.ModelSpreadCalculator
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.SpreadAgreement
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit
import nl.misterverhoef.lekkerweertje.core.network.MeteoAlarmXmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherDomainTest {

    @Test
    fun beaufortScaleThresholdsMatchKnmiStandards() {
        assertEquals(0, WeatherFormatters.kmhToBeaufort(0.5))
        assertEquals(3, WeatherFormatters.kmhToBeaufort(15.0))
        assertEquals(5, WeatherFormatters.kmhToBeaufort(32.0))
        assertEquals(7, WeatherFormatters.kmhToBeaufort(55.0))
        assertEquals(10, WeatherFormatters.kmhToBeaufort(95.0))
        assertEquals(12, WeatherFormatters.kmhToBeaufort(130.0))
    }

    @Test
    fun unitConversionsFormatCorrectly() {
        assertEquals("32°F", WeatherFormatters.formatTemperature(0.0, TemperatureUnit.FAHRENHEIT, includeUnit = true))
        assertEquals("68°", WeatherFormatters.formatTemperature(20.0, TemperatureUnit.FAHRENHEIT, includeUnit = false))
        assertEquals("14°C", WeatherFormatters.formatTemperature(14.2, TemperatureUnit.CELSIUS, includeUnit = true))
        assertEquals("4 Bft", WeatherFormatters.formatWind(24.0, WindUnit.BEAUFORT))
        assertEquals("ZW", WeatherFormatters.windDirectionCompassNl(225))
        assertEquals("N", WeatherFormatters.windDirectionCompassNl(355))
        assertTrue(WeatherFormatters.formatPrecipitation(25.4, PrecipitationUnit.INCH).contains("1"))
    }

    @Test
    fun modelSpreadCalculatorReportsHonestAgreementAndRange() {
        val high = ModelSpreadCalculator.summarize(ModelParameter.TEMPERATURE, listOf(14.0, 14.5, 15.0, 14.2))
        assertEquals(SpreadAgreement.HIGH, high.agreement)
        assertEquals(4, high.modelCount)
        assertEquals(14.0, high.min!!, 0.001)
        assertEquals(15.0, high.max!!, 0.001)

        val low = ModelSpreadCalculator.summarize(ModelParameter.TEMPERATURE, listOf(10.0, 15.5, 12.0))
        assertEquals(SpreadAgreement.LOW, low.agreement)
        assertEquals(5.5, low.spread!!, 0.001)

        val single = ModelSpreadCalculator.summarize(ModelParameter.PRECIPITATION, listOf(1.2))
        assertEquals(SpreadAgreement.INSUFFICIENT, single.agreement)
    }

    @Test
    fun meteoAlarmXmlParserExtractsAndSortsActiveWarnings() {
        val sampleFeed = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom" xmlns:cap="urn:oasis:names:tc:emergency:cap:1.2">
              <entry>
                <id>nl-yellow-1</id>
                <title>Yellow Wind Warning for Utrecht</title>
                <cap:event>Wind</cap:event>
                <cap:severity>Moderate</cap:severity>
                <cap:areaDesc>Utrecht</cap:areaDesc>
                <cap:onset>2026-12-08T12:00:00Z</cap:onset>
                <cap:expires>2026-12-08T20:00:00Z</cap:expires>
                <cap:senderName>KNMI</cap:senderName>
                <summary>Zware windstoten tot 80 km/u mogelijk.</summary>
              </entry>
              <entry>
                <id>nl-orange-1</id>
                <title>Orange Thunderstorm Warning for Noord-Holland</title>
                <cap:event>Thunderstorm</cap:event>
                <cap:severity>Severe</cap:severity>
                <cap:areaDesc>Noord-Holland</cap:areaDesc>
                <cap:onset>2026-12-08T14:00:00Z</cap:onset>
                <cap:expires>2026-12-08T22:00:00Z</cap:expires>
                <cap:senderName>KNMI</cap:senderName>
                <summary>Zware onweersbuien met hagel en windstoten.</summary>
              </entry>
              <entry>
                <id>nl-green-1</id>
                <title>No active warnings</title>
                <cap:event>None</cap:event>
                <cap:severity>Minor</cap:severity>
                <cap:areaDesc>Limburg</cap:areaDesc>
              </entry>
            </feed>
        """.trimIndent()

        val parsed = MeteoAlarmXmlParser.parseAtomFeed(sampleFeed, "NL", "KNMI")
        assertEquals(2, parsed.size)
        // Orange must be sorted before Yellow
        assertEquals(AlertSeverity.ORANGE, parsed[0].severity)
        assertEquals("Onweer", parsed[0].eventType)
        assertEquals("Noord-Holland", parsed[0].areaDesc)
        assertEquals(AlertSeverity.YELLOW, parsed[1].severity)
        assertEquals("KNMI", parsed[1].senderName)
    }

    @Test
    fun knmiEdrParserExtractsStationGeoJsonAndCoverageObservation() {
        val locationsJson = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "id": "0-20000-0-06260",
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [5.1797, 52.0989] },
                  "properties": { "name": "DE BILT" }
                }
              ]
            }
        """.trimIndent()
        val stations = nl.misterverhoef.lekkerweertje.core.network.KnmiEdrParser.parseLocationsGeoJson(locationsJson)
        assertEquals(1, stations.size)
        assertEquals("De Bilt", stations[0].name)

        val coverageJson = """
            {
              "type": "Coverage",
              "domain": {
                "axes": {
                  "t": { "values": ["2026-12-09T10:00:00Z", "2026-12-09T10:10:00Z"] }
                }
              },
              "ranges": {
                "ta": { "values": [8.1, 8.4] },
                "ff": { "values": [5.0, 5.5] },
                "fx": { "values": [9.0, 10.0] },
                "dd": { "values": [220, 225] },
                "rh": { "values": [82, 80] },
                "vv": { "values": [12000, 15000] }
              }
            }
        """.trimIndent()
        val obs = nl.misterverhoef.lekkerweertje.core.network.KnmiEdrParser.parseCoverageObservation(
            jsonBody = coverageJson,
            station = stations[0],
            distanceKm = 4.62
        )
        assertTrue(obs != null)
        assertEquals(8.4, obs!!.temperatureC!!, 0.001)
        assertEquals(19.8, obs.windSpeedKmh!!, 0.01)
        assertEquals(36.0, obs.windGustsKmh!!, 0.01)
        assertEquals(225, obs.windDirectionDeg)
        assertEquals(15000, obs.visibilityMeters)
        assertEquals(4.6, obs.distanceKm, 0.01)
    }

    @Test
    fun knmiWmsCapabilitiesParserExpandsIntervalAndFlagsNowcast() {
        val capabilitiesXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <WMS_Capabilities version="1.3.0" xmlns="http://www.opengis.net/wms">
              <Capability>
                <Layer>
                  <Title>KNMI Radar Forecast</Title>
                  <Layer queryable="1">
                    <Name>precipitation_nowcast</Name>
                    <Dimension name="time" units="ISO8601">2026-12-09T10:00:00Z/2026-12-09T10:20:00Z/PT5M</Dimension>
                  </Layer>
                </Layer>
              </Capability>
            </WMS_Capabilities>
        """.trimIndent()

        val nowSec = java.time.Instant.parse("2026-12-09T10:05:00Z").epochSecond
        val timeline = nl.misterverhoef.lekkerweertje.core.network.KnmiWmsCapabilitiesParser.parseCapabilities(
            xml = capabilitiesXml,
            dataset = "radar_forecast_2.0",
            nowEpochSec = nowSec
        )
        assertEquals("precipitation_nowcast", timeline.wmsLayer)
        assertEquals(5, timeline.frames.size)
        assertEquals(false, timeline.frames[0].isNowcast)
        assertEquals(false, timeline.frames[1].isNowcast)
        assertEquals(true, timeline.frames[2].isNowcast)

        val tileUrl = nl.misterverhoef.lekkerweertje.core.network.KnmiWmsClient.buildWmsTileUrl(
            dataset = "radar_forecast_2.0",
            layer = "precipitation_nowcast",
            timeIso = "2026-12-09T10:10:00Z",
            z = 7,
            x = 65,
            y = 42
        )
        assertTrue(tileUrl.contains("CRS=EPSG%3A3857") || tileUrl.contains("CRS=EPSG:3857"))
        assertTrue(tileUrl.contains("LAYERS=precipitation_nowcast"))
    }

    @Test
    fun knmiWmsCapabilitiesParserMultiDayArchiveSelectsLatestWindow() {
        val capabilitiesXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <WMS_Capabilities version="1.3.0" xmlns="http://www.opengis.net/wms">
              <Capability>
                <Layer>
                  <Title>KNMI Radar Forecast</Title>
                  <Layer queryable="1">
                    <Name>precipitation_nowcast</Name>
                    <Dimension name="time" units="ISO8601">2026-12-10T10:20:00Z/2026-12-11T12:20:00Z/PT5M</Dimension>
                  </Layer>
                </Layer>
              </Capability>
            </WMS_Capabilities>
        """.trimIndent()

        val nowSec = java.time.Instant.parse("2026-12-11T10:24:00Z").epochSecond
        val timeline = nl.misterverhoef.lekkerweertje.core.network.KnmiWmsCapabilitiesParser.parseCapabilities(
            xml = capabilitiesXml,
            dataset = "radar_forecast_2.0",
            nowEpochSec = nowSec
        )
        assertEquals(25, timeline.frames.size)
        assertEquals("2026-12-11T10:20:00Z", timeline.frames.first().wmsTimeIso)
        assertEquals("2026-12-11T12:20:00Z", timeline.frames.last().wmsTimeIso)
        assertEquals(false, timeline.frames.first().isNowcast)
        assertEquals(true, timeline.frames[1].isNowcast)
        assertEquals(true, timeline.frames.last().isNowcast)
    }

    @Test
    fun seasonalThemeResolverMapsDutchHolidaysAndSeasons() {
        val resolver = nl.misterverhoef.lekkerweertje.core.domain.SeasonalThemeResolver
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.SUMMER,
            resolver.resolve(java.time.LocalDate.of(2026, 7, 20))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.AUTUMN,
            resolver.resolve(java.time.LocalDate.of(2026, 10, 18))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.SINTERKLAAS,
            resolver.resolve(java.time.LocalDate.of(2026, 12, 5))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.CHRISTMAS,
            resolver.resolve(java.time.LocalDate.of(2026, 12, 11))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.NEW_YEAR,
            resolver.resolve(java.time.LocalDate.of(2026, 12, 31))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.WINTER,
            resolver.resolve(java.time.LocalDate.of(2026, 2, 10))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.SPRING,
            resolver.resolve(java.time.LocalDate.of(2026, 4, 10))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect.KONINGSDAG,
            resolver.resolve(java.time.LocalDate.of(2026, 4, 27))
        )
    }

    @Test
    fun officialAlertLocationMatcherFiltersToActiveProvinceOnly() {
        val heukelum = nl.misterverhoef.lekkerweertje.core.domain.SavedLocation(
            id = "nl_heukelum",
            name = "Heukelum",
            adminRegion = "Gelderland",
            countryName = "Nederland",
            countryCode = "NL",
            latitude = 51.8736,
            longitude = 5.0786
        )
        val amsterdamEnglishAdmin = nl.misterverhoef.lekkerweertje.core.domain.SavedLocation(
            id = "nl_amsterdam",
            name = "Amsterdam",
            adminRegion = "North Holland",
            countryName = "Nederland",
            countryCode = "NL",
            latitude = 52.3676,
            longitude = 4.9041
        )

        fun alertFor(area: String) = nl.misterverhoef.lekkerweertje.core.domain.WeatherAlert(
            id = "a_$area",
            countryCode = "NL",
            title = "Code Geel - $area",
            eventType = "Windstoten",
            severity = nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity.YELLOW,
            areaDesc = area,
            senderName = "KNMI",
            effectiveIso = "2026-12-11T10:00:00Z",
            expiresIso = "2026-12-11T18:00:00Z",
            description = "Waarschuwing",
            instruction = ""
        )

        val allNlAlerts = listOf(
            alertFor("Waddeneilanden"),
            alertFor("Friesland"),
            alertFor("Zeeland"),
            alertFor("Gelderland"),
            alertFor("Noord-Holland"),
            alertFor("Zuid-Holland")
        )

        val heukelumMatches = nl.misterverhoef.lekkerweertje.core.domain.OfficialAlertLocationMatcher
            .filterForLocation(allNlAlerts, heukelum)
        assertEquals(listOf("Gelderland"), heukelumMatches.map { it.areaDesc })

        // North Holland (English Geocoder) matches Noord-Holland but NEVER Zuid-Holland
        val amsterdamMatches = nl.misterverhoef.lekkerweertje.core.domain.OfficialAlertLocationMatcher
            .filterForLocation(allNlAlerts, amsterdamEnglishAdmin)
        assertEquals(listOf("Noord-Holland"), amsterdamMatches.map { it.areaDesc })

        // Nationwide alerts still match every Dutch location
        val nationwideMatches = nl.misterverhoef.lekkerweertje.core.domain.OfficialAlertLocationMatcher
            .filterForLocation(listOf(alertFor("Nederland")), heukelum)
        assertEquals(1, nationwideMatches.size)
    }

    @Test
    fun solarPhaseResolverTracksSunriseSunsetAcrossDayAndNight() {
        val tz = "Europe/Amsterdam" // UTC+1 in December
        val sunrise = "2026-12-09T08:38"
        val sunset = "2026-12-09T16:28"

        fun instantAtAmsterdam(hour: Int, minute: Int): java.time.Instant =
            java.time.ZonedDateTime.of(2026, 12, 9, hour, minute, 0, 0, java.time.ZoneId.of(tz)).toInstant()

        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.NIGHT,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, false, instantAtAmsterdam(3, 15))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.TWILIGHT,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, false, instantAtAmsterdam(7, 30))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.DAWN,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, true, instantAtAmsterdam(8, 30))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.MORNING,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, true, instantAtAmsterdam(10, 0))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.MIDDAY,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, true, instantAtAmsterdam(13, 0))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.GOLDEN_HOUR,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, true, instantAtAmsterdam(16, 10))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.TWILIGHT,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, false, instantAtAmsterdam(17, 25))
        )
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.NIGHT,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, sunrise, sunset, false, instantAtAmsterdam(21, 0))
        )
        // Fallback without sunrise/sunset ISO strings
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.GOLDEN_HOUR,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.resolve(tz, null, null, true, instantAtAmsterdam(18, 0))
        )
        // Atmosphere normalization pairs CLEAR_DAY + NIGHT -> CLEAR_NIGHT
        assertEquals(
            nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere.CLEAR_NIGHT,
            nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver.normalizeAtmosphere(
                nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere.CLEAR_DAY,
                nl.misterverhoef.lekkerweertje.core.domain.SolarPhase.NIGHT
            )
        )
    }

    @Test
    fun localWeatherAlertEvaluatorDetectsApproachingRainWindFrostAndRespectsToggles() {
        val location = nl.misterverhoef.lekkerweertje.core.data.LocationRepository.DEFAULT_UTRECHT
        val snapshot = nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot(
            locationId = location.id,
            current = nl.misterverhoef.lekkerweertje.core.domain.CurrentWeather(
                temperatureC = -1.5,
                apparentTemperatureC = -5.0,
                weatherCode = 3,
                isDay = true,
                windSpeedKmh = 35.0,
                windGustsKmh = 64.0,
                windDirectionDeg = 240,
                precipitationMm = 0.0,
                humidityPercent = 85,
                pressureHpa = 1002.0,
                cloudCoverPercent = 90,
                uvIndex = 1.0,
                observationTimeIso = "2026-12-09T12:00"
            ),
            hourly = listOf(
                nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast(
                    timeIso = "2026-12-09T13:00",
                    hourLabel = "13:00",
                    temperatureC = -1.0,
                    apparentTemperatureC = -4.0,
                    precipitationProbability = 80,
                    precipitationMm = 1.2,
                    weatherCode = 61,
                    isDay = true,
                    windSpeedKmh = 36.0,
                    windDirectionDeg = 240,
                    cloudCoverPercent = 95,
                    uvIndex = 1.0
                )
            ),
            minutely15 = listOf(
                nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation("2026-12-09T12:00", "12:00", 0.0),
                nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation("2026-12-09T12:15", "12:15", 0.0),
                nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation("2026-12-09T12:30", "12:30", 0.6)
            ),
            daily = emptyList(),
            airQuality = nl.misterverhoef.lekkerweertje.core.domain.AirQualityInfo(
                europeanAqi = 72,
                pm25 = 24.0,
                pm10 = 40.0,
                nitrogenDioxide = 30.0,
                ozone = 50.0,
                measuredTimeIso = "2026-12-09T12:00"
            ),
            fetchedAtEpochMs = 1_700_000_000_000L
        )

        val defaultAlerts = nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlertEvaluator.evaluate(
            location = location,
            snapshot = snapshot,
            alertPrefs = nl.misterverhoef.lekkerweertje.core.domain.AlertPreferences()
        )
        val types = defaultAlerts.map { it.type }
        assertTrue(nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType.RAIN in types)
        assertTrue(nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType.WIND in types)
        assertTrue(nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType.FROST_SNOW in types)
        assertTrue(nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType.AIR_QUALITY in types)
        val rainAlert = defaultAlerts.first { it.type == nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType.RAIN }
        assertTrue(rainAlert.title.contains("30 min"))

        // Disabling rain and raising wind threshold suppresses both
        val filtered = nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlertEvaluator.evaluate(
            location = location,
            snapshot = snapshot,
            alertPrefs = nl.misterverhoef.lekkerweertje.core.domain.AlertPreferences(
                rainEnabled = false,
                windGustThresholdKmh = 70
            )
        )
        assertTrue(filtered.none { it.type == nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType.RAIN })
        assertTrue(filtered.none { it.type == nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType.WIND })
    }
}
