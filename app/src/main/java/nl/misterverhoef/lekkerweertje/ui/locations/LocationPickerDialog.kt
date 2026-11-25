package nl.misterverhoef.lekkerweertje.ui.locations
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import nl.misterverhoef.lekkerweertje.data.locations.GeoPlace

private val pickerEdge = androidx.compose.ui.graphics.Color.White.copy(alpha = .18f)
private val pickerMuted = androidx.compose.ui.graphics.Color(0xFFD0E7F7)
private val pickerTint = androidx.compose.ui.graphics.Color(0xFF83D8FF)

@Composable
fun LocationPickerDialog(
    state: LocationPickerUiState,
    onSearch: (String) -> Unit,
    onSelect: (GeoPlace) -> Unit,
    onToggleFavorite: (GeoPlace) -> Unit,
    onRemoveFavorite: (GeoPlace) -> Unit,
    onCurrentLocation: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 680.dp),
            shape = RoundedCornerShape(26.dp),
            color = androidx.compose.ui.graphics.Color(0xFF07365D),
            border = androidx.compose.foundation.BorderStroke(1.dp, pickerEdge)
        ) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Locatie kiezen", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Sluiten") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f),
                        singleLine = true, label = { Text("Plaats of postcode") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch(query) }))
                    IconButton(onClick = { onSearch(query) }, enabled = !state.searching) {
                        Icon(Icons.Default.Search, contentDescription = "Zoek locatie", tint = pickerTint)
                    }
                }
                TextButton(onClick = onCurrentLocation) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, tint = pickerTint)
                    Spacer(Modifier.width(8.dp)); Text("Gebruik mijn huidige locatie")
                }
                if (state.favorites.isNotEmpty()) {
                    Text("Favoriete locaties", style = MaterialTheme.typography.titleMedium)
                    state.favorites.forEach { place ->
                        LocationRow(place, onSelect = { onSelect(place) }, trailing = {
                            IconButton(onClick = { onRemoveFavorite(place) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Verwijder " + place.name + " uit favorieten)
                            }
                        })
                    }
                } else Text("Je favorieten worden op dit apparaat opgeslagen.", color = pickerMuted, style = MaterialTheme.typography.bodySmall)

                if (state.lastQuery == query.trim() && (query.trim().length >= 2 || state.error != null)) {
                    Text("Zoekresultaten", style = MaterialTheme.typography.titleMedium)
                    if (state.searching) LinearProgressIndicator(Modifier.fillMaxWidth())
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (!state.searching && state.error == null && state.results.isEmpty())
                        Text("Geen locaties gevonden. Probeer een andere plaatsnaam of postcode.", color = pickerMuted)
                    state.results.forEach { place ->
                        LocationRow(place, onSelect = { onSelect(place) }, trailing = {
                            IconButton(onClick = { onToggleFavorite(place) }) {
                                val saved = state.favorites.any { it.favoriteKey() == place.favoriteKey() }
                                Icon(if (saved) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = if (saved) "Verwijder " + place.name + " uit favorieten" else "Bewaar " + place.name + " als favoriet,
                                    tint = pickerTint)
                            }
                        })
                    }
                } else if (state.searching) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Geocoding: Open-Meteo · locatiegegevens op basis van GeoNames",
                    color = pickerMuted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun LocationRow(place: GeoPlace, onSelect: () -> Unit, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).clickable(role = Role.Button, onClick = onSelect)
        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = .05f), RoundedCornerShape(14.dp))
        .border(1.dp, pickerEdge, RoundedCornerShape(14.dp))
        .padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(place.name, style = MaterialTheme.typography.bodyLarge)
            if (place.secondaryLabel().isNotBlank()) Text(place.secondaryLabel(), color = pickerMuted, style = MaterialTheme.typography.bodySmall)
        }
        trailing()
    }
}
