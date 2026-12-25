package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

enum class CelestialMode {
    ECLIPSE,
    SUN,
    MOON;

    fun next(): CelestialMode = when (this) {
        ECLIPSE -> SUN
        SUN -> MOON
        MOON -> ECLIPSE
    }
}

@Immutable
data class CelestialThemeSpec(
    val mode: CelestialMode,
    val isDark: Boolean,
    val solarBacklightIntensity: Float,
    val skyStop0: Color,
    val skyStop1: Color,
    val skyStop2: Color,
    val skyStop3: Color,
    val skyStop4: Color,
    val surfaceColor: Color,
    val surfaceElevatedColor: Color,
    val surfaceBorderColor: Color,
    val onSurfaceColor: Color,
    val accentColor: Color,
    val ctaTopColor: Color,
    val ctaMidColor: Color,
    val ctaBottomColor: Color,
    val ctaBorderTopColor: Color,
    val ctaBorderBottomColor: Color,
    val ctaSubtextColor: Color,
    val hintTextColor: Color
)

val EclipseThemeSpec = CelestialThemeSpec(
    mode = CelestialMode.ECLIPSE,
    isDark = true,
    solarBacklightIntensity = 1f,
    skyStop0 = Color(0xFF110624),
    skyStop1 = Color(0xFF230F45),
    skyStop2 = Color(0xFF3F1B64),
    skyStop3 = Color(0xFF6E306E),
    skyStop4 = Color(0xFF361447),
    surfaceColor = EclipseSurfaceDark,
    surfaceElevatedColor = EclipseSurfaceElevated,
    surfaceBorderColor = CelestiaGold,
    onSurfaceColor = EclipseWarmIvory,
    accentColor = CelestiaGoldBright,
    ctaTopColor = Color(0xFF2A1447),
    ctaMidColor = Color(0xFF190A2E),
    ctaBottomColor = Color(0xFF0E051B),
    ctaBorderTopColor = CelestiaGoldBright,
    ctaBorderBottomColor = ApplejackOrange,
    ctaSubtextColor = CelestiaGoldBright,
    hintTextColor = CelestiaGoldBright.copy(alpha = 0.88f)
)

val SunThemeSpec = CelestialThemeSpec(
    mode = CelestialMode.SUN,
    isDark = false,
    solarBacklightIntensity = 0f,
    skyStop0 = Color(0xFF1E88E5),
    skyStop1 = Color(0xFF56C2FF),
    skyStop2 = Color(0xFFAEE2FF),
    skyStop3 = Color(0xFFFFDCEB),
    skyStop4 = Color(0xFFFFF8E6),
    surfaceColor = CloudWhite,
    surfaceElevatedColor = CloudWhite,
    surfaceBorderColor = PonyMagenta,
    onSurfaceColor = DeepPlumInk,
    accentColor = PonyMagenta,
    ctaTopColor = PonyHotPink,
    ctaMidColor = PonyMagenta,
    ctaBottomColor = TwilightViolet,
    ctaBorderTopColor = CelestiaGoldBright,
    ctaBorderBottomColor = CelestiaGold,
    ctaSubtextColor = CelestiaGoldBright,
    hintTextColor = TwilightDeep.copy(alpha = 0.82f)
)

val MoonThemeSpec = CelestialThemeSpec(
    mode = CelestialMode.MOON,
    isDark = true,
    solarBacklightIntensity = 0f,
    skyStop0 = Color(0xFF070314),
    skyStop1 = Color(0xFF12092E),
    skyStop2 = Color(0xFF1F124C),
    skyStop3 = Color(0xFF2D1A69),
    skyStop4 = Color(0xFF180E3C),
    surfaceColor = LunaSurfaceDark,
    surfaceElevatedColor = LunaSurfaceElevated,
    surfaceBorderColor = LunaSilverRim,
    onSurfaceColor = LunaStarlight,
    accentColor = LunaSilverRim,
    ctaTopColor = Color(0xFF43258A),
    ctaMidColor = Color(0xFF2A1461),
    ctaBottomColor = Color(0xFF190A40),
    ctaBorderTopColor = LunaStarlight,
    ctaBorderBottomColor = LunaSilverRim,
    ctaSubtextColor = LunaSilverRim,
    hintTextColor = LunaStarlight.copy(alpha = 0.82f)
)

fun specForMode(mode: CelestialMode): CelestialThemeSpec = when (mode) {
    CelestialMode.ECLIPSE -> EclipseThemeSpec
    CelestialMode.SUN -> SunThemeSpec
    CelestialMode.MOON -> MoonThemeSpec
}

fun lerpThemeSpec(
    from: CelestialThemeSpec,
    to: CelestialThemeSpec,
    fraction: Float,
    activeMode: CelestialMode
): CelestialThemeSpec {
    val f = fraction.coerceIn(0f, 1f)
    return CelestialThemeSpec(
        mode = activeMode,
        isDark = if (f < 0.5f) from.isDark else to.isDark,
        solarBacklightIntensity = from.solarBacklightIntensity + (to.solarBacklightIntensity - from.solarBacklightIntensity) * f,
        skyStop0 = lerp(from.skyStop0, to.skyStop0, f),
        skyStop1 = lerp(from.skyStop1, to.skyStop1, f),
        skyStop2 = lerp(from.skyStop2, to.skyStop2, f),
        skyStop3 = lerp(from.skyStop3, to.skyStop3, f),
        skyStop4 = lerp(from.skyStop4, to.skyStop4, f),
        surfaceColor = lerp(from.surfaceColor, to.surfaceColor, f),
        surfaceElevatedColor = lerp(from.surfaceElevatedColor, to.surfaceElevatedColor, f),
        surfaceBorderColor = lerp(from.surfaceBorderColor, to.surfaceBorderColor, f),
        onSurfaceColor = lerp(from.onSurfaceColor, to.onSurfaceColor, f),
        accentColor = lerp(from.accentColor, to.accentColor, f),
        ctaTopColor = lerp(from.ctaTopColor, to.ctaTopColor, f),
        ctaMidColor = lerp(from.ctaMidColor, to.ctaMidColor, f),
        ctaBottomColor = lerp(from.ctaBottomColor, to.ctaBottomColor, f),
        ctaBorderTopColor = lerp(from.ctaBorderTopColor, to.ctaBorderTopColor, f),
        ctaBorderBottomColor = lerp(from.ctaBorderBottomColor, to.ctaBorderBottomColor, f),
        ctaSubtextColor = lerp(from.ctaSubtextColor, to.ctaSubtextColor, f),
        hintTextColor = lerp(from.hintTextColor, to.hintTextColor, f)
    )
}

/**
 * Computes frame-synchronized theme colors during celestial transitions.
 * Specifically during -> ECLIPSE:
 *   0.00..0.46: previous mode -> SUN (brightening as Sun rises from left)
 *   0.52..1.00: SUN -> ECLIPSE (darkening + blooming golden backlight as Moon covers Sun from center)
 */
fun resolveAnimatedCelestialThemeSpec(
    previousMode: CelestialMode,
    targetMode: CelestialMode,
    transitionProgress: Float
): CelestialThemeSpec {
    if (previousMode == targetMode || transitionProgress >= 0.999f) {
        return specForMode(targetMode)
    }
    val t = transitionProgress.coerceIn(0f, 1f)
    return if (targetMode == CelestialMode.ECLIPSE) {
        when {
            t < 0.48f -> {
                val f = (t / 0.44f).coerceIn(0f, 1f)
                lerpThemeSpec(specForMode(previousMode), SunThemeSpec, f, if (f < 0.5f) previousMode else CelestialMode.SUN)
            }
            else -> {
                val f = ((t - 0.52f) / 0.48f).coerceIn(0f, 1f)
                lerpThemeSpec(SunThemeSpec, EclipseThemeSpec, f, if (f < 0.35f) CelestialMode.SUN else CelestialMode.ECLIPSE)
            }
        }
    } else {
        lerpThemeSpec(
            from = specForMode(previousMode),
            to = specForMode(targetMode),
            fraction = t,
            activeMode = if (t < 0.5f) previousMode else targetMode
        )
    }
}

val LocalCelestialThemeSpec = staticCompositionLocalOf { EclipseThemeSpec }

private val EclipseColorScheme = darkColorScheme(
    primary = CelestiaGold,
    onPrimary = EclipseVoid,
    primaryContainer = EclipseSurfaceElevated,
    onPrimaryContainer = EclipseWarmIvory,
    secondary = PonyHotPink,
    onSecondary = EclipseVoid,
    tertiary = CelestiaGoldBright,
    onTertiary = EclipseVoid,
    background = EclipseVoid,
    onBackground = EclipseWarmIvory,
    surface = EclipseSurfaceDark,
    onSurface = EclipseWarmIvory
)

private val SunLightColorScheme = lightColorScheme(
    primary = PonyMagenta,
    onPrimary = CloudWhite,
    primaryContainer = PonyRosePastel,
    onPrimaryContainer = DeepPlumInk,
    secondary = TwilightViolet,
    onSecondary = CloudWhite,
    tertiary = CelestiaGold,
    onTertiary = DeepPlumInk,
    background = SkyCream,
    onBackground = DeepPlumInk,
    surface = CloudWhite,
    onSurface = DeepPlumInk
)

private val MoonDarkColorScheme = darkColorScheme(
    primary = LunaSilverRim,
    onPrimary = LunaNightVoid,
    primaryContainer = LunaSurfaceElevated,
    onPrimaryContainer = LunaStarlight,
    secondary = RoyalLavender,
    onSecondary = LunaNightVoid,
    tertiary = SkyMid,
    onTertiary = LunaNightVoid,
    background = LunaNightVoid,
    onBackground = LunaStarlight,
    surface = LunaSurfaceDark,
    onSurface = LunaStarlight
)

@Composable
fun EquestriaHubTheme(
    celestialMode: CelestialMode = CelestialMode.ECLIPSE,
    content: @Composable () -> Unit
) {
    val colorScheme = when (celestialMode) {
        CelestialMode.ECLIPSE -> EclipseColorScheme
        CelestialMode.SUN -> SunLightColorScheme
        CelestialMode.MOON -> MoonDarkColorScheme
    }

    CompositionLocalProvider(LocalCelestialThemeSpec provides specForMode(celestialMode)) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EquestriaTypography,
            content = content
        )
    }
}
