package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.ui.theme.CelestialThemeSpec
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun EpisodePlayerScreen(
    uiState: EpisodePlayerUiState,
    playbackController: EpisodePlaybackController,
    isPlaying: Boolean,
    isInPipMode: Boolean,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onSelectEpisode: (Int) -> Unit,
    onPreviousEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onToggleCurrentWatched: () -> Unit = {},
    onDownloadCurrentEpisode: () -> Unit,
    onCancelCurrentDownload: () -> Unit,
    onRetry: () -> Unit,
    onPlayerBoundsChanged: (android.graphics.Rect) -> Unit,
    onBackButtonBoundsChanged: (Rect) -> Unit = {},
    onClosePlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = !isInPipMode) {
        onClosePlayer()
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val density = LocalDensity.current

    var controlsVisible by remember { mutableStateOf(true) }
    var drawerOpen by remember { mutableStateOf(false) }
    var hudFeedback by remember { mutableStateOf<PlayerHudFeedback?>(null) }
    var activeResumeNoticeMs by remember { mutableStateOf<Long?>(null) }
    var lastInteractionToken by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    val originalWindowBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    var currentBrightnessFraction by remember(activity) {
        mutableFloatStateOf(resolveInitialBrightness(context, activity))
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                val attrs = window.attributes
                attrs.screenBrightness = originalWindowBrightness
                window.attributes = attrs
            }
        }
    }

    DisposableEffect(activity, isInPipMode) {
        if (activity == null || isInPipMode) {
            return@DisposableEffect onDispose {}
        }
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val previousOrientation = activity.requestedOrientation
        val previousCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            0
        }

        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attrs
        }
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val attrs = window.attributes
                attrs.layoutInDisplayCutoutMode = previousCutoutMode
                window.attributes = attrs
            }
            activity.requestedOrientation = previousOrientation
        }
    }

    LaunchedEffect(playbackController, uiState.currentEpisodeIndex, uiState.streamState) {
        while (true) {
            val player = playbackController.exoPlayer
            positionMs = player.currentPosition.coerceAtLeast(0L)
            val playerDuration = player.duration
            durationMs = if (playerDuration > 0L) {
                playerDuration
            } else {
                (uiState.currentEpisode.durationSec ?: 0) * 1000L
            }
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, drawerOpen, lastInteractionToken, uiState.streamState) {
        if (controlsVisible && isPlaying && !drawerOpen && uiState.streamState is PlayerStreamState.Ready) {
            delay(3600L)
            controlsVisible = false
        }
    }

    LaunchedEffect(hudFeedback?.eventId) {
        if (hudFeedback != null) {
            delay(900L)
            hudFeedback = null
        }
    }

    LaunchedEffect(uiState.currentEpisodeIndex, uiState.resumedFromMs) {
        val resumedMs = uiState.resumedFromMs
        if (resumedMs != null && resumedMs >= EpisodeWatchProgress.RESUME_THRESHOLD_MS) {
            activeResumeNoticeMs = resumedMs
            delay(3_200L)
            activeResumeNoticeMs = null
        } else {
            activeResumeNoticeMs = null
        }
    }

    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            drawerOpen = false
        }
    }

    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val latestDrawerOpen by rememberUpdatedState(drawerOpen)
    val latestStreamReady by rememberUpdatedState(uiState.streamState is PlayerStreamState.Ready)

    val backdropBrush = if (isInPipMode || uiState.streamState is PlayerStreamState.Ready) {
        Brush.verticalGradient(listOf(Color.Black, Color.Black))
    } else if (themeSpec.isDark) {
        Brush.verticalGradient(
            listOf(
                themeSpec.skyStop0.copy(alpha = 0.96f),
                Color.Black,
                themeSpec.skyStop4.copy(alpha = 0.96f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                themeSpec.skyStop0,
                themeSpec.surfaceColor,
                themeSpec.skyStop4
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropBrush)
    ) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.view_episode_player, null, false) as PlayerView).apply {
                    player = playbackController.exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setKeepContentOnPlayerReset(false)
                }
            },
            update = { playerView ->
                if (playerView.player !== playbackController.exoPlayer) {
                    playerView.player = playbackController.exoPlayer
                }
                playerView.keepScreenOn = isPlaying
            },
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInWindow()
                    onPlayerBoundsChanged(
                        android.graphics.Rect(
                            bounds.left.toInt(),
                            bounds.top.toInt(),
                            bounds.right.toInt(),
                            bounds.bottom.toInt()
                        )
                    )
                }
                .testTag("episode_player_surface")
        )

        if (!isInPipMode) {
            val edgeGuardPx = with(density) { 36.dp.toPx() }
            var dragIsLeftSide by remember { mutableStateOf(true) }
            var dragIgnore by remember { mutableStateOf(false) }
            var dragVolumeFraction by remember { mutableFloatStateOf(0.5f) }
            var dragBrightnessFraction by remember { mutableFloatStateOf(0.5f) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (latestDrawerOpen) {
                                    drawerOpen = false
                                    lastInteractionToken++
                                } else {
                                    controlsVisible = !latestControlsVisible
                                    if (controlsVisible) {
                                        lastInteractionToken++
                                    }
                                }
                            },
                            onDoubleTap = { tapOffset ->
                                if (!latestStreamReady) return@detectTapGestures
                                val isLeftHalf = tapOffset.x < size.width / 2f
                                if (isLeftHalf) {
                                    playbackController.seekBy(-5_000L)
                                    hudFeedback = PlayerHudFeedback(
                                        kind = PlayerHudFeedbackKind.SEEK_BACK,
                                        eventId = System.nanoTime()
                                    )
                                } else {
                                    playbackController.seekBy(5_000L)
                                    hudFeedback = PlayerHudFeedback(
                                        kind = PlayerHudFeedbackKind.SEEK_FORWARD,
                                        eventId = System.nanoTime()
                                    )
                                }
                                positionMs = playbackController.exoPlayer.currentPosition.coerceAtLeast(0L)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { startOffset ->
                                if (startOffset.y < edgeGuardPx || startOffset.y > size.height - edgeGuardPx) {
                                    dragIgnore = true
                                    return@detectVerticalDragGestures
                                }
                                dragIgnore = false
                                dragIsLeftSide = startOffset.x < size.width / 2f
                                if (dragIsLeftSide) {
                                    val maxVol = audioManager
                                        .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        .coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    dragVolumeFraction = curVol.toFloat() / maxVol.toFloat()
                                } else {
                                    dragBrightnessFraction = currentBrightnessFraction
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (dragIgnore) return@detectVerticalDragGestures
                                change.consume()
                                val spanPx = (size.height * 0.65f).coerceAtLeast(200f)
                                val deltaFraction = -dragAmount / spanPx
                                if (dragIsLeftSide) {
                                    dragVolumeFraction = (dragVolumeFraction + deltaFraction).coerceIn(0f, 1f)
                                    val maxVol = audioManager
                                        .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        .coerceAtLeast(1)
                                    val targetStep = (dragVolumeFraction * maxVol)
                                        .roundToInt()
                                        .coerceIn(0, maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                    hudFeedback = PlayerHudFeedback(
                                        kind = PlayerHudFeedbackKind.VOLUME,
                                        levelFraction = dragVolumeFraction,
                                        eventId = System.nanoTime()
                                    )
                                } else {
                                    dragBrightnessFraction =
                                        (dragBrightnessFraction + deltaFraction).coerceIn(0.02f, 1f)
                                    currentBrightnessFraction = dragBrightnessFraction
                                    activity?.window?.let { window ->
                                        val attrs = window.attributes
                                        attrs.screenBrightness = dragBrightnessFraction
                                        window.attributes = attrs
                                    }
                                    hudFeedback = PlayerHudFeedback(
                                        kind = PlayerHudFeedbackKind.BRIGHTNESS,
                                        levelFraction = dragBrightnessFraction,
                                        eventId = System.nanoTime()
                                    )
                                }
                            }
                        )
                    }
            )

            PlayerStreamStatusOverlay(
                streamState = uiState.streamState,
                themeSpec = themeSpec,
                onDownloadCurrentEpisode = onDownloadCurrentEpisode,
                onCancelCurrentDownload = onCancelCurrentDownload,
                onRetry = onRetry,
                modifier = Modifier.align(Alignment.Center)
            )

            GestureFeedbackOverlay(
                feedback = hudFeedback,
                themeSpec = themeSpec
            )

            EpisodePlayerOverlay(
                uiState = uiState,
                controlsVisible = controlsVisible || uiState.streamState !is PlayerStreamState.Ready,
                drawerOpen = drawerOpen,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                resumedNoticeMs = activeResumeNoticeMs,
                themeSpec = themeSpec,
                lightSourceRoot = lightSourceRoot,
                timeSec = timeSec,
                glowPulse = glowPulse,
                onBack = onClosePlayer,
                onToggleDrawer = { drawerOpen = !drawerOpen },
                onCloseDrawer = { drawerOpen = false },
                onSelectEpisode = onSelectEpisode,
                onTogglePlayPause = { playbackController.togglePlayPause() },
                onPreviousEpisode = onPreviousEpisode,
                onNextEpisode = onNextEpisode,
                onToggleCurrentWatched = onToggleCurrentWatched,
                onSeekTo = { targetMs ->
                    playbackController.seekTo(targetMs)
                    positionMs = targetMs
                },
                onInteraction = { lastInteractionToken++ },
                onBackButtonBoundsChanged = onBackButtonBoundsChanged
            )
        }
    }
}

private fun resolveInitialBrightness(context: Context, activity: Activity?): Float {
    val windowValue = activity?.window?.attributes?.screenBrightness ?: -1f
    if (windowValue in 0f..1f) return windowValue.coerceIn(0.02f, 1f)
    val sysInt = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    }.getOrDefault(128)
    return (sysInt / 255f).coerceIn(0.02f, 1f)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
