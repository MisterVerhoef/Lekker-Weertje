package nl.misterverhoef.lekkerweertje.feature.widgets

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrangeDark
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRed
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRedDark
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellowDark
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreenDark

/**
 * Shared OLED Liquid Crystal Glass widget shell and atomic UI building blocks.
 * Uses native XML layer-list drawables (zero Bitmap Binder overhead) for instant,
 * crash- and freeze-free rendering on all Android launchers including Honor MagicOS.
 */
@Composable
internal fun OledCrystalWidgetContainer(
    @DrawableRes backdropRes: Int,
    context: Context,
    locationId: String,
    targetTab: String = WidgetDeepLinks.TAB_WEATHER,
    padding: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val openIntent = WidgetDeepLinks.createOpenAppIntent(
        context = context,
        locationId = locationId,
        targetTab = targetTab
    )

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(ImageProvider(backdropRes))
            .clickable(actionStartActivity(openIntent))
            .padding(padding)
    ) {
        content()
    }
}

@Composable
internal fun WidgetRefreshIconButton(
    data: WidgetWeatherData,
    compact: Boolean = false
) {
    val glass = data.scene.glassPalette
    val pillBg = if (glass.isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF0B4D7D).copy(alpha = 0.10f)
    val tint = if (data.isRefreshing) glass.accent else glass.textSecondary
    val buttonSize = if (compact) 28.dp else 30.dp
    val iconSize = if (compact) 15.dp else 16.dp

    val refreshAction = actionRunCallback<RefreshWeatherWidgetAction>(
        actionParametersOf(
            WidgetActionKeys.APP_WIDGET_ID to data.appWidgetId,
            WidgetActionKeys.LOCATION_ID to data.location.id
        )
    )

    Box(
        modifier = GlanceModifier
            .size(buttonSize)
            .cornerRadius(15.dp)
            .background(ColorProvider(pillBg))
            .clickable(refreshAction),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_refresh),
            contentDescription = "Weer verversen",
            colorFilter = ColorFilter.tint(ColorProvider(tint)),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

@Composable
internal fun WidgetAlertPill(
    context: Context,
    data: WidgetWeatherData,
    alert: WidgetAlertBadge,
    modifier: GlanceModifier = GlanceModifier
) {
    val isDark = data.scene.isDark
    val accent = alertAccentColor(alert.severity, isDark)
    val bgColor = accent.copy(alpha = if (isDark) 0.22f else 0.16f)
    val openAlertsIntent = WidgetDeepLinks.createOpenAppIntent(
        context = context,
        locationId = data.location.id,
        targetTab = WidgetDeepLinks.TAB_ALERTS
    )

    Row(
        modifier = modifier
            .cornerRadius(12.dp)
            .background(ColorProvider(bgColor))
            .clickable(actionStartActivity(openAlertsIntent))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_warning),
            contentDescription = "Weerwaarschuwing",
            colorFilter = ColorFilter.tint(ColorProvider(accent)),
            modifier = GlanceModifier.size(13.dp)
        )
        Spacer(GlanceModifier.width(5.dp))
        Text(
            text = alert.label,
            style = TextStyle(
                color = ColorProvider(accent),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
internal fun WidgetLoadingPlaceholder(
    data: WidgetWeatherData
) {
    val glass = data.scene.glassPalette
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = data.location.name,
                style = TextStyle(
                    color = ColorProvider(glass.textPrimary),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            WidgetRefreshIconButton(data = data, compact = true)
        }
        Spacer(GlanceModifier.height(8.dp))
        Text(
            text = if (data.isRefreshing) "Weerdata ophalen..." else "Tik op vernieuwen voor actueel weer",
            style = TextStyle(
                color = ColorProvider(glass.textSecondary),
                fontSize = 12.sp
            ),
            maxLines = 2
        )
    }
}

internal fun innerGlassColor(isDark: Boolean): Color =
    if (isDark) Color.White.copy(alpha = 0.085f) else Color.White.copy(alpha = 0.56f)

internal fun alertAccentColor(severity: AlertSeverity, isDark: Boolean): Color = when (severity) {
    AlertSeverity.RED -> if (isDark) AlertRed else AlertRedDark
    AlertSeverity.ORANGE -> if (isDark) AlertOrange else AlertOrangeDark
    AlertSeverity.YELLOW -> if (isDark) AlertYellow else AlertYellowDark
    AlertSeverity.GREEN -> if (isDark) StatusGreen else StatusGreenDark
}
