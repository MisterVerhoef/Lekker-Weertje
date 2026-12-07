package nl.misterverhoef.lekkerweertje.ui.alerts

import java.net.URI
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException

private fun DocumentBuilderFactory.setFeatureIfSupported(name: String, value: Boolean) {
    runCatching { setFeature(name, value) }
}

private fun parseAlertInstant(raw: String): Instant? {
    val value = raw.trim().takeIf { it.isNotEmpty() } ?: return null
    return runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
}

internal const val ALERT_FEED_STALE_AFTER_MILLIS = 30 * 60 * 1000L
internal const val ALERT_FEED_CLOCK_SKEW_TOLERANCE_MILLIS = ALERT_FEED_STALE_AFTER_MILLIS

/** Normalizes the persisted country selection without trusting its SharedPreferences type. */
internal fun normalizeAlertCountryCodes(
    value: Any?,
    availableCodes: Set<String>,
    fallbackCode: String = "NL"
): Set<String> {
    val normalizedAvailable = availableCodes
        .map { it.trim().uppercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .toSet()
    val stored = (value as? Set<*>)
        ?.filterIsInstance<String>()
        ?.map { it.trim().uppercase(Locale.ROOT) }
        ?.filter { it in normalizedAvailable }
        ?.toSet()
        .orEmpty()
    return stored.ifEmpty {
        fallbackCode.trim().uppercase(Locale.ROOT)
            .takeIf { it in normalizedAvailable }
            ?.let(::setOf)
            .orEmpty()
    }
}

internal fun isAlertFeedStale(refreshed: String?, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val refreshedMillis = refreshed?.let(::parseAlertInstant)
        ?.let { runCatching { it.toEpochMilli() }.getOrNull() } ?: return false
    // A clock correction can move the device time behind the last successful refresh.
    // Treat a timestamp more than one stale window in the future as potentially outdated,
    // while tolerating small clock skew.
    val futureDelta = runCatching { Math.subtractExact(refreshedMillis, nowMillis) }.getOrDefault(Long.MAX_VALUE)
    if (futureDelta > ALERT_FEED_CLOCK_SKEW_TOLERANCE_MILLIS) return true
    if (futureDelta > 0L) return false
    val elapsed = runCatching { Math.subtractExact(nowMillis, refreshedMillis) }.getOrDefault(Long.MAX_VALUE)
    return elapsed >= ALERT_FEED_STALE_AFTER_MILLIS
}

internal fun formatAlertDateTime(raw: String, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val instant = parseAlertInstant(raw) ?: return "Onbekend"
    return instant.atZone(zoneId).format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"))
}

internal fun safeAlertLink(raw: String): String? {
    val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank() || uri.userInfo != null || uri.port > 65535) {
        return null
    }
    // URI preserves caller scheme casing; normalize it for stable links.
    val ascii = uri.toASCIIString()
    return ascii.replaceFirst(Regex("^https://", RegexOption.IGNORE_CASE), "https://")
}

private data class AlertDeduplicationKey(
    val identifier: String? = null,
    val title: String? = null,
    val event: String? = null,
    val area: String? = null,
    val expires: String? = null,
    val countryCode: String? = null
)

internal object AlertParsing {
    fun urgencyRank(urgency: String): Int = when (urgency.trim().lowercase(Locale.ROOT)) {
        "immediate" -> 4
        "expected" -> 3
        "future" -> 2
        "past" -> 1
        else -> 0
    }

    fun certaintyRank(certainty: String): Int = when (certainty.trim().lowercase(Locale.ROOT)) {
        "observed" -> 4
        "likely" -> 3
        "possible" -> 2
        "unlikely" -> 1
        else -> 0
    }

    fun severityRank(severity: String): Int = when (severity.trim().lowercase(Locale.ROOT)) {
        "extreme" -> 4
        "severe" -> 3
        "moderate" -> 2
        "minor" -> 1
        else -> 0
    }

    /** Uses locale-independent casing for the severity label shown in the UI. */
    fun severityLabel(severity: String): String = severity.trim().uppercase(Locale.ROOT)

    fun filterAndSort(alerts: List<WeatherAlert>, nowMillis: Long = System.currentTimeMillis()): List<WeatherAlert> {
        val now = Instant.ofEpochMilli(nowMillis)
        return alerts.filter {
            it.title.isNotBlank() &&
                severityRank(it.severity) > 0 &&
                !isExpired(it.expires, now)
        }
            .distinctBy { alert ->
                val identifier = alert.id.trim().takeIf { it.isNotEmpty() }
                if (identifier != null) {
                    AlertDeduplicationKey(
                        identifier = identifier,
                        countryCode = alert.countryCode.trim().uppercase(Locale.ROOT)
                    )
                } else {
                    AlertDeduplicationKey(
                        title = alert.title.trim(),
                        event = alert.event.trim(),
                        area = alert.area.trim(),
                        expires = alert.expires.trim(),
                        countryCode = alert.countryCode.trim().uppercase(java.util.Locale.ROOT)
                    )
                }
            }
                        .sortedWith(compareByDescending<WeatherAlert> { severityRank(it.severity) }
                .thenByDescending { urgencyRank(it.urgency) }
                .thenByDescending { certaintyRank(it.certainty) }
                .thenByDescending { sentTimestamp(it.sent) }
                .thenBy { it.title.trim().lowercase(Locale.ROOT) }
                .thenBy { it.area.trim().lowercase(Locale.ROOT) }
                .thenBy { it.id.trim() })
    }

    private fun sentTimestamp(sent: String): Long {
        val value = sent.trim().takeIf { it.isNotEmpty() } ?: return Long.MIN_VALUE
        return runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
            ?: Long.MIN_VALUE
    }

    private fun isExpired(expires: String, now: Instant): Boolean {
        val value = expires.trim().takeIf { it.isNotEmpty() } ?: return false
        val expiry = runCatching { Instant.parse(value) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: return false // Keep alerts when the feed's expiry value cannot be understood.
        return !expiry.isAfter(now)
    }

    /** Parses Atom entries containing CAP fields. External entities and DTDs are disabled. */
    fun parseFeed(xml: String, nowMillis: Long = System.currentTimeMillis()): List<WeatherAlert> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeatureIfSupported(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true)
            // Android's XML parser varies by API/provider. Unsupported optional
            // hardening features must not abort parsing an otherwise valid feed.
            setFeatureIfSupported("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeatureIfSupported("http://xml.org/sax/features/external-general-entities", false)
            setFeatureIfSupported("http://xml.org/sax/features/external-parameter-entities", false)
            setFeatureIfSupported("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            runCatching { setXIncludeAware(false) }
            runCatching { isExpandEntityReferences = false }
        }
        val builder = factory.newDocumentBuilder().apply {
            // Defense in depth: never fetch external entities while parsing feeds.
            setEntityResolver { _, systemId ->
                if (!systemId.isNullOrBlank()) throw SAXException("External XML entity blocked")
                InputSource(java.io.StringReader(""))
            }
        }
        val document = builder.parse(InputSource(java.io.StringReader(xml)))
        val entries = document.getElementsByTagNameNS("*", "entry")
        val alerts = mutableListOf<WeatherAlert>()
        for (i in 0 until entries.length) {
            val entry = entries.item(i) as? Element ?: continue
            val fields = mutableMapOf<String, String>()
            var link = ""
            val descendants = entry.getElementsByTagName("*")
            for (j in 0 until descendants.length) {
                val element = descendants.item(j) as? Element ?: continue
                val name = (element.localName ?: element.tagName.substringAfter(':')).lowercase(Locale.ROOT)
                if (name == "link") {
                    val href = element.getAttribute("href")
                    val type = element.getAttribute("type")
                    if (href.isNotBlank() && (type.contains("cap+xml", ignoreCase = true) || link.isBlank())) link = href
                } else {
                    val text = element.textContent?.trim().orEmpty()
                    if (text.isNotBlank() && name !in setOf("entry", "feed")) {
                        fields[name] = (fields[name].orEmpty() + " " + text).trim()
                    }
                }
            }
            val title = fields["headline"]?.takeIf { it.isNotBlank() } ?: fields["title"].orEmpty()
            val severity = fields["severity"].orEmpty()
            if (title.isNotBlank() && severityRank(severity) > 0) {
                alerts += WeatherAlert(
                    fields["identifier"] ?: title, title, fields["event"].orEmpty(),
                    fields["areadesc"].orEmpty(), severity, fields["certainty"].orEmpty(),
                    fields["urgency"].orEmpty(), fields["sent"].orEmpty(),
                    fields["effective"].orEmpty(), fields["onset"].orEmpty(),
                    fields["expires"].orEmpty(), fields["description"].orEmpty(),
                    fields["instruction"].orEmpty(), link
                )
            }
        }
        return filterAndSort(alerts, nowMillis)
    }
}


/** Keeps the last known alerts for countries whose feed failed during a partial refresh. */
internal fun mergeAlertFeedResults(
    existing: List<WeatherAlert>,
    fresh: List<WeatherAlert>,
    failedCountryCodes: Set<String>,
    nowMillis: Long = System.currentTimeMillis()
): List<WeatherAlert> {
    val failedCodes = failedCountryCodes
        .map { it.trim().uppercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .toSet()
    val retained = existing.filter {
        it.countryCode.trim().uppercase(Locale.ROOT) in failedCodes
    }
    return AlertParsing.filterAndSort(fresh + retained, nowMillis)
}
