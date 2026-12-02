package nl.misterverhoef.lekkerweertje.ui.weather

internal fun updateSelectedModelIds(
    current: Set<String>,
    modelId: String,
    enabled: Boolean,
    availableModelIds: Set<String>
): Set<String> {
    val validCurrent = current.intersect(availableModelIds)
    // Recover safely if preferences ever contain no enabled models or only unknown IDs.
    val selection = validCurrent.ifEmpty { availableModelIds.firstOrNull()?.let(::setOf).orEmpty() }
    if (modelId !in availableModelIds) return selection
    if (enabled) return selection + modelId
    if (selection.size <= 1) return selection
    return selection - modelId
}

internal fun normalizeSelectedModelIds(current: Set<String>, availableModelIds: List<String>): Set<String> {
    val valid = current.intersect(availableModelIds.toSet())
    return valid.ifEmpty { availableModelIds.firstOrNull()?.let(::setOf).orEmpty() }
}

internal data class ModelPreferenceSelection(
    val selectedIds: Set<String>,
    val requiresRepair: Boolean
)

/**
 * Reads model preferences without assuming SharedPreferences values have the expected type.
 * Missing values keep the default (enabled); malformed values are repaired on the next save.
 */
internal fun readModelPreferenceSelection(
    preferences: Map<String, Any?>,
    availableModelIds: List<String>
): ModelPreferenceSelection {
    val storedSelection = availableModelIds.filter { id ->
        preferences[id] as? Boolean ?: true
    }.toSet()
    val normalized = normalizeSelectedModelIds(storedSelection, availableModelIds)
    val hasMalformedValues = availableModelIds.any { id ->
        preferences.containsKey(id) && preferences[id] !is Boolean
    }
    return ModelPreferenceSelection(
        selectedIds = normalized,
        requiresRepair = hasMalformedValues || normalized != storedSelection
    )
}
