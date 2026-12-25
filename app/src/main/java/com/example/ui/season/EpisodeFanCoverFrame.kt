package com.example.ui.season

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.engine.seal.SealPlaylistEntry
import com.example.ui.components.CelestialIcons
import com.example.ui.components.proceduralEclipseLighting
import com.example.ui.components.softAmbientBacklight
import com.example.ui.player.EpisodeWatchProgress
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.CelestialThemeSpec
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Color specification for the custom MLP fan-cover episode frame:
 * - Signature MLP magenta-pink body & bottom banner remain constant as the visual common denominator.
 * - White/pale/grey curls, sweeping ribbons, bottom corner scallops, rim sheen, and glow adapt to
 *   the active celestial theme (Sun / Moon / Eclipse).
 */
@Immutable
private data class FanCoverFramePalette(
    val pinkTopBar: Color,
    val pinkWingPrimary: Color,
    val pinkWingHighlight: Color,
    val pinkBannerTop: Color,
    val pinkBannerBottom: Color,
    val pinkOuterRim: Color,
    val swirlPrimary: Color,
    val swirlSecondary: Color,
    val swirlEdgeStroke: Color,
    val bannerDividerStroke: Color,
    val bottomScallopColor: Color,
    val titleTextColor: Color,
    val titleShadowColor: Color,
    val subtextColor: Color,
    val badgeBgColor: Color,
    val badgeBorderColor: Color,
    val badgeTextColor: Color
)

private fun fanCoverPaletteFor(mode: CelestialMode): FanCoverFramePalette {
    // Common denominator: unmistakable MLP magenta/violet-pink frame body & banner
    val commonPinkTop = Color(0xFF9E3F99)
    val commonPinkWing = Color(0xFF832D81)
    val commonPinkWingHighlight = Color(0xFFB85AB3)
    val commonBannerTop = Color(0xFF933790)
    val commonBannerBottom = Color(0xFF6F226E)
    val commonPinkOuterRim = Color(0xFFC96AC3)

    return when (mode) {
        CelestialMode.SUN -> FanCoverFramePalette(
            pinkTopBar = commonPinkTop,
            pinkWingPrimary = commonPinkWing,
            pinkWingHighlight = commonPinkWingHighlight,
            pinkBannerTop = commonBannerTop,
            pinkBannerBottom = commonBannerBottom,
            pinkOuterRim = commonPinkOuterRim,
            // Sun theme: crisp pearlescent white + warm golden sunlit trim
            swirlPrimary = Color(0xFFFFFDF7),
            swirlSecondary = Color(0xFFFFEBA8),
            swirlEdgeStroke = Color(0xFFFFD65A),
            bannerDividerStroke = Color(0xFFFFE89E),
            bottomScallopColor = Color(0xFFFFFBF0),
            titleTextColor = Color(0xFFFFFFFF),
            titleShadowColor = Color(0xAA4D104D),
            subtextColor = Color(0xFFFFF2C6),
            badgeBgColor = Color(0xDE882B87),
            badgeBorderColor = Color(0xFFFFE082),
            badgeTextColor = Color(0xFFFFF8DC)
        )
        CelestialMode.MOON -> FanCoverFramePalette(
            pinkTopBar = commonPinkTop,
            pinkWingPrimary = commonPinkWing,
            pinkWingHighlight = commonPinkWingHighlight,
            pinkBannerTop = commonBannerTop,
            pinkBannerBottom = commonBannerBottom,
            pinkOuterRim = commonPinkOuterRim,
            // Moon theme: cool moonlit silver-ice + soft twilight-grey highlights
            swirlPrimary = Color(0xFFDCE7FF),
            swirlSecondary = Color(0xFF9FB4EA),
            swirlEdgeStroke = Color(0xFFBFD4FF),
            bannerDividerStroke = Color(0xFFC5D8FF),
            bottomScallopColor = Color(0xFFD2E0FF),
            titleTextColor = Color(0xFFF3F7FF),
            titleShadowColor = Color(0xCC220B3E),
            subtextColor = Color(0xFFD2E0FF),
            badgeBgColor = Color(0xE0631E6D),
            badgeBorderColor = Color(0xFFC5D8FF),
            badgeTextColor = Color(0xFFF0F5FF)
        )
        CelestialMode.ECLIPSE -> FanCoverFramePalette(
            pinkTopBar = commonPinkTop,
            pinkWingPrimary = commonPinkWing,
            pinkWingHighlight = commonPinkWingHighlight,
            pinkBannerTop = commonBannerTop,
            pinkBannerBottom = commonBannerBottom,
            pinkOuterRim = commonPinkOuterRim,
            // Eclipse theme: pale twilight-pearl infused with warm eclipse corona gold
            swirlPrimary = Color(0xFFF5E7FF),
            swirlSecondary = Color(0xFFFFDB87),
            swirlEdgeStroke = Color(0xFFFFCF5C),
            bannerDividerStroke = Color(0xFFFFD878),
            bottomScallopColor = Color(0xFFF2DEFF),
            titleTextColor = Color(0xFFFFFFFF),
            titleShadowColor = Color(0xCC3B0C45),
            subtextColor = Color(0xFFFFE59E),
            badgeBgColor = Color(0xE0742073),
            badgeBorderColor = Color(0xFFFFD966),
            badgeTextColor = Color(0xFFFFF3C9)
        )
    }
}

@Composable
fun EpisodeFanCoverCard(
    entry: SealPlaylistEntry,
    downloadState: EpisodeDownloadUiState,
    watchProgress: EpisodeWatchProgress = EpisodeWatchProgress(),
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    cardCenterRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onPlayClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onCancelDownloadClick: () -> Unit,
    onToggleWatchedClick: () -> Unit = {},
    onBoundsChanged: (cardBounds: Rect, thumbnailCenter: Offset) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.968f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fan_cover_episode_scale"
    )
    val palette = remember(themeSpec.mode) { fanCoverPaletteFor(themeSpec.mode) }
    val cardShape = RoundedCornerShape(20.dp)
    var artHeightPx by remember { mutableStateOf(0f) }
    var cardBoundsRoot by remember { mutableStateOf(Rect.Zero) }
    var thumbnailCenterRoot by remember { mutableStateOf(Offset.Zero) }

    val cardClickAction: () -> Unit = when (downloadState) {
        is EpisodeDownloadUiState.Downloaded -> onPlayClick
        is EpisodeDownloadUiState.NotDownloaded,
        is EpisodeDownloadUiState.Error -> onDownloadClick
        is EpisodeDownloadUiState.Queued,
        is EpisodeDownloadUiState.Downloading -> ({})
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                val nextBounds = Rect(
                    left = pos.x,
                    top = pos.y,
                    right = pos.x + coords.size.width.toFloat(),
                    bottom = pos.y + coords.size.height.toFloat()
                )
                cardBoundsRoot = nextBounds
                val thumbCenter = if (thumbnailCenterRoot != Offset.Zero) {
                    thumbnailCenterRoot
                } else {
                    Offset(
                        x = nextBounds.center.x,
                        y = nextBounds.top + (artHeightPx.takeIf { it > 1f } ?: (nextBounds.height * 0.72f)) * 0.5f
                    )
                }
                onBoundsChanged(nextBounds, thumbCenter)
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .softAmbientBacklight(
                mode = themeSpec.mode,
                intensity = 0.56f * (1f - themeSpec.solarBacklightIntensity),
                pulse = glowPulse,
                cornerRadius = 20.dp
            )
            .proceduralEclipseLighting(
                intensity = themeSpec.solarBacklightIntensity * 0.92f,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = cardCenterRoot,
                timeSec = timeSec,
                cornerRadius = 20.dp
            )
            .shadow(
                elevation = 12.dp,
                shape = cardShape,
                ambientColor = palette.pinkBannerBottom,
                spotColor = palette.swirlEdgeStroke
            )
            .clip(cardShape)
            .background(palette.pinkBannerBottom)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.swirlPrimary),
                onClick = cardClickAction
            )
    ) {
        // 1. Background Banner Plate & Top Bar behind artwork + title text
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val bannerTopY = if (artHeightPx > 1f && artHeightPx < h) artHeightPx else h * 0.72f
            val topBarH = 5.5.dp.toPx().coerceAtMost(h * 0.04f)
            val cornerLiftY = 7.dp.toPx()

            val bannerPath = Path().apply {
                moveTo(0f, bannerTopY - cornerLiftY)
                lineTo(w * 0.105f, bannerTopY)
                lineTo(w * 0.895f, bannerTopY)
                lineTo(w, bannerTopY - cornerLiftY)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = bannerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.pinkBannerTop, palette.pinkBannerBottom),
                    startY = bannerTopY - cornerLiftY,
                    endY = h
                )
            )

            val topBarPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, topBarH)
                lineTo(0f, topBarH)
                close()
            }
            drawPath(path = topBarPath, color = palette.pinkTopBar)
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            // 16:9 Artwork Stage (centered behind the translucent side ribbon curtains)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .onGloballyPositioned { coords ->
                        artHeightPx = coords.size.height.toFloat()
                        val pos = coords.positionInRoot()
                        val thumbCenter = Offset(
                            x = pos.x + coords.size.width / 2f,
                            y = pos.y + coords.size.height / 2f
                        )
                        thumbnailCenterRoot = thumbCenter
                        if (cardBoundsRoot != Rect.Zero) {
                            onBoundsChanged(cardBoundsRoot, thumbCenter)
                        }
                    }
                    .background(
                        Brush.linearGradient(
                            listOf(
                                themeSpec.skyStop1,
                                palette.pinkBannerBottom.copy(alpha = 0.9f)
                            )
                        )
                    )
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(entry.thumbnailUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = stringResource(
                        R.string.cd_episode_thumbnail,
                        entry.index,
                        entry.title
                    ),
                    contentScale = ContentScale.Crop,
                    loading = {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            themeSpec.skyStop1.copy(alpha = 0.90f),
                                            themeSpec.skyStop2.copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        ) {
                            CircularProgressIndicator(
                                color = palette.swirlEdgeStroke,
                                strokeWidth = 2.6.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    },
                    error = {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            themeSpec.skyStop1.copy(alpha = 0.90f),
                                            palette.pinkBannerBottom.copy(alpha = 0.85f)
                                        )
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = CelestialIcons.Movie,
                                contentDescription = null,
                                tint = palette.swirlPrimary.copy(alpha = 0.88f),
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Soft bottom vignette on artwork so the slanted magenta banner transition pops
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.42f)
                                )
                            )
                        )
                )

                // Episode badge positioned inside the central window clear of the top-left swirl curl
                Surface(
                    color = palette.badgeBgColor,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.1.dp, palette.badgeBorderColor.copy(alpha = 0.90f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 42.dp, top = 11.dp)
                ) {
                    Text(
                        text = stringResource(R.string.playlist_episode_badge, entry.index),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.badgeTextColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Interactive 48.dp touch-target Download / Cancel / Play button clear of the top-right swirl curl
                val isDownloadingOrQueued = downloadState is EpisodeDownloadUiState.Downloading ||
                    downloadState is EpisodeDownloadUiState.Queued
                val actionButtonTag = when {
                    downloadState is EpisodeDownloadUiState.Downloaded -> "episode_play_button_${entry.index}"
                    isDownloadingOrQueued -> "episode_cancel_download_button_${entry.index}"
                    else -> "episode_download_button_${entry.index}"
                }
                val actionOnClick = when {
                    downloadState is EpisodeDownloadUiState.Downloaded -> onPlayClick
                    isDownloadingOrQueued -> onCancelDownloadClick
                    else -> onDownloadClick
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 34.dp, top = 2.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = palette.swirlPrimary, bounded = false),
                            onClick = actionOnClick
                        )
                        .testTag(actionButtonTag)
                ) {
                    Surface(
                        color = if (downloadState is EpisodeDownloadUiState.Downloaded) {
                            palette.pinkBannerTop.copy(alpha = 0.92f)
                        } else {
                            Color.Black.copy(alpha = 0.64f)
                        },
                        shape = CircleShape,
                        border = BorderStroke(
                            width = 1.3.dp,
                            color = if (downloadState is EpisodeDownloadUiState.Downloaded) {
                                palette.badgeBorderColor
                            } else {
                                palette.swirlEdgeStroke.copy(alpha = 0.90f)
                            }
                        ),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when (downloadState) {
                                is EpisodeDownloadUiState.Downloaded -> Icon(
                                    imageVector = CelestialIcons.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_episode, entry.index),
                                    tint = palette.swirlPrimary,
                                    modifier = Modifier.size(20.dp)
                                )

                                is EpisodeDownloadUiState.Queued -> CircularProgressIndicator(
                                    color = palette.swirlEdgeStroke,
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(18.dp)
                                )

                                is EpisodeDownloadUiState.Downloading -> {
                                    val progressFraction = (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
                                    if (progressFraction > 0.01f) {
                                        CircularProgressIndicator(
                                            progress = { progressFraction },
                                            color = palette.swirlEdgeStroke,
                                            trackColor = Color.White.copy(alpha = 0.22f),
                                            strokeWidth = 2.4.dp,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    } else {
                                        CircularProgressIndicator(
                                            color = palette.swirlEdgeStroke,
                                            strokeWidth = 2.2.dp,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = CelestialIcons.Close,
                                        contentDescription = stringResource(R.string.cd_cancel_download, entry.index),
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                is EpisodeDownloadUiState.Error -> Icon(
                                    imageVector = CelestialIcons.Refresh,
                                    contentDescription = stringResource(R.string.cd_download_episode, entry.index),
                                    tint = palette.swirlPrimary,
                                    modifier = Modifier.size(18.dp)
                                )

                                is EpisodeDownloadUiState.NotDownloaded -> Icon(
                                    imageVector = CelestialIcons.Download,
                                    contentDescription = stringResource(R.string.cd_download_episode, entry.index),
                                    tint = palette.swirlPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Download status pill at bottom-left clear of the lower swirl horn
                val statusPillText = when (downloadState) {
                    is EpisodeDownloadUiState.Downloaded -> stringResource(R.string.episode_downloaded_badge)
                    is EpisodeDownloadUiState.Queued -> stringResource(R.string.episode_queued_badge)
                    is EpisodeDownloadUiState.Downloading -> stringResource(
                        R.string.episode_downloading_percent,
                        downloadState.progressPercent.roundToInt().coerceIn(0, 100)
                    )
                    is EpisodeDownloadUiState.Error -> stringResource(R.string.episode_error_badge)
                    is EpisodeDownloadUiState.NotDownloaded -> null
                }
                if (statusPillText != null) {
                    Surface(
                        color = if (downloadState is EpisodeDownloadUiState.Downloaded) {
                            palette.badgeBgColor
                        } else {
                            Color.Black.copy(alpha = 0.78f)
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            0.9.dp,
                            if (downloadState is EpisodeDownloadUiState.Downloaded) {
                                palette.badgeBorderColor
                            } else {
                                palette.swirlEdgeStroke.copy(alpha = 0.72f)
                            }
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 46.dp, bottom = 10.dp)
                            .testTag("episode_status_pill_${entry.index}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            if (downloadState is EpisodeDownloadUiState.Downloaded) {
                                Icon(
                                    imageVector = CelestialIcons.Check,
                                    contentDescription = null,
                                    tint = palette.badgeTextColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = statusPillText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.5.sp
                                ),
                                color = palette.badgeTextColor
                            )
                        }
                    }
                }

                // Duration pill at bottom-right of thumbnail clear of the lower swirl horn
                val durationText = entry.durationSec?.let { formatFanCoverDuration(it) }
                if (durationText != null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.9.dp, palette.swirlEdgeStroke.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 46.dp, bottom = 10.dp)
                    ) {
                        Text(
                            text = durationText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                if (downloadState is EpisodeDownloadUiState.Downloading) {
                    val progressFraction = (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
                    if (progressFraction > 0.01f) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = palette.swirlEdgeStroke,
                            trackColor = Color.Black.copy(alpha = 0.45f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(3.5.dp)
                        )
                    } else {
                        LinearProgressIndicator(
                            color = palette.swirlEdgeStroke,
                            trackColor = Color.Black.copy(alpha = 0.45f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(3.5.dp)
                        )
                    }
                } else if (watchProgress.isInProgress) {
                    val watchedFraction = watchProgress.progressFraction.coerceIn(0.03f, 1f)
                    LinearProgressIndicator(
                        progress = { watchedFraction },
                        color = palette.swirlEdgeStroke,
                        trackColor = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp)
                            .testTag("episode_resume_bar_${entry.index}")
                    )
                } else if (watchProgress.isWatched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(palette.badgeBorderColor.copy(alpha = 0.90f))
                    )
                }
            }

            // Bottom Banner Content Area (title + uploader + watched/resume status & toggle selector)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp)
                    .padding(start = 26.dp, end = 26.dp, top = 10.dp, bottom = 10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            lineHeight = 19.5.sp,
                            letterSpacing = 0.35.sp,
                            shadow = Shadow(
                                color = palette.titleShadowColor,
                                offset = Offset(0f, 3f),
                                blurRadius = 6f
                            )
                        ),
                        color = palette.titleTextColor,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val uploaderName = entry.uploader
                    if (!uploaderName.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = uploaderName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                letterSpacing = 0.4.sp
                            ),
                            color = palette.subtextColor.copy(alpha = 0.90f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Watch Status Indicator & Interactive Watched Selector Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        when {
                            watchProgress.isWatched -> {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        palette.badgeBorderColor.copy(alpha = 0.85f)
                                    ),
                                    modifier = Modifier.testTag("episode_watched_badge_${entry.index}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = CelestialIcons.Visibility,
                                            contentDescription = null,
                                            tint = palette.badgeBorderColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.episode_watched_badge),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 10.5.sp
                                            ),
                                            color = palette.badgeTextColor
                                        )
                                    }
                                }
                            }

                            watchProgress.isInProgress -> {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.36f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        palette.swirlEdgeStroke.copy(alpha = 0.85f)
                                    ),
                                    modifier = Modifier.testTag("episode_resume_badge_${entry.index}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = CelestialIcons.Schedule,
                                            contentDescription = null,
                                            tint = palette.swirlEdgeStroke,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.episode_in_progress_resume,
                                                formatFanCoverDurationMs(watchProgress.positionMs)
                                            ),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 10.5.sp
                                            ),
                                            color = palette.badgeTextColor
                                        )
                                    }
                                }
                            }

                            else -> {
                                Text(
                                    text = stringResource(R.string.episode_unwatched_label),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    color = palette.subtextColor.copy(alpha = 0.78f),
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }

                        val toggleShape = RoundedCornerShape(12.dp)
                        val toggleCd = stringResource(R.string.cd_toggle_watched, entry.index)
                        Box(
                            contentAlignment = Alignment.CenterEnd,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(toggleShape)
                                .semantics {
                                    contentDescription = toggleCd
                                    role = Role.Switch
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = palette.swirlPrimary),
                                    onClick = onToggleWatchedClick
                                )
                                .testTag("episode_watched_toggle_${entry.index}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(toggleShape)
                                    .background(
                                        if (watchProgress.isWatched) {
                                            palette.badgeBorderColor.copy(alpha = 0.24f)
                                        } else {
                                            Color.Black.copy(alpha = 0.26f)
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (watchProgress.isWatched) {
                                            palette.badgeBorderColor
                                        } else {
                                            palette.swirlPrimary.copy(alpha = 0.45f)
                                        },
                                        shape = toggleShape
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = if (watchProgress.isWatched) {
                                        CelestialIcons.Check
                                    } else {
                                        CelestialIcons.Visibility
                                    },
                                    contentDescription = null,
                                    tint = if (watchProgress.isWatched) {
                                        palette.badgeBorderColor
                                    } else {
                                        palette.swirlPrimary.copy(alpha = 0.88f)
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (watchProgress.isWatched) {
                                            R.string.episode_action_watched_done
                                        } else {
                                            R.string.episode_action_mark_watched
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp
                                    ),
                                    color = palette.badgeTextColor
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Foreground Fan-Cover Curtains, Curls, Divider Sheen & Bottom Scallops
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val bannerTopY = if (artHeightPx > 1f && artHeightPx < h) artHeightPx else h * 0.72f
            val topBarH = 5.5.dp.toPx().coerceAtMost(h * 0.04f)
            val cornerLiftY = 7.dp.toPx()
            val shimmer = 0.88f + 0.12f * sin(timeSec * 1.9f * PI.toFloat())

            // Symmetrical Left & Right Side Curtains (Pink Base + Theme-Reactive Swirls & Curls)
            drawSideFanFrame(
                isRightSide = false,
                w = w,
                bannerTopY = bannerTopY,
                topBarH = topBarH,
                cornerLiftY = cornerLiftY,
                shimmer = shimmer,
                palette = palette
            )
            drawSideFanFrame(
                isRightSide = true,
                w = w,
                bannerTopY = bannerTopY,
                topBarH = topBarH,
                cornerLiftY = cornerLiftY,
                shimmer = shimmer,
                palette = palette
            )

            // Crisp Rim Line Separating Artwork & Bottom Banner (adapts to theme)
            val dividerPath = Path().apply {
                moveTo(0f, bannerTopY - cornerLiftY)
                lineTo(w * 0.105f, bannerTopY)
                lineTo(w * 0.895f, bannerTopY)
                lineTo(w, bannerTopY - cornerLiftY)
            }
            drawPath(
                path = dividerPath,
                color = palette.bannerDividerStroke.copy(alpha = 0.84f * shimmer),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Bottom Corner Cloud-Like Scalloped Flourishes (White/Gold/Silver per theme!)
            drawBottomScallops(
                isRightSide = false,
                w = w,
                h = h,
                shimmer = shimmer,
                palette = palette
            )
            drawBottomScallops(
                isRightSide = true,
                w = w,
                h = h,
                shimmer = shimmer,
                palette = palette
            )
        }

        // Crisp outer signature pink frame outline
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 1.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            palette.pinkOuterRim.copy(alpha = 0.92f),
                            palette.swirlEdgeStroke.copy(alpha = 0.72f),
                            palette.pinkOuterRim.copy(alpha = 0.95f)
                        )
                    ),
                    shape = cardShape
                )
        )
    }
}

private fun DrawScope.drawSideFanFrame(
    isRightSide: Boolean,
    w: Float,
    bannerTopY: Float,
    topBarH: Float,
    cornerLiftY: Float,
    shimmer: Float,
    palette: FanCoverFramePalette
) {
    fun px(fracFromEdge: Float): Float = if (isRightSide) w * (1f - fracFromEdge) else w * fracFromEdge

    // A. Solid Pink-Magenta Outer Corner Wing & Side Curtain Body
    val pinkWingPath = Path().apply {
        moveTo(px(0f), 0f)
        lineTo(px(0.135f), 0f)
        cubicTo(
            px(0.088f), bannerTopY * 0.14f,
            px(0.045f), bannerTopY * 0.24f,
            px(0.026f), bannerTopY * 0.36f
        )
        cubicTo(
            px(0.015f), bannerTopY * 0.56f,
            px(0.032f), bannerTopY * 0.78f,
            px(0.085f), bannerTopY - 2f
        )
        lineTo(px(0f), bannerTopY - cornerLiftY + 2f)
        close()
    }
    drawPath(
        path = pinkWingPath,
        brush = Brush.verticalGradient(
            colors = listOf(palette.pinkTopBar, palette.pinkWingPrimary),
            startY = 0f,
            endY = bannerTopY
        )
    )

    // B. Outer Translucent Theme-Reactive Curtain Ribbon
    val outerRibbonPath = Path().apply {
        moveTo(px(0.088f), topBarH)
        cubicTo(
            px(0.056f), bannerTopY * 0.18f,
            px(0.042f), bannerTopY * 0.34f,
            px(0.058f), bannerTopY * 0.56f
        )
        cubicTo(
            px(0.072f), bannerTopY * 0.72f,
            px(0.095f), bannerTopY * 0.88f,
            px(0.118f), bannerTopY
        )
        lineTo(px(0.070f), bannerTopY)
        cubicTo(
            px(0.046f), bannerTopY * 0.82f,
            px(0.020f), bannerTopY * 0.62f,
            px(0.024f), bannerTopY * 0.38f
        )
        cubicTo(
            px(0.032f), bannerTopY * 0.20f,
            px(0.058f), bannerTopY * 0.08f,
            px(0.072f), topBarH
        )
        close()
    }
    drawPath(
        path = outerRibbonPath,
        color = palette.swirlSecondary.copy(alpha = 0.54f * shimmer)
    )

    // C. Signature Sweeping Inner Pearlescent Curtain + Pointed Decorative Horn Flourish
    val innerSweepPath = Path().apply {
        moveTo(px(0.022f), bannerTopY * 0.24f)
        cubicTo(
            px(0.068f), bannerTopY * 0.42f,
            px(0.092f), bannerTopY * 0.60f,
            px(0.082f), bannerTopY * 0.77f
        )
        // Sharp decorative upturned tip (matching the fan cover lower-corner horn flourish)
        cubicTo(
            px(0.098f), bannerTopY * 0.73f,
            px(0.112f), bannerTopY * 0.69f,
            px(0.122f), bannerTopY * 0.66f
        )
        cubicTo(
            px(0.114f), bannerTopY * 0.79f,
            px(0.112f), bannerTopY * 0.90f,
            px(0.138f), bannerTopY
        )
        lineTo(px(0.086f), bannerTopY)
        cubicTo(
            px(0.058f), bannerTopY * 0.86f,
            px(0.042f), bannerTopY * 0.66f,
            px(0.024f), bannerTopY * 0.48f
        )
        cubicTo(
            px(0.016f), bannerTopY * 0.36f,
            px(0.018f), bannerTopY * 0.29f,
            px(0.022f), bannerTopY * 0.24f
        )
        close()
    }
    drawPath(
        path = innerSweepPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                palette.swirlPrimary.copy(alpha = 0.46f * shimmer),
                palette.swirlPrimary.copy(alpha = 0.72f * shimmer)
            ),
            startY = bannerTopY * 0.24f,
            endY = bannerTopY
        )
    )
    drawPath(
        path = innerSweepPath,
        color = palette.swirlEdgeStroke.copy(alpha = 0.72f * shimmer),
        style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // D. Signature Top Corner Spiral Curl (matching top-left & top-right curled scrolls)
    val curlPath = Path().apply {
        moveTo(px(0.032f), topBarH + 2f)
        cubicTo(
            px(0.008f), bannerTopY * 0.14f,
            px(0.038f), bannerTopY * 0.27f,
            px(0.072f), bannerTopY * 0.20f
        )
        cubicTo(
            px(0.092f), bannerTopY * 0.15f,
            px(0.082f), bannerTopY * 0.08f,
            px(0.060f), bannerTopY * 0.10f
        )
    }
    drawPath(
        path = curlPath,
        color = palette.pinkWingHighlight.copy(alpha = 0.50f),
        style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = curlPath,
        color = palette.swirlPrimary.copy(alpha = 0.92f * shimmer),
        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawBottomScallops(
    isRightSide: Boolean,
    w: Float,
    h: Float,
    shimmer: Float,
    palette: FanCoverFramePalette
) {
    fun px(fracFromEdge: Float): Float = if (isRightSide) w * (1f - fracFromEdge) else w * fracFromEdge

    val arcH = 6.5.dp.toPx().coerceAtMost(h * 0.036f)
    val scallopPath = Path().apply {
        moveTo(px(0f), h)
        lineTo(px(0f), h - arcH * 1.15f)
        quadraticTo(px(0.055f), h - arcH * 1.45f, px(0.105f), h - arcH * 0.35f)
        quadraticTo(px(0.155f), h - arcH * 1.0f, px(0.205f), h)
        close()
    }
    drawPath(
        path = scallopPath,
        color = palette.bottomScallopColor.copy(alpha = 0.88f * shimmer)
    )
    drawPath(
        path = scallopPath,
        color = palette.pinkOuterRim.copy(alpha = 0.80f),
        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun formatFanCoverDuration(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun formatFanCoverDurationMs(positionMs: Long): String {
    return formatFanCoverDuration((positionMs.coerceAtLeast(0L) / 1000L).toInt())
}
