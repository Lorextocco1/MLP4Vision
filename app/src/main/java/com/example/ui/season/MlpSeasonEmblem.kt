package com.example.ui.season

import android.graphics.BlurMaskFilter
import android.graphics.Paint as NativePaint
import android.graphics.Path as NativePath
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.theme.CelestiaGold
import com.example.ui.theme.CelestiaGoldBright
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.CelestialThemeSpec
import com.example.ui.theme.CloudWhite
import com.example.ui.theme.LunaSilverRim
import com.example.ui.theme.LunaStarlight
import com.example.ui.theme.RoyalLavender
import com.example.ui.title.SparkleShape
import com.example.ui.title.drawMagicShape
import com.example.ui.title.drawVioletArcSegment
import com.example.ui.title.drawVioletImpactBurst
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

// Exact palette sampled from res/drawable/mlp_fim_logo.png
private val LogoStickerWhite = Color(0xFFFFFFFF)
private val LogoShadowBlush = Color(0xFFF6C6DC)
private val LogoDeepPlum = Color(0xFF831D82)
private val LogoMagenta = Color(0xFFD51E7E)
private val LogoHotPink = Color(0xFFF23E94)
private val LogoRoseSoft = Color(0xFFF5B2D0)

private data class PositionedGlyph(
    val char: Char,
    val path: NativePath,
    val bounds: RectF,
    val centerX: Float,
    val centerY: Float
)

private class EmblemVectorCache(
    val width: Float,
    val height: Float,
    val seasonWord: String,
    val seasonNumber: String,
    val glyphs: List<PositionedGlyph>,
    val rainbowBands: List<NativePath>,
    val rainbowPaints: List<NativePaint>,
    val rainbowOuterEnvelope: NativePath,
    val plumHeartPath: NativePath,
    val gleamHeartPath: NativePath,
    val numberInsideHeartPath: NativePath,
    val blushOffsetX: Float,
    val blushOffsetY: Float,
    val extrusionDx: Float,
    val extrusionDy: Float,
    val shadowFillPaint: NativePaint,
    val shadowStrokePaint: NativePaint,
    val whiteFillPaint: NativePaint,
    val whiteStrokePaint: NativePaint,
    val plumFillPaint: NativePaint,
    val plumStrokePaint: NativePaint,
    val pinkFillPaint: NativePaint,
    val pinkPuffPaint: NativePaint,
    val heartFillPaint: NativePaint,
    val heartBorderPaint: NativePaint,
    val gleamPaint: NativePaint,
    val numberFillPaint: NativePaint,
    val numberStrokePaint: NativePaint
)

@Composable
fun MlpSeasonEmblem(
    seasonWord: String,
    seasonNumber: String,
    contentDescriptionText: String,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    emblemCenterRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val boldFredoka = remember(context) {
        val base = ResourcesCompat.getFont(context, R.font.fredoka) ?: Typeface.DEFAULT_BOLD
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, 700, false)
        } else {
            Typeface.create(base, Typeface.BOLD)
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "season_emblem_press_scale"
    )

    var vectorCache by remember(seasonWord, seasonNumber, boldFredoka) {
        mutableStateOf<EmblemVectorCache?>(null)
    }

    val clickableModifier = if (onClick != null) {
        Modifier
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    } else {
        Modifier.semantics {
            contentDescription = contentDescriptionText
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.52f)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(clickableModifier)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) return@Canvas

            val cached = vectorCache?.takeIf {
                it.width == w && it.height == h &&
                    it.seasonWord == seasonWord && it.seasonNumber == seasonNumber
            } ?: buildEmblemVectorCache(
                w = w,
                h = h,
                seasonWord = seasonWord,
                seasonNumber = seasonNumber,
                typeface = boldFredoka
            ).also { vectorCache = it }

            // 1. Theme-adaptive ambient & procedural Eclipse backlight aura strictly inside Canvas bounds
            drawEmblemThemeAura(
                themeSpec = themeSpec,
                lightSourceRoot = lightSourceRoot,
                emblemCenterRoot = emblemCenterRoot,
                timeSec = timeSec,
                glowPulse = glowPulse
            )

            // 2. Render cached composite MLP G4 sticker layers
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas

                // PASS 1: Soft pastel blush-pink shifted sticker shadow (#F6C6DC)
                nc.save()
                nc.translate(cached.blushOffsetX, cached.blushOffsetY)
                drawCompositeSilhouette(
                    nc = nc,
                    rainbowEnvelope = cached.rainbowOuterEnvelope,
                    plumHeart = cached.plumHeartPath,
                    glyphs = cached.glyphs,
                    fillPaint = cached.shadowFillPaint,
                    strokePaint = cached.shadowStrokePaint,
                    extrusionDx = cached.extrusionDx,
                    extrusionDy = cached.extrusionDy
                )
                nc.restore()

                // PASS 2: Thick unified pure white die-cut sticker contour (#FFFFFF)
                drawCompositeSilhouette(
                    nc = nc,
                    rainbowEnvelope = cached.rainbowOuterEnvelope,
                    plumHeart = cached.plumHeartPath,
                    glyphs = cached.glyphs,
                    fillPaint = cached.whiteFillPaint,
                    strokePaint = cached.whiteStrokePaint,
                    extrusionDx = cached.extrusionDx,
                    extrusionDy = cached.extrusionDy
                )

                // PASS 3A: 4-Band Monochrome Plum-to-Rose Rainbow Arch overlapping & fading smoothly into S and E
                cached.rainbowBands.forEachIndexed { index, bandPath ->
                    nc.drawPath(bandPath, cached.rainbowPaints[index])
                }

                // PASS 3B: Deep Plum 3D Extrusion + Outline (#831D82) for STAGIONE lettering
                nc.save()
                nc.translate(cached.extrusionDx, cached.extrusionDy)
                cached.glyphs.forEach { glyph ->
                    nc.drawPath(glyph.path, cached.plumFillPaint)
                    nc.drawPath(glyph.path, cached.plumStrokePaint)
                }
                nc.restore()

                cached.glyphs.forEach { glyph ->
                    nc.drawPath(glyph.path, cached.plumStrokePaint)
                }

                // PASS 4A: Vibrant Hot Pink Front Fill (#F23E94) + Chunky Bubbly Round Puff
                cached.glyphs.forEach { glyph ->
                    nc.drawPath(glyph.path, cached.pinkPuffPaint)
                    nc.drawPath(glyph.path, cached.pinkFillPaint)

                    if (glyph.char.uppercaseChar() == 'O') {
                        drawHeartCounterCutout(
                            nc = nc,
                            glyph = glyph,
                            extrusionDx = cached.extrusionDx,
                            extrusionDy = cached.extrusionDy
                        )
                    }
                }

                // PASS 4B: Deep Plum Heart below STAGIONE (#831D82) with embedded crisp white season number
                nc.drawPath(cached.plumHeartPath, cached.heartBorderPaint)
                nc.drawPath(cached.plumHeartPath, cached.heartFillPaint)
                nc.drawPath(cached.gleamHeartPath, cached.gleamPaint)
                nc.drawPath(cached.numberInsideHeartPath, cached.numberStrokePaint)
                nc.drawPath(cached.numberInsideHeartPath, cached.numberFillPaint)
            }

            // 3. Theme-adapted flanking 6-point magic sparkles around the emblem
            val sparkleColor = when (themeSpec.mode) {
                CelestialMode.ECLIPSE -> CelestiaGoldBright
                CelestialMode.SUN -> CloudWhite
                CelestialMode.MOON -> LunaStarlight
            }
            val pulseScale = 0.85f + 0.15f * glowPulse
            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = Offset(w * 0.10f, h * 0.25f),
                radius = 5.5.dp.toPx() * pulseScale,
                color = LogoStickerWhite,
                alpha = 0.90f,
                rotationDeg = 0f
            )
            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = Offset(w * 0.90f, h * 0.24f),
                radius = 7.5.dp.toPx() * pulseScale,
                color = sparkleColor,
                alpha = 0.88f,
                rotationDeg = 12f
            )
            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = Offset(w * 0.22f, h * 0.78f),
                radius = 6.dp.toPx() * pulseScale,
                color = themeSpec.accentColor,
                alpha = 0.84f,
                rotationDeg = -10f
            )
        }
    }
}

@Composable
fun SeasonEmblemOpeningOverlay(
    seasonWord: String,
    seasonNumber: String,
    emblemBoundsInRoot: Rect,
    progress: Float,
    themeSpec: CelestialThemeSpec,
    glowPulse: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val boldFredoka = remember(context) {
        val base = ResourcesCompat.getFont(context, R.font.fredoka) ?: Typeface.DEFAULT_BOLD
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, 700, false)
        } else {
            Typeface.create(base, Typeface.BOLD)
        }
    }
    var vectorCache by remember(seasonWord, seasonNumber, boldFredoka) {
        mutableStateOf<EmblemVectorCache?>(null)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val screenW = size.width
        val screenH = size.height
        if (screenW <= 2f || screenH <= 2f) return@Canvas

        val p = progress.coerceIn(0f, 1f)
        val hasBounds = emblemBoundsInRoot.width > 4f && emblemBoundsInRoot.height > 4f
        val emblemW = if (hasBounds) emblemBoundsInRoot.width else (screenW * 0.86f).coerceAtMost(360.dp.toPx())
        val emblemH = if (hasBounds) emblemBoundsInRoot.height else emblemW / 1.52f
        val emblemLeft = if (hasBounds) emblemBoundsInRoot.left else (screenW - emblemW) * 0.5f
        val emblemTop = if (hasBounds) emblemBoundsInRoot.top else (screenH - emblemH) * 0.5f

        val cached = vectorCache?.takeIf {
            it.width == emblemW && it.height == emblemH &&
                it.seasonWord == seasonWord && it.seasonNumber == seasonNumber
        } ?: buildEmblemVectorCache(
            w = emblemW,
            h = emblemH,
            seasonWord = seasonWord,
            seasonNumber = seasonNumber,
            typeface = boldFredoka
        ).also { vectorCache = it }

        fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        val numDissolveT = smoothstep(0.00f, 0.28f, p)
        val numberAlpha = (1f - numDissolveT).coerceIn(0f, 1f)
        val numberScale = 1f + 0.24f * numDissolveT

        val restSplitT = smoothstep(0.04f, 0.36f, p)
        val restAlpha = (1f - smoothstep(0.06f, 0.32f, p)).coerceIn(0f, 1f)
        val restLiftY = -28.dp.toPx() * restSplitT
        val restScale = 1f + 0.06f * restSplitT

        val heartLocalCx = emblemW * 0.50f
        val heartLocalCy = emblemH * 0.735f
        val heartBaseSize = emblemW * 0.215f

        val moveT = smoothstep(0.14f, 0.52f, p)
        val startHeartRootX = emblemLeft + heartLocalCx
        val startHeartRootY = emblemTop + heartLocalCy
        val targetHeartRootX = screenW * 0.50f
        val targetHeartRootY = screenH * 0.50f
        val curHeartRootX = startHeartRootX + (targetHeartRootX - startHeartRootX) * moveT
        val curHeartRootY = startHeartRootY + (targetHeartRootY - startHeartRootY) * moveT

        val zoomT = smoothstep(0.14f, 0.72f, p)
        val zoomEase = zoomT * zoomT * (0.35f + 0.65f * zoomT)
        val targetFullScale = (hypot(screenW, screenH) / (heartBaseSize * 0.20f)).coerceAtLeast(18f)
        val heartScale = targetFullScale.toDouble().pow(zoomEase.toDouble()).toFloat()
        val tiltStraightenDeg = 9f * smoothstep(0.16f, 0.48f, p)

        // Ensure fullscreen LogoDeepPlum (#831D82) color covers corners seamlessly before dissolving
        val washIn = smoothstep(0.58f, 0.72f, p)
        val washOut = 1f - smoothstep(0.76f, 1.00f, p)

        // A. Render the separating STAGIONE lettering + rainbow + sparkles fading out
        if (restAlpha > 0.01f && p < 0.74f) {
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.saveLayerAlpha(
                    null,
                    (restAlpha * 255f).toInt().coerceIn(0, 255)
                )
                nc.translate(emblemLeft, emblemTop + restLiftY)
                nc.scale(restScale, restScale, emblemW * 0.50f, emblemH * 0.46f)

                // Blush shadow for top text & rainbow only
                nc.save()
                nc.translate(cached.blushOffsetX, cached.blushOffsetY)
                drawTopLogoSilhouette(
                    nc = nc,
                    rainbowEnvelope = cached.rainbowOuterEnvelope,
                    glyphs = cached.glyphs,
                    fillPaint = cached.shadowFillPaint,
                    strokePaint = cached.shadowStrokePaint,
                    extrusionDx = cached.extrusionDx,
                    extrusionDy = cached.extrusionDy
                )
                nc.restore()

                // White sticker contour for top text & rainbow only
                drawTopLogoSilhouette(
                    nc = nc,
                    rainbowEnvelope = cached.rainbowOuterEnvelope,
                    glyphs = cached.glyphs,
                    fillPaint = cached.whiteFillPaint,
                    strokePaint = cached.whiteStrokePaint,
                    extrusionDx = cached.extrusionDx,
                    extrusionDy = cached.extrusionDy
                )

                cached.rainbowBands.forEachIndexed { index, bandPath ->
                    nc.drawPath(bandPath, cached.rainbowPaints[index])
                }

                nc.save()
                nc.translate(cached.extrusionDx, cached.extrusionDy)
                cached.glyphs.forEach { glyph ->
                    nc.drawPath(glyph.path, cached.plumFillPaint)
                    nc.drawPath(glyph.path, cached.plumStrokePaint)
                }
                nc.restore()

                cached.glyphs.forEach { glyph ->
                    nc.drawPath(glyph.path, cached.plumStrokePaint)
                    nc.drawPath(glyph.path, cached.pinkPuffPaint)
                    nc.drawPath(glyph.path, cached.pinkFillPaint)
                    if (glyph.char.uppercaseChar() == 'O') {
                        drawHeartCounterCutout(
                            nc = nc,
                            glyph = glyph,
                            extrusionDx = cached.extrusionDx,
                            extrusionDy = cached.extrusionDy
                        )
                    }
                }
                nc.restore()
            }

            // Accompanying sparkles fading out with the top logo
            val sparkleColor = when (themeSpec.mode) {
                CelestialMode.ECLIPSE -> CelestiaGoldBright
                CelestialMode.SUN -> CloudWhite
                CelestialMode.MOON -> LunaStarlight
            }
            val pulseScale = 0.85f + 0.15f * glowPulse
            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = Offset(emblemLeft + emblemW * 0.10f, emblemTop + emblemH * 0.25f + restLiftY),
                radius = 5.5.dp.toPx() * pulseScale,
                color = LogoStickerWhite,
                alpha = 0.90f * restAlpha,
                rotationDeg = 0f
            )
            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = Offset(emblemLeft + emblemW * 0.90f, emblemTop + emblemH * 0.24f + restLiftY),
                radius = 7.5.dp.toPx() * pulseScale,
                color = sparkleColor,
                alpha = 0.88f * restAlpha,
                rotationDeg = 12f
            )
            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = Offset(emblemLeft + emblemW * 0.22f, emblemTop + emblemH * 0.78f + restLiftY),
                radius = 6.dp.toPx() * pulseScale,
                color = themeSpec.accentColor,
                alpha = 0.84f * restAlpha,
                rotationDeg = -10f
            )
        }

        // B. Render the independent Heart zooming to fill the entire screen + dissolving number
        if (p < 0.76f) {
            val stickerRimAlpha = (1f - smoothstep(0.45f, 0.68f, p)).coerceIn(0f, 1f)
            val blushAlpha = (1f - smoothstep(0.12f, 0.32f, p)).coerceIn(0f, 1f)

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.save()
                nc.translate(curHeartRootX - heartLocalCx, curHeartRootY - heartLocalCy)
                nc.translate(heartLocalCx, heartLocalCy)
                nc.rotate(tiltStraightenDeg)
                nc.scale(heartScale, heartScale)
                nc.translate(-heartLocalCx, -heartLocalCy)

                if (blushAlpha > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (blushAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.translate(cached.blushOffsetX, cached.blushOffsetY)
                    nc.drawPath(cached.plumHeartPath, cached.shadowStrokePaint)
                    nc.drawPath(cached.plumHeartPath, cached.shadowFillPaint)
                    nc.restore()
                }

                if (stickerRimAlpha > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (stickerRimAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.drawPath(cached.plumHeartPath, cached.whiteStrokePaint)
                    nc.drawPath(cached.plumHeartPath, cached.whiteFillPaint)
                    nc.restore()
                }

                nc.drawPath(cached.plumHeartPath, cached.heartBorderPaint)
                nc.drawPath(cached.plumHeartPath, cached.heartFillPaint)

                if (stickerRimAlpha > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (stickerRimAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.drawPath(cached.gleamHeartPath, cached.gleamPaint)
                    nc.restore()
                }

                // Number inside the heart dissolving away smoothly
                if (numberAlpha > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (numberAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.scale(numberScale, numberScale, heartLocalCx, heartLocalCy)
                    nc.drawPath(cached.numberInsideHeartPath, cached.numberStrokePaint)
                    nc.drawPath(cached.numberInsideHeartPath, cached.numberFillPaint)
                    nc.restore()
                }

                nc.restore()
            }
        }

        // C. Full-screen matching heart color wash & brief dissolve into episodes screen
        val finalWashAlpha = if (p < 0.75f) washIn else washOut
        if (finalWashAlpha > 0.005f) {
            drawRect(
                color = LogoDeepPlum.copy(alpha = finalWashAlpha.coerceIn(0f, 1f))
            )
        }
    }
}

@Composable
fun SeasonPlaylistClosingOverlay(
    seasonWord: String,
    seasonNumber: String,
    headerBoundsInRoot: Rect,
    targetEmblemBoundsInRoot: Rect,
    mode: CelestialMode,
    progress: Float,
    themeSpec: CelestialThemeSpec,
    timeSec: Float,
    glowPulse: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val boldFredoka = remember(context) {
        val base = ResourcesCompat.getFont(context, R.font.fredoka) ?: Typeface.DEFAULT_BOLD
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, 700, false)
        } else {
            Typeface.create(base, Typeface.BOLD)
        }
    }
    var vectorCache by remember(seasonWord, seasonNumber, boldFredoka) {
        mutableStateOf<EmblemVectorCache?>(null)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val screenW = size.width
        val screenH = size.height
        if (screenW <= 2f || screenH <= 2f) return@Canvas

        val p = progress.coerceIn(0f, 1f)

        fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        fun easeOutCubic(t: Float): Float {
            val inv = 1f - t.coerceIn(0f, 1f)
            return 1f - inv * inv * inv
        }

        val safeHeaderBounds = if (headerBoundsInRoot.width > 4f && headerBoundsInRoot.height > 4f) {
            headerBoundsInRoot
        } else {
            val defaultW = (screenW - 36.dp.toPx()).coerceAtLeast(120.dp.toPx())
            val defaultH = 74.dp.toPx()
            val left = (screenW - defaultW) * 0.5f
            val top = 92.dp.toPx()
            Rect(left = left, top = top, right = left + defaultW, bottom = top + defaultH)
        }

        val hasTargetBounds = targetEmblemBoundsInRoot.width > 4f && targetEmblemBoundsInRoot.height > 4f
        val emblemW = if (hasTargetBounds) targetEmblemBoundsInRoot.width else (screenW * 0.86f).coerceAtMost(360.dp.toPx())
        val emblemH = if (hasTargetBounds) targetEmblemBoundsInRoot.height else emblemW / 1.52f
        val emblemLeft = if (hasTargetBounds) targetEmblemBoundsInRoot.left else (screenW - emblemW) * 0.5f
        val emblemTop = if (hasTargetBounds) targetEmblemBoundsInRoot.top else (screenH - emblemH) * 0.5f

        val cached = vectorCache?.takeIf {
            it.width == emblemW && it.height == emblemH &&
                it.seasonWord == seasonWord && it.seasonNumber == seasonNumber
        } ?: buildEmblemVectorCache(
            w = emblemW,
            h = emblemH,
            seasonWord = seasonWord,
            seasonNumber = seasonNumber,
            typeface = boldFredoka
        ).also { vectorCache = it }

        val radiationColor = when (mode) {
            CelestialMode.MOON -> Color(0xFF04010C)
            CelestialMode.SUN -> Color(0xFFFFFFFF)
            CelestialMode.ECLIPSE -> Color(0xFF6A16AD)
        }
        val waveGlowColor = when (mode) {
            CelestialMode.MOON -> LunaSilverRim
            CelestialMode.SUN -> CelestiaGoldBright
            CelestialMode.ECLIPSE -> Color(0xFFA84BFF)
        }

        val panelCenter = safeHeaderBounds.center
        val maxDistFromPanel = max(
            max(hypot(panelCenter.x, panelCenter.y), hypot(screenW - panelCenter.x, panelCenter.y)),
            max(hypot(panelCenter.x, screenH - panelCenter.y), hypot(screenW - panelCenter.x, screenH - panelCenter.y))
        ) * 1.24f

        val panelFloodT: Float
        val radiateT: Float
        if (mode == CelestialMode.ECLIPSE) {
            panelFloodT = smoothstep(0.14f, 0.30f, p)
            radiateT = smoothstep(0.26f, 0.54f, p)
        } else {
            panelFloodT = smoothstep(0.00f, 0.22f, p)
            radiateT = smoothstep(0.16f, 0.52f, p)
        }

        // Phase B (0.56..1.00): Zoomed heart shrinks back cleanly into the season emblem on SeasonsList
        if (p >= 0.54f) {
            val heartLocalCx = emblemW * 0.50f
            val heartLocalCy = emblemH * 0.735f
            val heartBaseSize = emblemW * 0.215f

            val shrinkProg = 1f - smoothstep(0.58f, 0.93f, p)
            val zoomEase = shrinkProg * shrinkProg * (0.35f + 0.65f * shrinkProg)
            val targetFullScale = (hypot(screenW, screenH) / (heartBaseSize * 0.20f)).coerceAtLeast(18f)
            val heartScale = targetFullScale.toDouble().pow(zoomEase.toDouble()).toFloat()

            val moveBackT = smoothstep(0.62f, 0.94f, p)
            val startHeartRootX = screenW * 0.50f
            val startHeartRootY = screenH * 0.50f
            val targetHeartRootX = emblemLeft + heartLocalCx
            val targetHeartRootY = emblemTop + heartLocalCy
            val curHeartRootX = startHeartRootX + (targetHeartRootX - startHeartRootX) * moveBackT
            val curHeartRootY = startHeartRootY + (targetHeartRootY - startHeartRootY) * moveBackT

            val tiltBackDeg = 9f * (1f - smoothstep(0.64f, 0.93f, p))
            val stickerRimAlpha = smoothstep(0.65f, 0.84f, p)
            val blushAlpha = smoothstep(0.78f, 0.95f, p)

            val restAlpha = smoothstep(0.74f, 0.96f, p)
            val restLiftY = -28.dp.toPx() * (1f - restAlpha)
            val restScale = 1f + 0.06f * (1f - restAlpha)

            val numInT = smoothstep(0.82f, 0.98f, p)
            val numberScale = 1f + 0.22f * (1f - numInT)

            // Backstop LogoDeepPlum fill while the theme wash dissolves into the full-screen heart
            val heartBackdropAlpha = 1f - smoothstep(0.62f, 0.72f, p)
            if (heartBackdropAlpha > 0.005f) {
                drawRect(color = LogoDeepPlum.copy(alpha = heartBackdropAlpha))
            }

            // 1. Reassembling top logo (rainbow, STAGIONE lettering, sparkles)
            if (restAlpha > 0.01f) {
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    nc.saveLayerAlpha(
                        null,
                        (restAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.translate(emblemLeft, emblemTop + restLiftY)
                    nc.scale(restScale, restScale, emblemW * 0.50f, emblemH * 0.46f)

                    nc.save()
                    nc.translate(cached.blushOffsetX, cached.blushOffsetY)
                    drawTopLogoSilhouette(
                        nc = nc,
                        rainbowEnvelope = cached.rainbowOuterEnvelope,
                        glyphs = cached.glyphs,
                        fillPaint = cached.shadowFillPaint,
                        strokePaint = cached.shadowStrokePaint,
                        extrusionDx = cached.extrusionDx,
                        extrusionDy = cached.extrusionDy
                    )
                    nc.restore()

                    drawTopLogoSilhouette(
                        nc = nc,
                        rainbowEnvelope = cached.rainbowOuterEnvelope,
                        glyphs = cached.glyphs,
                        fillPaint = cached.whiteFillPaint,
                        strokePaint = cached.whiteStrokePaint,
                        extrusionDx = cached.extrusionDx,
                        extrusionDy = cached.extrusionDy
                    )

                    cached.rainbowBands.forEachIndexed { index, bandPath ->
                        nc.drawPath(bandPath, cached.rainbowPaints[index])
                    }

                    nc.save()
                    nc.translate(cached.extrusionDx, cached.extrusionDy)
                    cached.glyphs.forEach { glyph ->
                        nc.drawPath(glyph.path, cached.plumFillPaint)
                        nc.drawPath(glyph.path, cached.plumStrokePaint)
                    }
                    nc.restore()

                    cached.glyphs.forEach { glyph ->
                        nc.drawPath(glyph.path, cached.plumStrokePaint)
                        nc.drawPath(glyph.path, cached.pinkPuffPaint)
                        nc.drawPath(glyph.path, cached.pinkFillPaint)
                        if (glyph.char.uppercaseChar() == 'O') {
                            drawHeartCounterCutout(
                                nc = nc,
                                glyph = glyph,
                                extrusionDx = cached.extrusionDx,
                                extrusionDy = cached.extrusionDy
                            )
                        }
                    }
                    nc.restore()
                }

                val sparkleColor = when (themeSpec.mode) {
                    CelestialMode.ECLIPSE -> CelestiaGoldBright
                    CelestialMode.SUN -> CloudWhite
                    CelestialMode.MOON -> LunaStarlight
                }
                val pulseScale = 0.85f + 0.15f * glowPulse
                drawMagicShape(
                    shape = SparkleShape.SIX_POINT,
                    center = Offset(emblemLeft + emblemW * 0.10f, emblemTop + emblemH * 0.25f + restLiftY),
                    radius = 5.5.dp.toPx() * pulseScale,
                    color = LogoStickerWhite,
                    alpha = 0.90f * restAlpha,
                    rotationDeg = 0f
                )
                drawMagicShape(
                    shape = SparkleShape.SIX_POINT,
                    center = Offset(emblemLeft + emblemW * 0.90f, emblemTop + emblemH * 0.24f + restLiftY),
                    radius = 7.5.dp.toPx() * pulseScale,
                    color = sparkleColor,
                    alpha = 0.88f * restAlpha,
                    rotationDeg = 12f
                )
                drawMagicShape(
                    shape = SparkleShape.SIX_POINT,
                    center = Offset(emblemLeft + emblemW * 0.22f, emblemTop + emblemH * 0.78f + restLiftY),
                    radius = 6.dp.toPx() * pulseScale,
                    color = themeSpec.accentColor,
                    alpha = 0.84f * restAlpha,
                    rotationDeg = -10f
                )
            }

            // 2. Heart shrinking from fullscreen back into its home slot + number reappearing
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.save()
                nc.translate(curHeartRootX - heartLocalCx, curHeartRootY - heartLocalCy)
                nc.translate(heartLocalCx, heartLocalCy)
                nc.rotate(tiltBackDeg)
                nc.scale(heartScale, heartScale)
                nc.translate(-heartLocalCx, -heartLocalCy)

                if (blushAlpha > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (blushAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.translate(cached.blushOffsetX, cached.blushOffsetY)
                    nc.drawPath(cached.plumHeartPath, cached.shadowStrokePaint)
                    nc.drawPath(cached.plumHeartPath, cached.shadowFillPaint)
                    nc.restore()
                }

                if (stickerRimAlpha > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (stickerRimAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.drawPath(cached.plumHeartPath, cached.whiteStrokePaint)
                    nc.drawPath(cached.plumHeartPath, cached.whiteFillPaint)
                    nc.restore()
                }

                nc.drawPath(cached.plumHeartPath, cached.heartBorderPaint)
                nc.drawPath(cached.plumHeartPath, cached.heartFillPaint)

                if (stickerRimAlpha > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (stickerRimAlpha * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.drawPath(cached.gleamHeartPath, cached.gleamPaint)
                    nc.restore()
                }

                if (numInT > 0.01f) {
                    nc.saveLayerAlpha(
                        null,
                        (numInT * 255f).toInt().coerceIn(0, 255)
                    )
                    nc.scale(numberScale, numberScale, heartLocalCx, heartLocalCy)
                    nc.drawPath(cached.numberInsideHeartPath, cached.numberStrokePaint)
                    nc.drawPath(cached.numberInsideHeartPath, cached.numberFillPaint)
                    nc.restore()
                }

                nc.restore()
            }
        }

        // Phase A (0.00..0.66): Fulcrum header panel floods -> radiates theme color across screen -> brief dissolve into heart
        if (p < 0.68f) {
            if (p < 0.54f) {
                val panelCorner = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                if (panelFloodT > 0.01f) {
                    drawRoundRect(
                        color = radiationColor.copy(alpha = (panelFloodT * 0.96f).coerceIn(0f, 1f)),
                        topLeft = safeHeaderBounds.topLeft,
                        size = Size(safeHeaderBounds.width, safeHeaderBounds.height),
                        cornerRadius = panelCorner
                    )
                    drawRoundRect(
                        color = waveGlowColor.copy(alpha = (panelFloodT * 0.85f).coerceIn(0f, 1f)),
                        topLeft = safeHeaderBounds.topLeft,
                        size = Size(safeHeaderBounds.width, safeHeaderBounds.height),
                        cornerRadius = panelCorner,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }

                if (radiateT > 0.005f) {
                    val waveRadius = (safeHeaderBounds.width * 0.32f) + maxDistFromPanel * (radiateT * radiateT)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.00f to radiationColor,
                            0.72f to radiationColor.copy(alpha = 0.96f),
                            0.88f to waveGlowColor.copy(alpha = 0.52f),
                            1.00f to Color.Transparent,
                            center = panelCenter,
                            radius = waveRadius
                        ),
                        radius = waveRadius,
                        center = panelCenter
                    )
                    val cornerSealAlpha = smoothstep(0.42f, 0.53f, p)
                    if (cornerSealAlpha > 0.01f) {
                        drawRect(color = radiationColor.copy(alpha = cornerSealAlpha))
                    }
                }

                // Eclipse extra touch: violet magic beam from off-screen strikes the pinned header panel
                if (mode == CelestialMode.ECLIPSE) {
                    val beamShootT = easeOutCubic((p / 0.20f).coerceIn(0f, 1f))
                    val beamFade = 1f - smoothstep(0.18f, 0.30f, p)
                    if (beamFade > 0.01f && beamShootT > 0.01f) {
                        val beamStart = Offset(screenW * 1.14f, screenH * 0.04f)
                        val beamCtrl = Offset(screenW * 0.72f, panelCenter.y - screenH * 0.10f)
                        drawVioletArcSegment(
                            start = beamStart,
                            ctrl = beamCtrl,
                            end = panelCenter,
                            headFraction = beamShootT,
                            alpha = beamFade,
                            timeSec = timeSec
                        )
                    }
                    if (p in 0.13f..0.34f) {
                        val burstT = ((p - 0.13f) / 0.21f).coerceIn(0f, 1f)
                        val burstAlpha = sin(burstT * PI.toFloat()).coerceIn(0f, 1f)
                        val burstRadius = 32.dp.toPx() + safeHeaderBounds.width * 0.75f * easeOutCubic(burstT)
                        drawVioletImpactBurst(center = panelCenter, radius = burstRadius, alpha = burstAlpha)
                    }
                }
            } else {
                // Brief smooth dissolve from fullscreen Night/Day/Eclipse wash into the shrinking heart
                val washRemain = 1f - smoothstep(0.54f, 0.66f, p)
                if (washRemain > 0.005f) {
                    drawRect(color = radiationColor.copy(alpha = washRemain.coerceIn(0f, 1f)))
                }
            }
        }
    }
}

private fun buildEmblemVectorCache(
    w: Float,
    h: Float,
    seasonWord: String,
    seasonNumber: String,
    typeface: Typeface
): EmblemVectorCache {
    val textSize = w * 0.158f
    val glyphs = buildArchedMlpGlyphs(
        label = seasonWord,
        typeface = typeface,
        baseTextSize = textSize,
        canvasWidth = w,
        baselineCenterY = h * 0.48f
    )

    val rainbowCenterX = w * 0.50f
    val rainbowCenterY = h * 0.515f
    val rainbowBands = buildRainbowBandPaths(w = w, h = h, cx = rainbowCenterX, cy = rainbowCenterY)
    val rainbowOuterEnvelope = buildRainbowEnvelopePath(w = w, h = h, cx = rainbowCenterX, cy = rainbowCenterY)

    val heartCenterX = w * 0.50f
    val heartCenterY = h * 0.735f
    val heartSize = w * 0.215f
    val plumHeartPath = buildTiltedHeartPath(
        cx = heartCenterX,
        cy = heartCenterY,
        size = heartSize,
        tiltDeg = -9f
    )
    val gleamHeartPath = buildTiltedHeartPath(
        cx = heartCenterX - heartSize * 0.14f,
        cy = heartCenterY - heartSize * 0.14f,
        size = heartSize * 0.34f,
        tiltDeg = -20f
    )
    val numberInsideHeartPath = buildHeartNumberPath(
        numberText = seasonNumber,
        typeface = typeface,
        textSize = heartSize * 0.56f,
        centerX = heartCenterX - heartSize * 0.01f,
        centerY = heartCenterY - heartSize * 0.05f,
        tiltDeg = -7f
    )

    val whiteStrokeW = textSize * 0.28f
    val plumStrokeW = textSize * 0.145f
    val pinkPuffStrokeW = textSize * 0.056f
    val bandColors = listOf(LogoDeepPlum, LogoMagenta, LogoHotPink, LogoRoseSoft)
    val bandWidth = w * 0.032f
    val rainbowPaints = bandColors.map { baseColor ->
        val clearAtEnd = baseColor.copy(alpha = 0f).toArgb()
        val fullColor = baseColor.toArgb()
        NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeWidth = bandWidth
            strokeCap = NativePaint.Cap.ROUND
            strokeJoin = NativePaint.Join.ROUND
            shader = SweepGradient(
                rainbowCenterX,
                rainbowCenterY,
                intArrayOf(clearAtEnd, clearAtEnd, fullColor, fullColor, clearAtEnd),
                floatArrayOf(0.00f, 0.510f, 0.610f, 0.890f, 0.990f)
            )
        }
    }

    return EmblemVectorCache(
        width = w,
        height = h,
        seasonWord = seasonWord,
        seasonNumber = seasonNumber,
        glyphs = glyphs,
        rainbowBands = rainbowBands,
        rainbowPaints = rainbowPaints,
        rainbowOuterEnvelope = rainbowOuterEnvelope,
        plumHeartPath = plumHeartPath,
        gleamHeartPath = gleamHeartPath,
        numberInsideHeartPath = numberInsideHeartPath,
        blushOffsetX = w * 0.012f,
        blushOffsetY = h * 0.022f,
        extrusionDx = textSize * 0.048f,
        extrusionDy = textSize * 0.068f,
        shadowFillPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.FILL
            color = LogoShadowBlush.toArgb()
        },
        shadowStrokePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeWidth = whiteStrokeW
            strokeJoin = NativePaint.Join.ROUND
            strokeCap = NativePaint.Cap.ROUND
            color = LogoShadowBlush.toArgb()
        },
        whiteFillPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.FILL
            color = LogoStickerWhite.toArgb()
        },
        whiteStrokePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeWidth = whiteStrokeW
            strokeJoin = NativePaint.Join.ROUND
            strokeCap = NativePaint.Cap.ROUND
            color = LogoStickerWhite.toArgb()
        },
        plumFillPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.FILL
            color = LogoDeepPlum.toArgb()
        },
        plumStrokePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeWidth = plumStrokeW
            strokeJoin = NativePaint.Join.ROUND
            strokeCap = NativePaint.Cap.ROUND
            color = LogoDeepPlum.toArgb()
        },
        pinkFillPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.FILL
            color = LogoHotPink.toArgb()
        },
        pinkPuffPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeWidth = pinkPuffStrokeW
            strokeJoin = NativePaint.Join.ROUND
            strokeCap = NativePaint.Cap.ROUND
            color = LogoHotPink.toArgb()
        },
        heartFillPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.FILL
            color = LogoDeepPlum.toArgb()
        },
        heartBorderPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeWidth = textSize * 0.04f
            strokeJoin = NativePaint.Join.ROUND
            color = LogoDeepPlum.toArgb()
        },
        gleamPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.FILL
            color = LogoRoseSoft.copy(alpha = 0.22f).toArgb()
        },
        numberFillPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.FILL
            color = LogoStickerWhite.toArgb()
        },
        numberStrokePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            style = NativePaint.Style.STROKE
            strokeWidth = heartSize * 0.032f
            strokeJoin = NativePaint.Join.ROUND
            strokeCap = NativePaint.Cap.ROUND
            color = LogoStickerWhite.toArgb()
        }
    )
}

private fun DrawScope.drawEmblemThemeAura(
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    emblemCenterRoot: Offset,
    timeSec: Float,
    glowPulse: Float
) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.50f, h * 0.50f)

    val innerColor = when (themeSpec.mode) {
        CelestialMode.ECLIPSE -> CelestiaGoldBright.copy(alpha = 0.34f + 0.10f * glowPulse)
        CelestialMode.SUN -> CloudWhite.copy(alpha = 0.74f)
        CelestialMode.MOON -> LunaSilverRim.copy(alpha = 0.34f + 0.08f * glowPulse)
    }
    val midColor = when (themeSpec.mode) {
        CelestialMode.ECLIPSE -> CelestiaGold.copy(alpha = 0.18f)
        CelestialMode.SUN -> CelestiaGoldBright.copy(alpha = 0.22f)
        CelestialMode.MOON -> RoyalLavender.copy(alpha = 0.18f)
    }
    val ellipseScaleY = ((h / w).coerceAtLeast(0.1f)) * 0.96f
    val ellipseRadius = w * 0.47f
    scale(scaleX = 1f, scaleY = ellipseScaleY, pivot = center) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to innerColor,
                0.55f to midColor,
                1.0f to Color.Transparent,
                center = center,
                radius = ellipseRadius
            ),
            radius = ellipseRadius,
            center = center
        )
    }

    val solarIntensity = themeSpec.solarBacklightIntensity
    if (solarIntensity > 0.02f) {
        val dirX: Float
        val dirY: Float
        if (lightSourceRoot != Offset.Zero && emblemCenterRoot != Offset.Zero) {
            val dx = emblemCenterRoot.x - lightSourceRoot.x
            val dy = emblemCenterRoot.y - lightSourceRoot.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            dirX = dx / dist
            dirY = dy / dist
        } else {
            dirX = 0f
            dirY = 1f
        }
        val shimmer = 0.90f + 0.10f * sin(timeSec * 2.1f)
        val eff = solarIntensity * shimmer

        drawIntoCanvas { canvas ->
            val blurRadius = minOf(24.dp.toPx(), h * 0.12f, w * 0.08f).coerceAtLeast(2f)
            val safeMarginX = blurRadius * 1.45f + 4.dp.toPx()
            val safeMarginY = blurRadius * 1.45f + 4.dp.toPx()
            val shiftX = dirX * 4.dp.toPx()
            val shiftY = dirY * 4.dp.toPx()

            val left = (safeMarginX + shiftX).coerceIn(safeMarginX * 0.6f, w * 0.40f)
            val right = (w - safeMarginX + shiftX).coerceIn(w * 0.60f, w - safeMarginX * 0.6f)
            val top = (safeMarginY + shiftY).coerceIn(safeMarginY * 0.6f, h * 0.40f)
            val bottom = (h - safeMarginY + shiftY).coerceIn(h * 0.60f, h - safeMarginY * 0.6f)

            val blurPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
                style = NativePaint.Style.FILL
                color = lerp(CelestiaGold, CelestiaGoldBright, 0.5f)
                    .copy(alpha = (0.42f * eff).coerceIn(0f, 1f))
                    .toArgb()
                maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
            }
            val auraRect = RectF(left, top, right, bottom)
            canvas.nativeCanvas.drawOval(auraRect, blurPaint)
        }
    }
}

private fun drawTopLogoSilhouette(
    nc: android.graphics.Canvas,
    rainbowEnvelope: NativePath,
    glyphs: List<PositionedGlyph>,
    fillPaint: NativePaint,
    strokePaint: NativePaint,
    extrusionDx: Float,
    extrusionDy: Float
) {
    nc.drawPath(rainbowEnvelope, strokePaint)
    nc.drawPath(rainbowEnvelope, fillPaint)

    nc.save()
    nc.translate(extrusionDx, extrusionDy)
    glyphs.forEach { glyph ->
        nc.drawPath(glyph.path, strokePaint)
        nc.drawPath(glyph.path, fillPaint)
    }
    nc.restore()

    glyphs.forEach { glyph ->
        nc.drawPath(glyph.path, strokePaint)
        nc.drawPath(glyph.path, fillPaint)
    }
}

private fun drawCompositeSilhouette(
    nc: android.graphics.Canvas,
    rainbowEnvelope: NativePath,
    plumHeart: NativePath,
    glyphs: List<PositionedGlyph>,
    fillPaint: NativePaint,
    strokePaint: NativePaint,
    extrusionDx: Float,
    extrusionDy: Float
) {
    drawTopLogoSilhouette(
        nc = nc,
        rainbowEnvelope = rainbowEnvelope,
        glyphs = glyphs,
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        extrusionDx = extrusionDx,
        extrusionDy = extrusionDy
    )

    nc.drawPath(plumHeart, strokePaint)
    nc.drawPath(plumHeart, fillPaint)
}

private fun drawHeartCounterCutout(
    nc: android.graphics.Canvas,
    glyph: PositionedGlyph,
    extrusionDx: Float,
    extrusionDy: Float
) {
    val heartSize = minOf(glyph.bounds.width(), glyph.bounds.height()) * 0.34f
    val cx = glyph.centerX
    val cy = glyph.centerY + heartSize * 0.04f
    val heartHole = buildTiltedHeartPath(
        cx = cx,
        cy = cy,
        size = heartSize,
        tiltDeg = -14f
    )

    nc.save()
    nc.clipPath(heartHole)
    val plumInnerPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        style = NativePaint.Style.FILL
        color = LogoDeepPlum.toArgb()
    }
    nc.drawPath(heartHole, plumInnerPaint)

    val whiteInnerPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        style = NativePaint.Style.FILL
        color = LogoStickerWhite.toArgb()
    }
    nc.translate(extrusionDx * 0.62f, extrusionDy * 0.62f)
    nc.drawPath(heartHole, whiteInnerPaint)
    nc.restore()
}

private fun buildArchedMlpGlyphs(
    label: String,
    typeface: Typeface,
    baseTextSize: Float,
    canvasWidth: Float,
    baselineCenterY: Float
): List<PositionedGlyph> {
    val chars = label.toCharArray()
    if (chars.isEmpty()) return emptyList()

    val measurePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        this.letterSpacing = -0.055f
    }

    data class RawCharInfo(
        val ch: Char,
        val scale: Float,
        val advance: Float
    )

    val infos = chars.map { ch ->
        val scale = if (ch == 'S' || ch == 'E') 1.04f else 1.0f
        measurePaint.textSize = baseTextSize * scale
        val adv = if (ch == ' ') {
            baseTextSize * 0.32f
        } else {
            measurePaint.measureText(ch.toString()) * 0.90f
        }
        RawCharInfo(ch = ch, scale = scale, advance = adv)
    }

    val totalAdvance = infos.sumOf { it.advance.toDouble() }.toFloat()
    val startX = (canvasWidth - totalAdvance) * 0.5f

    var cursorX = startX
    val result = mutableListOf<PositionedGlyph>()
    val count = infos.size

    infos.forEachIndexed { index, info ->
        val progress = if (count > 1) index.toFloat() / (count - 1).toFloat() else 0.5f
        val xPos = cursorX
        cursorX += info.advance

        if (info.ch == ' ') return@forEachIndexed

        val charTextSize = baseTextSize * info.scale
        measurePaint.textSize = charTextSize

        val rawPath = NativePath()
        measurePaint.getTextPath(info.ch.toString(), 0, 1, 0f, 0f, rawPath)

        val bounds = RectF()
        rawPath.computeBounds(bounds, true)
        if (info.ch.uppercaseChar() == 'O') {
            val patchRect = RectF(
                bounds.left + bounds.width() * 0.25f,
                bounds.top + bounds.height() * 0.22f,
                bounds.right - bounds.width() * 0.25f,
                bounds.bottom - bounds.height() * 0.22f
            )
            val patch = NativePath().apply { addOval(patchRect, NativePath.Direction.CW) }
            rawPath.op(patch, NativePath.Op.UNION)
            rawPath.computeBounds(bounds, true)
        }

        val archOffsetY = -sin(progress * PI).toFloat() * (baseTextSize * 0.16f)
        val tiltDeg = when (info.ch.uppercaseChar()) {
            'S' -> -8f
            'T' -> -4f
            'A' -> -2f
            'G' -> 2f
            'I' -> -2f
            'O' -> -5f
            'N' -> 4f
            'E' -> 7f
            else -> ((progress - 0.5f) * 8f)
        }

        val cxLocal = bounds.centerX()
        val cyLocal = bounds.centerY()
        val targetCenterX = xPos + info.advance * 0.5f
        val targetCenterY = baselineCenterY + archOffsetY

        val matrix = android.graphics.Matrix().apply {
            postTranslate(-cxLocal, -cyLocal)
            postRotate(tiltDeg)
            postTranslate(targetCenterX, targetCenterY)
        }
        rawPath.transform(matrix)

        val finalBounds = RectF()
        rawPath.computeBounds(finalBounds, true)
        result += PositionedGlyph(
            char = info.ch,
            path = rawPath,
            bounds = finalBounds,
            centerX = finalBounds.centerX(),
            centerY = finalBounds.centerY()
        )
    }

    return result
}

private fun buildHeartNumberPath(
    numberText: String,
    typeface: Typeface,
    textSize: Float,
    centerX: Float,
    centerY: Float,
    tiltDeg: Float
): NativePath {
    val paint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        this.textSize = textSize
    }
    val rawPath = NativePath()
    paint.getTextPath(numberText, 0, numberText.length, 0f, 0f, rawPath)
    val bounds = RectF()
    rawPath.computeBounds(bounds, true)

    val matrix = android.graphics.Matrix().apply {
        postTranslate(-bounds.centerX(), -bounds.centerY())
        postRotate(tiltDeg)
        postTranslate(centerX, centerY)
    }
    rawPath.transform(matrix)
    return rawPath
}

private fun buildRainbowBandPaths(
    w: Float,
    h: Float,
    cx: Float,
    cy: Float
): List<NativePath> {
    val bandStep = w * 0.030f
    val baseRx = w * 0.340f
    val baseRy = h * 0.365f
    val startAngle = 184f
    val sweepAngle = 172f

    return (0 until 4).map { bandIndex ->
        val inset = bandIndex * bandStep
        val rect = RectF(
            cx - (baseRx - inset),
            cy - (baseRy - inset),
            cx + (baseRx - inset),
            cy + (baseRy - inset)
        )
        NativePath().apply {
            addArc(rect, startAngle, sweepAngle)
        }
    }
}

private fun buildRainbowEnvelopePath(
    w: Float,
    h: Float,
    cx: Float,
    cy: Float
): NativePath {
    val rxOuter = w * 0.340f + w * 0.016f
    val ryOuter = h * 0.365f + w * 0.016f
    val rxInner = w * 0.340f - w * 0.105f
    val ryInner = h * 0.365f - w * 0.105f
    val outerRect = RectF(cx - rxOuter, cy - ryOuter, cx + rxOuter, cy + ryOuter)
    val innerRect = RectF(cx - rxInner, cy - ryInner, cx + rxInner, cy + ryInner)

    return NativePath().apply {
        arcTo(outerRect, 184f, 172f)
        arcTo(innerRect, 356f, -172f)
        close()
    }
}

private fun buildTiltedHeartPath(
    cx: Float,
    cy: Float,
    size: Float,
    tiltDeg: Float
): NativePath {
    val r = size * 0.52f
    val path = NativePath().apply {
        moveTo(0f, r * 0.92f)
        cubicTo(-r * 1.38f, r * 0.12f, -r * 1.36f, -r * 0.92f, -r * 0.46f, -r * 0.92f)
        cubicTo(-r * 0.14f, -r * 0.92f, 0f, -r * 0.56f, 0f, -r * 0.46f)
        cubicTo(0f, -r * 0.56f, r * 0.14f, -r * 0.92f, r * 0.46f, -r * 0.92f)
        cubicTo(r * 1.36f, -r * 0.92f, r * 1.38f, r * 0.12f, 0f, r * 0.92f)
        close()
    }
    val matrix = android.graphics.Matrix().apply {
        postRotate(tiltDeg)
        postTranslate(cx, cy)
    }
    path.transform(matrix)
    return path
}
