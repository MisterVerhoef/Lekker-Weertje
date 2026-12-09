package nl.misterverhoef.lekkerweertje.ui.radar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestRadarRequestTest {
    @Test fun radarStateStartsIdleSoScreenCanTriggerInitialFetch() {
        assertFalse(RadarUiState().loading)
        assertNull(RadarUiState().image)
    }

    @Test
    fun unissuedZeroRequestIsNeverCurrent() {
        val tracker = LatestRadarRequest()
        assertFalse(tracker.isCurrent(0))
    }

    @Test
    fun requestIsInvalidatedAfterSeveralSupersedingRequests() {
        val tracker = LatestRadarRequest()
        val first = tracker.begin()
        val second = tracker.begin()
        val third = tracker.begin()

        assertFalse(tracker.isCurrent(first))
        assertFalse(tracker.isCurrent(second))
        assertTrue(tracker.isCurrent(third))
    }

    @Test
    fun newerRequestInvalidatesOlderRequest() {
        val tracker = LatestRadarRequest()
        val first = tracker.begin()
        val second = tracker.begin()

        assertFalse(tracker.isCurrent(first))
        assertTrue(tracker.isCurrent(second))
    }

    @Test
    fun currentRequestRemainsValidUntilAnotherStarts() {
        val tracker = LatestRadarRequest()
        val request = tracker.begin()

        assertTrue(tracker.isCurrent(request))
        assertTrue(tracker.isCurrent(request))
    }
}
