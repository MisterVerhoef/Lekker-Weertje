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
