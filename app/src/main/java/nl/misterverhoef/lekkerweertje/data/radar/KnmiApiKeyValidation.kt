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
            statusCode == 401 || statusCode == 403 ->
                "KNMI weigert deze key (HTTP $statusCode). Controleer of dit een WMS-key is."
            statusCode !in 200..299 ->
                "KNMI-validatie mislukt: HTTP $statusCode."
            trimmed.contains("ServiceException", ignoreCase = true) ||
                trimmed.contains("ExceptionReport", ignoreCase = true) ->
                "KNMI retourneerde een WMS-fout; controleer key en WMS-rechten."
            isXmlCapabilities -> null
            else -> "KNMI antwoordde onverwacht. Key niet opgeslagen."
        }
    }
}
