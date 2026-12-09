package nl.misterverhoef.lekkerweertje.ui.radar

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngQuad
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.ImageSource
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.PropertyFactory.rasterOpacity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

private val radarTint = Color(0xFF83D8FF)
private val radarMuted = Color(0xFFD0E7F7)
private val radarBorder = Color.White.copy(alpha = .18f)
// Keep only a short dwell between completed frames; WMS request pacing is enforced in RadarRepository.
private const val RADAR_PLAYBACK_DWELL_MS = 350L
private const val RADAR_MAP_MAX_ATTEMPTS = 2

internal fun radarMapRetryAllowed(attempt: Int): Boolean = attempt in 0 until RADAR_MAP_MAX_ATTEMPTS

@Composable
fun RadarScreen(viewModel: RadarViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    var playing by remember { mutableStateOf(false) }
    var sliderValue by remember(state.frameIndex) { mutableFloatStateOf(state.frameIndex.toFloat()) }

    LaunchedEffect(Unit) { if (state.image == null && !state.loading) viewModel.refresh() }
    LaunchedEffect(playing, state.frames.size, state.loading, state.playbackReady, state.frameIndex) {
        // User-triggered buffering performs the paced WMS requests once. Afterward,
        // frame selection is local and this dwell controls the actual playback cadence.
        if (playing && state.frames.size > 1 && !state.loading) {
            if (!state.playbackReady) {
                if (!state.playbackLoading) viewModel.preparePlayback()
            } else {
                delay(RADAR_PLAYBACK_DWELL_MS)
                if (playing && state.playbackReady) viewModel.nextFrame()
            }
        }
    }
    LaunchedEffect(state.error) {
        if (state.error != null) playing = false
    }

    Column(
        Modifier.fillMaxSize().background(Color.Transparent).padding(horizontal = 16.dp)
            .verticalScroll(androidx.compose.foundation.rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Radar & nowcast", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Neerslag en de korte-termijnverwachting op basis van radar.", color = radarMuted, fontSize = 13.sp)

        RadarCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.layerTitle.ifBlank { "KNMI radar" }, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text("Nederland en omgeving · realtime neerslag", color = radarMuted, fontSize = 12.sp)
                }
                TextButton(onClick = { viewModel.refresh() }, enabled = !state.loading && !state.playbackLoading) {
                    Icon(Icons.Default.Refresh, contentDescription = "Radar verversen", tint = radarTint)
                    Text(" Ververs", color = radarTint)
                }
            }

            if (state.loading && state.image == null) {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = radarTint)
                        Text("Radar ophalen…", color = radarMuted)
                    }
                }
            }

            if (state.image != null) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF061B2B)).border(1.dp, radarBorder, RoundedCornerShape(18.dp))
                ) {
                    RadarImage(state.image!!)
                    if (state.loading) {
                        LinearProgressIndicator(
                            Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                            color = radarTint,
                            trackColor = Color.White.copy(alpha = .12f)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Frame: ${state.frames.getOrNull(state.frameIndex) ?: "Actueel"}", color = radarTint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("Ophalen: ${state.updatedAt ?: "—"}", color = radarMuted, fontSize = 11.sp)
                }
            }

            if (state.error != null) {
                Text(state.error ?: "", color = Color(0xFFFFC5B5), fontSize = 12.sp)
                if (state.image == null) TextButton(onClick = { viewModel.refresh() }) { Text("Opnieuw proberen", color = radarTint) }
            }

            if (state.frames.size > 1) {
                Text("Tijdlijn", fontWeight = FontWeight.SemiBold)
                Slider(
                    modifier = Modifier.semantics {
                        contentDescription = "Radar tijdlijn"
                        stateDescription = state.frames.getOrNull(sliderValue.toInt()) ?: "Frame ${sliderValue.toInt() + 1}"
                    },
                    value = sliderValue.coerceIn(0f, (state.frames.size - 1).toFloat()),
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { viewModel.selectFrame(sliderValue.toInt()) },
                    valueRange = 0f..(state.frames.size - 1).toFloat(),
                    steps = (state.frames.size - 2).coerceAtLeast(0),
                    enabled = !state.loading && !state.playbackLoading
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(state.frames.firstOrNull() ?: "Start", color = radarMuted, fontSize = 10.sp)
                    Text(state.frames.getOrNull(state.frames.size / 2) ?: "", color = radarMuted, fontSize = 10.sp)
                    Text(state.frames.lastOrNull() ?: "Einde", color = radarMuted, fontSize = 10.sp)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Button(onClick = {
                        playing = !playing
                        if (playing) viewModel.preparePlayback() else viewModel.cancelPlaybackPreparation()
                    }, enabled = !state.loading) {
                        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = if (playing) "Pauze" else "Afspelen")
                        Text(if (playing) "Pauze" else "Afspelen")
                    }
                    if (state.playbackLoading) {
                        val totalFrames = state.frames.size
                        val loadedFrames = state.playbackProgress.coerceIn(0, totalFrames)
                        val percent = if (totalFrames > 0) (loadedFrames * 100) / totalFrames else 0
                        Column(
                            Modifier.weight(1f).semantics {
                                contentDescription = "Radarbuffer"
                                stateDescription = "$loadedFrames van $totalFrames frames geladen, $percent procent"
                            },
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("Bufferen $loadedFrames/$totalFrames · $percent%", color = radarMuted, fontSize = 11.sp)
                            LinearProgressIndicator(
                                progress = { if (totalFrames > 0) loadedFrames.toFloat() / totalFrames else 0f },
                                modifier = Modifier.fillMaxWidth(),
                                color = radarTint,
                                trackColor = Color.White.copy(alpha = .12f)
                            )
                        }
                    } else if (state.playbackReady) {
                        Text("Gebufferd · vloeiende weergave", color = radarMuted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.size(8.dp))
                    TextButton(onClick = { playing = false; viewModel.cancelPlaybackPreparation(); viewModel.selectFrame(0); sliderValue = 0f }, enabled = !state.loading && !state.playbackLoading) {
                        Text("Terug naar start", color = radarTint)
                    }
                }
            } else {
                Text("De WMS biedt momenteel geen tijdreeks voor deze laag; het laatst beschikbare kaartbeeld wordt getoond.", color = radarMuted, fontSize = 12.sp)
            }
        }

        RadarCard {
            Text("Wat zie je?", fontWeight = FontWeight.SemiBold)
            Text(
                "Het KNMI-nowcast extrapoleert actuele neerslag op basis van radar. Nieuwe buien die nog niet op radar zichtbaar zijn, kunnen ontbreken. Dit is geen officiële waarschuwing.",
                color = radarMuted,
                fontSize = 12.sp
            )
            Text("Bron: KNMI · realtime radarneerslag · CC BY 4.0", color = radarMuted, fontSize = 11.sp)
            Text(
                "Data wordt via de anonieme WMS opgehaald. Die is gedeeld en kan tijdelijk beperkt of onbeschikbaar zijn.",
                color = radarMuted.copy(alpha = .8f),
                fontSize = 10.sp
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun RadarPreviewCard(onOpenRadar: () -> Unit, viewModel: RadarViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) {
        if (state.image == null && !state.loading) viewModel.refresh()
    }
    RadarCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Neerslagkaart", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("KNMI · realtime radarneerslag", color = radarMuted, fontSize = 12.sp)
            }
            TextButton(onClick = onOpenRadar) { Text("Bekijk radar", color = radarTint) }
        }
        if (state.image != null) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF061B2B)).border(1.dp, radarBorder, RoundedCornerShape(18.dp))
            ) {
                RadarImage(state.image!!)
                Text(
                    "KNMI · ${state.layerTitle.ifBlank { "Radar" }} · ${state.frames.getOrNull(state.frameIndex) ?: "Actueel"}",
                    Modifier.align(Alignment.BottomStart).padding(10.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color(0xCC061B2B)).padding(horizontal = 10.dp, vertical = 6.dp),
                    color = Color.White, fontSize = 11.sp
                )
            }
        } else {
            Box(
                Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF061B2B)),
                contentAlignment = Alignment.Center
            ) {
                if (state.loading) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = radarTint)
                        Text("Neerslagkaart laden…", color = radarMuted, fontSize = 12.sp)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error ?: "Radar tijdelijk niet beschikbaar", color = radarMuted, fontSize = 12.sp)
                        TextButton(onClick = { viewModel.refresh() }) { Text("Opnieuw proberen", color = radarTint) }
                    }
                }
            }
        }
        Text("Neerslagbeeld voor Nederland en omgeving · bron KNMI", color = radarMuted, fontSize = 11.sp)
    }
}

@Composable
private fun RadarImage(bitmap: ImageBitmap) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapReady by remember { mutableStateOf(false) }
    var mapAttempt by remember { mutableStateOf(0) }
    val sourceRef = remember(mapAttempt) { mutableStateOf<ImageSource?>(null) }
    val sourceIdRef = remember(mapAttempt) { mutableStateOf("knmi-radar-overlay") }
    val styleRef = remember(mapAttempt) { mutableStateOf<Style?>(null) }
    val lastRenderedBitmapGeneration = remember(mapAttempt) { mutableIntStateOf(Int.MIN_VALUE) }
    val mapViewRef = remember(mapAttempt) { mutableStateOf<MapView?>(null) }
    var latestBitmap by remember { mutableStateOf(bitmap) }
    latestBitmap = bitmap
    LaunchedEffect(mapReady, mapAttempt) {
        if (!mapReady && radarMapRetryAllowed(mapAttempt)) {
            delay(10_000)
            if (!mapReady) mapAttempt++
        }
    }

    Box(Modifier.fillMaxWidth().aspectRatio(1000f / 652f)) {
        // Always show the actual KNMI image as a fallback; a failed basemap/style
        // must never turn the radar panel into an empty beige rectangle.
        Image(
            bitmap = bitmap,
            contentDescription = "KNMI radarbeeld",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
        key(mapAttempt) {
        AndroidView(
                modifier = Modifier.fillMaxSize().alpha(if (mapReady) 1f else 0f),
                factory = { ctx ->
                    MapLibre.getInstance(ctx)
                    MapView(ctx).also { mapView ->
                        mapView.onCreate(null)
                        mapViewRef.value = mapView
                        mapView.getMapAsync { map ->
                            map.setStyle(Style.Builder().fromUri("https://tiles.openfreemap.org/styles/liberty")) { style ->
                                try {
                                    val quad = LatLngQuad(
                                        LatLng(55.973601, 0.0),
                                        LatLng(55.973601, 10.856454),
                                        LatLng(48.895305, 10.856454),
                                        LatLng(48.895305, 0.0)
                                    )
                                    val radarSource = ImageSource(sourceIdRef.value, quad, latestBitmap.asAndroidBitmap())
                                    sourceRef.value = radarSource
                                    styleRef.value = style
                                    lastRenderedBitmapGeneration.intValue = latestBitmap.asAndroidBitmap().generationId
                                    style.addSource(radarSource)
                                    style.addLayer(RasterLayer("knmi-radar-layer", sourceIdRef.value).withProperties(rasterOpacity(0.82f)))
                                    map.cameraPosition = CameraPosition.Builder().target(LatLng(52.4, 5.4)).zoom(5.15).build()
                                    mapReady = true
                                } catch (_: Exception) {
                                    mapReady = false
                                }
                            }
                        }
                    }
                },
                update = {
                    // MapLibre's ImageSource#setImage can leave a raster overlay visually
                    // stale on some renderer/device combinations. Replace the source/layer
                    // when the decoded WMS frame changes so playback is a real redraw.
                    val frameGeneration = latestBitmap.asAndroidBitmap().generationId
                    val style = styleRef.value
                    if (style != null && mapReady && radarFrameGenerationChanged(lastRenderedBitmapGeneration.intValue, frameGeneration)) {
                        runCatching {
                            style.removeLayer("knmi-radar-layer")
                            style.removeSource(sourceIdRef.value)
                            val nextSourceId = "knmi-radar-overlay-$frameGeneration"
                            val quad = LatLngQuad(
                                LatLng(55.973601, 0.0),
                                LatLng(55.973601, 10.856454),
                                LatLng(48.895305, 10.856454),
                                LatLng(48.895305, 0.0)
                            )
                            val nextSource = ImageSource(nextSourceId, quad, latestBitmap.asAndroidBitmap())
                            style.addSource(nextSource)
                            style.addLayer(RasterLayer("knmi-radar-layer", nextSourceId).withProperties(rasterOpacity(0.82f)))
                            sourceRef.value = nextSource
                            sourceIdRef.value = nextSourceId
                            lastRenderedBitmapGeneration.intValue = frameGeneration
                        }.onFailure {
                            // Hide the possibly stale MapLibre layer so the Compose bitmap fallback
                            // is actually visible; the existing bounded style retry can recover later.
                            mapReady = false
                        }
                    }
                }
        )
        }
        if (!mapReady) {
            // Retry affordance remains available if the remote basemap/style cannot load.
            Column(
                Modifier.align(Alignment.BottomCenter).padding(8.dp)
                    .clip(RoundedCornerShape(12.dp)).background(Color(0xDD061B2B)).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Radarbeeld direct weergegeven · kaartlaag niet beschikbaar", color = Color.White, fontSize = 10.sp)
                TextButton(onClick = { mapReady = false; mapAttempt++ }, enabled = radarMapRetryAllowed(mapAttempt)) { Text(if (radarMapRetryAllowed(mapAttempt)) "Kaart opnieuw proberen" else "Pogingen uitgeput", color = radarTint) }
            }
        }
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, mapViewRef.value) {
        val mapView = mapViewRef.value
        if (mapView == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
            mapViewRef.value = null
            sourceRef.value = null
        }
    }
}

@Composable
private fun RadarCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .06f))))
            .border(1.dp, radarBorder, RoundedCornerShape(24.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        content = content
    )
}
