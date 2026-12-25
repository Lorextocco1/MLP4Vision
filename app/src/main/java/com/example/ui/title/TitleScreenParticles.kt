package com.example.ui.title

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint as NativePaint
import android.graphics.Path as NativePath
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ApplejackOrange
import com.example.ui.theme.CelestiaGold
import com.example.ui.theme.CelestiaGoldBright
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.CelestialThemeSpec
import com.example.ui.theme.CloudShadow
import com.example.ui.theme.CloudWhite
import com.example.ui.theme.FluttershyYellow
import com.example.ui.theme.LunaSilverRim
import com.example.ui.theme.LunaStarlight
import com.example.ui.theme.MintHarmony
import com.example.ui.theme.PonyHotPink
import com.example.ui.theme.PonyMagenta
import com.example.ui.theme.RainbowCyan
import com.example.ui.theme.RoyalLavender
import com.example.ui.theme.TwilightViolet
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class SparkleShape {
    SIX_POINT,
    HEART,
    ORB
}

data class AmbientSparkle(
    val xFraction: Float,
    val yFraction: Float,
    val baseRadiusDp: Float,
    val phase: Float,
    val speed: Float,
    val color: Color,
    val shape: SparkleShape
)

data class HarmonyOrb(
    val xFraction: Float,
    val yStartFraction: Float,
    val radiusDp: Float,
    val speed: Float,
    val swayAmplitudeDp: Float,
    val phase: Float,
    val color: Color
)

data class MagicBeamPalette(
    val outerGlow: Color,
    val midBeam: Color,
    val coreLight: Color
)

data class MagicBeamNode(
    val strokeId: Long,
    val x: Float,
    val y: Float,
    val ageSec: Float,
    val maxAgeSec: Float,
    val palette: MagicBeamPalette
)

data class MagicBeamPulse(
    val x: Float,
    val y: Float,
    val angleRad: Float,
    val radiusPx: Float,
    val ageSec: Float,
    val maxAgeSec: Float,
    val palette: MagicBeamPalette
)

private val EclipseVioletBeamPalette = MagicBeamPalette(
    outerGlow = Color(0xFF4B00A8),
    midBeam = Color(0xFF8814FF),
    coreLight = Color(0xFFE4BEFF)
)

private val CelestiaGoldBeamPalette = MagicBeamPalette(
    outerGlow = Color(0xFFD98400),
    midBeam = Color(0xFFFFD54F),
    coreLight = Color(0xFFFFFCE6)
)

private val LunaMidnightBeamPalette = MagicBeamPalette(
    outerGlow = Color(0xFF04103E),
    midBeam = Color(0xFF143C9C),
    coreLight = Color(0xFF9AC6FF)
)

private fun lerpBeamPalette(
    from: MagicBeamPalette,
    to: MagicBeamPalette,
    fraction: Float
): MagicBeamPalette {
    val f = fraction.coerceIn(0f, 1f)
    return MagicBeamPalette(
        outerGlow = lerp(from.outerGlow, to.outerGlow, f),
        midBeam = lerp(from.midBeam, to.midBeam, f),
        coreLight = lerp(from.coreLight, to.coreLight, f)
    )
}

fun resolveMagicBeamPalette(
    previousMode: CelestialMode,
    currentMode: CelestialMode,
    transitionProgress: Float
): MagicBeamPalette {
    fun baseFor(mode: CelestialMode): MagicBeamPalette = when (mode) {
        CelestialMode.ECLIPSE -> EclipseVioletBeamPalette
        CelestialMode.SUN -> CelestiaGoldBeamPalette
        CelestialMode.MOON -> LunaMidnightBeamPalette
    }
    if (previousMode == currentMode || transitionProgress >= 0.999f) {
        return baseFor(currentMode)
    }
    val t = transitionProgress.coerceIn(0f, 1f)
    return when (currentMode) {
        // Raising the Sun -> Celestia's golden beam intervenes right away
        CelestialMode.SUN -> lerpBeamPalette(baseFor(previousMode), CelestiaGoldBeamPalette, t / 0.25f)
        // Raising the Moon -> Luna's pure midnight blue beam intervenes right away
        CelestialMode.MOON -> lerpBeamPalette(baseFor(previousMode), LunaMidnightBeamPalette, t / 0.25f)
        // Forming Eclipse from Moon -> briefly Celestia's gold during sunrise, then Twilight's pure violet
        CelestialMode.ECLIPSE -> when {
            t < 0.18f -> lerpBeamPalette(baseFor(previousMode), CelestiaGoldBeamPalette, t / 0.18f)
            t < 0.52f -> CelestiaGoldBeamPalette
            else -> lerpBeamPalette(CelestiaGoldBeamPalette, EclipseVioletBeamPalette, (t - 0.52f) / 0.36f)
        }
    }
}

val HarmonySparkleColors = listOf(
    CelestiaGoldBright,
    PonyHotPink,
    RainbowCyan,
    RoyalLavender,
    CloudWhite,
    FluttershyYellow,
    MintHarmony
)

fun createAmbientSparkles(count: Int = 36): List<AmbientSparkle> {
    val rng = Random(404)
    return List(count) { index ->
        val shape = when {
            index % 8 == 0 -> SparkleShape.HEART
            index % 4 == 0 -> SparkleShape.ORB
            else -> SparkleShape.SIX_POINT
        }
        AmbientSparkle(
            xFraction = rng.nextFloat(),
            yFraction = 0.04f + rng.nextFloat() * 0.88f,
            baseRadiusDp = 5f + rng.nextFloat() * 8f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            speed = 0.45f + rng.nextFloat() * 0.75f,
            color = HarmonySparkleColors[index % HarmonySparkleColors.size],
            shape = shape
        )
    }
}

fun createHarmonyOrbs(count: Int = 14): List<HarmonyOrb> {
    val rng = Random(622)
    val palette = listOf(
        PonyHotPink,
        RainbowCyan,
        CelestiaGold,
        RoyalLavender,
        ApplejackOrange,
        CloudWhite
    )
    return List(count) { index ->
        HarmonyOrb(
            xFraction = 0.05f + rng.nextFloat() * 0.9f,
            yStartFraction = rng.nextFloat(),
            radiusDp = 18f + rng.nextFloat() * 34f,
            speed = 0.025f + rng.nextFloat() * 0.035f,
            swayAmplitudeDp = 12f + rng.nextFloat() * 20f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            color = palette[index % palette.size]
        )
    }
}

data class SkyLayoutMetrics(
    val arcCenterX: Float,
    val arcCenterY: Float,
    val baseDiameter: Float,
    val bandWidth: Float,
    val celestialCenter: Offset,
    val celestialRadius: Float,
    val horizonY: Float,
    val arcSpanX: Float
)

fun DrawScope.computeSkyMetrics(): SkyLayoutMetrics =
    computeSkyMetrics(size.width, size.height, density)

fun computeSkyMetrics(
    widthPx: Float,
    heightPx: Float,
    density: Float
): SkyLayoutMetrics {
    val minDim = minOf(widthPx, heightPx)
    val baseDiameter = minDim * 0.80f
    val outerRadius = baseDiameter * 0.5f
    val bandWidth = (minDim * 0.016f).coerceIn(6f * density, 14f * density)
    val innerRadius = outerRadius - 5f * (bandWidth * 0.92f)
    val arcCenterX = widthPx * 0.5f
    val arcCenterY = max(heightPx * 0.305f, 98f * density + outerRadius)
    val celestialRadius = (minDim * 0.155f).coerceIn(54f * density, 100f * density)
    val rainbowInnerCrestY = arcCenterY - innerRadius
    val celestialY = max(
        heightPx * 0.315f,
        rainbowInnerCrestY + celestialRadius + 26f * density
    )
    return SkyLayoutMetrics(
        arcCenterX = arcCenterX,
        arcCenterY = arcCenterY,
        baseDiameter = baseDiameter,
        bandWidth = bandWidth,
        celestialCenter = Offset(arcCenterX, celestialY),
        celestialRadius = celestialRadius,
        horizonY = heightPx * 0.62f,
        arcSpanX = widthPx * 0.48f
    )
}

fun computeSolarLightSource(
    metrics: SkyLayoutMetrics,
    currentMode: CelestialMode,
    previousMode: CelestialMode,
    transitionProgress: Float
): Offset {
    if (previousMode == currentMode || transitionProgress >= 0.999f) {
        return metrics.celestialCenter
    }
    val t = transitionProgress.coerceIn(0f, 1f)
    return if (currentMode == CelestialMode.ECLIPSE) {
        if (t >= 0.18f && t < 0.52f) {
            val sunRiseP = smoothStep(((t - 0.18f) / 0.34f).coerceIn(0f, 1f))
            computeRisingArcOffset(metrics, sunRiseP)
        } else {
            metrics.celestialCenter
        }
    } else if (t >= 0.34f) {
        val p = smoothStep(((t - 0.34f) / 0.66f).coerceIn(0f, 1f))
        computeRisingArcOffset(metrics, p)
    } else {
        metrics.celestialCenter
    }
}

fun DrawScope.drawEquestrianSky(
    themeSpec: CelestialThemeSpec,
    transitionProgress: Float
) {
    drawRect(
        brush = Brush.verticalGradient(
            0.00f to themeSpec.skyStop0,
            0.24f to themeSpec.skyStop1,
            0.52f to themeSpec.skyStop2,
            0.78f to themeSpec.skyStop3,
            1.00f to themeSpec.skyStop4
        )
    )

    val twilightGlow = sin(transitionProgress * PI.toFloat()).coerceIn(0f, 1f)
    if (twilightGlow > 0.01f) {
        val horizonCenter = Offset(size.width * 0.5f, size.height * 0.56f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    CelestiaGoldBright.copy(alpha = 0.52f * twilightGlow),
                    ApplejackOrange.copy(alpha = 0.38f * twilightGlow),
                    PonyHotPink.copy(alpha = 0.24f * twilightGlow),
                    Color.Transparent
                ),
                center = horizonCenter,
                radius = size.maxDimension * 0.62f
            ),
            radius = size.maxDimension * 0.62f,
            center = horizonCenter
        )
    }

    val focalCenter = Offset(size.width * 0.5f, size.height * 0.60f)
    val focalColor = when (themeSpec.mode) {
        CelestialMode.ECLIPSE -> CelestiaGold.copy(alpha = 0.22f)
        CelestialMode.SUN -> Color.White.copy(alpha = 0.55f)
        CelestialMode.MOON -> RoyalLavender.copy(alpha = 0.22f)
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(focalColor, Color.Transparent),
            center = focalCenter,
            radius = size.minDimension * 0.56f
        ),
        radius = size.minDimension * 0.56f,
        center = focalCenter
    )
}

fun DrawScope.drawHarmonyRainbowWithClouds(
    metrics: SkyLayoutMetrics,
    alpha: Float = 1f
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f) return

    val bands = listOf(
        PonyMagenta.copy(alpha = 0.52f * a),
        ApplejackOrange.copy(alpha = 0.50f * a),
        FluttershyYellow.copy(alpha = 0.52f * a),
        MintHarmony.copy(alpha = 0.48f * a),
        RainbowCyan.copy(alpha = 0.52f * a),
        TwilightViolet.copy(alpha = 0.50f * a)
    )
    val startAngle = 198f
    val sweepAngle = 144f

    bands.forEachIndexed { index, color ->
        val radius = metrics.baseDiameter * 0.5f - index * (metrics.bandWidth * 0.92f)
        if (radius > 0f) {
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(metrics.arcCenterX - radius, metrics.arcCenterY - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = metrics.bandWidth, cap = StrokeCap.Butt)
            )
        }
    }

    val midRadius = metrics.baseDiameter * 0.5f - 2.5f * (metrics.bandWidth * 0.92f)
    val leftRad = (startAngle * PI / 180.0).toFloat()
    val rightRad = ((startAngle + sweepAngle) * PI / 180.0).toFloat()
    val cloudScale = (size.minDimension / 400f) * 0.62f

    drawFluffyCloud(
        center = Offset(
            x = metrics.arcCenterX + cos(leftRad) * midRadius,
            y = metrics.arcCenterY + sin(leftRad) * midRadius + 3.dp.toPx()
        ),
        scale = cloudScale,
        alpha = 0.96f * a
    )
    drawFluffyCloud(
        center = Offset(
            x = metrics.arcCenterX + cos(rightRad) * midRadius,
            y = metrics.arcCenterY + sin(rightRad) * midRadius + 3.dp.toPx()
        ),
        scale = cloudScale,
        alpha = 0.96f * a
    )
}

/**
 * Draws cyclic celestial motion:
 * - Setting always arcs downward toward the RIGHT (+X)
 * - Rising always arcs upward from the LEFT (-X)
 * - Special Eclipse formation (-> ECLIPSE): Moon sets right, Sun rises normally from left with
 *   14 bright rays, then the Moon slowly rises straight up from the center to cover the Sun
 *   as the abundant solar rays dim into a gentle, warm eclipse glow.
 *
 * Returns the live root-relative position of the solar light source for procedural UI backlighting.
 */
fun DrawScope.drawCelestialCycle(
    metrics: SkyLayoutMetrics,
    currentMode: CelestialMode,
    previousMode: CelestialMode,
    transitionProgress: Float,
    moonBitmap: ImageBitmap,
    rayRotationDeg: Float,
    timeSec: Float,
    logoAnchorY: Float = 0f,
    celestialCenterOverride: Offset? = null,
    celestialScaleOverride: Float = 1f,
    celestialAlphaOverride: Float = 1f
): Offset {
    val zenith = metrics.celestialCenter

    // Steady state (no active transition)
    if (previousMode == currentMode || transitionProgress >= 0.999f) {
        val activeCenter = celestialCenterOverride ?: zenith
        val activeScale = celestialScaleOverride.coerceAtLeast(0f)
        val activeAlpha = celestialAlphaOverride.coerceIn(0f, 1f)
        if (activeAlpha > 0.01f && activeScale > 0.01f) {
            when (currentMode) {
                CelestialMode.ECLIPSE -> drawFormingEclipse(
                    zenith = activeCenter,
                    radius = metrics.celestialRadius * activeScale,
                    coverage = 1f,
                    alpha = activeAlpha,
                    moonBitmap = moonBitmap,
                    rayRotationDeg = rayRotationDeg
                )
                CelestialMode.SUN -> drawSunBody(
                    center = activeCenter,
                    radius = metrics.celestialRadius * activeScale,
                    alpha = activeAlpha,
                    rayCount = 14,
                    rayLengthScale = 1f,
                    rayAlphaScale = 1f,
                    rayWidthScale = 1f,
                    coronaScale = 1f,
                    rotationDeg = rayRotationDeg
                )
                CelestialMode.MOON -> drawMoonBody(
                    center = activeCenter,
                    radius = metrics.celestialRadius * activeScale,
                    alpha = activeAlpha,
                    moonBitmap = moonBitmap
                )
            }
        }
        return activeCenter
    }

    val t = transitionProgress.coerceIn(0f, 1f)
    val leftMagicOrigin = Offset(
        x = metrics.celestialCenter.x - metrics.arcSpanX * 0.58f,
        y = metrics.horizonY + 26.dp.toPx()
    )

    // Special 3-act choreography when forming the Eclipse (MOON -> ECLIPSE)
    if (targetModeIsEclipse(currentMode)) {
        // Act 1 (0.00..0.34): Previous body (Moon) sets toward the RIGHT
        if (t < 0.36f) {
            val p = smoothStep((t / 0.34f).coerceIn(0f, 1f))
            val setPos = computeSettingArcOffset(metrics, p)
            val setAlpha = (1f - ((p - 0.62f) / 0.38f)).coerceIn(0f, 1f)
            val setScale = lerpFloat(1f, 0.78f, p)
            when (previousMode) {
                CelestialMode.MOON -> drawMoonBody(setPos, metrics.celestialRadius * setScale, setAlpha, moonBitmap)
                CelestialMode.SUN -> drawSunBody(setPos, metrics.celestialRadius * setScale, setAlpha, 14, 1f, 1f, 1f, 1f, rayRotationDeg)
                CelestialMode.ECLIPSE -> drawFormingEclipse(setPos, metrics.celestialRadius * setScale, 1f, setAlpha, moonBitmap, rayRotationDeg)
            }
        }

        // Act 2 (0.18..0.52): Celestia's golden levitation beam lifts the Sun from the LEFT up to zenith
        // Act 3 (0.52..1.00): Luna's midnight blue beam lifts Moon from below, blending into Twilight's pure violet
        if (t >= 0.18f) {
            val sunRiseP = smoothStep(((t - 0.18f) / 0.34f).coerceIn(0f, 1f))
            val sunPos = if (t < 0.52f) computeRisingArcOffset(metrics, sunRiseP) else zenith
            val sunScale = if (t < 0.52f) lerpFloat(0.78f, 1f, sunRiseP) else 1f
            val sunAlpha = (sunRiseP / 0.25f).coerceIn(0f, 1f)
            val coverage = if (t <= 0.52f) 0f else smoothStep(((t - 0.52f) / 0.48f).coerceIn(0f, 1f))
            val effectiveMoonStartY = max(
                if (logoAnchorY > 0f) logoAnchorY else metrics.horizonY + metrics.celestialRadius * 0.4f,
                sunPos.y + metrics.celestialRadius * 3.0f
            )

            if (t < 0.56f) {
                val beamLife = sin(((t - 0.18f) / 0.38f).coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
                drawCelestialLevitationBeam(
                    anchor = leftMagicOrigin,
                    bodyCenter = sunPos,
                    bodyRadius = metrics.celestialRadius * sunScale,
                    intensity = beamLife,
                    palette = CelestiaGoldBeamPalette,
                    timeSec = timeSec
                )
            }

            drawFormingEclipse(
                zenith = sunPos,
                radius = metrics.celestialRadius * sunScale,
                coverage = coverage,
                alpha = sunAlpha,
                moonBitmap = moonBitmap,
                rayRotationDeg = rayRotationDeg,
                moonStartY = effectiveMoonStartY
            )

            if (t >= 0.50f) {
                val moonPhase = ((t - 0.50f) / 0.50f).coerceIn(0f, 1f)
                val moonCenter = Offset(zenith.x, lerpFloat(effectiveMoonStartY, zenith.y, coverage))
                val eclipseBeamPalette = lerpBeamPalette(
                    LunaMidnightBeamPalette,
                    EclipseVioletBeamPalette,
                    smoothStep(((moonPhase - 0.45f) / 0.45f).coerceIn(0f, 1f))
                )
                val beamLife = sin(moonPhase * PI.toFloat()).coerceIn(0f, 1f)
                drawCelestialLevitationBeam(
                    anchor = Offset(zenith.x, effectiveMoonStartY + metrics.celestialRadius * 0.45f),
                    bodyCenter = moonCenter,
                    bodyRadius = metrics.celestialRadius,
                    intensity = beamLife,
                    palette = eclipseBeamPalette,
                    timeSec = timeSec
                )
            }
            return sunPos
        }
        return zenith
    }

    // Standard cyclic Sunrise / Sunset (ECLIPSE -> SUN or SUN -> MOON)
    // Outgoing body sets slowly toward the RIGHT (0.00..0.58)
    if (t < 0.58f) {
        val p = smoothStep((t / 0.58f).coerceIn(0f, 1f))
        val setPos = computeSettingArcOffset(metrics, p)
        val setAlpha = (1f - ((p - 0.65f) / 0.35f)).coerceIn(0f, 1f)
        val setScale = lerpFloat(1f, 0.78f, p)
        when (previousMode) {
            CelestialMode.ECLIPSE -> drawFormingEclipse(setPos, metrics.celestialRadius * setScale, 1f, setAlpha, moonBitmap, rayRotationDeg)
            CelestialMode.SUN -> drawSunBody(setPos, metrics.celestialRadius * setScale, setAlpha, 14, 1f, 1f, 1f, 1f, rayRotationDeg)
            CelestialMode.MOON -> drawMoonBody(setPos, metrics.celestialRadius * setScale, setAlpha, moonBitmap)
        }
    }

    // Incoming body rises slowly from the LEFT (0.34..1.00) lifted by its alicorn's magic beam
    if (t >= 0.34f) {
        val rawRise = ((t - 0.34f) / 0.66f).coerceIn(0f, 1f)
        val p = smoothStep(rawRise)
        val risePos = computeRisingArcOffset(metrics, p)
        val riseAlpha = (p / 0.28f).coerceIn(0f, 1f)
        val riseScale = lerpFloat(0.78f, 1f, p)
        val liftIntensity = sin(rawRise * PI.toFloat()).coerceIn(0f, 1f)
        val liftPalette = when (currentMode) {
            CelestialMode.SUN -> CelestiaGoldBeamPalette
            CelestialMode.MOON -> LunaMidnightBeamPalette
            CelestialMode.ECLIPSE -> EclipseVioletBeamPalette
        }
        drawCelestialLevitationBeam(
            anchor = leftMagicOrigin,
            bodyCenter = risePos,
            bodyRadius = metrics.celestialRadius * riseScale,
            intensity = liftIntensity,
            palette = liftPalette,
            timeSec = timeSec
        )
        when (currentMode) {
            CelestialMode.SUN -> drawSunBody(risePos, metrics.celestialRadius * riseScale, riseAlpha, 14, 1f, 1f, 1f, 1f, rayRotationDeg)
            CelestialMode.MOON -> drawMoonBody(risePos, metrics.celestialRadius * riseScale, riseAlpha, moonBitmap)
            CelestialMode.ECLIPSE -> drawFormingEclipse(risePos, metrics.celestialRadius * riseScale, 1f, riseAlpha, moonBitmap, rayRotationDeg)
        }
        return risePos
    }

    return zenith
}

private fun targetModeIsEclipse(mode: CelestialMode): Boolean = mode == CelestialMode.ECLIPSE

private fun computeSettingArcOffset(metrics: SkyLayoutMetrics, p: Float): Offset {
    val angle = p * (PI.toFloat() / 2f)
    return Offset(
        x = metrics.celestialCenter.x + sin(angle) * metrics.arcSpanX,
        y = metrics.celestialCenter.y + (1f - cos(angle)) * (metrics.horizonY - metrics.celestialCenter.y)
    )
}

private fun computeRisingArcOffset(metrics: SkyLayoutMetrics, p: Float): Offset {
    val angle = p * (PI.toFloat() / 2f)
    return Offset(
        x = metrics.celestialCenter.x - cos(angle) * metrics.arcSpanX,
        y = metrics.celestialCenter.y + (1f - sin(angle)) * (metrics.horizonY - metrics.celestialCenter.y)
    )
}

private fun DrawScope.drawFormingEclipse(
    zenith: Offset,
    radius: Float,
    coverage: Float,
    alpha: Float,
    moonBitmap: ImageBitmap,
    rayRotationDeg: Float,
    moonStartY: Float = zenith.y + radius * 3.1f
) {
    if (alpha <= 0.01f || radius <= 1f) return
    val c = coverage.coerceIn(0f, 1f)

    // As the Moon covers the Sun (c: 0 -> 1), the blinding yellow-white solar rays dim into a
    // gentle, lukewarm golden eclipse glow ("un tiepido bagliore") peeking cleanly past the Moon rim
    val rayLengthScale = lerpFloat(1.08f, 0.78f, c)
    val rayAlphaScale = lerpFloat(1.00f, 0.42f, c)
    val rayWidthScale = lerpFloat(1.05f, 0.68f, c)
    val coronaScale = lerpFloat(1.05f, 0.58f, c)
    val blindingScale = lerpFloat(1.00f, 0.18f, c)

    drawSunBody(
        center = zenith,
        radius = radius,
        alpha = alpha,
        rayCount = 14,
        rayLengthScale = rayLengthScale,
        rayAlphaScale = rayAlphaScale,
        rayWidthScale = rayWidthScale,
        coronaScale = coronaScale,
        blindingScale = blindingScale,
        warmEclipseTint = c,
        rotationDeg = rayRotationDeg
    )

    // Moon rises straight up from behind the MLP logo onto the Sun
    if (c > 0.005f) {
        val moonY = lerpFloat(moonStartY, zenith.y, c)
        val moonCenter = Offset(zenith.x, moonY)
        val moonAlpha = (alpha * (c / 0.10f).coerceIn(0f, 1f)).coerceIn(0f, 1f)

        // Warm golden-amber eclipse corona ring behind the Moon so rotating rays & rim stay clear
        val backCoronaAlpha = alpha * ((c - 0.35f) / 0.65f).coerceIn(0f, 1f) * 0.62f
        if (backCoronaAlpha > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.58f to CelestiaGoldBright.copy(alpha = backCoronaAlpha),
                    0.74f to ApplejackOrange.copy(alpha = backCoronaAlpha * 0.55f),
                    1.00f to Color.Transparent,
                    center = moonCenter,
                    radius = radius * 1.48f
                ),
                radius = radius * 1.48f,
                center = moonCenter
            )
        }

        drawMareMoonBitmap(
            moonBitmap = moonBitmap,
            center = moonCenter,
            radius = radius,
            alpha = moonAlpha
        )

        // Subtle warm corona rim grows softly as totality approaches
        val rimAlpha = alpha * ((c - 0.55f) / 0.45f).coerceIn(0f, 1f) * 0.78f
        if (rimAlpha > 0.01f) {
            drawCircle(
                color = CelestiaGoldBright.copy(alpha = rimAlpha),
                radius = radius,
                center = moonCenter,
                style = Stroke(width = 2.2.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawSunBody(
    center: Offset,
    radius: Float,
    alpha: Float,
    rayCount: Int,
    rayLengthScale: Float,
    rayAlphaScale: Float,
    rayWidthScale: Float,
    coronaScale: Float,
    rotationDeg: Float,
    blindingScale: Float = 1f,
    warmEclipseTint: Float = 0f
) {
    if (alpha <= 0.01f || radius <= 1f) return

    // 1. Massive blinding white-yellow overexposure glare (eliminates hard marble appearance)
    val glareRadius = radius * (2.25f + 1.30f * blindingScale) * coronaScale
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color.White.copy(alpha = (0.72f + 0.24f * blindingScale) * alpha),
            0.24f to Color(0xFFFFFDE6).copy(alpha = (0.58f + 0.24f * blindingScale) * alpha * coronaScale),
            0.48f to Color(0xFFFFEE58).copy(alpha = 0.46f * alpha * coronaScale),
            0.74f to CelestiaGoldBright.copy(alpha = 0.20f * alpha * coronaScale),
            1.00f to Color.Transparent,
            center = center,
            radius = glareRadius
        ),
        radius = glareRadius,
        center = center
    )

    // 2. Circularly rotating solar rays
    drawCircularSolarRays(
        center = center,
        rayCount = rayCount,
        longLength = radius * 2.45f * rayLengthScale,
        shortLength = radius * 1.84f * rayLengthScale,
        widthScale = rayWidthScale,
        alpha = alpha * rayAlphaScale,
        warmEclipseTint = warmEclipseTint,
        rotationDeg = rotationDeg
    )

    // 3. Soft optical Gaussian bloom right around the solar ball (no hard boundary!)
    if (blindingScale > 0.05f) {
        drawIntoCanvas { canvas ->
            val paint = NativePaint().apply {
                isAntiAlias = true
                style = NativePaint.Style.FILL
                color = Color(0xFFFFF380).copy(alpha = 0.72f * alpha * blindingScale).toArgb()
                maskFilter = BlurMaskFilter((18.dp.toPx() * blindingScale).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawCircle(center.x, center.y, radius * 1.06f, paint)
        }
    }

    // 4. Incandescent yellow-into-blinding-white Sun ball (symmetrical, zero dark rim, zero outline)
    val softEdgeRadius = radius * (1.02f + 0.14f * blindingScale)
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color.White.copy(alpha = alpha),
            0.46f to Color.White.copy(alpha = 0.99f * alpha),
            0.66f to Color(0xFFFFFBD1).copy(alpha = 0.96f * alpha),
            0.82f to Color(0xFFFFEB3B).copy(alpha = 0.90f * alpha),
            0.93f to FluttershyYellow.copy(alpha = 0.56f * alpha),
            1.00f to Color.Transparent,
            center = center,
            radius = softEdgeRadius
        ),
        radius = softEdgeRadius,
        center = center
    )

    // 5. Pure overexposed blinding white inner flare
    if (blindingScale > 0.05f) {
        val flareRadius = radius * 0.88f
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to Color.White.copy(alpha = alpha * blindingScale),
                0.55f to Color.White.copy(alpha = 0.72f * alpha * blindingScale),
                1.00f to Color.Transparent,
                center = center,
                radius = flareRadius
            ),
            radius = flareRadius,
            center = center
        )
    }
}

private fun DrawScope.drawMoonBody(
    center: Offset,
    radius: Float,
    alpha: Float,
    moonBitmap: ImageBitmap
) {
    if (alpha <= 0.01f || radius <= 1f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                LunaStarlight.copy(alpha = 0.65f * alpha),
                LunaSilverRim.copy(alpha = 0.34f * alpha),
                RoyalLavender.copy(alpha = 0.16f * alpha),
                Color.Transparent
            ),
            center = center,
            radius = radius * 1.95f
        ),
        radius = radius * 1.95f,
        center = center
    )
    drawMareMoonBitmap(moonBitmap = moonBitmap, center = center, radius = radius, alpha = alpha)
    drawCircle(
        color = LunaSilverRim.copy(alpha = 0.72f * alpha),
        radius = radius,
        center = center,
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawCircularSolarRays(
    center: Offset,
    rayCount: Int,
    longLength: Float,
    shortLength: Float,
    widthScale: Float,
    alpha: Float,
    warmEclipseTint: Float,
    rotationDeg: Float
) {
    if (alpha <= 0.01f) return
    val stepDeg = 360f / rayCount
    val midRayColor = lerp(Color(0xFFFFF59D), CelestiaGoldBright, warmEclipseTint.coerceIn(0f, 1f))
    val tipRayColor = lerp(FluttershyYellow, ApplejackOrange, warmEclipseTint.coerceIn(0f, 1f))
    rotate(degrees = rotationDeg, pivot = center) {
        for (i in 0 until rayCount) {
            val angleRad = ((i * stepDeg) * PI / 180.0).toFloat()
            val halfSweepRad = (if (i % 2 == 0) 0.072f else 0.050f) * widthScale
            val rayLength = if (i % 2 == 0) longLength else shortLength

            val p1 = Offset(
                center.x + cos(angleRad - halfSweepRad) * rayLength,
                center.y + sin(angleRad - halfSweepRad) * rayLength
            )
            val p2 = Offset(
                center.x + cos(angleRad + halfSweepRad) * rayLength,
                center.y + sin(angleRad + halfSweepRad) * rayLength
            )
            val rayPath = Path().apply {
                moveTo(center.x, center.y)
                lineTo(p1.x, p1.y)
                lineTo(p2.x, p2.y)
                close()
            }
            drawPath(
                path = rayPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.94f * alpha),
                        midRayColor.copy(alpha = 0.62f * alpha),
                        tipRayColor.copy(alpha = 0.20f * alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = rayLength
                )
            )
        }
    }
}

private fun DrawScope.drawMareMoonBitmap(
    moonBitmap: ImageBitmap,
    center: Offset,
    radius: Float,
    alpha: Float
) {
    val bitmapSide = (radius * 2f * (1024f / 850f)).roundToInt().coerceAtLeast(1)
    drawImage(
        image = moonBitmap,
        dstOffset = IntOffset(
            x = (center.x - bitmapSide / 2f).roundToInt(),
            y = (center.y - bitmapSide / 2f).roundToInt()
        ),
        dstSize = IntSize(bitmapSide, bitmapSide),
        alpha = alpha
    )
}

/**
 * True procedural dynamic lighting for dark UI surfaces during Eclipse mode.
 * Computes the incident light vector from the real-time celestial light source (Sun behind Moon)
 * to the UI element's root coordinates, rendering:
 *  1. An unbounded elliptical atmospheric solar bloom (reaches alpha=0 cleanly in every direction—zero box edges)
 *  2. A directional solar crescent flare oriented toward the eclipsed Sun
 *  3. Dual-pass optical Gaussian BlurMaskFilter silhouette bleeds + directional SweepGradient rim
 */
fun DrawScope.drawProceduralEclipseLighting(
    intensity: Float,
    lightSourceRoot: Offset,
    elementCenterRoot: Offset,
    timeSec: Float,
    cornerRadiusPx: Float
) {
    if (intensity <= 0.01f || size.width <= 1f || size.height <= 1f) return

    val (nx, ny) = if (elementCenterRoot == Offset.Zero) {
        0f to 1f
    } else {
        val dx = elementCenterRoot.x - lightSourceRoot.x
        val dy = elementCenterRoot.y - lightSourceRoot.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        (dx / dist) to (dy / dist)
    }

    // Procedural organic solar corona modulation (harmonic flicker)
    val phase = timeSec * 1.9f + elementCenterRoot.x * 0.008f + elementCenterRoot.y * 0.005f
    val coronaMod = 0.88f + 0.12f * (0.65f * sin(phase) + 0.35f * sin(phase * 2.3f))
    val alphaFactor = (intensity * coronaMod).coerceIn(0f, 1f)

    // 1. Wide elliptical atmospheric solar aura streaming away from the Sun (no drawRect bounds!)
    val padX = 46.dp.toPx() * intensity
    val padY = 40.dp.toPx() * intensity
    val bloomRx = size.width * 0.5f + padX
    val bloomRy = size.height * 0.5f + padY
    val bloomCenter = Offset(
        x = size.width * 0.5f + nx * 12.dp.toPx() * intensity,
        y = size.height * 0.5f + ny * 10.dp.toPx() * intensity
    )
    scale(
        scaleX = 1f,
        scaleY = (bloomRy / bloomRx).coerceAtLeast(0.05f),
        pivot = bloomCenter
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to CelestiaGoldBright.copy(alpha = 0.46f * alphaFactor),
                0.42f to CelestiaGold.copy(alpha = 0.28f * alphaFactor),
                0.74f to ApplejackOrange.copy(alpha = 0.11f * alphaFactor),
                1.00f to Color.Transparent,
                center = bloomCenter,
                radius = bloomRx
            ),
            radius = bloomRx,
            center = bloomCenter
        )
    }

    // 2. Directional solar flare halo concentrated toward the Sun-facing silhouette edge
    val flareRx = size.width * 0.48f + 24.dp.toPx() * intensity
    val flareRy = size.height * 0.48f + 22.dp.toPx() * intensity
    val flareCenter = Offset(
        x = size.width * 0.5f - nx * minOf(size.width * 0.16f, 18.dp.toPx()),
        y = size.height * 0.5f - ny * minOf(size.height * 0.24f, 12.dp.toPx())
    )
    scale(
        scaleX = 1f,
        scaleY = (flareRy / flareRx).coerceAtLeast(0.05f),
        pivot = flareCenter
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to Color.White.copy(alpha = 0.24f * alphaFactor),
                0.38f to CelestiaGoldBright.copy(alpha = 0.22f * alphaFactor),
                0.74f to CelestiaGold.copy(alpha = 0.08f * alphaFactor),
                1.00f to Color.Transparent,
                center = flareCenter,
                radius = flareRx
            ),
            radius = flareRx,
            center = flareCenter
        )
    }

    // 3. Dual-pass optical Gaussian BlurMaskFilter silhouette bleed + directional SweepGradient rim
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        val wideBlurRadius = (20.dp.toPx() * intensity).coerceAtLeast(1f)
        val widePaint = NativePaint().apply {
            isAntiAlias = true
            style = NativePaint.Style.FILL
            color = ApplejackOrange.copy(alpha = 0.42f * alphaFactor).toArgb()
            maskFilter = BlurMaskFilter(wideBlurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        val wideOffsetX = nx * 5.dp.toPx()
        val wideOffsetY = ny * 5.dp.toPx()
        val wideRect = RectF(
            wideOffsetX - 3.dp.toPx(),
            wideOffsetY - 2.dp.toPx(),
            size.width + wideOffsetX + 3.dp.toPx(),
            size.height + wideOffsetY + 2.dp.toPx()
        )
        native.drawRoundRect(wideRect, cornerRadiusPx, cornerRadiusPx, widePaint)

        val coreBlurRadius = (9.dp.toPx() * intensity).coerceAtLeast(1f)
        val corePaint = NativePaint().apply {
            isAntiAlias = true
            style = NativePaint.Style.FILL
            color = CelestiaGoldBright.copy(alpha = 0.62f * alphaFactor).toArgb()
            maskFilter = BlurMaskFilter(coreBlurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        val coreOffsetX = nx * 2.dp.toPx()
        val coreOffsetY = ny * 2.dp.toPx()
        val coreRect = RectF(
            coreOffsetX - 1.5.dp.toPx(),
            coreOffsetY - 1.5.dp.toPx(),
            size.width + coreOffsetX + 1.5.dp.toPx(),
            size.height + coreOffsetY + 1.5.dp.toPx()
        )
        native.drawRoundRect(coreRect, cornerRadiusPx, cornerRadiusPx, corePaint)

        // Directional SweepGradient rim oriented toward the Sun angle
        val lightAngleDeg = Math.toDegrees(atan2(-ny.toDouble(), -nx.toDouble())).toFloat()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sweep = SweepGradient(
            cx,
            cy,
            intArrayOf(
                CelestiaGoldBright.copy(alpha = 0.92f * alphaFactor).toArgb(),
                ApplejackOrange.copy(alpha = 0.52f * alphaFactor).toArgb(),
                CelestiaGold.copy(alpha = 0.14f * alphaFactor).toArgb(),
                ApplejackOrange.copy(alpha = 0.52f * alphaFactor).toArgb(),
                CelestiaGoldBright.copy(alpha = 0.92f * alphaFactor).toArgb()
            ),
            floatArrayOf(0f, 0.22f, 0.5f, 0.78f, 1f)
        )
        val matrix = android.graphics.Matrix().apply {
            postRotate(lightAngleDeg, cx, cy)
        }
        sweep.setLocalMatrix(matrix)

        val rimPaint = NativePaint().apply {
            isAntiAlias = true
            style = NativePaint.Style.STROKE
            strokeWidth = 3.2.dp.toPx()
            shader = sweep
            maskFilter = BlurMaskFilter(3.5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
        }
        val rimRect = RectF(0f, 0f, size.width, size.height)
        native.drawRoundRect(rimRect, cornerRadiusPx, cornerRadiusPx, rimPaint)
    }
}

/**
 * Smoothly feathered optical backlight for Light (SUN) and Night (MOON) themes,
 * eliminating flat unblurred pill borders.
 */
fun DrawScope.drawSoftAmbientPillGlow(
    mode: CelestialMode,
    intensity: Float,
    pulse: Float,
    cornerRadiusPx: Float
) {
    if (intensity <= 0.01f || size.width <= 1f || size.height <= 1f) return
    val effectiveAlpha = (intensity * (0.76f + 0.24f * pulse)).coerceIn(0f, 1f)

    val (coreColor, midColor, outerColor) = when (mode) {
        CelestialMode.SUN -> Triple(PonyHotPink, CelestiaGold, TwilightViolet)
        CelestialMode.MOON -> Triple(LunaStarlight, RoyalLavender, RainbowCyan)
        CelestialMode.ECLIPSE -> Triple(CelestiaGoldBright, CelestiaGold, ApplejackOrange)
    }

    val padX = 38.dp.toPx()
    val padY = 30.dp.toPx()
    val rx = size.width * 0.5f + padX
    val ry = size.height * 0.5f + padY
    val center = Offset(size.width * 0.5f, size.height * 0.5f)

    scale(
        scaleX = 1f,
        scaleY = (ry / rx).coerceAtLeast(0.05f),
        pivot = center
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to coreColor.copy(alpha = 0.44f * effectiveAlpha),
                0.44f to midColor.copy(alpha = 0.26f * effectiveAlpha),
                0.76f to outerColor.copy(alpha = 0.10f * effectiveAlpha),
                1.00f to Color.Transparent,
                center = center,
                radius = rx
            ),
            radius = rx,
            center = center
        )
    }

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val blurRadius = (16.dp.toPx() * effectiveAlpha).coerceAtLeast(1f)
        val glowPaint = NativePaint().apply {
            isAntiAlias = true
            style = NativePaint.Style.FILL
            color = coreColor.copy(alpha = 0.38f * effectiveAlpha).toArgb()
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        val glowRect = RectF(
            -3.dp.toPx(),
            -2.dp.toPx(),
            size.width + 3.dp.toPx(),
            size.height + 2.dp.toPx()
        )
        native.drawRoundRect(glowRect, cornerRadiusPx, cornerRadiusPx, glowPaint)
    }
}

fun DrawScope.drawHarmonyOrbs(orbs: List<HarmonyOrb>, timeSec: Float) {
    orbs.forEach { orb ->
        val progress = (orb.yStartFraction - timeSec * orb.speed).mod(1.2f) - 0.1f
        val y = progress * size.height
        val x = orb.xFraction * size.width +
            sin(timeSec * 0.9f + orb.phase) * orb.swayAmplitudeDp.dp.toPx()
        val radius = orb.radiusDp.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    orb.color.copy(alpha = 0.28f),
                    orb.color.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(x, y),
                radius = radius
            ),
            radius = radius,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawFluffyCloud(
    center: Offset,
    scale: Float,
    alpha: Float
) {
    val puffs = listOf(
        Triple(-42f, 10f, 30f),
        Triple(-18f, -10f, 38f),
        Triple(16f, -14f, 42f),
        Triple(46f, 6f, 32f),
        Triple(0f, 16f, 36f)
    )
    puffs.forEach { (dx, dy, r) ->
        drawCircle(
            color = CloudShadow.copy(alpha = alpha * 0.75f),
            radius = r * scale,
            center = Offset(center.x + dx * scale, center.y + (dy + 6f) * scale)
        )
    }
    puffs.forEach { (dx, dy, r) ->
        drawCircle(
            color = CloudWhite.copy(alpha = alpha),
            radius = r * scale,
            center = Offset(center.x + dx * scale, center.y + dy * scale)
        )
    }
}

fun DrawScope.drawAmbientSparkles(sparkles: List<AmbientSparkle>, timeSec: Float) {
    sparkles.forEach { s ->
        val twinkle = (0.5f + 0.5f * sin(timeSec * s.speed * 2.0f + s.phase)).coerceIn(0.12f, 1f)
        val radius = s.baseRadiusDp.dp.toPx() * (0.65f + 0.45f * twinkle)
        val center = Offset(s.xFraction * size.width, s.yFraction * size.height)
        drawMagicShape(
            shape = s.shape,
            center = center,
            radius = radius,
            color = s.color,
            alpha = twinkle * 0.92f,
            rotationDeg = 0f
        )
    }
}

/**
 * Draws a dynamic, unified alicorn telekinetic levitation beam lifting a rising Sun / Moon / Eclipse.
 * Uses smooth curved Bezier ribbon paths with BlurMaskFilter and animated flowing energy shaders.
 */
private fun DrawScope.drawCelestialLevitationBeam(
    anchor: Offset,
    bodyCenter: Offset,
    bodyRadius: Float,
    intensity: Float,
    palette: MagicBeamPalette,
    timeSec: Float
) {
    if (intensity <= 0.01f || bodyRadius <= 1f) return

    // 1. Soft enveloping Gaussian aura behind the rising celestial body
    drawIntoCanvas { canvas ->
        val auraPaint = NativePaint().apply {
            isAntiAlias = true
            style = NativePaint.Style.FILL
            color = palette.outerGlow.copy(alpha = 0.44f * intensity).toArgb()
            maskFilter = BlurMaskFilter((26.dp.toPx() * intensity).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.nativeCanvas.drawCircle(bodyCenter.x, bodyCenter.y, bodyRadius * 1.48f, auraPaint)
    }

    // 2. Smooth flowing levitation stream from lower horizon anchor up to the celestial body
    val sampleCount = 18
    val streamPoints = ArrayList<Offset>(sampleCount)
    val streamLives = ArrayList<Float>(sampleCount)
    val streamPalettes = ArrayList<MagicBeamPalette>(sampleCount)
    val ctrl = Offset(
        x = lerpFloat(anchor.x, bodyCenter.x, 0.35f) - 24.dp.toPx() * sin(timeSec * 2.1f),
        y = lerpFloat(anchor.y, bodyCenter.y, 0.62f)
    )
    for (i in 0 until sampleCount) {
        val u = i.toFloat() / (sampleCount - 1)
        val inv = 1f - u
        val bx = inv * inv * anchor.x + 2f * inv * u * ctrl.x + u * u * bodyCenter.x
        val by = inv * inv * anchor.y + 2f * inv * u * ctrl.y + u * u * bodyCenter.y
        streamPoints.add(Offset(bx, by))
        streamLives.add(intensity * (0.25f + 0.75f * sin(u * PI.toFloat() * 0.65f)))
        streamPalettes.add(palette)
    }
    drawDynamicMagicRibbon(
        points = streamPoints,
        lives = streamLives,
        palettes = streamPalettes,
        maxHalfWidthPx = 15.dp.toPx() * intensity,
        timeSec = timeSec,
        alphaScale = intensity,
        drawHeadOrb = false
    )

    // 3. Two dynamic orbiting alicorn energy wisps cradling the celestial disc
    for (orbitIndex in 0..1) {
        val dir = if (orbitIndex == 0) 1f else -1f
        val startAngle = timeSec * 2.6f * dir + orbitIndex * PI.toFloat()
        val arcSamples = 14
        val arcPts = ArrayList<Offset>(arcSamples)
        val arcLives = ArrayList<Float>(arcSamples)
        val arcPalettes = ArrayList<MagicBeamPalette>(arcSamples)
        val orbitR = bodyRadius * (1.22f + 0.08f * sin(timeSec * 3.4f + orbitIndex))
        for (k in 0 until arcSamples) {
            val u = k.toFloat() / (arcSamples - 1)
            val ang = startAngle + u * 2.25f * dir
            arcPts.add(
                Offset(
                    x = bodyCenter.x + cos(ang) * orbitR,
                    y = bodyCenter.y + sin(ang) * orbitR
                )
            )
            arcLives.add(intensity * sin(u * PI.toFloat()))
            arcPalettes.add(palette)
        }
        drawDynamicMagicRibbon(
            points = arcPts,
            lives = arcLives,
            palettes = arcPalettes,
            maxHalfWidthPx = 8.5.dp.toPx() * intensity,
            timeSec = timeSec,
            alphaScale = intensity * 0.92f,
            drawHeadOrb = true
        )
    }
}

/**
 * Draws monochrome alicorn horn magic beams for drag trails and taps using unified
 * GPU-blurred Bezier ribbon paths (zero segmented joints or flat stacked layers):
 * - Pure Violet in Eclipse mode (Twilight Sparkle)
 * - Golden when raising the Sun / Sun mode (Princess Celestia)
 * - Deep Midnight Blue when raising the Moon / Moon mode (Princess Luna)
 */
fun DrawScope.drawMagicBeams(
    nodes: List<MagicBeamNode>,
    pulses: List<MagicBeamPulse>,
    timeSec: Float
) {
    // 1. Continuous flowing drag ribbons grouped by strokeId
    if (nodes.isNotEmpty()) {
        var startIndex = 0
        while (startIndex < nodes.size) {
            val currentStrokeId = nodes[startIndex].strokeId
            var endIndex = startIndex + 1
            while (endIndex < nodes.size && nodes[endIndex].strokeId == currentStrokeId) {
                endIndex++
            }

            val pts = ArrayList<Offset>(endIndex - startIndex)
            val lives = ArrayList<Float>(endIndex - startIndex)
            val palettes = ArrayList<MagicBeamPalette>(endIndex - startIndex)
            for (i in startIndex until endIndex) {
                val n = nodes[i]
                val life = (1f - n.ageSec / n.maxAgeSec).coerceIn(0f, 1f)
                if (life > 0.01f) {
                    pts.add(Offset(n.x, n.y))
                    lives.add(life)
                    palettes.add(n.palette)
                }
            }
            if (pts.isNotEmpty()) {
                drawDynamicMagicRibbon(
                    points = pts,
                    lives = lives,
                    palettes = palettes,
                    maxHalfWidthPx = 13.5.dp.toPx(),
                    timeSec = timeSec,
                    alphaScale = 1f,
                    drawHeadOrb = true
                )
            }
            startIndex = endIndex
        }
    }

    // 2. Dynamic swirling tap flares (smooth organic tendrils + Gaussian optical bloom)
    pulses.forEach { pulse ->
        val progress = (pulse.ageSec / pulse.maxAgeSec).coerceIn(0f, 1f)
        val life = (1f - progress) * (1f - progress * 0.30f)
        if (life <= 0.01f) return@forEach

        val center = Offset(pulse.x, pulse.y)
        val pal = pulse.palette

        // Soft Gaussian-blurred pulsing optical bloom
        drawIntoCanvas { canvas ->
            val bloomRadius = pulse.radiusPx * (0.36f + 0.52f * progress)
            val outerPaint = NativePaint().apply {
                isAntiAlias = true
                style = NativePaint.Style.FILL
                color = pal.outerGlow.copy(alpha = 0.42f * life).toArgb()
                maskFilter = BlurMaskFilter((20.dp.toPx() * (0.5f + 0.5f * life)).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawCircle(center.x, center.y, bloomRadius, outerPaint)

            val corePaint = NativePaint().apply {
                isAntiAlias = true
                style = NativePaint.Style.FILL
                color = pal.coreLight.copy(alpha = 0.72f * life).toArgb()
                maskFilter = BlurMaskFilter(7.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawCircle(center.x, center.y, bloomRadius * 0.35f, corePaint)
        }

        // Three dynamically swirling curved magic tendrils expanding from the tap center
        val tendrilSamples = 10
        for (arm in 0 until 3) {
            val baseAngle = pulse.angleRad + arm * ((2.0 * PI / 3.0).toFloat()) + timeSec * 1.8f
            val armPts = ArrayList<Offset>(tendrilSamples)
            val armLives = ArrayList<Float>(tendrilSamples)
            val armPalettes = ArrayList<MagicBeamPalette>(tendrilSamples)
            val maxReach = pulse.radiusPx * (0.30f + 0.85f * progress)

            for (s in 0 until tendrilSamples) {
                val u = s.toFloat() / (tendrilSamples - 1)
                val r = maxReach * u
                val curveAngle = baseAngle + u * 0.95f * sin(u * 2.4f + timeSec * 3.5f)
                armPts.add(
                    Offset(
                        x = center.x + cos(curveAngle) * r,
                        y = center.y + sin(curveAngle) * r
                    )
                )
                armLives.add(life * (1f - u * 0.45f))
                armPalettes.add(pal)
            }
            drawDynamicMagicRibbon(
                points = armPts,
                lives = armLives,
                palettes = armPalettes,
                maxHalfWidthPx = 7.5.dp.toPx() * (0.4f + 0.6f * life),
                timeSec = timeSec,
                alphaScale = life,
                drawHeadOrb = false
            )
        }
    }
}

/**
 * Renders a single atomic tapered Bezier ribbon Path with GPU BlurMaskFilter and a
 * dynamically flowing animated LinearGradient shader (no segment joints or flat layering).
 */
private fun DrawScope.drawDynamicMagicRibbon(
    points: List<Offset>,
    lives: List<Float>,
    palettes: List<MagicBeamPalette>,
    maxHalfWidthPx: Float,
    timeSec: Float,
    alphaScale: Float,
    drawHeadOrb: Boolean
) {
    if (points.isEmpty() || alphaScale <= 0.01f) return

    // Deduplicate overlapping zero-distance points
    val cleanPts = ArrayList<Offset>(points.size)
    val cleanLives = ArrayList<Float>(lives.size)
    val cleanPalettes = ArrayList<MagicBeamPalette>(palettes.size)
    for (i in points.indices) {
        val pt = points[i]
        if (cleanPts.isEmpty() || hypot(pt.x - cleanPts.last().x, pt.y - cleanPts.last().y) >= 1f) {
            cleanPts.add(pt)
            cleanLives.add(lives[i])
            cleanPalettes.add(palettes[i])
        }
    }

    if (cleanPts.size < 2) {
        val pt = cleanPts.first()
        val life = cleanLives.first() * alphaScale
        val pal = cleanPalettes.first()
        drawIntoCanvas { canvas ->
            val blurPaint = NativePaint().apply {
                isAntiAlias = true
                style = NativePaint.Style.FILL
                color = pal.midBeam.copy(alpha = 0.65f * life).toArgb()
                maskFilter = BlurMaskFilter(14.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawCircle(pt.x, pt.y, maxHalfWidthPx * 1.15f, blurPaint)
            val corePaint = NativePaint().apply {
                isAntiAlias = true
                style = NativePaint.Style.FILL
                color = pal.coreLight.copy(alpha = 0.90f * life).toArgb()
                maskFilter = BlurMaskFilter(4.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawCircle(pt.x, pt.y, maxHalfWidthPx * 0.45f, corePaint)
        }
        return
    }

    val n = cleanPts.size
    val outerLeft = ArrayList<Offset>(n)
    val outerRight = ArrayList<Offset>(n)
    val coreLeft = ArrayList<Offset>(n)
    val coreRight = ArrayList<Offset>(n)

    for (i in 0 until n) {
        val prev = cleanPts[(i - 1).coerceAtLeast(0)]
        val next = cleanPts[(i + 1).coerceAtMost(n - 1)]
        val dx = next.x - prev.x
        val dy = next.y - prev.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len

        val u = i.toFloat() / (n - 1).coerceAtLeast(1)
        val life = cleanLives[i]
        val wave = 0.80f + 0.20f * sin(u * 12f - timeSec * 11f)
        val sway = sin(u * 9f - timeSec * 8.5f) * (maxHalfWidthPx * 0.22f) * (1f - u * 0.35f) * life
        val taper = sin(u * (PI.toFloat() * 0.5f)) * life

        val outerHalfW = maxHalfWidthPx * taper * wave
        val coreHalfW = (maxHalfWidthPx * 0.34f) * taper * (0.9f + 0.1f * wave)

        val cx = cleanPts[i].x + nx * sway
        val cy = cleanPts[i].y + ny * sway
        outerLeft.add(Offset(cx + nx * outerHalfW, cy + ny * outerHalfW))
        outerRight.add(Offset(cx - nx * outerHalfW, cy - ny * outerHalfW))
        coreLeft.add(Offset(cx + nx * coreHalfW, cy + ny * coreHalfW))
        coreRight.add(Offset(cx - nx * coreHalfW, cy - ny * coreHalfW))
    }

    val outerPath = buildSmoothClosedRibbonPath(outerLeft, outerRight)
    val corePath = buildSmoothClosedRibbonPath(coreLeft, coreRight)

    val tailPt = cleanPts.first()
    val headPt = cleanPts.last()
    val tailPal = cleanPalettes.first()
    val headPal = cleanPalettes.last()
    val headLife = (cleanLives.last() * alphaScale).coerceIn(0f, 1f)
    val tailLife = (cleanLives.first() * alphaScale * 0.35f).coerceIn(0f, 1f)

    // Guard against degenerate identical tail/head endpoints for LinearGradient
    val gradEnd = if (hypot(headPt.x - tailPt.x, headPt.y - tailPt.y) < 2f) {
        Offset(tailPt.x + 2f, tailPt.y + 2f)
    } else {
        headPt
    }

    // Animated flowing energy pulse offset along the beam
    val flowPhase = 0.5f + 0.5f * sin(timeSec * 8.5f)
    val midStop = (0.45f + 0.18f * sin(timeSec * 6.2f)).coerceIn(0.25f, 0.75f)

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        val outerShader = LinearGradient(
            tailPt.x,
            tailPt.y,
            gradEnd.x,
            gradEnd.y,
            intArrayOf(
                tailPal.outerGlow.copy(alpha = 0f).toArgb(),
                tailPal.outerGlow.copy(alpha = (0.35f + 0.18f * flowPhase) * tailLife.coerceAtLeast(0.2f)).toArgb(),
                headPal.midBeam.copy(alpha = (0.76f + 0.16f * flowPhase) * headLife).toArgb(),
                headPal.midBeam.copy(alpha = 0.88f * headLife).toArgb()
            ),
            floatArrayOf(0.0f, 0.25f, midStop, 1.0f),
            Shader.TileMode.CLAMP
        )
        val outerPaint = NativePaint().apply {
            isAntiAlias = true
            style = NativePaint.Style.FILL
            shader = outerShader
            maskFilter = BlurMaskFilter((13.dp.toPx() * headLife.coerceAtLeast(0.2f)).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
        native.drawPath(outerPath, outerPaint)

        val coreShader = LinearGradient(
            tailPt.x,
            tailPt.y,
            gradEnd.x,
            gradEnd.y,
            intArrayOf(
                tailPal.midBeam.copy(alpha = 0f).toArgb(),
                headPal.coreLight.copy(alpha = (0.62f + 0.25f * flowPhase) * headLife).toArgb(),
                headPal.coreLight.copy(alpha = 0.96f * headLife).toArgb()
            ),
            floatArrayOf(0.0f, midStop, 1.0f),
            Shader.TileMode.CLAMP
        )
        val corePaint = NativePaint().apply {
            isAntiAlias = true
            style = NativePaint.Style.FILL
            shader = coreShader
            maskFilter = BlurMaskFilter(3.5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
        }
        native.drawPath(corePath, corePaint)

        if (drawHeadOrb && headLife > 0.05f) {
            val orbPaint = NativePaint().apply {
                isAntiAlias = true
                style = NativePaint.Style.FILL
                color = headPal.coreLight.copy(alpha = 0.86f * headLife).toArgb()
                maskFilter = BlurMaskFilter(9.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            native.drawCircle(headPt.x, headPt.y, maxHalfWidthPx * (0.62f + 0.14f * flowPhase), orbPaint)
        }
    }
}

private fun buildSmoothClosedRibbonPath(
    leftEdge: List<Offset>,
    rightEdge: List<Offset>
): NativePath {
    val path = NativePath()
    val n = leftEdge.size
    if (n < 2) return path

    path.moveTo(leftEdge[0].x, leftEdge[0].y)
    for (i in 1 until n - 1) {
        val midX = (leftEdge[i].x + leftEdge[i + 1].x) * 0.5f
        val midY = (leftEdge[i].y + leftEdge[i + 1].y) * 0.5f
        path.quadTo(leftEdge[i].x, leftEdge[i].y, midX, midY)
    }
    path.lineTo(leftEdge[n - 1].x, leftEdge[n - 1].y)
    path.lineTo(rightEdge[n - 1].x, rightEdge[n - 1].y)
    for (i in n - 2 downTo 1) {
        val midX = (rightEdge[i].x + rightEdge[i - 1].x) * 0.5f
        val midY = (rightEdge[i].y + rightEdge[i - 1].y) * 0.5f
        path.quadTo(rightEdge[i].x, rightEdge[i].y, midX, midY)
    }
    path.lineTo(rightEdge[0].x, rightEdge[0].y)
    path.close()
    return path
}

fun DrawScope.drawMagicShape(
    shape: SparkleShape,
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
    rotationDeg: Float
) {
    if (alpha <= 0.01f || radius <= 0.5f) return
    when (shape) {
        SparkleShape.ORB -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = alpha),
                        color.copy(alpha = alpha * 0.65f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.4f
                ),
                radius = radius * 1.4f,
                center = center
            )
        }
        SparkleShape.SIX_POINT -> {
            rotate(degrees = rotationDeg, pivot = center) {
                val points = 6
                val innerRadius = radius * 0.27f
                val path = Path()
                for (i in 0 until points) {
                    val outerAngle = (-PI / 2.0 + i * (2.0 * PI / points)).toFloat()
                    val outerR = if (i == 0 || i == 3) radius * 1.15f else radius * 0.92f
                    val outerX = center.x + cos(outerAngle) * outerR
                    val outerY = center.y + sin(outerAngle) * outerR

                    val nextValleyAngle = (outerAngle + PI / points).toFloat()
                    val nextOuterAngle = (-PI / 2.0 + (i + 1) * (2.0 * PI / points)).toFloat()
                    val nextOuterR = if ((i + 1) % points == 0 || (i + 1) % points == 3) radius * 1.15f else radius * 0.92f
                    val nextOuterX = center.x + cos(nextOuterAngle) * nextOuterR
                    val nextOuterY = center.y + sin(nextOuterAngle) * nextOuterR

                    val valleyX = center.x + cos(nextValleyAngle) * innerRadius
                    val valleyY = center.y + sin(nextValleyAngle) * innerRadius

                    if (i == 0) {
                        path.moveTo(outerX, outerY)
                    }
                    val ctrlInX = center.x + cos(outerAngle + 0.14f) * (innerRadius * 1.05f)
                    val ctrlInY = center.y + sin(outerAngle + 0.14f) * (innerRadius * 1.05f)
                    val ctrlOutX = center.x + cos(nextOuterAngle - 0.14f) * (innerRadius * 1.05f)
                    val ctrlOutY = center.y + sin(nextOuterAngle - 0.14f) * (innerRadius * 1.05f)
                    path.quadraticTo(ctrlInX, ctrlInY, valleyX, valleyY)
                    path.quadraticTo(ctrlOutX, ctrlOutY, nextOuterX, nextOuterY)
                }
                path.close()

                drawCircle(
                    color = color.copy(alpha = alpha * 0.25f),
                    radius = radius * 0.95f,
                    center = center
                )
                drawPath(path = path, color = color.copy(alpha = alpha))
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.88f),
                    radius = radius * 0.16f,
                    center = center
                )
            }
        }
        SparkleShape.HEART -> {
            rotate(degrees = rotationDeg * 0.25f, pivot = center) {
                val r = radius * 0.85f
                val path = Path().apply {
                    moveTo(center.x, center.y + r * 0.8f)
                    cubicTo(
                        center.x - r * 1.25f, center.y + r * 0.05f,
                        center.x - r * 0.75f, center.y - r * 0.95f,
                        center.x, center.y - r * 0.25f
                    )
                    cubicTo(
                        center.x + r * 0.75f, center.y - r * 0.95f,
                        center.x + r * 1.25f, center.y + r * 0.05f,
                        center.x, center.y + r * 0.8f
                    )
                    close()
                }
                drawPath(path = path, color = color.copy(alpha = alpha * 0.9f))
            }
        }
    }
}

private fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction
