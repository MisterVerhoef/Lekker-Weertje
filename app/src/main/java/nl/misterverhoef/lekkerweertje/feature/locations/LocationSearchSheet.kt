package nl.misterverhoef.lekkerweertje.feature.locations

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.feature.weather.LocationSearchState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSearchSheet(
    savedLocations: List<SavedLocation>,
    activeLocationId: String,
    searchState: LocationSearchState,
    hasLocationPermission: () -> Boolean,
    onQueryChange: (String) -> Unit,
    onSelectSaved: (String) -> Unit,
    onAddAndSelect: (SavedLocation) -> Unit,
    onAddAsFavorite: (SavedLocation) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onRequestGpsLocation: () -> Unit,
    onPermissionDenied: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glass.surfaceElevated,
        contentColor = glass.textPrimary
    ) {
        LocationManagerContent(
            savedLocations = savedLocations,
            activeLocationId = activeLocationId,
            searchState = searchState,
            hasLocationPermission = hasLocationPermission,
            onQueryChange = onQueryChange,
            onSelectSaved = {
                onSelectSaved(it)
                onDismiss()
            },
            onAddAndSelect = {
                onAddAndSelect(it)
                onDismiss()
            },
            onAddAsFavorite = {
                onAddAsFavorite(it)
                onDismiss()
            },
            onToggleFavorite = onToggleFavorite,
            onDeleteSaved = onDeleteSaved,
            onRequestGpsLocation = onRequestGpsLocation,
            onPermissionDenied = onPermissionDenied,
            scrollable = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
fun LocationManagerContent(
    savedLocations: List<SavedLocation>,
    activeLocationId: String,
    searchState: LocationSearchState,
    hasLocationPermission: () -> Boolean,
    onQueryChange: (String) -> Unit,
    onSelectSaved: (String) -> Unit,
    onAddAndSelect: (SavedLocation) -> Unit,
    onAddAsFavorite: (SavedLocation) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onRequestGpsLocation: () -> Unit,
    onPermissionDenied: () -> Unit,
    scrollable: Boolean = false,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val favorites = savedLocations.filter { it.isFavorite }
    val others = savedLocations.filter { !it.isFavorite }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onRequestGpsLocation() else onPermissionDenied()
    }

    val containerModifier = if (scrollable) {
        modifier.verticalScroll(rememberScrollState())
    } else {
        modifier
    }

    Column(modifier = containerModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Favorieten & Locaties",
            style = MaterialTheme.typography.titleLarge,
            color = glass.textPrimary
        )

        OutlinedTextField(
            value = searchState.query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = {
                Text("Zoek stad of dorp (bijv. Groningen, Antwerpen, Berlijn)")
            },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = glass.accent)
            },
            trailingIcon = {
                if (searchState.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Zoekveld wissen")
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = glass.accent,
                unfocusedBorderColor = glass.border,
                focusedTextColor = glass.textPrimary,
                unfocusedTextColor = glass.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("location_search_input")
        )

        // Strictly opt-in GPS button
        Surface(
            onClick = {
                if (hasLocationPermission()) {
                    onRequestGpsLocation()
                } else {
                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            shape = RoundedCornerShape(18.dp),
            color = glass.activeChipBackground,
            border = BorderStroke(1.dp, glass.accent.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("opt_in_gps_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (searchState.isLocatingGps) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = glass.accent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        tint = glass.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Gebruik mijn huidige locatie",
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                    Text(
                        text = searchState.gpsStatusMessage
                            ?: "Alleen op aanvraag · geen achtergrondtracking",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }
        }

        // Live search results
        if (searchState.query.trim().length >= 2) {
            if (searchState.isSearching) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Zoeken via Open-Meteo...", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            } else if (searchState.errorMessage != null) {
                Text(
                    text = searchState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (searchState.results.isEmpty()) {
                Text(
                    text = "Geen plaatsen gevonden voor \"${searchState.query}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            } else {
                Text(
                    text = "Zoekresultaten",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textSecondary
                )
                GlassCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        items(searchState.results, key = { it.id }) { loc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clickable { onAddAndSelect(loc) }
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = glass.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = loc.displayTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary
                                    )
                                    if (loc.subtitle.isNotBlank()) {
                                        Text(
                                            text = loc.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = glass.textSecondary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onAddAsFavorite(loc) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("search_add_favorite_${loc.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StarOutline,
                                        contentDescription = "Voeg ${loc.name} toe als favoriet",
                                        tint = AlertYellow
                                    )
                                }
                            }
                            HorizontalDivider(color = glass.borderSubtle)
                        }
                    }
                }
            }
        }

        // Section 1: Favorite Places
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = AlertYellow,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Favoriete plaatsen (${favorites.size})",
                style = MaterialTheme.typography.labelLarge,
                color = glass.textPrimary
            )
        }

        if (favorites.isEmpty()) {
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "Nog geen favoriete plaatsen. Tik op de ster naast een plaats om deze direct bovenaan vast te zetten.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        } else {
            GlassCard(
                contentPadding = PaddingValues(vertical = 4.dp),
                borderColor = AlertYellow.copy(alpha = 0.35f),
                modifier = Modifier.testTag("favorite_locations_card")
            ) {
                favorites.forEachIndexed { idx, loc ->
                    SavedLocationRow(
                        loc = loc,
                        isSelected = loc.id == activeLocationId,
                        canDelete = savedLocations.size > 1,
                        onSelect = { onSelectSaved(loc.id) },
                        onToggleFavorite = { onToggleFavorite(loc.id, !loc.isFavorite) },
                        onDelete = { onDeleteSaved(loc.id) }
                    )
                    if (idx < favorites.lastIndex) {
                        HorizontalDivider(color = glass.borderSubtle)
                    }
                }
            }
        }

        // Section 2: Other saved locations
        if (others.isNotEmpty()) {
            Text(
                text = "Overige opgeslagen plaatsen (${others.size})",
                style = MaterialTheme.typography.labelLarge,
                color = glass.textSecondary
            )
            GlassCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                others.forEachIndexed { idx, loc ->
                    SavedLocationRow(
                        loc = loc,
                        isSelected = loc.id == activeLocationId,
                        canDelete = savedLocations.size > 1,
                        onSelect = { onSelectSaved(loc.id) },
                        onToggleFavorite = { onToggleFavorite(loc.id, !loc.isFavorite) },
                        onDelete = { onDeleteSaved(loc.id) }
                    )
                    if (idx < others.lastIndex) {
                        HorizontalDivider(color = glass.borderSubtle)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedLocationRow(
    loc: SavedLocation,
    isSelected: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .background(if (isSelected) glass.activeChipBackground else glass.surfaceBottom.copy(alpha = 0f))
            .clickable(onClick = onSelect)
            .testTag("saved_location_${loc.id}")
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = if (isSelected) glass.accent else glass.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (loc.isCurrentGps) "${loc.displayTitle} · GPS" else loc.displayTitle,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = glass.textPrimary
            )
            if (loc.subtitle.isNotBlank()) {
                Text(
                    text = loc.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier
                .size(48.dp)
                .testTag("toggle_favorite_${loc.id}")
        ) {
            Icon(
                imageVector = if (loc.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = if (loc.isFavorite) "Verwijder ${loc.name} uit favorieten" else "Voeg ${loc.name} toe aan favorieten",
                tint = if (loc.isFavorite) AlertYellow else glass.textSecondary
            )
        }
        if (canDelete) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Verwijder ${loc.name}",
                    tint = glass.textSecondary
                )
            }
        }
    }
}
