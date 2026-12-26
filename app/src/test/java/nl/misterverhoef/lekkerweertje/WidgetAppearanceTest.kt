package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreference
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere
import nl.misterverhoef.lekkerweertje.core.ui.theme.resolveOledLiquidGlassScene
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetAppearance
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetBinding
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetGlassStyle
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetGlobalSettings
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetOledBackdropRenderer
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetSettingsResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetAppearanceTest {

    private val darkScene = resolveOledLiquidGlassScene(
        themePreference = ThemePreference.DARK,
        systemDark = true,
        solarPhase = SolarPhase.TWILIGHT,
        rawAtmosphere = WeatherAtmosphere.PARTLY_CLOUDY
    )

    private val lightScene = resolveOledLiquidGlassScene(
        themePreference = ThemePreference.LIGHT,
        systemDark = false,
        solarPhase = SolarPhase.MIDDAY,
        rawAtmosphere = WeatherAtmosphere.CLEAR_DAY
    )

    @Test
    fun `backgroundAlpha maps 0 to 0_94, 50 to 0_47, 100 to 0 and clamps out of bounds`() {
        assertEquals(0.94f, WidgetAppearance(transparencyPercent = 0).backgroundAlpha, 0.001f)
        assertEquals(0.47f, WidgetAppearance(transparencyPercent = 50).backgroundAlpha, 0.001f)
        assertEquals(0.0f, WidgetAppearance(transparencyPercent = 100).backgroundAlpha, 0.001f)
        assertEquals(0.94f, WidgetAppearance(transparencyPercent = -20).backgroundAlpha, 0.001f)
        assertEquals(0.0f, WidgetAppearance(transparencyPercent = 150).backgroundAlpha, 0.001f)
    }

    @Test
    fun `resolveEffectiveAppearance falls back to global settings when overrides are null`() {
        val global = WidgetGlobalSettings(
            transparencyPercent = 45,
            glassStyle = WidgetGlassStyle.HOMESCREEN_GLASS,
            showBorder = false
        )
        val binding = WidgetBinding(appWidgetId = 7)

        val resolved = WidgetSettingsResolver.resolveEffectiveAppearance(global, binding)
        assertEquals(45, resolved.transparencyPercent)
        assertEquals(WidgetGlassStyle.HOMESCREEN_GLASS, resolved.glassStyle)
        assertEquals(false, resolved.showBorder)
    }

    @Test
    fun `resolveEffectiveAppearance prioritizes per-widget overrides over global settings`() {
        val global = WidgetGlobalSettings(
            transparencyPercent = 35,
            glassStyle = WidgetGlassStyle.WEATHER_GLASS,
            showBorder = true
        )
        val binding = WidgetBinding(
            appWidgetId = 42,
            transparencyPercentOverride = 70,
            glassStyleOverride = WidgetGlassStyle.HOMESCREEN_GLASS,
            showBorderOverride = false
        )

        val resolved = WidgetSettingsResolver.resolveEffectiveAppearance(global, binding)
        assertEquals(70, resolved.transparencyPercent)
        assertEquals(WidgetGlassStyle.HOMESCREEN_GLASS, resolved.glassStyle)
        assertEquals(false, resolved.showBorder)
    }

    @Test
    fun `resolveSurface uses rich XML backdrop only for opaque weather glass with border`() {
        val opaqueWeather = WidgetOledBackdropRenderer.resolveSurface(
            scene = darkScene,
            appearance = WidgetAppearance(
                transparencyPercent = 0,
                glassStyle = WidgetGlassStyle.WEATHER_GLASS,
                showBorder = true
            )
        )
        assertNotNull(opaqueWeather.richBackdropDrawableRes)

        val homescreenGlass = WidgetOledBackdropRenderer.resolveSurface(
            scene = darkScene,
            appearance = WidgetAppearance(
                transparencyPercent = 0,
                glassStyle = WidgetGlassStyle.HOMESCREEN_GLASS,
                showBorder = true
            )
        )
        assertNull(homescreenGlass.richBackdropDrawableRes)
        assertEquals(R.drawable.widget_glass_frame_neutral, homescreenGlass.frameDrawableRes)
    }

    @Test
    fun `resolveSurface honors 100 percent transparency and border toggle`() {
        val clearBorderless = WidgetOledBackdropRenderer.resolveSurface(
            scene = darkScene,
            appearance = WidgetAppearance(
                transparencyPercent = 100,
                glassStyle = WidgetGlassStyle.HOMESCREEN_GLASS,
                showBorder = false
            )
        )
        assertNull(clearBorderless.richBackdropDrawableRes)
        assertNull(clearBorderless.frameDrawableRes)
        assertEquals(0f, clearBorderless.fillColor.alpha, 0.001f)

        val lightGlass = WidgetOledBackdropRenderer.resolveSurface(
            scene = lightScene,
            appearance = WidgetAppearance(
                transparencyPercent = 40,
                glassStyle = WidgetGlassStyle.WEATHER_GLASS,
                showBorder = true
            )
        )
        assertNull(lightGlass.richBackdropDrawableRes)
        assertEquals(R.drawable.widget_glass_frame_light, lightGlass.frameDrawableRes)
        assertTrue(lightGlass.fillColor.alpha in 0.50f..0.60f)
    }
}
