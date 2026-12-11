package nl.misterverhoef.lekkerweertje.feature.radar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import nl.misterverhoef.lekkerweertje.core.domain.MinutelyPrecipitation
import nl.misterverhoef.lekkerweertje.core.domain.RadarFrame
import nl.misterverhoef.lekkerweertje.core.domain.RadarSource
import nl.misterverhoef.lekkerweertje.core.domain.RadarTimeline
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassErrorCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassShimmerCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassStatusBanner
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRed
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.SkyAccent
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun RadarScreen(
    uiState: RadarUiState,
    activeLocation: SavedLocation,
    minutelyPrecipitation: List<MinutelyPrecipitation>,
    preferences: UserPreferences,
    bufferManager: RadarBufferManager,
    onSelectSource: (RadarSource) -> Unit,
    onSelectFrame: (Int) -> Unit,
    onTogglePlayback: () -> Unit,
    onPausePlayback: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val uriHandler = LocalUriHandler.current

    val maxZoom = uiState.selectedSource.maxZoom
    val defaultZoom = if (uiState.selectedSource == RadarSource.KNMI_WMS) 7 else 6

    var mapZoom by remember { mutableIntStateOf(defaultZoom) }
    var centerLat by remember { mutableDoubleStateOf(activeLocation.latitude) }
    var centerLon by remember { mutableDoubleStateOf(activeLocation.longitude) }

    LaunchedEffect(maxZoom) {
        if (mapZoom > maxZoom) mapZoom = maxZoom
    }

    LaunchedEffect(activeLocation.id, activeLocation.latitude, activeLocation.longitude) {
        centerLat = activeLocation.latitude
        centerLon = activeLocation.longitude
        mapZoom = defaultZoom
    }

    DisposableEffect(Unit) {
        onDispose { onPausePlayback() }
    }

    val timeline = uiState.timeline
    val frames = timeline?.frames.orEmpty()
    val activeFrame: RadarFrame? = frames.getOrNull(uiState.selectedFrameIndex)
    val buffer = uiState.bufferSnapshot
    val readyCount = buffer.readyCount.coerceAtMost(frames.size)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("radar_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Neerslagradar",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "${uiState.selectedSource.labelNl} · ${activeLocation.displayTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("radar_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Radar vernieuwen",
                        tint = glass.accent
                    )
                }
            }
        }

        // Source switcher when KNMI WMS API key is configured
        if (uiState.isKnmiWmsConfigured) {
            item(key = "radar_source_switcher") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(RadarSource.KNMI_WMS, RadarSource.RAINVIEWER).forEach { source ->
                        val selected = uiState.selectedSource == source
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(CircleShape)
                                .background(if (selected) glass.activeChipBackground else glass.surfaceBottom)
                                .border(1.dp, if (selected) glass.accent else glass.border, CircleShape)
                                .clickable { onSelectSource(source) }
                                .testTag("radar_source_${source.name}")
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = source.labelNl,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) glass.textPrimary else glass.textSecondary
                            )
                        }
                    }
                }
            }
        }

        uiState.fallbackNotice?.let { notice ->
            item(key = "fallback_notice") {
                GlassStatusBanner(message = notice)
            }
        }

        if (uiState.errorMessage != null && timeline == null) {
            item(key = "error") {
                GlassErrorCard(
                    title = "Radar niet beschikbaar",
                    message = uiState.errorMessage,
                    onRetry = onRefresh
                )
            }
        } else if (uiState.isLoading && timeline == null) {
            item(key = "shimmer") { GlassShimmerCard(height = 360.dp) }
        } else {
            item(key = "radar_map") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (glass.isDark) Color(0xFF0E203C) else Color(0xFFD5E8F7))
                        .border(1.dp, glass.border, RoundedCornerShape(24.dp))
                        .testTag("radar_map_container")
                ) {
                    SmoothCanvasRadarMap(
                        centerLat = centerLat,
                        centerLon = centerLon,
                        zoom = mapZoom,
                        markerLat = activeLocation.latitude,
                        markerLon = activeLocation.longitude,
                        isDarkMap = glass.isDark,
                        timeline = timeline,
                        selectedFrameIndex = uiState.selectedFrameIndex,
                        radarOpacity = preferences.radarOpacity,
                        bufferManager = bufferManager,
                        cacheGeneration = buffer.cacheGeneration,
                        onPanTo = { newLat, newLon ->
                            centerLat = newLat.coerceIn(34.0, 71.0)
                            centerLon = newLon.coerceIn(-12.0, 35.0)
                        },
                        onZoomStep = { delta ->
                            mapZoom = (mapZoom + delta).coerceIn(4, maxZoom)
                        }
                    )

                    // Top-left live timestamp + progressive readiness badge
                    activeFrame?.let { frame ->
                        Surface(
                            shape = CircleShape,
                            color = glass.navBackground,
                            border = BorderStroke(1.dp, glass.border),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (frames.isNotEmpty() && readyCount == 0) {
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
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textPrimary
                                )
                            }
                        }
                    }

                    // Top-right Zoom & Recenter Controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MapControlButton(
                            icon = Icons.Filled.Add,
                            description = "Inzoomen",
                            onClick = { mapZoom = (mapZoom + 1).coerceAtMost(maxZoom) },
                            tag = "radar_zoom_in"
                        )
                        MapControlButton(
                            icon = Icons.Filled.Remove,
                            description = "Uitzoomen",
                            onClick = { mapZoom = (mapZoom - 1).coerceAtLeast(4) },
                            tag = "radar_zoom_out"
                        )
                        MapControlButton(
                            icon = Icons.Filled.MyLocation,
                            description = "Centreer op ${activeLocation.name}",
                            onClick = {
                                centerLat = activeLocation.latitude
                                centerLon = activeLocation.longitude
                                mapZoom = defaultZoom
                            },
                            tag = "radar_recenter"
                        )
                    }

                    // Bottom-left opacity quick-cycle pill
                    Surface(
                        onClick = {
                            val next = when {
                                preferences.radarOpacity >= 0.85f -> 0.45f
                                preferences.radarOpacity >= 0.65f -> 0.92f
                                else -> 0.72f
                            }
                            onOpacityChange(next)
                        },
                        shape = CircleShape,
                        color = glass.navBackground,
                        border = BorderStroke(1.dp, glass.border),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("radar_opacity_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = "Radar transparantie wijzigen",
                                tint = glass.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${(preferences.radarOpacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary
                            )
                        }
                    }
                }
            }

            if (frames.isNotEmpty()) {
                item(key = "playback_dock") {
                    GlassCard {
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
                                            if (it.isNowcast) "Nowcast (kortetermijn)" else "Waargenomen neerslag"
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
                                        thumbColor = glass.accent,
                                        activeTrackColor = glass.accent,
                                        inactiveTrackColor = glass.border
                                    ),
                                    modifier = Modifier.testTag("radar_timeline_slider")
                                )
                                // Progressive per-frame buffer readiness strip
                                RadarBufferProgressStrip(
                                    totalFrames = frames.size,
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
            }
        }

        if (minutelyPrecipitation.isNotEmpty()) {
            item(key = "local_nowcast") {
                LocalNowcastCard(
                    locationName = activeLocation.name,
                    slots = minutelyPrecipitation,
                    preferences = preferences
                )
            }
        }

        item(key = "attribution") {
            GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isKnmi = uiState.selectedSource == RadarSource.KNMI_WMS
                    Text(
                        text = if (isKnmi) "Radar: KNMI WMS (Nowcast)" else "Radar: RainViewer API",
                        style = MaterialTheme.typography.labelMedium.copy(
                            textDecoration = TextDecoration.Underline
                        ),
                        color = glass.accent,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clickable {
                                uriHandler.openUri(
                                    if (isKnmi) "https://developer.dataplatform.knmi.nl/"
                                    else "https://www.rainviewer.com/"
                                )
                            }
                            .padding(vertical = 8.dp)
                    )
                    Text(
                        text = "Kaart: © OpenStreetMap-bijdragers",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RadarBufferProgressStrip(
    totalFrames: Int,
    readyIndices: Set<Int>,
    selectedIndex: Int,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = modifier.height(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0 until totalFrames) {
            val isSelected = idx == selectedIndex
            val isReady = idx in readyIndices
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (isSelected) 4.dp else 3.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected -> glass.textPrimary
                            isReady -> glass.accent.copy(alpha = 0.72f)
                            else -> glass.borderSubtle
                        }
                    )
            )
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    tag: String
) {
    val glass = LocalGlassPalette.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = glass.navBackground,
        border = BorderStroke(1.dp, glass.border),
        modifier = Modifier
            .size(48.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = glass.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Hardware-accelerated single-Canvas slippy radar map backed by the app-wide [RadarBufferManager]:
 * - Survives tab switches with 0 ms reload from LRU + DiskCache
 * - Renders KNMI WMS frames as 1 composite viewport-aligned PNG (6x faster than tile splitting)
 * - Renders RainViewer frames from parallel sliding-window cached 256x256 tiles
 * - Retains last rendered KNMI viewport during smooth dragging so rain never blinks out
 */
@Composable
private fun SmoothCanvasRadarMap(
    centerLat: Double,
    centerLon: Double,
    zoom: Int,
    markerLat: Double,
    markerLon: Double,
    isDarkMap: Boolean,
    timeline: RadarTimeline?,
    selectedFrameIndex: Int,
    radarOpacity: Float,
    bufferManager: RadarBufferManager,
    cacheGeneration: Long,
    onPanTo: (Double, Double) -> Unit,
    onZoomStep: (Int) -> Unit
) {
    val allFrames = timeline?.frames.orEmpty()
    val density = LocalDensity.current
    val tileSizePx = with(density) { 256.dp.toPx() }
    val tileSizeInt = tileSizePx.roundToInt()

    // Keep latest coordinates & callbacks inside stable gesture scope so dragging NEVER resets
    val currentLatState by rememberUpdatedState(centerLat)
    val currentLonState by rememberUpdatedState(centerLon)
    val currentZoomState by rememberUpdatedState(zoom)
    val selectedFrameState by rememberUpdatedState(selectedFrameIndex)
    val onPanToState by rememberUpdatedState(onPanTo)
    val onZoomStepState by rememberUpdatedState(onZoomStep)

    // Keep last viewport with a cached KNMI composite overlay so panning never flashes blank
    var lastLoadedKnmiViewport by remember { mutableStateOf<RadarViewport?>(null) }

    val darkOceanFilter = remember(isDarkMap) {
        if (!isDarkMap) null
        else ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.225f, -0.4425f, -0.0825f, 0f, 195f,
                    -0.240f, -0.4720f, -0.0880f, 0f, 225f,
                    -0.234f, -0.4602f, -0.0858f, 0f, 250f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var zoomAccumulator = 1f
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    zoomAccumulator = 1f
                    do {
                        val event = awaitPointerEvent()
                        val pan = event.calculatePan()
                        val gestureZoom = event.calculateZoom()

                        if (pan.x != 0f || pan.y != 0f) {
                            val z = currentZoomState
                            val (cx, cy) = radarLatLonToTileDouble(currentLatState, currentLonState, z)
                            val (newLat, newLon) = radarTileDoubleToLatLon(
                                cx - (pan.x / tileSizePx),
                                cy - (pan.y / tileSizePx),
                                z
                            )
                            onPanToState(newLat, newLon)
                        }

                        if (gestureZoom != 1f) {
                            zoomAccumulator *= gestureZoom
                            if (zoomAccumulator > 1.32f) {
                                onZoomStepState(1)
                                zoomAccumulator = 1f
                            } else if (zoomAccumulator < 0.74f) {
                                onZoomStepState(-1)
                                zoomAccumulator = 1f
                            }
                        }

                        event.changes.forEach { change ->
                            if (change.positionChanged()) change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val (centerTileX, centerTileY) = radarLatLonToTileDouble(centerLat, centerLon, zoom)

        val viewport = remember(centerLat, centerLon, zoom, widthPx, heightPx, tileSizePx) {
            RadarViewport.compute(
                centerLat = centerLat,
                centerLon = centerLon,
                zoom = zoom,
                widthPx = widthPx,
                heightPx = heightPx,
                tileSizePx = tileSizePx
            )
        }

        // Load basemap tiles immediately as viewport changes
        LaunchedEffect(viewport.key) {
            bufferManager.loadBasemapForViewport(viewport)
        }

        // Debounce rapid pan/zoom slightly before kicking off full timeline buffer for new viewport
        LaunchedEffect(timeline?.generatedEpochSec, timeline?.source, viewport.key) {
            if (timeline == null || allFrames.isEmpty()) return@LaunchedEffect
            val activeFrame = allFrames.getOrNull(selectedFrameState)
            val alreadyCached = activeFrame != null && bufferManager.isFrameReady(timeline, activeFrame, viewport)
            if (!alreadyCached) {
                delay(140L)
            }
            bufferManager.startBuffering(
                timeline = timeline,
                viewport = viewport,
                activeIndex = selectedFrameState
            )
        }

        val activeFrame = allFrames.getOrNull(selectedFrameIndex)

        // Track last viewport with at least one cached KNMI composite bitmap for blink-free panning
        LaunchedEffect(cacheGeneration, viewport.key, timeline?.source, selectedFrameIndex) {
            if (timeline?.source == RadarSource.KNMI_WMS && activeFrame != null) {
                if (bufferManager.getKnmiOverlay(timeline, activeFrame, viewport) != null) {
                    lastLoadedKnmiViewport = viewport
                }
            }
        }

        // Single hardware-accelerated Canvas drawing basemap + active radar frame + location pin
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read cacheGeneration inside draw scope so newly arrived tiles trigger zero-overhead redraws
            @Suppress("UNUSED_VARIABLE")
            val gen = cacheGeneration

            // 1. OSM Basemap tiles
            viewport.tiles.forEach { tile ->
                val left = ((widthPx / 2f) + (tile.drawX - centerTileX) * tileSizePx).roundToInt()
                val top = ((heightPx / 2f) + (tile.y - centerTileY) * tileSizePx).roundToInt()
                val baseBmp = bufferManager.getBaseTile(tile.z, tile.x, tile.y)
                if (baseBmp != null) {
                    drawImage(
                        image = baseBmp,
                        dstOffset = IntOffset(left, top),
                        dstSize = IntSize(tileSizeInt + 1, tileSizeInt + 1),
                        colorFilter = darkOceanFilter
                    )
                }
            }

            // 2. Radar Overlay (KNMI single-BBOX composite OR RainViewer parallel tiles)
            if (timeline != null && activeFrame != null) {
                when (timeline.source) {
                    RadarSource.KNMI_WMS -> {
                        val directBmp = bufferManager.getKnmiOverlay(timeline, activeFrame, viewport)
                        val nearestReadyFrame = if (directBmp == null) {
                            allFrames.indices
                                .sortedBy { abs(it - selectedFrameIndex) }
                                .firstOrNull { idx ->
                                    bufferManager.getKnmiOverlay(timeline, allFrames[idx], viewport) != null
                                }
                                ?.let { allFrames[it] }
                        } else null

                        val (drawViewport, overlayBmp) = when {
                            directBmp != null -> viewport to directBmp
                            nearestReadyFrame != null ->
                                viewport to bufferManager.getKnmiOverlay(timeline, nearestReadyFrame, viewport)
                            lastLoadedKnmiViewport != null && lastLoadedKnmiViewport?.zoom == viewport.zoom -> {
                                val prevVp = lastLoadedKnmiViewport!!
                                val prevBmp = bufferManager.getKnmiOverlay(timeline, activeFrame, prevVp)
                                prevVp to prevBmp
                            }
                            else -> viewport to null
                        }

                        if (overlayBmp != null) {
                            val left = ((widthPx / 2f) + (drawViewport.minTx - centerTileX) * tileSizePx).roundToInt()
                            val top = ((heightPx / 2f) + (drawViewport.minTy - centerTileY) * tileSizePx).roundToInt()
                            val right = ((widthPx / 2f) + (drawViewport.maxTx + 1 - centerTileX) * tileSizePx).roundToInt()
                            val bottom = ((heightPx / 2f) + (drawViewport.maxTy + 1 - centerTileY) * tileSizePx).roundToInt()
                            drawImage(
                                image = overlayBmp,
                                dstOffset = IntOffset(left, top),
                                dstSize = IntSize((right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1)),
                                alpha = radarOpacity
                            )
                        }
                    }

                    RadarSource.RAINVIEWER -> {
                        val fallbackFrame = allFrames.getOrNull((selectedFrameIndex - 1).coerceAtLeast(0))
                        viewport.tiles.forEach { tile ->
                            val left = ((widthPx / 2f) + (tile.drawX - centerTileX) * tileSizePx).roundToInt()
                            val top = ((heightPx / 2f) + (tile.y - centerTileY) * tileSizePx).roundToInt()
                            val radarBmp = bufferManager.getRainViewerTile(timeline, activeFrame, tile)
                                ?: fallbackFrame?.let { bufferManager.getRainViewerTile(timeline, it, tile) }

                            if (radarBmp != null) {
                                drawImage(
                                    image = radarBmp,
                                    dstOffset = IntOffset(left, top),
                                    dstSize = IntSize(tileSizeInt + 1, tileSizeInt + 1),
                                    alpha = radarOpacity
                                )
                            }
                        }
                    }
                }
            }

            // 3. Draw active city glowing pin marker
            val (pinTileX, pinTileY) = radarLatLonToTileDouble(markerLat, markerLon, zoom)
            val pinX = (widthPx / 2f) + ((pinTileX - centerTileX) * tileSizePx).toFloat()
            val pinY = (heightPx / 2f) + ((pinTileY - centerTileY) * tileSizePx).toFloat()
            val pinCenter = Offset(pinX, pinY)

            drawCircle(
                color = SkyAccent.copy(alpha = 0.35f),
                radius = 12.dp.toPx(),
                center = pinCenter
            )
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = pinCenter
            )
            drawCircle(
                color = SkyAccent,
                radius = 6.dp.toPx(),
                center = pinCenter,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun LocalNowcastCard(
    locationName: String,
    slots: List<MinutelyPrecipitation>,
    preferences: UserPreferences
) {
    val glass = LocalGlassPalette.current
    val totalMm = slots.sumOf { it.precipitationMm }
    val maxSlot = (slots.maxOfOrNull { it.precipitationMm } ?: 1.0).coerceAtLeast(1.0)

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WaterDrop,
                    contentDescription = null,
                    tint = glass.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Komende 3 uur · $locationName",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
            }
            Text(
                text = if (totalMm < 0.05) "Droog" else WeatherFormatters.formatPrecipitation(totalMm, preferences.precipitationUnit),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (totalMm < 0.05) StatusGreen else glass.accent
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            slots.forEach { slot ->
                val frac = (slot.precipitationMm / maxSlot).toFloat().coerceIn(0.06f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((44f * if (slot.precipitationMm > 0.01) frac else 0.08f).dp)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                if (slot.precipitationMm > 0.01) glass.accent
                                else glass.borderSubtle
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(slots.first().timeLabel, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
            Text(slots[slots.size / 2].timeLabel, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
            Text(slots.last().timeLabel, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        }
    }
}
