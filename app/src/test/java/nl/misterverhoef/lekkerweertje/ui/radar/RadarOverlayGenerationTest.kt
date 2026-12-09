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
}
