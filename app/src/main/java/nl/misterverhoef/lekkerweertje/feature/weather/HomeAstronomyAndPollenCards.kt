package nl.misterverhoef.lekkerweertje.feature.weather

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.AstronomyAndPollenCalculator
import nl.misterverhoef.lekkerweertje.core.domain.PollenInfo
import nl.misterverhoef.lekkerweertje.core.domain.PollenRiskLevel
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRed
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SunAndMoonArcCard(
    snapshot: WeatherSnapshot,
    location: SavedLocation,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val today = snapshot.daily.firstOrNull() ?: return
    val summary = remember(today.sunriseIso, today.sunsetIso, snapshot.current.observationTimeIso, location.timezone) {
        AstronomyAndPollenCalculator.buildSunMoonSummary(
            sunriseIso = today.sunriseIso,
            sunsetIso = today.sunsetIso,
            observationTimeIso = snapshot.current.observationTimeIso,
            timezoneId = location.timezone
        )
    }

    GlassCard(modifier = modifier.testTag("sun_moon_arc_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WbTwilight,
                    contentDescription = null,
                    tint = AlertYellow,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Zon & Maan",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
            }
            Text(
                text = summary.statusLabelNl,
                style = MaterialTheme.typography.labelMedium,
                color = if (summary.isSunUp) AlertYellow else glass.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(10.dp))

        // Solar trajectory canvas with live sun position orb
        SunArcCanvas(
            sunProgress = summary.sunProgress,
            isSunUp = summary.isSunUp,
            horizonColor = glass.border,
            accentColor = glass.accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        )

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text("Zonsopkomst", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Text(
                    text = summary.sunriseLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            Text(
                text = summary.daylightDurationLabel,
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
            Column(horizontalAlignment = Alignment.End) {
                Text("Zonsondergang", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Text(
                    text = summary.sunsetLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = glass.borderSubtle)
        Spacer(Modifier.height(10.dp))

        // Golden Hour + Twilight + Moon phase row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.surfaceBottom)
                    .border(1.dp, glass.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Gouden uur",
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertYellow
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Avond ${summary.eveningGoldenHourLabel}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Schemering ${summary.duskLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.surfaceBottom)
                    .border(1.dp, glass.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MoonPhaseDisc(
                    phaseFraction = summary.moonPhaseFraction,
                    litColor = Color(0xFFF3F6FF),
                    darkColor = Color(0xFF1A2233),
                    ringColor = glass.border,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = summary.moonPhaseNameNl,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.moonIlluminationPercent}% verlicht",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SunArcCanvas(
    sunProgress: Float,
    isSunUp: Boolean,
    horizonColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val padX = 18.dp.toPx()
        val horizonY = size.height * 0.78f
        val arcTopY = size.height * 0.14f
        val arcWidth = (size.width - padX * 2f).coerceAtLeast(1f)
        val arcHeight = (horizonY - arcTopY).coerceAtLeast(1f)

        // Dashed horizon baseline
        drawLine(
            color = horizonColor.copy(alpha = 0.7f),
            start = Offset(padX * 0.5f, horizonY),
            end = Offset(size.width - padX * 0.5f, horizonY),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )

        // Full dotted trajectory curve (sine arch from 0..1)
        val fullPath = Path()
        val steps = 48
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = padX + t * arcWidth
            val y = horizonY - sin(t * PI).toFloat() * arcHeight
            if (i == 0) fullPath.moveTo(x, y) else fullPath.lineTo(x, y)
        }
        drawPath(
            path = fullPath,
            color = horizonColor.copy(alpha = 0.55f),
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        )

        // Illuminated daylight portion up to current progress
        val clampedProgress = sunProgress.coerceIn(0f, 1f)
        if (clampedProgress > 0.01f) {
            val activePath = Path()
            val fillPath = Path()
            val activeSteps = (steps * clampedProgress).toInt().coerceAtLeast(2)
            for (i in 0..activeSteps) {
                val t = (i.toFloat() / activeSteps.toFloat()) * clampedProgress
                val x = padX + t * arcWidth
                val y = horizonY - sin(t * PI).toFloat() * arcHeight
                if (i == 0) {
                    activePath.moveTo(x, y)
                    fillPath.moveTo(x, horizonY)
                    fillPath.lineTo(x, y)
                } else {
                    activePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            val endX = padX + clampedProgress * arcWidth
            fillPath.lineTo(endX, horizonY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        AlertYellow.copy(alpha = 0.22f),
                        AlertYellow.copy(alpha = 0.02f)
                    ),
                    startY = arcTopY,
                    endY = horizonY
                )
            )

            drawPath(
                path = activePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(AlertOrange, AlertYellow, AlertOrange)
                ),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Horizon sunrise & sunset ticks
        drawCircle(color = AlertOrange, radius = 3.5.dp.toPx(), center = Offset(padX, horizonY))
        drawCircle(color = AlertOrange, radius = 3.5.dp.toPx(), center = Offset(padX + arcWidth, horizonY))

        // Live sun orb (or subtle night marker below horizon)
        if (isSunUp) {
            val sunX = padX + clampedProgress * arcWidth
            val sunY = horizonY - sin(clampedProgress * PI).toFloat() * arcHeight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AlertYellow.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(sunX, sunY),
                    radius = 18.dp.toPx()
                ),
                radius = 18.dp.toPx(),
                center = Offset(sunX, sunY)
            )
            drawCircle(
                color = Color(0xFFFFF4C2),
                radius = 7.dp.toPx(),
                center = Offset(sunX, sunY)
            )
            drawCircle(
                color = AlertYellow,
                radius = 7.dp.toPx(),
                center = Offset(sunX, sunY),
                style = Stroke(width = 2.dp.toPx())
            )
        } else {
            val nightX = if (sunProgress < 0f) padX else padX + arcWidth
            val nightY = horizonY + 8.dp.toPx()
            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = 7.dp.toPx(),
                center = Offset(nightX, nightY)
            )
            drawCircle(
                color = accentColor,
                radius = 3.5.dp.toPx(),
                center = Offset(nightX, nightY)
            )
        }
    }
}

@Composable
private fun MoonPhaseDisc(
    phaseFraction: Float,
    litColor: Color,
    darkColor: Color,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f - 1.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val rect = Rect(
            left = center.x - radius,
            top = center.y - radius,
            right = center.x + radius,
            bottom = center.y + radius
        )

        // Base dark disc
        drawCircle(color = darkColor, radius = radius, center = center)

        // Lit hemisphere (right half while waxing 0..0.5, left half while waning 0.5..1)
        val waxing = phaseFraction <= 0.5f
        val startAngle = if (waxing) -90f else 90f
        drawArc(
            color = litColor,
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = rect.topLeft,
            size = Size(rect.width, rect.height)
        )

        // Terminator ellipse carving shadow or adding gibbous light
        val phaseAngle = phaseFraction * 2.0 * PI
        val k = cos(phaseAngle).toFloat() // +1 new moon, 0 quarter, -1 full moon
        val ellipseHalfWidth = radius * abs(k)
        val ellipseColor = if (k > 0f) darkColor else litColor
        if (ellipseHalfWidth > 0.5f) {
            drawOval(
                color = ellipseColor,
                topLeft = Offset(center.x - ellipseHalfWidth, center.y - radius),
                size = Size(ellipseHalfWidth * 2f, radius * 2f)
            )
        }

        drawCircle(
            color = ringColor.copy(alpha = 0.8f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.2.dp.toPx())
        )
    }
}

@Composable
fun PollenHayFeverCard(
    pollen: PollenInfo,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    var expanded by remember { mutableStateOf(false) }
    val summary = remember(pollen) { AstronomyAndPollenCalculator.evaluatePollen(pollen) }

    val statusColor = when (summary.overallLevel) {
        PollenRiskLevel.NONE -> StatusGreen
        PollenRiskLevel.LOW -> StatusGreen
        PollenRiskLevel.MODERATE -> AlertYellow
        PollenRiskLevel.HIGH -> AlertOrange
        PollenRiskLevel.VERY_HIGH -> AlertRed
    }

    GlassCard(
        onClick = { expanded = !expanded },
        modifier = modifier.testTag("pollen_hay_fever_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Grass,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Pollen & Hooikoorts (CAMS Europa)",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = summary.headlineNl,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.20f))
                    .border(1.dp, statusColor.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = summary.overallLevel.badgeNl,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Inklappen" else "Pollendetails bekijken",
                tint = glass.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 12.dp)) {
                HorizontalDivider(color = glass.borderSubtle)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = summary.adviceNl,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.species.forEach { species ->
                        val barColor = when (species.level) {
                            PollenRiskLevel.NONE, PollenRiskLevel.LOW -> StatusGreen
                            PollenRiskLevel.MODERATE -> AlertYellow
                            PollenRiskLevel.HIGH -> AlertOrange
                            PollenRiskLevel.VERY_HIGH -> AlertRed
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = species.nameNl,
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary,
                                modifier = Modifier.width(74.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(glass.borderSubtle)
                            ) {
                                val visualFrac = if (species.grainsPerCubicMeter > 0.0) {
                                    species.fillFraction.coerceAtLeast(0.05f)
                                } else {
                                    0f
                                }
                                if (visualFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(visualFrac)
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = AstronomyAndPollenCalculator.formatGrains(species.grainsPerCubicMeter),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary,
                                modifier = Modifier.width(86.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
