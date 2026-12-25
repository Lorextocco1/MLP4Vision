package com.example.ui.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.engine.seal.EpisodeDownloadCoordinator
import com.example.engine.seal.SealPlaylistEntry
import com.example.ui.season.EpisodeDownloadUiState
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Application-scoped Media3 ExoPlayer & session controller for offline playback of
 * Seal-downloaded episode files across orientation shifts, PiP, Notification Panel controls,
 * and persistent resume/watched tracking.
 */
@OptIn(UnstableApi::class)
class EpisodePlaybackController(
    private val appContext: Context,
    private val downloadCoordinator: EpisodeDownloadCoordinator,
    private val watchRepository: EpisodeWatchRepository
) {
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playerUiState = MutableStateFlow<EpisodePlayerUiState?>(null)
    val playerUiState: StateFlow<EpisodePlayerUiState?> = _playerUiState.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _videoSize = MutableStateFlow(16 to 9)
    val videoSize: StateFlow<Pair<Int, Int>> = _videoSize.asStateFlow()

    private var mediaControllerFuture: ListenableFuture<MediaController>? = null
    private var progressSaveJob: Job? = null

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            // Enforce 1080p max, highest audio bitrate, and ZERO subtitles
            trackSelectionParameters = trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .setMaxVideoSize(1920, 1080)
                .setMaxAudioBitrate(Int.MAX_VALUE)
                .build()

            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                    _isPlaying.value = isPlayingNow
                    if (isPlayingNow) {
                        startPeriodicProgressSaver()
                    } else {
                        stopPeriodicProgressSaver()
                        saveCurrentPlaybackPositionNow()
                    }
                }

                override fun onVideoSizeChanged(size: VideoSize) {
                    if (size.width > 0 && size.height > 0) {
                        _videoSize.value = size.width to size.height
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        stopPeriodicProgressSaver()
                        val current = _playerUiState.value
                        if (current != null) {
                            val totalDuration = resolvePlayerDurationMs(current)
                            watchRepository.markCompleted(
                                seasonNumber = current.seasonNumber,
                                episodeIndex = current.currentEpisode.index,
                                durationMs = totalDuration
                            )
                            if (current.hasNext) {
                                playNextEpisode(savePreviousPosition = false)
                            }
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    stopPeriodicProgressSaver()
                    val current = _playerUiState.value ?: return
                    downloadCoordinator.syncDownloadedEpisodes(current.seasonNumber)
                    val message = error.localizedMessage
                        ?: "Errore durante la riproduzione del file locale"
                    _playerUiState.update { state ->
                        state?.copy(streamState = PlayerStreamState.Error(message))
                    }
                }
            })
        }

    init {
        controllerScope.launch {
            downloadCoordinator.episodeDownloads.collect { allDownloads ->
                syncPlayerDownloadMap(allDownloads)
            }
        }
        controllerScope.launch {
            watchRepository.watchProgress.collect { allWatch ->
                val current = _playerUiState.value ?: return@collect
                val seasonWatch = allWatch[current.seasonNumber].orEmpty()
                if (seasonWatch != current.watchProgress) {
                    _playerUiState.update { state ->
                        state?.copy(watchProgress = seasonWatch)
                    }
                }
            }
        }
    }

    fun openEpisodePlayer(
        seasonNumber: Int,
        episodes: List<SealPlaylistEntry>,
        startIndex: Int
    ) {
        if (episodes.isEmpty()) return
        val clampedIndex = startIndex.coerceIn(0, episodes.lastIndex)
        val seasonDownloads = downloadCoordinator.episodeDownloads.value[seasonNumber].orEmpty()
        val seasonWatch = watchRepository.watchProgress.value[seasonNumber].orEmpty()
        val entry = episodes[clampedIndex]
        val initialState = resolveStreamStateFor(seasonDownloads[entry.index])
        val resumeMs = resolveResumePositionMs(seasonNumber, entry.index)

        _playerUiState.value = EpisodePlayerUiState(
            seasonNumber = seasonNumber,
            episodes = episodes,
            currentEpisodeIndex = clampedIndex,
            episodeDownloads = seasonDownloads,
            watchProgress = seasonWatch,
            streamState = initialState,
            resumedFromMs = resumeMs.takeIf { it > 0L }
        )

        if (initialState is PlayerStreamState.Ready) {
            prepareLocalEpisode(
                seasonNumber = seasonNumber,
                episode = entry,
                uri = initialState.localFile.uri,
                startPositionMs = resumeMs
            )
        } else {
            stopAndClear()
        }
    }

    fun selectEpisodeInPlayer(
        index: Int,
        savePreviousPosition: Boolean = true
    ) {
        val current = _playerUiState.value ?: return
        val clamped = index.coerceIn(0, current.episodes.lastIndex)
        if (clamped == current.currentEpisodeIndex && current.streamState is PlayerStreamState.Ready) {
            return
        }
        if (savePreviousPosition) {
            saveCurrentPlaybackPositionNow()
        }

        val seasonDownloads = downloadCoordinator.episodeDownloads.value[current.seasonNumber].orEmpty()
        val seasonWatch = watchRepository.watchProgress.value[current.seasonNumber].orEmpty()
        val entry = current.episodes[clamped]
        val nextStreamState = resolveStreamStateFor(seasonDownloads[entry.index])
        val resumeMs = resolveResumePositionMs(current.seasonNumber, entry.index)

        _playerUiState.value = current.copy(
            currentEpisodeIndex = clamped,
            episodeDownloads = seasonDownloads,
            watchProgress = seasonWatch,
            streamState = nextStreamState,
            resumedFromMs = resumeMs.takeIf { it > 0L }
        )
        if (nextStreamState is PlayerStreamState.Ready) {
            prepareLocalEpisode(
                seasonNumber = current.seasonNumber,
                episode = entry,
                uri = nextStreamState.localFile.uri,
                startPositionMs = resumeMs
            )
        } else {
            stopAndClear()
        }
    }

    fun playPreviousEpisode() {
        val current = _playerUiState.value ?: return
        if (current.hasPrevious) {
            selectEpisodeInPlayer(current.currentEpisodeIndex - 1)
        }
    }

    fun playNextEpisode(savePreviousPosition: Boolean = true) {
        val current = _playerUiState.value ?: return
        if (current.hasNext) {
            selectEpisodeInPlayer(
                index = current.currentEpisodeIndex + 1,
                savePreviousPosition = savePreviousPosition
            )
        }
    }

    fun togglePlayPause() {
        if (_playerUiState.value?.streamState !is PlayerStreamState.Ready) return
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun retryCurrentEpisode() {
        val current = _playerUiState.value ?: return
        val seasonDownloads = downloadCoordinator.episodeDownloads.value[current.seasonNumber].orEmpty()
        val seasonWatch = watchRepository.watchProgress.value[current.seasonNumber].orEmpty()
        val dlState = seasonDownloads[current.currentEpisode.index]
        if (dlState is EpisodeDownloadUiState.Downloaded) {
            val resumeMs = resolveResumePositionMs(current.seasonNumber, current.currentEpisode.index)
            _playerUiState.value = current.copy(
                episodeDownloads = seasonDownloads,
                watchProgress = seasonWatch,
                streamState = PlayerStreamState.Ready(dlState.localFile),
                resumedFromMs = resumeMs.takeIf { it > 0L }
            )
            prepareLocalEpisode(
                seasonNumber = current.seasonNumber,
                episode = current.currentEpisode,
                uri = dlState.localFile.uri,
                startPositionMs = resumeMs
            )
        } else {
            downloadCoordinator.downloadEpisode(current.seasonNumber, current.currentEpisode)
        }
    }

    fun saveCurrentPlaybackPositionNow() {
        val current = _playerUiState.value ?: return
        if (current.streamState !is PlayerStreamState.Ready) return
        val expectedMediaId = mediaIdFor(current.seasonNumber, current.currentEpisode.index)
        if (exoPlayer.currentMediaItem?.mediaId != expectedMediaId) return

        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = resolvePlayerDurationMs(current)
        if (pos > 0L) {
            watchRepository.savePlaybackPosition(
                seasonNumber = current.seasonNumber,
                episodeIndex = current.currentEpisode.index,
                positionMs = pos,
                durationMs = dur
            )
        }
    }

    fun closeEpisodePlayer() {
        stopPeriodicProgressSaver()
        saveCurrentPlaybackPositionNow()
        stopAndClear()
        _playerUiState.value = null
        releaseMediaSessionBinding()
    }

    fun seekBy(deltaMs: Long) {
        val duration = exoPlayer.duration
        val target = if (duration > 0L) {
            (exoPlayer.currentPosition + deltaMs).coerceIn(0L, duration)
        } else {
            (exoPlayer.currentPosition + deltaMs).coerceAtLeast(0L)
        }
        exoPlayer.seekTo(target)
        saveCurrentPlaybackPositionNow()
    }

    fun seekTo(positionMs: Long) {
        val duration = exoPlayer.duration
        val target = if (duration > 0L) {
            positionMs.coerceIn(0L, duration)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        exoPlayer.seekTo(target)
        saveCurrentPlaybackPositionNow()
    }

    private fun startPeriodicProgressSaver() {
        if (progressSaveJob?.isActive == true) return
        progressSaveJob = controllerScope.launch {
            while (isActive) {
                delay(2_000L)
                saveCurrentPlaybackPositionNow()
            }
        }
    }

    private fun stopPeriodicProgressSaver() {
        progressSaveJob?.cancel()
        progressSaveJob = null
    }

    private fun resolveResumePositionMs(seasonNumber: Int, episodeIndex: Int): Long {
        val saved = watchRepository.progressFor(seasonNumber, episodeIndex)
        return if (saved.isInProgress &&
            (saved.durationMs <= 0L || !EpisodeWatchProgress.shouldAutoMarkWatched(saved.positionMs, saved.durationMs))
        ) {
            saved.positionMs
        } else {
            0L
        }
    }

    private fun resolvePlayerDurationMs(state: EpisodePlayerUiState): Long {
        val playerDuration = exoPlayer.duration
        return if (playerDuration > 0L) {
            playerDuration
        } else {
            (state.currentEpisode.durationSec ?: 0) * 1000L
        }
    }

    private fun prepareLocalEpisode(
        seasonNumber: Int,
        episode: SealPlaylistEntry,
        uri: Uri,
        startPositionMs: Long
    ) {
        ensureMediaSessionBound()
        val artistLine = appContext.getString(R.string.notif_playback_artist_format, seasonNumber)
        val albumLine = appContext.getString(
            R.string.notif_playback_album_format,
            seasonNumber,
            episode.index
        )
        val artworkUri = episode.thumbnailUrl
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { Uri.parse(raw) }.getOrNull() }

        val metadata = MediaMetadata.Builder()
            .setTitle(episode.title)
            .setDisplayTitle(episode.title)
            .setArtist(artistLine)
            .setSubtitle(artistLine)
            .setAlbumTitle(albumLine)
            .setArtworkUri(artworkUri)
            .build()

        val mediaItem = MediaItem.Builder()
            .setMediaId(mediaIdFor(seasonNumber, episode.index))
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()

        if (startPositionMs > 0L) {
            exoPlayer.setMediaItem(mediaItem, startPositionMs)
        } else {
            exoPlayer.setMediaItem(mediaItem)
        }
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
    }

    private fun ensureMediaSessionBound() {
        if (mediaControllerFuture != null) return
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, EpisodePlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }
            },
            ContextCompat.getMainExecutor(appContext)
        )
        mediaControllerFuture = future
    }

    private fun releaseMediaSessionBinding() {
        mediaControllerFuture?.let { future ->
            MediaController.releaseFuture(future)
            mediaControllerFuture = null
        }
        runCatching {
            appContext.stopService(Intent(appContext, EpisodePlaybackService::class.java))
        }
    }

    private fun syncPlayerDownloadMap(allDownloads: Map<Int, Map<Int, EpisodeDownloadUiState>>) {
        val currentPlayer = _playerUiState.value ?: return
        val seasonDownloads = allDownloads[currentPlayer.seasonNumber].orEmpty()
        val seasonWatch = watchRepository.watchProgress.value[currentPlayer.seasonNumber].orEmpty()
        val currentEpState = seasonDownloads[currentPlayer.currentEpisode.index]
        val resolvedStream = resolveStreamStateFor(currentEpState)
        val wasReady = currentPlayer.streamState is PlayerStreamState.Ready
        val resumeMs = if (!wasReady && resolvedStream is PlayerStreamState.Ready) {
            resolveResumePositionMs(currentPlayer.seasonNumber, currentPlayer.currentEpisode.index)
        } else {
            currentPlayer.resumedFromMs ?: 0L
        }

        _playerUiState.value = currentPlayer.copy(
            episodeDownloads = seasonDownloads,
            watchProgress = seasonWatch,
            streamState = resolvedStream,
            resumedFromMs = resumeMs.takeIf { it > 0L }
        )

        if (!wasReady && resolvedStream is PlayerStreamState.Ready) {
            prepareLocalEpisode(
                seasonNumber = currentPlayer.seasonNumber,
                episode = currentPlayer.currentEpisode,
                uri = resolvedStream.localFile.uri,
                startPositionMs = resumeMs
            )
        } else if (wasReady && resolvedStream !is PlayerStreamState.Ready) {
            stopAndClear()
        }
    }

    private fun resolveStreamStateFor(downloadState: EpisodeDownloadUiState?): PlayerStreamState {
        return when (downloadState) {
            is EpisodeDownloadUiState.Downloaded -> PlayerStreamState.Ready(downloadState.localFile)
            is EpisodeDownloadUiState.Downloading -> PlayerStreamState.Downloading(downloadState.progressPercent)
            is EpisodeDownloadUiState.Queued -> PlayerStreamState.Downloading(0f)
            is EpisodeDownloadUiState.Error -> PlayerStreamState.Error(downloadState.message)
            is EpisodeDownloadUiState.NotDownloaded,
            null -> PlayerStreamState.NotDownloaded
        }
    }

    private fun mediaIdFor(seasonNumber: Int, episodeIndex: Int): String =
        "mlp4v_s${seasonNumber}_ep${episodeIndex}"

    fun stopAndClear() {
        exoPlayer.playWhenReady = false
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _isPlaying.value = false
    }
}
