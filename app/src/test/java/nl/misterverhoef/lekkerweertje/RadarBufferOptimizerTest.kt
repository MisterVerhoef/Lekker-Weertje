package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.network.KnmiWmsClient
import nl.misterverhoef.lekkerweertje.feature.radar.RadarFramePriorityOrderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarBufferOptimizerTest {

    @Test
    fun `orderIndices prioritizes active frame first then forward nowcast and covers full timeline`() {
        val total = 20
        val active = 8
        val ordered = RadarFramePriorityOrderer.orderIndices(total, active)

        assertEquals(total, ordered.size)
        assertEquals(total, ordered.toSet().size)
        assertEquals(active, ordered.first())
        // Wave 1 includes immediate forward nowcast frames right after active
        assertEquals(listOf(8, 9, 10, 11, 12, 13, 7, 6), ordered.take(8))
    }

    @Test
    fun `nextBufferedFrameIndex cycles smoothly through ready frames while buffering`() {
        val ready = setOf(5, 6, 7, 8)
        assertEquals(6, RadarFramePriorityOrderer.nextBufferedFrameIndex(5, 20, ready))
        assertEquals(7, RadarFramePriorityOrderer.nextBufferedFrameIndex(6, 20, ready))
        assertEquals(8, RadarFramePriorityOrderer.nextBufferedFrameIndex(7, 20, ready))
        // Wraps cleanly back to earliest ready frame instead of jumping to unloaded index 9
        assertEquals(5, RadarFramePriorityOrderer.nextBufferedFrameIndex(8, 20, ready))
    }

    @Test
    fun `nextBufferedFrameIndex steps sequentially when fully buffered`() {
        val allReady = (0 until 12).toSet()
        assertEquals(11, RadarFramePriorityOrderer.nextBufferedFrameIndex(10, 12, allReady))
        assertEquals(0, RadarFramePriorityOrderer.nextBufferedFrameIndex(11, 12, allReady))
    }

    @Test
    fun `KNMI single-BBOX viewport URL spans multiple tiles accurately in one GetMap request`() {
        val url = KnmiWmsClient.buildWmsViewportUrl(
            dataset = "radar_forecast_2.0",
            layer = "precipitation",
            timeIso = "2026-12-09T14:00:00Z",
            z = 7,
            minTx = 65,
            maxTx = 67,
            minTy = 41,
            maxTy = 42,
            widthPx = 640,
            heightPx = 426
        )
        assertTrue(url.contains("REQUEST=GetMap"))
        assertTrue(url.contains("CRS=EPSG%3A3857") || url.contains("CRS=EPSG:3857"))
        assertTrue(url.contains("WIDTH=640"))
        assertTrue(url.contains("HEIGHT=426"))
        assertTrue(url.contains("TIME=2026-12-09T14%3A00%3A00Z") || url.contains("TIME=2026-12-09T14:00:00Z"))
    }
}
