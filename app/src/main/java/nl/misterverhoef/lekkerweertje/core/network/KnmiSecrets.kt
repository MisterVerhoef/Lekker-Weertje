package nl.misterverhoef.lekkerweertje.core.network

import nl.misterverhoef.lekkerweertje.BuildConfig

/**
 * Reads optional KNMI Data Platform API keys injected via the Secrets Gradle Plugin
 * from AI Studio's Secrets panel (.env / .env.example).
 */
object KnmiSecrets {
    val edrApiKey: String
        get() = sanitize(BuildConfig.KNMI_EDR_API_KEY)

    val wmsApiKey: String
        get() = sanitize(BuildConfig.KNMI_WMS_API_KEY)

    val hasEdrKey: Boolean
        get() = edrApiKey.isNotEmpty()

    val hasWmsKey: Boolean
        get() = wmsApiKey.isNotEmpty()

    private fun sanitize(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (trimmed.endsWith("_DEFAULT_VALUE")) return ""
        if (trimmed.equals("null", ignoreCase = true)) return ""
        return trimmed
    }
}
