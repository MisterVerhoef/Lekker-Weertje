package nl.misterverhoef.lekkerweertje.core.domain

import java.text.Normalizer
import java.util.Locale

/**
 * Matches official MeteoAlarm / KNMI regional warnings (Code Geel, Oranje, Rood) strictly against
 * the user's active location (city, province/admin region, and NL coordinate fallback), so warnings
 * for other provinces (e.g. Waddengebied or Zeeland while in Gelderland) are filtered out.
 */
object OfficialAlertLocationMatcher {

    private val REGION_ALIASES: Map<String, String> = mapOf(
        // Netherlands (Dutch + English Open-Meteo / Geocoder variants)
        "noord holland" to "nl_noord_holland",
        "north holland" to "nl_noord_holland",
        "zuid holland" to "nl_zuid_holland",
        "south holland" to "nl_zuid_holland",
        "noord brabant" to "nl_noord_brabant",
        "north brabant" to "nl_noord_brabant",
        "gelderland" to "nl_gelderland",
        "utrecht" to "nl_utrecht",
        "overijssel" to "nl_overijssel",
        "drenthe" to "nl_drenthe",
        "groningen" to "nl_groningen",
        "friesland" to "nl_friesland",
        "fryslan" to "nl_friesland",
        "flevoland" to "nl_flevoland",
        "zeeland" to "nl_zeeland",
        "limburg" to "limburg",
        "limbourg" to "limburg",
        "waddeneilanden" to "nl_wadden",
        "waddengebied" to "nl_wadden",
        "waddenzee" to "nl_wadden",
        "wadden" to "nl_wadden",
        "ijsselmeergebied" to "nl_ijsselmeer",
        "ijsselmeer" to "nl_ijsselmeer",
        // Belgium
        "antwerpen" to "be_antwerpen",
        "antwerp" to "be_antwerpen",
        "anvers" to "be_antwerpen",
        "oost vlaanderen" to "be_oost_vlaanderen",
        "east flanders" to "be_oost_vlaanderen",
        "flandre orientale" to "be_oost_vlaanderen",
        "west vlaanderen" to "be_west_vlaanderen",
        "west flanders" to "be_west_vlaanderen",
        "flandre occidentale" to "be_west_vlaanderen",
        "vlaams brabant" to "be_vlaams_brabant",
        "flemish brabant" to "be_vlaams_brabant",
        "brabant flamand" to "be_vlaams_brabant",
        "waals brabant" to "be_waals_brabant",
        "walloon brabant" to "be_waals_brabant",
        "brabant wallon" to "be_waals_brabant",
        "brussel" to "be_brussel",
        "brussels" to "be_brussel",
        "bruxelles" to "be_brussel",
        "brussels capital" to "be_brussel",
        "brussels hoofdstedelijk gewest" to "be_brussel",
        "henegouwen" to "be_henegouwen",
        "hainaut" to "be_henegouwen",
        "luik" to "be_luik",
        "liege" to "be_luik",
        "namen" to "be_namen",
        "namur" to "be_namen",
        "luxemburg" to "be_luxemburg",
        "luxembourg" to "be_luxemburg",
        // Germany
        "nordrhein westfalen" to "de_nrw",
        "north rhine westphalia" to "de_nrw",
        "niedersachsen" to "de_niedersachsen",
        "lower saxony" to "de_niedersachsen",
        "bayern" to "de_bayern",
        "bavaria" to "de_bayern",
        "hessen" to "de_hessen",
        "hesse" to "de_hessen",
        "sachsen" to "de_sachsen",
        "saxony" to "de_sachsen",
        "baden wurttemberg" to "de_bw",
        "rheinland pfalz" to "de_rp",
        "rhineland palatinate" to "de_rp",
        "schleswig holstein" to "de_sh",
        "brandenburg" to "de_brandenburg",
        "mecklenburg vorpommern" to "de_mv",
        "thuringen" to "de_thuringen",
        "thuringia" to "de_thuringen",
        "sachsen anhalt" to "de_sa",
        "saxony anhalt" to "de_sa",
        "saarland" to "de_saarland",
        "berlin" to "de_berlin",
        "hamburg" to "de_hamburg",
        "bremen" to "de_bremen"
    )

    private val NATIONWIDE_TOKENS = setOf(
        "nederland",
        "netherlands",
        "heel nederland",
        "gehele land",
        "landelijk",
        "nationwide",
        "all",
        "belgie",
        "belgium",
        "deutschland",
        "germany",
        "france",
        "frankrijk",
        "regionaal"
    )

    private val WADDEN_ISLAND_NAMES = setOf(
        "texel",
        "den burg",
        "de koog",
        "vlieland",
        "oost vlieland",
        "terschelling",
        "west terschelling",
        "ameland",
        "nes",
        "ballum",
        "schiermonnikoog"
    )

    private val NL_PROVINCE_CENTROIDS: List<Triple<String, Double, Double>> = listOf(
        Triple("nl_groningen", 53.22, 6.57),
        Triple("nl_friesland", 53.16, 5.78),
        Triple("nl_drenthe", 52.86, 6.62),
        Triple("nl_overijssel", 52.44, 6.50),
        Triple("nl_flevoland", 52.53, 5.47),
        Triple("nl_gelderland", 52.05, 5.87),
        Triple("nl_utrecht", 52.09, 5.12),
        Triple("nl_noord_holland", 52.63, 4.78),
        Triple("nl_zuid_holland", 52.01, 4.49),
        Triple("nl_zeeland", 51.49, 3.85),
        Triple("nl_noord_brabant", 51.57, 5.09),
        Triple("limburg", 51.20, 5.95)
    )

    /**
     * Filters a list of official warnings to those applicable to [location].
     */
    fun filterForLocation(
        alerts: List<WeatherAlert>,
        location: SavedLocation
    ): List<WeatherAlert> {
        if (alerts.isEmpty()) return emptyList()
        val locationKeys = extractLocationKeys(location)
        return alerts.filter { alert -> matchesLocation(alert, location, locationKeys) }
    }

    /**
     * Returns a copy of [snapshot] containing only official warnings matching [location]
     * when [snapshot] belongs to [location]'s country; otherwise returns [snapshot] unchanged.
     */
    fun filterSnapshotForLocation(
        snapshot: AlertsSnapshot?,
        location: SavedLocation
    ): AlertsSnapshot? {
        if (snapshot == null) return null
        if (!snapshot.countryCode.equals(location.countryCode, ignoreCase = true)) {
            return snapshot
        }
        return snapshot.copy(alerts = filterForLocation(snapshot.alerts, location))
    }

    fun matchesLocation(alert: WeatherAlert, location: SavedLocation): Boolean {
        return matchesLocation(alert, location, extractLocationKeys(location))
    }

    /**
     * Human-readable Dutch region label for [location] (e.g. "Heukelum (Gelderland)").
     */
    fun formatLocationScopeLabel(location: SavedLocation): String {
        val region = location.adminRegion.trim().takeIf {
            it.isNotBlank() && !it.equals(location.name, ignoreCase = true)
        }
        return if (region != null) "${location.name} ($region)" else location.name
    }

    private fun matchesLocation(
        alert: WeatherAlert,
        location: SavedLocation,
        locationKeys: Set<String>
    ): Boolean {
        if (alert.countryCode.isNotBlank() &&
            location.countryCode.isNotBlank() &&
            !alert.countryCode.equals(location.countryCode, ignoreCase = true)
        ) {
            return false
        }

        val rawArea = alert.areaDesc.trim()
        if (rawArea.isBlank()) return true

        val normalizedFull = normalizeToken(rawArea)
        if (normalizedFull in NATIONWIDE_TOKENS) return true

        val areaSegments = splitAreaSegments(rawArea)
        if (areaSegments.any { it in NATIONWIDE_TOKENS }) return true

        val areaKeys = buildSet {
            add(normalizedFull)
            REGION_ALIASES[normalizedFull]?.let { add(it) }
            areaSegments.forEach { seg ->
                add(seg)
                REGION_ALIASES[seg]?.let { add(it) }
            }
        }

        return areaKeys.any { it in locationKeys }
    }

    private fun extractLocationKeys(location: SavedLocation): Set<String> {
        val keys = mutableSetOf<String>()

        val normName = normalizeToken(location.name)
        if (normName.isNotBlank()) {
            keys += normName
            REGION_ALIASES[normName]?.let { keys += it }
            if (normName in WADDEN_ISLAND_NAMES) {
                keys += "nl_wadden"
            }
        }

        val normAdmin = normalizeToken(location.adminRegion)
        if (normAdmin.isNotBlank()) {
            keys += normAdmin
            REGION_ALIASES[normAdmin]?.let { keys += it }
        } else if (location.countryCode.equals("NL", ignoreCase = true)) {
            // Coordinate fallback for Dutch locations whose adminRegion was not populated
            inferNearestDutchProvince(location.latitude, location.longitude)?.let { keys += it }
        }

        return keys
    }

    private fun splitAreaSegments(rawArea: String): List<String> {
        return rawArea
            .split(",", ";", "/", "\n", " en ", " and ", " & ")
            .map { normalizeToken(it) }
            .filter { it.isNotBlank() }
    }

    internal fun normalizeToken(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
        val ascii = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val cleaned = ascii
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
        return cleaned
            .removePrefix("provincie ")
            .removePrefix("province of ")
            .removePrefix("province ")
            .removePrefix("regio ")
            .removePrefix("region ")
            .removePrefix("gemeente ")
            .removePrefix("land ")
            .trim()
    }

    private fun inferNearestDutchProvince(lat: Double, lon: Double): String? {
        if (lat !in 50.7..53.6 || lon !in 3.2..7.3) return null
        return NL_PROVINCE_CENTROIDS.minByOrNull { (_, pLat, pLon) ->
            val dLat = lat - pLat
            val dLon = (lon - pLon) * 0.62 // cos(~52 deg)
            dLat * dLat + dLon * dLon
        }?.first
    }
}
