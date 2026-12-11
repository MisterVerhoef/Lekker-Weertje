package nl.misterverhoef.lekkerweertje.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhase
import nl.misterverhoef.lekkerweertje.core.domain.SolarPhaseResolver
import nl.misterverhoef.lekkerweertje.core.domain.ThemePreference
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAtmosphere

// Core OLED Anchor & Maritime Accents
val OledBlack = Color(0xFF000000)
val OceanTop = Color(0xFF0B4D7D)
val OceanMid = Color(0xFF062544)
val OceanBottom = Color(0xFF01060E)

val SkyAccent = Color(0xFF6ED8FF)
val SkyAccentDeep = Color(0xFF0C6FAF)
val IceMuted = Color(0xFFC5DDF2)
val CloudWhite = Color(0xFFF4FAFF) // Anti-halation soft ice-white for OLED clarity

// Light Daylight Crystal Glass Palette
val DaySkyTop = Color(0xFFC8E7FC)
val DaySkyMid = Color(0xFFE3F2FD)
val DaySkyBottom = Color(0xFFF3F9FE)
val DayInkPrimary = Color(0xFF062038)
val DayInkSecondary = Color(0xFF355673)

// Status & Official Warning Colors (MeteoAlarm / KNMI)
val StatusGreen = Color(0xFF5CE092)
val StatusGreenDark = Color(0xFF157A42)
val AlertYellow = Color(0xFFFFD166)
val AlertYellowDark = Color(0xFFB57F00)
val AlertOrange = Color(0xFFFF9248)
val AlertOrangeDark = Color(0xFFC45100)
val AlertRed = Color(0xFFFF5C6C)
val AlertRedDark = Color(0xFFB81D2E)

// Distinct Model Series Colors (high contrast on OLED crystal glass)
val ModelColorEcmwf = Color(0xFF6ED8FF)
val ModelColorIcon = Color(0xFFFFD166)
val ModelColorKnmi = Color(0xFF7BE8A0)
val ModelColorGfs = Color(0xFFFF8BA7)

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderSubtle: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val navBackground: Color,
    val activeChipBackground: Color,
    // Liquid Crystal Glass optical reflection tokens
    val specularHighlight: Color,
    val specularSecondary: Color,
    val borderHighlight: Color,
    val borderBottom: Color,
    val navBorderHighlight: Color,
    val glowTint: Color
)

@Immutable
data class OledLiquidGlassScene(
    val isDark: Boolean,
    val solarPhase: SolarPhase,
    val atmosphere: WeatherAtmosphere,
    val skyTop: Color,
    val skyMid: Color,
    val skyBottom: Color,
    val primaryOrbColor: Color,
    val secondaryCausticColor: Color,
    val horizonGlowColor: Color,
    val orbXFraction: Float,
    val orbYFraction: Float,
    val glassPalette: GlassPalette
)

val DarkGlassPalette = GlassPalette(
    isDark = true,
    surfaceTop = Color.White.copy(alpha = 0.09f),
    surfaceBottom = Color.White.copy(alpha = 0.025f),
    surfaceElevated = Color(0xFF07111F).copy(alpha = 0.94f),
    border = Color.White.copy(alpha = 0.16f),
    borderSubtle = Color.White.copy(alpha = 0.09f),
    accent = SkyAccent,
    textPrimary = CloudWhite,
    textSecondary = IceMuted,
    navBackground = Color(0xFF040A14).copy(alpha = 0.80f),
    activeChipBackground = SkyAccent.copy(alpha = 0.22f),
    specularHighlight = Color(0xFFE6F7FF).copy(alpha = 0.24f),
    specularSecondary = SkyAccent.copy(alpha = 0.10f),
    borderHighlight = Color(0xFFEBF9FF).copy(alpha = 0.44f),
    borderBottom = Color.White.copy(alpha = 0.06f),
    navBorderHighlight = Color(0xFFEBF9FF).copy(alpha = 0.46f),
    glowTint = SkyAccent.copy(alpha = 0.26f)
)

val LightGlassPalette = GlassPalette(
    isDark = false,
    surfaceTop = Color.White.copy(alpha = 0.64f),
    surfaceBottom = Color.White.copy(alpha = 0.34f),
    surfaceElevated = Color(0xFFF3F9FE).copy(alpha = 0.94f),
    border = Color(0xFF0B4D7D).copy(alpha = 0.16f),
    borderSubtle = Color(0xFF0B4D7D).copy(alpha = 0.08f),
    accent = SkyAccentDeep,
    textPrimary = DayInkPrimary,
    textSecondary = DayInkSecondary,
    navBackground = Color.White.copy(alpha = 0.78f),
    activeChipBackground = SkyAccentDeep.copy(alpha = 0.16f),
    specularHighlight = Color.White.copy(alpha = 0.82f),
    specularSecondary = Color(0xFF7DD3FC).copy(alpha = 0.18f),
    borderHighlight = Color.White.copy(alpha = 0.95f),
    borderBottom = Color(0xFF0B4D7D).copy(alpha = 0.14f),
    navBorderHighlight = Color.White.copy(alpha = 0.96f),
    glowTint = SkyAccentDeep.copy(alpha = 0.18f)
)

/**
 * Resolves the complete OLED-optimized Liquid Crystal Glass scene for the given
 * theme preference, solar phase, and weather atmosphere.
 */
fun resolveOledLiquidGlassScene(
    themePreference: ThemePreference,
    systemDark: Boolean,
    solarPhase: SolarPhase,
    rawAtmosphere: WeatherAtmosphere,
    isPreviewActive: Boolean = false
): OledLiquidGlassScene {
    val atmosphere = SolarPhaseResolver.normalizeAtmosphere(rawAtmosphere, solarPhase)

    val effectiveMode = when {
        isPreviewActive -> ThemePreference.DYNAMIC
        themePreference == ThemePreference.SYSTEM -> if (systemDark) ThemePreference.DYNAMIC else ThemePreference.LIGHT
        else -> themePreference
    }

    if (effectiveMode == ThemePreference.LIGHT) {
        return buildLightCrystalScene(solarPhase, atmosphere)
    }

    if (effectiveMode == ThemePreference.DARK) {
        return buildPureOledDarkScene(solarPhase, atmosphere)
    }

    return buildDynamicOledScene(solarPhase, atmosphere)
}

private fun buildDynamicOledScene(
    solarPhase: SolarPhase,
    atmosphere: WeatherAtmosphere
): OledLiquidGlassScene {
    val (orbX, orbY) = solarOrbAnchor(solarPhase)

    // Base OLED sky gradients per solar phase, modulated by weather atmosphere.
    // Every palette anchors in deep obsidian or pure #000000 OLED black at the bottom
    // for infinite contrast, low APL battery savings, and vivid crystal glass reflections.
    val (skyTop, skyMid, skyBottom) = when (solarPhase) {
        SolarPhase.DAWN -> when (atmosphere) {
            WeatherAtmosphere.RAIN -> Triple(Color(0xFF10203B), Color(0xFF0E1526), Color(0xFF020307))
            WeatherAtmosphere.STORM -> Triple(Color(0xFF101730), Color(0xFF0D0F20), OledBlack)
            WeatherAtmosphere.SNOW -> Triple(Color(0xFF192D4F), Color(0xFF1A1E33), Color(0xFF03050A))
            WeatherAtmosphere.FOG, WeatherAtmosphere.OVERCAST -> Triple(Color(0xFF18253E), Color(0xFF141828), Color(0xFF020308))
            WeatherAtmosphere.PARTLY_CLOUDY -> Triple(Color(0xFF172A54), Color(0xFF211A34), Color(0xFF030308))
            else -> Triple(Color(0xFF162754), Color(0xFF2A1B33), Color(0xFF030207))
        }

        SolarPhase.MORNING -> when (atmosphere) {
            WeatherAtmosphere.RAIN -> Triple(Color(0xFF0E3452), Color(0xFF05182B), Color(0xFF01040A))
            WeatherAtmosphere.STORM -> Triple(Color(0xFF10213D), Color(0xFF060F22), OledBlack)
            WeatherAtmosphere.SNOW -> Triple(Color(0xFF184A70), Color(0xFF08213A), Color(0xFF020710))
            WeatherAtmosphere.FOG, WeatherAtmosphere.OVERCAST -> Triple(Color(0xFF173A54), Color(0xFF091B2D), Color(0xFF01050B))
            WeatherAtmosphere.PARTLY_CLOUDY -> Triple(Color(0xFF0D4D80), Color(0xFF05213E), Color(0xFF01060D))
            else -> Triple(Color(0xFF0D5994), Color(0xFF052548), Color(0xFF01060E))
        }

        SolarPhase.MIDDAY -> when (atmosphere) {
            WeatherAtmosphere.RAIN -> Triple(Color(0xFF0E3859), Color(0xFF051A2E), Color(0xFF01050B))
            WeatherAtmosphere.STORM -> Triple(Color(0xFF112240), Color(0xFF061024), OledBlack)
            WeatherAtmosphere.SNOW -> Triple(Color(0xFF1B5582), Color(0xFF092745), Color(0xFF020812))
            WeatherAtmosphere.FOG, WeatherAtmosphere.OVERCAST -> Triple(Color(0xFF1A405C), Color(0xFF0A1F33), Color(0xFF02060D))
            WeatherAtmosphere.PARTLY_CLOUDY -> Triple(Color(0xFF0E5691), Color(0xFF06274A), Color(0xFF010710))
            else -> Triple(Color(0xFF0F68AD), Color(0xFF062E59), Color(0xFF010812))
        }

        SolarPhase.GOLDEN_HOUR -> when (atmosphere) {
            WeatherAtmosphere.RAIN -> Triple(Color(0xFF13203A), Color(0xFF171322), Color(0xFF010206))
            WeatherAtmosphere.STORM -> Triple(Color(0xFF12142B), Color(0xFF150D1A), OledBlack)
            WeatherAtmosphere.SNOW -> Triple(Color(0xFF1B284A), Color(0xFF211A2E), Color(0xFF020309))
            WeatherAtmosphere.FOG, WeatherAtmosphere.OVERCAST -> Triple(Color(0xFF1A2138), Color(0xFF1D1724), Color(0xFF020206))
            WeatherAtmosphere.PARTLY_CLOUDY -> Triple(Color(0xFF1A274D), Color(0xFF2B1725), Color(0xFF020206))
            else -> Triple(Color(0xFF182552), Color(0xFF331823), Color(0xFF020105))
        }

        SolarPhase.TWILIGHT -> when (atmosphere) {
            WeatherAtmosphere.RAIN -> Triple(Color(0xFF0D1836), Color(0xFF040817), OledBlack)
            WeatherAtmosphere.STORM -> Triple(Color(0xFF0E122B), Color(0xFF040512), OledBlack)
            WeatherAtmosphere.SNOW -> Triple(Color(0xFF15264A), Color(0xFF060D1E), OledBlack)
            WeatherAtmosphere.FOG, WeatherAtmosphere.OVERCAST -> Triple(Color(0xFF121B36), Color(0xFF050817), OledBlack)
            else -> Triple(Color(0xFF142154), Color(0xFF070C24), OledBlack)
        }

        SolarPhase.NIGHT -> when (atmosphere) {
            WeatherAtmosphere.RAIN -> Triple(Color(0xFF061324), Color(0xFF02060E), OledBlack)
            WeatherAtmosphere.STORM -> Triple(Color(0xFF0B0E24), Color(0xFF03040D), OledBlack)
            WeatherAtmosphere.SNOW -> Triple(Color(0xFF0B1C30), Color(0xFF030812), OledBlack)
            WeatherAtmosphere.FOG, WeatherAtmosphere.OVERCAST -> Triple(Color(0xFF091220), Color(0xFF03060D), OledBlack)
            else -> Triple(Color(0xFF050E22), Color(0xFF01040C), OledBlack)
        }
    }

    val isDampened = atmosphere in setOf(WeatherAtmosphere.RAIN, WeatherAtmosphere.STORM, WeatherAtmosphere.OVERCAST, WeatherAtmosphere.FOG)

    // Luminous atmospheric light orbs & specular highlights tuned for OLED
    val (accent, specularTint, borderTint, primaryOrb, secondaryCaustic, horizonGlow) = when (solarPhase) {
        SolarPhase.DAWN -> HexTuple(
            accent = if (isDampened) Color(0xFF8FD4FF) else Color(0xFFFFC194),
            specularTint = if (isDampened) Color(0xFFE6F4FF) else Color(0xFFFFEAD9),
            borderTint = if (isDampened) Color(0xFFC2E6FF) else Color(0xFFFFD4B8),
            primaryOrb = Color(0xFFFFA970).copy(alpha = if (isDampened) 0.16f else 0.36f),
            secondaryCaustic = Color(0xFF7BC8FF).copy(alpha = 0.14f),
            horizonGlow = Color(0xFFFF6E9C).copy(alpha = if (isDampened) 0.10f else 0.24f)
        )

        SolarPhase.MORNING -> HexTuple(
            accent = if (atmosphere == WeatherAtmosphere.SNOW) Color(0xFFB8EEFF) else Color(0xFF72DDFF),
            specularTint = Color(0xFFEBF9FF),
            borderTint = Color(0xFFC2F0FF),
            primaryOrb = Color(0xFFFFE28A).copy(alpha = if (isDampened) 0.12f else 0.34f),
            secondaryCaustic = Color(0xFF47CFFF).copy(alpha = 0.20f),
            horizonGlow = Color(0xFF34AFFF).copy(alpha = 0.15f)
        )

        SolarPhase.MIDDAY -> HexTuple(
            accent = when (atmosphere) {
                WeatherAtmosphere.SNOW -> Color(0xFFC4F1FF)
                WeatherAtmosphere.STORM -> Color(0xFF9EB4FF)
                else -> Color(0xFF6ED8FF)
            },
            specularTint = Color(0xFFF0FBFF),
            borderTint = Color(0xFFCCF3FF),
            primaryOrb = Color(0xFFFFE694).copy(alpha = if (isDampened) 0.12f else 0.38f),
            secondaryCaustic = Color(0xFF4FD4FF).copy(alpha = if (isDampened) 0.14f else 0.24f),
            horizonGlow = Color(0xFF2CB5FF).copy(alpha = if (isDampened) 0.10f else 0.18f)
        )

        SolarPhase.GOLDEN_HOUR -> HexTuple(
            accent = when (atmosphere) {
                WeatherAtmosphere.STORM -> Color(0xFFB3A6FF)
                WeatherAtmosphere.RAIN -> Color(0xFF8ED0FF)
                else -> Color(0xFFFFB56B)
            },
            specularTint = if (isDampened) Color(0xFFE8EEF8) else Color(0xFFFFE7CC),
            borderTint = if (isDampened) Color(0xFFC2D6F0) else Color(0xFFFFCE99),
            primaryOrb = Color(0xFFFF963E).copy(alpha = if (isDampened) 0.18f else 0.42f),
            secondaryCaustic = Color(0xFFFFCF75).copy(alpha = if (isDampened) 0.08f else 0.16f),
            horizonGlow = Color(0xFFFF5A66).copy(alpha = if (isDampened) 0.12f else 0.28f)
        )

        SolarPhase.TWILIGHT -> HexTuple(
            accent = Color(0xFF9AC5FF),
            specularTint = Color(0xFFE3EBFF),
            borderTint = Color(0xFFC4D6FF),
            primaryOrb = Color(0xFF8B82FF).copy(alpha = if (isDampened) 0.14f else 0.26f),
            secondaryCaustic = Color(0xFF47B2FF).copy(alpha = 0.14f),
            horizonGlow = Color(0xFF5D6EFF).copy(alpha = 0.14f)
        )

        SolarPhase.NIGHT -> HexTuple(
            accent = when (atmosphere) {
                WeatherAtmosphere.STORM -> Color(0xFFA3B4FF)
                WeatherAtmosphere.SNOW -> Color(0xFFBFEFFF)
                else -> Color(0xFF7AD4FF)
            },
            specularTint = Color(0xFFE6F3FF),
            borderTint = Color(0xFFC7E7FF),
            primaryOrb = Color(0xFFB8DCFF).copy(alpha = if (isDampened) 0.10f else 0.22f),
            secondaryCaustic = Color(0xFF3E8CFF).copy(alpha = 0.10f),
            horizonGlow = Color(0xFF1D4F91).copy(alpha = 0.10f)
        )
    }

    // Extra-transparent OLED crystal glass tokens with pronounced optical reflections
    val glassAlphaTop = when (solarPhase) {
        SolarPhase.NIGHT -> 0.075f
        SolarPhase.TWILIGHT -> 0.09f
        SolarPhase.DAWN, SolarPhase.GOLDEN_HOUR -> 0.105f
        SolarPhase.MORNING, SolarPhase.MIDDAY -> 0.115f
    }
    val glassAlphaBottom = when (solarPhase) {
        SolarPhase.NIGHT -> 0.02f
        SolarPhase.TWILIGHT -> 0.03f
        else -> 0.035f
    }

    val palette = GlassPalette(
        isDark = true,
        surfaceTop = specularTint.copy(alpha = glassAlphaTop),
        surfaceBottom = accent.copy(alpha = glassAlphaBottom),
        surfaceElevated = skyMid.copy(alpha = 0.92f),
        border = borderTint.copy(alpha = 0.22f),
        borderSubtle = specularTint.copy(alpha = 0.10f),
        accent = accent,
        textPrimary = CloudWhite,
        textSecondary = Color(0xFFCCE0F2),
        navBackground = skyBottom.copy(alpha = 0.78f),
        activeChipBackground = accent.copy(alpha = 0.24f),
        specularHighlight = specularTint.copy(alpha = 0.28f),
        specularSecondary = accent.copy(alpha = 0.12f),
        borderHighlight = borderTint.copy(alpha = 0.54f),
        borderBottom = specularTint.copy(alpha = 0.07f),
        navBorderHighlight = borderTint.copy(alpha = 0.56f),
        glowTint = accent.copy(alpha = 0.30f)
    )

    return OledLiquidGlassScene(
        isDark = true,
        solarPhase = solarPhase,
        atmosphere = atmosphere,
        skyTop = skyTop,
        skyMid = skyMid,
        skyBottom = skyBottom,
        primaryOrbColor = primaryOrb,
        secondaryCausticColor = secondaryCaustic,
        horizonGlowColor = horizonGlow,
        orbXFraction = orbX,
        orbYFraction = orbY,
        glassPalette = palette
    )
}

private fun buildPureOledDarkScene(
    solarPhase: SolarPhase,
    atmosphere: WeatherAtmosphere
): OledLiquidGlassScene {
    val (orbX, orbY) = solarOrbAnchor(solarPhase)
    val accent = when (atmosphere) {
        WeatherAtmosphere.STORM -> Color(0xFFA2B6FF)
        WeatherAtmosphere.SNOW -> Color(0xFFBDEFFF)
        WeatherAtmosphere.CLEAR_DAY -> Color(0xFF7AD9FF)
        else -> SkyAccent
    }
    val skyTop = when (atmosphere) {
        WeatherAtmosphere.STORM -> Color(0xFF0A0D1C)
        WeatherAtmosphere.SNOW -> Color(0xFF091522)
        else -> Color(0xFF050E1B)
    }

    val palette = DarkGlassPalette.copy(
        accent = accent,
        activeChipBackground = accent.copy(alpha = 0.22f),
        specularSecondary = accent.copy(alpha = 0.10f),
        glowTint = accent.copy(alpha = 0.25f),
        navBackground = Color(0xFF03060B).copy(alpha = 0.84f)
    )

    return OledLiquidGlassScene(
        isDark = true,
        solarPhase = solarPhase,
        atmosphere = atmosphere,
        skyTop = skyTop,
        skyMid = Color(0xFF010307),
        skyBottom = OledBlack,
        primaryOrbColor = accent.copy(alpha = 0.14f),
        secondaryCausticColor = accent.copy(alpha = 0.07f),
        horizonGlowColor = Color.Transparent,
        orbXFraction = orbX,
        orbYFraction = orbY,
        glassPalette = palette
    )
}

private fun buildLightCrystalScene(
    solarPhase: SolarPhase,
    atmosphere: WeatherAtmosphere
): OledLiquidGlassScene {
    val (orbX, orbY) = solarOrbAnchor(solarPhase)
    val (skyTop, skyMid, skyBottom) = when {
        solarPhase == SolarPhase.GOLDEN_HOUR || solarPhase == SolarPhase.DAWN ->
            Triple(Color(0xFFFDE2CE), Color(0xFFFAEEE6), Color(0xFFFDF7F4))
        atmosphere == WeatherAtmosphere.RAIN || atmosphere == WeatherAtmosphere.STORM ->
            Triple(Color(0xFFC2D6E8), Color(0xFFDCE7F2), Color(0xFFEDF3F8))
        atmosphere == WeatherAtmosphere.SNOW ->
            Triple(Color(0xFFD9E8F6), Color(0xFFECF4FB), Color(0xFFF7FBFE))
        atmosphere == WeatherAtmosphere.FOG || atmosphere == WeatherAtmosphere.OVERCAST ->
            Triple(Color(0xFFCEDEEB), Color(0xFFE3EDF5), Color(0xFFF2F7FA))
        else -> Triple(DaySkyTop, DaySkyMid, DaySkyBottom)
    }

    val warmPhase = solarPhase == SolarPhase.GOLDEN_HOUR || solarPhase == SolarPhase.DAWN
    val accent = if (warmPhase) Color(0xFFB8561A) else SkyAccentDeep
    val orbColor = if (warmPhase) Color(0xFFFFAA5C).copy(alpha = 0.26f) else Color(0xFFFFD166).copy(alpha = 0.24f)

    return OledLiquidGlassScene(
        isDark = false,
        solarPhase = solarPhase,
        atmosphere = atmosphere,
        skyTop = skyTop,
        skyMid = skyMid,
        skyBottom = skyBottom,
        primaryOrbColor = orbColor,
        secondaryCausticColor = Color(0xFF47B5FF).copy(alpha = 0.14f),
        horizonGlowColor = if (warmPhase) Color(0xFFFF8F70).copy(alpha = 0.16f) else Color(0xFF7FD0FF).copy(alpha = 0.12f),
        orbXFraction = orbX,
        orbYFraction = orbY,
        glassPalette = LightGlassPalette.copy(
            accent = accent,
            activeChipBackground = accent.copy(alpha = 0.15f),
            glowTint = accent.copy(alpha = 0.18f)
        )
    )
}

private fun solarOrbAnchor(phase: SolarPhase): Pair<Float, Float> = when (phase) {
    SolarPhase.DAWN -> 0.18f to 0.22f
    SolarPhase.MORNING -> 0.30f to 0.13f
    SolarPhase.MIDDAY -> 0.78f to 0.09f
    SolarPhase.GOLDEN_HOUR -> 0.84f to 0.23f
    SolarPhase.TWILIGHT -> 0.80f to 0.16f
    SolarPhase.NIGHT -> 0.82f to 0.11f
}

private data class HexTuple<A, B, C, D, E, F>(
    val accent: A,
    val specularTint: B,
    val borderTint: C,
    val primaryOrb: D,
    val secondaryCaustic: E,
    val horizonGlow: F
)
