package nl.misterverhoef.lekkerweertje.feature.widgets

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
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.PrecipitationUnit
import nl.misterverhoef.lekkerweertje.core.domain.TemperatureUnit
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WindUnit
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.liquidCrystalSurface
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette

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
