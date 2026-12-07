package nl.misterverhoef.lekkerweertje.ui.radar

/** Tracks unique successfully decoded WMS frames for the explicit playback buffer. */
internal class RadarPlaybackBuffer(frameCount: Int) {
    init { require(frameCount > 0) }
    private val loaded = BooleanArray(frameCount)
    var loadedCount: Int = 0
        private set
    val isComplete: Boolean get() = loadedCount == loaded.size
    fun isLoaded(index: Int): Boolean = index in loaded.indices && loaded[index]
    fun markLoaded(index: Int) {
        if (index !in loaded.indices || loaded[index]) return
        loaded[index] = true
        loadedCount++
    }
}