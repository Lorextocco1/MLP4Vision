package com.example.ui.season

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.seal.SealPlaylistEntry
import com.example.ui.components.CelestialAudioToggleButton
import com.example.ui.components.CelestialIcons
import com.example.ui.components.proceduralEclipseLighting
import com.example.ui.components.softAmbientBacklight
import com.example.ui.player.EpisodeWatchProgress
import com.example.ui.theme.CelestialThemeSpec
import kotlin.math.roundToInt

@Composable
fun SeasonPlaylistScreen(
    seasonNumber: Int,
    uiState: SeasonPlaylistUiState,
    episodeDownloads: Map<Int, EpisodeDownloadUiState>,
    episodeWatchProgress: Map<Int, EpisodeWatchProgress> = emptyMap(),
    seasonBatchDownload: SeasonBatchDownloadState,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onEpisodePlayTap: (SealPlaylistEntry, Rect, Offset) -> Unit,
    onEpisodeDownloadTap: (SealPlaylistEntry, Offset) -> Unit,
    onEpisodeCancelDownloadTap: (SealPlaylistEntry) -> Unit,
    onToggleEpisodeWatched: (SealPlaylistEntry) -> Unit = {},
    onDownloadSeason: () -> Unit,
    onCancelSeasonDownload: () -> Unit,
    onEpisodeBoundsUpdated: (episodeIndex: Int, cardBounds: Rect, thumbnailCenter: Offset) -> Unit = { _, _, _ -> },
    onHeaderBannerBoundsChanged: (Rect) -> Unit = {},
    onBackToSeasons: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToSeasons)

    var backCenterRoot by remember { mutableStateOf(Offset.Zero) }
    var refreshCenterRoot by remember { mutableStateOf(Offset.Zero) }
    var topChromeHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topChromeHeightDp = with(density) { topChromeHeightPx.toDp() }
    val gridTopPadding = if (topChromeHeightPx > 0) topChromeHeightDp + 6.dp else statusBarTop + 196.dp
    val hasAssignedPlaylist = SeasonCatalog.playlistUrlFor(seasonNumber) != null
    var activeWatchFilter by rememberSaveable(seasonNumber) { mutableStateOf(EpisodeWatchFilter.ALL) }

    val totalEpisodes = (uiState as? SeasonPlaylistUiState.Success)?.entries?.size ?: 0
    val downloadedCount = if (uiState is SeasonPlaylistUiState.Success) {
        uiState.entries.count { entry ->
            episodeDownloads[entry.index] is EpisodeDownloadUiState.Downloaded
        }
    } else {
        0
    }
    val watchedCount = if (uiState is SeasonPlaylistUiState.Success) {
        uiState.entries.count { entry ->
            episodeWatchProgress[entry.index]?.isWatched == true
        }
    } else {
        0
    }
    val inProgressCount = if (uiState is SeasonPlaylistUiState.Success) {
        uiState.entries.count { entry ->
            episodeWatchProgress[entry.index]?.isInProgress == true
        }
    } else {
        0
    }
    val filteredEntries = remember(uiState, episodeWatchProgress, activeWatchFilter) {
        if (uiState !is SeasonPlaylistUiState.Success) {
            emptyList()
        } else {
            when (activeWatchFilter) {
                EpisodeWatchFilter.ALL -> uiState.entries
                EpisodeWatchFilter.UNWATCHED -> uiState.entries.filter { entry ->
                    val p = episodeWatchProgress[entry.index]
                    p == null || (!p.isWatched && !p.isInProgress)
                }
                EpisodeWatchFilter.IN_PROGRESS -> uiState.entries.filter { entry ->
                    episodeWatchProgress[entry.index]?.isInProgress == true
                }
                EpisodeWatchFilter.WATCHED -> uiState.entries.filter { entry ->
                    episodeWatchProgress[entry.index]?.isWatched == true
                }
            }
        }
    }
    val latestFailedDownload = remember(uiState, episodeDownloads) {
        if (uiState is SeasonPlaylistUiState.Success) {
            uiState.entries.asReversed().firstNotNullOfOrNull { entry ->
                val errorState = episodeDownloads[entry.index] as? EpisodeDownloadUiState.Error
                if (errorState != null) entry to errorState.message else null
            }
        } else {
            null
        }
    }
    val latestErrorKey = latestFailedDownload?.let { "${it.first.index}:${it.second}" }
    var dismissedErrorKey by remember(seasonNumber) { mutableStateOf<String?>(null) }

    val headerPillText = when (uiState) {
        is SeasonPlaylistUiState.Success -> if (downloadedCount > 0) {
            stringResource(R.string.playlist_episode_count_with_downloaded, totalEpisodes, downloadedCount)
        } else {
            stringResource(R.string.playlist_episode_count, totalEpisodes)
        }
        is SeasonPlaylistUiState.Loading -> stringResource(R.string.playlist_header_loading_pill)
        is SeasonPlaylistUiState.Error -> stringResource(R.string.playlist_header_error_pill)
        is SeasonPlaylistUiState.EmptySlot -> stringResource(R.string.playlist_header_empty_pill)
    }
    val headerSubtitleText = when (uiState) {
        is SeasonPlaylistUiState.Success -> if (watchedCount > 0 || inProgressCount > 0) {
            stringResource(R.string.playlist_episode_count_summary, totalEpisodes, watchedCount, inProgressCount)
        } else {
            uiState.playlistTitle
        }
        is SeasonPlaylistUiState.Loading -> stringResource(R.string.playlist_header_loading_sub)
        is SeasonPlaylistUiState.Error -> stringResource(R.string.playlist_error_title)
        is SeasonPlaylistUiState.EmptySlot -> stringResource(R.string.playlist_empty_slot_title, seasonNumber)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 600.dp
        val minCellWidth = if (isWideLayout) 280.dp else 240.dp
        val maxContentWidth = if (maxWidth >= 840.dp) 880.dp else 740.dp

        // Bottom Layer: Full-bleed viewport so scrolling episode cards pass seamlessly behind floating HUD elements
        when (uiState) {
            is SeasonPlaylistUiState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = gridTopPadding,
                            bottom = navBarBottom + 24.dp
                        )
                ) {
                    ThemedStatusCard(
                        themeSpec = themeSpec,
                        lightSourceRoot = lightSourceRoot,
                        timeSec = timeSec,
                        glowPulse = glowPulse,
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .testTag("playlist_loading_card")
                    ) {
                        CircularProgressIndicator(
                            color = themeSpec.accentColor,
                            trackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.22f),
                            strokeWidth = 3.5.dp,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.playlist_loading_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = themeSpec.onSurfaceColor,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.playlist_loading_sub),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = themeSpec.hintTextColor,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            is SeasonPlaylistUiState.EmptySlot -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = gridTopPadding,
                            bottom = navBarBottom + 24.dp
                        )
                ) {
                    ThemedStatusCard(
                        themeSpec = themeSpec,
                        lightSourceRoot = lightSourceRoot,
                        timeSec = timeSec,
                        glowPulse = glowPulse,
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .testTag("playlist_empty_card")
                    ) {
                        Icon(
                            imageVector = CelestialIcons.AutoAwesome,
                            contentDescription = null,
                            tint = themeSpec.accentColor,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.playlist_empty_slot_title, uiState.seasonNumber),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = themeSpec.onSurfaceColor,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.playlist_empty_slot_sub, uiState.seasonNumber),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = themeSpec.hintTextColor,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            is SeasonPlaylistUiState.Error -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = gridTopPadding,
                            bottom = navBarBottom + 24.dp
                        )
                ) {
                    ThemedStatusCard(
                        themeSpec = themeSpec,
                        lightSourceRoot = lightSourceRoot,
                        timeSec = timeSec,
                        glowPulse = glowPulse,
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .testTag("playlist_error_card")
                    ) {
                        Icon(
                            imageVector = CelestialIcons.CloudOff,
                            contentDescription = null,
                            tint = themeSpec.accentColor,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.playlist_error_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = themeSpec.onSurfaceColor,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = themeSpec.hintTextColor,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        val retryShape = RoundedCornerShape(22.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(retryShape)
                                .background(
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            themeSpec.ctaTopColor,
                                            themeSpec.ctaMidColor,
                                            themeSpec.ctaBottomColor
                                        )
                                    )
                                )
                                .border(
                                    width = 1.4.dp,
                                    color = themeSpec.ctaBorderTopColor,
                                    shape = retryShape
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = Color.White),
                                    onClick = onRetry
                                )
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                                .testTag("playlist_retry_button")
                        ) {
                            Icon(
                                imageVector = CelestialIcons.Refresh,
                                contentDescription = null,
                                tint = themeSpec.ctaBorderTopColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.playlist_retry),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            is SeasonPlaylistUiState.Success -> {
                if (filteredEntries.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = 24.dp,
                                end = 24.dp,
                                top = gridTopPadding,
                                bottom = navBarBottom + 24.dp
                            )
                    ) {
                        ThemedStatusCard(
                            themeSpec = themeSpec,
                            lightSourceRoot = lightSourceRoot,
                            timeSec = timeSec,
                            glowPulse = glowPulse,
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .testTag("watch_filter_empty_card")
                        ) {
                            Icon(
                                imageVector = when (activeWatchFilter) {
                                    EpisodeWatchFilter.IN_PROGRESS -> CelestialIcons.Schedule
                                    EpisodeWatchFilter.WATCHED -> CelestialIcons.Visibility
                                    else -> CelestialIcons.Check
                                },
                                contentDescription = null,
                                tint = themeSpec.accentColor,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.watch_filter_empty_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = themeSpec.onSurfaceColor,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    when (activeWatchFilter) {
                                        EpisodeWatchFilter.UNWATCHED -> R.string.watch_filter_empty_unwatched
                                        EpisodeWatchFilter.IN_PROGRESS -> R.string.watch_filter_empty_in_progress
                                        EpisodeWatchFilter.WATCHED,
                                        EpisodeWatchFilter.ALL -> R.string.watch_filter_empty_watched
                                    }
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = themeSpec.hintTextColor,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            val resetShape = RoundedCornerShape(18.dp)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(resetShape)
                                    .background(themeSpec.accentColor.copy(alpha = 0.20f))
                                    .border(1.1.dp, themeSpec.accentColor, resetShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(color = themeSpec.accentColor),
                                        onClick = { activeWatchFilter = EpisodeWatchFilter.ALL }
                                    )
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                                    .testTag("watch_filter_reset_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.watch_filter_show_all),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    color = themeSpec.onSurfaceColor
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = minCellWidth),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                top = gridTopPadding,
                                bottom = navBarBottom + 28.dp
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = maxContentWidth)
                                .testTag("season_playlist_grid")
                        ) {
                            items(
                                items = filteredEntries,
                                key = { entry -> "${entry.index}_${entry.id}" }
                            ) { entry ->
                                var cardCenterRoot by remember(entry.id) { mutableStateOf(Offset.Zero) }
                                var cardBoundsRoot by remember(entry.id) { mutableStateOf(Rect.Zero) }
                                var thumbnailCenterRoot by remember(entry.id) { mutableStateOf(Offset.Zero) }
                                val epDownloadState = episodeDownloads[entry.index]
                                    ?: EpisodeDownloadUiState.NotDownloaded
                                val epWatchProgress = episodeWatchProgress[entry.index]
                                    ?: EpisodeWatchProgress()
                                EpisodeFanCoverCard(
                                    entry = entry,
                                    downloadState = epDownloadState,
                                    watchProgress = epWatchProgress,
                                    themeSpec = themeSpec,
                                    lightSourceRoot = lightSourceRoot,
                                    cardCenterRoot = cardCenterRoot,
                                    timeSec = timeSec,
                                    glowPulse = glowPulse,
                                    onPlayClick = {
                                        val safeThumb = if (thumbnailCenterRoot != Offset.Zero) {
                                            thumbnailCenterRoot
                                        } else {
                                            cardCenterRoot
                                        }
                                        onEpisodePlayTap(entry, cardBoundsRoot, safeThumb)
                                    },
                                    onDownloadClick = { onEpisodeDownloadTap(entry, cardCenterRoot) },
                                    onCancelDownloadClick = { onEpisodeCancelDownloadTap(entry) },
                                    onToggleWatchedClick = { onToggleEpisodeWatched(entry) },
                                    onBoundsChanged = { nextBounds, nextThumbCenter ->
                                        cardBoundsRoot = nextBounds
                                        thumbnailCenterRoot = nextThumbCenter
                                        cardCenterRoot = nextBounds.center
                                        onEpisodeBoundsUpdated(entry.index, nextBounds, nextThumbCenter)
                                    },
                                    modifier = Modifier.testTag("episode_card_${entry.index}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Floating Layer: Independent circular buttons & Season Header Panel floating over scrolling episodes
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    topChromeHeightPx = coords.size.height
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Surface(
                    color = themeSpec.surfaceColor.copy(
                        alpha = if (themeSpec.isDark) 0.92f else 0.88f
                    ),
                    shape = CircleShape,
                    border = BorderStroke(
                        1.2.dp,
                        themeSpec.surfaceBorderColor.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            backCenterRoot = Offset(
                                pos.x + coords.size.width / 2f,
                                pos.y + coords.size.height / 2f
                            )
                        }
                        .softAmbientBacklight(
                            mode = themeSpec.mode,
                            intensity = 0.52f * (1f - themeSpec.solarBacklightIntensity),
                            pulse = glowPulse,
                            cornerRadius = 24.dp
                        )
                        .proceduralEclipseLighting(
                            intensity = themeSpec.solarBacklightIntensity,
                            lightSourceRoot = lightSourceRoot,
                            elementCenterRoot = backCenterRoot,
                            timeSec = timeSec,
                            cornerRadius = 24.dp
                        )
                ) {
                    IconButton(
                        onClick = onBackToSeasons,
                        modifier = Modifier.testTag("playlist_back_button")
                    ) {
                        Icon(
                            imageVector = CelestialIcons.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_to_seasons),
                            tint = themeSpec.accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                CelestialAudioToggleButton(
                    soundEnabled = soundEnabled,
                    themeSpec = themeSpec,
                    lightSourceRoot = lightSourceRoot,
                    timeSec = timeSec,
                    glowPulse = glowPulse,
                    onToggle = onToggleSound,
                    modifier = Modifier.align(Alignment.Center)
                )

                if (hasAssignedPlaylist) {
                    Surface(
                        color = themeSpec.surfaceColor.copy(
                            alpha = if (themeSpec.isDark) 0.92f else 0.88f
                        ),
                        shape = CircleShape,
                        border = BorderStroke(
                            1.2.dp,
                            themeSpec.surfaceBorderColor.copy(alpha = 0.72f)
                        ),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                refreshCenterRoot = Offset(
                                    pos.x + coords.size.width / 2f,
                                    pos.y + coords.size.height / 2f
                                )
                            }
                            .softAmbientBacklight(
                                mode = themeSpec.mode,
                                intensity = 0.52f * (1f - themeSpec.solarBacklightIntensity),
                                pulse = glowPulse,
                                cornerRadius = 24.dp
                            )
                            .proceduralEclipseLighting(
                                intensity = themeSpec.solarBacklightIntensity,
                                lightSourceRoot = lightSourceRoot,
                                elementCenterRoot = refreshCenterRoot,
                                timeSec = timeSec,
                                cornerRadius = 24.dp
                            )
                    ) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("playlist_refresh_button")
                        ) {
                            Icon(
                                imageVector = CelestialIcons.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh_playlist),
                                tint = themeSpec.accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            SeasonPlaylistHeaderBanner(
                seasonNumber = seasonNumber,
                subtitle = headerSubtitleText,
                statusPillText = headerPillText,
                totalEpisodes = totalEpisodes,
                downloadedCount = downloadedCount,
                seasonBatchDownload = seasonBatchDownload,
                showDownloadControls = uiState is SeasonPlaylistUiState.Success && totalEpisodes > 0,
                themeSpec = themeSpec,
                lightSourceRoot = lightSourceRoot,
                timeSec = timeSec,
                glowPulse = glowPulse,
                onDownloadSeason = onDownloadSeason,
                onCancelSeasonDownload = onCancelSeasonDownload,
                onBoundsMeasured = onHeaderBannerBoundsChanged,
                modifier = Modifier
                    .widthIn(max = maxContentWidth)
                    .padding(horizontal = 18.dp)
                    .padding(top = 2.dp)
                    .testTag("playlist_pinned_header")
            )

            if (uiState is SeasonPlaylistUiState.Success && totalEpisodes > 0) {
                WatchFilterSelectorBar(
                    selectedFilter = activeWatchFilter,
                    inProgressCount = inProgressCount,
                    watchedCount = watchedCount,
                    themeSpec = themeSpec,
                    onSelectFilter = { activeWatchFilter = it },
                    modifier = Modifier
                        .widthIn(max = maxContentWidth)
                        .padding(top = 6.dp)
                )
            }
        }

        if (latestFailedDownload != null && latestErrorKey != dismissedErrorKey) {
            DownloadErrorBanner(
                episodeEntry = latestFailedDownload.first,
                errorMessage = latestFailedDownload.second,
                themeSpec = themeSpec,
                onRetry = {
                    dismissedErrorKey = null
                    onEpisodeDownloadTap(latestFailedDownload.first, Offset.Zero)
                },
                onDismiss = {
                    dismissedErrorKey = latestErrorKey
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = maxContentWidth)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("season_download_error_banner")
            )
        }
    }
}

@Composable
private fun DownloadErrorBanner(
    episodeEntry: SealPlaylistEntry,
    errorMessage: String,
    themeSpec: CelestialThemeSpec,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bannerShape = RoundedCornerShape(20.dp)
    val errorColor = MaterialTheme.colorScheme.error
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(
                themeSpec.surfaceElevatedColor.copy(alpha = 0.96f)
            )
            .border(
                width = 1.4.dp,
                color = errorColor.copy(alpha = 0.78f),
                shape = bannerShape
            )
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
    ) {
        Icon(
            imageVector = CelestialIcons.CloudOff,
            contentDescription = null,
            tint = errorColor,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.download_error_banner_title, episodeEntry.index),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = themeSpec.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = themeSpec.hintTextColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        val retryShape = RoundedCornerShape(14.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(retryShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            themeSpec.ctaTopColor,
                            themeSpec.ctaMidColor,
                            themeSpec.ctaBottomColor
                        )
                    )
                )
                .border(1.dp, themeSpec.ctaBorderTopColor, retryShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = Color.White),
                    onClick = onRetry
                )
                .padding(horizontal = 12.dp)
                .testTag("download_error_retry_button")
        ) {
            Text(
                text = stringResource(R.string.playlist_retry),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                ),
                color = Color.White
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("download_error_dismiss_button")
        ) {
            Icon(
                imageVector = CelestialIcons.Close,
                contentDescription = stringResource(R.string.download_error_dismiss),
                tint = themeSpec.hintTextColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SeasonPlaylistHeaderBanner(
    seasonNumber: Int,
    subtitle: String,
    statusPillText: String,
    totalEpisodes: Int,
    downloadedCount: Int,
    seasonBatchDownload: SeasonBatchDownloadState,
    showDownloadControls: Boolean,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onDownloadSeason: () -> Unit,
    onCancelSeasonDownload: () -> Unit,
    onBoundsMeasured: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    var bannerCenter by remember { mutableStateOf(Offset.Zero) }
    val bannerShape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                bannerCenter = Offset(
                    pos.x + coords.size.width / 2f,
                    pos.y + coords.size.height / 2f
                )
                onBoundsMeasured(
                    Rect(
                        left = pos.x,
                        top = pos.y,
                        right = pos.x + coords.size.width.toFloat(),
                        bottom = pos.y + coords.size.height.toFloat()
                    )
                )
            }
            .softAmbientBacklight(
                mode = themeSpec.mode,
                intensity = 0.55f * (1f - themeSpec.solarBacklightIntensity),
                pulse = glowPulse,
                cornerRadius = 22.dp
            )
            .proceduralEclipseLighting(
                intensity = themeSpec.solarBacklightIntensity,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = bannerCenter,
                timeSec = timeSec,
                cornerRadius = 22.dp
            )
            .clip(bannerShape)
            .background(
                brush = Brush.verticalGradient(
                    listOf(
                        themeSpec.surfaceElevatedColor.copy(alpha = if (themeSpec.isDark) 0.90f else 0.94f),
                        themeSpec.surfaceColor.copy(alpha = if (themeSpec.isDark) 0.86f else 0.90f)
                    )
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        themeSpec.ctaBorderBottomColor,
                        themeSpec.ctaBorderTopColor,
                        themeSpec.surfaceBorderColor
                    )
                ),
                shape = bannerShape
            )
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${stringResource(R.string.season_word)} $seasonNumber",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 1.sp
                ),
                color = themeSpec.accentColor
            )
            Surface(
                color = themeSpec.accentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, themeSpec.accentColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = statusPillText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = themeSpec.onSurfaceColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                color = themeSpec.onSurfaceColor.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showDownloadControls) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.season_storage_folder_hint, seasonNumber),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                ),
                color = themeSpec.hintTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))

            val remainingCount = (totalEpisodes - downloadedCount).coerceAtLeast(0)
            when (seasonBatchDownload) {
                is SeasonBatchDownloadState.Running -> {
                    val epPct = seasonBatchDownload.currentPercent.roundToInt().coerceIn(0, 100)
                    val overallFraction = (
                        (seasonBatchDownload.completedCount + (seasonBatchDownload.currentPercent / 100f)) /
                            seasonBatchDownload.totalCount.coerceAtLeast(1).toFloat()
                        ).coerceIn(0f, 1f)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.season_download_in_progress,
                                    (seasonBatchDownload.completedCount + 1).coerceAtMost(seasonBatchDownload.totalCount),
                                    seasonBatchDownload.totalCount,
                                    seasonBatchDownload.currentEpisodeIndex,
                                    epPct
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                ),
                                color = themeSpec.accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { overallFraction },
                                color = themeSpec.accentColor,
                                trackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                        Surface(
                            color = themeSpec.surfaceColor.copy(alpha = 0.86f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, themeSpec.surfaceBorderColor.copy(alpha = 0.65f))
                        ) {
                            IconButton(
                                onClick = onCancelSeasonDownload,
                                modifier = Modifier.testTag("season_cancel_download_button")
                            ) {
                                Icon(
                                    imageVector = CelestialIcons.Close,
                                    contentDescription = stringResource(R.string.cd_cancel_season_download),
                                    tint = themeSpec.accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                is SeasonBatchDownloadState.Idle -> {
                    if (remainingCount == 0) {
                        val doneShape = RoundedCornerShape(16.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(doneShape)
                                .background(themeSpec.accentColor.copy(alpha = 0.14f))
                                .border(1.dp, themeSpec.accentColor.copy(alpha = 0.55f), doneShape)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("season_all_downloaded_badge")
                        ) {
                            Icon(
                                imageVector = CelestialIcons.Check,
                                contentDescription = null,
                                tint = themeSpec.accentColor,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.season_download_completed_all),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = themeSpec.onSurfaceColor
                            )
                        }
                    } else {
                        val btnShape = RoundedCornerShape(18.dp)
                        val buttonText = if (downloadedCount > 0) {
                            stringResource(R.string.season_download_all_remaining, remainingCount)
                        } else {
                            stringResource(R.string.season_download_all_cta, totalEpisodes)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(btnShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            themeSpec.ctaTopColor,
                                            themeSpec.ctaMidColor,
                                            themeSpec.ctaBottomColor
                                        )
                                    )
                                )
                                .border(1.3.dp, themeSpec.ctaBorderTopColor, btnShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = Color.White),
                                    onClick = onDownloadSeason
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("season_download_all_button")
                        ) {
                            Icon(
                                imageVector = CelestialIcons.Download,
                                contentDescription = stringResource(R.string.cd_download_season),
                                tint = themeSpec.ctaBorderTopColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = buttonText,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemedStatusCard(
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var centerRoot by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(26.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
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
                cornerRadius = 26.dp
            )
            .proceduralEclipseLighting(
                intensity = themeSpec.solarBacklightIntensity,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = centerRoot,
                timeSec = timeSec,
                cornerRadius = 26.dp
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        themeSpec.surfaceElevatedColor.copy(alpha = if (themeSpec.isDark) 0.92f else 0.95f),
                        themeSpec.surfaceColor.copy(alpha = if (themeSpec.isDark) 0.88f else 0.92f)
                    )
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        themeSpec.ctaBorderTopColor,
                        themeSpec.surfaceBorderColor.copy(alpha = 0.72f),
                        themeSpec.ctaBorderBottomColor
                    )
                ),
                shape = shape
            )
            .padding(24.dp)
    ) {
        content()
    }
}

@Composable
private fun WatchFilterSelectorBar(
    selectedFilter: EpisodeWatchFilter,
    inProgressCount: Int,
    watchedCount: Int,
    themeSpec: CelestialThemeSpec,
    onSelectFilter: (EpisodeWatchFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val chips = listOf(
        Triple(
            EpisodeWatchFilter.ALL,
            stringResource(R.string.watch_filter_all),
            "watch_filter_all"
        ),
        Triple(
            EpisodeWatchFilter.UNWATCHED,
            stringResource(R.string.watch_filter_unwatched),
            "watch_filter_unwatched"
        ),
        Triple(
            EpisodeWatchFilter.IN_PROGRESS,
            stringResource(R.string.watch_filter_in_progress, inProgressCount),
            "watch_filter_in_progress"
        ),
        Triple(
            EpisodeWatchFilter.WATCHED,
            stringResource(R.string.watch_filter_watched, watchedCount),
            "watch_filter_watched"
        )
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 18.dp)
    ) {
        chips.forEach { (filter, label, tag) ->
            val isSelected = selectedFilter == filter
            val chipShape = RoundedCornerShape(18.dp)
            val icon = when (filter) {
                EpisodeWatchFilter.ALL -> null
                EpisodeWatchFilter.UNWATCHED -> CelestialIcons.PlayCircleOutline
                EpisodeWatchFilter.IN_PROGRESS -> CelestialIcons.Schedule
                EpisodeWatchFilter.WATCHED -> CelestialIcons.Visibility
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(chipShape)
                    .background(
                        if (isSelected) {
                            themeSpec.accentColor.copy(alpha = 0.24f)
                        } else {
                            themeSpec.surfaceColor.copy(alpha = if (themeSpec.isDark) 0.86f else 0.90f)
                        }
                    )
                    .border(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) {
                            themeSpec.accentColor
                        } else {
                            themeSpec.surfaceBorderColor.copy(alpha = 0.56f)
                        },
                        shape = chipShape
                    )
                    .semantics { role = Role.Tab }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = themeSpec.accentColor),
                        onClick = { onSelectFilter(filter) }
                    )
                    .padding(horizontal = 13.dp, vertical = 7.dp)
                    .testTag(tag)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) themeSpec.accentColor else themeSpec.hintTextColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = if (isSelected) themeSpec.onSurfaceColor else themeSpec.hintTextColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
