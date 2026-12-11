package nl.misterverhoef.lekkerweertje.core.network

import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import nl.misterverhoef.lekkerweertje.core.domain.AlertsSnapshot
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAlert
import okhttp3.OkHttpClient
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

data class SupportedAlertCountry(
    val isoCode: String,
    val feedSlug: String,
    val nameNl: String,
    val agencyName: String
)

interface AlertsDataProvider {
    suspend fun fetchAlertsForCountry(countryCode: String): AlertsSnapshot
    fun resolveCountry(countryCode: String): SupportedAlertCountry?
}

class MeteoAlarmClient(
    private val httpClient: OkHttpClient
) : AlertsDataProvider {

    override fun resolveCountry(countryCode: String): SupportedAlertCountry? {
        val upper = countryCode.uppercase(Locale.ROOT)
        return SUPPORTED_COUNTRIES.firstOrNull { it.isoCode == upper }
    }

    override suspend fun fetchAlertsForCountry(countryCode: String): AlertsSnapshot {
        val country = resolveCountry(countryCode)
            ?: SupportedAlertCountry(
                isoCode = countryCode.uppercase(Locale.ROOT),
                feedSlug = "",
                nameNl = countryCode.uppercase(Locale.ROOT),
                agencyName = "MeteoAlarm"
            )

        if (country.feedSlug.isBlank()) {
            return AlertsSnapshot(
                countryCode = country.isoCode,
                countryNameNl = country.nameNl,
                alerts = emptyList(),
                fetchedAtEpochMs = System.currentTimeMillis(),
                sourceName = "MeteoAlarm (land niet in Europese feedlijst)"
            )
        }

        val url = "https://feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-${country.feedSlug}"
        val xml = httpClient.getBodyString(url)
        val parsed = MeteoAlarmXmlParser.parseAtomFeed(
            xml = xml,
            countryCode = country.isoCode,
            defaultSender = country.agencyName
        )

        return AlertsSnapshot(
            countryCode = country.isoCode,
            countryNameNl = country.nameNl,
            alerts = parsed,
            fetchedAtEpochMs = System.currentTimeMillis(),
            sourceName = "MeteoAlarm · ${country.agencyName}"
        )
    }

    companion object {
        val QUICK_FILTER_CODES = listOf("NL", "BE", "DE", "FR", "LU", "GB", "ES", "IT")

        val SUPPORTED_COUNTRIES = listOf(
            SupportedAlertCountry("NL", "netherlands", "Nederland", "KNMI"),
            SupportedAlertCountry("BE", "belgium", "België", "KMI / IRM"),
            SupportedAlertCountry("DE", "germany", "Duitsland", "DWD"),
            SupportedAlertCountry("FR", "france", "Frankrijk", "Météo-France"),
            SupportedAlertCountry("LU", "luxembourg", "Luxemburg", "MeteoLux"),
            SupportedAlertCountry("GB", "united-kingdom", "Verenigd Koninkrijk", "Met Office"),
            SupportedAlertCountry("IE", "ireland", "Ierland", "Met Éireann"),
            SupportedAlertCountry("ES", "spain", "Spanje", "AEMET"),
            SupportedAlertCountry("PT", "portugal", "Portugal", "IPMA"),
            SupportedAlertCountry("IT", "italy", "Italië", "MeteoAM"),
            SupportedAlertCountry("CH", "switzerland", "Zwitserland", "MeteoSwiss"),
            SupportedAlertCountry("AT", "austria", "Oostenrijk", "GeoSphere Austria"),
            SupportedAlertCountry("DK", "denmark", "Denemarken", "DMI"),
            SupportedAlertCountry("NO", "norway", "Noorwegen", "MET Norway"),
            SupportedAlertCountry("SE", "sweden", "Zweden", "SMHI"),
            SupportedAlertCountry("FI", "finland", "Finland", "FMI"),
            SupportedAlertCountry("PL", "poland", "Polen", "IMGW"),
            SupportedAlertCountry("CZ", "czechia", "Tsjechië", "CHMI"),
            SupportedAlertCountry("SK", "slovakia", "Slowakije", "SHMU"),
            SupportedAlertCountry("HU", "hungary", "Hongarije", "HungaroMet"),
            SupportedAlertCountry("HR", "croatia", "Kroatië", "DHMZ"),
            SupportedAlertCountry("SI", "slovenia", "Slovenië", "ARSO"),
            SupportedAlertCountry("GR", "greece", "Griekenland", "HNMS"),
            SupportedAlertCountry("RO", "romania", "Roemenië", "ANM"),
            SupportedAlertCountry("BG", "bulgaria", "Bulgarije", "NIMH"),
            SupportedAlertCountry("IS", "iceland", "IJsland", "IMO"),
            SupportedAlertCountry("EE", "estonia", "Estland", "KAUR"),
            SupportedAlertCountry("LV", "latvia", "Letland", "LVGMC"),
            SupportedAlertCountry("LT", "lithuania", "Litouwen", "LHMT")
        )
    }
}

/**
 * Pure JVM + Android compatible secure XML parser for MeteoAlarm Atom/CAP feeds.
 */
object MeteoAlarmXmlParser {

    fun parseAtomFeed(
        xml: String,
        countryCode: String,
        defaultSender: String
    ): List<WeatherAlert> {
        if (xml.isBlank()) return emptyList()

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            isExpandEntityReferences = false
        }

        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val entries = doc.getElementsByTagNameNS("*", "entry")
        val result = mutableListOf<WeatherAlert>()

        for (i in 0 until entries.length) {
            val element = entries.item(i) as? Element ?: continue

            val id = childText(element, "id").ifBlank { "${countryCode}_alert_$i" }
            val title = childText(element, "title")
            val event = childText(element, "event").ifBlank { title.ifBlank { "Weerwaarschuwing" } }
            val areaDesc = childText(element, "areaDesc").ifBlank { "Regionaal" }
            val severityRaw = childText(element, "severity")
            val urgencyRaw = childText(element, "urgency")
            val summary = childText(element, "summary")
            val description = childText(element, "description").ifBlank { summary }
            val instruction = childText(element, "instruction")
            val effective = childText(element, "onset").ifBlank {
                childText(element, "effective").ifBlank { childText(element, "sent") }
            }
            val expires = childText(element, "expires")
            val sender = childText(element, "senderName").ifBlank {
                childText(element, "name").ifBlank { defaultSender }
            }
            val webLink = extractLinkHref(element)

            val severity = mapSeverity(severityRaw, title, event, description)
            // Skip purely informational / green entries from active alerts list
            if (severity == AlertSeverity.GREEN && urgencyRaw.equals("Past", ignoreCase = true)) {
                continue
            }
            if (severity == AlertSeverity.GREEN) continue

            result += WeatherAlert(
                id = id,
                countryCode = countryCode,
                title = title.ifBlank { "$event — $areaDesc" },
                eventType = translateEventHint(event),
                severity = severity,
                areaDesc = areaDesc,
                senderName = sender,
                effectiveIso = effective,
                expiresIso = expires,
                description = description.ifBlank {
                    "Officiële waarschuwing (${severity.codeLabelNl}) uitgegeven door $sender voor $areaDesc."
                },
                instruction = instruction,
                webUrl = webLink
            )
        }

        return result
            .distinctBy { "${it.eventType}_${it.areaDesc}_${it.severity}_${it.effectiveIso}" }
            .sortedByDescending { it.severity.priority }
    }

    private fun childText(parent: Element, localName: String): String {
        val list = parent.getElementsByTagNameNS("*", localName)
        for (i in 0 until list.length) {
            val node = list.item(i)
            val text = node.textContent?.trim().orEmpty()
            if (text.isNotEmpty()) return text
        }
        return ""
    }

    private fun extractLinkHref(parent: Element): String {
        val links = parent.getElementsByTagNameNS("*", "link")
        for (i in 0 until links.length) {
            val node = links.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                val rel = el.getAttribute("rel")
                val href = el.getAttribute("href")
                if (href.startsWith("http") && (rel.isBlank() || rel == "alternate")) {
                    return href
                }
            }
        }
        return ""
    }

    internal fun mapSeverity(
        capSeverity: String,
        title: String,
        event: String,
        description: String
    ): AlertSeverity {
        val combined = "$capSeverity $title $event $description".lowercase(Locale.ROOT)
        return when {
            capSeverity.equals("Extreme", ignoreCase = true) ||
                "red" in combined || "rood" in combined || "code rood" in combined -> AlertSeverity.RED
            capSeverity.equals("Severe", ignoreCase = true) ||
                "orange" in combined || "oranje" in combined || "amber" in combined -> AlertSeverity.ORANGE
            capSeverity.equals("Moderate", ignoreCase = true) ||
                "yellow" in combined || "geel" in combined -> AlertSeverity.YELLOW
            else -> AlertSeverity.GREEN
        }
    }

    private fun translateEventHint(raw: String): String {
        val clean = raw.trim()
        val lower = clean.lowercase(Locale.ROOT)
        return when {
            "thunderstorm" in lower -> "Onweer"
            "wind" in lower || "gale" in lower -> "Windstoten / Storm"
            "rain" in lower -> "Zware regen"
            "snow" in lower || "ice" in lower || "slippery" in lower -> "Sneeuw / Gladheid"
            "fog" in lower -> "Dichte mist"
            "high temperature" in lower || "heat" in lower -> "Hitte"
            "low temperature" in lower || "cold" in lower -> "Extreme kou"
            "coastal" in lower -> "Kustgevaar"
            "forest" in lower || "fire" in lower -> "Natuurbrandgevaar"
            else -> clean.replaceFirstChar { it.titlecase(Locale("nl", "NL")) }
        }
    }
}
