package com.example.ui.player

import com.example.engine.seal.LocalEpisodeFile
import com.example.engine.seal.SealPlaylistEntry
import com.example.ui.season.EpisodeDownloadUiState

sealed interface PlayerStreamState {
    data object Loading : PlayerStreamState
    data class Ready(val localFile: LocalEpisodeFile) : PlayerStreamState
    data class Downloading(val progressPercent: Float) : PlayerStreamState
    data object NotDownloaded : PlayerStreamState
    data class Error(val message: String) : PlayerStreamState
}

data class EpisodePlayerUiState(
    val seasonNumber: Int,
    val episodes: List<SealPlaylistEntry>,
    val currentEpisodeIndex: Int,
    val episodeDownloads: Map<Int, EpisodeDownloadUiState> = emptyMap(),
    val watchProgress: Map<Int, EpisodeWatchProgress> = emptyMap(),
    val streamState: PlayerStreamState = PlayerStreamState.Loading,
    val resumedFromMs: Long? = null
) {
    val currentEpisode: SealPlaylistEntry
        get() = episodes[currentEpisodeIndex.coerceIn(0, episodes.lastIndex)]

    val currentWatchProgress: EpisodeWatchProgress
        get() = watchProgress[currentEpisode.index] ?: EpisodeWatchProgress()

    val hasPrevious: Boolean
        get() = currentEpisodeIndex > 0

    val hasNext: Boolean
        get() = currentEpisodeIndex < episodes.lastIndex
}
