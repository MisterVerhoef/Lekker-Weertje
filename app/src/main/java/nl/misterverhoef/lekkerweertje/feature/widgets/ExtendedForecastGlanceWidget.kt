package nl.misterverhoef.lekkerweertje.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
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
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.domain.DailyForecast
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters

/**
 * Widget 3: 4x3 Extended Weather & 5-Day Forecast OLED Liquid Crystal Glass widget.
 */
class ExtendedForecastGlanceWidget : GlanceAppWidget() {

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
                    ExtendedForecastContent(context = context, data = data)
                }
            }
        }
    }
}

@Composable
private fun ExtendedForecastContent(
    context: Context,
    data: WidgetWeatherData
) {
    val snapshot = data.snapshot ?: return
    val current = snapshot.current
    val glass = data.scene.glassPalette
    val tempStr = WeatherFormatters.formatTemperature(current.temperatureC, data.preferences.temperatureUnit)
    val feelsStr = WeatherFormatters.formatTemperature(current.apparentTemperatureC, data.preferences.temperatureUnit)
    val windStr = WidgetWeatherLoader.formatCompactWind(
        current.windSpeedKmh,
        current.windGustsKmh,
        current.windDirectionDeg,
        data.preferences
    )
    val iconRes = WidgetIconMapper.iconResForWmo(current.weatherCode, current.isDay)
    val openRadarIntent = WidgetDeepLinks.createOpenAppIntent(
        context = context,
        locationId = data.location.id,
        targetTab = WidgetDeepLinks.TAB_RADAR
    )

    Column(modifier = GlanceModifier.fillMaxSize()) {
        // Top Hero Row: icon + big temp + city/summary/wind + refresh button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = WeatherFormatters.wmoDescriptionNl(current.weatherCode),
                modifier = GlanceModifier.size(36.dp)
            )
            Spacer(GlanceModifier.width(8.dp))
            Text(
                text = tempStr,
                style = TextStyle(
                    color = ColorProvider(glass.textPrimary),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (data.location.isFavorite) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_star),
                            contentDescription = null,
                            modifier = GlanceModifier.size(12.dp)
                        )
                        Spacer(GlanceModifier.width(3.dp))
                    }
                    Text(
                        text = data.location.name,
                        style = TextStyle(
                            color = ColorProvider(glass.textPrimary),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.width(5.dp))
                    Text(
                        text = if (data.isRefreshing) "…" else data.updatedTimeLabel,
                        style = TextStyle(
                            color = ColorProvider(glass.textSecondary),
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }
                Text(
                    text = "${WeatherFormatters.wmoDescriptionNl(current.weatherCode)} · Voelt $feelsStr",
                    style = TextStyle(
                        color = ColorProvider(glass.textSecondary),
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
                Text(
                    text = windStr,
                    style = TextStyle(
                        color = ColorProvider(glass.accent),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
            WidgetRefreshIconButton(data = data, compact = true)
        }

        Spacer(GlanceModifier.height(6.dp))

        // Status strip: Active Alert pill OR 2-hour rain summary pill (tap opens Radar)
        if (data.topAlert != null) {
            WidgetAlertPill(
                context = context,
                data = data,
                alert = data.topAlert,
                modifier = GlanceModifier.fillMaxWidth()
            )
        } else {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(12.dp)
                    .background(ColorProvider(innerGlassColor(data.scene.isDark)))
                    .clickable(actionStartActivity(openRadarIntent))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_water_drop),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(ColorProvider(glass.accent)),
                    modifier = GlanceModifier.size(12.dp)
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text = data.rainSummary.headlineNl,
                    style = TextStyle(
                        color = ColorProvider(if (data.rainSummary.isWet) glass.accent else glass.textPrimary),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(GlanceModifier.height(6.dp))

        // 5-Day forecast inner crystal glass card
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .cornerRadius(16.dp)
                .background(ColorProvider(innerGlassColor(data.scene.isDark)))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            data.upcomingDays.forEachIndexed { index, day ->
                WidgetDailyRow(
                    day = day,
                    index = index,
                    data = data,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                )
            }
        }
    }
}

@Composable
private fun WidgetDailyRow(
    day: DailyForecast,
    index: Int,
    data: WidgetWeatherData,
    modifier: GlanceModifier
) {
    val glass = data.scene.glassPalette
    val dayLabel = WidgetWeatherLoader.formatCompactDayNl(day.dateIso, index)
    val iconRes = WidgetIconMapper.iconResForWmo(day.weatherCode, isDay = true)
    val minStr = WeatherFormatters.formatTemperature(day.tempMinC, data.preferences.temperatureUnit)
    val maxStr = WeatherFormatters.formatTemperature(day.tempMaxC, data.preferences.temperatureUnit)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dayLabel,
            style = TextStyle(
                color = ColorProvider(if (index == 0) glass.textPrimary else glass.textSecondary),
                fontSize = 12.sp,
                fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1,
            modifier = GlanceModifier.width(62.dp)
        )
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = null,
            modifier = GlanceModifier.size(18.dp)
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text = if (day.precipitationProbabilityMax >= 15) "${day.precipitationProbabilityMax}%" else "",
            style = TextStyle(
                color = ColorProvider(glass.accent),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            modifier = GlanceModifier.width(34.dp)
        )
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = minStr,
            style = TextStyle(
                color = ColorProvider(glass.textSecondary),
                fontSize = 12.sp,
                textAlign = TextAlign.End
            ),
            maxLines = 1,
            modifier = GlanceModifier.width(32.dp)
        )
        Text(
            text = " / ",
            style = TextStyle(
                color = ColorProvider(glass.textSecondary),
                fontSize = 11.sp
            ),
            maxLines = 1
        )
        Text(
            text = maxStr,
            style = TextStyle(
                color = ColorProvider(glass.textPrimary),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End
            ),
            maxLines = 1,
            modifier = GlanceModifier.width(32.dp)
        )
    }
}

class ExtendedForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExtendedForecastGlanceWidget()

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
