package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelSelectionTest {
    private val available = setOf("knmi", "icon", "ecmwf", "gfs")
    private val orderedAvailable = listOf("knmi", "icon", "ecmwf", "gfs")

    @Test fun normalizeSelectionKeepsValidModels() {
        assertEquals(setOf("icon", "gfs"), normalizeSelectedModelIds(setOf("icon", "gfs", "obsolete"), orderedAvailable))
    }

    @Test fun normalizeEmptySelectionFallsBackToFirstAvailable() {
        assertEquals(setOf("knmi"), normalizeSelectedModelIds(emptySet(), orderedAvailable))
    }

    @Test fun normalizeEmptyCatalogReturnsEmptySelection() {
        assertEquals(emptySet<String>(), normalizeSelectedModelIds(setOf("obsolete"), emptyList()))
    }

    @Test fun enablingAddsModel() {
        assertEquals(setOf("knmi", "icon", "gfs"), updateSelectedModelIds(setOf("knmi", "icon"), "gfs", true, available))
    }

    @Test fun disablingRemovesModelWhenOthersRemain() {
        assertEquals(setOf("knmi", "gfs"), updateSelectedModelIds(setOf("knmi", "icon", "gfs"), "icon", false, available))
    }

    @Test fun cannotDisableLastSelectedModel() {
        assertEquals(setOf("ecmwf"), updateSelectedModelIds(setOf("ecmwf"), "ecmwf", false, available))
    }

    @Test fun unknownModelDoesNotChangeSelection() {
        assertEquals(setOf("knmi"), updateSelectedModelIds(setOf("knmi"), "unknown", true, available))
    }

    @Test fun emptySelectionRecoversToFirstAvailableModel() {
        assertEquals(setOf("knmi"), updateSelectedModelIds(emptySet(), "icon", false, available))
    }

    @Test fun selectionContainingOnlyUnknownIdsRecoversToFirstAvailableModel() {
        assertEquals(setOf("knmi"), updateSelectedModelIds(setOf("obsolete"), "obsolete", false, available))
    }
}
