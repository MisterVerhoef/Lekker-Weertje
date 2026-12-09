package nl.misterverhoef.lekkerweertje.ui.radar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarOverlayGenerationTest {
    @Test fun unchangedBitmapGenerationDoesNotReplaceOverlaySource() {
        assertFalse(radarFrameGenerationChanged(42, 42))
    }
    @Test fun newBitmapGenerationReplacesOverlaySource() {
        assertTrue(radarFrameGenerationChanged(42, 43))
    }
    @Test fun initialSentinelDiffersFromRealGeneration() {
        assertTrue(radarFrameGenerationChanged(Int.MIN_VALUE, 0))
    }

    @Test fun mapRetryBudgetAllowsOnlyTheTwoConfiguredAttempts() {
        assertTrue(radarMapRetryAllowed(0))
        assertTrue(radarMapRetryAllowed(1))
        assertFalse(radarMapRetryAllowed(2))
        assertFalse(radarMapRetryAllowed(3))
        assertFalse(radarMapRetryAllowed(-1))
    }
}
