package nl.misterverhoef.lekkerweertje.data.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KnmiApiKeyValidationTest {
    @Test fun acceptsActualCapabilitiesXml() {
        assertNull(KnmiApiKeyValidation.classify(200, "<?xml version=\"1.0\"?><WMS_Capabilities version=\"1.3.0\"><Capability/></WMS_Capabilities>"))
    }

    @Test fun acceptsWms111CapabilitiesRoot() {\n        assertNull(KnmiApiKeyValidation.classify(200, """<?xml version="1.0"?><WMT_MS_Capabilities version="1.1.1"><Capability/></WMT_MS_Capabilities>"""))\n    }\n\n    @Test fun acceptsNamespacedCapabilitiesXml() {
        assertNull(KnmiApiKeyValidation.classify(200, "<?xml version=\"1.0\"?><wms:WMS_Capabilities><wms:Capability/></wms:WMS_Capabilities>"))
    }

    @Test fun distinguishesNotFoundRateLimitAndServerErrors() {
        assertEquals("HTTP 404: endpoint of dataset niet gevonden; dit bewijst niet dat de key ongeldig is.", KnmiApiKeyValidation.classify(404, "not found"))
        assertEquals("HTTP 429: KNMI rate-limit bereikt. Wacht even en probeer opnieuw.", KnmiApiKeyValidation.classify(429, "rate limit"))
        assertEquals("HTTP 503: KNMI-service tijdelijk niet beschikbaar.", KnmiApiKeyValidation.classify(503, "maintenance"))
    }

    @Test fun rejectsUnauthorizedAndForbiddenKeys() {
        assertEquals("KNMI weigert deze key (HTTP 401). Controleer of dit een WMS-key is.", KnmiApiKeyValidation.classify(401, "unauthorized"))
        assertEquals("KNMI weigert deze key (HTTP 403). Controleer of dit een WMS-key is.", KnmiApiKeyValidation.classify(403, "forbidden"))
    }

    @Test fun rejectsWmsExceptionEvenWhenHttpStatusIsSuccess() {
        assertEquals("KNMI retourneerde een WMS-fout; controleer key en WMS-rechten.", KnmiApiKeyValidation.classify(200, "<ServiceExceptionReport><ServiceException>invalid key</ServiceException></ServiceExceptionReport>"))
    }

    @Test fun rejectsHtmlOrPlainTextWithCapabilitiesSubstring() {
        assertEquals("KNMI antwoordde onverwacht. Key niet opgeslagen.", KnmiApiKeyValidation.classify(200, "<html>WMS_Capabilities page</html>"))
        assertEquals("KNMI antwoordde onverwacht. Key niet opgeslagen.", KnmiApiKeyValidation.classify(200, "WMS_Capabilities"))
    }

    @Test fun reportsUnexpectedHttpAndMalformedResponses() {
        assertEquals("KNMI-validatie mislukt: HTTP 500.", KnmiApiKeyValidation.classify(500, "server error"))
        assertEquals("KNMI antwoordde onverwacht. Key niet opgeslagen.", KnmiApiKeyValidation.classify(200, "<html>login required</html>"))
    }

    @Test fun stripsLeadingWhitespaceAndBomBeforeXmlInspection() {
        assertNull(KnmiApiKeyValidation.classify(200, "\uFEFF  <?xml version=\"1.0\"?><WMS_Capabilities/>"))
    }
}
