package nl.misterverhoef.lekkerweertje.core.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalLiquidGlassScene
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalReducedMotion
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalSeasonalEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed OLED-optimized atmospheric backdrop for Liquid Crystal Glass.
 * Combines a deep OLED-anchored gradient, soft solar/lunar caustic glow, and
 * subtle live weather effects (sun rays, stars, rain, snow, mist, distant storm glow).
 */
@Composable
fun WeatherAtmosphereBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scene = LocalLiquidGlassScene.current
    val reducedMotion = LocalReducedMotion.current
    val seasonalEffect = LocalSeasonalEffect.current
    val transitionMs = if (reducedMotion) 0 else 650

    val skyTop by animateColorAsState(scene.skyTop, tween(transitionMs), label = "oledSkyTop")
    val skyMid by animateColorAsState(scene.skyMid, tween(transitionMs), label = "oledSkyMid")
    val skyBottom by animateColorAsState(scene.skyBottom, tween(transitionMs), label = "oledSkyBottom")
    val primaryOrb by animateColorAsState(scene.primaryOrbColor, tween(transitionMs), label = "oledOrb")
    val secondaryCaustic by animateColorAsState(scene.secondaryCausticColor, tween(transitionMs), label = "oledCaustic")
    val horizonGlow by animateColorAsState(scene.horizonGlowColor, tween(transitionMs), label = "oledHorizon")
    val orbXFrac by animateFloatAsState(scene.orbXFraction, tween(transitionMs), label = "oledOrbX")
    val orbYFrac by animateFloatAsState(scene.orbYFraction, tween(transitionMs), label = "oledOrbY")

    // Single lightweight continuous phase for subtle 60fps weather particles & twinkle
    val animPhase = if (reducedMotion) {
        0.35f
    } else {
        val infinite = rememberInfiniteTransition(label = "liquidWeatherAmbiance")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ambiancePhase"
        ).value
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(20.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to skyTop,
                    0.34f to skyMid,
                    0.74f to skyBottom,
                    1.0f to skyBottom
                )
            )
    ) {
        // Layer 1: Softly diffused OLED atmospheric light domes & horizon glow
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val orbCenter = Offset(size.width * orbXFrac, size.height * orbYFrac)
            val orbRadius = size.width * 0.78f

            // Primary sun / sunset / moon atmospheric light dome
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrb, primaryOrb.copy(alpha = primaryOrb.alpha * 0.35f), Color.Transparent),
                    center = orbCenter,
                    radius = orbRadius
                ),
                radius = orbRadius,
                center = orbCenter
            )

            // Secondary refractive caustic light pool on opposite side for glass depth
            val causticDriftX = if (reducedMotion) 0f else sin(animPhase * 2f * PI.toFloat()) * size.width * 0.04f
            val causticCenter = Offset(
                x = size.width * (1f - orbXFrac * 0.85f) + causticDriftX,
                y = size.height * 0.44f
            )
            val causticRadius = size.width * 0.68f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryCaustic, Color.Transparent),
                    center = causticCenter,
                    radius = causticRadius
                ),
                radius = causticRadius,
                center = causticCenter
            )

            // Horizon glow band (especially expressive during Dawn & Golden Hour on OLED)
            if (horizonGlow.alpha > 0.01f) {
                val horizonCenter = Offset(size.width * orbXFrac, size.height * 0.30f)
                val horizonRadius = size.width * 0.92f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(horizonGlow, Color.Transparent),
                        center = horizonCenter,
                        radius = horizonRadius
                    ),
                    radius = horizonRadius,
                    center = horizonCenter
                )
            }
        }

        // Layer 2: Crisp subtle weather ambiance particles & sky details
        Canvas(modifier = Modifier.fillMaxSize()) {
            val isNightOrTwilight = scene.solarPhase == SolarPhase.NIGHT || scene.solarPhase == SolarPhase.TWILIGHT
            val orbCenter = Offset(size.width * orbXFrac, size.height * orbYFrac)

            when (scene.atmosphere) {
                WeatherAtmosphere.CLEAR_NIGHT, WeatherAtmosphere.CLEAR_DAY -> {
                    if (isNightOrTwilight && scene.isDark) {
                        drawStarfield(phase = animPhase, densityScale = 1.0f, reducedMotion = reducedMotion)
                        drawLunarHalo(orbCenter, scene.glassPalette.specularHighlight)
                    } else {
                        drawSolarRays(orbCenter, primaryOrb, animPhase, reducedMotion)
                    }
                }

                WeatherAtmosphere.PARTLY_CLOUDY -> {
                    if (isNightOrTwilight && scene.isDark) {
                        drawStarfield(phase = animPhase, densityScale = 0.55f, reducedMotion = reducedMotion)
                        drawLunarHalo(orbCenter, scene.glassPalette.specularHighlight.copy(alpha = 0.16f))
                    } else {
                        drawSolarRays(orbCenter, primaryOrb.copy(alpha = primaryOrb.alpha * 0.72f), animPhase, reducedMotion)
                    }
                    drawCloudWisps(
                        phase = animPhase,
                        color = scene.glassPalette.specularHighlight.copy(alpha = if (scene.isDark) 0.09f else 0.24f),
                        count = 4,
                        reducedMotion = reducedMotion
                    )
                }

                WeatherAtmosphere.OVERCAST -> {
                    drawCloudWisps(
                        phase = animPhase,
                        color = scene.glassPalette.specularHighlight.copy(alpha = if (scene.isDark) 0.11f else 0.28f),
                        count = 6,
                        reducedMotion = reducedMotion
                    )
                }

                WeatherAtmosphere.FOG -> {
                    drawMistRibbons(
                        phase = animPhase,
                        color = scene.glassPalette.specularHighlight.copy(alpha = if (scene.isDark) 0.12f else 0.30f),
                        reducedMotion = reducedMotion
                    )
                }

                WeatherAtmosphere.RAIN -> {
                    drawRainStreaks(
                        phase = animPhase,
                        color = scene.glassPalette.accent.copy(alpha = if (scene.isDark) 0.28f else 0.32f),
                        count = 32,
                        speedMultiplier = 7f,
                        reducedMotion = reducedMotion
                    )
                }

                WeatherAtmosphere.STORM -> {
                    drawDistantStormGlow(phase = animPhase, reducedMotion = reducedMotion)
                    drawRainStreaks(
                        phase = animPhase,
                        color = Color(0xFFB5CCFF).copy(alpha = if (scene.isDark) 0.32f else 0.35f),
                        count = 40,
                        speedMultiplier = 10f,
                        reducedMotion = reducedMotion
                    )
                }

                WeatherAtmosphere.SNOW -> {
                    drawSnowflakes(
                        phase = animPhase,
                        color = Color(0xFFF2FAFF).copy(alpha = if (scene.isDark) 0.62f else 0.78f),
                        count = 34,
                        reducedMotion = reducedMotion
                    )
                }
            }

            // Layer 2.5: Dutch seasonal & holiday graphical atmosphere accents
            drawSeasonalBackdropEffect(
                effect = seasonalEffect,
                phase = animPhase,
                isDark = scene.isDark,
                reducedMotion = reducedMotion
            )
        }

        content()
    }
}

private fun DrawScope.drawStarfield(
    phase: Float,
    densityScale: Float,
    reducedMotion: Boolean
) {
    val count = (42 * densityScale).toInt().coerceAtLeast(10)
    val maxY = size.height * 0.56f
    for (i in 0 until count) {
        // Deterministic pseudo-random distribution (zero allocations)
        val xFrac = ((i * 73 + 19) % 97) / 97f
        val yFrac = ((i * 41 + 11) % 89) / 89f
        val baseRadius = if (i % 6 == 0) 2.2f else if (i % 3 == 0) 1.5f else 1.0f
        val twinkle = if (reducedMotion) {
            0.72f
        } else {
            val freq = 2f + (i % 4)
            0.35f + 0.65f * (0.5f + 0.5f * sin((phase * freq * 2f * PI.toFloat()) + i * 1.3f))
        }
        val verticalFade = (1f - yFrac * 0.65f).coerceIn(0.2f, 1f)
        val alpha = (0.85f * twinkle * verticalFade).coerceIn(0.08f, 0.92f)
        val starColor = when (i % 5) {
            0 -> Color(0xFFCDE9FF)
            1 -> Color(0xFFFFF3DC)
            else -> Color(0xFFF6FAFF)
        }
        drawCircle(
            color = starColor.copy(alpha = alpha),
            radius = baseRadius * density,
            center = Offset(size.width * xFrac, maxY * yFrac + size.height * 0.03f)
        )
    }
}

private fun DrawScope.drawLunarHalo(
    center: Offset,
    tint: Color
) {
    val radius = size.width * 0.16f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.08f), Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawSolarRays(
    center: Offset,
    orbColor: Color,
    phase: Float,
    reducedMotion: Boolean
) {
    val driftDeg = if (reducedMotion) 0f else sin(phase * 2f * PI.toFloat()) * 4f
    val rayColor = orbColor.copy(alpha = (orbColor.alpha * 0.42f).coerceAtMost(0.18f))
    for (i in 0 until 5) {
        val angleDeg = 110f + i * 18f + driftDeg
        val rad = Math.toRadians(angleDeg.toDouble())
        val start = Offset(
            x = center.x + (cos(rad) * size.width * 0.05f).toFloat(),
            y = center.y + (sin(rad) * size.width * 0.05f).toFloat()
        )
        val rayLen = size.height * (0.36f + (i % 2) * 0.12f)
        val end = Offset(
            x = center.x + (cos(rad) * rayLen).toFloat(),
            y = center.y + (sin(rad) * rayLen).toFloat()
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(rayColor, Color.Transparent),
                start = start,
                end = end
            ),
            start = start,
            end = end,
            strokeWidth = (28f + (i % 3) * 14f) * density,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCloudWisps(
    phase: Float,
    color: Color,
    count: Int,
    reducedMotion: Boolean
) {
    for (i in 0 until count) {
        val speed = 1f + (i % 2) * 0.5f
        val startOffset = (i * 0.27f) % 1f
        val progress = if (reducedMotion) startOffset else (startOffset + phase * speed) % 1f
        val cx = -size.width * 0.35f + progress * (size.width * 1.7f)
        val cy = size.height * (0.10f + (i % 4) * 0.095f)
        val radius = size.width * (0.34f + (i % 3) * 0.09f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color, Color.Transparent),
                center = Offset(cx, cy),
                radius = radius
            ),
            radius = radius,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawMistRibbons(
    phase: Float,
    color: Color,
    reducedMotion: Boolean
) {
    for (i in 0 until 5) {
        val drift = if (reducedMotion) 0f else sin((phase * 2f * PI.toFloat()) + i * 1.1f) * size.width * 0.08f
        val y = size.height * (0.14f + i * 0.11f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, color, color.copy(alpha = color.alpha * 0.65f), Color.Transparent),
                startX = -size.width * 0.1f + drift,
                endX = size.width * 1.1f + drift
            ),
            start = Offset(-size.width * 0.1f + drift, y),
            end = Offset(size.width * 1.1f + drift, y),
            strokeWidth = (42f + (i % 2) * 18f) * density,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRainStreaks(
    phase: Float,
    color: Color,
    count: Int,
    speedMultiplier: Float,
    reducedMotion: Boolean
) {
    val dropHeight = size.height * 0.045f
    val slantX = -size.width * 0.018f
    for (i in 0 until count) {
        val xFrac = ((i * 59 + 13) % 100) / 100f
        val ySeed = ((i * 37 + 7) % 100) / 100f
        val speed = speedMultiplier * (0.85f + (i % 3) * 0.15f)
        val yProgress = if (reducedMotion) ySeed else (ySeed + phase * speed) % 1f
        val y = yProgress * (size.height * 0.85f)
        val x = xFrac * size.width + (yProgress * slantX * 4f)
        val fade = (1f - (yProgress * 0.65f)).coerceIn(0.18f, 1f)
        drawLine(
            color = color.copy(alpha = color.alpha * fade),
            start = Offset(x, y),
            end = Offset(x + slantX, y + dropHeight),
            strokeWidth = (if (i % 3 == 0) 1.5f else 1.0f) * density,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawDistantStormGlow(
    phase: Float,
    reducedMotion: Boolean
) {
    if (reducedMotion) return
    // Subtle, non-harsh distant sheet-lightning pulse once per cycle
    val pulseWindow = (phase * 2f) % 1f
    val intensity = when {
        pulseWindow in 0.72f..0.745f -> 1f - kotlin.math.abs(pulseWindow - 0.732f) / 0.013f
        pulseWindow in 0.755f..0.772f -> (1f - kotlin.math.abs(pulseWindow - 0.763f) / 0.009f) * 0.65f
        else -> 0f
    }.coerceIn(0f, 1f)

    if (intensity > 0.02f) {
        val center = Offset(size.width * 0.72f, size.height * 0.14f)
        val radius = size.width * 0.62f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFC8D8FF).copy(alpha = 0.18f * intensity),
                    Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

private fun DrawScope.drawSnowflakes(
    phase: Float,
    color: Color,
    count: Int,
    reducedMotion: Boolean
) {
    for (i in 0 until count) {
        val xSeed = ((i * 67 + 23) % 100) / 100f
        val ySeed = ((i * 29 + 11) % 100) / 100f
        val depthLayer = if (i % 3 == 0) 1.35f else 0.75f
        val yProgress = if (reducedMotion) ySeed else (ySeed + phase * (1.8f * depthLayer)) % 1f
        val sway = if (reducedMotion) 0f else sin((phase * 4f * PI.toFloat()) + i * 0.9f) * size.width * 0.022f * depthLayer
        val x = xSeed * size.width + sway
        val y = yProgress * size.height * 0.88f
        val fade = (1f - yProgress * 0.55f).coerceIn(0.20f, 1f)
        val radius = (if (depthLayer > 1f) 2.4f else 1.4f) * density
        drawCircle(
            color = color.copy(alpha = color.alpha * fade),
            radius = radius,
            center = Offset(x, y)
        )
    }
}
