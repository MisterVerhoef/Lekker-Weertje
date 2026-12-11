package nl.misterverhoef.lekkerweertje.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.domain.HourlyForecast
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.SkyAccent
import nl.misterverhoef.lekkerweertje.core.ui.theme.SkyAccentDeep

/**
 * Widget 2: 4x2 Rain (next 2 hours, 15-min precipitation bars) & Hourly Forecast widget.
 */
class RainHourlyGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        val data = WidgetWeatherLoader.loadForWidget(context, appWidgetId)
        val backdropRes = WidgetOledBackdropRenderer.resolveBackdropDrawable(data.scene)

        provideContent {
            OledCrystalWidgetContainer(
                backdropRes = backdropRes,
                context = context,
                locationId = data.location.id,
                targetTab = WidgetDeepLinks.TAB_WEATHER,
                padding = 12.dp
            ) {
                if (data.snapshot == null) {
                    WidgetLoadingPlaceholder(data = data)
                } else {
                    RainHourlyContent(context = context, data = data)
                }
            }
        }
    }
}

@Composable
private fun RainHourlyContent(
    context: Context,
    data: WidgetWeatherData
) {
    val snapshot = data.snapshot ?: return
    val current = snapshot.current
    val glass = data.scene.glassPalette
    val tempStr = WeatherFormatters.formatTemperature(current.temperatureC, data.preferences.temperatureUnit)
    val iconRes = WidgetIconMapper.iconResForWmo(current.weatherCode, current.isDay)
    val openRadarIntent = WidgetDeepLinks.createOpenAppIntent(
        context = context,
        locationId = data.location.id,
        targetTab = WidgetDeepLinks.TAB_RADAR
    )

    Column(modifier = GlanceModifier.fillMaxSize()) {
        // Header row: city + current temp + rain summary + refresh
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = WeatherFormatters.wmoDescriptionNl(current.weatherCode),
                modifier = GlanceModifier.size(22.dp)
            )
            Spacer(GlanceModifier.width(6.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (data.location.isFavorite) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_star),
                            contentDescription = null,
                            modifier = GlanceModifier.size(11.dp)
                        )
                        Spacer(GlanceModifier.width(3.dp))
                    }
                    Text(
                        text = "${data.location.name} · $tempStr",
                        style = TextStyle(
                            color = ColorProvider(glass.textPrimary),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = if (data.isRefreshing) "Verversen..." else data.updatedTimeLabel,
                        style = TextStyle(
                            color = ColorProvider(glass.textSecondary),
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }
                Text(
                    text = data.rainSummary.headlineNl,
                    style = TextStyle(
                        color = ColorProvider(if (data.rainSummary.isWet) glass.accent else glass.textSecondary),
                        fontSize = 11.sp,
                        fontWeight = if (data.rainSummary.isWet) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
            Spacer(GlanceModifier.width(6.dp))
            WidgetRefreshIconButton(data = data, compact = true)
        }

        Spacer(GlanceModifier.height(6.dp))

        // 2-hour 15-minute rain bar graph (tap opens Radar tab!)
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .cornerRadius(14.dp)
                .background(ColorProvider(innerGlassColor(data.scene.isDark)))
                .clickable(actionStartActivity(openRadarIntent))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            val barColorNormal = if (data.scene.isDark) SkyAccent else SkyAccentDeep
            val barColorDry = if (data.scene.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0B4D7D).copy(alpha = 0.14f)
            val maxBarHeight = 26.dp

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(maxBarHeight),
                verticalAlignment = Alignment.Bottom
            ) {
                data.rainSummary.bars.forEach { bar ->
                    val barHeight = if (bar.intensityFraction <= 0f) {
                        3.dp
                    } else {
                        (3f + bar.intensityFraction * 23f).dp
                    }
                    val color = when {
                        bar.intensityFraction <= 0f -> barColorDry
                        bar.isHeavy -> AlertOrange
                        else -> barColorNormal
                    }
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(barHeight)
                                .cornerRadius(4.dp)
                                .background(ColorProvider(color))
                        ) {}
                    }
                }
            }

            Spacer(GlanceModifier.height(3.dp))

            Row(modifier = GlanceModifier.fillMaxWidth()) {
                listOf("Nu", "+30m", "+1u", "+2u").forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        style = TextStyle(
                            color = ColorProvider(glass.textSecondary),
                            fontSize = 9.sp
                        ),
                        modifier = if (idx < 3) GlanceModifier.defaultWeight() else GlanceModifier
                    )
                }
            }
        }

        Spacer(GlanceModifier.height(6.dp))

        // Bottom strip: Upcoming 5 hours forecast
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            data.upcomingHours.forEach { hour ->
                WidgetHourColumn(
                    hour = hour,
                    data = data,
                    modifier = GlanceModifier.defaultWeight()
                )
            }
        }
    }
}

@Composable
private fun WidgetHourColumn(
    hour: HourlyForecast,
    data: WidgetWeatherData,
    modifier: GlanceModifier
) {
    val glass = data.scene.glassPalette
    val tempStr = WeatherFormatters.formatTemperature(hour.temperatureC, data.preferences.temperatureUnit)
    val iconRes = WidgetIconMapper.iconResForWmo(hour.weatherCode, hour.isDay)

    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = hour.hourLabel,
            style = TextStyle(
                color = ColorProvider(glass.textSecondary),
                fontSize = 10.sp
            ),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(2.dp))
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = null,
            modifier = GlanceModifier.size(18.dp)
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            text = tempStr,
            style = TextStyle(
                color = ColorProvider(glass.textPrimary),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        if (hour.precipitationProbability >= 15) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_water_drop),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(ColorProvider(glass.accent)),
                    modifier = GlanceModifier.size(8.dp)
                )
                Spacer(GlanceModifier.width(1.dp))
                Text(
                    text = "${hour.precipitationProbability}%",
                    style = TextStyle(
                        color = ColorProvider(glass.accent),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        } else {
            Text(
                text = " ",
                style = TextStyle(
                    color = ColorProvider(glass.textSecondary),
                    fontSize = 9.sp
                ),
                maxLines = 1
            )
        }
    }
}

class RainHourlyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RainHourlyGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshScheduler.syncSchedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        CoroutineScope(Dispatchers.IO).launch {
            WidgetConfigStore(context).removeBindings(appWidgetIds)
            WidgetRefreshScheduler.syncSchedule(context)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefreshScheduler.syncSchedule(context)
    }
}
