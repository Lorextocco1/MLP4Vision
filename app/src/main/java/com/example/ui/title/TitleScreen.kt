package com.example.ui.title

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.seal.SealPlaylistEntry
import com.example.ui.audio.MagicChimePlayer
import com.example.ui.components.CelestialAudioToggleButton
import com.example.ui.components.CelestialIcons
import com.example.ui.components.proceduralEclipseLighting
import com.example.ui.components.softAmbientBacklight
import com.example.ui.player.EpisodeClosingTransitionOverlay
import com.example.ui.player.EpisodeOpeningTransitionOverlay
import com.example.ui.player.EpisodePlaybackController
import com.example.ui.player.EpisodePlayerScreen
import com.example.ui.player.EpisodePlayerUiState
import com.example.ui.player.EpisodeWatchProgress
import com.example.ui.season.EpisodeDownloadUiState
import com.example.ui.season.SeasonBatchDownloadState
import com.example.ui.season.SeasonEmblemOpeningOverlay
import com.example.ui.season.SeasonPlaylistClosingOverlay
import com.example.ui.season.SeasonPlaylistScreen
import com.example.ui.season.SeasonPlaylistUiState
import com.example.ui.season.SeasonStyleScreen
import com.example.ui.theme.CelestiaGoldBright
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.CelestialThemeSpec
import com.example.ui.theme.CloudWhite
import com.example.ui.theme.PonyHotPink
import com.example.ui.theme.RoyalLavender
import com.example.ui.theme.resolveAnimatedCelestialThemeSpec
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun TitleScreen(
    celestialMode: CelestialMode,
    destination: HubDestination = HubDestination.Title,
    seasonPlaylists: Map<Int, SeasonPlaylistUiState> = emptyMap(),
    episodeDownloads: Map<Int, Map<Int, EpisodeDownloadUiState>> = emptyMap(),
    episodeWatchProgress: Map<Int, Map<Int, EpisodeWatchProgress>> = emptyMap(),
    seasonBatchDownloads: Map<Int, SeasonBatchDownloadState> = emptyMap(),
    playerUiState: EpisodePlayerUiState? = null,
    playbackController: EpisodePlaybackController? = null,
    isPlayerPlaying: Boolean = false,
    isInPipMode: Boolean = false,
    onCycleCelestialMode: () -> Unit,
    onOpenSeasonHub: () -> Unit = {},
    onReturnToTitle: () -> Unit = {},
    onPreloadSeasonPlaylist: (Int) -> Unit = {},
    onOpenSeasonPlaylist: (Int) -> Unit = {},
    onRefreshSeasonPlaylist: (Int) -> Unit = {},
    onReturnToSeasonsList: () -> Unit = {},
    onDownloadEpisode: (Int, SealPlaylistEntry) -> Unit = { _, _ -> },
    onCancelEpisodeDownload: (Int, Int) -> Unit = { _, _ -> },
    onToggleEpisodeWatched: (Int, Int) -> Unit = { _, _ -> },
    onDownloadEntireSeason: (Int) -> Unit = {},
    onCancelSeasonDownload: (Int) -> Unit = {},
    onOpenEpisodePlayer: (Int, List<SealPlaylistEntry>, Int) -> Unit = { _, _, _ -> },
    onSelectEpisodeInPlayer: (Int) -> Unit = {},
    onPreviousEpisode: () -> Unit = {},
    onNextEpisode: () -> Unit = {},
    onToggleCurrentEpisodeWatched: () -> Unit = {},
    onDownloadCurrentEpisodeInPlayer: () -> Unit = {},
    onCancelCurrentDownloadInPlayer: () -> Unit = {},
    onRetryEpisode: () -> Unit = {},
    onPlayerBoundsChanged: (android.graphics.Rect) -> Unit = {},
    onClosePlayer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val chimePlayer = remember { MagicChimePlayer() }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    var requestedNotifPermission by rememberSaveable { mutableStateOf(false) }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requestedNotifPermission) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestedNotifPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var soundEnabled by remember { mutableStateOf(true) }
    var showTopChrome by remember { mutableStateOf(false) }
    var showLogo by remember { mutableStateOf(false) }
    var showCta by remember { mutableStateOf(false) }
    val mareMoonBitmap = ImageBitmap.imageResource(id = R.drawable.mlp_mare_in_the_moon)

    // Sunrise & Sunset transition state between celestial modes
    var previousMode by remember { mutableStateOf(celestialMode) }
    val celestialTransition = remember { Animatable(1f) }
    var activeCelestialCenter by remember { mutableStateOf(Offset.Zero) }

    // Frame-synchronized theme spec so sky, surfaces, and procedural lighting morph seamlessly
    val liveThemeSpec = resolveAnimatedCelestialThemeSpec(
        previousMode = previousMode,
        targetMode = celestialMode,
        transitionProgress = celestialTransition.value
    )

    var portalDirection by remember { mutableStateOf(PortalTransitionDirection.NONE) }
    var portalTransitionMode by remember { mutableStateOf(celestialMode) }
    val portalProgress = remember { Animatable(0f) }
    var seasonBackCenter by remember { mutableStateOf(Offset.Zero) }
    val isPortalAnimating = portalDirection != PortalTransitionDirection.NONE
    val seasonsListState = rememberLazyListState()
    val seasonEmblemBoundsMap = remember { mutableStateMapOf<Int, Rect>() }
    var openingSeasonNumber by remember { mutableStateOf<Int?>(null) }
    var openingSeasonBounds by remember { mutableStateOf(Rect.Zero) }
    val seasonOpenProgress = remember { Animatable(0f) }
    val isOpeningSeason = openingSeasonNumber != null
    var closingSeasonNumber by remember { mutableStateOf<Int?>(null) }
    var closingTransitionMode by remember { mutableStateOf(celestialMode) }
    var playlistHeaderBounds by remember { mutableStateOf(Rect.Zero) }
    val seasonCloseProgress = remember { Animatable(0f) }
    val isClosingSeason = closingSeasonNumber != null
    val isSeasonTransitioning = isOpeningSeason || isClosingSeason
    val episodeCardBoundsMap = remember { mutableStateMapOf<Int, Rect>() }
    val episodeThumbCenterMap = remember { mutableStateMapOf<Int, Offset>() }
    var openingEpisodeIndex by remember { mutableStateOf<Int?>(null) }
    var openingEpisodeCardBounds by remember { mutableStateOf(Rect.Zero) }
    var openingEpisodeThumbCenter by remember { mutableStateOf(Offset.Zero) }
    var episodeOpenMode by remember { mutableStateOf(celestialMode) }
    val episodeOpenProgress = remember { Animatable(0f) }
    val isOpeningEpisode = openingEpisodeIndex != null
    var closingEpisodeIndex by remember { mutableStateOf<Int?>(null) }
    var closingEpisodeBackBounds by remember { mutableStateOf(Rect.Zero) }
    var episodeCloseMode by remember { mutableStateOf(celestialMode) }
    val episodeCloseProgress = remember { Animatable(0f) }
    val isClosingEpisode = closingEpisodeIndex != null
    val isEpisodeTransitioning = isOpeningEpisode || isClosingEpisode
    var lastPlayerBackBounds by remember { mutableStateOf(Rect.Zero) }
    var showCredits by remember { mutableStateOf(false) }

    val ambientSparkles = remember { createAmbientSparkles(36) }
    val harmonyOrbs = remember { createHarmonyOrbs(14) }
    val magicBeamNodes = remember { mutableStateListOf<MagicBeamNode>() }
    val magicBeamPulses = remember { mutableStateListOf<MagicBeamPulse>() }
    var currentBeamStrokeId by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var ctaCenterOffset by remember { mutableStateOf(Offset.Zero) }
    var logoAnchorY by remember { mutableFloatStateOf(0f) }

    val liveBeamPalette = resolveMagicBeamPalette(
        previousMode = previousMode,
        currentMode = celestialMode,
        transitionProgress = celestialTransition.value
    )
    val currentBeamPaletteState by rememberUpdatedState(liveBeamPalette)

    LaunchedEffect(Unit) {
        delay(80L)
        showTopChrome = true
        delay(120L)
        showLogo = true
        delay(240L)
        showCta = true
    }

    // Continuous 60+ fps physics loop for drifting orbs, twinkling stars, and magic beams
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos
                elapsedSec += dt

                if (magicBeamNodes.isNotEmpty()) {
                    val iterator = magicBeamNodes.listIterator()
                    while (iterator.hasNext()) {
                        val node = iterator.next()
                        val nextAge = node.ageSec + dt
                        if (nextAge >= node.maxAgeSec) {
                            iterator.remove()
                        } else {
                            iterator.set(node.copy(ageSec = nextAge))
                        }
                    }
                }
                if (magicBeamPulses.isNotEmpty()) {
                    val iterator = magicBeamPulses.listIterator()
                    while (iterator.hasNext()) {
                        val pulse = iterator.next()
                        val nextAge = pulse.ageSec + dt
                        if (nextAge >= pulse.maxAgeSec) {
                            iterator.remove()
                        } else {
                            iterator.set(pulse.copy(ageSec = nextAge))
                        }
                    }
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "title_dvd_loops")
    val eclipseRayRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eclipse_ray_rotation"
    )
    val shimmerSweep by infiniteTransition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, delayMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cta_shimmer"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cta_glow"
    )

    fun toggleAudio() {
        soundEnabled = !soundEnabled
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (soundEnabled) {
            chimePlayer.playSparkleTap()
        }
    }

    fun handleCelestialTap() {
        if (celestialTransition.isRunning) return
        val nextMode = celestialMode.next()
        previousMode = celestialMode
        onCycleCelestialMode()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (soundEnabled) {
            chimePlayer.playPortalChime()
        }
        if (activeCelestialCenter != Offset.Zero) {
            val summonPalette = resolveMagicBeamPalette(
                previousMode = celestialMode,
                currentMode = nextMode,
                transitionProgress = if (nextMode == CelestialMode.ECLIPSE) 1f else 0.30f
            )
            magicBeamPulses.add(
                MagicBeamPulse(
                    x = activeCelestialCenter.x,
                    y = activeCelestialCenter.y,
                    angleRad = (-Math.PI / 2.0).toFloat(),
                    radiusPx = 112f * density.density,
                    ageSec = 0f,
                    maxAgeSec = 0.72f,
                    palette = summonPalette
                )
            )
        }
        val durationMs = if (nextMode == CelestialMode.ECLIPSE) 5200 else 3400
        scope.launch {
            celestialTransition.snapTo(0f)
            celestialTransition.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
            previousMode = nextMode
        }
    }

    fun triggerPortalTransition() {
        if (isPortalAnimating || celestialTransition.isRunning || destination != HubDestination.Title) return
        val activeMode = celestialMode
        portalTransitionMode = activeMode
        portalDirection = PortalTransitionDirection.TO_SEASONS
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (soundEnabled) {
            chimePlayer.playPortalChime()
        }
        val origin = if (ctaCenterOffset != Offset.Zero) {
            ctaCenterOffset
        } else {
            Offset(400f, 1200f)
        }
        magicBeamPulses.add(
            MagicBeamPulse(
                x = origin.x,
                y = origin.y,
                angleRad = 0f,
                radiusPx = 110f * density.density,
                ageSec = 0f,
                maxAgeSec = 0.54f,
                palette = currentBeamPaletteState
            )
        )
        val totalDurationMs = portalDurationMs(activeMode)
        val switchThreshold = portalSwitchThreshold(activeMode, PortalTransitionDirection.TO_SEASONS)
        scope.launch {
            var switched = false
            portalProgress.snapTo(0f)
            portalProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = totalDurationMs, easing = LinearEasing)
            ) {
                if (!switched && value >= switchThreshold) {
                    switched = true
                    onOpenSeasonHub()
                }
            }
            if (!switched) {
                onOpenSeasonHub()
            }
            portalProgress.snapTo(0f)
            portalDirection = PortalTransitionDirection.NONE
        }
    }

    fun triggerReturnTransition() {
        if (isPortalAnimating || isSeasonTransitioning || celestialTransition.isRunning || destination != HubDestination.SeasonsList) return
        val activeMode = celestialMode
        portalTransitionMode = activeMode
        portalDirection = PortalTransitionDirection.TO_TITLE
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (soundEnabled) {
            chimePlayer.playPortalChime()
        }
        val totalDurationMs = portalDurationMs(activeMode)
        val switchThreshold = portalSwitchThreshold(activeMode, PortalTransitionDirection.TO_TITLE)
        scope.launch {
            var switched = false
            portalProgress.snapTo(0f)
            portalProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = totalDurationMs, easing = LinearEasing)
            ) {
                if (!switched && value >= switchThreshold) {
                    switched = true
                    onReturnToTitle()
                }
            }
            if (!switched) {
                onReturnToTitle()
            }
            portalProgress.snapTo(0f)
            portalDirection = PortalTransitionDirection.NONE
        }
    }

    fun triggerSeasonOpenAnimation(seasonNumber: Int, boundsInRoot: Rect) {
        if (isPortalAnimating || isSeasonTransitioning || destination != HubDestination.SeasonsList) return
        openingSeasonNumber = seasonNumber
        openingSeasonBounds = boundsInRoot
        if (boundsInRoot != Rect.Zero) {
            seasonEmblemBoundsMap[seasonNumber] = boundsInRoot
        }
        onPreloadSeasonPlaylist(seasonNumber)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (soundEnabled) {
            chimePlayer.playPortalChime()
        }
        val centerOffset = boundsInRoot.center
        if (boundsInRoot != Rect.Zero && centerOffset != Offset.Zero) {
            magicBeamPulses.add(
                MagicBeamPulse(
                    x = centerOffset.x,
                    y = centerOffset.y,
                    angleRad = (-Math.PI / 2.0).toFloat(),
                    radiusPx = 92f * density.density,
                    ageSec = 0f,
                    maxAgeSec = 0.56f,
                    palette = currentBeamPaletteState
                )
            )
        }
        scope.launch {
            var switched = false
            seasonOpenProgress.snapTo(0f)
            seasonOpenProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1150, easing = LinearEasing)
            ) {
                if (!switched && value >= 0.73f) {
                    switched = true
                    onOpenSeasonPlaylist(seasonNumber)
                }
            }
            if (!switched) {
                onOpenSeasonPlaylist(seasonNumber)
            }
            seasonOpenProgress.snapTo(0f)
            openingSeasonNumber = null
        }
    }

    fun triggerSeasonCloseAnimation(seasonNumber: Int) {
        if (isPortalAnimating || isSeasonTransitioning || isEpisodeTransitioning || celestialTransition.isRunning || destination !is HubDestination.SeasonPlaylist) {
            return
        }
        val activeMode = celestialMode
        closingSeasonNumber = seasonNumber
        closingTransitionMode = activeMode
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (soundEnabled) {
            chimePlayer.playPortalChime()
        }
        val durationMs = if (activeMode == CelestialMode.ECLIPSE) 1480 else 1340
        scope.launch {
            var switched = false
            seasonCloseProgress.snapTo(0f)
            seasonCloseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            ) {
                if (!switched && value >= 0.54f) {
                    switched = true
                    onReturnToSeasonsList()
                }
            }
            if (!switched) {
                onReturnToSeasonsList()
            }
            seasonCloseProgress.snapTo(0f)
            closingSeasonNumber = null
        }
    }

    fun triggerEpisodeOpenAnimation(
        seasonNumber: Int,
        entries: List<SealPlaylistEntry>,
        startIndex: Int,
        entry: SealPlaylistEntry,
        cardBounds: Rect,
        thumbCenter: Offset
    ) {
        if (isPortalAnimating || isSeasonTransitioning || isEpisodeTransitioning || celestialTransition.isRunning || playerUiState != null) {
            return
        }
        val activeMode = celestialMode
        openingEpisodeIndex = entry.index
        openingEpisodeCardBounds = cardBounds
        openingEpisodeThumbCenter = thumbCenter
        episodeOpenMode = activeMode
        if (cardBounds != Rect.Zero) {
            episodeCardBoundsMap[entry.index] = cardBounds
        }
        if (thumbCenter != Offset.Zero) {
            episodeThumbCenterMap[entry.index] = thumbCenter
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (soundEnabled) {
            chimePlayer.playPortalChime()
        }
        val durationMs = if (activeMode == CelestialMode.ECLIPSE) 1440 else 1280
        scope.launch {
            var opened = false
            episodeOpenProgress.snapTo(0f)
            episodeOpenProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            ) {
                if (!opened && value >= 0.56f) {
                    opened = true
                    onOpenEpisodePlayer(seasonNumber, entries, startIndex)
                }
            }
            if (!opened) {
                onOpenEpisodePlayer(seasonNumber, entries, startIndex)
            }
            episodeOpenProgress.snapTo(0f)
            openingEpisodeIndex = null
        }
    }

    fun triggerEpisodeCloseAnimation() {
        val activePlayer = playerUiState ?: return
        if (isPortalAnimating || isSeasonTransitioning || isEpisodeTransitioning || celestialTransition.isRunning) {
            return
        }
        val activeMode = celestialMode
        closingEpisodeIndex = activePlayer.currentEpisode.index
        closingEpisodeBackBounds = lastPlayerBackBounds
        episodeCloseMode = activeMode
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (soundEnabled) {
            chimePlayer.playPortalChime()
        }
        val durationMs = if (activeMode == CelestialMode.ECLIPSE) 1540 else 1320
        scope.launch {
            var closed = false
            episodeCloseProgress.snapTo(0f)
            episodeCloseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            ) {
                if (!closed && value >= 0.54f) {
                    closed = true
                    onClosePlayer()
                }
            }
            if (!closed) {
                onClosePlayer()
            }
            episodeCloseProgress.snapTo(0f)
            closingEpisodeIndex = null
        }
    }

    val celestialDescription = stringResource(
        when (celestialMode) {
            CelestialMode.ECLIPSE -> R.string.cd_celestial_eclipse
            CelestialMode.SUN -> R.string.cd_celestial_sun
            CelestialMode.MOON -> R.string.cd_celestial_moon
        }
    )

    val isTitleScreen = destination == HubDestination.Title
    val isPlayerOpen = playerUiState != null && playbackController != null

    if (isInPipMode && playerUiState != null && playbackController != null) {
        EpisodePlayerScreen(
            uiState = playerUiState,
            playbackController = playbackController,
            isPlaying = isPlayerPlaying,
            isInPipMode = true,
            themeSpec = liveThemeSpec,
            lightSourceRoot = Offset.Zero,
            timeSec = elapsedSec,
            glowPulse = glowPulse,
            onSelectEpisode = onSelectEpisodeInPlayer,
            onPreviousEpisode = onPreviousEpisode,
            onNextEpisode = onNextEpisode,
            onToggleCurrentWatched = onToggleCurrentEpisodeWatched,
            onDownloadCurrentEpisode = onDownloadCurrentEpisodeInPlayer,
            onCancelCurrentDownload = onCancelCurrentDownloadInPlayer,
            onRetry = onRetryEpisode,
            onPlayerBoundsChanged = onPlayerBoundsChanged,
            onClosePlayer = onClosePlayer,
            modifier = modifier.fillMaxSize()
        )
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(soundEnabled, celestialMode, isTitleScreen, isPlayerOpen) {
                val widthPx = size.width.toFloat()
                val heightPx = size.height.toFloat()
                val skyMetrics = computeSkyMetrics(widthPx, heightPx, density.density)
                val hitRadius = maxOf(skyMetrics.celestialRadius * 1.25f, 52.dp.toPx())
                detectTapGestures { tapOffset ->
                    if (isPlayerOpen) return@detectTapGestures
                    val isCelestialTap = isTitleScreen && hypot(
                        tapOffset.x - skyMetrics.celestialCenter.x,
                        tapOffset.y - skyMetrics.celestialCenter.y
                    ) <= hitRadius

                    if (isCelestialTap) {
                        handleCelestialTap()
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (soundEnabled) {
                            chimePlayer.playSparkleTap()
                        }
                        val beamAngle = if (activeCelestialCenter != Offset.Zero) {
                            atan2(
                                tapOffset.y - activeCelestialCenter.y,
                                tapOffset.x - activeCelestialCenter.x
                            )
                        } else {
                            -1.25f
                        }
                        magicBeamPulses.add(
                            MagicBeamPulse(
                                x = tapOffset.x,
                                y = tapOffset.y,
                                angleRad = beamAngle,
                                radiusPx = 68f * density.density,
                                ageSec = 0f,
                                maxAgeSec = 0.54f,
                                palette = currentBeamPaletteState
                            )
                        )
                    }
                }
            }
            .pointerInput(isPlayerOpen) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        if (isPlayerOpen) return@detectDragGestures
                        currentBeamStrokeId += 1L
                        magicBeamNodes.add(
                            MagicBeamNode(
                                strokeId = currentBeamStrokeId,
                                x = startOffset.x,
                                y = startOffset.y,
                                ageSec = 0f,
                                maxAgeSec = 0.48f,
                                palette = currentBeamPaletteState
                            )
                        )
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val pos = change.position
                        val last = magicBeamNodes.lastOrNull()
                        val movedEnough = last == null ||
                            last.strokeId != currentBeamStrokeId ||
                            hypot(pos.x - last.x, pos.y - last.y) >= 3f * density.density
                        if (movedEnough) {
                            magicBeamNodes.add(
                                MagicBeamNode(
                                    strokeId = currentBeamStrokeId,
                                    x = pos.x,
                                    y = pos.y,
                                    ageSec = 0f,
                                    maxAgeSec = 0.48f,
                                    palette = currentBeamPaletteState
                                )
                            )
                        }
                    }
                )
            }
    ) {
        val isCompactHeight = maxHeight < 640.dp
        val logoMaxWidth = (maxWidth * 0.84f).coerceAtMost(430.dp)
        val logoMaxHeight = if (isCompactHeight) 172.dp else (maxHeight * 0.28f).coerceAtMost(245.dp)

        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val skyMetrics = remember(widthPx, heightPx, density.density) {
            computeSkyMetrics(widthPx, heightPx, density.density)
        }
        activeCelestialCenter = skyMetrics.celestialCenter
        val liveLightSourceRoot = computeSolarLightSource(
            metrics = skyMetrics,
            currentMode = celestialMode,
            previousMode = previousMode,
            transitionProgress = celestialTransition.value
        )

        // Live portal animation choreography derived smoothly from portalProgress (forward & reverse)
        val portalP = if (isPortalAnimating) portalProgress.value.coerceIn(0f, 1f) else 0f
        val isForward = portalDirection == PortalTransitionDirection.TO_SEASONS
        val isReverse = portalDirection == PortalTransitionDirection.TO_TITLE
        val offscreenCtaDrop = heightPx * 0.28f + 160f * density.density

        val ctaTranslationY: Float
        val ctaAlpha: Float
        when {
            isForward -> {
                val exitT = (portalP / 0.36f).coerceIn(0f, 1f)
                val exitEase = exitT * exitT * (3f - 2f * exitT)
                ctaTranslationY = exitEase * offscreenCtaDrop
                ctaAlpha = 1f - ((exitT - 0.65f) / 0.35f).coerceIn(0f, 1f)
            }
            isReverse -> {
                val startRiseAt = if (portalTransitionMode == CelestialMode.ECLIPSE) 0.64f else 0.58f
                val enterT = ((portalP - startRiseAt) / (1f - startRiseAt)).coerceIn(0f, 1f)
                val inv = 1f - enterT
                val enterEase = 1f - inv * inv * inv
                ctaTranslationY = (1f - enterEase) * offscreenCtaDrop
                ctaAlpha = (enterT / 0.35f).coerceIn(0f, 1f)
            }
            else -> {
                ctaTranslationY = 0f
                ctaAlpha = 1f
            }
        }

        val targetUnderLogoY = if (logoAnchorY > 0f) logoAnchorY else heightPx * 0.56f
        val isForwardEclipse = isForward && portalTransitionMode == CelestialMode.ECLIPSE
        val isReverseEclipse = isReverse && portalTransitionMode == CelestialMode.ECLIPSE

        val eclipseCenterOverride: Offset?
        val eclipseScaleOverride: Float
        val eclipseAlphaOverride: Float
        val rainbowAlpha: Float
        val logoPortalScale: Float
        val logoPortalAlpha: Float

        when {
            isForwardEclipse -> {
                val impactT = ((portalP - 0.22f) / 0.50f).coerceIn(0f, 1f)
                val descentStep = (impactT / 0.70f).coerceIn(0f, 1f)
                val descentEase = descentStep * descentStep * (3f - 2f * descentStep)
                val vanishT = ((impactT - 0.26f) / 0.74f).coerceIn(0f, 1f)
                val vanishEase = vanishT * vanishT
                eclipseCenterOverride = if (impactT > 0f) {
                    Offset(
                        x = skyMetrics.celestialCenter.x,
                        y = skyMetrics.celestialCenter.y + (targetUnderLogoY - skyMetrics.celestialCenter.y) * descentEase
                    )
                } else null
                eclipseScaleOverride = (1f - vanishEase).coerceIn(0f, 1f)
                eclipseAlphaOverride = 1f - ((vanishT - 0.55f) / 0.45f).coerceIn(0f, 1f)
                rainbowAlpha = 1f - ((portalP - 0.16f) / 0.34f).coerceIn(0f, 1f)
                logoPortalScale = eclipseScaleOverride
                logoPortalAlpha = eclipseAlphaOverride
            }
            isReverseEclipse -> {
                val revT = ((portalP - 0.28f) / 0.64f).coerceIn(0f, 1f)
                val zoomInT = (revT / 0.55f).coerceIn(0f, 1f)
                val zoomInv = 1f - zoomInT
                val zoomEase = 1f - zoomInv * zoomInv * zoomInv
                val riseStep = ((revT - 0.28f) / 0.60f).coerceIn(0f, 1f)
                val riseEase = riseStep * riseStep * (3f - 2f * riseStep)
                eclipseCenterOverride = Offset(
                    x = skyMetrics.celestialCenter.x,
                    y = targetUnderLogoY + (skyMetrics.celestialCenter.y - targetUnderLogoY) * riseEase
                )
                eclipseScaleOverride = zoomEase.coerceIn(0f, 1f)
                eclipseAlphaOverride = (zoomInT / 0.35f).coerceIn(0f, 1f)
                rainbowAlpha = ((revT - 0.42f) / 0.46f).coerceIn(0f, 1f)
                logoPortalScale = eclipseScaleOverride
                logoPortalAlpha = eclipseAlphaOverride
            }
            isForward -> {
                val fade = 1f - ((portalP - 0.12f) / 0.28f).coerceIn(0f, 1f)
                eclipseCenterOverride = null
                eclipseScaleOverride = 1f
                eclipseAlphaOverride = 1f
                rainbowAlpha = fade
                logoPortalScale = 1f
                logoPortalAlpha = fade
            }
            else -> {
                eclipseCenterOverride = null
                eclipseScaleOverride = 1f
                eclipseAlphaOverride = 1f
                rainbowAlpha = 1f
                logoPortalScale = 1f
                logoPortalAlpha = 1f
            }
        }

        // 1. Persistent Equestrian Sky, Orbs, Stars/Sparkles & Magic Beams across all screens;
        //    Interactive Rainbow + Celestial Body exclusively on the Title Screen
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawEquestrianSky(
                themeSpec = liveThemeSpec,
                transitionProgress = celestialTransition.value
            )
            if (isTitleScreen) {
                drawHarmonyRainbowWithClouds(
                    metrics = skyMetrics,
                    alpha = rainbowAlpha
                )
                drawCelestialCycle(
                    metrics = skyMetrics,
                    currentMode = celestialMode,
                    previousMode = previousMode,
                    transitionProgress = celestialTransition.value,
                    moonBitmap = mareMoonBitmap,
                    rayRotationDeg = eclipseRayRotation,
                    timeSec = elapsedSec,
                    logoAnchorY = logoAnchorY,
                    celestialCenterOverride = eclipseCenterOverride,
                    celestialScaleOverride = eclipseScaleOverride,
                    celestialAlphaOverride = eclipseAlphaOverride
                )
            }
            drawHarmonyOrbs(orbs = harmonyOrbs, timeSec = elapsedSec)
            drawAmbientSparkles(sparkles = ambientSparkles, timeSec = elapsedSec)
            drawMagicBeams(
                nodes = magicBeamNodes,
                pulses = magicBeamPulses,
                timeSec = elapsedSec
            )
        }

        // Accessible overlay touch node for TalkBack / automated testTag targeting the celestial body (Title screen only)
        if (isTitleScreen && !isPortalAnimating && !showCredits && skyMetrics.celestialRadius > 0f) {
            val hitSizeDp = with(density) { (skyMetrics.celestialRadius * 2.1f).toDp() }.coerceAtLeast(48.dp)
            val hitSizePx = with(density) { hitSizeDp.roundToPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (skyMetrics.celestialCenter.x - hitSizePx / 2f).toInt(),
                            y = (skyMetrics.celestialCenter.y - hitSizePx / 2f).toInt()
                        )
                    }
                    .size(hitSizeDp)
                    .clip(CircleShape)
                    .semantics {
                        contentDescription = celestialDescription
                        role = Role.Button
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { handleCelestialTap() }
                    )
                    .testTag("celestial_body_button")
            )
        }

        // 2. Foreground Content Switching Over the Unchanging Living Sky
        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                if (isSeasonTransitioning) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val enterDuration = if (isPortalAnimating && portalTransitionMode != CelestialMode.ECLIPSE) 140 else 280
                    fadeIn(tween(durationMillis = enterDuration)) togetherWith fadeOut(tween(durationMillis = 200))
                }
            },
            label = "hub_destination_transition"
        ) { activeDestination ->
            when (activeDestination) {
                HubDestination.Title -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = showTopChrome,
                            enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { -it / 2 }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 620.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CelestialAudioToggleButton(
                                    soundEnabled = soundEnabled,
                                    themeSpec = liveThemeSpec,
                                    lightSourceRoot = liveLightSourceRoot,
                                    timeSec = elapsedSec,
                                    glowPulse = glowPulse,
                                    onToggle = { toggleAudio() }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1.38f))

                        AnimatedVisibility(
                            visible = showLogo,
                            enter = fadeIn(tween(520)) + scaleIn(
                                initialScale = 0.72f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .widthIn(max = logoMaxWidth)
                                    .graphicsLayer {
                                        scaleX = logoPortalScale
                                        scaleY = logoPortalScale
                                        alpha = logoPortalAlpha
                                    }
                            ) {
                                Canvas(
                                    modifier = Modifier.size(width = logoMaxWidth, height = logoMaxHeight)
                                ) {
                                    val auraInner = when (liveThemeSpec.mode) {
                                        CelestialMode.ECLIPSE -> CelestiaGoldBright.copy(alpha = 0.42f)
                                        CelestialMode.SUN -> CloudWhite.copy(alpha = 0.72f)
                                        CelestialMode.MOON -> RoyalLavender.copy(alpha = 0.36f)
                                    }
                                    val auraRadius = size.width * 0.47f
                                    val auraScaleY = (size.height / size.width).coerceAtLeast(0.1f) * 0.96f
                                    scale(scaleX = 1f, scaleY = auraScaleY, pivot = center) {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                0.0f to auraInner,
                                                0.55f to PonyHotPink.copy(alpha = 0.16f),
                                                1.0f to Color.Transparent,
                                                center = center,
                                                radius = auraRadius
                                            ),
                                            radius = auraRadius,
                                            center = center
                                        )
                                    }
                                }

                                Image(
                                    painter = painterResource(id = R.drawable.mlp_fim_logo),
                                    contentDescription = stringResource(R.string.cd_mlp_logo),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .widthIn(max = logoMaxWidth)
                                        .height(logoMaxHeight)
                                        .onGloballyPositioned { coords ->
                                            val pos = coords.positionInRoot()
                                            logoAnchorY = pos.y + coords.size.height * 0.44f
                                        }
                                        .testTag("mlp_title_logo")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(0.24f))
                        Spacer(modifier = Modifier.height(12.dp))

                        AnimatedVisibility(
                            visible = showCta,
                            enter = fadeIn(tween(500)) + scaleIn(
                                initialScale = 0.85f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .widthIn(max = 420.dp)
                                    .graphicsLayer {
                                        translationY = ctaTranslationY
                                        alpha = ctaAlpha
                                    }
                            ) {
                                GlossyMagicStartButton(
                                    text = stringResource(R.string.title_cta_press),
                                    subtext = stringResource(R.string.title_cta_sub),
                                    themeSpec = liveThemeSpec,
                                    lightSourceRoot = liveLightSourceRoot,
                                    timeSec = elapsedSec,
                                    shimmerProgress = shimmerSweep,
                                    glowPulse = glowPulse,
                                    onPositionedCenter = { ctaCenterOffset = it },
                                    onClick = { triggerPortalTransition() }
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                CompactCreditsButton(
                                    text = stringResource(R.string.credits_button_label),
                                    contentDescriptionText = stringResource(R.string.cd_credits_button),
                                    themeSpec = liveThemeSpec,
                                    lightSourceRoot = liveLightSourceRoot,
                                    timeSec = elapsedSec,
                                    glowPulse = glowPulse,
                                    onClick = {
                                        if (!isPortalAnimating) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (soundEnabled) {
                                                chimePlayer.playSparkleTap()
                                            }
                                            showCredits = true
                                        }
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                HubDestination.SeasonsList -> {
                    val seasonsScreenAlpha = when {
                        isOpeningSeason -> 1f - (seasonOpenProgress.value / 0.28f).coerceIn(0f, 1f)
                        isClosingSeason -> ((seasonCloseProgress.value - 0.60f) / 0.24f).coerceIn(0f, 1f)
                        else -> 1f
                    }
                    SeasonStyleScreen(
                        themeSpec = liveThemeSpec,
                        lightSourceRoot = liveLightSourceRoot,
                        timeSec = elapsedSec,
                        glowPulse = glowPulse,
                        soundEnabled = soundEnabled,
                        onToggleSound = { toggleAudio() },
                        listState = seasonsListState,
                        hiddenSeasonNumber = openingSeasonNumber ?: closingSeasonNumber,
                        contentAlpha = seasonsScreenAlpha,
                        onSeasonBoundsUpdated = { seasonNumber, bounds ->
                            seasonEmblemBoundsMap[seasonNumber] = bounds
                        },
                        onSeasonTap = { seasonNumber, boundsInRoot ->
                            triggerSeasonOpenAnimation(seasonNumber, boundsInRoot)
                        },
                        onBackCenterMeasured = { seasonBackCenter = it },
                        onBackToTitle = { triggerReturnTransition() }
                    )
                }

                is HubDestination.SeasonPlaylist -> {
                    val seasonNum = activeDestination.seasonNumber
                    val playlistState = seasonPlaylists[seasonNum] ?: SeasonPlaylistUiState.Loading
                    val seasonDownloadMap = episodeDownloads[seasonNum].orEmpty()
                    val seasonWatchMap = episodeWatchProgress[seasonNum].orEmpty()
                    val seasonBatchState = seasonBatchDownloads[seasonNum] ?: SeasonBatchDownloadState.Idle
                    SeasonPlaylistScreen(
                        seasonNumber = seasonNum,
                        uiState = playlistState,
                        episodeDownloads = seasonDownloadMap,
                        episodeWatchProgress = seasonWatchMap,
                        seasonBatchDownload = seasonBatchState,
                        themeSpec = liveThemeSpec,
                        lightSourceRoot = liveLightSourceRoot,
                        timeSec = elapsedSec,
                        glowPulse = glowPulse,
                        soundEnabled = soundEnabled,
                        onToggleSound = { toggleAudio() },
                        onRetry = { onRefreshSeasonPlaylist(seasonNum) },
                        onRefresh = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (soundEnabled) {
                                chimePlayer.playSparkleTap()
                            }
                            onRefreshSeasonPlaylist(seasonNum)
                        },
                        onEpisodePlayTap = { entry, cardBounds, thumbCenter ->
                            requestNotificationPermissionIfNeeded()
                            if (playlistState is SeasonPlaylistUiState.Success) {
                                val episodeIdx = playlistState.entries.indexOfFirst {
                                    it.id == entry.id && it.index == entry.index
                                }.coerceAtLeast(0)
                                triggerEpisodeOpenAnimation(
                                    seasonNumber = seasonNum,
                                    entries = playlistState.entries,
                                    startIndex = episodeIdx,
                                    entry = entry,
                                    cardBounds = cardBounds,
                                    thumbCenter = thumbCenter
                                )
                            }
                        },
                        onEpisodeDownloadTap = { entry, centerOffset ->
                            requestNotificationPermissionIfNeeded()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (soundEnabled) {
                                chimePlayer.playSparkleTap()
                            }
                            if (centerOffset != Offset.Zero) {
                                magicBeamPulses.add(
                                    MagicBeamPulse(
                                        x = centerOffset.x,
                                        y = centerOffset.y,
                                        angleRad = (-Math.PI / 2.0).toFloat(),
                                        radiusPx = 76f * density.density,
                                        ageSec = 0f,
                                        maxAgeSec = 0.54f,
                                        palette = currentBeamPaletteState
                                    )
                                )
                            }
                            onDownloadEpisode(seasonNum, entry)
                        },
                        onEpisodeCancelDownloadTap = { entry ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCancelEpisodeDownload(seasonNum, entry.index)
                        },
                        onToggleEpisodeWatched = { entry ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (soundEnabled) {
                                chimePlayer.playSparkleTap()
                            }
                            onToggleEpisodeWatched(seasonNum, entry.index)
                        },
                        onDownloadSeason = {
                            requestNotificationPermissionIfNeeded()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (soundEnabled) {
                                chimePlayer.playPortalChime()
                            }
                            onDownloadEntireSeason(seasonNum)
                        },
                        onCancelSeasonDownload = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCancelSeasonDownload(seasonNum)
                        },
                        onEpisodeBoundsUpdated = { epIdx, cardBounds, thumbCenter ->
                            if (cardBounds != Rect.Zero) {
                                episodeCardBoundsMap[epIdx] = cardBounds
                            }
                            if (thumbCenter != Offset.Zero) {
                                episodeThumbCenterMap[epIdx] = thumbCenter
                            }
                        },
                        onHeaderBannerBoundsChanged = { bounds ->
                            playlistHeaderBounds = bounds
                        },
                        onBackToSeasons = {
                            triggerSeasonCloseAnimation(seasonNum)
                        }
                    )
                }
            }
        }

        // 3. Credits Pop-In Modal Screen (Title Screen)
        CreditsOverlay(
            visible = showCredits && isTitleScreen && !isPortalAnimating,
            themeSpec = liveThemeSpec,
            lightSourceRoot = liveLightSourceRoot,
            timeSec = elapsedSec,
            glowPulse = glowPulse,
            onOpenExternalLink = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (soundEnabled) {
                    chimePlayer.playSparkleTap()
                }
            },
            onDismiss = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showCredits = false
            }
        )

        // 4. Themed Procedural Portal Transition Overlay (forward & reverse across all 3 themes)
        if (isPortalAnimating && portalP > 0.001f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawThemedPortalTransition(
                    mode = portalTransitionMode,
                    direction = portalDirection,
                    metrics = skyMetrics,
                    backButtonOrigin = seasonBackCenter,
                    progress = portalP,
                    timeSec = elapsedSec
                )
            }
        }

        // 5. Split Season Emblem Opening Animation (dissolving number -> zooming pink heart -> wash dissolve)
        val activeOpeningSeason = openingSeasonNumber
        if (activeOpeningSeason != null) {
            SeasonEmblemOpeningOverlay(
                seasonWord = stringResource(R.string.season_word),
                seasonNumber = activeOpeningSeason.toString(),
                emblemBoundsInRoot = openingSeasonBounds,
                progress = seasonOpenProgress.value,
                themeSpec = liveThemeSpec,
                glowPulse = glowPulse
            )
        }

        // 6. Reverse Season Exit Animation (header fulcrum radiates Dark/White/Violet with Eclipse beam -> heart shrinks home)
        val activeClosingSeason = closingSeasonNumber
        if (activeClosingSeason != null) {
            SeasonPlaylistClosingOverlay(
                seasonWord = stringResource(R.string.season_word),
                seasonNumber = activeClosingSeason.toString(),
                headerBoundsInRoot = playlistHeaderBounds,
                targetEmblemBoundsInRoot = seasonEmblemBoundsMap[activeClosingSeason] ?: Rect.Zero,
                mode = closingTransitionMode,
                progress = seasonCloseProgress.value,
                themeSpec = liveThemeSpec,
                timeSec = elapsedSec,
                glowPulse = glowPulse
            )
        }

        // 7. Internal Media3 Offline Episode Player Overlay (1080p, max audio, no subtitles, true fullscreen, PiP)
        if (playerUiState != null && playbackController != null) {
            EpisodePlayerScreen(
                uiState = playerUiState,
                playbackController = playbackController,
                isPlaying = isPlayerPlaying,
                isInPipMode = false,
                themeSpec = liveThemeSpec,
                lightSourceRoot = liveLightSourceRoot,
                timeSec = elapsedSec,
                glowPulse = glowPulse,
                onSelectEpisode = onSelectEpisodeInPlayer,
                onPreviousEpisode = onPreviousEpisode,
                onNextEpisode = onNextEpisode,
                onToggleCurrentWatched = onToggleCurrentEpisodeWatched,
                onDownloadCurrentEpisode = onDownloadCurrentEpisodeInPlayer,
                onCancelCurrentDownload = onCancelCurrentDownloadInPlayer,
                onRetry = onRetryEpisode,
                onPlayerBoundsChanged = onPlayerBoundsChanged,
                onBackButtonBoundsChanged = { bounds ->
                    if (bounds.width > 4f && bounds.height > 4f) {
                        lastPlayerBackBounds = bounds
                    }
                },
                onClosePlayer = { triggerEpisodeCloseAnimation() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 8. Episode Entry Transition (Poster center -> beam floods card -> fills screen -> brief dissolve into fullscreen player)
        if (isOpeningEpisode) {
            EpisodeOpeningTransitionOverlay(
                cardBoundsInRoot = openingEpisodeCardBounds,
                thumbnailCenterInRoot = openingEpisodeThumbCenter,
                mode = episodeOpenMode,
                progress = episodeOpenProgress.value,
                timeSec = elapsedSec
            )
        }

        // 9. Episode Exit Transition (Back button fulcrum -> floods screen -> brief dissolve + Eclipse spell ending on thumbnail)
        val activeClosingEpisode = closingEpisodeIndex
        if (activeClosingEpisode != null) {
            val targetThumbCenter = episodeThumbCenterMap[activeClosingEpisode]
                ?: openingEpisodeThumbCenter
            EpisodeClosingTransitionOverlay(
                backButtonBoundsInRoot = closingEpisodeBackBounds,
                targetThumbnailCenterInRoot = targetThumbCenter,
                mode = episodeCloseMode,
                progress = episodeCloseProgress.value,
                timeSec = elapsedSec
            )
        }
    }
}

@Composable
private fun CompactCreditsButton(
    text: String,
    contentDescriptionText: String,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "credits_press_scale"
    )
    var buttonCenterRoot by remember { mutableStateOf(Offset.Zero) }
    val pillShape = RoundedCornerShape(22.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth(0.76f)
            .widthIn(min = 210.dp, max = 320.dp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                buttonCenterRoot = Offset(
                    x = pos.x + coords.size.width / 2f,
                    y = pos.y + coords.size.height / 2f
                )
            }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .softAmbientBacklight(
                mode = themeSpec.mode,
                intensity = 0.50f * (1f - themeSpec.solarBacklightIntensity),
                pulse = glowPulse,
                cornerRadius = 22.dp
            )
            .proceduralEclipseLighting(
                intensity = themeSpec.solarBacklightIntensity,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = buttonCenterRoot,
                timeSec = timeSec,
                cornerRadius = 22.dp
            )
            .shadow(
                elevation = 8.dp,
                shape = pillShape,
                ambientColor = themeSpec.accentColor,
                spotColor = themeSpec.ctaBottomColor
            )
            .clip(pillShape)
            .background(
                brush = Brush.verticalGradient(
                    0.0f to themeSpec.surfaceElevatedColor.copy(alpha = if (themeSpec.isDark) 0.92f else 0.95f),
                    1.0f to themeSpec.surfaceColor.copy(alpha = if (themeSpec.isDark) 0.90f else 0.90f)
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        themeSpec.ctaBorderBottomColor.copy(alpha = 0.80f),
                        themeSpec.ctaBorderTopColor,
                        themeSpec.ctaBorderBottomColor.copy(alpha = 0.80f)
                    )
                ),
                shape = pillShape
            )
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = themeSpec.accentColor),
                onClick = onClick
            )
            .testTag("credits_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 18.dp)
        ) {
            Icon(
                imageVector = CelestialIcons.Info,
                contentDescription = null,
                tint = themeSpec.accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                ),
                color = themeSpec.onSurfaceColor
            )
        }
    }
}

@Composable
private fun GlossyMagicStartButton(
    text: String,
    subtext: String,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    shimmerProgress: Float,
    glowPulse: Float,
    onPositionedCenter: (Offset) -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cta_press_scale"
    )
    var buttonCenterRoot by remember { mutableStateOf(Offset.Zero) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                val center = Offset(
                    x = pos.x + coords.size.width / 2f,
                    y = pos.y + coords.size.height / 2f
                )
                buttonCenterRoot = center
                onPositionedCenter(center)
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        // Flanking 6-pointed Twilight Sparkle stars
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
        ) {
            val leftCenter = Offset(10.dp.toPx(), size.height * 0.28f)
            val rightCenter = Offset(size.width - 10.dp.toPx(), size.height * 0.72f)

            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = leftCenter,
                radius = 12.dp.toPx() * (0.85f + 0.15f * glowPulse),
                color = themeSpec.accentColor,
                alpha = 0.95f,
                rotationDeg = 0f
            )
            drawMagicShape(
                shape = SparkleShape.SIX_POINT,
                center = rightCenter,
                radius = 11.dp.toPx() * (0.85f + 0.15f * glowPulse),
                color = CloudWhite,
                alpha = 0.95f,
                rotationDeg = 0f
            )
        }

        // Main glossy 3D pill button with optical ambient glow (Sun/Moon) + Procedural Solar Lighting (Eclipse)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(66.dp)
                .softAmbientBacklight(
                    mode = themeSpec.mode,
                    intensity = 0.88f * (1f - themeSpec.solarBacklightIntensity),
                    pulse = glowPulse,
                    cornerRadius = 36.dp
                )
                .proceduralEclipseLighting(
                    intensity = themeSpec.solarBacklightIntensity,
                    lightSourceRoot = lightSourceRoot,
                    elementCenterRoot = buttonCenterRoot,
                    timeSec = timeSec,
                    cornerRadius = 36.dp
                )
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(36.dp),
                    ambientColor = themeSpec.accentColor,
                    spotColor = themeSpec.ctaBottomColor
                )
                .clip(RoundedCornerShape(36.dp))
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to themeSpec.ctaTopColor,
                        0.48f to themeSpec.ctaMidColor,
                        1.0f to themeSpec.ctaBottomColor
                    )
                )
                .border(
                    width = 2.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            themeSpec.ctaBorderTopColor,
                            CloudWhite,
                            themeSpec.ctaBorderBottomColor
                        )
                    ),
                    shape = RoundedCornerShape(36.dp)
                )
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = if (themeSpec.isDark) 0.22f else 0.38f),
                            0.42f to Color.White.copy(alpha = 0.04f),
                            1.0f to Color.Transparent
                        )
                    )
                    val sweepX = size.width * shimmerProgress
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.34f),
                                Color.Transparent
                            ),
                            start = Offset(sweepX - 90f, 0f),
                            end = Offset(sweepX + 90f, size.height)
                        )
                    )
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(color = Color.White),
                    onClick = onClick
                )
                .testTag("start_hub_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(CloudWhite.copy(alpha = 0.18f), CircleShape)
                        .border(1.5.dp, themeSpec.ctaBorderTopColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CelestialIcons.PlayArrow,
                        contentDescription = null,
                        tint = themeSpec.ctaBorderTopColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 16.sp,
                            letterSpacing = 1.sp
                        ),
                        color = CloudWhite
                    )
                    Text(
                        text = subtext,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = themeSpec.ctaSubtextColor
                    )
                }
            }
        }
    }
}
