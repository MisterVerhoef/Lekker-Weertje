package nl.misterverhoef.lekkerweertje.ui.locations

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestLocationSearchRequestTest {
    @Test
    fun newerSearchInvalidatesOlderRequest() {
        val tracker = LatestLocationSearchRequest()
        val first = tracker.begin()
        val second = tracker.begin()

        assertFalse(tracker.isCurrent(first))
        assertTrue(tracker.isCurrent(second))
    }

    @Test
    fun currentSearchRemainsValidUntilAnotherBegins() {
        val tracker = LatestLocationSearchRequest()
        val request = tracker.begin()

        assertTrue(tracker.isCurrent(request))
        assertTrue(tracker.isCurrent(request))
    }

    @Test
    fun submittingShortQueryAlsoInvalidatesPendingSearch() {
        val tracker = LatestLocationSearchRequest()
        val pending = tracker.begin()
        val shortQuery = tracker.begin()

        assertFalse(tracker.isCurrent(pending))
        assertTrue(tracker.isCurrent(shortQuery))
    }
}
