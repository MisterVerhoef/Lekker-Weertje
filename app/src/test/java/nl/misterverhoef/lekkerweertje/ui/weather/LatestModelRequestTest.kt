package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestModelRequestTest {
    @Test
    fun newerModelRefreshInvalidatesOlderRequest() {
        val tracker = LatestModelRequest()
        val first = tracker.begin()
        val second = tracker.begin()

        assertFalse(tracker.isCurrent(first))
        assertTrue(tracker.isCurrent(second))
    }

    @Test
    fun invalidatingLocationRefreshMakesPreviousModelRequestStale() {
        val tracker = LatestModelRequest()
        val previousLocationRequest = tracker.begin()

        tracker.invalidate()

        assertFalse(tracker.isCurrent(previousLocationRequest))
    }

    @Test
    fun currentModelRefreshRemainsValidUntilAnotherBegins() {
        val tracker = LatestModelRequest()
        val request = tracker.begin()

        assertTrue(tracker.isCurrent(request))
        assertTrue(tracker.isCurrent(request))
    }

    @Test
    fun rapidRefreshesKeepOnlyMostRecentRequestCurrent() {
        val tracker = LatestModelRequest()
        val first = tracker.begin()
        val second = tracker.begin()
        val third = tracker.begin()

        assertFalse(tracker.isCurrent(first))
        assertFalse(tracker.isCurrent(second))
        assertTrue(tracker.isCurrent(third))
    }
}
