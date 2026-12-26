package nl.misterverhoef.lekkerweertje.core.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import nl.misterverhoef.lekkerweertje.core.domain.SeasonalEffect
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreference
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalSeasonalEffect = staticCompositionLocalOf { SeasonalEffect.NONE }
val LocalLiquidGlassScene = staticCompositionLocalOf {
    resolveOledLiquidGlassScene(
        themePreference = ThemePreference.DYNAMIC,
        systemDark = true,
        solarPhase = SolarPhase.NIGHT,
        rawAtmosphere = WeatherAtmosphere.PARTLY_CLOUDY
    )
}

@Composable
fun LekkerWeertjeTheme(
    themePreference: ThemePreference = ThemePreference.DYNAMIC,
    solarPhase: SolarPhase = SolarPhase.MIDDAY,
    atmosphere: WeatherAtmosphere = WeatherAtmosphere.PARTLY_CLOUDY,
    seasonalEffect: SeasonalEffect = SeasonalEffect.NONE,
    isPreviewActive: Boolean = false,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val targetScene = resolveOledLiquidGlassScene(
        themePreference = themePreference,
        systemDark = systemDark,
        solarPhase = solarPhase,
        rawAtmosphere = atmosphere,
        isPreviewActive = isPreviewActive
    )

    val animDuration = if (reducedMotion) 0 else 600
    val targetGlass = targetScene.glassPalette

    val animSurfaceTop by animateColorAsState(targetGlass.surfaceTop, tween(animDuration), label = "glassSurfaceTop")
    val animSurfaceBottom by animateColorAsState(targetGlass.surfaceBottom, tween(animDuration), label = "glassSurfaceBottom")
    val animSurfaceElevated by animateColorAsState(targetGlass.surfaceElevated, tween(animDuration), label = "glassSurfaceElevated")
    val animBorder by animateColorAsState(targetGlass.border, tween(animDuration), label = "glassBorder")
    val animBorderSubtle by animateColorAsState(targetGlass.borderSubtle, tween(animDuration), label = "glassBorderSubtle")
    val animAccent by animateColorAsState(targetGlass.accent, tween(animDuration), label = "glassAccent")
    val animTextPrimary by animateColorAsState(targetGlass.textPrimary, tween(animDuration), label = "glassTextPrimary")
    val animTextSecondary by animateColorAsState(targetGlass.textSecondary, tween(animDuration), label = "glassTextSecondary")
    val animNavBg by animateColorAsState(targetGlass.navBackground, tween(animDuration), label = "glassNavBg")
    val animChipBg by animateColorAsState(targetGlass.activeChipBackground, tween(animDuration), label = "glassChipBg")
    val animSpecular by animateColorAsState(targetGlass.specularHighlight, tween(animDuration), label = "glassSpecular")
    val animSpecularSec by animateColorAsState(targetGlass.specularSecondary, tween(animDuration), label = "glassSpecularSec")
    val animBorderHi by animateColorAsState(targetGlass.borderHighlight, tween(animDuration), label = "glassBorderHi")
    val animBorderBot by animateColorAsState(targetGlass.borderBottom, tween(animDuration), label = "glassBorderBot")
    val animNavBorderHi by animateColorAsState(targetGlass.navBorderHighlight, tween(animDuration), label = "glassNavBorderHi")
    val animGlowTint by animateColorAsState(targetGlass.glowTint, tween(animDuration), label = "glassGlowTint")

    val animatedPalette = GlassPalette(
        isDark = targetGlass.isDark,
        surfaceTop = animSurfaceTop,
        surfaceBottom = animSurfaceBottom,
        surfaceElevated = animSurfaceElevated,
        border = animBorder,
        borderSubtle = animBorderSubtle,
        accent = animAccent,
        textPrimary = animTextPrimary,
        textSecondary = animTextSecondary,
        navBackground = animNavBg,
        activeChipBackground = animChipBg,
        specularHighlight = animSpecular,
        specularSecondary = animSpecularSec,
        borderHighlight = animBorderHi,
        borderBottom = animBorderBot,
        navBorderHighlight = animNavBorderHi,
        glowTint = animGlowTint
    )

    val animatedScene = targetScene.copy(glassPalette = animatedPalette)

    val colorScheme = if (targetScene.isDark) {
        darkColorScheme(
            primary = animAccent,
            onPrimary = OledBlack,
            primaryContainer = targetScene.skyTop,
            onPrimaryContainer = CloudWhite,
            secondary = animTextSecondary,
            onSecondary = OledBlack,
            background = targetScene.skyBottom,
            onBackground = CloudWhite,
            surface = targetScene.skyMid,
            onSurface = CloudWhite,
            surfaceVariant = targetScene.skyTop,
            onSurfaceVariant = animTextSecondary,
            outline = animBorder,
            error = AlertRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = animAccent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFCDE9FC),
            onPrimaryContainer = DayInkPrimary,
            secondary = DayInkSecondary,
            onSecondary = Color.White,
            background = targetScene.skyBottom,
            onBackground = DayInkPrimary,
            surface = targetScene.skyMid,
            onSurface = DayInkPrimary,
            surfaceVariant = Color(0xFFDCEBF7),
            onSurfaceVariant = DayInkSecondary,
            outline = animBorder,
            error = AlertRedDark,
            onError = Color.White
        )
    }

    // Dynamically sync system status bar & navigation bar icon contrast with OLED vs Light mode
    val view = LocalView.current
    if (!view.isInEditMode) {
        val useLightSystemBars = !targetScene.isDark
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = useLightSystemBars
            insetsController.isAppearanceLightNavigationBars = useLightSystemBars
        }
    }

    CompositionLocalProvider(
        LocalGlassPalette provides animatedPalette,
        LocalLiquidGlassScene provides animatedScene,
        LocalReducedMotion provides reducedMotion,
        LocalSeasonalEffect provides seasonalEffect
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LekkerWeertjeTypography,
            content = content
        )
    }
}
