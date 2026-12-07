package nl.misterverhoef.lekkerweertje.ui.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarPlaybackBufferTest {
    @Test fun progressCountsOnlyUniqueFrames() {
        val buffer = RadarPlaybackBuffer(3)
        buffer.markLoaded(0)
        buffer.markLoaded(0)
        buffer.markLoaded(2)
        assertEquals(2, buffer.loadedCount)
        assertFalse(buffer.isComplete)
    }
    @Test fun completionRequiresEveryFrame() {
        val buffer = RadarPlaybackBuffer(2)
        buffer.markLoaded(1)
        assertFalse(buffer.isComplete)
        buffer.markLoaded(0)
        assertTrue(buffer.isComplete)
    }
    @Test fun invalidIndexesDoNotChangeProgress() {
        val buffer = RadarPlaybackBuffer(2)
        buffer.markLoaded(-1)
        buffer.markLoaded(2)
        assertFalse(buffer.isLoaded(-1))
        assertEquals(0, buffer.loadedCount)
    }
}