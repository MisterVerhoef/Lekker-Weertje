package nl.misterverhoef.lekkerweertje.core.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders tasteful, GPU-accelerated Dutch seasonal & holiday graphical accents behind the
 * Liquid Crystal Glass UI. Tuned for OLED contrast, legibility, and [reducedMotion] support.
 */
internal fun DrawScope.drawSeasonalBackdropEffect(
    effect: SeasonalEffect,
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    when (effect) {
        SeasonalEffect.NONE -> Unit
        SeasonalEffect.SPRING -> drawSpringBlossoms(phase, isDark, reducedMotion)
        SeasonalEffect.KONINGSDAG -> drawKoningsdagCelebration(phase, isDark, reducedMotion)
        SeasonalEffect.SUMMER -> drawSummerSeaAndBeach(phase, isDark, reducedMotion)
        SeasonalEffect.AUTUMN -> drawAutumnFallingLeaves(phase, isDark, reducedMotion)
        SeasonalEffect.SINTERKLAAS -> drawSinterklaasNight(phase, isDark, reducedMotion)
        SeasonalEffect.CHRISTMAS -> drawChristmasGiftsAndLights(phase, isDark, reducedMotion)
        SeasonalEffect.NEW_YEAR -> drawNewYearFireworks(phase, isDark, reducedMotion)
        SeasonalEffect.WINTER -> drawWinterFrostCrystals(phase, isDark, reducedMotion)
    }
}

// ---------------------------------------------------------------------------
// 1. ZOMER · ZEE & STRAND
// ---------------------------------------------------------------------------

private fun DrawScope.drawSummerSeaAndBeach(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val wavePhase = if (reducedMotion) 0.4f else phase * 2f * PI.toFloat()
    val alphaBoost = if (isDark) 1.0f else 0.85f

    // Distant soaring seagulls in the upper sky
    val gullColor = if (isDark) Color(0xFFD6F1FF).copy(alpha = 0.28f) else Color(0xFF1F4E6E).copy(alpha = 0.26f)
    for (i in 0 until 3) {
        val baseX = (0.18f + i * 0.24f)
        val driftX = if (reducedMotion) 0f else ((phase * (0.45f + i * 0.1f)) % 1.3f) - 0.15f
        val gx = ((baseX + driftX) % 1.15f - 0.07f) * size.width
        val gy = size.height * (0.14f + i * 0.048f) +
            if (reducedMotion) 0f else sin(wavePhase * 2f + i * 1.9f) * 6f * density
        val wingSpan = (12f - i * 1.8f) * density
        val flap = if (reducedMotion) 0.35f else 0.25f + 0.55f * sin(wavePhase * 5f + i * 2.1f)
        val gullPath = Path().apply {
            moveTo(gx - wingSpan, gy - wingSpan * 0.25f * flap)
            quadraticTo(gx - wingSpan * 0.45f, gy - wingSpan * 0.65f * flap, gx, gy)
            quadraticTo(gx + wingSpan * 0.45f, gy - wingSpan * 0.65f * flap, gx + wingSpan, gy - wingSpan * 0.25f * flap)
        }
        drawPath(
            path = gullPath,
            color = gullColor,
            style = Stroke(width = 1.6f * density, cap = StrokeCap.Round)
        )
    }

    // Soft warm sunlight shimmer motes drifting above the sea
    val shimmerColor = Color(0xFFFFE59E)
    for (i in 0 until 14) {
        val xFrac = ((i * 61 + 17) % 100) / 100f
        val ySeed = ((i * 37 + 13) % 100) / 100f
        val yProg = if (reducedMotion) ySeed else (1f - ((ySeed + phase * (0.55f + (i % 3) * 0.18f)) % 1f))
        val y = size.height * (0.42f + yProg * 0.38f)
        val x = size.width * xFrac + if (reducedMotion) 0f else sin(wavePhase * 2f + i) * 8f * density
        val twinkle = if (reducedMotion) 0.55f else 0.25f + 0.75f * (0.5f + 0.5f * sin(wavePhase * 4f + i * 1.4f))
        drawCircle(
            color = shimmerColor.copy(alpha = 0.24f * twinkle * alphaBoost),
            radius = (1.6f + (i % 3) * 0.9f) * density,
            center = Offset(x, y)
        )
    }

    // Layered rolling North Sea waves along the bottom horizon
    drawSeaWaveBand(
        baseY = size.height * 0.805f,
        amplitude = 10f * density,
        frequency = 2.0f,
        phaseShift = wavePhase * 2f,
        topColor = Color(0xFF0288D1).copy(alpha = 0.26f * alphaBoost),
        bottomColor = Color(0xFF01497C).copy(alpha = 0.34f * alphaBoost),
        foamColor = Color(0xFFB3EEFF).copy(alpha = 0.22f * alphaBoost)
    )
    drawSeaWaveBand(
        baseY = size.height * 0.848f,
        amplitude = 12f * density,
        frequency = 2.4f,
        phaseShift = -wavePhase * 2.5f + 1.3f,
        topColor = Color(0xFF00ACC1).copy(alpha = 0.32f * alphaBoost),
        bottomColor = Color(0xFF006D82).copy(alpha = 0.40f * alphaBoost),
        foamColor = Color(0xFFE0FAFF).copy(alpha = 0.32f * alphaBoost)
    )

    // Warm golden sandy beach / dune curve at the very bottom
    val beachPath = Path().apply {
        val baseY = size.height * 0.905f
        moveTo(0f, baseY + 8f * density)
        cubicTo(
            size.width * 0.28f, baseY - 14f * density,
            size.width * 0.68f, baseY + 12f * density,
            size.width, baseY - 10f * density
        )
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(
        path = beachPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF6CE7A).copy(alpha = (if (isDark) 0.34f else 0.46f)),
                Color(0xFFD59B49).copy(alpha = (if (isDark) 0.44f else 0.56f))
            ),
            startY = size.height * 0.87f,
            endY = size.height
        )
    )

    // Delicate shoreline foam curl where water meets sand
    val shoreFoam = Path().apply {
        val baseY = size.height * 0.905f
        val lap = if (reducedMotion) 0f else sin(wavePhase * 3f) * 3.5f * density
        moveTo(0f, baseY + 8f * density + lap)
        cubicTo(
            size.width * 0.28f, baseY - 14f * density + lap,
            size.width * 0.68f, baseY + 12f * density + lap,
            size.width, baseY - 10f * density + lap
        )
    }
    drawPath(
        path = shoreFoam,
        color = Color.White.copy(alpha = if (isDark) 0.24f else 0.42f),
        style = Stroke(width = 2.2f * density, cap = StrokeCap.Round)
    )

    // Stylized beach parasol accent tucked quietly on the right sand dune
    val px = size.width * 0.84f
    val py = size.height * 0.895f
    val poleLen = 28f * density
    val umbrellaRadius = 18f * density
    rotate(degrees = -12f, pivot = Offset(px, py)) {
        drawLine(
            color = Color(0xFFFFE4B5).copy(alpha = 0.42f),
            start = Offset(px, py + 4f * density),
            end = Offset(px, py - poleLen),
            strokeWidth = 2.0f * density,
            cap = StrokeCap.Round
        )
        val canopy = Path().apply {
            moveTo(px - umbrellaRadius, py - poleLen + 4f * density)
            quadraticTo(px, py - poleLen - umbrellaRadius * 0.78f, px + umbrellaRadius, py - poleLen + 4f * density)
            close()
        }
        drawPath(canopy, color = Color(0xFFFF6B57).copy(alpha = 0.38f))
        val stripe = Path().apply {
            moveTo(px - umbrellaRadius * 0.35f, py - poleLen + 3f * density)
            quadraticTo(px, py - poleLen - umbrellaRadius * 0.72f, px + umbrellaRadius * 0.35f, py - poleLen + 3f * density)
            close()
        }
        drawPath(stripe, color = Color(0xFFFFF5E1).copy(alpha = 0.36f))
    }

    // Tiny starfish resting on the left beach edge
    drawStarAccent(
        center = Offset(size.width * 0.16f, size.height * 0.945f),
        outerRadius = 6.5f * density,
        innerRadius = 2.8f * density,
        points = 5,
        color = Color(0xFFFF8A65).copy(alpha = 0.42f)
    )
}

private fun DrawScope.drawSeaWaveBand(
    baseY: Float,
    amplitude: Float,
    frequency: Float,
    phaseShift: Float,
    topColor: Color,
    bottomColor: Color,
    foamColor: Color
) {
    val steps = 28
    val fillPath = Path()
    val crestPath = Path()
    for (s in 0..steps) {
        val frac = s / steps.toFloat()
        val x = frac * size.width
        val y = baseY + sin(frac * frequency * 2f * PI.toFloat() + phaseShift) * amplitude
        if (s == 0) {
            fillPath.moveTo(x, y)
            crestPath.moveTo(x, y)
        } else {
            fillPath.lineTo(x, y)
            crestPath.lineTo(x, y)
        }
    }
    fillPath.lineTo(size.width, size.height)
    fillPath.lineTo(0f, size.height)
    fillPath.close()

    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colors = listOf(topColor, bottomColor),
            startY = baseY - amplitude,
            endY = size.height
        )
    )
    drawPath(
        path = crestPath,
        color = foamColor,
        style = Stroke(width = 1.6f * density, cap = StrokeCap.Round)
    )
}

// ---------------------------------------------------------------------------
// 2. HERFST · VALLENDE BLADEREN
// ---------------------------------------------------------------------------

private fun DrawScope.drawAutumnFallingLeaves(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val leafPalette = listOf(
        Color(0xFFE87A24), // warm amber orange
        Color(0xFFD14334), // maple crimson
        Color(0xFFEAB93D), // golden ochre
        Color(0xFFB85428), // copper russet
        Color(0xFFC4922E)  // autumn bronze
    )
    val baseAlpha = if (isDark) 0.40f else 0.38f
    val count = 18

    for (i in 0 until count) {
        val xSeed = ((i * 67 + 19) % 100) / 100f
        val ySeed = ((i * 43 + 11) % 100) / 100f
        val depth = if (i % 3 == 0) 1.25f else if (i % 3 == 1) 0.95f else 0.70f
        val speed = 0.95f + (i % 4) * 0.25f

        val yProg = if (reducedMotion) ySeed else (ySeed + phase * speed) % 1.08f
        val sway = if (reducedMotion) 0f else sin(phase * 4f * PI.toFloat() + i * 1.15f) * size.width * 0.065f * depth
        val windDrift = if (reducedMotion) 0f else yProg * size.width * 0.10f
        val x = ((xSeed * size.width + sway + windDrift) % (size.width + 40f * density)) - 20f * density
        val y = (yProg - 0.04f) * size.height * 0.94f

        val fade = (1f - abs(yProg - 0.45f) * 0.72f).coerceIn(0.18f, 1f) * cardZoneSubtlety(x, y)
        val leafColor = leafPalette[i % leafPalette.size].copy(alpha = baseAlpha * fade * (0.75f + depth * 0.22f))
        val stemColor = Color(0xFF5A2A12).copy(alpha = leafColor.alpha * 0.85f)
        val angleDeg = if (reducedMotion) {
            (i * 37f) % 360f
        } else {
            (i * 37f + phase * 360f * (if (i % 2 == 0) 1.5f else -1.2f) + sin(phase * 6f * PI.toFloat() + i) * 28f) % 360f
        }
        val flipScale = if (reducedMotion) 1f else 0.65f + 0.35f * cos(phase * 6f * PI.toFloat() + i * 1.7f)
        val leafLen = (11f * depth) * density
        val leafWid = (6.5f * depth) * density

        withTransform({
            translate(left = x, top = y)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
            scale(scaleX = flipScale.coerceAtLeast(0.32f), scaleY = 1f, pivot = Offset.Zero)
        }) {
            val leafPath = Path().apply {
                moveTo(0f, -leafLen)
                cubicTo(leafWid * 1.15f, -leafLen * 0.42f, leafWid, leafLen * 0.42f, 0f, leafLen)
                cubicTo(-leafWid, leafLen * 0.42f, -leafWid * 1.15f, -leafLen * 0.42f, 0f, -leafLen)
                close()
            }
            drawPath(leafPath, color = leafColor)
            // Midrib & stem
            drawLine(
                color = stemColor,
                start = Offset(0f, -leafLen * 0.75f),
                end = Offset(0f, leafLen * 1.32f),
                strokeWidth = 1.1f * density,
                cap = StrokeCap.Round
            )
            // Subtle side veins
            drawLine(
                color = stemColor.copy(alpha = stemColor.alpha * 0.65f),
                start = Offset(0f, -leafLen * 0.1f),
                end = Offset(leafWid * 0.55f, -leafLen * 0.38f),
                strokeWidth = 0.8f * density,
                cap = StrokeCap.Round
            )
            drawLine(
                color = stemColor.copy(alpha = stemColor.alpha * 0.65f),
                start = Offset(0f, leafLen * 0.15f),
                end = Offset(-leafWid * 0.55f, -leafLen * 0.12f),
                strokeWidth = 0.8f * density,
                cap = StrokeCap.Round
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 3. KERST · CADEAUS & KERSTVERLICHTING
// ---------------------------------------------------------------------------

private fun DrawScope.drawChristmasGiftsAndLights(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    // Top festive fairy-light garland curving softly under the status bar
    val wireColor = if (isDark) Color(0xFF9FB8C9).copy(alpha = 0.25f) else Color(0xFF3E5970).copy(alpha = 0.25f)
    val startY = size.height * 0.032f
    val sagY = size.height * 0.078f
    val garlandPath = Path().apply {
        moveTo(0f, startY)
        quadraticTo(size.width * 0.5f, sagY, size.width, startY)
    }
    drawPath(garlandPath, color = wireColor, style = Stroke(width = 1.2f * density))

    val bulbColors = listOf(
        Color(0xFFFFD86B), // warm gold
        Color(0xFFFF5E6C), // ruby red
        Color(0xFF4BE09B), // pine emerald
        Color(0xFFFFF1C1), // warm white
        Color(0xFF7DD3FC)  // icy blue
    )
    val bulbCount = 11
    for (b in 0 until bulbCount) {
        val t = (b + 0.5f) / bulbCount.toFloat()
        val bx = t * size.width
        // Quadratic Bezier y(t) = (1-t)^2*y0 + 2(1-t)t*y1 + t^2*y2
        val by = (1f - t) * (1f - t) * startY + 2f * (1f - t) * t * sagY + t * t * startY
        val twinkle = if (reducedMotion) 0.78f else 0.45f + 0.55f * (0.5f + 0.5f * sin(phase * 10f * PI.toFloat() + b * 1.3f))
        val c = bulbColors[b % bulbColors.size]
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.copy(alpha = 0.42f * twinkle), Color.Transparent),
                center = Offset(bx, by + 3f * density),
                radius = 14f * density
            ),
            radius = 14f * density,
            center = Offset(bx, by + 3f * density)
        )
        drawCircle(
            color = c.copy(alpha = 0.85f * twinkle),
            radius = 2.6f * density,
            center = Offset(bx, by + 3f * density)
        )
    }

    // Subtle frosted pine silhouettes framing bottom corners
    val pineColor = if (isDark) Color(0xFF144B3C).copy(alpha = 0.42f) else Color(0xFF1B5E4A).copy(alpha = 0.24f)
    drawPineTreeSilhouette(Offset(size.width * 0.08f, size.height), 48f * density, pineColor)
    drawPineTreeSilhouette(Offset(size.width * 0.16f, size.height), 34f * density, pineColor.copy(alpha = pineColor.alpha * 0.8f))
    drawPineTreeSilhouette(Offset(size.width * 0.91f, size.height), 54f * density, pineColor)
    drawPineTreeSilhouette(Offset(size.width * 0.83f, size.height), 36f * density, pineColor.copy(alpha = pineColor.alpha * 0.8f))

    // Gently falling Christmas gift boxes with crossed ribbons & twin bows
    val giftBoxes = listOf(
        Color(0xFFD93B4E) to Color(0xFFFFD86B), // red + gold ribbon
        Color(0xFF1F9D68) to Color(0xFFFF6674), // emerald + red ribbon
        Color(0xFF2F74D0) to Color(0xFFEAF6FF), // royal blue + silver ribbon
        Color(0xFFE4AF44) to Color(0xFFC6283B)  // gold + crimson ribbon
    )
    val giftAlpha = if (isDark) 0.38f else 0.34f
    for (i in 0 until 10) {
        val xSeed = ((i * 79 + 15) % 94 + 3) / 100f
        val ySeed = ((i * 47 + 9) % 100) / 100f
        val depth = if (i % 3 == 0) 1.12f else if (i % 3 == 1) 0.88f else 0.70f
        val yProg = if (reducedMotion) ySeed else (ySeed + phase * (0.72f + (i % 3) * 0.18f)) % 1.08f
        val sway = if (reducedMotion) 0f else sin(phase * 3f * PI.toFloat() + i * 1.4f) * size.width * 0.03f
        val x = xSeed * size.width + sway
        val y = (yProg - 0.04f) * size.height * 0.94f
        val fade = (1f - abs(yProg - 0.48f) * 0.65f).coerceIn(0.22f, 1f) * cardZoneSubtlety(x, y)
        val rot = if (reducedMotion) {
            ((i % 5) - 2) * 8f
        } else {
            sin(phase * 4f * PI.toFloat() + i * 1.7f) * 18f + ((i % 3) - 1) * 8f
        }
        val (boxColor, ribbonColor) = giftBoxes[i % giftBoxes.size]
        drawGiftBox(
            center = Offset(x, y),
            boxSize = 14f * depth * density,
            rotationDeg = rot,
            boxColor = boxColor.copy(alpha = giftAlpha * fade),
            ribbonColor = ribbonColor.copy(alpha = (giftAlpha + 0.12f).coerceAtMost(0.60f) * fade)
        )
    }

    // Soft winter snow glints
    for (i in 0 until 16) {
        val xSeed = ((i * 53 + 29) % 100) / 100f
        val ySeed = ((i * 31 + 17) % 100) / 100f
        val yProg = if (reducedMotion) ySeed else (ySeed + phase * (1.1f + (i % 2) * 0.4f)) % 1f
        val x = xSeed * size.width + if (reducedMotion) 0f else sin(phase * 4f * PI.toFloat() + i) * 6f * density
        val y = yProg * size.height * 0.88f
        val sub = cardZoneSubtlety(x, y)
        drawCircle(
            color = Color(0xFFF3F9FF).copy(alpha = (if (isDark) 0.28f else 0.34f) * sub),
            radius = (1.5f + (i % 2) * 0.9f) * density,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawPineTreeSilhouette(
    baseCenter: Offset,
    height: Float,
    color: Color
) {
    val halfW = height * 0.36f
    val path = Path().apply {
        moveTo(baseCenter.x, baseCenter.y - height)
        lineTo(baseCenter.x + halfW * 0.52f, baseCenter.y - height * 0.62f)
        lineTo(baseCenter.x + halfW * 0.30f, baseCenter.y - height * 0.62f)
        lineTo(baseCenter.x + halfW * 0.78f, baseCenter.y - height * 0.30f)
        lineTo(baseCenter.x + halfW * 0.48f, baseCenter.y - height * 0.30f)
        lineTo(baseCenter.x + halfW, baseCenter.y)
        lineTo(baseCenter.x - halfW, baseCenter.y)
        lineTo(baseCenter.x - halfW * 0.48f, baseCenter.y - height * 0.30f)
        lineTo(baseCenter.x - halfW * 0.78f, baseCenter.y - height * 0.30f)
        lineTo(baseCenter.x - halfW * 0.30f, baseCenter.y - height * 0.62f)
        lineTo(baseCenter.x - halfW * 0.52f, baseCenter.y - height * 0.62f)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawGiftBox(
    center: Offset,
    boxSize: Float,
    rotationDeg: Float,
    boxColor: Color,
    ribbonColor: Color
) {
    val half = boxSize * 0.5f
    val ribbonW = boxSize * 0.20f
    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = rotationDeg, pivot = Offset.Zero)
    }) {
        // Main gift parcel
        drawRoundRect(
            color = boxColor,
            topLeft = Offset(-half, -half),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(2.4f * density, 2.4f * density)
        )
        // Crossed satin ribbons
        drawRect(
            color = ribbonColor,
            topLeft = Offset(-ribbonW * 0.5f, -half),
            size = Size(ribbonW, boxSize)
        )
        drawRect(
            color = ribbonColor,
            topLeft = Offset(-half, -ribbonW * 0.5f),
            size = Size(boxSize, ribbonW)
        )
        // Twin bow loops on top
        val bowStroke = Stroke(width = 1.5f * density, cap = StrokeCap.Round)
        drawOval(
            color = ribbonColor,
            topLeft = Offset(-half * 0.68f, -half - boxSize * 0.28f),
            size = Size(half * 0.66f, boxSize * 0.30f),
            style = bowStroke
        )
        drawOval(
            color = ribbonColor,
            topLeft = Offset(0.02f * half, -half - boxSize * 0.28f),
            size = Size(half * 0.66f, boxSize * 0.30f),
            style = bowStroke
        )
    }
}

// ---------------------------------------------------------------------------
// 4. SINTERKLAAS (ROND 5 DECEMBER)
// ---------------------------------------------------------------------------

private fun DrawScope.drawSinterklaasNight(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val alphaScale = if (isDark) 1.0f else 0.78f

    // Moonlit Dutch stepped-gable (trapgevel) canal houses along bottom horizon
    val roofColor = if (isDark) Color(0xFF141B30).copy(alpha = 0.68f) else Color(0xFF2B3A55).copy(alpha = 0.36f)
    val windowGlow = Color(0xFFFFCA66).copy(alpha = 0.42f * alphaScale)
    val baseY = size.height
    val w = size.width

    val skyline = Path().apply {
        moveTo(0f, baseY)
        lineTo(0f, baseY - 38f * density)
        // Left stepped gable (trapgevel)
        lineTo(w * 0.05f, baseY - 38f * density)
        lineTo(w * 0.05f, baseY - 48f * density)
        lineTo(w * 0.09f, baseY - 48f * density)
        lineTo(w * 0.09f, baseY - 58f * density)
        lineTo(w * 0.14f, baseY - 58f * density)
        lineTo(w * 0.14f, baseY - 48f * density)
        lineTo(w * 0.18f, baseY - 48f * density)
        lineTo(w * 0.18f, baseY - 34f * density)
        // Chimney
        lineTo(w * 0.21f, baseY - 34f * density)
        lineTo(w * 0.21f, baseY - 46f * density)
        lineTo(w * 0.24f, baseY - 46f * density)
        lineTo(w * 0.24f, baseY - 30f * density)
        // Mid lower roof
        lineTo(w * 0.70f, baseY - 26f * density)
        // Right Dutch pointed gable + stepped gable
        lineTo(w * 0.75f, baseY - 50f * density)
        lineTo(w * 0.80f, baseY - 32f * density)
        lineTo(w * 0.83f, baseY - 32f * density)
        lineTo(w * 0.83f, baseY - 46f * density)
        lineTo(w * 0.87f, baseY - 46f * density)
        lineTo(w * 0.87f, baseY - 60f * density)
        lineTo(w * 0.93f, baseY - 60f * density)
        lineTo(w * 0.93f, baseY - 46f * density)
        lineTo(w * 0.97f, baseY - 46f * density)
        lineTo(w * 0.97f, baseY - 36f * density)
        lineTo(w, baseY - 36f * density)
        lineTo(w, baseY)
        close()
    }
    drawPath(skyline, color = roofColor)

    // Warm cozy glowing windows in the canal houses
    val windows = listOf(
        Offset(w * 0.105f, baseY - 36f * density),
        Offset(w * 0.125f, baseY - 36f * density),
        Offset(w * 0.885f, baseY - 38f * density),
        Offset(w * 0.910f, baseY - 38f * density),
        Offset(w * 0.745f, baseY - 28f * density)
    )
    windows.forEach { pt ->
        drawRoundRect(
            color = windowGlow,
            topLeft = pt,
            size = Size(5.5f * density, 8.5f * density),
            cornerRadius = CornerRadius(1.2f * density, 1.2f * density)
        )
    }

    // Iconic crimson-and-gold Sinterklaas mijter glowing softly above the right rooftop
    val mx = w * 0.90f
    val my = baseY - 66f * density
    val mh = 22f * density
    val mw = 16f * density
    val mijterPath = Path().apply {
        moveTo(mx - mw * 0.45f, my)
        lineTo(mx - mw * 0.55f, my - mh * 0.45f)
        quadraticTo(mx - mw * 0.35f, my - mh * 0.85f, mx, my - mh)
        quadraticTo(mx + mw * 0.35f, my - mh * 0.85f, mx + mw * 0.55f, my - mh * 0.45f)
        lineTo(mx + mw * 0.45f, my)
        close()
    }
    drawPath(mijterPath, color = Color(0xFFD32F2F).copy(alpha = 0.58f * alphaScale))
    // Golden cross on the mijter
    val gold = Color(0xFFFFD54F).copy(alpha = 0.78f * alphaScale)
    drawLine(
        color = gold,
        start = Offset(mx, my - mh * 0.82f),
        end = Offset(mx, my - mh * 0.15f),
        strokeWidth = 1.8f * density,
        cap = StrokeCap.Round
    )
    drawLine(
        color = gold,
        start = Offset(mx - mw * 0.32f, my - mh * 0.50f),
        end = Offset(mx + mw * 0.32f, my - mh * 0.50f),
        strokeWidth = 1.8f * density,
        cap = StrokeCap.Round
    )

    // Drifting pepernoten / kruidnoten (spiced golden-brown domes)
    for (i in 0 until 14) {
        val xSeed = ((i * 71 + 21) % 94 + 3) / 100f
        val ySeed = ((i * 39 + 13) % 100) / 100f
        val yProg = if (reducedMotion) ySeed else (ySeed + phase * (0.95f + (i % 3) * 0.25f)) % 1.06f
        val sway = if (reducedMotion) 0f else sin(phase * 3f * PI.toFloat() + i * 1.1f) * 10f * density
        val px = xSeed * w + sway
        val py = (yProg - 0.03f) * size.height * 0.88f
        val r = (4.2f + (i % 3) * 1.1f) * density
        val fade = (1f - abs(yProg - 0.48f) * 0.65f).coerceIn(0.22f, 1f) * cardZoneSubtlety(px, py)
        // Kruidnoot body + warm speculaas highlight
        drawOval(
            color = Color(0xFFB56E34).copy(alpha = 0.38f * fade * alphaScale),
            topLeft = Offset(px - r, py - r * 0.78f),
            size = Size(r * 2f, r * 1.56f)
        )
        drawCircle(
            color = Color(0xFFE5A462).copy(alpha = 0.28f * fade * alphaScale),
            radius = r * 0.35f,
            center = Offset(px - r * 0.25f, py - r * 0.22f)
        )
    }

    // Floating Pakjesavond wrapped pakjes (red, orange, and gold!)
    val pakjes = listOf(
        Color(0xFFD63230) to Color(0xFFFFD54F),
        Color(0xFFFF8A1D) to Color(0xFFFFF3C4),
        Color(0xFF8E24AA) to Color(0xFFFFD54F)
    )
    for (i in 0 until 6) {
        val xSeed = ((i * 83 + 11) % 88 + 6) / 100f
        val ySeed = ((i * 59 + 19) % 100) / 100f
        val yProg = if (reducedMotion) ySeed else (ySeed + phase * (0.68f + (i % 2) * 0.18f)) % 1.08f
        val px = xSeed * w + if (reducedMotion) 0f else cos(phase * 3f * PI.toFloat() + i * 1.6f) * 12f * density
        val py = (yProg - 0.04f) * size.height * 0.86f
        val sub = cardZoneSubtlety(px, py)
        val rot = if (reducedMotion) ((i % 3) - 1) * 10f else sin(phase * 4f * PI.toFloat() + i * 2f) * 16f
        val (boxC, ribC) = pakjes[i % pakjes.size]
        drawGiftBox(
            center = Offset(px, py),
            boxSize = (13f + (i % 2) * 2.5f) * density,
            rotationDeg = rot,
            boxColor = boxC.copy(alpha = 0.36f * alphaScale * sub),
            ribbonColor = ribC.copy(alpha = 0.48f * alphaScale * sub)
        )
    }

    // Golden winter night starlight sparkles
    for (i in 0 until 8) {
        val sx = (((i * 89 + 17) % 92) + 4) / 100f * w
        val sy = (((i * 37 + 9) % 45) + 6) / 100f * size.height
        val twinkle = if (reducedMotion) 0.7f else 0.3f + 0.7f * (0.5f + 0.5f * sin(phase * 6f * PI.toFloat() + i * 1.5f))
        drawStarAccent(
            center = Offset(sx, sy),
            outerRadius = (4.2f + (i % 2) * 1.6f) * density,
            innerRadius = 1.6f * density,
            points = 4,
            color = Color(0xFFFFE082).copy(alpha = 0.52f * twinkle * alphaScale)
        )
    }
}

// ---------------------------------------------------------------------------
// 5. LENTE · BLOESEM & TULPEN
// ---------------------------------------------------------------------------

private fun DrawScope.drawSpringBlossoms(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val petals = listOf(
        Color(0xFFFFB7D5),
        Color(0xFFFF92BE),
        Color(0xFFFFE6F0),
        Color(0xFFFFCBD9)
    )
    val baseAlpha = if (isDark) 0.38f else 0.46f

    // Drifting cherry & apple blossom petals
    for (i in 0 until 20) {
        val xSeed = ((i * 61 + 23) % 100) / 100f
        val ySeed = ((i * 41 + 7) % 100) / 100f
        val depth = if (i % 3 == 0) 1.2f else 0.8f
        val yProg = if (reducedMotion) ySeed else (ySeed + phase * (0.85f + (i % 3) * 0.22f)) % 1.06f
        val xDrift = if (reducedMotion) 0f else yProg * size.width * 0.16f + sin(phase * 4f * PI.toFloat() + i * 1.2f) * 16f * density
        val x = (xSeed * size.width + xDrift) % (size.width + 24f * density) - 12f * density
        val y = (yProg - 0.03f) * size.height * 0.94f
        val angle = if (reducedMotion) (i * 43f) % 360f else (i * 43f + phase * 320f * (if (i % 2 == 0) 1f else -1f)) % 360f
        val rx = 6.2f * depth * density
        val ry = 3.6f * depth * density
        val fade = (1f - abs(yProg - 0.48f) * 0.65f).coerceIn(0.2f, 1f) * cardZoneSubtlety(x, y)

        withTransform({
            translate(left = x, top = y)
            rotate(degrees = angle, pivot = Offset.Zero)
        }) {
            val petal = Path().apply {
                moveTo(-rx, 0f)
                cubicTo(-rx * 0.4f, -ry * 1.3f, rx * 0.6f, -ry, rx, 0f)
                cubicTo(rx * 0.6f, ry, -rx * 0.4f, ry * 1.3f, -rx, 0f)
                close()
            }
            drawPath(petal, color = petals[i % petals.size].copy(alpha = baseAlpha * fade))
        }
    }

    // Subtle Dutch tulip silhouette accents along the bottom edge
    val tulipColors = listOf(Color(0xFFFF6B8B), Color(0xFFFFD54F), Color(0xFFFF8A65), Color(0xFFF06292))
    val stemColor = Color(0xFF4CAF50).copy(alpha = if (isDark) 0.34f else 0.38f)
    val positions = listOf(0.08f, 0.15f, 0.84f, 0.91f)
    positions.forEachIndexed { idx, xFrac ->
        val tx = size.width * xFrac
        val stemH = (26f + (idx % 2) * 10f) * density
        val sway = if (reducedMotion) 0f else sin(phase * 3f * PI.toFloat() + idx * 1.3f) * 3.5f * density
        drawLine(
            color = stemColor,
            start = Offset(tx, size.height),
            end = Offset(tx + sway, size.height - stemH),
            strokeWidth = 2.0f * density,
            cap = StrokeCap.Round
        )
        val cupCenter = Offset(tx + sway, size.height - stemH)
        val r = 6.5f * density
        val cup = Path().apply {
            moveTo(cupCenter.x - r, cupCenter.y - r * 0.8f)
            quadraticTo(cupCenter.x - r * 0.9f, cupCenter.y + r * 0.5f, cupCenter.x, cupCenter.y + r * 0.35f)
            quadraticTo(cupCenter.x + r * 0.9f, cupCenter.y + r * 0.5f, cupCenter.x + r, cupCenter.y - r * 0.8f)
            lineTo(cupCenter.x + r * 0.38f, cupCenter.y - r * 0.25f)
            lineTo(cupCenter.x, cupCenter.y - r * 0.95f)
            lineTo(cupCenter.x - r * 0.38f, cupCenter.y - r * 0.25f)
            close()
        }
        drawPath(cup, color = tulipColors[idx % tulipColors.size].copy(alpha = if (isDark) 0.44f else 0.48f))
    }
}

// ---------------------------------------------------------------------------
// 6. KONINGSDAG (26-27 APRIL)
// ---------------------------------------------------------------------------

private fun DrawScope.drawKoningsdagCelebration(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val alphaBoost = if (isDark) 0.58f else 0.52f
    // Festive Dutch pennant bunting along the top curve
    val pennantColors = listOf(
        Color(0xFFFF7A00), // Oranje
        Color(0xFFD92B2B), // Rood
        Color(0xFFF5F8FF), // Wit
        Color(0xFF1E56C4)  // Blauw
    )
    val startY = size.height * 0.03f
    val sagY = size.height * 0.08f
    val count = 10
    for (p in 0 until count) {
        val t1 = p / count.toFloat()
        val t2 = (p + 0.82f) / count.toFloat()
        val tm = (t1 + t2) * 0.5f
        val x1 = t1 * size.width
        val x2 = t2 * size.width
        val y1 = (1f - t1) * (1f - t1) * startY + 2f * (1f - t1) * t1 * sagY + t1 * t1 * startY
        val y2 = (1f - t2) * (1f - t2) * startY + 2f * (1f - t2) * t2 * sagY + t2 * t2 * startY
        val flutter = if (reducedMotion) 0f else sin(phase * 6f * PI.toFloat() + p * 0.9f) * 2.5f * density
        val flag = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
            lineTo(tm * size.width + flutter, (y1 + y2) * 0.5f + 13f * density)
            close()
        }
        drawPath(flag, color = pennantColors[p % pennantColors.size].copy(alpha = alphaBoost * 0.72f))
    }

    // Drifting orange & gold confetti ribbons
    val confetti = listOf(Color(0xFFFF7A00), Color(0xFFFFB300), Color(0xFFFF5252), Color(0xFF448AFF), Color(0xFFFFF3E0))
    for (i in 0 until 18) {
        val xSeed = ((i * 73 + 11) % 100) / 100f
        val ySeed = ((i * 37 + 19) % 100) / 100f
        val yProg = if (reducedMotion) ySeed else (ySeed + phase * (1.1f + (i % 3) * 0.28f)) % 1.06f
        val x = xSeed * size.width + if (reducedMotion) 0f else sin(phase * 5f * PI.toFloat() + i) * 14f * density
        val y = (yProg - 0.03f) * size.height * 0.92f
        val rot = if (reducedMotion) (i * 29f) % 180f else (i * 29f + phase * 480f) % 360f
        val fade = (1f - abs(yProg - 0.45f) * 0.7f).coerceIn(0.18f, 1f) * cardZoneSubtlety(x, y)
        withTransform({
            translate(left = x, top = y)
            rotate(degrees = rot, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                color = confetti[i % confetti.size].copy(alpha = alphaBoost * 0.75f * fade),
                topLeft = Offset(-4.5f * density, -2f * density),
                size = Size(9f * density, 4f * density),
                cornerRadius = CornerRadius(1.2f * density, 1.2f * density)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 7. OUD & NIEUW · VUURWERK & CHAMPAGNESPRANKELS
// ---------------------------------------------------------------------------

private fun DrawScope.drawNewYearFireworks(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val alphaScale = if (isDark) 1.0f else 0.72f
    val bursts = listOf(
        Triple(Offset(0.24f, 0.22f), Color(0xFFFFD86B), 0.00f),
        Triple(Offset(0.76f, 0.18f), Color(0xFF5CE1FF), 0.28f),
        Triple(Offset(0.52f, 0.30f), Color(0xFFFF6FA8), 0.56f),
        Triple(Offset(0.82f, 0.36f), Color(0xFFFFA84C), 0.80f)
    )

    bursts.forEachIndexed { idx, (normCenter, color, offsetPhase) ->
        val localP = if (reducedMotion) {
            0.55f
        } else {
            ((phase * 2.5f + offsetPhase) % 1f)
        }
        val expand = (localP / 0.82f).coerceIn(0f, 1f)
        val fade = if (localP < 0.2f) {
            localP / 0.2f
        } else {
            (1f - (localP - 0.2f) / 0.8f).coerceIn(0f, 1f)
        }
        if (fade > 0.02f) {
            val center = Offset(size.width * normCenter.x, size.height * normCenter.y)
            val maxR = size.width * (0.14f + (idx % 2) * 0.04f)
            val spokes = 14
            for (s in 0 until spokes) {
                val angle = (s.toFloat() / spokes) * 2f * PI.toFloat() + idx * 0.4f
                val innerR = maxR * (expand * 0.42f)
                val outerR = maxR * expand
                val gravity = expand * expand * 10f * density
                val p1 = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR + gravity * 0.4f)
                val p2 = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR + gravity)
                drawLine(
                    color = color.copy(alpha = 0.56f * fade * alphaScale),
                    start = p1,
                    end = p2,
                    strokeWidth = 1.6f * density,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f * fade * alphaScale),
                    radius = 1.6f * density,
                    center = p2
                )
            }
        }
    }

    // Rising golden champagne sparkles
    for (i in 0 until 14) {
        val xSeed = ((i * 67 + 13) % 94 + 3) / 100f
        val ySeed = ((i * 43 + 7) % 100) / 100f
        val yProg = if (reducedMotion) ySeed else 1f - ((ySeed + phase * (0.9f + (i % 3) * 0.25f)) % 1f)
        val x = xSeed * size.width + if (reducedMotion) 0f else sin(phase * 4f * PI.toFloat() + i) * 7f * density
        val y = size.height * (0.28f + yProg * 0.68f)
        drawCircle(
            color = Color(0xFFFFE599).copy(alpha = 0.34f * alphaScale),
            radius = (1.6f + (i % 2) * 1.1f) * density,
            center = Offset(x, y)
        )
    }
}

// ---------------------------------------------------------------------------
// 8. WINTER · VORST & IJSKRISTALLEN
// ---------------------------------------------------------------------------

private fun DrawScope.drawWinterFrostCrystals(
    phase: Float,
    isDark: Boolean,
    reducedMotion: Boolean
) {
    val crystalColor = if (isDark) Color(0xFFD4F1FF) else Color(0xFF4B94C4)
    val baseAlpha = if (isDark) 0.42f else 0.34f

    // Subtle icy frost glow along the bottom corners
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF8BE2FF).copy(alpha = if (isDark) 0.14f else 0.16f), Color.Transparent),
            center = Offset(0f, size.height),
            radius = size.width * 0.55f
        ),
        radius = size.width * 0.55f,
        center = Offset(0f, size.height)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF8BE2FF).copy(alpha = if (isDark) 0.12f else 0.14f), Color.Transparent),
            center = Offset(size.width, size.height),
            radius = size.width * 0.50f
        ),
        radius = size.width * 0.50f,
        center = Offset(size.width, size.height)
    )

    // True 6-pointed dendritic ice crystals drifting gently
    for (i in 0 until 14) {
        val xSeed = ((i * 71 + 17) % 94 + 3) / 100f
        val ySeed = ((i * 37 + 11) % 100) / 100f
        val depth = if (i % 3 == 0) 1.25f else 0.80f
        val yProg = if (reducedMotion) ySeed else (ySeed + phase * (0.65f + (i % 3) * 0.18f)) % 1.06f
        val sway = if (reducedMotion) 0f else sin(phase * 3f * PI.toFloat() + i * 1.3f) * 14f * density
        val cx = xSeed * size.width + sway
        val cy = (yProg - 0.03f) * size.height * 0.92f
        val rot = if (reducedMotion) i * 15f else (i * 15f + phase * 180f * (if (i % 2 == 0) 1f else -1f)) % 360f
        val r = (6.8f * depth) * density
        val fade = (1f - abs(yProg - 0.48f) * 0.65f).coerceIn(0.20f, 1f) * cardZoneSubtlety(cx, cy)
        val c = crystalColor.copy(alpha = baseAlpha * 0.78f * fade)

        withTransform({
            translate(left = cx, top = cy)
            rotate(degrees = rot, pivot = Offset.Zero)
        }) {
            for (arm in 0 until 6) {
                val rad = Math.toRadians(arm * 60.0)
                val dx = cos(rad).toFloat()
                val dy = sin(rad).toFloat()
                drawLine(
                    color = c,
                    start = Offset.Zero,
                    end = Offset(dx * r, dy * r),
                    strokeWidth = 1.1f * density,
                    cap = StrokeCap.Round
                )
                // Tiny V-branch on each crystal arm
                val branchBase = Offset(dx * r * 0.58f, dy * r * 0.58f)
                val bLen = r * 0.30f
                val leftRad = rad + Math.toRadians(40.0)
                val rightRad = rad - Math.toRadians(40.0)
                drawLine(
                    color = c,
                    start = branchBase,
                    end = Offset(branchBase.x + cos(leftRad).toFloat() * bLen, branchBase.y + sin(leftRad).toFloat() * bLen),
                    strokeWidth = 0.9f * density,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = c,
                    start = branchBase,
                    end = Offset(branchBase.x + cos(rightRad).toFloat() * bLen, branchBase.y + sin(rightRad).toFloat() * bLen),
                    strokeWidth = 0.9f * density,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared helpers
// ---------------------------------------------------------------------------

/**
 * Gently softens seasonal particles passing behind the central card column so text
 * stays razor-sharp while the upper sky, side margins, and bottom horizon stay vivid.
 */
private fun DrawScope.cardZoneSubtlety(x: Float, y: Float): Float {
    if (size.width <= 0f || size.height <= 0f) return 1f
    val nx = (x / size.width).coerceIn(0f, 1f)
    val ny = (y / size.height).coerceIn(0f, 1f)
    val inCentralY = when {
        ny < 0.14f -> 0f
        ny < 0.24f -> (ny - 0.14f) / 0.10f
        ny <= 0.80f -> 1f
        ny < 0.90f -> (0.90f - ny) / 0.10f
        else -> 0f
    }
    val inCentralX = when {
        nx < 0.06f || nx > 0.94f -> 0f
        nx < 0.16f -> (nx - 0.06f) / 0.10f
        nx > 0.84f -> (0.94f - nx) / 0.10f
        else -> 1f
    }
    val cardOverlap = inCentralX * inCentralY
    return 1f - (0.68f * cardOverlap)
}

private fun DrawScope.drawStarAccent(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    points: Int,
    color: Color
) {
    val path = Path()
    val total = points * 2
    for (i in 0 until total) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = (i * PI / points) - PI / 2.0
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}
