package nl.misterverhoef.lekkerweertje.data.radar

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class RadarParsingTest {
    @Test fun radarWmsUsesCurrentForecastDatasetNotRealtimeAccumulationDataset() {
        assertEquals("radar_forecast_2.0a", KNMI_RADAR_WMS_DATASET)
    }

    @Test fun forecastLayerOutranksRealtimeAccumulationLayer() {
        val realtime = RadarLayer("precipitation_real_time", "Real Time Precipitation Accumulation", emptyMap(), null)
        val forecast = RadarLayer("precipitation_forecast", "Precipitation Forecast", emptyMap(), null)
        assertEquals(forecast, RadarParsing.preferredRadarLayer(listOf(realtime, forecast)))
    }

    @Test fun unrecognizedMultipleLayersDoNotGuessRadarLayer() {
        val layers = listOf(
            RadarLayer("temperature", "Temperature", emptyMap(), null),
            RadarLayer("wind", "Wind", emptyMap(), null)
        )
        assertEquals(null, RadarParsing.preferredRadarLayer(layers))
    }

    @Test fun preferredRealtimeRadarStyleUsesReadableRainRatePalette() {
        assertEquals("rainrate-blue-to-purple/shaded", RadarParsing.preferredRealtimeStyle)
    }

    @Test fun nonImageWmsServiceExceptionExtractsReadableServerMessage() {
        val xml = "<ServiceExceptionReport><ServiceException>Store has no result</ServiceException></ServiceExceptionReport>"
        assertEquals("KNMI WMS GetMap gaf een servicefout: Store has no result", RadarParsing.nonImageResponseError("text/xml", xml))
    }

    @Test fun namespacedServiceExceptionWithAttributesIsExtracted() {
        val xml = "<ows:ExceptionReport><ows:Exception><ows:ExceptionText>  Forecast   layer unavailable </ows:ExceptionText></ows:Exception></ows:ExceptionReport>"
        assertEquals("KNMI WMS GetMap gaf een servicefout: Forecast layer unavailable", RadarParsing.nonImageResponseError("application/xml", xml))
    }

    @Test fun nonImageWmsDecodesQuotedEntitiesAfterRemovingMarkup() {
        val xml = "<ServiceExceptionReport><ServiceException>Layer &quot;rain&apos;s&quot; unavailable</ServiceException></ServiceExceptionReport>"
        assertEquals("""KNMI WMS GetMap gaf een servicefout: Layer "rain's" unavailable""", RadarParsing.nonImageResponseError("text/xml", xml))
    }

    @Test fun nonImageWmsExceptionTextSupportsEscapedContentAndWhitespace() {
        val xml = "<ExceptionReport><ExceptionText>  Layer &amp; time   unavailable </ExceptionText></ExceptionReport>"
        assertEquals("KNMI WMS GetMap gaf een servicefout: Layer & time unavailable", RadarParsing.nonImageResponseError("application/xml", xml))
    }

    @Test fun nonImageWmsFallbackStripsXmlMarkupAndDecodesNumericEntities() {
        val xml = "<Error><Message>Gateway&#32;busy &#x26; retry</Message></Error>"
        assertEquals("KNMI gaf geen kaartafbeelding terug (application/xml). Gateway busy & retry",
            RadarParsing.nonImageResponseError("application/xml", xml))
    }

    @Test fun nonImageWmsExceptionSupportsCdataAndNestedMarkup() {
        val xml = "<ServiceException><![CDATA[Store <temporarily> unavailable]]></ServiceException>"
        assertEquals("KNMI WMS GetMap gaf een servicefout: Store temporarily unavailable",
            RadarParsing.nonImageResponseError("text/xml", xml))
    }

    @Test fun nonImageWmsMalformedNumericEntityIsPreservedWithoutCrashing() {
        val xml = "<ServiceException>bad code &#xZZ; &#99999999;</ServiceException>"
        assertEquals("KNMI WMS GetMap gaf een servicefout: bad code &#xZZ; &#99999999;",
            RadarParsing.nonImageResponseError("text/xml", xml))
    }

    @Test fun numericEntitiesDecodeSupplementaryUnicodeCodePoints() {
        assertEquals("KNMI WMS GetMap gaf een servicefout: radar 🌦️",
            RadarParsing.nonImageResponseError("text/xml", "<ServiceException>radar &#x1F326;&#xFE0F;</ServiceException>"))
    }

    @Test fun numericEntitiesPreserveXmlForbiddenControlsAndSurrogates() {
        assertEquals("KNMI WMS GetMap gaf een servicefout: invalid &#1; &#xD800; &#xFFFE;",
            RadarParsing.nonImageResponseError("text/xml", "<ServiceException>invalid &#1; &#xD800; &#xFFFE;</ServiceException>"))
    }

    @Test fun numericEntityDecoderHandlesMixedDecimalAndHexEntities() {
        assertEquals("KNMI WMS GetMap gaf een servicefout: A&B <C>",
            RadarParsing.nonImageResponseError("text/xml", "<ServiceException>&#65;&amp;&#x42; &lt;C&gt;</ServiceException>"))
    }

    @Test fun emptyXmlFallbackDoesNotAddTrailingWhitespaceOrPunctuation() {
        assertEquals("KNMI gaf geen kaartafbeelding terug (application/xml).",
            RadarParsing.nonImageResponseError("application/xml", "<Error></Error>"))
    }

    @Test fun nonImageWmsFallbackPreviewRemainsBoundedAndReadable() {
        val message = RadarParsing.nonImageResponseError("text/plain", "  gateway\n busy  ")
        assertEquals("KNMI gaf geen kaartafbeelding terug (text/plain). gateway busy", message)
        assertEquals(180, RadarParsing.nonImageResponseError("", "x".repeat(500)).substringAfter(". ").length)
    }
    @Test fun http404ServiceExceptionIsShownAsReadableMessageNotRawXml() {
        val xml = """<?xml version="1.0"?><!DOCTYPE ServiceExceptionReport><ServiceExceptionReport><ServiceException>Store has no result</ServiceException></ServiceExceptionReport>"""
        assertEquals("KNMI WMS GetMap HTTP 404: Store has no result", RadarParsing.httpError("GetMap", 404, xml))
    }

    @Test fun httpErrorExtractsNamespacedExceptionTextWithNestedMarkup() {
        val xml = """<ows:ExceptionReport><ows:Exception><ows:ExceptionText>Layer <b>rain</b> unavailable</ows:ExceptionText></ows:Exception></ows:ExceptionReport>"""
        assertEquals("KNMI WMS GetMap HTTP 400: Layer rain unavailable", RadarParsing.httpError("GetMap", 400, xml))
    }

    @Test fun httpErrorSanitizesGenericXmlFallback() {
        assertEquals("KNMI WMS GetMap HTTP 502: upstream busy", RadarParsing.httpError("GetMap", 502, "<Error><Message>upstream busy</Message></Error>"))
    }

    @Test fun wmsHttpErrorsIdentifyOperationStatusAndCompactServerDetail() {
        assertEquals("KNMI WMS GetMap HTTP 404: layer not found", RadarParsing.httpError("GetMap", 404, "  layer\n not found  "))
        assertEquals("KNMI WMS GetCapabilities HTTP 503.", RadarParsing.httpError("GetCapabilities", 503, "  "))
    }

    @Test fun wmsHttpErrorDetailIsBounded() {
        val message = RadarParsing.httpError("GetMap", 404, "x".repeat(500))
        assertEquals(240, message.substringAfter(": ").length)
    }

    @Test fun layerRankingPrefersForecastRadarAndPenalizesArchive() {
        assertEquals(12, RadarParsing.layerScore(RadarLayer("rain_radar_forecast", "Precipitation nowcast", emptyMap(), null)))
        assertEquals(-8, RadarParsing.layerScore(RadarLayer("historical", "Archive", emptyMap(), null)))
        assertEquals(0, RadarParsing.layerScore(RadarLayer("temperature", "Temperature", emptyMap(), null)))
    }

    @Test fun layerRankingAndDimensionPriorityAreIndependentOfDefaultLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))

            assertEquals(12, RadarParsing.layerScore(RadarLayer("PRECIPITATION_RADAR_FORECAST", "", emptyMap(), null)))
            assertEquals(-8, RadarParsing.layerScore(RadarLayer("HISTORICAL", "", emptyMap(), null)))
            assertEquals(5, RadarParsing.dimensionPriority("TIME"))
            assertEquals(4, RadarParsing.dimensionPriority("LEADTIME"))
            assertEquals("time", RadarParsing.dimensionKey("TIME"))
            assertEquals("leadtime", RadarParsing.dimensionKey("LEADTIME"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun getMapOmitsUnspecifiedNonTimelineDimensionInsteadOfGuessingLastSample() {
        val time = RadarDimension("time", null, listOf("t0", "t1"))
        val reference = RadarDimension("reference_time", null, listOf("r0", "r1"))
        val config = RadarConfig(RadarLayer("precipitation_nowcast", "Nowcast", mapOf("time" to time, "reference_time" to reference), null),
            time, listOf(RadarFrame("t0", "Nu"), RadarFrame("t1", "+5 min")), 0)
        assertEquals(mapOf("TIME" to "t1"), RadarParsing.dimensionRequestParameters(config, 1))
    }

    @Test fun getMapUsesAdvertisedDefaultForOtherDimensions() {
        val time = RadarDimension("time", null, listOf("t0", "t1"))
        val reference = RadarDimension("reference_time", "r-current", listOf("r-current", "r-old"))
        val config = RadarConfig(RadarLayer("precipitation_nowcast", "Nowcast", mapOf("time" to time, "reference_time" to reference), null),
            time, listOf(RadarFrame("t0", "Nu"), RadarFrame("t1", "+5 min")), 0)
        assertEquals(mapOf("TIME" to "t1", "DIM_reference_time" to "r-current"),
            RadarParsing.dimensionRequestParameters(config, 1))
    }

    @Test fun invalidDimensionValueDetectionIsSpecificAndCaseInsensitive() {
        assertEquals(true, RadarParsing.isInvalidDimensionValue("ServiceExceptionType=InvalidDimensionValue"))
        assertEquals(true, RadarParsing.isInvalidDimensionValue("Invalid dimension value for layer"))
        assertEquals(false, RadarParsing.isInvalidDimensionValue("Store has no result"))
    }

    @Test fun dimensionFallbackRequiresExplicitDimensionParameters() {
        assertEquals(false, RadarParsing.shouldRetryWithoutDimensions(mapOf("LAYERS" to "rain"), "InvalidDimensionValue"))
        assertEquals(false, RadarParsing.shouldRetryWithoutDimensions(mapOf("TIME" to "t1"), "Store has no result"))
        assertEquals(true, RadarParsing.shouldRetryWithoutDimensions(mapOf("DIM_reference_time" to "r1"), "Invalid dimension value"))
    }

    @Test fun dimensionFallbackRemovesOnlyWmsDimensionParameters() {
        val params = mapOf("SERVICE" to "WMS", "TIME" to "2026-12-09T08:00:00Z",
            "DIM_reference_time" to "r1", "LAYERS" to "precipitation_nowcast")
        assertEquals(mapOf("SERVICE" to "WMS", "LAYERS" to "precipitation_nowcast"),
            RadarParsing.withoutWmsDimensions(params))
    }

    @Test fun dimensionPriorityRecognizesTimeAndForecastSteps() {
        assertEquals(5, RadarParsing.dimensionPriority("TIME"))
        assertEquals(4, RadarParsing.dimensionPriority("forecast_period"))
        assertEquals(1, RadarParsing.dimensionPriority("elevation"))
    }

    @Test fun commaSeparatedDimensionValuesAreTrimmed() {
        assertEquals(listOf("a", "b", "c"), RadarParsing.expandDimension("a, b,,c"))
        assertEquals(listOf("a", "b"), RadarParsing.expandDimension("a,b,a, b"))
        assertEquals(emptyList<String>(), RadarParsing.expandDimension(" "))
        assertEquals(listOf("unchanged"), RadarParsing.expandDimension("unchanged"))
    }

    @Test fun radarTimelineIsBoundedToAUsablePlaybackWindow() {
        assertEquals(6, MAX_RADAR_DIMENSION_VALUES)
    }

    @Test fun opaqueLabelsUseTheConfiguredBoundedWindow() {
        val frames = RadarDimension("time", null, List(MAX_RADAR_DIMENSION_VALUES) { "opaque-$it" })
        assertEquals("Nu", RadarParsing.frameLabel(frames, "opaque-0", 0))
        assertEquals("+5 min", RadarParsing.frameLabel(frames, "opaque-1", 1))
        assertEquals("+55 min", RadarParsing.frameLabel(frames, "opaque-11", 11))
    }

    @Test fun commaSeparatedDimensionValuesAreCapped() {
        val expanded = RadarParsing.expandDimension((0 until MAX_RADAR_DIMENSION_VALUES + 250).joinToString(","))

        assertEquals(MAX_RADAR_DIMENSION_VALUES, expanded.size)
        assertEquals("0", expanded.first())
        assertEquals((MAX_RADAR_DIMENSION_VALUES - 1).toString(), expanded.last())
    }

    @Test fun duplicateCommaValuesDoNotConsumeUniqueValueLimit() {
        val raw = (List(600) { "duplicate" } + (0 until MAX_RADAR_DIMENSION_VALUES).map { it.toString() })
            .joinToString(",")

        val expanded = RadarParsing.expandDimension(raw)

        assertEquals(MAX_RADAR_DIMENSION_VALUES, expanded.size)
        assertEquals("duplicate", expanded.first())
        assertEquals("0", expanded[1])
        assertEquals((MAX_RADAR_DIMENSION_VALUES - 2).toString(), expanded.last())
    }

    @Test fun temporalDimensionRangeExpandsWithStep() {
        assertEquals(
            listOf("2026-01-01T00:00:00Z", "2026-01-01T00:05:00Z", "2026-01-01T00:10:00Z"),
            RadarParsing.expandDimension("2026-01-01T00:00:00Z/2026-01-01T00:10:00Z/PT5M")
        )
        assertEquals(listOf("bad/range/PT5M"), RadarParsing.expandDimension("bad/range/PT5M"))
        assertEquals(listOf("0/10/PT0M"), RadarParsing.expandDimension("0/10/PT0M"))
    }

    @Test fun temporalRangeNearInstantMaxStopsWhenStepOverflows() {
        val start = Instant.MAX.minusSeconds(1)
        val raw = "${start}/${Instant.MAX}/PT1S"
        assertEquals(listOf(start.toString(), Instant.MAX.toString()), RadarParsing.expandDimension(raw))
    }

    @Test fun temporalRangeExpansionIsCappedToProtectAgainstOversizedMetadata() {
        val start = Instant.parse("2026-01-01T00:00:00Z")
        val end = start.plusSeconds(600)
        val expanded = RadarParsing.expandDimension("${start}/${end}/PT1S")

        assertEquals(MAX_RADAR_DIMENSION_VALUES, expanded.size)
        assertEquals(start.toString(), expanded.first())
        assertEquals(start.plusSeconds(MAX_RADAR_DIMENSION_VALUES - 1L).toString(), expanded.last())
    }

    @Test fun initialFrameUsesDefaultOrClosestToNow() {
        val defaulted = RadarDimension("time", "t2", listOf("t1", "t2", "t3"))
        assertEquals(1, RadarParsing.initialFrameIndex(defaulted, Instant.parse("2026-01-01T00:00:00Z")))
        val timed = RadarDimension("time", null, listOf("2026-01-01T00:00:00Z", "2026-01-01T00:10:00Z", "2026-01-01T00:20:00Z"))
        assertEquals(1, RadarParsing.initialFrameIndex(timed, Instant.parse("2026-01-01T00:11:00Z")))
        assertEquals(0, RadarParsing.initialFrameIndex(RadarDimension("leadtime", null, listOf("PT5M", "PT10M"))))
    }

    @Test fun initialFrameSelectionHandlesInstantsBeyondMillisecondRange() {
        val now = Instant.parse("2026-01-01T00:00:00Z")
        val dimension = RadarDimension("time", null, listOf(Instant.MAX.toString(), now.plusSeconds(60).toString(), Instant.MIN.toString()))
        assertEquals(1, RadarParsing.initialFrameIndex(dimension, now))
    }

    @Test fun frameLabelsSupportInstantsDurationsNumbersAndFallback() {
        val time = RadarDimension("time", null, listOf("a", "b"))
        val now = Instant.parse("2026-01-01T12:00:00Z")
        assertEquals("Nu", RadarParsing.frameLabel(time, "2026-01-01T12:01:00Z", 0, now, ZoneId.of("UTC")))
        assertEquals("+10 min", RadarParsing.frameLabel(time, "2026-01-01T12:10:00Z", 1, now, ZoneId.of("UTC")))
        assertEquals("11:00", RadarParsing.frameLabel(time, "2026-01-01T11:00:00Z", 0, now, ZoneId.of("UTC")))
        assertEquals("+15 min", RadarParsing.frameLabel(time, "PT15M", 0, now, ZoneId.of("UTC")))
        assertEquals("+20 min", RadarParsing.frameLabel(time, "20", 0, now, ZoneId.of("UTC")))
        assertEquals("Stap 2", RadarParsing.frameLabel(time, "opaque", 1, now, ZoneId.of("UTC")))
        val frames25 = RadarDimension("time", null, (0..24).map { it.toString() })
        assertEquals("Nu", RadarParsing.frameLabel(frames25, "opaque", 0, now, ZoneId.of("UTC")))
        assertEquals("+5 min", RadarParsing.frameLabel(frames25, "opaque", 1, now, ZoneId.of("UTC")))
    }

    @Test fun frameLabelsUseExactNowWindowAndRoundFutureMinutes() {
        val dimension = RadarDimension("time", null, emptyList())
        val now = Instant.parse("2026-01-01T12:00:00Z")

        assertEquals("Nu", RadarParsing.frameLabel(dimension, now.plusSeconds(120).toString(), 0, now, ZoneId.of("UTC")))
        assertEquals("+3 min", RadarParsing.frameLabel(dimension, now.plusSeconds(151).toString(), 0, now, ZoneId.of("UTC")))
        assertEquals("11:57", RadarParsing.frameLabel(dimension, now.minusSeconds(179).toString(), 0, now, ZoneId.of("UTC")))
    }

    @Test fun frameLabelsFormatNegativeLeadTimesWithoutDoublePlus() {
        val dimension = RadarDimension("leadtime", null, listOf("-PT10M", "-10"))
        assertEquals("-10 min", RadarParsing.frameLabel(dimension, "-PT10M", 0))
        assertEquals("-10 min", RadarParsing.frameLabel(dimension, "-10", 1))
        assertEquals("Nu", RadarParsing.frameLabel(dimension, "-PT0M", 0))
    }
    @Test fun radarInstantParsingNormalizesOffsetsAndAssumesUtcForLocalMetadata() {
        assertEquals(Instant.parse("2026-01-01T12:00:00Z"), RadarParsing.parseInstant("2026-01-01T13:00:00+01:00"))
        assertEquals(Instant.parse("2026-01-01T12:00:00Z"), RadarParsing.parseInstant("2026-01-01T12:00:00"))
        assertEquals(null, RadarParsing.parseInstant("not-a-time"))
    }

    @Test fun closestRadarFrameSelectionIsStableWhenTwoFramesAreEquidistant() {
        val now = Instant.parse("2026-01-01T12:00:00Z")
        val dimension = RadarDimension("time", null, listOf(
            "2026-01-01T11:58:00Z", "2026-01-01T12:02:00Z"
        ))
        // minBy preserves the first frame on an exact distance tie.
        assertEquals(0, RadarParsing.initialFrameIndex(dimension, now))
    }

    @Test fun radarInitialFrameFallsBackToFirstWhenTimeValuesAreUnparseable() {
        val dimension = RadarDimension("time", null, listOf("opaque-a", "opaque-b"))
        assertEquals(0, RadarParsing.initialFrameIndex(dimension, Instant.parse("2026-01-01T12:00:00Z")))
    }

    @Test fun radarFrameLabelIncludesPastBoundaryInNowWindow() {
        val dimension = RadarDimension("time", null, emptyList())
        val now = Instant.parse("2026-01-01T12:00:00Z")
        assertEquals("Nu", RadarParsing.frameLabel(dimension, now.minusSeconds(120).toString(), 0, now, ZoneId.of("UTC")))
        assertEquals("11:57", RadarParsing.frameLabel(dimension, now.minusSeconds(121).toString(), 0, now, ZoneId.of("UTC")))
    }

}
