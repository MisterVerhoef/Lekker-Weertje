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

    @Test fun missingModelPreferencesKeepAllModelsEnabledByDefault() {
        val result = readModelPreferenceSelection(emptyMap(), orderedAvailable)
        assertEquals(setOf("knmi", "icon", "ecmwf", "gfs"), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun malformedModelPreferenceTypesUseDefaultsAndRequestRepair() {
        val result = readModelPreferenceSelection(
            mapOf("knmi" to "false", "icon" to false, "ecmwf" to 1, "gfs" to null),
            orderedAvailable
        )
        assertEquals(setOf("knmi", "ecmwf", "gfs"), result.selectedIds)
        assertEquals(true, result.requiresRepair)
    }

    @Test fun emptyPersistedModelSelectionIsRecoveredAndMarkedForRepair() {
        val result = readModelPreferenceSelection(
            mapOf("knmi" to false, "icon" to false, "ecmwf" to false, "gfs" to false),
            orderedAvailable
        )
        assertEquals(setOf("knmi"), result.selectedIds)
        assertEquals(true, result.requiresRepair)
    }

    @Test fun malformedPreferencesWithNoAvailableModelsNeedNoRepair() {
        val result = readModelPreferenceSelection(mapOf("obsolete" to "bad"), emptyList())
        assertEquals(emptySet<String>(), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun unknownPreferenceKeysAreIgnoredWithoutRepairingKnownValues() {
        val result = readModelPreferenceSelection(
            mapOf("knmi" to true, "icon" to false, "ecmwf" to true, "gfs" to true, "retired-model" to "invalid"),
            orderedAvailable
        )
        assertEquals(setOf("knmi", "ecmwf", "gfs"), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun enablingAlreadySelectedModelIsIdempotent() {
        val selected = setOf("knmi", "icon")
        assertEquals(selected, updateSelectedModelIds(selected, "icon", true, available))
    }

    @Test fun disablingUnknownModelLeavesValidSelectionUnchanged() {
        val selected = setOf("knmi", "ecmwf")
        assertEquals(selected, updateSelectedModelIds(selected, "retired", false, available))
    }

    @Test fun updatingSelectionWithEmptyCatalogAlwaysReturnsEmpty() {
        assertEquals(emptySet<String>(), updateSelectedModelIds(setOf("knmi"), "knmi", false, emptySet()))
        assertEquals(emptySet<String>(), updateSelectedModelIds(emptySet(), "unknown", true, emptySet()))
    }

    @Test fun partialPreferencesDefaultMissingModelsToEnabled() {
        val result = readModelPreferenceSelection(mapOf("icon" to false), orderedAvailable)
        assertEquals(setOf("knmi", "ecmwf", "gfs"), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun preferencesForRetiredModelsDoNotOverrideCurrentDefaults() {
        val result = readModelPreferenceSelection(mapOf("retired-model" to false), orderedAvailable)
        assertEquals(setOf("knmi", "icon", "ecmwf", "gfs"), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun emptyCatalogDoesNotFlagStalePreferenceAsMalformed() {
        val result = readModelPreferenceSelection(mapOf("retired-model" to "broken"), emptyList())
        assertEquals(emptySet<String>(), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun explicitTruePreferencesPreserveAllModelsWithoutRepair() {
        val result = readModelPreferenceSelection(
            mapOf("knmi" to true, "icon" to true, "ecmwf" to true, "gfs" to true),
            orderedAvailable
        )
        assertEquals(setOf("knmi", "icon", "ecmwf", "gfs"), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun explicitFalseAndMissingPreferencesKeepMissingModelsEnabled() {
        val result = readModelPreferenceSelection(mapOf("knmi" to false, "ecmwf" to false), orderedAvailable)
        assertEquals(setOf("icon", "gfs"), result.selectedIds)
        assertEquals(false, result.requiresRepair)
    }

    @Test fun malformedPreferenceDefaultsThatModelToEnabledButKeepsValidOptOuts() {
        val result = readModelPreferenceSelection(
            mapOf("knmi" to false, "icon" to "off", "ecmwf" to true),
            orderedAvailable
        )
        assertEquals(setOf("icon", "ecmwf", "gfs"), result.selectedIds)
        assertEquals(true, result.requiresRepair)
    }

    @Test fun normalizationDropsRetiredIdsButPreservesEveryValidChoice() {
        assertEquals(setOf("icon", "ecmwf"), normalizeSelectedModelIds(setOf("retired", "icon", "ecmwf"), orderedAvailable))
    }

    @Test fun enablingModelAlsoRemovesStaleIdsFromPersistedSelection() {
        assertEquals(setOf("knmi", "gfs"), updateSelectedModelIds(setOf("knmi", "retired"), "gfs", true, available))
    }

    @Test fun disablingUnselectedModelDoesNotAlterCurrentSelection() {
        val selected = setOf("knmi", "gfs")
        assertEquals(selected, updateSelectedModelIds(selected, "icon", false, available))
    }

    @Test fun disablingOneOfSeveralValidModelsDropsStaleIdsAndKeepsRemainingModels() {
        assertEquals(setOf("ecmwf", "gfs"), updateSelectedModelIds(setOf("knmi", "ecmwf", "gfs", "retired"), "knmi", false, available))
    }
}
