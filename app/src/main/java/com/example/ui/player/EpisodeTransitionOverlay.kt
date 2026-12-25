package com.example.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CelestiaGoldBright
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.LunaSilverRim
import com.example.ui.title.drawVioletArcSegment
import com.example.ui.title.drawVioletImpactBurst
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Entry transition from an episode fan-cover card into fullscreen playback:
 * 1. (Eclipse variant) Off-screen violet spell strikes the center of the episode thumbnail.
 * 2. Theme-matched beam/bloom (Moon dark / Sun white / Eclipse violet) expands from the center of
 *    the thumbnail to cover the card, then radiates further to cover the whole screen.
 * 3. Holds briefly while fullscreen landscape + hidden system bars settle, then briefly dissolves
 *    to reveal the episode.
 */
@Composable
fun EpisodeOpeningTransitionOverlay(
    cardBoundsInRoot: Rect,
    thumbnailCenterInRoot: Offset,
    mode: CelestialMode,
    progress: Float,
    timeSec: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val screenW = size.width
        val screenH = size.height
        if (screenW <= 2f || screenH <= 2f) return@Canvas

        val p = progress.coerceIn(0f, 1f)
        val safeCardBounds = if (cardBoundsInRoot.width > 4f && cardBoundsInRoot.height > 4f) {
            cardBoundsInRoot
        } else {
            val defaultW = (screenW * 0.72f).coerceAtLeast(180.dp.toPx())
            val defaultH = defaultW * 0.72f
            val left = (screenW - defaultW) * 0.5f
            val top = (screenH - defaultH) * 0.5f
            Rect(left, top, left + defaultW, top + defaultH)
        }
        val thumbCenter = if (thumbnailCenterInRoot != Offset.Zero) {
            thumbnailCenterInRoot
        } else {
            Offset(
                x = safeCardBounds.center.x,
                y = safeCardBounds.top + safeCardBounds.height * 0.38f
            )
        }

        val radiationColor = episodeTransitionBaseColor(mode)
        val waveGlowColor = episodeTransitionGlowColor(mode)

        val maxDistFromCenter = maxDistanceToCorners(thumbCenter, screenW, screenH) * 1.24f
        val cardMaxRadius = hypot(safeCardBounds.width, safeCardBounds.height) * 0.65f + 16.dp.toPx()

        val cardFloodT: Float
        val radiateT: Float
        if (mode == CelestialMode.ECLIPSE) {
            cardFloodT = smoothstep(0.13f, 0.30f, p)
            radiateT = smoothstep(0.26f, 0.54f, p)
        } else {
            cardFloodT = smoothstep(0.00f, 0.22f, p)
            radiateT = smoothstep(0.16f, 0.52f, p)
        }

        if (p < 0.55f) {
            // Stage 1: Beam at the center of the card expands to cover the poster card cleanly
            val cardCorner = CornerRadius(20.dp.toPx(), 20.dp.toPx())
            if (cardFloodT > 0.01f) {
                val cardClipPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = safeCardBounds,
                            cornerRadius = cardCorner
                        )
                    )
                }
                val innerBloomRadius = (12.dp.toPx() + cardMaxRadius * cardFloodT).coerceAtLeast(2f)
                clipPath(cardClipPath) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.00f to radiationColor,
                            0.68f to radiationColor.copy(alpha = 0.96f),
                            0.88f to waveGlowColor.copy(alpha = 0.62f),
                            1.00f to Color.Transparent,
                            center = thumbCenter,
                            radius = innerBloomRadius
                        ),
                        radius = innerBloomRadius,
                        center = thumbCenter
                    )
                    val cardSealAlpha = smoothstep(0.55f, 1.00f, cardFloodT)
                    if (cardSealAlpha > 0.01f) {
                        drawRect(color = radiationColor.copy(alpha = cardSealAlpha * 0.96f))
                    }
                }
                drawRoundRect(
                    color = waveGlowColor.copy(alpha = (cardFloodT * 0.88f).coerceIn(0f, 1f)),
                    topLeft = safeCardBounds.topLeft,
                    size = Size(safeCardBounds.width, safeCardBounds.height),
                    cornerRadius = cardCorner,
                    style = Stroke(width = 2.2.dp.toPx())
                )
            }

            // Stage 2: Expands further outward from poster center to fill the whole screen
            if (radiateT > 0.005f) {
                val waveRadius = (safeCardBounds.width * 0.34f) + maxDistFromCenter * (radiateT * radiateT)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.00f to radiationColor,
                        0.72f to radiationColor.copy(alpha = 0.96f),
                        0.88f to waveGlowColor.copy(alpha = 0.56f),
                        1.00f to Color.Transparent,
                        center = thumbCenter,
                        radius = waveRadius
                    ),
                    radius = waveRadius,
                    center = thumbCenter
                )
                val cornerSealAlpha = smoothstep(0.42f, 0.53f, p)
                if (cornerSealAlpha > 0.01f) {
                    drawRect(color = radiationColor.copy(alpha = cornerSealAlpha))
                }
            }

            // Eclipse variant: off-screen violet spell flies in and hits the center of the thumbnail
            if (mode == CelestialMode.ECLIPSE) {
                val beamShootT = easeOutCubic((p / 0.20f).coerceIn(0f, 1f))
                val beamFade = 1f - smoothstep(0.18f, 0.30f, p)
                if (beamFade > 0.01f && beamShootT > 0.01f) {
                    val beamStart = Offset(screenW * 1.14f, screenH * 0.04f)
                    val beamCtrl = Offset(screenW * 0.72f, thumbCenter.y - screenH * 0.12f)
                    drawVioletArcSegment(
                        start = beamStart,
                        ctrl = beamCtrl,
                        end = thumbCenter,
                        headFraction = beamShootT,
                        alpha = beamFade,
                        timeSec = timeSec
                    )
                }
                if (p in 0.12f..0.34f) {
                    val burstT = ((p - 0.12f) / 0.22f).coerceIn(0f, 1f)
                    val burstAlpha = sin(burstT * PI.toFloat()).coerceIn(0f, 1f)
                    val burstRadius = 28.dp.toPx() + safeCardBounds.width * 0.68f * easeOutCubic(burstT)
                    drawVioletImpactBurst(center = thumbCenter, radius = burstRadius, alpha = burstAlpha)
                }
            }
        } else {
            // Stage 3: Hold opaque behind orientation/system-bar change, then brief dissolve into playback
            val washRemain = if (p < 0.68f) {
                1f
            } else {
                1f - smoothstep(0.68f, 1.00f, p)
            }
            if (washRemain > 0.005f) {
                drawRect(color = radiationColor.copy(alpha = washRemain.coerceIn(0f, 1f)))
            }
        }
    }
}

/**
 * Exit transition from fullscreen episode player back to the season playlist:
 * 1. Uses the player's Back button as the fulcrum: color beam/bloom floods the Back button
 *    (with Eclipse off-screen violet spell striking the Back button), then expands to cover screen.
 * 2. Holds briefly while player closes & portrait/system bars restore cleanly underneath.
 * 3. Briefly dissolves onto the season playlist; in Eclipse mode, the off-screen violet spell
 *    streaks back in and finishes right at the center of the episode's thumbnail!
 */
@Composable
fun EpisodeClosingTransitionOverlay(
    backButtonBoundsInRoot: Rect,
    targetThumbnailCenterInRoot: Offset,
    mode: CelestialMode,
    progress: Float,
    timeSec: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val screenW = size.width
        val screenH = size.height
        if (screenW <= 2f || screenH <= 2f) return@Canvas

        val p = progress.coerceIn(0f, 1f)
        val radiationColor = episodeTransitionBaseColor(mode)
        val waveGlowColor = episodeTransitionGlowColor(mode)

        val safeBackBounds = if (backButtonBoundsInRoot.width > 4f && backButtonBoundsInRoot.height > 4f) {
            backButtonBoundsInRoot
        } else {
            val sizePx = 48.dp.toPx()
            val left = 16.dp.toPx()
            val top = 12.dp.toPx()
            Rect(left, top, left + sizePx, top + sizePx)
        }
        val backCenter = safeBackBounds.center
        val maxDistFromBack = maxDistanceToCorners(backCenter, screenW, screenH) * 1.24f

        val buttonFloodT: Float
        val radiateT: Float
        if (mode == CelestialMode.ECLIPSE) {
            buttonFloodT = smoothstep(0.13f, 0.28f, p)
            radiateT = smoothstep(0.24f, 0.53f, p)
        } else {
            buttonFloodT = smoothstep(0.00f, 0.20f, p)
            radiateT = smoothstep(0.16f, 0.52f, p)
        }

        if (p < 0.55f) {
            // Stage 1: Flood Back button -> radiate theme color outward across the fullscreen player
            val buttonRadius = (max(safeBackBounds.width, safeBackBounds.height) * 0.52f).coerceAtLeast(22.dp.toPx())
            if (buttonFloodT > 0.01f) {
                drawCircle(
                    color = radiationColor.copy(alpha = (buttonFloodT * 0.96f).coerceIn(0f, 1f)),
                    radius = buttonRadius * (0.45f + 0.55f * buttonFloodT),
                    center = backCenter
                )
                drawCircle(
                    color = waveGlowColor.copy(alpha = (buttonFloodT * 0.88f).coerceIn(0f, 1f)),
                    radius = buttonRadius * (0.45f + 0.55f * buttonFloodT),
                    center = backCenter,
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }

            if (radiateT > 0.005f) {
                val waveRadius = buttonRadius + maxDistFromBack * (radiateT * radiateT)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.00f to radiationColor,
                        0.72f to radiationColor.copy(alpha = 0.96f),
                        0.88f to waveGlowColor.copy(alpha = 0.56f),
                        1.00f to Color.Transparent,
                        center = backCenter,
                        radius = waveRadius
                    ),
                    radius = waveRadius,
                    center = backCenter
                )
                val cornerSealAlpha = smoothstep(0.41f, 0.53f, p)
                if (cornerSealAlpha > 0.01f) {
                    drawRect(color = radiationColor.copy(alpha = cornerSealAlpha))
                }
            }

            // Eclipse spell from off-screen strikes the player Back button to initiate exit radiation
            if (mode == CelestialMode.ECLIPSE) {
                val beamShootT = easeOutCubic((p / 0.19f).coerceIn(0f, 1f))
                val beamFade = 1f - smoothstep(0.17f, 0.29f, p)
                if (beamFade > 0.01f && beamShootT > 0.01f) {
                    val beamStart = Offset(screenW * 1.12f, screenH * 0.06f)
                    val beamCtrl = Offset(screenW * 0.56f, backCenter.y + screenH * 0.18f)
                    drawVioletArcSegment(
                        start = beamStart,
                        ctrl = beamCtrl,
                        end = backCenter,
                        headFraction = beamShootT,
                        alpha = beamFade,
                        timeSec = timeSec
                    )
                }
                if (p in 0.12f..0.32f) {
                    val burstT = ((p - 0.12f) / 0.20f).coerceIn(0f, 1f)
                    val burstAlpha = sin(burstT * PI.toFloat()).coerceIn(0f, 1f)
                    val burstRadius = 26.dp.toPx() + 92.dp.toPx() * easeOutCubic(burstT)
                    drawVioletImpactBurst(center = backCenter, radius = burstRadius, alpha = burstAlpha)
                }
            }
        } else {
            // Stage 2: Hold opaque while player closes & portrait restores, then brief dissolve back to playlist
            val washRemain = if (p < 0.70f) {
                1f
            } else {
                1f - smoothstep(0.70f, 1.00f, p)
            }
            if (washRemain > 0.005f) {
                drawRect(color = radiationColor.copy(alpha = washRemain.coerceIn(0f, 1f)))
            }

            // Eclipse variant finale: off-screen violet spell arrives & ends right at the center of the thumbnail!
            if (mode == CelestialMode.ECLIPSE && p >= 0.68f) {
                val safeThumbTarget = if (targetThumbnailCenterInRoot != Offset.Zero) {
                    targetThumbnailCenterInRoot
                } else {
                    Offset(screenW * 0.5f, screenH * 0.48f)
                }
                val finaleP = ((p - 0.68f) / 0.32f).coerceIn(0f, 1f)
                val beamShootT = easeOutCubic((finaleP / 0.62f).coerceIn(0f, 1f))
                val beamFade = 1f - smoothstep(0.55f, 0.92f, finaleP)
                if (beamFade > 0.01f && beamShootT > 0.01f) {
                    val beamStart = Offset(-screenW * 0.14f, screenH * 0.08f)
                    val beamCtrl = Offset(screenW * 0.24f, safeThumbTarget.y - screenH * 0.14f)
                    drawVioletArcSegment(
                        start = beamStart,
                        ctrl = beamCtrl,
                        end = safeThumbTarget,
                        headFraction = beamShootT,
                        alpha = beamFade,
                        timeSec = timeSec
                    )
                }
                if (finaleP >= 0.42f) {
                    val burstT = ((finaleP - 0.42f) / 0.58f).coerceIn(0f, 1f)
                    val burstAlpha = sin(burstT * PI.toFloat()).coerceIn(0f, 1f)
                    val burstRadius = 24.dp.toPx() + 108.dp.toPx() * easeOutCubic(burstT)
                    drawVioletImpactBurst(
                        center = safeThumbTarget,
                        radius = burstRadius,
                        alpha = burstAlpha
                    )
                }
            }
        }
    }
}

private fun episodeTransitionBaseColor(mode: CelestialMode): Color = when (mode) {
    CelestialMode.MOON -> Color(0xFF04010C)
    CelestialMode.SUN -> Color(0xFFFFFFFF)
    CelestialMode.ECLIPSE -> Color(0xFF6A16AD)
}

private fun episodeTransitionGlowColor(mode: CelestialMode): Color = when (mode) {
    CelestialMode.MOON -> LunaSilverRim
    CelestialMode.SUN -> CelestiaGoldBright
    CelestialMode.ECLIPSE -> Color(0xFFA84BFF)
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun easeOutCubic(t: Float): Float {
    val inv = 1f - t.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

private fun maxDistanceToCorners(origin: Offset, width: Float, height: Float): Float {
    val d0 = hypot(origin.x, origin.y)
    val d1 = hypot(width - origin.x, origin.y)
    val d2 = hypot(origin.x, height - origin.y)
    val d3 = hypot(width - origin.x, height - origin.y)
    return max(max(d0, d1), max(d2, d3))
}
