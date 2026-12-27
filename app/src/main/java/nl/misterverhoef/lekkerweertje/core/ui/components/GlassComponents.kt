package nl.misterverhoef.lekkerweertje.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.GlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalReducedMotion
import nl.misterverhoef.lekkerweertje.core.ui.theme.SkyAccent
import kotlin.math.cos
import kotlin.math.sin

/**
 * Applies multi-layered OLED Liquid Crystal Glass optics:
 * 1. Ultra-transparent atmosphere-tinted crystal base fill
 * 2. Pronounced diagonal top-left specular refraction sheen + subtle bottom-right counter-caustic
 * 3. Prismatic dual-tone luminous border (bright specular top-left rim melting into delicate bottom edge)
 */
fun Modifier.liquidCrystalSurface(
    glass: GlassPalette,
    shape: Shape,
    borderColorOverride: Color? = null,
    isNavBar: Boolean = false
): Modifier {
    val topFill = if (isNavBar) glass.navBackground else glass.surfaceTop
    val bottomFill = if (isNavBar) glass.navBackground.copy(alpha = (glass.navBackground.alpha * 0.92f)) else glass.surfaceBottom
    val topRim = borderColorOverride?.copy(alpha = 0.78f)
        ?: if (isNavBar) glass.navBorderHighlight else glass.borderHighlight
    val midRim = borderColorOverride?.copy(alpha = 0.34f) ?: glass.border
    val botRim = borderColorOverride?.copy(alpha = 0.14f) ?: glass.borderBottom

    val veilTop = if (isNavBar) {
        Color.Transparent
    } else if (glass.isDark) {
        Color(0xFF040B16).copy(alpha = 0.56f)
    } else {
        Color.White.copy(alpha = 0.34f)
    }
    val veilBottom = if (isNavBar) {
        Color.Transparent
    } else if (glass.isDark) {
        Color(0xFF02060E).copy(alpha = 0.68f)
    } else {
        Color.White.copy(alpha = 0.22f)
    }

    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                colors = listOf(veilTop, veilBottom)
            )
        )
        .background(
            Brush.verticalGradient(
                colors = listOf(topFill, bottomFill)
            )
        )
        .drawBehind {
            // Diagonal top-left crystal specular sheen
            drawRect(
                brush = Brush.linearGradient(
                    0.0f to glass.specularHighlight.copy(alpha = if (isNavBar) glass.specularHighlight.alpha * 0.75f else glass.specularHighlight.alpha),
                    0.26f to glass.specularHighlight.copy(alpha = glass.specularHighlight.alpha * 0.22f),
                    0.52f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to glass.specularSecondary,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            // Crisp top liquid light meniscus catching overhead sky glow
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to glass.specularHighlight.copy(alpha = glass.specularHighlight.alpha * 0.62f),
                    0.18f to Color.Transparent,
                    startY = 0f,
                    endY = size.height * 0.24f
                )
            )
        }
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                0.0f to topRim,
                0.42f to midRim,
                1.0f to botRim,
                start = Offset(0f, 0f),
                end = Offset(0f, Float.POSITIVE_INFINITY)
            ),
            shape = shape
        )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalGlassPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .fillMaxWidth()
        .liquidCrystalSurface(
            glass = glass,
            shape = shape,
            borderColorOverride = borderColor
        )

    val interactiveModifier = if (onClick != null) {
        baseModifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        baseModifier
    }

    Column(
        modifier = interactiveModifier.padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    badgeColor: Color = AlertOrange
) {
    val glass = LocalGlassPalette.current
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .liquidCrystalSurface(glass = glass, shape = CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = glass.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF020810)
                )
            }
        }
    }
}

@Composable
fun GlassStatusBanner(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.CloudOff,
    accentColor: Color = AlertYellow,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glass = LocalGlassPalette.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        borderColor = accentColor.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = accentColor),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun GlassShimmerCard(
    height: Dp = 110.dp,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val reducedMotion = LocalReducedMotion.current
    val alpha = if (reducedMotion) {
        0.08f
    } else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        transition.animateFloat(
            initialValue = 0.04f,
            targetValue = 0.13f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "shimmerAlpha"
        ).value
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(glass.textPrimary.copy(alpha = alpha))
            .border(1.dp, glass.borderSubtle, RoundedCornerShape(24.dp))
    )
}

@Composable
fun GlassErrorCard(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    GlassCard(
        modifier = modifier,
        borderColor = AlertOrange.copy(alpha = 0.50f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = AlertOrange,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                Spacer(Modifier.height(2.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
        }
        Spacer(Modifier.height(10.dp))
        TextButton(
            onClick = onRetry,
            modifier = Modifier
                .align(Alignment.End)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("retry_button")
        ) {
            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Opnieuw proberen")
        }
    }
}

/**
 * Clean custom vector/Canvas weather glyph so primary weather visuals stay consistent
 * across Android devices without relying on system emoji rendering.
 */
@Composable
fun WeatherGlyph(
    weatherCode: Int,
    isDay: Boolean,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
    contentDescriptionText: String? = null
) {
    val semanticsModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }
    Canvas(modifier = semanticsModifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sunColor = Color(0xFFFFD166)
        val sunGlow = Color(0xFFFFB703)
        val cloudLight = Color(0xFFF3F9FF)
        val cloudTint = Color(0xFFB7DFF7)
        val rainColor = SkyAccent
        val moonColor = Color(0xFFE5F2FF)

        fun drawSun(cx: Float, cy: Float, r: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(sunColor, sunGlow),
                    center = Offset(cx, cy),
                    radius = r
                ),
                radius = r,
                center = Offset(cx, cy)
            )
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45).toDouble())
                val start = Offset(
                    cx + (cos(angle) * r * 1.25f).toFloat(),
                    cy + (sin(angle) * r * 1.25f).toFloat()
                )
                val end = Offset(
                    cx + (cos(angle) * r * 1.58f).toFloat(),
                    cy + (sin(angle) * r * 1.58f).toFloat()
                )
                drawLine(
                    color = sunColor.copy(alpha = 0.85f),
                    start = start,
                    end = end,
                    strokeWidth = w * 0.055f,
                    cap = StrokeCap.Round
                )
            }
        }

        fun drawMoon(cx: Float, cy: Float, r: Float) {
            drawCircle(color = moonColor, radius = r, center = Offset(cx, cy))
            drawCircle(
                color = Color(0xFF040A16),
                radius = r * 0.82f,
                center = Offset(cx + r * 0.42f, cy - r * 0.25f)
            )
        }

        fun drawCloud(offsetY: Float = 0f, dark: Boolean = false) {
            val baseColor = if (dark) Color(0xFF9AC0DC) else cloudLight
            val shadowColor = if (dark) Color(0xFF6B93B3) else cloudTint
            drawCircle(color = shadowColor, radius = w * 0.20f, center = Offset(w * 0.34f, h * 0.56f + offsetY))
            drawCircle(color = baseColor, radius = w * 0.25f, center = Offset(w * 0.54f, h * 0.48f + offsetY))
            drawCircle(color = baseColor, radius = w * 0.18f, center = Offset(w * 0.72f, h * 0.58f + offsetY))
            drawRoundRect(
                color = baseColor,
                topLeft = Offset(w * 0.22f, h * 0.52f + offsetY),
                size = Size(w * 0.58f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
            )
        }

        fun drawRainDrops(heavy: Boolean) {
            val count = if (heavy) 4 else 3
            val startX = if (heavy) 0.26f else 0.31f
            val step = if (heavy) 0.15f else 0.18f
            for (i in 0 until count) {
                val x = w * (startX + i * step)
                val y = h * (if (i % 2 == 0) 0.74f else 0.78f)
                drawLine(
                    color = rainColor,
                    start = Offset(x, y),
                    end = Offset(x - w * 0.05f, y + h * 0.14f),
                    strokeWidth = w * 0.06f,
                    cap = StrokeCap.Round
                )
            }
        }

        when {
            weatherCode == 0 -> {
                if (isDay) drawSun(w * 0.5f, h * 0.5f, w * 0.24f)
                else drawMoon(w * 0.5f, h * 0.5f, w * 0.26f)
            }
            weatherCode in listOf(1, 2) -> {
                if (isDay) drawSun(w * 0.36f, h * 0.34f, w * 0.17f)
                else drawMoon(w * 0.36f, h * 0.34f, w * 0.18f)
                drawCloud(offsetY = h * 0.05f)
            }
            weatherCode == 3 -> {
                drawCloud(offsetY = -h * 0.04f, dark = true)
                drawCloud(offsetY = h * 0.04f, dark = false)
            }
            weatherCode in listOf(45, 48) -> {
                drawCloud(offsetY = -h * 0.10f, dark = true)
                for (i in 0..2) {
                    val y = h * (0.68f + i * 0.10f)
                    drawLine(
                        color = cloudTint.copy(alpha = 0.85f),
                        start = Offset(w * (0.18f + i * 0.05f), y),
                        end = Offset(w * (0.82f - i * 0.05f), y),
                        strokeWidth = w * 0.055f,
                        cap = StrokeCap.Round
                    )
                }
            }
            weatherCode in listOf(95, 96, 99) -> {
                drawCloud(offsetY = -h * 0.09f, dark = true)
                val bolt = Path().apply {
                    moveTo(w * 0.53f, h * 0.62f)
                    lineTo(w * 0.42f, h * 0.80f)
                    lineTo(w * 0.52f, h * 0.80f)
                    lineTo(w * 0.46f, h * 0.96f)
                    lineTo(w * 0.64f, h * 0.74f)
                    lineTo(w * 0.53f, h * 0.74f)
                    close()
                }
                drawPath(bolt, color = sunColor)
            }
            weatherCode in listOf(71, 73, 75, 77, 85, 86) -> {
                drawCloud(offsetY = -h * 0.08f, dark = false)
                listOf(0.32f, 0.50f, 0.68f).forEachIndexed { i, xFrac ->
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.048f,
                        center = Offset(w * xFrac, h * (if (i == 1) 0.84f else 0.77f))
                    )
                }
            }
            else -> {
                drawCloud(offsetY = -h * 0.09f, dark = weatherCode in listOf(65, 82))
                drawRainDrops(heavy = weatherCode in listOf(63, 65, 81, 82))
            }
        }
    }
}

data class NavTabSpec(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0,
    val badgeColor: Color? = null
)

@Composable
fun GlassBottomNavigationBar(
    tabs: List<NavTabSpec>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val barShape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidCrystalSurface(
                    glass = glass,
                    shape = barShape,
                    isNavBar = true
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val active = tab.id == selectedId
                val pillShape = RoundedCornerShape(20.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(pillShape)
                        .then(
                            if (active) {
                                Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                glass.activeChipBackground.copy(alpha = (glass.activeChipBackground.alpha * 1.25f).coerceAtMost(0.45f)),
                                                glass.activeChipBackground.copy(alpha = glass.activeChipBackground.alpha * 0.55f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(glass.borderHighlight, glass.borderBottom)
                                        ),
                                        shape = pillShape
                                    )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(role = Role.Tab) { onSelect(tab.id) }
                        .testTag("nav_tab_${tab.id}")
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box {
                        Icon(
                            imageVector = if (active) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (active) glass.accent else glass.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        if (tab.badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(tab.badgeColor ?: AlertOrange)
                                    .testTag("nav_badge_${tab.id}")
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (active) glass.textPrimary else glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun GlassNavigationRail(
    tabs: List<NavTabSpec>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val railShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(88.dp)
            .padding(vertical = 12.dp)
            .liquidCrystalSurface(
                glass = glass,
                shape = railShape,
                isNavBar = true
            )
            .padding(vertical = 16.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        tabs.forEach { tab ->
            val active = tab.id == selectedId
            val pillShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clip(pillShape)
                    .then(
                        if (active) {
                            Modifier
                                .background(glass.activeChipBackground)
                                .border(
                                    width = 0.8.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(glass.borderHighlight, glass.borderBottom)
                                    ),
                                    shape = pillShape
                                )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(role = Role.Tab) { onSelect(tab.id) }
                    .testTag("nav_rail_${tab.id}")
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box {
                    Icon(
                        imageVector = if (active) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = if (active) glass.accent else glass.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    if (tab.badgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(tab.badgeColor ?: AlertOrange)
                                .testTag("nav_rail_badge_${tab.id}")
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) glass.textPrimary else glass.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
