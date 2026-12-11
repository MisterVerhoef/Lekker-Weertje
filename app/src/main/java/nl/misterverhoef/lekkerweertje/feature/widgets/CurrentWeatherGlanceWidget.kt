package nl.misterverhoef.lekkerweertje.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters

/**
 * Widget 1: Responsive Current Weather widget (2x2 square card & 4x1 wide strip)
 * displaying temperature, feels-like, wind/gusts, active alerts, and manual refresh.
 */
class CurrentWeatherGlanceWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SQUARE = DpSize(120.dp, 120.dp)
        private val WIDE_STRIP = DpSize(240.dp, 56.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SQUARE, WIDE_STRIP)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        val data = WidgetWeatherLoader.loadForWidget(context, appWidgetId)
        val backdropRes = WidgetOledBackdropRenderer.resolveBackdropDrawable(data.scene)

        provideContent {
            val size = LocalSize.current
            val isWideStrip = size.width >= 210.dp && size.height < 105.dp
            OledCrystalWidgetContainer(
                backdropRes = backdropRes,
                context = context,
                locationId = data.location.id,
                targetTab = WidgetDeepLinks.TAB_WEATHER,
                padding = if (isWideStrip) 10.dp else 12.dp
            ) {
                if (data.snapshot == null) {
                    WidgetLoadingPlaceholder(data = data)
                } else if (isWideStrip) {
                    CurrentWeatherWideStripContent(context = context, data = data)
                } else {
                    CurrentWeatherSquareContent(context = context, data = data)
                }
            }
        }
    }
}

@Composable
private fun CurrentWeatherWideStripContent(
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

    Row(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = WeatherFormatters.wmoDescriptionNl(current.weatherCode),
            modifier = GlanceModifier.size(34.dp)
        )
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = tempStr,
            style = TextStyle(
                color = ColorProvider(glass.textPrimary),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(10.dp))
        Column(
            modifier = GlanceModifier.defaultWeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text = "Voelt $feelsStr",
                    style = TextStyle(
                        color = ColorProvider(glass.textSecondary),
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
            Spacer(GlanceModifier.height(2.dp))
            if (data.topAlert != null) {
                WidgetAlertPill(
                    context = context,
                    data = data,
                    alert = data.topAlert
                )
            } else {
                Text(
                    text = "$windStr · ${WeatherFormatters.wmoDescriptionNl(current.weatherCode)}",
                    style = TextStyle(
                        color = ColorProvider(glass.accent),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        WidgetRefreshIconButton(data = data, compact = true)
    }
}

@Composable
private fun CurrentWeatherSquareContent(
    context: Context,
    data: WidgetWeatherData
) {
    val snapshot = data.snapshot ?: return
    val current = snapshot.current
    val glass = data.scene.glassPalette
    val tempStr = WeatherFormatters.formatTemperature(current.temperatureC, data.preferences.temperatureUnit)
    val feelsStr = WeatherFormatters.formatTemperature(current.apparentTemperatureC, data.preferences.temperatureUnit)
    val desc = WeatherFormatters.wmoDescriptionNl(current.weatherCode)
    val windStr = WidgetWeatherLoader.formatCompactWind(
        current.windSpeedKmh,
        current.windGustsKmh,
        current.windDirectionDeg,
        data.preferences
    )
    val iconRes = WidgetIconMapper.iconResForWmo(current.weatherCode, current.isDay)

    Column(
        modifier = GlanceModifier.fillMaxSize()
    ) {
        // Header: city + favorite star + updated time + refresh button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (data.location.isFavorite) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_star),
                    contentDescription = null,
                    modifier = GlanceModifier.size(12.dp)
                )
                Spacer(GlanceModifier.width(4.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = data.location.name,
                    style = TextStyle(
                        color = ColorProvider(glass.textPrimary),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = if (data.isRefreshing) {
                        "Verversen..."
                    } else if (data.isStaleOffline) {
                        "Offline · ${data.updatedTimeLabel}"
                    } else {
                        data.updatedTimeLabel
                    },
                    style = TextStyle(
                        color = ColorProvider(glass.textSecondary),
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
            WidgetRefreshIconButton(data = data, compact = true)
        }

        Spacer(GlanceModifier.defaultWeight())

        // Hero temperature + weather icon + feels-like
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = desc,
                modifier = GlanceModifier.size(38.dp)
            )
            Spacer(GlanceModifier.width(8.dp))
            Column {
                Text(
                    text = tempStr,
                    style = TextStyle(
                        color = ColorProvider(glass.textPrimary),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = "Voelt als $feelsStr",
                    style = TextStyle(
                        color = ColorProvider(glass.textSecondary),
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(GlanceModifier.height(4.dp))

        Text(
            text = desc,
            style = TextStyle(
                color = ColorProvider(glass.textPrimary),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )

        Spacer(GlanceModifier.height(6.dp))

        // Bottom pill: Alert badge if active, otherwise wind + rain status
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
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_wind),
                    contentDescription = "Wind",
                    colorFilter = ColorFilter.tint(ColorProvider(glass.accent)),
                    modifier = GlanceModifier.size(13.dp)
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = windStr,
                    style = TextStyle(
                        color = ColorProvider(glass.textPrimary),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

class CurrentWeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CurrentWeatherGlanceWidget()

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
