package nl.misterverhoef.lekkerweertje.data.radar

/** Strictly distinguishes a real WMS capabilities document from arbitrary HTTP 200 bodies. */
internal object KnmiApiKeyValidation {
    fun classify(statusCode: Int, body: String): String? {
        val trimmed = body.trimStart().removePrefix("\uFEFF").trimStart()
        val isXmlCapabilities = (trimmed.contains("WMS_Capabilities", ignoreCase = true) || trimmed.contains("WMT_MS_Capabilities", ignoreCase = true)) &&
            (trimmed.startsWith("<?xml", ignoreCase = true) ||
                trimmed.startsWith("<WMS_Capabilities", ignoreCase = true) ||
                trimmed.startsWith("<WMT_MS_Capabilities", ignoreCase = true) ||
                trimmed.contains(":WMS_Capabilities", ignoreCase = true))
        return when {
            statusCode == 401 ->
                "HTTP 401: KNMI heeft de key niet geauthenticeerd. Controleer of dit de Data Platform API-key is."
            statusCode == 403 ->
                "HTTP 403: toegang geweigerd; controleer WMS- en datasetrechten."
            statusCode == 404 ->
                "HTTP 404: endpoint of dataset niet gevonden; dit bewijst niet dat de key ongeldig is."
            statusCode == 429 ->
                "HTTP 429: KNMI rate-limit bereikt. Wacht even en probeer opnieuw."
            statusCode in 500..599 ->
                "HTTP $statusCode: KNMI-service tijdelijk niet beschikbaar."
            statusCode == 400 ->
                "HTTP 400: WMS-aanvraag ongeldig; controleer endpoint en parameters."
            statusCode !in 200..299 ->
                "HTTP $statusCode: validatieaanvraag geweigerd; key niet opgeslagen."
            trimmed.contains("ServiceException", ignoreCase = true) ||
                trimmed.contains("ExceptionReport", ignoreCase = true) ->
                "KNMI retourneerde een WMS-fout; controleer key en WMS-rechten."
            isXmlCapabilities -> null
            trimmed.contains("<html", ignoreCase = true) || trimmed.contains("<!doctype html", ignoreCase = true) ->
                "KNMI gaf HTML in plaats van WMS-capabilities (mogelijk gateway/login-response). Key niet opgeslagen."
            else -> "HTTP $statusCode ontvangen, maar geen herkenbare WMS-capabilities. Key niet opgeslagen."
        }
    }
}
