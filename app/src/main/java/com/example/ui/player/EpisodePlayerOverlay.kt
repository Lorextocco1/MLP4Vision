package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.seal.SealPlaylistEntry
import com.example.ui.components.CelestialIcons
import com.example.ui.components.proceduralEclipseLighting
import com.example.ui.components.softAmbientBacklight
import com.example.ui.theme.CelestialThemeSpec

enum class PlayerHudFeedbackKind {
    VOLUME,
    BRIGHTNESS,
    SEEK_BACK,
    SEEK_FORWARD
}

data class PlayerHudFeedback(
    val kind: PlayerHudFeedbackKind,
    val levelFraction: Float = 0f,
    val eventId: Long = 0L
)

@Composable
fun EpisodePlayerOverlay(
    uiState: EpisodePlayerUiState,
    controlsVisible: Boolean,
    drawerOpen: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    resumedNoticeMs: Long? = null,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onBack: () -> Unit,
    onToggleDrawer: () -> Unit,
    onCloseDrawer: () -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onToggleCurrentWatched: () -> Unit = {},
    onSeekTo: (Long) -> Unit,
    onInteraction: () -> Unit,
    onBackButtonBoundsChanged: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val episode = uiState.currentEpisode

    Box(modifier = modifier.fillMaxSize()) {
        // Controls scrim + top/center/bottom HUD
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top & bottom subtle themed scrims for crisp legibility over video
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.68f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(156.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.76f)
                                )
                            )
                        )
                )

                // Top Bar: Back (left), Episode badge/title (center), Mini-Tendina toggle (right)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    ThemedCircleControlButton(
                        icon = CelestialIcons.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close_player),
                        themeSpec = themeSpec,
                        lightSourceRoot = lightSourceRoot,
                        timeSec = timeSec,
                        glowPulse = glowPulse,
                        onClick = onBack,
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                if (coords.size.width > 0 && coords.size.height > 0) {
                                    onBackButtonBoundsChanged(
                                        Rect(
                                            left = pos.x,
                                            top = pos.y,
                                            right = pos.x + coords.size.width.toFloat(),
                                            bottom = pos.y + coords.size.height.toFloat()
                                        )
                                    )
                                }
                            }
                            .testTag("player_back_button")
                    )

                    val pillShape = RoundedCornerShape(20.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(pillShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        themeSpec.surfaceElevatedColor.copy(alpha = 0.88f),
                                        themeSpec.surfaceColor.copy(alpha = 0.84f)
                                    )
                                )
                            )
                            .border(
                                width = 1.1.dp,
                                color = themeSpec.surfaceBorderColor.copy(alpha = 0.68f),
                                shape = pillShape
                            )
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = "S${uiState.seasonNumber} · EP ${episode.index}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp
                            ),
                            color = themeSpec.accentColor
                        )
                        Text(
                            text = episode.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp
                            ),
                            color = themeSpec.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val currentWatched = uiState.currentWatchProgress.isWatched
                    ThemedCircleControlButton(
                        icon = if (currentWatched) CelestialIcons.Check else CelestialIcons.Visibility,
                        contentDescription = stringResource(R.string.cd_player_toggle_watched),
                        themeSpec = themeSpec,
                        lightSourceRoot = lightSourceRoot,
                        timeSec = timeSec,
                        glowPulse = glowPulse,
                        highlighted = currentWatched,
                        onClick = {
                            onInteraction()
                            onToggleCurrentWatched()
                        },
                        modifier = Modifier.testTag("player_watched_toggle_button")
                    )

                    ThemedCircleControlButton(
                        icon = CelestialIcons.PlaylistPlay,
                        contentDescription = stringResource(R.string.cd_episodes_drawer),
                        themeSpec = themeSpec,
                        lightSourceRoot = lightSourceRoot,
                        timeSec = timeSec,
                        glowPulse = glowPulse,
                        highlighted = drawerOpen,
                        onClick = {
                            onInteraction()
                            onToggleDrawer()
                        },
                        modifier = Modifier.testTag("player_episodes_drawer_button")
                    )
                }

                // Center Controls: Previous Episode | Play/Pause | Next Episode
                if (uiState.streamState is PlayerStreamState.Ready) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        ThemedCircleControlButton(
                            icon = CelestialIcons.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous_episode),
                            themeSpec = themeSpec,
                            lightSourceRoot = lightSourceRoot,
                            timeSec = timeSec,
                            glowPulse = glowPulse,
                            enabled = uiState.hasPrevious,
                            iconSizeDp = 28,
                            onClick = {
                                onInteraction()
                                onPreviousEpisode()
                            },
                            modifier = Modifier.testTag("player_prev_episode_button")
                        )

                        ThemedPlayPauseHeroButton(
                            isPlaying = isPlaying,
                            themeSpec = themeSpec,
                            lightSourceRoot = lightSourceRoot,
                            timeSec = timeSec,
                            glowPulse = glowPulse,
                            onClick = {
                                onInteraction()
                                onTogglePlayPause()
                            },
                            modifier = Modifier.testTag("player_play_pause_button")
                        )

                        ThemedCircleControlButton(
                            icon = CelestialIcons.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_episode),
                            themeSpec = themeSpec,
                            lightSourceRoot = lightSourceRoot,
                            timeSec = timeSec,
                            glowPulse = glowPulse,
                            enabled = uiState.hasNext,
                            iconSizeDp = 28,
                            onClick = {
                                onInteraction()
                                onNextEpisode()
                            },
                            modifier = Modifier.testTag("player_next_episode_button")
                        )
                    }
                }

                // Bottom Minimal Timeline Bar (no advanced options)
                if (uiState.streamState is PlayerStreamState.Ready) {
                    PlayerTimelineBar(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        themeSpec = themeSpec,
                        onSeekTo = { targetMs ->
                            onInteraction()
                            onSeekTo(targetMs)
                        },
                        onInteraction = onInteraction,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = resumedNoticeMs != null && !drawerOpen,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(top = 74.dp)
        ) {
            val ms = resumedNoticeMs ?: 0L
            val pillShape = RoundedCornerShape(16.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(pillShape)
                    .background(themeSpec.surfaceColor.copy(alpha = 0.90f))
                    .border(1.1.dp, themeSpec.accentColor.copy(alpha = 0.80f), pillShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("player_resumed_notice")
            ) {
                Icon(
                    imageVector = CelestialIcons.Schedule,
                    contentDescription = null,
                    tint = themeSpec.accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.player_resumed_toast, formatPlaybackTime(ms)),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = themeSpec.onSurfaceColor
                )
            }
        }

        // Top-right mini-tendina for jumping directly to any episode in the season
        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top) +
                scaleIn(initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 0f)),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top) +
                scaleOut(targetScale = 0.92f, transformOrigin = TransformOrigin(1f, 0f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(top = 68.dp, end = 16.dp)
        ) {
            EpisodeMiniDrawer(
                seasonNumber = uiState.seasonNumber,
                episodes = uiState.episodes,
                episodeDownloads = uiState.episodeDownloads,
                watchProgress = uiState.watchProgress,
                currentEpisodeIndex = uiState.currentEpisodeIndex,
                themeSpec = themeSpec,
                lightSourceRoot = lightSourceRoot,
                timeSec = timeSec,
                glowPulse = glowPulse,
                onSelectEpisode = { index ->
                    onSelectEpisode(index)
                    onCloseDrawer()
                },
                modifier = Modifier.testTag("player_episodes_drawer")
            )
        }
    }
}

@Composable
fun GestureFeedbackOverlay(
    feedback: PlayerHudFeedback?,
    themeSpec: CelestialThemeSpec,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        val active = feedback
        if (active != null) {
            when (active.kind) {
                PlayerHudFeedbackKind.SEEK_BACK -> {
                    SeekBurstBadge(
                        icon = CelestialIcons.FastRewind,
                        label = stringResource(R.string.player_seek_back_5),
                        themeSpec = themeSpec,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 36.dp)
                    )
                }

                PlayerHudFeedbackKind.SEEK_FORWARD -> {
                    SeekBurstBadge(
                        icon = CelestialIcons.FastForward,
                        label = stringResource(R.string.player_seek_forward_5),
                        themeSpec = themeSpec,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 36.dp)
                    )
                }

                PlayerHudFeedbackKind.VOLUME -> {
                    val icon = if (active.levelFraction <= 0.01f) {
                        CelestialIcons.VolumeOff
                    } else {
                        CelestialIcons.VolumeUp
                    }
                    MeterHudPill(
                        icon = icon,
                        label = stringResource(R.string.player_volume_label),
                        fraction = active.levelFraction,
                        themeSpec = themeSpec,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 128.dp)
                    )
                }

                PlayerHudFeedbackKind.BRIGHTNESS -> {
                    MeterHudPill(
                        icon = CelestialIcons.BrightnessHigh,
                        label = stringResource(R.string.player_brightness_label),
                        fraction = active.levelFraction,
                        themeSpec = themeSpec,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 128.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekBurstBadge(
    icon: ImageVector,
    label: String,
    themeSpec: CelestialThemeSpec,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .background(themeSpec.surfaceColor.copy(alpha = 0.88f))
            .border(1.3.dp, themeSpec.accentColor.copy(alpha = 0.78f), shape)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = themeSpec.accentColor,
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            ),
            color = themeSpec.onSurfaceColor
        )
    }
}

@Composable
private fun MeterHudPill(
    icon: ImageVector,
    label: String,
    fraction: Float,
    themeSpec: CelestialThemeSpec,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val percent = (clamped * 100f).toInt()
    val shape = RoundedCornerShape(20.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(min = 172.dp, max = 220.dp)
            .clip(shape)
            .background(themeSpec.surfaceColor.copy(alpha = 0.90f))
            .border(1.2.dp, themeSpec.surfaceBorderColor.copy(alpha = 0.75f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = themeSpec.accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "$label · $percent%",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = themeSpec.onSurfaceColor
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { clamped },
            color = themeSpec.accentColor,
            trackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.28f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun PlayerTimelineBar(
    positionMs: Long,
    durationMs: Long,
    themeSpec: CelestialThemeSpec,
    onSeekTo: (Long) -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val activeFraction = if (isDragging) {
        dragFraction
    } else {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val displayedPositionMs = if (isDragging) {
        (dragFraction * safeDuration).toLong()
    } else {
        positionMs.coerceAtLeast(0L)
    }

    val barShape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(barShape)
            .background(themeSpec.surfaceColor.copy(alpha = 0.78f))
            .border(
                width = 1.dp,
                color = themeSpec.surfaceBorderColor.copy(alpha = 0.55f),
                shape = barShape
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Slider(
            value = activeFraction,
            onValueChange = { next ->
                isDragging = true
                dragFraction = next.coerceIn(0f, 1f)
                onInteraction()
            },
            onValueChangeFinished = {
                val targetMs = (dragFraction * safeDuration).toLong()
                isDragging = false
                onSeekTo(targetMs)
            },
            colors = SliderDefaults.colors(
                thumbColor = themeSpec.accentColor,
                activeTrackColor = themeSpec.accentColor,
                inactiveTrackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.30f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_timeline_slider")
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = formatPlaybackTime(displayedPositionMs),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = themeSpec.onSurfaceColor
            )
            Text(
                text = formatPlaybackTime(durationMs),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = themeSpec.hintTextColor
            )
        }
    }
}

@Composable
private fun EpisodeMiniDrawer(
    seasonNumber: Int,
    episodes: List<SealPlaylistEntry>,
    episodeDownloads: Map<Int, com.example.ui.season.EpisodeDownloadUiState>,
    watchProgress: Map<Int, EpisodeWatchProgress>,
    currentEpisodeIndex: Int,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onSelectEpisode: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var centerRoot by remember { mutableStateOf(Offset.Zero) }
    val drawerShape = RoundedCornerShape(22.dp)
    val listState = rememberLazyListState()

    LaunchedEffect(currentEpisodeIndex) {
        if (currentEpisodeIndex in episodes.indices) {
            listState.scrollToItem((currentEpisodeIndex - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .widthIn(min = 250.dp, max = 310.dp)
            .heightIn(max = 360.dp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                centerRoot = Offset(
                    pos.x + coords.size.width / 2f,
                    pos.y + coords.size.height / 2f
                )
            }
            .softAmbientBacklight(
                mode = themeSpec.mode,
                intensity = 0.65f * (1f - themeSpec.solarBacklightIntensity),
                pulse = glowPulse,
                cornerRadius = 22.dp
            )
            .proceduralEclipseLighting(
                intensity = themeSpec.solarBacklightIntensity,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = centerRoot,
                timeSec = timeSec,
                cornerRadius = 22.dp
            )
            .clip(drawerShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        themeSpec.surfaceElevatedColor.copy(alpha = 0.96f),
                        themeSpec.surfaceColor.copy(alpha = 0.94f)
                    )
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        themeSpec.ctaBorderTopColor,
                        themeSpec.surfaceBorderColor.copy(alpha = 0.72f),
                        themeSpec.ctaBorderBottomColor
                    )
                ),
                shape = drawerShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Text(
            text = stringResource(R.string.player_episodes_drawer_title, seasonNumber),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            ),
            color = themeSpec.accentColor,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(
                items = episodes,
                key = { idx, item -> "${idx}_${item.id}" }
            ) { index, entry ->
                val isSelected = index == currentEpisodeIndex
                val dlState = episodeDownloads[entry.index]
                    ?: com.example.ui.season.EpisodeDownloadUiState.NotDownloaded
                val epWatch = watchProgress[entry.index] ?: EpisodeWatchProgress()
                val rowShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(
                            if (isSelected) {
                                themeSpec.accentColor.copy(alpha = 0.18f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .border(
                            width = if (isSelected) 1.1.dp else 0.7.dp,
                            color = if (isSelected) {
                                themeSpec.accentColor.copy(alpha = 0.72f)
                            } else {
                                themeSpec.surfaceBorderColor.copy(alpha = 0.24f)
                            },
                            shape = rowShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = themeSpec.accentColor),
                            onClick = { onSelectEpisode(index) }
                        )
                        .testTag("drawer_episode_item_${entry.index}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.playlist_episode_badge, entry.index),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            color = if (isSelected) themeSpec.accentColor else themeSpec.hintTextColor
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.5.sp
                                ),
                                color = themeSpec.onSurfaceColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (epWatch.isWatched) {
                                Text(
                                    text = stringResource(R.string.episode_watched_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = themeSpec.accentColor
                                )
                            } else if (epWatch.isInProgress) {
                                Text(
                                    text = stringResource(
                                        R.string.episode_in_progress_resume,
                                        formatPlaybackTime(epWatch.positionMs)
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp
                                    ),
                                    color = themeSpec.accentColor.copy(alpha = 0.88f)
                                )
                            }
                        }
                        when {
                            isSelected -> Icon(
                                imageVector = CelestialIcons.Check,
                                contentDescription = null,
                                tint = themeSpec.accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            epWatch.isWatched -> Icon(
                                imageVector = CelestialIcons.Visibility,
                                contentDescription = null,
                                tint = themeSpec.accentColor.copy(alpha = 0.90f),
                                modifier = Modifier.size(18.dp)
                            )
                            dlState is com.example.ui.season.EpisodeDownloadUiState.Downloaded -> Icon(
                                imageVector = CelestialIcons.PlayArrow,
                                contentDescription = null,
                                tint = themeSpec.accentColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                            dlState is com.example.ui.season.EpisodeDownloadUiState.Downloading ||
                                dlState is com.example.ui.season.EpisodeDownloadUiState.Queued ->
                                androidx.compose.material3.CircularProgressIndicator(
                                    color = themeSpec.accentColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            else -> Icon(
                                imageVector = CelestialIcons.Download,
                                contentDescription = null,
                                tint = themeSpec.hintTextColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (epWatch.isInProgress) {
                        LinearProgressIndicator(
                            progress = { epWatch.progressFraction.coerceIn(0.04f, 1f) },
                            color = themeSpec.accentColor,
                            trackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemedCircleControlButton(
    icon: ImageVector,
    contentDescription: String,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    iconSizeDp: Int = 22
) {
    var centerRoot by remember { mutableStateOf(Offset.Zero) }
    val alphaFactor = if (enabled) 1f else 0.36f
    Surface(
        color = if (highlighted) {
            themeSpec.accentColor.copy(alpha = 0.28f)
        } else {
            themeSpec.surfaceColor.copy(alpha = 0.88f * alphaFactor)
        },
        shape = CircleShape,
        border = BorderStroke(
            width = 1.2.dp,
            color = if (highlighted) {
                themeSpec.accentColor
            } else {
                themeSpec.surfaceBorderColor.copy(alpha = 0.72f * alphaFactor)
            }
        ),
        modifier = modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                centerRoot = Offset(
                    pos.x + coords.size.width / 2f,
                    pos.y + coords.size.height / 2f
                )
            }
            .softAmbientBacklight(
                mode = themeSpec.mode,
                intensity = (if (enabled) 0.50f else 0.15f) * (1f - themeSpec.solarBacklightIntensity),
                pulse = glowPulse,
                cornerRadius = 24.dp
            )
            .proceduralEclipseLighting(
                intensity = if (enabled) themeSpec.solarBacklightIntensity else 0f,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = centerRoot,
                timeSec = timeSec,
                cornerRadius = 24.dp
            )
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = themeSpec.accentColor.copy(alpha = alphaFactor),
                modifier = Modifier.size(iconSizeDp.dp)
            )
        }
    }
}

@Composable
private fun ThemedPlayPauseHeroButton(
    isPlaying: Boolean,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var centerRoot by remember { mutableStateOf(Offset.Zero) }
    Surface(
        color = Color.Transparent,
        shape = CircleShape,
        border = BorderStroke(1.8.dp, themeSpec.ctaBorderTopColor),
        modifier = modifier
            .size(72.dp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                centerRoot = Offset(
                    pos.x + coords.size.width / 2f,
                    pos.y + coords.size.height / 2f
                )
            }
            .softAmbientBacklight(
                mode = themeSpec.mode,
                intensity = 0.78f * (1f - themeSpec.solarBacklightIntensity),
                pulse = glowPulse,
                cornerRadius = 36.dp
            )
            .proceduralEclipseLighting(
                intensity = themeSpec.solarBacklightIntensity,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = centerRoot,
                timeSec = timeSec,
                cornerRadius = 36.dp
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        themeSpec.ctaTopColor.copy(alpha = 0.94f),
                        themeSpec.ctaMidColor.copy(alpha = 0.94f),
                        themeSpec.ctaBottomColor.copy(alpha = 0.94f)
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White),
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = if (isPlaying) CelestialIcons.Pause else CelestialIcons.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

private fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
