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

    @Test fun constructorRejectsEmptyFrameSet() {
        try {
            RadarPlaybackBuffer(0)
            throw AssertionError("Expected an empty frame set to be rejected")
        } catch (_: IllegalArgumentException) {
            // A playback timeline must contain at least one frame.
        }
    }

    @Test fun completionIsIndependentOfLoadOrder() {
        val buffer = RadarPlaybackBuffer(4)
        buffer.markLoaded(3)
        buffer.markLoaded(1)
        buffer.markLoaded(0)
        assertFalse(buffer.isComplete)
        buffer.markLoaded(2)
        assertTrue(buffer.isComplete)
        assertEquals(4, buffer.loadedCount)
    }

    @Test fun loadedQueriesDoNotChangeProgress() {
        val buffer = RadarPlaybackBuffer(2)
        buffer.markLoaded(0)
        assertTrue(buffer.isLoaded(0))
        assertFalse(buffer.isLoaded(1))
        assertFalse(buffer.isLoaded(2))
        assertEquals(1, buffer.loadedCount)
    }

    @Test fun progressFractionMovesFromZeroToComplete() {
        val buffer = RadarPlaybackBuffer(4)
        assertEquals(0f, buffer.progressFraction, 0f)
        buffer.markLoaded(2)
        buffer.markLoaded(0)
        assertEquals(0.5f, buffer.progressFraction, 0f)
        buffer.markLoaded(1)
        buffer.markLoaded(3)
        assertEquals(1f, buffer.progressFraction, 0f)
    }

    @Test fun duplicateAndInvalidMarksNeverOverrunProgressFraction() {
        val buffer = RadarPlaybackBuffer(1)
        buffer.markLoaded(0)
        buffer.markLoaded(0)
        buffer.markLoaded(-1)
        buffer.markLoaded(1)
        assertEquals(1f, buffer.progressFraction, 0f)
        assertEquals(1, buffer.loadedCount)
    }

    @Test fun progressFractionRemainsBoundedAfterRepeatedAndInvalidMarks() {
        val buffer = RadarPlaybackBuffer(2)
        repeat(5) { buffer.markLoaded(0) }
        buffer.markLoaded(-1)
        buffer.markLoaded(2)
        assertEquals(0.5f, buffer.progressFraction, 0f)
        buffer.markLoaded(1)
        repeat(5) { buffer.markLoaded(1) }
        assertEquals(1f, buffer.progressFraction, 0f)
        assertTrue(buffer.progressFraction in 0f..1f)
    }

    @Test fun singleFrameBufferCompletesImmediatelyAndProgressIsFinite() {
        val buffer = RadarPlaybackBuffer(1)
        assertEquals(0f, buffer.progressFraction, 0f)
        assertFalse(buffer.isComplete)
        buffer.markLoaded(0)
        assertTrue(buffer.isComplete)
        assertEquals(1f, buffer.progressFraction, 0f)
        assertFalse(buffer.progressFraction.isNaN())
        assertFalse(buffer.progressFraction.isInfinite())
    }

    @Test fun negativeFrameCountIsRejected() {
        try {
            RadarPlaybackBuffer(-1)
            throw AssertionError("Expected a negative frame set to be rejected")
        } catch (_: IllegalArgumentException) {
            // Negative counts are invalid just like an empty timeline.
        }
    }

    @Test fun progressIsMonotonicForEveryFourFrameLoadOrder() {
        fun permutations(values: List<Int>): List<List<Int>> =
            if (values.isEmpty()) listOf(emptyList())
            else values.flatMap { value ->
                permutations(values - value).map { rest -> listOf(value) + rest }
            }

        val orders = permutations(listOf(0, 1, 2, 3))
        assertEquals(24, orders.size)

        orders.forEach { order ->
            val buffer = RadarPlaybackBuffer(4)
            var previous = buffer.progressFraction
            order.forEachIndexed { loadedSoFar, index ->
                buffer.markLoaded(index)
                buffer.markLoaded(index) // Duplicate completion must be idempotent.
                buffer.markLoaded(-1) // Invalid callback must not regress or advance.
                val progress = buffer.progressFraction
                assertTrue("Progress regressed for order $order", progress >= previous)
                assertEquals((loadedSoFar + 1) / 4f, progress, 0f)
                assertTrue(progress in 0f..1f)
                previous = progress
            }
            assertTrue(buffer.isComplete)
            assertEquals(4, buffer.loadedCount)
        }
    }

    @Test fun progressAndCompletionRemainExactAcrossFrameCountBoundaries() {
        // Exercise small timelines and powers-of-two boundaries without relying on one fixed size.
        (1..64).forEach { frameCount ->
            val buffer = RadarPlaybackBuffer(frameCount)
            assertEquals(0f, buffer.progressFraction, 0f)
            (frameCount - 1 downTo 0).forEachIndexed { loadedSoFar, index ->
                buffer.markLoaded(index)
                assertEquals((loadedSoFar + 1) / frameCount.toFloat(), buffer.progressFraction, 0.000001f)
                assertEquals(loadedSoFar + 1, buffer.loadedCount)
            }
            assertTrue("Expected completion for $frameCount frames", buffer.isComplete)
            assertEquals(1f, buffer.progressFraction, 0f)
        }
    }

    @Test fun invalidBoundaryCallbacksDoNotDisturbReverseLoadProgress() {
        (1..32).forEach { frameCount ->
            val buffer = RadarPlaybackBuffer(frameCount)
            buffer.markLoaded(-1)
            buffer.markLoaded(frameCount)
            (frameCount - 1 downTo 0).forEachIndexed { loadedSoFar, index ->
                val before = buffer.progressFraction
                buffer.markLoaded(index)
                buffer.markLoaded(-1)
                buffer.markLoaded(frameCount)
                assertTrue(buffer.progressFraction >= before)
                assertEquals((loadedSoFar + 1) / frameCount.toFloat(), buffer.progressFraction, 0.000001f)
                assertEquals(loadedSoFar + 1, buffer.loadedCount)
            }
            assertTrue(buffer.isComplete)
        }
    }

    @Test fun duplicateCallbacksAcrossEveryFrameRemainIdempotent() {
        (1..32).forEach { frameCount ->
            val buffer = RadarPlaybackBuffer(frameCount)
            repeat(3) {
                (0 until frameCount).forEach { index ->
                    buffer.markLoaded(index)
                    buffer.markLoaded(index)
                }
            }
            assertEquals(frameCount, buffer.loadedCount)
            assertEquals(1f, buffer.progressFraction, 0f)
            assertTrue(buffer.isComplete)
        }
    }
}
