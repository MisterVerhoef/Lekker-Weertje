package nl.misterverhoef.lekkerweertje.data.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KnmiApiKeyValidationTest {
    @Test fun acceptsActualCapabilitiesXml() {
        assertNull(KnmiApiKeyValidation.classify(200, "<?xml version=\"1.0\"?><WMS_Capabilities version=\"1.3.0\"><Capability/></WMS_Capabilities>"))
    }

    @Test fun acceptsWms111CapabilitiesRoot() {
        assertNull(KnmiApiKeyValidation.classify(200, """<?xml version="1.0"?><WMT_MS_Capabilities version="1.1.1"><Capability/></WMT_MS_Capabilities>"""))
    }

    @Test fun acceptsNamespacedCapabilitiesXml() {
        assertNull(KnmiApiKeyValidation.classify(200, "<?xml version=\"1.0\"?><wms:WMS_Capabilities><wms:Capability/></wms:WMS_Capabilities>"))
    }

    @Test fun distinguishesNotFoundRateLimitAndServerErrors() {
        assertEquals("HTTP 404: endpoint of dataset niet gevonden; dit bewijst niet dat de key ongeldig is.", KnmiApiKeyValidation.classify(404, "not found"))
        assertEquals("HTTP 429: KNMI rate-limit bereikt. Wacht even en probeer opnieuw.", KnmiApiKeyValidation.classify(429, "rate limit"))
        assertEquals("HTTP 503: KNMI-service tijdelijk niet beschikbaar.", KnmiApiKeyValidation.classify(503, "maintenance"))
    }

    @Test fun rejectsUnauthorizedAndForbiddenKeys() {
        assertEquals("HTTP 401: KNMI heeft de key niet geauthenticeerd. Controleer of dit de Data Platform API-key is.", KnmiApiKeyValidation.classify(401, "unauthorized"))
        assertEquals("HTTP 403: toegang geweigerd; controleer WMS- en datasetrechten.", KnmiApiKeyValidation.classify(403, "forbidden"))
    }

    @Test fun rejectsWmsExceptionEvenWhenHttpStatusIsSuccess() {
        assertEquals("KNMI retourneerde een WMS-fout; controleer key en WMS-rechten.", KnmiApiKeyValidation.classify(200, "<ServiceExceptionReport><ServiceException>invalid key</ServiceException></ServiceExceptionReport>"))
    }

    @Test fun rejectsHtmlOrPlainTextWithCapabilitiesSubstring() {
        assertEquals("KNMI gaf HTML in plaats van WMS-capabilities (mogelijk gateway/login-response). Key niet opgeslagen.", KnmiApiKeyValidation.classify(200, "<html>WMS_Capabilities page</html>"))
        assertEquals("HTTP 200 ontvangen, maar geen herkenbare WMS-capabilities. Key niet opgeslagen.", KnmiApiKeyValidation.classify(200, "WMS_Capabilities"))
    }

    @Test fun reportsUnexpectedHttpAndMalformedResponses() {
        assertEquals("HTTP 500: KNMI-service tijdelijk niet beschikbaar.", KnmiApiKeyValidation.classify(500, "server error"))
        assertEquals("KNMI gaf HTML in plaats van WMS-capabilities (mogelijk gateway/login-response). Key niet opgeslagen.", KnmiApiKeyValidation.classify(200, "<html>login required</html>"))
    }

    @Test fun rejectsCapabilitiesMentionInsideUnrelatedXmlRoot() {
        assertEquals(
            "HTTP 200 ontvangen, maar geen herkenbare WMS-capabilities. Key niet opgeslagen.",
            KnmiApiKeyValidation.classify(200, "<?xml version=\"1.0\"?><Response><WMS_Capabilities/></Response>")
        )
    }

    @Test fun acceptsCapabilitiesRootAfterXmlDeclarationAndComment() {
        assertNull(KnmiApiKeyValidation.classify(200, "<?xml version=\"1.0\"?><!-- gateway metadata --><wms:WMS_Capabilities/>"))
    }

    @Test fun stripsLeadingWhitespaceAndBomBeforeXmlInspection() {
        assertNull(KnmiApiKeyValidation.classify(200, "\uFEFF  <?xml version=\"1.0\"?><WMS_Capabilities/>"))
    }
    @Test fun rejectsRedirectEvenWhenBodyLooksLikeCapabilities() {
        assertEquals(
            "HTTP 302: validatieaanvraag geweigerd; key niet opgeslagen.",
            KnmiApiKeyValidation.classify(302, "<WMS_Capabilities/>")
        )
    }

    @Test fun rejectsEmptySuccessfulResponseWithoutCapabilities() {
        assertEquals(
            "HTTP 204 ontvangen, maar geen herkenbare WMS-capabilities. Key niet opgeslagen.",
            KnmiApiKeyValidation.classify(204, "")
        )
    }

    @Test fun rejectsExceptionReportEvenWhenHttpStatusIsSuccess() {
        assertEquals(
            "KNMI retourneerde een WMS-fout; controleer key en WMS-rechten.",
            KnmiApiKeyValidation.classify(200, "<ExceptionReport><Exception/></ExceptionReport>")
        )
    }

    @Test fun acceptsCapabilitiesOnAnotherSuccessfulHttpStatus() {
        assertNull(KnmiApiKeyValidation.classify(201, "<WMS_Capabilities/>"))
    }

    @Test fun serverErrorTakesPrecedenceOverCapabilitiesLookingBody() {
        assertEquals(
            "HTTP 503: KNMI-service tijdelijk niet beschikbaar.",
            KnmiApiKeyValidation.classify(503, "<WMS_Capabilities/>")
        )
    }

}
