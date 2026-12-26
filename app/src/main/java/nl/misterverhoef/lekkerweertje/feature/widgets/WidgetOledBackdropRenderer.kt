package nl.misterverhoef.lekkerweertje.feature.widgets

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.ui.theme.OledLiquidGlassScene

/**
 * Resolved lightweight rendering recipe for a Glance home screen widget.
 * Uses only native ARGB ColorProvider fills + tiny vector/shape XML border drawables
 * (zero large ARGB_8888 Bitmaps across Binder IPC so Honor MagicOS and all launchers stay fast).
 */
data class ResolvedWidgetSurface(
    val fillColor: Color,
    @DrawableRes val frameDrawableRes: Int?,
    @DrawableRes val richBackdropDrawableRes: Int?,
    val innerCardColor: Color,
    val refreshPillColor: Color
)

/**
 * Resolves either a continuous translucent glass surface (0%–100% transparency) or a rich
 * native XML OLED Liquid Crystal drawable for Android AppWidgets.
 */
object WidgetOledBackdropRenderer {

    private val NeutralDarkGlassBase = Color(0xFF14161B)
    private val NeutralLightGlassBase = Color(0xFFF3F6FA)

    fun resolveSurface(
        scene: OledLiquidGlassScene,
        appearance: WidgetAppearance
    ): ResolvedWidgetSurface {
        val alpha = appearance.backgroundAlpha
        val useRichXml = appearance.glassStyle == WidgetGlassStyle.WEATHER_GLASS &&
            appearance.clampedTransparency <= 5 &&
            appearance.showBorder

        val baseColor = when (appearance.glassStyle) {
            WidgetGlassStyle.HOMESCREEN_GLASS -> if (scene.isDark) NeutralDarkGlassBase else NeutralLightGlassBase
            WidgetGlassStyle.WEATHER_GLASS -> if (scene.isDark) {
                val skyBlend = lerp(scene.skyMid, scene.skyTop, 0.36f)
                lerp(Color(0xFF070B12), skyBlend, 0.72f)
            } else {
                lerp(Color(0xFFEAF3FB), scene.skyMid, 0.45f)
            }
        }

        val fillColor = baseColor.copy(alpha = alpha)

        val frameDrawableRes = if (!appearance.showBorder) {
            null
        } else if (!scene.isDark) {
            R.drawable.widget_glass_frame_light
        } else if (appearance.glassStyle == WidgetGlassStyle.HOMESCREEN_GLASS) {
            R.drawable.widget_glass_frame_neutral
        } else {
            R.drawable.widget_glass_frame_dark
        }

        val innerAlpha = if (scene.isDark) {
            (0.045f + alpha * 0.055f).coerceIn(0.04f, 0.10f)
        } else {
            (0.18f + alpha * 0.36f).coerceIn(0.16f, 0.54f)
        }
        val innerCardColor = if (scene.isDark) {
            Color.White.copy(alpha = innerAlpha)
        } else {
            Color.White.copy(alpha = innerAlpha)
        }

        val refreshPillColor = if (scene.isDark) {
            Color.White.copy(alpha = (0.07f + alpha * 0.06f).coerceIn(0.06f, 0.13f))
        } else {
            Color(0xFF0B4D7D).copy(alpha = (0.07f + alpha * 0.05f).coerceIn(0.06f, 0.12f))
        }

        return ResolvedWidgetSurface(
            fillColor = fillColor,
            frameDrawableRes = frameDrawableRes,
            richBackdropDrawableRes = if (useRichXml) resolveBackdropDrawable(scene) else null,
            innerCardColor = innerCardColor,
            refreshPillColor = refreshPillColor
        )
    }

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
