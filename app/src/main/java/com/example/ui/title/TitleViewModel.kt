package com.example.ui.title

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EquestriaApplication
import com.example.engine.seal.SealPlaylistEntry
import com.example.ui.player.EpisodePlaybackController
import com.example.ui.player.EpisodePlayerUiState
import com.example.ui.player.EpisodeWatchProgress
import com.example.ui.season.EpisodeDownloadUiState
import com.example.ui.season.SeasonBatchDownloadState
import com.example.ui.season.SeasonCatalog
import com.example.ui.season.SeasonPlaylistUiState
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.CelestialPreferencesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HubDestination {
    data object Title : HubDestination
    data object SeasonsList : HubDestination
    data class SeasonPlaylist(val seasonNumber: Int) : HubDestination
}

class TitleViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EquestriaApplication
    private val preferencesRepository = CelestialPreferencesRepository(application)
    private val sealEngineManager = app.sealEngineManager
    private val downloadCoordinator = app.downloadCoordinator
    private val watchRepository = app.watchRepository

    val playbackController: EpisodePlaybackController = app.playbackController

    private val _celestialMode = MutableStateFlow<CelestialMode?>(null)
    val celestialMode: StateFlow<CelestialMode?> = _celestialMode.asStateFlow()

    private val _destination = MutableStateFlow<HubDestination>(HubDestination.Title)
    val destination: StateFlow<HubDestination> = _destination.asStateFlow()

    private val _seasonPlaylists = MutableStateFlow<Map<Int, SeasonPlaylistUiState>>(emptyMap())
    val seasonPlaylists: StateFlow<Map<Int, SeasonPlaylistUiState>> = _seasonPlaylists.asStateFlow()

    val episodeDownloads: StateFlow<Map<Int, Map<Int, EpisodeDownloadUiState>>> =
        downloadCoordinator.episodeDownloads

    val episodeWatchProgress: StateFlow<Map<Int, Map<Int, EpisodeWatchProgress>>> =
        watchRepository.watchProgress

    val seasonBatchDownloads: StateFlow<Map<Int, SeasonBatchDownloadState>> =
        downloadCoordinator.seasonBatchDownloads

    val playerUiState: StateFlow<EpisodePlayerUiState?> = playbackController.playerUiState
    val isPlayerPlaying: StateFlow<Boolean> = playbackController.isPlaying
    val playerVideoSize: StateFlow<Pair<Int, Int>> = playbackController.videoSize

    private val playlistJobs = mutableMapOf<Int, Job>()

    init {
        viewModelScope.launch {
            val savedMode = preferencesRepository.celestialModeFlow.first()
            if (_celestialMode.value == null) {
                _celestialMode.value = savedMode
            }
        }
    }

    fun cycleCelestialMode() {
        val current = _celestialMode.value ?: CelestialMode.ECLIPSE
        val next = current.next()
        _celestialMode.value = next
        viewModelScope.launch {
            preferencesRepository.saveCelestialMode(next)
        }
    }

    fun openSeasonHub() {
        _destination.value = HubDestination.SeasonsList
    }

    fun returnToTitle() {
        closeEpisodePlayer()
        _destination.value = HubDestination.Title
    }

    fun preloadSeasonPlaylist(seasonNumber: Int) {
        loadSeasonPlaylist(seasonNumber = seasonNumber, forceRefresh = false)
        syncDownloadedEpisodes(seasonNumber)
    }

    fun openSeasonPlaylist(seasonNumber: Int) {
        _destination.value = HubDestination.SeasonPlaylist(seasonNumber)
        loadSeasonPlaylist(seasonNumber = seasonNumber, forceRefresh = false)
        syncDownloadedEpisodes(seasonNumber)
    }

    fun returnToSeasonsList() {
        closeEpisodePlayer()
        _destination.value = HubDestination.SeasonsList
    }

    fun refreshSeasonPlaylist(seasonNumber: Int) {
        loadSeasonPlaylist(seasonNumber = seasonNumber, forceRefresh = true)
        syncDownloadedEpisodes(seasonNumber)
    }

    fun syncDownloadedEpisodes(seasonNumber: Int) {
        downloadCoordinator.syncDownloadedEpisodes(seasonNumber)
    }

    fun downloadEpisode(seasonNumber: Int, entry: SealPlaylistEntry) {
        downloadCoordinator.downloadEpisode(seasonNumber, entry)
    }

    fun cancelEpisodeDownload(seasonNumber: Int, episodeIndex: Int) {
        downloadCoordinator.cancelEpisodeDownload(seasonNumber, episodeIndex)
    }

    fun toggleEpisodeWatched(seasonNumber: Int, episodeIndex: Int) {
        watchRepository.toggleWatched(seasonNumber, episodeIndex)
    }

    fun toggleCurrentEpisodeWatchedInPlayer() {
        val current = playerUiState.value ?: return
        watchRepository.toggleWatched(current.seasonNumber, current.currentEpisode.index)
    }

    fun saveCurrentPlaybackProgress() {
        playbackController.saveCurrentPlaybackPositionNow()
    }

    fun downloadEntireSeason(seasonNumber: Int) {
        val playlistSuccess = _seasonPlaylists.value[seasonNumber] as? SeasonPlaylistUiState.Success ?: return
        downloadCoordinator.downloadEntireSeason(seasonNumber, playlistSuccess.entries)
    }

    fun cancelSeasonDownload(seasonNumber: Int) {
        val playlistSuccess = _seasonPlaylists.value[seasonNumber] as? SeasonPlaylistUiState.Success
        downloadCoordinator.cancelSeasonDownload(seasonNumber, playlistSuccess?.entries)
    }

    fun openEpisodePlayer(
        seasonNumber: Int,
        episodes: List<SealPlaylistEntry>,
        startIndex: Int
    ) {
        playbackController.openEpisodePlayer(seasonNumber, episodes, startIndex)
    }

    fun selectEpisodeInPlayer(index: Int) {
        playbackController.selectEpisodeInPlayer(index)
    }

    fun playPreviousEpisode() {
        playbackController.playPreviousEpisode()
    }

    fun playNextEpisode() {
        playbackController.playNextEpisode()
    }

    fun togglePlayPause() {
        playbackController.togglePlayPause()
    }

    fun downloadCurrentEpisodeInPlayer() {
        val current = playerUiState.value ?: return
        downloadCoordinator.downloadEpisode(current.seasonNumber, current.currentEpisode)
    }

    fun cancelCurrentDownloadInPlayer() {
        val current = playerUiState.value ?: return
        downloadCoordinator.cancelEpisodeDownload(current.seasonNumber, current.currentEpisode.index)
    }

    fun retryCurrentEpisode() {
        playbackController.retryCurrentEpisode()
    }

    fun closeEpisodePlayer() {
        playbackController.closeEpisodePlayer()
    }

    private fun loadSeasonPlaylist(seasonNumber: Int, forceRefresh: Boolean) {
        val playlistUrl = SeasonCatalog.playlistUrlFor(seasonNumber)
        if (playlistUrl == null) {
            _seasonPlaylists.update { it + (seasonNumber to SeasonPlaylistUiState.EmptySlot(seasonNumber)) }
            return
        }

        val currentState = _seasonPlaylists.value[seasonNumber]
        if (!forceRefresh && (currentState is SeasonPlaylistUiState.Success || currentState is SeasonPlaylistUiState.Loading)) {
            return
        }

        playlistJobs[seasonNumber]?.cancel()
        _seasonPlaylists.update { it + (seasonNumber to SeasonPlaylistUiState.Loading) }

        playlistJobs[seasonNumber] = viewModelScope.launch {
            val result = sealEngineManager.fetchPlaylist(
                playlistUrl = playlistUrl,
                processId = "season_${seasonNumber}_playlist"
            )
            result.fold(
                onSuccess = { playlistInfo ->
                    if (playlistInfo.entries.isEmpty()) {
                        _seasonPlaylists.update {
                            it + (seasonNumber to SeasonPlaylistUiState.Error(
                                "Nessun episodio disponibile trovato nella playlist."
                            ))
                        }
                    } else {
                        _seasonPlaylists.update {
                            it + (
                                seasonNumber to SeasonPlaylistUiState.Success(
                                    seasonNumber = seasonNumber,
                                    playlistTitle = playlistInfo.title,
                                    entries = playlistInfo.entries
                                )
                            )
                        }
                        syncDownloadedEpisodes(seasonNumber)
                    }
                },
                onFailure = { throwable ->
                    val detail = throwable.message?.takeIf { it.isNotBlank() }
                        ?: "Verifica la connessione Internet e riprova."
                    _seasonPlaylists.update {
                        it + (seasonNumber to SeasonPlaylistUiState.Error(detail))
                    }
                }
            )
        }
    }
}
