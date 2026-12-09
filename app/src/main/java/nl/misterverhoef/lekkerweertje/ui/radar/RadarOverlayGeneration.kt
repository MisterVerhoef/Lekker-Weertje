package nl.misterverhoef.lekkerweertje.ui.radar

/** Android Bitmap generation IDs change when its pixel content changes. */
internal fun radarFrameGenerationChanged(previousGeneration: Int, currentGeneration: Int): Boolean =
    previousGeneration != currentGeneration
