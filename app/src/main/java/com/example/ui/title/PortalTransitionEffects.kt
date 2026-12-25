package com.example.ui.title

import android.graphics.BlurMaskFilter
import android.graphics.Paint as NativePaint
import android.graphics.Path as NativePath
import android.graphics.PathMeasure
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CelestiaGoldBright
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.LunaSilverRim
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

enum class PortalTransitionDirection {
    NONE,
    TO_SEASONS,
    TO_TITLE
}

fun portalDurationMs(mode: CelestialMode): Int = when (mode) {
    CelestialMode.SUN -> 1550
    CelestialMode.MOON -> 1750
    CelestialMode.ECLIPSE -> 1850
}

fun portalSwitchThreshold(
    mode: CelestialMode,
    direction: PortalTransitionDirection
): Float = when (direction) {
    PortalTransitionDirection.TO_TITLE -> when (mode) {
        CelestialMode.SUN -> 0.50f
        CelestialMode.MOON -> 0.50f
        CelestialMode.ECLIPSE -> 0.28f
    }
    else -> when (mode) {
        CelestialMode.SUN -> 0.50f
        CelestialMode.MOON -> 0.50f
        CelestialMode.ECLIPSE -> 0.72f
    }
}

/**
 * Renders both forward (TITLE -> SEASONS) and exact-opposite reverse (SEASONS -> TITLE)
 * procedural portal transitions themed for SUN, MOON, and ECLIPSE.
 */
fun DrawScope.drawThemedPortalTransition(
    mode: CelestialMode,
    direction: PortalTransitionDirection,
    metrics: SkyLayoutMetrics,
    backButtonOrigin: Offset,
    progress: Float,
    timeSec: Float
) {
    val p = progress.coerceIn(0f, 1f)
    if (direction == PortalTransitionDirection.NONE || p <= 0.001f || p >= 0.999f) return

    val safeBackOrigin = if (backButtonOrigin != Offset.Zero) {
        backButtonOrigin
    } else {
        Offset(44.dp.toPx(), 64.dp.toPx())
    }

    when (direction) {
        PortalTransitionDirection.TO_SEASONS -> when (mode) {
            CelestialMode.SUN -> drawSunPortalForward(metrics = metrics, progress = p, timeSec = timeSec)
            CelestialMode.MOON -> drawMoonPortalForward(metrics = metrics, progress = p, timeSec = timeSec)
            CelestialMode.ECLIPSE -> drawEclipsePortalForward(metrics = metrics, progress = p, timeSec = timeSec)
        }
        PortalTransitionDirection.TO_TITLE -> when (mode) {
            CelestialMode.SUN -> drawSunPortalReverse(
                backOrigin = safeBackOrigin,
                sunCenter = metrics.celestialCenter,
                celestialRadius = metrics.celestialRadius,
                progress = p,
                timeSec = timeSec
            )
            CelestialMode.MOON -> drawMoonPortalReverse(
                backOrigin = safeBackOrigin,
                moonCenter = metrics.celestialCenter,
                progress = p,
                timeSec = timeSec
            )
            CelestialMode.ECLIPSE -> drawEclipsePortalReverse(
                backOrigin = safeBackOrigin,
                metrics = metrics,
                progress = p,
                timeSec = timeSec
            )
        }
        PortalTransitionDirection.NONE -> Unit
    }
}

private fun DrawScope.drawSunPortalForward(
    metrics: SkyLayoutMetrics,
    progress: Float,
    timeSec: Float
) {
    val origin = metrics.celestialCenter
    val maxCorner = maxDistanceToCorners(origin, size.width, size.height) * 1.38f

    if (progress < 0.44f) {
        val t = (progress / 0.44f).coerceIn(0f, 1f)
        val expand = t * t * (0.35f + 0.65f * t)
        val flareRadius = metrics.celestialRadius * 0.95f + maxCorner * expand
        drawExpandingSolarBloom(origin = origin, flareRadius = flareRadius, intensity = t, timeSec = timeSec)

        val whiteoutAlpha = ((t - 0.58f) / 0.42f).coerceIn(0f, 1f)
        if (whiteoutAlpha > 0.01f) {
            drawRect(color = Color.White.copy(alpha = whiteoutAlpha * whiteoutAlpha))
        }
    } else if (progress <= 0.55f) {
        drawRect(color = Color.White)
    } else {
        val fadeT = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val remain = 1f - easeOutCubic(fadeT)
        if (remain > 0.01f) {
            val glowRadius = maxCorner * (0.28f + 0.92f * remain)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to Color.White.copy(alpha = remain),
                    0.50f to Color(0xFFFFFBE6).copy(alpha = remain * 0.78f),
                    1.00f to Color.Transparent,
                    center = origin,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = origin
            )
            drawRect(color = Color.White.copy(alpha = remain * remain))
        }
    }
}

private fun DrawScope.drawSunPortalReverse(
    backOrigin: Offset,
    sunCenter: Offset,
    celestialRadius: Float,
    progress: Float,
    timeSec: Float
) {
    if (progress < 0.44f) {
        // Light erupts from the Back button and expands across the screen into blinding white
        val t = (progress / 0.44f).coerceIn(0f, 1f)
        val maxCorner = maxDistanceToCorners(backOrigin, size.width, size.height) * 1.42f
        val flareRadius = 24.dp.toPx() + maxCorner * (t * t * (0.35f + 0.65f * t))
        drawExpandingSolarBloom(origin = backOrigin, flareRadius = flareRadius, intensity = t, timeSec = timeSec)

        val whiteoutAlpha = ((t - 0.56f) / 0.44f).coerceIn(0f, 1f)
        if (whiteoutAlpha > 0.01f) {
            drawRect(color = Color.White.copy(alpha = whiteoutAlpha * whiteoutAlpha))
        }
    } else if (progress <= 0.55f) {
        drawRect(color = Color.White)
    } else {
        // Exact opposite: whiteout contracts and recedes radially back into the Sun
        val fadeT = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val remain = 1f - easeOutCubic(fadeT)
        val maxSunCorner = maxDistanceToCorners(sunCenter, size.width, size.height) * 1.38f
        val glowRadius = celestialRadius * 0.90f + maxSunCorner * remain
        if (remain > 0.01f) {
            drawExpandingSolarBloom(origin = sunCenter, flareRadius = glowRadius, intensity = remain, timeSec = timeSec)
            drawRect(color = Color.White.copy(alpha = remain * remain * 0.92f))
        }
    }
}

private fun DrawScope.drawExpandingSolarBloom(
    origin: Offset,
    flareRadius: Float,
    intensity: Float,
    timeSec: Float
) {
    rotate(degrees = timeSec * 14f, pivot = origin) {
        val rayCount = 12
        val step = 360f / rayCount
        for (i in 0 until rayCount) {
            val angleRad = ((i * step) * PI / 180.0).toFloat()
            val halfSweep = if (i % 2 == 0) 0.13f else 0.085f
            val rLen = flareRadius * (if (i % 2 == 0) 1.15f else 0.92f)
            val rayPath = Path().apply {
                moveTo(origin.x, origin.y)
                lineTo(origin.x + cos(angleRad - halfSweep) * rLen, origin.y + sin(angleRad - halfSweep) * rLen)
                lineTo(origin.x + cos(angleRad + halfSweep) * rLen, origin.y + sin(angleRad + halfSweep) * rLen)
                close()
            }
            drawPath(
                path = rayPath,
                brush = Brush.radialGradient(
                    0.0f to Color.White.copy(alpha = (0.85f * intensity).coerceIn(0f, 1f)),
                    0.55f to CelestiaGoldBright.copy(alpha = (0.55f * intensity).coerceIn(0f, 1f)),
                    1.0f to Color.Transparent,
                    center = origin,
                    radius = rLen
                )
            )
        }
    }

    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color.White,
            0.42f to Color.White.copy(alpha = (0.82f + 0.18f * intensity).coerceIn(0f, 1f)),
            0.72f to Color(0xFFFFF8C9).copy(alpha = (0.72f * intensity + 0.18f).coerceIn(0f, 1f)),
            1.00f to Color.Transparent,
            center = origin,
            radius = flareRadius
        ),
        radius = flareRadius,
        center = origin
    )
}

private fun DrawScope.drawMoonPortalForward(
    metrics: SkyLayoutMetrics,
    progress: Float,
    timeSec: Float
) {
    val origin = metrics.celestialCenter
    val maxDist = maxDistanceToCorners(origin, size.width, size.height) * 1.28f

    val darknessFraction: Float
    val spinAngle: Float
    val curlSign: Float
    when {
        progress < 0.44f -> {
            val inT = easeInOutCubic((progress / 0.44f).coerceIn(0f, 1f))
            darknessFraction = inT
            spinAngle = inT * 3.85f
            curlSign = 1f
        }
        progress <= 0.56f -> {
            darknessFraction = 1f
            spinAngle = 3.85f
            curlSign = 1f
        }
        else -> {
            val outT = easeInOutCubic(((progress - 0.56f) / 0.44f).coerceIn(0f, 1f))
            darknessFraction = 1f - outT
            spinAngle = 3.85f - outT * 3.85f
            curlSign = -1f
        }
    }

    drawInvertedThreePointTornadoMask(
        origin = origin,
        maxDist = maxDist,
        darknessFraction = darknessFraction,
        spinAngle = spinAngle,
        curlSign = curlSign,
        timeSec = timeSec
    )
}

private fun DrawScope.drawMoonPortalReverse(
    backOrigin: Offset,
    moonCenter: Offset,
    progress: Float,
    timeSec: Float
) {
    val nightVoidColor = Color(0xFF03010A)
    when {
        // Phase A (0.00..0.44): 3-pointed dark tornado expands outward from the Back button
        progress < 0.44f -> {
            val outT = easeInOutCubic((progress / 0.44f).coerceIn(0f, 1f))
            val maxBackDist = maxDistanceToCorners(backOrigin, size.width, size.height) * 1.56f
            val arcProfile = sin(outT * PI.toFloat()).coerceIn(0f, 1f)
            val vortexDepth = arcProfile.pow(1.15f)
            drawSolidThreePointTornadoBlob(
                origin = backOrigin,
                baseRadius = maxBackDist * outT,
                vortexDepth = vortexDepth,
                spinAngle = outT * 3.85f,
                curlSign = 1f,
                glowIntensity = arcProfile,
                timeSec = timeSec
            )
        }
        // Dark hold
        progress <= 0.56f -> {
            drawRect(color = nightVoidColor)
        }
        // Phase B (0.56..1.00): 3-pointed dark tornado shrinks inward and drains back into the Moon
        else -> {
            val drainT = easeInOutCubic(((progress - 0.56f) / 0.44f).coerceIn(0f, 1f))
            val remain = 1f - drainT
            val maxMoonDist = maxDistanceToCorners(moonCenter, size.width, size.height) * 1.56f
            val arcProfile = sin(remain * PI.toFloat()).coerceIn(0f, 1f)
            val vortexDepth = arcProfile.pow(1.15f)
            drawSolidThreePointTornadoBlob(
                origin = moonCenter,
                baseRadius = maxMoonDist * remain,
                vortexDepth = vortexDepth,
                spinAngle = 3.85f - drainT * 3.85f,
                curlSign = -1f,
                glowIntensity = arcProfile,
                timeSec = timeSec
            )
        }
    }
}

/**
 * Single unified 144-step 3-pointed polar spiral cavity (no separate triangle polygons) so
 * both closing and reopening scale seamlessly without flicker.
 */
private fun DrawScope.drawInvertedThreePointTornadoMask(
    origin: Offset,
    maxDist: Float,
    darknessFraction: Float,
    spinAngle: Float,
    curlSign: Float,
    timeSec: Float
) {
    val nightVoidColor = Color(0xFF03010A)
    if (darknessFraction >= 0.992f) {
        drawRect(color = nightVoidColor)
        return
    }

    val baseRadius = maxDist * (1f - darknessFraction)
    val vortexDepth = (1f - (1f - darknessFraction) * (1f - darknessFraction)).coerceIn(0f, 1f)
    val pad = 160.dp.toPx()

    val outerHole = buildThreePointTornadoPolygon(
        origin = origin,
        baseRadius = (baseRadius * 0.86f).coerceAtLeast(0f),
        vortexDepth = vortexDepth,
        spinAngle = spinAngle + 0.14f * curlSign,
        curlSign = curlSign
    )
    val outerMask = NativePath().apply {
        fillType = NativePath.FillType.EVEN_ODD
        addRect(-pad, -pad, size.width + pad, size.height + pad, NativePath.Direction.CW)
        addPath(outerHole)
    }

    val midHole = buildThreePointTornadoPolygon(
        origin = origin,
        baseRadius = baseRadius,
        vortexDepth = vortexDepth,
        spinAngle = spinAngle,
        curlSign = curlSign
    )
    val midMask = NativePath().apply {
        fillType = NativePath.FillType.EVEN_ODD
        addRect(-pad, -pad, size.width + pad, size.height + pad, NativePath.Direction.CW)
        addPath(midHole)
    }

    val coreHole = buildThreePointTornadoPolygon(
        origin = origin,
        baseRadius = (baseRadius * 1.14f).coerceAtLeast(0f),
        vortexDepth = vortexDepth,
        spinAngle = spinAngle - 0.12f * curlSign,
        curlSign = curlSign
    )
    val coreMask = NativePath().apply {
        fillType = NativePath.FillType.EVEN_ODD
        addRect(-pad, -pad, size.width + pad, size.height + pad, NativePath.Direction.CW)
        addPath(coreHole)
    }

    val swirlAlpha = sin(darknessFraction * PI.toFloat()).coerceIn(0f, 1f)

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas

        nc.drawPath(
            outerMask,
            NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                style = NativePaint.Style.FILL
                color = Color(0xFF0A051E).copy(alpha = 0.62f).toArgb()
                maskFilter = BlurMaskFilter(38.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
        )
        nc.drawPath(
            midMask,
            NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                style = NativePaint.Style.FILL
                color = Color(0xFF060214).copy(alpha = 0.86f).toArgb()
                maskFilter = BlurMaskFilter(22.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
        )
        nc.drawPath(
            coreMask,
            NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                style = NativePaint.Style.FILL
                color = nightVoidColor.toArgb()
                maskFilter = BlurMaskFilter(10.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
        )

        // Seamless glowing silver-blue wind streak directly following the exact 3-pointed tornado edge
        if (swirlAlpha > 0.02f && baseRadius > 4f) {
            val shimmer = 0.86f + 0.14f * sin(timeSec * 8f)
            nc.drawPath(
                midHole,
                NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                    style = NativePaint.Style.STROKE
                    strokeWidth = 10.dp.toPx()
                    strokeJoin = NativePaint.Join.ROUND
                    color = LunaSilverRim.copy(alpha = swirlAlpha * 0.36f * shimmer).toArgb()
                    maskFilter = BlurMaskFilter(14.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
            )
            nc.drawPath(
                outerHole,
                NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                    style = NativePaint.Style.STROKE
                    strokeWidth = 3.dp.toPx()
                    strokeJoin = NativePaint.Join.ROUND
                    color = Color(0xFF3E68E6).copy(alpha = swirlAlpha * 0.56f * shimmer).toArgb()
                    maskFilter = BlurMaskFilter(5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
            )
        }
    }
}

/**
 * Solid expanding / draining 3-pointed dark vortex blob used for the reverse Moon transition:
 * expands outward from Back button, then shrinks cleanly back into the Moon.
 */
private fun DrawScope.drawSolidThreePointTornadoBlob(
    origin: Offset,
    baseRadius: Float,
    vortexDepth: Float,
    spinAngle: Float,
    curlSign: Float,
    glowIntensity: Float,
    timeSec: Float
) {
    if (baseRadius <= 1f) return
    val nightVoidColor = Color(0xFF03010A)

    val outerBlob = buildThreePointTornadoPolygon(
        origin = origin,
        baseRadius = baseRadius * 1.12f,
        vortexDepth = vortexDepth,
        spinAngle = spinAngle - 0.12f * curlSign,
        curlSign = curlSign
    )
    val midBlob = buildThreePointTornadoPolygon(
        origin = origin,
        baseRadius = baseRadius,
        vortexDepth = vortexDepth,
        spinAngle = spinAngle,
        curlSign = curlSign
    )
    val coreBlob = buildThreePointTornadoPolygon(
        origin = origin,
        baseRadius = baseRadius * 0.88f,
        vortexDepth = vortexDepth,
        spinAngle = spinAngle + 0.14f * curlSign,
        curlSign = curlSign
    )

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.drawPath(
            outerBlob,
            NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                style = NativePaint.Style.FILL
                color = Color(0xFF0A051E).copy(alpha = 0.62f).toArgb()
                maskFilter = BlurMaskFilter(34.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
        )
        nc.drawPath(
            midBlob,
            NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                style = NativePaint.Style.FILL
                color = Color(0xFF060214).copy(alpha = 0.86f).toArgb()
                maskFilter = BlurMaskFilter(20.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
        )
        nc.drawPath(
            coreBlob,
            NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                style = NativePaint.Style.FILL
                color = nightVoidColor.toArgb()
                maskFilter = BlurMaskFilter(8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
        )

        if (glowIntensity > 0.02f) {
            val shimmer = 0.86f + 0.14f * sin(timeSec * 8f)
            nc.drawPath(
                midBlob,
                NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                    style = NativePaint.Style.STROKE
                    strokeWidth = 9.dp.toPx()
                    strokeJoin = NativePaint.Join.ROUND
                    color = LunaSilverRim.copy(alpha = glowIntensity * 0.36f * shimmer).toArgb()
                    maskFilter = BlurMaskFilter(14.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
            )
            nc.drawPath(
                outerBlob,
                NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                    style = NativePaint.Style.STROKE
                    strokeWidth = 3.dp.toPx()
                    strokeJoin = NativePaint.Join.ROUND
                    color = Color(0xFF3E68E6).copy(alpha = glowIntensity * 0.56f * shimmer).toArgb()
                    maskFilter = BlurMaskFilter(5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
            )
        }
    }
}

private fun buildThreePointTornadoPolygon(
    origin: Offset,
    baseRadius: Float,
    vortexDepth: Float,
    spinAngle: Float,
    curlSign: Float
): NativePath {
    val path = NativePath()
    if (baseRadius <= 1f) {
        path.addCircle(origin.x, origin.y, 1f, NativePath.Direction.CW)
        return path
    }
    val steps = 144
    val twoPi = (2.0 * PI).toFloat()
    val radialAmplitude = 0.44f * vortexDepth
    for (i in 0 until steps) {
        val theta = (i.toFloat() / steps.toFloat()) * twoPi
        val phase = 3f * (theta - spinAngle)
        val skewedWave = sin(phase + 0.60f * curlSign * sin(phase))
        val r = (baseRadius * (0.90f + radialAmplitude * skewedWave)).coerceAtLeast(0f)
        val px = origin.x + cos(theta) * r
        val py = origin.y + sin(theta) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}

private fun DrawScope.drawEclipsePortalForward(
    metrics: SkyLayoutMetrics,
    progress: Float,
    timeSec: Float
) {
    val end = metrics.celestialCenter
    val start = Offset(-size.width * 0.14f, size.height * 0.04f)
    val ctrl = Offset(size.width * 0.22f, end.y - size.height * 0.14f)

    val shootT = easeOutCubic((progress / 0.24f).coerceIn(0f, 1f))
    val beamFade = 1f - ((progress - 0.24f) / 0.24f).coerceIn(0f, 1f)

    if (beamFade > 0.01f && shootT > 0.01f) {
        drawVioletArcSegment(
            start = start,
            ctrl = ctrl,
            end = end,
            headFraction = shootT,
            alpha = beamFade,
            timeSec = timeSec
        )
    }

    if (progress in 0.20f..0.56f) {
        val burstT = ((progress - 0.20f) / 0.36f).coerceIn(0f, 1f)
        val burstAlpha = sin(burstT * PI.toFloat()).coerceIn(0f, 1f)
        val burstRadius = metrics.celestialRadius * (0.45f + 2.25f * easeOutCubic(burstT))
        drawVioletImpactBurst(center = end, radius = burstRadius, alpha = burstAlpha)
    }
}

private fun DrawScope.drawEclipsePortalReverse(
    backOrigin: Offset,
    metrics: SkyLayoutMetrics,
    progress: Float,
    timeSec: Float
) {
    // Phase 1 (0.00..0.38): Violet magic burst erupts directly from the Back button toward the sky
    if (progress < 0.42f) {
        val t = (progress / 0.42f).coerceIn(0f, 1f)
        val burstAlpha = sin(t * PI.toFloat()).coerceIn(0f, 1f)
        val burstRadius = 26.dp.toPx() + size.minDimension * 0.72f * easeOutCubic(t)
        drawVioletImpactBurst(center = backOrigin, radius = burstRadius, alpha = burstAlpha)

        // Sweeping violet magic beam shooting from Back button to center sky
        val skyCenterTarget = Offset(metrics.celestialCenter.x, size.height * 0.50f)
        val ctrl = Offset(size.width * 0.25f, backOrigin.y + size.height * 0.14f)
        val shootT = easeOutCubic((progress / 0.28f).coerceIn(0f, 1f))
        val fade = 1f - ((progress - 0.24f) / 0.18f).coerceIn(0f, 1f)
        if (fade > 0.01f && shootT > 0.01f) {
            drawVioletArcSegment(
                start = backOrigin,
                ctrl = ctrl,
                end = skyCenterTarget,
                headFraction = shootT,
                alpha = fade,
                timeSec = timeSec
            )
        }
    }

    // Phase 2 (0.64..1.00): Residual violet beam streaks back out from Eclipse off-screen as it settles
    if (progress >= 0.64f) {
        val tailT = ((progress - 0.64f) / 0.36f).coerceIn(0f, 1f)
        val fade = sin(tailT * PI.toFloat()).coerceIn(0f, 1f)
        val start = metrics.celestialCenter
        val end = Offset(-size.width * 0.14f, size.height * 0.04f)
        val ctrl = Offset(size.width * 0.22f, start.y - size.height * 0.14f)
        if (fade > 0.01f) {
            drawVioletArcSegment(
                start = start,
                ctrl = ctrl,
                end = end,
                headFraction = easeOutCubic(tailT),
                alpha = fade * 0.9f,
                timeSec = timeSec
            )
        }
    }
}

fun DrawScope.drawVioletArcSegment(
    start: Offset,
    ctrl: Offset,
    end: Offset,
    headFraction: Float,
    alpha: Float,
    timeSec: Float
) {
    val fullPath = NativePath().apply {
        moveTo(start.x, start.y)
        quadTo(ctrl.x, ctrl.y, end.x, end.y)
    }
    val measure = PathMeasure(fullPath, false)
    val totalLen = measure.length
    val headDist = totalLen * headFraction.coerceIn(0f, 1f)
    val tailDist = (headDist - totalLen * 0.56f).coerceAtLeast(0f)
    val segmentPath = NativePath()
    measure.getSegment(tailDist, headDist, segmentPath, true)

    val headPos = FloatArray(2)
    measure.getPosTan(headDist, headPos, null)
    val pulse = 0.90f + 0.10f * sin(timeSec * 16f)

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        val outerPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeCap = NativePaint.Cap.ROUND
            strokeJoin = NativePaint.Join.ROUND
            strokeWidth = 28.dp.toPx() * pulse
            color = Color(0xFF4B00A8).copy(alpha = 0.72f * alpha).toArgb()
            maskFilter = BlurMaskFilter(22.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
        }
        val midPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeCap = NativePaint.Cap.ROUND
            strokeJoin = NativePaint.Join.ROUND
            strokeWidth = 14.dp.toPx() * pulse
            color = Color(0xFF8814FF).copy(alpha = 0.92f * alpha).toArgb()
            maskFilter = BlurMaskFilter(9.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
        }
        val corePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeCap = NativePaint.Cap.ROUND
            strokeJoin = NativePaint.Join.ROUND
            strokeWidth = 4.8.dp.toPx()
            color = Color(0xFFF3E2FF).copy(alpha = 0.98f * alpha).toArgb()
        }
        nc.drawPath(segmentPath, outerPaint)
        nc.drawPath(segmentPath, midPaint)
        nc.drawPath(segmentPath, corePaint)
    }

    drawMagicShape(
        shape = SparkleShape.SIX_POINT,
        center = Offset(headPos[0], headPos[1]),
        radius = 22.dp.toPx() * alpha,
        color = Color(0xFFE4BEFF),
        alpha = 0.95f * alpha,
        rotationDeg = timeSec * 120f
    )
}

fun DrawScope.drawVioletImpactBurst(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    if (alpha <= 0.01f || radius <= 1f) return
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFF4E4FF).copy(alpha = 0.88f * alpha),
            0.42f to Color(0xFF8814FF).copy(alpha = 0.62f * alpha),
            0.78f to Color(0xFF4B00A8).copy(alpha = 0.28f * alpha),
            1.00f to Color.Transparent,
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun maxDistanceToCorners(origin: Offset, width: Float, height: Float): Float {
    val d0 = hypot(origin.x, origin.y)
    val d1 = hypot(width - origin.x, origin.y)
    val d2 = hypot(origin.x, height - origin.y)
    val d3 = hypot(width - origin.x, height - origin.y)
    return max(max(d0, d1), max(d2, d3))
}

private fun easeOutCubic(t: Float): Float {
    val inv = 1f - t
    return 1f - inv * inv * inv
}

private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f
