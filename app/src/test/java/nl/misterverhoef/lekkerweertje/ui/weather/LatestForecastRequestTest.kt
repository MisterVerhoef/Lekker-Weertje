package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestForecastRequestTest {
    @Test
    fun newerRefreshInvalidatesOlderRequest() {
        val tracker = LatestForecastRequest()
        val first = tracker.begin()
        val second = tracker.begin()

        assertFalse(tracker.isCurrent(first))
        assertTrue(tracker.isCurrent(second))
    }

    @Test
    fun currentRefreshRemainsValidUntilAnotherBegins() {
        val tracker = LatestForecastRequest()
        val request = tracker.begin()

        assertTrue(tracker.isCurrent(request))
        assertTrue(tracker.isCurrent(request))
    }
}
