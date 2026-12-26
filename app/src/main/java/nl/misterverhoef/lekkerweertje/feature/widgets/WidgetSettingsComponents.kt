package nl.misterverhoef.lekkerweertje.feature.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.WeatherGlyph
import nl.misterverhoef.lekkerweertje.core.ui.components.liquidCrystalSurface
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalLiquidGlassScene
import nl.misterverhoef.lekkerweertje.core.ui.theme.OledLiquidGlassScene
import kotlin.math.roundToInt

/**
 * Shared OLED Liquid Crystal Glass controls for choosing widget display units (temperature,
 * wind, precipitation) and automatic background update intervals.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WidgetUnitsAndIntervalCard(
    title: String,
    subtitle: String,
    appPreferences: UserPreferences,
    defaultIntervalLabel: String?,
    selectedTemperature: TemperatureUnit?,
    selectedWind: WindUnit?,
    selectedPrecipitation: PrecipitationUnit?,
    selectedInterval: WidgetRefreshInterval?,
    includeDefaultIntervalChip: Boolean,
    tagPrefix: String,
    onTemperatureChange: (TemperatureUnit?) -> Unit,
    onWindChange: (WindUnit?) -> Unit,
    onPrecipitationChange: (PrecipitationUnit?) -> Unit,
    onIntervalChange: (WidgetRefreshInterval?) -> Unit
) {
    val glass = LocalGlassPalette.current

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 1. Update interval selector
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Update-interval (achtergrond)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary
            )
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (includeDefaultIntervalChip) {
                WidgetChoicePill(
                    label = if (defaultIntervalLabel != null) "Standaard ($defaultIntervalLabel)" else "Standaard",
                    selected = selectedInterval == null,
                    tag = "${tagPrefix}_interval_DEFAULT",
                    onClick = { onIntervalChange(null) }
                )
            }
            WidgetRefreshInterval.entries.forEach { interval ->
                WidgetChoicePill(
                    label = interval.shortLabelNl,
                    selected = selectedInterval == interval,
                    tag = "${tagPrefix}_interval_${interval.name}",
                    onClick = { onIntervalChange(interval) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Temperature unit
        Text(
            text = "Temperatuur",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetChoicePill(
                label = "Volg app (${appPreferences.temperatureUnit.symbol})",
                selected = selectedTemperature == null,
                tag = "${tagPrefix}_temp_APP",
                onClick = { onTemperatureChange(null) }
            )
            TemperatureUnit.entries.forEach { unit ->
                WidgetChoicePill(
                    label = unit.labelNl,
                    selected = selectedTemperature == unit,
                    tag = "${tagPrefix}_temp_${unit.name}",
                    onClick = { onTemperatureChange(unit) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 3. Wind speed unit
        Text(
            text = "Windsnelheid",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetChoicePill(
                label = "Volg app (${appPreferences.windUnit.symbol})",
                selected = selectedWind == null,
                tag = "${tagPrefix}_wind_APP",
                onClick = { onWindChange(null) }
            )
            WindUnit.entries.forEach { unit ->
                WidgetChoicePill(
                    label = unit.symbol,
                    selected = selectedWind == unit,
                    tag = "${tagPrefix}_wind_${unit.name}",
                    onClick = { onWindChange(unit) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4. Precipitation unit
        Text(
            text = "Neerslag",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetChoicePill(
                label = "Volg app (${appPreferences.precipitationUnit.symbol})",
                selected = selectedPrecipitation == null,
                tag = "${tagPrefix}_precip_APP",
                onClick = { onPrecipitationChange(null) }
            )
            PrecipitationUnit.entries.forEach { unit ->
                WidgetChoicePill(
                    label = unit.labelNl,
                    selected = selectedPrecipitation == unit,
                    tag = "${tagPrefix}_precip_${unit.name}",
                    onClick = { onPrecipitationChange(unit) }
                )
            }
        }
    }
}

@Composable
internal fun PlacedWidgetConfigureRow(
    typeLabel: String,
    summaryLine: String,
    appWidgetId: Int,
    onConfigure: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .liquidCrystalSurface(glass = glass, shape = RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onConfigure)
            .testTag("widget_hub_configure_$appWidgetId")
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Widgets,
            contentDescription = null,
            tint = glass.accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary
            )
            Text(
                text = summaryLine,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Widget instellen",
            tint = glass.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun WidgetChoicePill(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .background(if (selected) glass.activeChipBackground else glass.surfaceBottom)
            .border(
                width = 1.dp,
                color = if (selected) glass.borderHighlight else glass.border,
                shape = CircleShape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) glass.textPrimary else glass.textSecondary
        )
    }
}

private data class TransparencyPreset(
    val percent: Int,
    val labelNl: String
)

private val WIDGET_TRANSPARENCY_PRESETS = listOf(
    TransparencyPreset(0, "0% Vol"),
    TransparencyPreset(35, "35% Klok-stijl"),
    TransparencyPreset(60, "60% Helder"),
    TransparencyPreset(100, "100% Transparant")
)

/**
 * Controls for adjusting widget background transparency (0%–100%), glass style
 * (neutral Homescreen-glas vs weather-tinted Weersfeer), and hairline glass border,
 * paired with an instant live preview over an atmospheric homescreen wallpaper stage.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WidgetAppearanceCard(
    title: String,
    subtitle: String,
    appearance: WidgetAppearance,
    previewCity: String,
    previewTemp: String,
    previewSubtitle: String,
    previewWeatherCode: Int,
    previewIsDay: Boolean,
    allowFollowDefault: Boolean,
    isFollowingDefault: Boolean,
    defaultSummaryLabel: String?,
    tagPrefix: String,
    onToggleFollowDefault: (Boolean) -> Unit,
    onTransparencyPreviewChange: (Int) -> Unit,
    onTransparencyCommit: (Int) -> Unit,
    onGlassStyleChange: (WidgetGlassStyle) -> Unit,
    onShowBorderChange: (Boolean) -> Unit
) {
    val glass = LocalGlassPalette.current
    val scene = LocalLiquidGlassScene.current
    val previewSurface = WidgetOledBackdropRenderer.resolveSurface(scene, appearance)

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Opacity,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Instant live preview over simulated dark homescreen wallpaper
        WidgetWallpaperPreviewStage(
            scene = scene,
            appearance = appearance,
            surface = previewSurface
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WeatherGlyph(
                    weatherCode = previewWeatherCode,
                    isDay = previewIsDay,
                    size = 28.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "$previewCity · $previewTemp",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = previewSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(previewSurface.refreshPillColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = glass.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (allowFollowDefault) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WidgetChoicePill(
                    label = if (defaultSummaryLabel != null) "Standaard ($defaultSummaryLabel)" else "Volg standaard",
                    selected = isFollowingDefault,
                    tag = "${tagPrefix}_appearance_default",
                    onClick = { onToggleFollowDefault(true) }
                )
                WidgetChoicePill(
                    label = "Eigen uiterlijk",
                    selected = !isFollowingDefault,
                    tag = "${tagPrefix}_appearance_custom",
                    onClick = { onToggleFollowDefault(false) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 1. Glass style selector
        Text(
            text = "Achtergrondstijl",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetGlassStyle.entries.forEach { style ->
                WidgetChoicePill(
                    label = style.labelNl,
                    selected = appearance.glassStyle == style,
                    tag = "${tagPrefix}_glass_style_${style.name}",
                    onClick = { onGlassStyleChange(style) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = appearance.glassStyle.subtitleNl,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )

        Spacer(Modifier.height(14.dp))

        // 2. Transparency percentage slider + quick presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Transparantie",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${appearance.clampedTransparency}%",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.activeChipBackground)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("${tagPrefix}_transparency_value")
            )
        }
        Slider(
            value = appearance.clampedTransparency.toFloat(),
            onValueChange = { raw ->
                val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(0, 100)
                onTransparencyPreviewChange(snapped)
            },
            onValueChangeFinished = {
                onTransparencyCommit(appearance.clampedTransparency)
            },
            valueRange = 0f..100f,
            steps = 19,
            colors = SliderDefaults.colors(
                thumbColor = glass.accent,
                activeTrackColor = glass.accent,
                inactiveTrackColor = glass.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_transparency_slider")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Vol (0%)",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
            Text(
                text = "Helder (100%)",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WIDGET_TRANSPARENCY_PRESETS.forEach { preset ->
                WidgetChoicePill(
                    label = preset.labelNl,
                    selected = appearance.clampedTransparency == preset.percent,
                    tag = "${tagPrefix}_transparency_preset_${preset.percent}",
                    onClick = { onTransparencyCommit(preset.percent) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 3. Hairline glass border toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Switch) { onShowBorderChange(!appearance.showBorder) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Glasrand tonen",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary
                )
                Text(
                    text = "Subtiele dunne rand rond de widget, zoals je klok en dock",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = appearance.showBorder,
                onCheckedChange = onShowBorderChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = glass.accent
                ),
                modifier = Modifier.testTag("${tagPrefix}_border_switch")
            )
        }
    }
}

/**
 * Simulated dark homescreen wallpaper stage behind widget previews so users immediately see
 * how transparency, Homescreen-glas vs Weersfeer tint, and the hairline border blend with
 * a dark wallpaper.
 */
@Composable
internal fun WidgetWallpaperPreviewStage(
    scene: OledLiquidGlassScene,
    appearance: WidgetAppearance,
    surface: ResolvedWidgetSurface,
    content: @Composable () -> Unit
) {
    val widgetShape = RoundedCornerShape(22.dp)
    val stageShape = RoundedCornerShape(26.dp)
    val borderColor = when {
        !appearance.showBorder -> Color.Transparent
        !scene.isDark -> Color.White.copy(alpha = 0.55f)
        appearance.glassStyle == WidgetGlassStyle.HOMESCREEN_GLASS -> Color.White.copy(alpha = 0.25f)
        else -> Color(0xFFCCF3FF).copy(alpha = 0.34f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(stageShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0810),
                        Color(0xFF1A1024),
                        Color(0xFF0D1829)
                    )
                )
            )
    ) {
        // Subtle atmospheric wallpaper art (moon glow + starlight) so transparency reads clearly
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x88E53935),
                        Color(0x33B71C1C),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.52f, size.height * 0.32f),
                    radius = size.minDimension * 0.85f
                ),
                radius = size.minDimension * 0.85f,
                center = Offset(size.width * 0.52f, size.height * 0.32f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x553B82F6),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.82f),
                    radius = size.minDimension * 0.65f
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.18f, size.height * 0.82f)
            )
            val starPoints = listOf(
                Offset(0.12f, 0.22f),
                Offset(0.28f, 0.14f),
                Offset(0.76f, 0.18f),
                Offset(0.88f, 0.34f),
                Offset(0.68f, 0.78f),
                Offset(0.22f, 0.68f)
            )
            starPoints.forEach { rel ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.32f),
                    radius = 2.2f,
                    center = Offset(size.width * rel.x, size.height * rel.y)
                )
            }
        }

        val widgetModifier = if (surface.richBackdropDrawableRes != null) {
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(widgetShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(scene.skyTop, scene.skyMid, scene.skyBottom)
                    )
                )
                .then(
                    if (appearance.showBorder) {
                        Modifier.border(1.1.dp, borderColor, widgetShape)
                    } else {
                        Modifier
                    }
                )
                .padding(14.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(widgetShape)
                .background(surface.fillColor)
                .then(
                    if (appearance.showBorder) {
                        Modifier
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.06f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(1.1.dp, borderColor, widgetShape)
                    } else {
                        Modifier
                    }
                )
                .padding(14.dp)
        }

        Box(modifier = widgetModifier) {
            content()
        }
    }
}

