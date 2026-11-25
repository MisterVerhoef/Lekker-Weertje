package nl.misterverhoef.lekkerweertje.ui.weather

internal fun updateSelectedModelIds(
    current: Set<String>,
    modelId: String,
    enabled: Boolean,
    availableModelIds: Set<String>
): Set<String> {
    if (modelId !in availableModelIds) return current
    if (enabled) return current + modelId
    if (current.size <= 1) return current
    return current - modelId
}
