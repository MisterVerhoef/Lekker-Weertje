package nl.misterverhoef.lekkerweertje.feature.widgets

import androidx.annotation.DrawableRes
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.ui.theme.OledLiquidGlassScene

/**
 * Resolves a lightweight native XML OLED Liquid Crystal Glass drawable resource for
 * Android AppWidgets. Avoids marshaling large ARGB_8888 Bitmaps across Binder IPC
 * (which can freeze MagicOS / Honor launchers and trigger RemoteViews memory limits).
 */
object WidgetOledBackdropRenderer {

    @DrawableRes
    fun resolveBackdropDrawable(scene: OledLiquidGlassScene): Int {
        if (!scene.isDark) {
            return R.drawable.widget_bg_light
        }
        return when (scene.atmosphere) {
            WeatherAtmosphere.STORM -> R.drawable.widget_bg_oled_storm
            WeatherAtmosphere.RAIN -> if (scene.solarPhase == SolarPhase.NIGHT) {
                R.drawable.widget_bg_oled_night
            } else {
                R.drawable.widget_bg_oled_rain
            }
            else -> when (scene.solarPhase) {
                SolarPhase.DAWN -> R.drawable.widget_bg_oled_dawn
                SolarPhase.MORNING, SolarPhase.MIDDAY -> R.drawable.widget_bg_oled_day
                SolarPhase.GOLDEN_HOUR -> R.drawable.widget_bg_oled_golden
                SolarPhase.TWILIGHT -> R.drawable.widget_bg_oled_twilight
                SolarPhase.NIGHT -> R.drawable.widget_bg_oled_night
            }
        }
    }
}
