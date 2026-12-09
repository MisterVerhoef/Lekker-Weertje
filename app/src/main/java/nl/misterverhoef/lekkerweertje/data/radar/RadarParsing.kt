package nl.misterverhoef.lekkerweertje.data.radar

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

// Keep the interactive radar timeline bounded: eagerly buffering hundreds of WMS
// timestamps serially (KNMI request pacing is ~1.1 s) makes playback unusable.
// A six-frame startup window takes roughly 5.5 seconds at current provider-safe pacing; keep initial playback responsive.
internal const val MAX_RADAR_DIMENSION_VALUES = 6
internal const val KNMI_RADAR_WMS_DATASET = "radar_forecast_2.0a"

internal object RadarParsing {
    const val preferredRealtimeStyle = "rainrate-blue-to-purple/shaded"

    fun preferredRadarLayer(layers: List<RadarLayer>): RadarLayer? =
        layers.maxByOrNull(::layerScore)?.takeIf { layerScore(it) > 0 } ?: layers.singleOrNull()

    fun layerScore(layer: RadarLayer): Int {
        val text = "${layer.name} ${layer.title}".lowercase(Locale.ROOT)
        var score = 0
        if ("precip" in text || "rain" in text || "neerslag" in text) score += 4
        if ("radar" in text) score += 3
        if ("forecast" in text || "nowcast" in text || "verwach" in text) score += 5
        if ("archive" in text || "histor" in text) score -= 8
        return score
    }

    fun dimensionPriority(name: String): Int = when (name.lowercase(Locale.ROOT)) {
        "time" -> 5
        "leadtime", "lead_time", "forecast_time", "step", "forecast_period" -> 4
        else -> 1
    }

    fun nonImageResponseError(contentType: String, body: String): String {
        val serviceException = Regex("<(?:\\w+:)?ServiceException(?:\\s[^>]*)?>(.*?)</(?:\\w+:)?ServiceException>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1)
        val exceptionText = Regex("<(?:\\w+:)?ExceptionText(?:\\s[^>]*)?>(.*?)</(?:\\w+:)?ExceptionText>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1)
        val detail = (serviceException ?: exceptionText)?.let(::xmlMessageText)
        if (!detail.isNullOrBlank()) return "KNMI WMS GetMap gaf een servicefout: ${detail.take(240)}"
        val preview = xmlMessageText(body).take(180)
        return "KNMI gaf geen kaartafbeelding terug (${contentType.ifBlank { "onbekend formaat" }})." +
            if (preview.isBlank()) "" else " $preview"
    }

    private fun xmlMessageText(raw: String): String {
        // CDATA is literal text: protect it before removing XML markup so angle
        // brackets inside a message are not mistaken for tags and discarded.
        val cdata = mutableListOf<String>()
        val protectedCdata = Regex("<!\\[CDATA\\[(.*?)\\]\\]>", RegexOption.DOT_MATCHES_ALL).replace(raw) { match ->
            val index = cdata.size
            cdata += match.groupValues[1].replace("<", "").replace(">", "")
            "\u0000CDATA$index\u0000"
        }
        val text = protectedCdata.replace(Regex("<[^>]*>"), " ")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
            .replace("&apos;", "'").replace("&#39;", "'").replace("&amp;", "&")
        val numericDecoded = Regex("&#(x[0-9a-fA-F]+|[0-9]+);").replace(text) { match ->
            val token = match.groupValues[1]
            val codePoint = runCatching {
                if (token.startsWith("x", ignoreCase = true)) token.substring(1).toInt(16) else token.toInt()
            }.getOrNull()
            if (codePoint != null && isXml10CodePoint(codePoint)) String(Character.toChars(codePoint))
            else match.value
        }
        val restoredCdata = Regex("\\u0000CDATA(\\d+)\\u0000").replace(numericDecoded) { match ->
            cdata.getOrNull(match.groupValues[1].toInt()) ?: match.value
        }
        return restoredCdata.replace(Regex("\\s+"), " ").trim()
    }
    private fun isXml10CodePoint(codePoint: Int): Boolean =
        codePoint == 0x9 || codePoint == 0xA || codePoint == 0xD ||
            codePoint in 0x20..0xD7FF || codePoint in 0xE000..0xFFFD ||
            codePoint in 0x10000..0x10FFFF

    fun httpError(operation: String, status: Int, body: String): String {
        val compact = body.replace(Regex("\\s+"), " ").trim()
        val exceptionText = Regex(
            "<(?:\\\\w+:)?(?:ServiceException|ExceptionText)(?:\\\\s[^>]*)?>(.*?)</(?:\\\\w+:)?(?:ServiceException|ExceptionText)>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(compact)?.groupValues?.get(1)
        val detail = (exceptionText?.let(::xmlMessageText)
            ?: if (compact.startsWith("<") || compact.contains("<?xml", ignoreCase = true)) xmlMessageText(compact) else compact)
            .take(240)
        return "KNMI WMS $operation HTTP $status" + if (detail.isEmpty()) "." else ": $detail"
    }

    /** Do not use sampled dimension values as implicit defaults: the parsed list may be capped. */
    fun dimensionRequestParameters(config: RadarConfig, frameIndex: Int): Map<String, String> {
        val selected = config.frames.getOrNull(frameIndex) ?: config.frames.firstOrNull()
        return buildMap {
            config.layer.dimensions.values.forEach { dimension ->
                val isTimeline = config.timeline?.name.equals(dimension.name, ignoreCase = true)
                val value = if (isTimeline) selected?.value else dimension.defaultValue
                if (!value.isNullOrBlank()) {
                    val key = if (dimension.name.equals("time", ignoreCase = true)) "TIME" else "DIM_${dimension.name}"
                    put(key, value)
                }
            }
        }
    }

    fun isInvalidDimensionValue(body: String): Boolean =
        body.contains("InvalidDimensionValue", ignoreCase = true) ||
            body.contains("Invalid dimension value", ignoreCase = true)

    fun shouldRetryWithoutDimensions(parameters: Map<String, String>, errorBody: String): Boolean {
        val hasExplicitDimensions = parameters.keys.any { it.equals("TIME", true) || it.startsWith("DIM_", true) }
        return hasExplicitDimensions && isInvalidDimensionValue(errorBody)
    }

    fun withoutWmsDimensions(parameters: Map<String, String>): Map<String, String> =
        parameters.filterKeys { key ->
            !key.equals("TIME", ignoreCase = true) && !key.startsWith("DIM_", ignoreCase = true)
        }

    fun dimensionKey(name: String): String = name.lowercase(Locale.ROOT)

    fun expandDimension(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        if (raw.contains(',')) {
            val values = mutableListOf<String>()
            val seen = mutableSetOf<String>()
            for (value in raw.splitToSequence(',').map { it.trim() }) {
                if (value.isNotEmpty() && seen.add(value)) {
                    values += value
                    if (values.size == MAX_RADAR_DIMENSION_VALUES) break
                }
            }
            return values
        }
        val parts = raw.split('/')
        if (parts.size == 3) {
            val start = parseInstant(parts[0]) ?: return listOf(raw)
            val end = parseInstant(parts[1]) ?: return listOf(raw)
            val step = runCatching { Duration.parse(parts[2]) }.getOrNull() ?: return listOf(raw)
            if (step.isZero || step.isNegative) return listOf(raw)
            val values = mutableListOf<String>()
            var current = start
            while (!current.isAfter(end) && values.size < MAX_RADAR_DIMENSION_VALUES) {
                values += current.toString()
                current = runCatching { current.plus(step) }.getOrNull() ?: break
            }
            if (values.isNotEmpty()) return values
        }
        return listOf(raw)
    }

    fun initialFrameIndex(dimension: RadarDimension, now: Instant = Instant.now()): Int {
        dimension.defaultValue?.let { default -> dimension.values.indexOf(default).takeIf { it >= 0 }?.let { return it } }
        if (dimension.name.equals("time", ignoreCase = true)) {
            val parsed = dimension.values.mapIndexedNotNull { index, value -> parseInstant(value)?.let { index to it } }
            if (parsed.isNotEmpty()) return parsed.minBy { (_, instant) -> Duration.between(now, instant).abs() }.first
        }
        return 0
    }

    fun frameLabel(dimension: RadarDimension, value: String, index: Int, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val instant = parseInstant(value)
        if (instant != null) {
            val difference = Duration.between(now, instant)
            val nowWindow = Duration.ofMinutes(2)
            if (difference >= nowWindow.negated() && difference <= nowWindow) return "Nu"
            return if (!difference.isNegative) "+${difference.plusSeconds(30).toMinutes()} min"
            else instant.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
        }
        val duration = runCatching { Duration.parse(value) }.getOrNull()
        if (duration != null) return relativeMinutesLabel(duration.toMinutes())
        val numeric = value.toLongOrNull()
        if (numeric != null) return relativeMinutesLabel(numeric)
        if (dimension.values.size >= MAX_RADAR_DIMENSION_VALUES) return if (index == 0) "Nu" else "+${index * 5} min"
        return "Stap ${index + 1}"
    }

    private fun relativeMinutesLabel(minutes: Long): String = when {
        minutes == 0L -> "Nu"
        minutes > 0 -> "+$minutes min"
        else -> "-${minutes.toString().removePrefix("-")} min"
    }

    fun parseInstant(value: String): Instant? =
        runCatching { Instant.parse(value) }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(value).toInstant(ZoneOffset.UTC) }.getOrNull()
}
