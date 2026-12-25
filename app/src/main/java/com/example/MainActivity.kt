package com.example

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.player.EpisodePlayerUiState
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.EquestriaHubTheme
import com.example.ui.title.TitleScreen
import com.example.ui.title.TitleViewModel

class MainActivity : ComponentActivity() {

    private val titleViewModel: TitleViewModel by viewModels()

    private var latestPlayerBounds = Rect()

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_PIP_MEDIA_CONTROL) return
            when (intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)) {
                CONTROL_TYPE_PLAY_PAUSE -> titleViewModel.togglePlayPause()
                CONTROL_TYPE_PREV -> titleViewModel.playPreviousEpisode()
                CONTROL_TYPE_NEXT -> titleViewModel.playNextEpisode()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            IntentFilter(ACTION_PIP_MEDIA_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val maybeCelestialMode by titleViewModel.celestialMode.collectAsStateWithLifecycle()
            val destination by titleViewModel.destination.collectAsStateWithLifecycle()
            val seasonPlaylists by titleViewModel.seasonPlaylists.collectAsStateWithLifecycle()
            val episodeDownloads by titleViewModel.episodeDownloads.collectAsStateWithLifecycle()
            val episodeWatchProgress by titleViewModel.episodeWatchProgress.collectAsStateWithLifecycle()
            val seasonBatchDownloads by titleViewModel.seasonBatchDownloads.collectAsStateWithLifecycle()
            val playerUiState by titleViewModel.playerUiState.collectAsStateWithLifecycle()
            val isPlayerPlaying by titleViewModel.isPlayerPlaying.collectAsStateWithLifecycle()
            val playerVideoSize by titleViewModel.playerVideoSize.collectAsStateWithLifecycle()
            var isInPipMode by remember { mutableStateOf(isInPictureInPictureModeSafe()) }

            DisposableEffect(this) {
                val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
                    isInPipMode = info.isInPictureInPictureMode
                    if (!info.isInPictureInPictureMode &&
                        !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    ) {
                        // User dismissed the floating PiP window instead of restoring fullscreen
                        titleViewModel.playbackController.exoPlayer.pause()
                    }
                }
                addOnPictureInPictureModeChangedListener(listener)
                onDispose {
                    removeOnPictureInPictureModeChangedListener(listener)
                }
            }

            LaunchedEffect(playerUiState, isPlayerPlaying, playerVideoSize) {
                updatePipParams(
                    playerUiState = playerUiState,
                    isPlaying = isPlayerPlaying,
                    videoSize = playerVideoSize,
                    sourceRect = latestPlayerBounds
                )
            }

            val celestialMode = maybeCelestialMode
            if (celestialMode != null) {
                LaunchedEffect(celestialMode) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = if (celestialMode == CelestialMode.SUN) {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        } else {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        }
                    )
                }
                EquestriaHubTheme(celestialMode = celestialMode) {
                    TitleScreen(
                        celestialMode = celestialMode,
                        destination = destination,
                        seasonPlaylists = seasonPlaylists,
                        episodeDownloads = episodeDownloads,
                        episodeWatchProgress = episodeWatchProgress,
                        seasonBatchDownloads = seasonBatchDownloads,
                        playerUiState = playerUiState,
                        playbackController = titleViewModel.playbackController,
                        isPlayerPlaying = isPlayerPlaying,
                        isInPipMode = isInPipMode,
                        onCycleCelestialMode = titleViewModel::cycleCelestialMode,
                        onOpenSeasonHub = titleViewModel::openSeasonHub,
                        onReturnToTitle = titleViewModel::returnToTitle,
                        onPreloadSeasonPlaylist = titleViewModel::preloadSeasonPlaylist,
                        onOpenSeasonPlaylist = titleViewModel::openSeasonPlaylist,
                        onRefreshSeasonPlaylist = titleViewModel::refreshSeasonPlaylist,
                        onReturnToSeasonsList = titleViewModel::returnToSeasonsList,
                        onDownloadEpisode = titleViewModel::downloadEpisode,
                        onCancelEpisodeDownload = titleViewModel::cancelEpisodeDownload,
                        onToggleEpisodeWatched = titleViewModel::toggleEpisodeWatched,
                        onDownloadEntireSeason = titleViewModel::downloadEntireSeason,
                        onCancelSeasonDownload = titleViewModel::cancelSeasonDownload,
                        onOpenEpisodePlayer = titleViewModel::openEpisodePlayer,
                        onSelectEpisodeInPlayer = titleViewModel::selectEpisodeInPlayer,
                        onPreviousEpisode = titleViewModel::playPreviousEpisode,
                        onNextEpisode = titleViewModel::playNextEpisode,
                        onToggleCurrentEpisodeWatched = titleViewModel::toggleCurrentEpisodeWatchedInPlayer,
                        onDownloadCurrentEpisodeInPlayer = titleViewModel::downloadCurrentEpisodeInPlayer,
                        onCancelCurrentDownloadInPlayer = titleViewModel::cancelCurrentDownloadInPlayer,
                        onRetryEpisode = titleViewModel::retryCurrentEpisode,
                        onPlayerBoundsChanged = { bounds ->
                            latestPlayerBounds = bounds
                            updatePipParams(
                                playerUiState = titleViewModel.playerUiState.value,
                                isPlaying = titleViewModel.isPlayerPlaying.value,
                                videoSize = titleViewModel.playerVideoSize.value,
                                sourceRect = bounds
                            )
                        },
                        onClosePlayer = titleViewModel::closeEpisodePlayer,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val activePlayer = titleViewModel.playerUiState.value ?: return
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            enterPictureInPictureMode(
                buildPipParams(
                    playerUiState = activePlayer,
                    isPlaying = titleViewModel.isPlayerPlaying.value,
                    videoSize = titleViewModel.playerVideoSize.value,
                    sourceRect = latestPlayerBounds
                )
            )
        }
    }

    override fun onStop() {
        titleViewModel.saveCurrentPlaybackProgress()
        super.onStop()
    }

    override fun onDestroy() {
        titleViewModel.saveCurrentPlaybackProgress()
        runCatching { unregisterReceiver(pipActionReceiver) }
        super.onDestroy()
    }

    private fun isInPictureInPictureModeSafe(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
    }

    private fun updatePipParams(
        playerUiState: EpisodePlayerUiState?,
        isPlaying: Boolean,
        videoSize: Pair<Int, Int>,
        sourceRect: Rect
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            setPictureInPictureParams(
                buildPipParams(
                    playerUiState = playerUiState,
                    isPlaying = isPlaying,
                    videoSize = videoSize,
                    sourceRect = sourceRect
                )
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(
        playerUiState: EpisodePlayerUiState?,
        isPlaying: Boolean,
        videoSize: Pair<Int, Int>,
        sourceRect: Rect
    ): PictureInPictureParams {
        val rawRatio = if (videoSize.first > 0 && videoSize.second > 0) {
            videoSize.first.toFloat() / videoSize.second.toFloat()
        } else {
            16f / 9f
        }
        val clampedRatio = rawRatio.coerceIn(0.45f, 2.35f)
        val aspectRatio = Rational((clampedRatio * 1000f).toInt(), 1000)

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(aspectRatio)

        if (sourceRect.width() > 0 && sourceRect.height() > 0) {
            builder.setSourceRectHint(sourceRect)
        }

        if (playerUiState != null) {
            val actions = listOf(
                createPipAction(
                    iconRes = R.drawable.ic_pip_prev,
                    title = getString(R.string.player_pip_prev),
                    controlType = CONTROL_TYPE_PREV,
                    requestCode = 101
                ).apply { isEnabled = playerUiState.hasPrevious },
                createPipAction(
                    iconRes = if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
                    title = getString(if (isPlaying) R.string.player_pip_pause else R.string.player_pip_play),
                    controlType = CONTROL_TYPE_PLAY_PAUSE,
                    requestCode = 102
                ),
                createPipAction(
                    iconRes = R.drawable.ic_pip_next,
                    title = getString(R.string.player_pip_next),
                    controlType = CONTROL_TYPE_NEXT,
                    requestCode = 103
                ).apply { isEnabled = playerUiState.hasNext }
            )
            builder.setActions(actions)
        } else {
            builder.setActions(emptyList())
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(playerUiState != null)
            builder.setSeamlessResizeEnabled(true)
        }

        return builder.build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createPipAction(
        iconRes: Int,
        title: String,
        controlType: Int,
        requestCode: Int
    ): RemoteAction {
        val intent = Intent(ACTION_PIP_MEDIA_CONTROL).apply {
            setPackage(packageName)
            putExtra(EXTRA_CONTROL_TYPE, controlType)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(
            Icon.createWithResource(this, iconRes),
            title,
            title,
            pendingIntent
        )
    }

    companion object {
        private const val ACTION_PIP_MEDIA_CONTROL = "com.example.ACTION_PIP_MEDIA_CONTROL"
        private const val EXTRA_CONTROL_TYPE = "control_type"
        private const val CONTROL_TYPE_PLAY_PAUSE = 1
        private const val CONTROL_TYPE_PREV = 2
        private const val CONTROL_TYPE_NEXT = 3
    }
}

@Preview(showBackground = true)
@Composable
fun TitleScreenPreview() {
    EquestriaHubTheme(celestialMode = CelestialMode.ECLIPSE) {
        TitleScreen(
            celestialMode = CelestialMode.ECLIPSE,
            onCycleCelestialMode = {}
        )
    }
}
