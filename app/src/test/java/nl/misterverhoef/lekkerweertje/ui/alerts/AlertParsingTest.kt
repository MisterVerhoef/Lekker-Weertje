package nl.misterverhoef.lekkerweertje.ui.alerts

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertParsingTest {
    private fun alert(id: String, title: String, severity: String) = WeatherAlert(
        id, title, "", "", severity, "", "", "", "", "", "", "", "", ""
    )

    @Test fun certaintyRankingOrdersFromObservedToUnlikely() {
        assertEquals(4, AlertParsing.certaintyRank("Observed"))
        assertEquals(3, AlertParsing.certaintyRank("Likely"))
        assertEquals(2, AlertParsing.certaintyRank("Possible"))
        assertEquals(1, AlertParsing.certaintyRank("Unlikely"))
        assertEquals(0, AlertParsing.certaintyRank("Unknown"))
    }

    @Test fun severityRankingOrdersAlertsFromExtremeToMinor() {
        assertEquals(4, AlertParsing.severityRank("Extreme"))
        assertEquals(3, AlertParsing.severityRank("SEVERE"))
        assertEquals(2, AlertParsing.severityRank("Moderate"))
        assertEquals(1, AlertParsing.severityRank("Minor"))
        assertEquals(0, AlertParsing.severityRank("Unknown"))
        assertEquals(0, AlertParsing.severityRank("n/a"))
    }

    @Test fun filteringRemovesBlankTitlesAndUnknownSeverity() {
        val result = AlertParsing.filterAndSort(listOf(
            alert("1", "Wind", "Severe"), alert("2", " ", "Moderate"),
            alert("3", "Fog", "Unknown"), alert("blank-severity", "Malformed", " "), alert("invalid-severity", "Unsupported", "n/a"), alert("4", "Rain", "Minor")
        ))
        assertEquals(listOf("1", "4"), result.map { it.id })
    }

    @Test fun filteringRemovesExpiredAlertsButKeepsFutureAndUnparseableExpiry() {
        val now = java.time.Instant.parse("2026-11-28T12:00:00Z").toEpochMilli()
        val result = AlertParsing.filterAndSort(listOf(
            alert("past", "Past", "Extreme").copy(expires = "2026-11-28T11:59:59Z"),
            alert("boundary", "At expiry", "Severe").copy(expires = "2026-11-28T12:00:00Z"),
            alert("future", "Future", "Moderate").copy(expires = "2026-11-28T12:00:01Z"),
            alert("offset", "Offset", "Minor").copy(expires = "2026-11-28T13:30:00+01:00"),
            alert("invalid", "Unknown expiry", "Minor").copy(expires = "not-a-timestamp"),
            alert("missing", "No expiry", "Minor")
        ), now)
        assertEquals(setOf("future", "offset", "missing", "invalid"), result.map { it.id }.toSet())
    }

    @Test fun duplicateIdsAreRemovedAndSeveritySortIsDescending() {
        val result = AlertParsing.filterAndSort(listOf(
            alert("minor", "Minor warning", "Minor"), alert("extreme", "Extreme warning", "Extreme"),
            alert("extreme", "Duplicate", "Severe"), alert("moderate", "Moderate warning", "Moderate")
        ))
        assertEquals(listOf("extreme", "moderate", "minor"), result.map { it.id })
        assertEquals("Extreme warning", result.first().title)
    }

    @Test fun blankIdentifiersDoNotCollapseUnrelatedAlerts() {
        val result = AlertParsing.filterAndSort(listOf(
            alert("", "Wind warning", "Severe"),
            alert("  ", "Rain warning", "Moderate"),
            alert("", "Wind warning", "Severe")
        ))
        assertEquals(listOf("Wind warning", "Rain warning"), result.map { it.title })
    }

    @Test fun fallbackDeduplicationKeepsMatchingAlertsFromDifferentCountries() {
        val netherlands = alert("", "Wind warning", "Severe").copy(
            event = "Wind", area = "Border region", expires = "2026-12-02T12:00:00Z", countryCode = "NL"
        )
        val belgium = netherlands.copy(countryCode = "BE")

        val fixedNow = java.time.Instant.parse("2026-12-02T11:00:00Z").toEpochMilli()
        val result = AlertParsing.filterAndSort(listOf(netherlands, belgium), fixedNow)

        assertEquals(setOf("NL", "BE"), result.map { it.countryCode }.toSet())
    }

    @Test fun fallbackDeduplicationUsesStructuredFieldsInsteadOfDelimiterJoinedText() {
        val first = alert("", "Wind|rain", "Severe").copy(
            event = "warning", area = "Utrecht", expires = "2026-12-02T12:00:00Z"
        )
        val second = alert("", "Wind", "Severe").copy(
            event = "rain|warning", area = "Utrecht", expires = "2026-12-02T12:00:00Z"
        )

        val fixedNow = java.time.Instant.parse("2026-12-02T11:00:00Z").toEpochMilli()
        assertEquals(2, AlertParsing.filterAndSort(listOf(first, second), fixedNow).size)
    }

    @Test fun identifiersAreTrimmedForDeduplication() {
        val result = AlertParsing.filterAndSort(listOf(
            alert("id-1", "Original", "Severe"),
            alert(" id-1 ", "Duplicate", "Extreme")
        ))
        assertEquals(1, result.size)
        assertEquals("Original", result.single().title)
    }

    @Test fun duplicateIdentifiersAreScopedToCountry() {
        val netherlands = alert("shared-id", "Wind warning", "Severe").copy(countryCode = "NL")
        val duplicateNetherlands = netherlands.copy(title = "Duplicate copy")
        val belgium = netherlands.copy(countryCode = "BE")

        val result = AlertParsing.filterAndSort(listOf(netherlands, duplicateNetherlands, belgium))

        assertEquals(2, result.size)
        assertEquals(setOf("NL", "BE"), result.map { it.countryCode }.toSet())
    }

    @Test fun alertsWithEqualSeverityAreOrderedByUrgency() {
        val result = listOf(
            alert("future", "Future", "Severe").copy(urgency = "Future"),
            alert("immediate", "Immediate", "Severe").copy(urgency = "Immediate"),
            alert("expected", "Expected", "Severe").copy(urgency = "Expected"),
            alert("unknown", "Unknown urgency", "Severe").copy(urgency = "Unknown")
        )
        assertEquals(listOf("immediate", "expected", "future", "unknown"), AlertParsing.filterAndSort(result).map { it.id })
    }

    @Test fun equalSeverityAndUrgencyAlertsAreOrderedByCertainty() {
        val alerts = listOf(
            alert("possible", "Possible", "Severe").copy(urgency = "Expected", certainty = "Possible"),
            alert("observed", "Observed", "Severe").copy(urgency = "Expected", certainty = "Observed"),
            alert("likely", "Likely", "Severe").copy(urgency = "Expected", certainty = "Likely"),
            alert("unknown", "Unknown certainty", "Severe").copy(urgency = "Expected", certainty = "Unknown")
        )
        assertEquals(listOf("observed", "likely", "possible", "unknown"), AlertParsing.filterAndSort(alerts).map { it.id })
    }

    @Test fun equalSeverityUrgencyAndCertaintyAreOrderedByNewestSentTimeAcrossCountries() {
        val alerts = listOf(
            alert("old", "Older alert", "Severe").copy(urgency = "Expected", certainty = "Likely", sent = "2026-11-28T08:00:00Z", countryCode = "NL"),
            alert("unknown", "Unknown time", "Severe").copy(urgency = "Expected", certainty = "Likely", sent = "not-a-date", countryCode = "BE"),
            alert("new", "Newest alert", "Severe").copy(urgency = "Expected", certainty = "Likely", sent = "2026-11-28T10:30:00+01:00", countryCode = "DE"),
            alert("middle", "Middle alert", "Severe").copy(urgency = "Expected", certainty = "Likely", sent = "2026-11-28T09:00:00Z", countryCode = "BE")
        )
        assertEquals(listOf("new", "middle", "old", "unknown"), AlertParsing.filterAndSort(alerts).map { it.id })
    }

    @Test fun alertsWithSameSentTimestampUseDeterministicTieBreakers() {
        val alerts = listOf(
            alert("z-id", "Zulu warning", "Severe").copy(urgency = "Expected", certainty = "Likely", sent = "2026-11-28T10:00:00Z", area = "Utrecht"),
            alert("b-id", "Alpha warning", "Severe").copy(urgency = "Expected", certainty = "Likely", sent = "2026-11-28T10:00:00Z", area = "Zeeland"),
            alert("a-id", "Alpha warning", "Severe").copy(urgency = "Expected", certainty = "Likely", sent = "2026-11-28T10:00:00Z", area = "Utrecht")
        )
        assertEquals(listOf("a-id", "b-id", "z-id"), AlertParsing.filterAndSort(alerts).map { it.id })
    }

    @Test fun alertDateTimesAreConvertedToLocalTimeAndInvalidValuesAreLabeled() {
        val amsterdam = java.time.ZoneId.of("Europe/Amsterdam")
        assertEquals("28-11-2026 13:00", formatAlertDateTime("2026-11-28T12:00:00Z", amsterdam))
        assertEquals("28-11-2026 13:00", formatAlertDateTime("2026-11-28T13:00:00+01:00", amsterdam))
        assertEquals("Onbekend", formatAlertDateTime(""))
        assertEquals("Onbekend", formatAlertDateTime("invalid", amsterdam))
    }

    @Test fun alertFeedStaleStatusUsesThirtyMinuteThresholdAndHandlesUnknownTimes() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z").toEpochMilli()
        val threshold = ALERT_FEED_STALE_AFTER_MILLIS

        assertFalse(isAlertFeedStale(java.time.Instant.ofEpochMilli(now - threshold + 1).toString(), now))
        assertTrue(isAlertFeedStale(java.time.Instant.ofEpochMilli(now - threshold).toString(), now))
        assertTrue(isAlertFeedStale("2026-12-01T11:00:00+00:00", now))
        assertFalse(isAlertFeedStale(java.time.Instant.ofEpochMilli(now + 60_000).toString(), now))
        assertTrue(isAlertFeedStale(java.time.Instant.ofEpochMilli(now + threshold + 1).toString(), now))
        assertFalse(isAlertFeedStale(null, now))
        assertFalse(isAlertFeedStale("invalid timestamp", now))
    }

    @Test fun alertSourceLinksOnlyAllowHttpsHostsWithoutCredentials() {
        assertEquals("https://alerts.example/path", safeAlertLink(" https://alerts.example/path "))
        assertEquals(null, safeAlertLink("http://alerts.example/path"))
        assertEquals(null, safeAlertLink("javascript:alert(1)"))
        assertEquals(null, safeAlertLink("https://user:pass@alerts.example/path"))
        assertEquals(null, safeAlertLink("https:///missing-host"))
        assertEquals(null, safeAlertLink("not a url"))
    }

    @Test fun alertSourceLinksNormalizeMixedCaseHttpsSchemeWithoutChangingAuthorityOrPath() {
        assertEquals("https://Alerts.Example:443/a%2Fb?x=1#section", safeAlertLink("HTTPS://Alerts.Example:443/a%2Fb?x=1#section"))
    }

    @Test fun alertSourceLinksAcceptValidExplicitPortsAndIpv6Hosts() {
        assertEquals("https://alerts.example:8443/warning", safeAlertLink("https://alerts.example:8443/warning"))
        assertEquals("https://[2001:db8::1]/warning", safeAlertLink("https://[2001:db8::1]/warning"))
    }

    @Test fun alertSourceLinksRejectMalformedAndOutOfRangePorts() {
        assertEquals(null, safeAlertLink("https://alerts.example:65536/warning"))
        assertEquals(null, safeAlertLink("https://alerts.example:-1/warning"))
        assertEquals(null, safeAlertLink("https://alerts.example:abc/warning"))
    }

    @Test fun alertSourceLinksRejectEncodedAuthorityCredentialsAndHostlessUrls() {
        assertEquals(null, safeAlertLink("https://user%40example:pass@alerts.example/warning"))
        assertEquals(null, safeAlertLink("https:///warning?host=alerts.example"))
        assertEquals(null, safeAlertLink("https://?host=alerts.example"))
    }

    @Test fun alertCountryPreferencesRejectWrongTypesAndNormalizeValidCodes() {
        val available = setOf("NL", "BE", "DE")

        assertEquals(setOf("NL"), normalizeAlertCountryCodes(null, available))
        assertEquals(setOf("NL"), normalizeAlertCountryCodes("BE", available))
        assertEquals(setOf("NL"), normalizeAlertCountryCodes(listOf("BE"), available))
        assertEquals(setOf("NL"), normalizeAlertCountryCodes(setOf("FR"), available))
        assertEquals(
            setOf("BE", "DE"),
            normalizeAlertCountryCodes(setOf<Any?>(" be ", "DE", "FR", 7), available)
        )
        assertEquals(emptySet<String>(), normalizeAlertCountryCodes(setOf("BE"), emptySet()))
    }

    @Test fun urgencyRankingIsCaseAndWhitespaceInsensitive() {
        assertEquals(AlertParsing.urgencyRank("immediate"), AlertParsing.urgencyRank(" IMMEDIATE "))
    }

    @Test fun severityRankingIsCaseAndWhitespaceInsensitive() {
        assertEquals(AlertParsing.severityRank("severe"), AlertParsing.severityRank(" SEVERE "))
    }

    @Test fun parsesAtomCapFieldsAndPrefersCapLink() {
        val feed = """
            <feed xmlns="http://www.w3.org/2005/Atom" xmlns:cap="urn:oasis:names:tc:emergency:cap:1.2">
              <entry>
                <title>Atom summary</title><cap:headline>CAP official headline</cap:headline><cap:identifier>id-123</cap:identifier>
                <cap:event>Thunderstorms</cap:event><cap:severity>Severe</cap:severity>
                <cap:certainty>Likely</cap:certainty><cap:urgency>Expected</cap:urgency>
                <cap:areadesc>Utrecht</cap:areadesc><cap:description>Heavy rain</cap:description>
                <cap:instruction>Stay indoors</cap:instruction><cap:expires>2026-11-25T18:00:00Z</cap:expires>
                <link href="https://example.test/atom" type="text/html"/>
                <link href="https://example.test/cap" type="application/cap+xml"/>
              </entry>
            </feed>
        """.trimIndent()
        val parsed = AlertParsing.parseFeed(feed, java.time.Instant.parse("2026-11-25T17:00:00Z").toEpochMilli())
        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals("id-123", item.id)
        assertEquals("CAP official headline", item.title)
        assertEquals("Thunderstorms", item.event)
        assertEquals("Severe", item.severity)
        assertEquals("Utrecht", item.area)
        assertEquals("Heavy rain", item.description)
        assertEquals("Stay indoors", item.instruction)
        assertEquals("https://example.test/cap", item.link)
    }

    @Test fun parserExcludesExpiredEntriesAndRetainsEntriesWithoutReadableExpiry() {
        val feed = """
          <feed xmlns="http://www.w3.org/2005/Atom" xmlns:cap="urn:cap">
            <entry><title>Expired</title><cap:identifier>old</cap:identifier><cap:severity>Severe</cap:severity><cap:expires>2026-11-28T11:00:00Z</cap:expires></entry>
            <entry><title>Active</title><cap:identifier>new</cap:identifier><cap:severity>Moderate</cap:severity><cap:expires>2026-11-28T13:00:00Z</cap:expires></entry>
            <entry><title>Unknown expiry</title><cap:identifier>unknown</cap:identifier><cap:severity>Minor</cap:severity><cap:expires>invalid</cap:expires></entry>
          </feed>
        """.trimIndent()
        val now = java.time.Instant.parse("2026-11-28T12:00:00Z").toEpochMilli()
        assertEquals(listOf("new", "unknown"), AlertParsing.parseFeed(feed, now).map { it.id })
    }

    @Test fun parserSkipsInvalidEntriesAndDeduplicates() {
        val feed = """
          <feed xmlns="http://www.w3.org/2005/Atom" xmlns:cap="urn:cap">
            <entry><title>Valid</title><cap:identifier>x</cap:identifier><cap:severity>Moderate</cap:severity></entry>
            <entry><title> </title><cap:severity>Severe</cap:severity></entry>
            <entry><title>Unknown</title><cap:severity>Unknown</cap:severity></entry>
            <entry><title>Duplicate</title><cap:identifier>x</cap:identifier><cap:severity>Extreme</cap:severity></entry>
          </feed>
        """.trimIndent()
        val parsed = AlertParsing.parseFeed(feed)
        assertEquals(listOf("x"), parsed.map { it.id })
        assertEquals("Valid", parsed.single().title)
    }

    @Test fun rejectsDoctypeAndExternalEntityDeclarations() {
        val malicious = """<!DOCTYPE feed [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><feed><entry><title>&xxe;</title></entry></feed>"""
        try {
            AlertParsing.parseFeed(malicious)
            assertTrue("Expected unsafe XML to be rejected", false)
        } catch (_: Exception) {
            // Secure parser rejects the DOCTYPE.
        }
    }

    @Test fun alertParsingAndRankingAreIndependentOfDefaultLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))

            assertEquals(4, AlertParsing.urgencyRank("IMMEDIATE"))
            assertEquals(4, AlertParsing.certaintyRank("OBSERVED"))
            assertEquals(3, AlertParsing.severityRank("SEVERE"))
            assertEquals("SEVERE", AlertParsing.severityLabel("severe"))
            assertEquals("MINOR", AlertParsing.severityLabel(" minor "))

            val feed = """
                <feed xmlns="http://www.w3.org/2005/Atom" xmlns:CAP="urn:oasis:names:tc:emergency:cap:1.2">
                  <entry>
                    <title>Wind warning</title>
                    <CAP:IDENTIFIER>locale-warning</CAP:IDENTIFIER>
                    <CAP:SEVERITY>SEVERE</CAP:SEVERITY>
                    <CAP:URGENCY>IMMEDIATE</CAP:URGENCY>
                    <CAP:CERTAINTY>OBSERVED</CAP:CERTAINTY>
                  </entry>
                </feed>
            """.trimIndent()

            val parsed = AlertParsing.parseFeed(feed)
            assertEquals(listOf("locale-warning"), parsed.map { it.id })
            assertEquals("SEVERE", parsed.single().severity)
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun partialFeedRefreshKeepsLastKnownAlertsOnlyForFailedCountries() {
        val existing = listOf(
            alert("old-nl", "Old Netherlands warning", "Severe").copy(countryCode = "NL"),
            alert("old-be", "Old Belgium warning", "Moderate").copy(countryCode = "BE"),
            alert("old-de", "Old Germany warning", "Minor").copy(countryCode = "DE")
        )
        val fresh = listOf(
            alert("new-nl", "New Netherlands warning", "Extreme").copy(countryCode = "NL")
        )

        val merged = mergeAlertFeedResults(existing, fresh, setOf(" be "))

        assertEquals(setOf("new-nl", "old-be"), merged.map { it.id }.toSet())
    }

    @Test fun successfulEmptyFeedRemovesItsPreviousAlerts() {
        val existing = listOf(
            alert("old-nl", "Old Netherlands warning", "Severe").copy(countryCode = "NL")
        )

        assertTrue(mergeAlertFeedResults(existing, emptyList(), emptySet()).isEmpty())
    }

    @Test fun partialFeedRefreshDoesNotRetainExpiredCachedAlerts() {
        val now = java.time.Instant.parse("2026-12-02T12:00:00Z").toEpochMilli()
        val existing = listOf(
            alert("expired-be", "Expired Belgium warning", "Severe").copy(
                countryCode = "BE",
                expires = "2026-12-02T11:59:59Z"
            ),
            alert("active-be", "Active Belgium warning", "Moderate").copy(
                countryCode = "BE",
                expires = "2026-12-02T12:00:01Z"
            )
        )

        val merged = mergeAlertFeedResults(existing, emptyList(), setOf("BE"), now)

        assertEquals(listOf("active-be"), merged.map { it.id })
    }


    @Test fun completeFeedFailurePreservesLastKnownAlerts() {
        val existing = listOf(
            alert("old-nl", "Old Netherlands warning", "Severe").copy(countryCode = "NL"),
            alert("old-be", "Old Belgium warning", "Moderate").copy(countryCode = "BE")
        )

        val merged = mergeAlertFeedResults(existing, emptyList(), setOf("NL", "BE"))

        assertEquals(setOf("old-nl", "old-be"), merged.map { it.id }.toSet())
    }


    @Test fun alertCountryPreferenceNormalizationIsIndependentOfDefaultLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))

            assertEquals(
                setOf("IN", "NL"),
                normalizeAlertCountryCodes(setOf(" in ", "nl"), setOf("IN", "NL", "BE"))
            )
        } finally {
            Locale.setDefault(previous)
        }
    }


    @Test fun alertCountryPreferencesTrimNormalizeAndDeduplicateCodes() {
        val normalized = normalizeAlertCountryCodes(
            setOf(" nl ", "NL", " be ", "BE", "FR"),
            setOf("NL", "BE", "DE")
        )

        assertEquals(setOf("NL", "BE"), normalized)
    }



    @Test fun failedFeedCacheAndFreshFeedWithSharedIdentifierRemainCountryScoped() {
        val cachedNl = alert("shared", "Cached Netherlands", "Severe").copy(countryCode = "NL")
        val freshBe = alert("shared", "Fresh Belgium", "Moderate").copy(countryCode = "BE")

        val merged = mergeAlertFeedResults(listOf(cachedNl), listOf(freshBe), setOf("NL"))

        assertEquals(setOf("NL", "BE"), merged.map { it.countryCode }.toSet())
        assertEquals(setOf("Cached Netherlands", "Fresh Belgium"), merged.map { it.title }.toSet())
    }

    @Test fun freshAlertWinsOverCachedDuplicateWhenCountryRefreshHasNewData() {
        val cached = alert("same-id", "Old cached title", "Moderate").copy(countryCode = "NL")
        val fresh = alert("same-id", "Updated feed title", "Severe").copy(countryCode = "NL")

        val merged = mergeAlertFeedResults(listOf(cached), listOf(fresh), setOf("NL"))

        assertEquals(1, merged.size)
        assertEquals("Updated feed title", merged.single().title)
        assertEquals("Severe", merged.single().severity)
    }

    @Test fun failedCountryCacheMatchingIsCaseInsensitiveAndWhitespaceTolerant() {
        val cached = alert("cached", "Cached warning", "Severe").copy(countryCode = " nl ")
        val merged = mergeAlertFeedResults(listOf(cached), emptyList(), setOf(" NL "))

        assertEquals(listOf("Cached warning"), merged.map { it.title })
    }

    @Test fun parserFallsBackToAtomTitleWhenCapHeadlineIsMissingOrBlank() {
        val feed = """
            <feed xmlns="http://www.w3.org/2005/Atom" xmlns:cap="urn:cap">
              <entry><title>Atom fallback</title><cap:headline> </cap:headline><cap:severity>Moderate</cap:severity></entry>
              <entry><title>Atom only</title><cap:severity>Minor</cap:severity></entry>
            </feed>
        """.trimIndent()
        assertEquals(listOf("Atom fallback", "Atom only"), AlertParsing.parseFeed(feed).map { it.title })
    }

    @Test fun parserReturnsEmptyListForValidFeedWithoutEntries() {
        assertTrue(AlertParsing.parseFeed("""<feed xmlns="http://www.w3.org/2005/Atom"></feed>""").isEmpty())
    }

    @Test fun parserAcceptsCapFieldsWithArbitraryNamespacePrefix() {
        val feed = """<feed xmlns="http://www.w3.org/2005/Atom" xmlns:warning="urn:cap"><entry><title>Fallback</title><warning:headline>Prefixed CAP</warning:headline><warning:severity>Severe</warning:severity></entry></feed>"""
        assertEquals("Prefixed CAP", AlertParsing.parseFeed(feed).single().title)
    }

    @Test fun parserDoesNotResolveExternalEntities() {
        val feed = """<!DOCTYPE feed [<!ENTITY xxe SYSTEM "file:///etc/hosts">]><feed xmlns="http://www.w3.org/2005/Atom"><entry><title>&xxe;</title><severity>Severe</severity></entry></feed>"""
        try {
            val parsed = AlertParsing.parseFeed(feed)
            assertTrue("External entity content must not be exposed", parsed.none { it.title.contains("localhost") || it.title.contains("127.0.0.1") })
        } catch (_: org.xml.sax.SAXException) { /* DOCTYPE rejection is also safe. */ }
    }
    @Test fun parserRejectsMalformedXmlRatherThanReturningPartialAlerts() {
        try {
            AlertParsing.parseFeed("""<feed><entry><title>Broken</title></feed>""")
            assertTrue("Expected malformed XML to fail", false)
        } catch (_: org.xml.sax.SAXException) {
            // Invalid XML must be surfaced to the repository as a feed failure.
        }
    }

    @Test fun alertSourceLinksAcceptHttpsWithPortQueryAndFragment() {
        assertEquals(
            "https://alerts.example:8443/warning?id=7#details",
            safeAlertLink("HTTPS://alerts.example:8443/warning?id=7#details")
        )
    }

    @Test fun alertSourceLinksRejectProtocolRelativeAndCredentialLikeHosts() {
        assertEquals(null, safeAlertLink("//alerts.example/warning"))
        assertEquals(null, safeAlertLink("https://alerts.example@evil.example/warning"))
    }

    @Test fun alertFeedFutureClockSkewBoundaryIsInclusive() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z").toEpochMilli()
        val tolerated = java.time.Instant.ofEpochMilli(now + ALERT_FEED_CLOCK_SKEW_TOLERANCE_MILLIS).toString()
        val beyond = java.time.Instant.ofEpochMilli(now + ALERT_FEED_CLOCK_SKEW_TOLERANCE_MILLIS + 1).toString()

        assertFalse(isAlertFeedStale(tolerated, now))
        assertTrue(isAlertFeedStale(beyond, now))
    }


    @Test fun alertSourceLinksRejectEncodedCredentialsAndUnicodeHostAmbiguity() {
        assertEquals(null, safeAlertLink("https://user%3Asecret@alerts.example/warning"))
        assertEquals(null, safeAlertLink("https://münich.example/warning"))
    }

    @Test fun alertSourceLinksTrimWhitespaceAndNormalizeMixedCaseScheme() {
        assertEquals(
            "https://alerts.example/warning",
            safeAlertLink("  HtTpS://alerts.example/warning  ")
        )
    }

    @Test fun alertSourceLinksRejectUnsupportedAndMalformedPorts() {
        assertEquals(null, safeAlertLink("ftp://alerts.example/warning"))
        assertEquals(null, safeAlertLink("https://alerts.example:not-a-port/warning"))
        assertEquals(null, safeAlertLink("https://alerts.example:99999/warning"))
    }

}
