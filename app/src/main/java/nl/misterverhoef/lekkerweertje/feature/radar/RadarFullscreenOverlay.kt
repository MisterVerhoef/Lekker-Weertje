package nl.misterverhoef.lekkerweertje.feature.radar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import nl.misterverhoef.lekkerweertje.core.domain.RadarFrame
import nl.misterverhoef.lekkerweertje.core.domain.RadarTimeline
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRed
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import kotlin.math.roundToInt

/**
 * Full-bleed edge-to-edge fullscreen precipitation radar overlay with floating OLED glass
 * playback HUD, playback speed selector, Nu-marker timeline, and favorite city pins.
 */
@Composable
internal fun FullscreenRadarDialog(
    uiState: RadarUiState,
    activeLocation: SavedLocation,
    favoriteLocations: List<SavedLocation>,
    showFavoritePins: Boolean,
    centerLat: Double,
    centerLon: Double,
    zoom: Int,
    maxZoom: Int,
    radarOpacity: Float,
    bufferManager: RadarBufferManager,
    onPanTo: (Double, Double) -> Unit,
    onZoomStep: (Int) -> Unit,
    onRecenter: () -> Unit,
    onToggleFavoritePins: () -> Unit,
    onCycleOpacity: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSelectFrame: (Int) -> Unit,
    onCyclePlaybackSpeed: () -> Unit,
    onJumpToNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val timeline = uiState.timeline
    val frames = timeline?.frames.orEmpty()
    val activeFrame = frames.getOrNull(uiState.selectedFrameIndex)
    val readyCount = uiState.bufferSnapshot.readyCount.coerceAtMost(frames.size)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (glass.isDark) Color(0xFF061120) else Color(0xFFD5E8F7))
                .testTag("radar_fullscreen_container")
        ) {
            SmoothCanvasRadarMap(
                centerLat = centerLat,
                centerLon = centerLon,
                zoom = zoom,
                activeLocationName = activeLocation.name,
                markerLat = activeLocation.latitude,
                markerLon = activeLocation.longitude,
                favoriteLocations = favoriteLocations,
                showFavoritePins = showFavoritePins,
                isDarkMap = glass.isDark,
                timeline = timeline,
                selectedFrameIndex = uiState.selectedFrameIndex,
                radarOpacity = radarOpacity,
                bufferManager = bufferManager,
                cacheGeneration = uiState.bufferSnapshot.cacheGeneration,
                onPanTo = onPanTo,
                onZoomStep = onZoomStep
            )

            // Top floating HUD (safe below status bar)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                activeFrame?.let { frame ->
                    RadarTimestampBadge(
                        frame = frame,
                        isConnecting = frames.isNotEmpty() && readyCount == 0
                    )
                } ?: Spacer(Modifier.width(1.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (favoriteLocations.isNotEmpty()) {
                        MapControlButton(
                            icon = if (showFavoritePins) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            description = if (showFavoritePins) "Verberg favorieten-pins" else "Toon favorieten-pins",
                            tintOverride = if (showFavoritePins) AlertYellow else null,
                            onClick = onToggleFavoritePins,
                            tag = "fullscreen_radar_toggle_favorites"
                        )
                    }
                    MapControlButton(
                        icon = Icons.Outlined.FullscreenExit,
                        description = "Sluit volledig scherm",
                        onClick = onDismiss,
                        tag = "radar_fullscreen_exit"
                    )
                }
            }

            // Right floating zoom, recenter, and opacity controls
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                MapControlButton(
                    icon = Icons.Filled.Add,
                    description = "Inzoomen",
                    onClick = { if (zoom < maxZoom) onZoomStep(1) },
                    tag = "fullscreen_radar_zoom_in"
                )
                MapControlButton(
                    icon = Icons.Filled.Remove,
                    description = "Uitzoomen",
                    onClick = { if (zoom > 4) onZoomStep(-1) },
                    tag = "fullscreen_radar_zoom_out"
                )
                MapControlButton(
                    icon = Icons.Filled.MyLocation,
                    description = "Centreer op ${activeLocation.name}",
                    onClick = onRecenter,
                    tag = "fullscreen_radar_recenter"
                )
                Surface(
                    onClick = onCycleOpacity,
                    shape = CircleShape,
                    color = glass.navBackground,
                    border = BorderStroke(1.dp, glass.border),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("fullscreen_radar_opacity")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = "Transparantie wijzigen",
                            tint = glass.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "${(radarOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary
                        )
                    }
                }
            }

            // Bottom floating playback dock
            if (frames.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    GlassCard(
                        cornerRadius = 24.dp
                    ) {
                        RadarPlaybackDockContent(
                            uiState = uiState,
                            frames = frames,
                            activeFrame = activeFrame,
                            onTogglePlayback = onTogglePlayback,
                            onSelectFrame = onSelectFrame,
                            onCyclePlaybackSpeed = onCyclePlaybackSpeed,
                            onJumpToNow = onJumpToNow,
                            showLegend = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RadarTimestampBadge(
    frame: RadarFrame,
    isConnecting: Boolean,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Surface(
        shape = CircleShape,
        color = glass.navBackground,
        border = BorderStroke(1.dp, glass.border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = glass.accent
                )
            } else {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (frame.isNowcast) AlertYellow else StatusGreen)
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "${if (frame.isNowcast) "Verwachting" else "Radar"} · ${WeatherFormatters.formatEpochTimeNl(frame.timestampSec)}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary
            )
        }
    }
}

@Composable
internal fun RadarPlaybackDockContent(
    uiState: RadarUiState,
    frames: List<RadarFrame>,
    activeFrame: RadarFrame?,
    onTogglePlayback: () -> Unit,
    onSelectFrame: (Int) -> Unit,
    onCyclePlaybackSpeed: () -> Unit,
    onJumpToNow: () -> Unit,
    showLegend: Boolean = true
) {
    val glass = LocalGlassPalette.current
    val buffer = uiState.bufferSnapshot
    val readyCount = buffer.readyCount.coerceAtMost(frames.size)
    val nowIndex = frames.indexOfLast { !it.isNowcast }.coerceAtLeast(0)
    val isAtNow = uiState.selectedFrameIndex == nowIndex

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onTogglePlayback,
            shape = CircleShape,
            color = glass.activeChipBackground,
            border = BorderStroke(1.dp, glass.accent.copy(alpha = 0.55f)),
            modifier = Modifier
                .size(48.dp)
                .testTag("radar_play_pause")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (uiState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (uiState.isPlaying) "Pauzeer radar" else "Speel radar af",
                    tint = glass.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bufferText = when {
                    readyCount == 0 -> "Radar verbinden..."
                    !buffer.isFullyBuffered && buffer.isPlayable ->
                        "Speelklaar · $readyCount/${frames.size}"
                    !buffer.isFullyBuffered ->
                        "Bufferen ($readyCount/${frames.size})"
                    else -> activeFrame?.let {
                        if (it.isNowcast) "Nowcast (verwachting)" else "Waargenomen radar"
                    } ?: "Tijdlijn"
                }
                Text(
                    text = bufferText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!buffer.isFullyBuffered && buffer.isPlayable) glass.accent else glass.textPrimary
                )
                Text(
                    text = "${uiState.selectedFrameIndex + 1} / ${frames.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
            }
            Slider(
                value = uiState.selectedFrameIndex.toFloat(),
                onValueChange = { onSelectFrame(it.roundToInt()) },
                valueRange = 0f..(frames.lastIndex.coerceAtLeast(1)).toFloat(),
                steps = (frames.size - 2).coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = if (activeFrame?.isNowcast == true) AlertYellow else glass.accent,
                    activeTrackColor = if (activeFrame?.isNowcast == true) AlertYellow else glass.accent,
                    inactiveTrackColor = glass.border
                ),
                modifier = Modifier.testTag("radar_timeline_slider")
            )
            RadarTimelineWithNowMarker(
                frames = frames,
                nowIndex = nowIndex,
                readyIndices = buffer.readyFrameIndices,
                selectedIndex = uiState.selectedFrameIndex,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("radar_buffer_progress_strip")
            )
        }
    }

    Spacer(Modifier.height(10.dp))

    // Playback speed control + Nu quick-jump + past/nowcast legend row
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onCyclePlaybackSpeed,
            shape = CircleShape,
            color = glass.surfaceTop,
            border = BorderStroke(1.dp, glass.border),
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("radar_speed_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Speed,
                    contentDescription = "Afspeelsnelheid",
                    tint = glass.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = uiState.playbackSpeed.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
        }

        Surface(
            onClick = onJumpToNow,
            shape = CircleShape,
            color = if (isAtNow) StatusGreen.copy(alpha = 0.20f) else glass.surfaceTop,
            border = BorderStroke(1.dp, if (isAtNow) StatusGreen.copy(alpha = 0.60f) else glass.border),
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("radar_jump_now_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(StatusGreen)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Nu",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isAtNow) StatusGreen else glass.textPrimary
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimelineLegendDot(color = glass.accent, label = "Radar")
            if (frames.any { it.isNowcast }) {
                TimelineLegendDot(color = AlertYellow, label = "Verwachting")
            }
        }
    }

    if (showLegend) {
        Spacer(Modifier.height(10.dp))
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF65CCFF),
                                Color(0xFF1F78FF),
                                StatusGreen,
                                AlertYellow,
                                AlertOrange,
                                AlertRed
                            )
                        )
                    )
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Licht", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Text("Matig", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Text("Zwaar", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Text("Extreem / Hagel", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
            }
        }
    }
}

@Composable
private fun TimelineLegendDot(color: Color, label: String) {
    val glass = LocalGlassPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary
        )
    }
}

@Composable
internal fun RadarTimelineWithNowMarker(
    frames: List<RadarFrame>,
    nowIndex: Int,
    readyIndices: Set<Int>,
    selectedIndex: Int,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            frames.forEachIndexed { idx, frame ->
                val isSelected = idx == selectedIndex
                val isNow = idx == nowIndex
                val isReady = idx in readyIndices
                val readyColor = if (frame.isNowcast) AlertYellow else glass.accent
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(
                            when {
                                isNow -> 8.dp
                                isSelected -> 5.dp
                                else -> 3.dp
                            }
                        )
                        .clip(CircleShape)
                        .background(
                            when {
                                isNow -> StatusGreen
                                isSelected -> glass.textPrimary
                                isReady -> readyColor.copy(alpha = 0.78f)
                                else -> glass.borderSubtle
                            }
                        )
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = WeatherFormatters.formatEpochTimeNl(frames.first().timestampSec),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
            Text(
                text = "● Nu (${WeatherFormatters.formatEpochTimeNl(frames[nowIndex].timestampSec)})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = StatusGreen
            )
            Text(
                text = WeatherFormatters.formatEpochTimeNl(frames.last().timestampSec),
                style = MaterialTheme.typography.labelSmall,
                color = if (frames.last().isNowcast) AlertYellow else glass.textSecondary
            )
        }
    }
}
