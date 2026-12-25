package com.example.ui.season

import com.example.engine.seal.LocalEpisodeFile
import com.example.engine.seal.SealPlaylistEntry

sealed interface EpisodeDownloadUiState {
    data object NotDownloaded : EpisodeDownloadUiState
    data object Queued : EpisodeDownloadUiState
    data class Downloading(val progressPercent: Float) : EpisodeDownloadUiState
    data class Downloaded(val localFile: LocalEpisodeFile) : EpisodeDownloadUiState
    data class Error(val message: String) : EpisodeDownloadUiState
}

sealed interface SeasonBatchDownloadState {
    data object Idle : SeasonBatchDownloadState
    data class Running(
        val completedCount: Int,
        val totalCount: Int,
        val currentEpisodeIndex: Int,
        val currentPercent: Float
    ) : SeasonBatchDownloadState
}

sealed interface SeasonPlaylistUiState {
    data object Loading : SeasonPlaylistUiState
    data class Success(
        val seasonNumber: Int,
        val playlistTitle: String,
        val entries: List<SealPlaylistEntry>
    ) : SeasonPlaylistUiState

    data class Error(val message: String) : SeasonPlaylistUiState
    data class EmptySlot(val seasonNumber: Int) : SeasonPlaylistUiState
}

enum class EpisodeWatchFilter {
    ALL,
    UNWATCHED,
    IN_PROGRESS,
    WATCHED
}
