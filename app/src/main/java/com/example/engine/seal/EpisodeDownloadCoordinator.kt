package com.example.engine.seal

import android.content.Context
import com.example.ui.season.EpisodeDownloadUiState
import com.example.ui.season.SeasonBatchDownloadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DownloadNotificationSnapshot(
    val seasonNumber: Int,
    val episodeIndex: Int,
    val episodeTitle: String,
    val progressPercent: Float,
    val isPreparing: Boolean,
    val isBatch: Boolean,
    val batchCompletedCount: Int,
    val batchTotalCount: Int,
    val activeTasksCount: Int
)

sealed interface DownloadCompletionEvent {
    data class SingleSuccess(
        val seasonNumber: Int,
        val episodeIndex: Int,
        val episodeTitle: String
    ) : DownloadCompletionEvent

    data class SingleFailure(
        val seasonNumber: Int,
        val episodeIndex: Int,
        val episodeTitle: String,
        val errorMessage: String
    ) : DownloadCompletionEvent

    data class BatchCompleted(
        val seasonNumber: Int,
        val downloadedCount: Int
    ) : DownloadCompletionEvent
}

/**
 * Application-scoped download coordinator backed by SealEngineManager so episode and full-season
 * downloads survive backgrounding/minimization and feed live progress into EpisodeDownloadService.
 */
class EpisodeDownloadCoordinator(
    private val appContext: Context,
    private val sealEngineManager: SealEngineManager
) {
    private data class ActiveTaskProgress(
        val seasonNumber: Int,
        val episodeIndex: Int,
        val episodeTitle: String,
        val progressPercent: Float,
        val isPreparing: Boolean,
        val isBatch: Boolean,
        val batchCompletedCount: Int = 0,
        val batchTotalCount: Int = 0
    )

    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _episodeDownloads =
        MutableStateFlow<Map<Int, Map<Int, EpisodeDownloadUiState>>>(emptyMap())
    val episodeDownloads: StateFlow<Map<Int, Map<Int, EpisodeDownloadUiState>>> =
        _episodeDownloads.asStateFlow()

    private val _seasonBatchDownloads =
        MutableStateFlow<Map<Int, SeasonBatchDownloadState>>(emptyMap())
    val seasonBatchDownloads: StateFlow<Map<Int, SeasonBatchDownloadState>> =
        _seasonBatchDownloads.asStateFlow()

    private val _notificationSnapshot = MutableStateFlow<DownloadNotificationSnapshot?>(null)
    val notificationSnapshot: StateFlow<DownloadNotificationSnapshot?> =
        _notificationSnapshot.asStateFlow()

    private val _completionEvents =
        MutableSharedFlow<DownloadCompletionEvent>(extraBufferCapacity = 24)
    val completionEvents: SharedFlow<DownloadCompletionEvent> = _completionEvents.asSharedFlow()

    private val singleDownloadJobs = mutableMapOf<Pair<Int, Int>, Job>()
    private val seasonBatchJobs = mutableMapOf<Int, Job>()
    private val batchSkippedEpisodes = mutableMapOf<Int, MutableSet<Int>>()
    private val activeTasks = linkedMapOf<Pair<Int, Int>, ActiveTaskProgress>()

    fun syncDownloadedEpisodes(seasonNumber: Int) {
        coordinatorScope.launch {
            val scanned = sealEngineManager.storageManager.scanSeasonDownloadedEpisodes(seasonNumber)
            _episodeDownloads.update { allSeasons ->
                val currentSeasonMap = allSeasons[seasonNumber].orEmpty()
                val nextSeasonMap = linkedMapOf<Int, EpisodeDownloadUiState>()

                currentSeasonMap.forEach { (epIdx, state) ->
                    when (state) {
                        is EpisodeDownloadUiState.Queued,
                        is EpisodeDownloadUiState.Downloading,
                        is EpisodeDownloadUiState.Error -> nextSeasonMap[epIdx] = state
                        is EpisodeDownloadUiState.Downloaded -> {
                            scanned[epIdx]?.let { file ->
                                nextSeasonMap[epIdx] = EpisodeDownloadUiState.Downloaded(file)
                            }
                        }
                        is EpisodeDownloadUiState.NotDownloaded -> Unit
                    }
                }
                scanned.forEach { (epIdx, file) ->
                    val existing = nextSeasonMap[epIdx]
                    if (existing == null || existing is EpisodeDownloadUiState.Error) {
                        nextSeasonMap[epIdx] = EpisodeDownloadUiState.Downloaded(file)
                    }
                }

                allSeasons + (seasonNumber to nextSeasonMap)
            }
        }
    }

    fun downloadEpisode(seasonNumber: Int, entry: SealPlaylistEntry) {
        val currentState = _episodeDownloads.value[seasonNumber]?.get(entry.index)
        if (currentState is EpisodeDownloadUiState.Downloading ||
            currentState is EpisodeDownloadUiState.Downloaded ||
            currentState is EpisodeDownloadUiState.Queued
        ) {
            return
        }

        val key = seasonNumber to entry.index
        singleDownloadJobs[key]?.cancel()
        setEpisodeDownloadState(seasonNumber, entry.index, EpisodeDownloadUiState.Queued)
        activeTasks[key] = ActiveTaskProgress(
            seasonNumber = seasonNumber,
            episodeIndex = entry.index,
            episodeTitle = entry.title,
            progressPercent = 0f,
            isPreparing = true,
            isBatch = false
        )
        publishNotificationSnapshot()
        EpisodeDownloadService.start(appContext)

        singleDownloadJobs[key] = coordinatorScope.launch {
            val taskId = taskIdFor(seasonNumber, entry.index)
            try {
                sealEngineManager.downloadEpisode(
                    taskId = taskId,
                    seasonNumber = seasonNumber,
                    episode = entry
                ).collect { dlState ->
                    when (dlState) {
                        is SealDownloadState.Preparing -> {
                            setEpisodeDownloadState(
                                seasonNumber,
                                entry.index,
                                EpisodeDownloadUiState.Downloading(0f)
                            )
                            activeTasks[key] = ActiveTaskProgress(
                                seasonNumber = seasonNumber,
                                episodeIndex = entry.index,
                                episodeTitle = entry.title,
                                progressPercent = 0f,
                                isPreparing = true,
                                isBatch = false
                            )
                            publishNotificationSnapshot()
                        }
                        is SealDownloadState.Running -> {
                            setEpisodeDownloadState(
                                seasonNumber,
                                entry.index,
                                EpisodeDownloadUiState.Downloading(dlState.progressPercent)
                            )
                            activeTasks[key] = ActiveTaskProgress(
                                seasonNumber = seasonNumber,
                                episodeIndex = entry.index,
                                episodeTitle = entry.title,
                                progressPercent = dlState.progressPercent,
                                isPreparing = dlState.progressPercent <= 0f,
                                isBatch = false
                            )
                            publishNotificationSnapshot()
                        }
                        is SealDownloadState.Completed -> {
                            activeTasks.remove(key)
                            setEpisodeDownloadState(
                                seasonNumber,
                                entry.index,
                                EpisodeDownloadUiState.Downloaded(dlState.localFile)
                            )
                            publishNotificationSnapshot()
                            _completionEvents.tryEmit(
                                DownloadCompletionEvent.SingleSuccess(
                                    seasonNumber = seasonNumber,
                                    episodeIndex = entry.index,
                                    episodeTitle = entry.title
                                )
                            )
                        }
                        is SealDownloadState.Failed -> {
                            activeTasks.remove(key)
                            setEpisodeDownloadState(
                                seasonNumber,
                                entry.index,
                                EpisodeDownloadUiState.Error(dlState.message)
                            )
                            publishNotificationSnapshot()
                            _completionEvents.tryEmit(
                                DownloadCompletionEvent.SingleFailure(
                                    seasonNumber = seasonNumber,
                                    episodeIndex = entry.index,
                                    episodeTitle = entry.title,
                                    errorMessage = dlState.message
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                sealEngineManager.cancelDownload(taskId)
                activeTasks.remove(key)
                setEpisodeDownloadState(
                    seasonNumber,
                    entry.index,
                    EpisodeDownloadUiState.NotDownloaded
                )
                publishNotificationSnapshot()
                throw e
            } finally {
                activeTasks.remove(key)
                singleDownloadJobs.remove(key)
                publishNotificationSnapshot()
            }
        }
    }

    fun cancelEpisodeDownload(seasonNumber: Int, episodeIndex: Int) {
        val key = seasonNumber to episodeIndex
        val singleJob = singleDownloadJobs.remove(key)
        batchSkippedEpisodes.getOrPut(seasonNumber) { mutableSetOf() }.add(episodeIndex)
        activeTasks.remove(key)
        sealEngineManager.cancelDownload(taskIdFor(seasonNumber, episodeIndex))
        singleJob?.cancel()
        setEpisodeDownloadState(
            seasonNumber,
            episodeIndex,
            EpisodeDownloadUiState.NotDownloaded
        )
        publishNotificationSnapshot()
    }

    fun downloadEntireSeason(seasonNumber: Int, entries: List<SealPlaylistEntry>) {
        if (seasonBatchJobs[seasonNumber]?.isActive == true) return
        val currentMap = _episodeDownloads.value[seasonNumber].orEmpty()
        val pendingEntries = entries.filter { entry ->
            currentMap[entry.index] !is EpisodeDownloadUiState.Downloaded
        }
        if (pendingEntries.isEmpty()) return

        singleDownloadJobs.keys
            .filter { it.first == seasonNumber }
            .forEach { key ->
                singleDownloadJobs.remove(key)?.cancel()
                activeTasks.remove(key)
                sealEngineManager.cancelDownload(taskIdFor(key.first, key.second))
            }

        batchSkippedEpisodes[seasonNumber] = mutableSetOf()
        pendingEntries.forEach { entry ->
            setEpisodeDownloadState(seasonNumber, entry.index, EpisodeDownloadUiState.Queued)
        }

        val totalToDownload = pendingEntries.size
        val firstEntry = pendingEntries.first()
        val batchKey = seasonNumber to -1
        _seasonBatchDownloads.update {
            it + (
                seasonNumber to SeasonBatchDownloadState.Running(
                    completedCount = 0,
                    totalCount = totalToDownload,
                    currentEpisodeIndex = firstEntry.index,
                    currentPercent = 0f
                )
            )
        }
        activeTasks[batchKey] = ActiveTaskProgress(
            seasonNumber = seasonNumber,
            episodeIndex = firstEntry.index,
            episodeTitle = firstEntry.title,
            progressPercent = 0f,
            isPreparing = true,
            isBatch = true,
            batchCompletedCount = 0,
            batchTotalCount = totalToDownload
        )
        publishNotificationSnapshot()
        EpisodeDownloadService.start(appContext)

        seasonBatchJobs[seasonNumber] = coordinatorScope.launch {
            var completedCount = 0
            var succeededCount = 0
            var lastFailure: Pair<SealPlaylistEntry, String>? = null
            var wasCancelled = false
            try {
                for (entry in pendingEntries) {
                    if (batchSkippedEpisodes[seasonNumber]?.contains(entry.index) == true) {
                        completedCount++
                        continue
                    }

                    val taskId = taskIdFor(seasonNumber, entry.index)
                    _seasonBatchDownloads.update {
                        it + (
                            seasonNumber to SeasonBatchDownloadState.Running(
                                completedCount = completedCount,
                                totalCount = totalToDownload,
                                currentEpisodeIndex = entry.index,
                                currentPercent = 0f
                            )
                        )
                    }
                    setEpisodeDownloadState(
                        seasonNumber,
                        entry.index,
                        EpisodeDownloadUiState.Downloading(0f)
                    )
                    activeTasks[batchKey] = ActiveTaskProgress(
                        seasonNumber = seasonNumber,
                        episodeIndex = entry.index,
                        episodeTitle = entry.title,
                        progressPercent = 0f,
                        isPreparing = true,
                        isBatch = true,
                        batchCompletedCount = completedCount,
                        batchTotalCount = totalToDownload
                    )
                    publishNotificationSnapshot()

                    sealEngineManager.downloadEpisode(
                        taskId = taskId,
                        seasonNumber = seasonNumber,
                        episode = entry
                    ).collect { dlState ->
                        when (dlState) {
                            is SealDownloadState.Preparing -> {
                                setEpisodeDownloadState(
                                    seasonNumber,
                                    entry.index,
                                    EpisodeDownloadUiState.Downloading(0f)
                                )
                                activeTasks[batchKey] = ActiveTaskProgress(
                                    seasonNumber = seasonNumber,
                                    episodeIndex = entry.index,
                                    episodeTitle = entry.title,
                                    progressPercent = 0f,
                                    isPreparing = true,
                                    isBatch = true,
                                    batchCompletedCount = completedCount,
                                    batchTotalCount = totalToDownload
                                )
                                publishNotificationSnapshot()
                            }
                            is SealDownloadState.Running -> {
                                setEpisodeDownloadState(
                                    seasonNumber,
                                    entry.index,
                                    EpisodeDownloadUiState.Downloading(dlState.progressPercent)
                                )
                                _seasonBatchDownloads.update { map ->
                                    map + (
                                        seasonNumber to SeasonBatchDownloadState.Running(
                                            completedCount = completedCount,
                                            totalCount = totalToDownload,
                                            currentEpisodeIndex = entry.index,
                                            currentPercent = dlState.progressPercent
                                        )
                                    )
                                }
                                activeTasks[batchKey] = ActiveTaskProgress(
                                    seasonNumber = seasonNumber,
                                    episodeIndex = entry.index,
                                    episodeTitle = entry.title,
                                    progressPercent = dlState.progressPercent,
                                    isPreparing = dlState.progressPercent <= 0f,
                                    isBatch = true,
                                    batchCompletedCount = completedCount,
                                    batchTotalCount = totalToDownload
                                )
                                publishNotificationSnapshot()
                            }
                            is SealDownloadState.Completed -> {
                                succeededCount++
                                setEpisodeDownloadState(
                                    seasonNumber,
                                    entry.index,
                                    EpisodeDownloadUiState.Downloaded(dlState.localFile)
                                )
                            }
                            is SealDownloadState.Failed -> {
                                val wasSkipped = batchSkippedEpisodes[seasonNumber]?.contains(entry.index) == true
                                if (!wasSkipped) {
                                    lastFailure = entry to dlState.message
                                }
                                setEpisodeDownloadState(
                                    seasonNumber,
                                    entry.index,
                                    if (wasSkipped) {
                                        EpisodeDownloadUiState.NotDownloaded
                                    } else {
                                        EpisodeDownloadUiState.Error(dlState.message)
                                    }
                                )
                            }
                        }
                    }
                    completedCount++
                }
            } catch (e: CancellationException) {
                wasCancelled = true
                pendingEntries.forEach { entry ->
                    sealEngineManager.cancelDownload(taskIdFor(seasonNumber, entry.index))
                }
                throw e
            } finally {
                activeTasks.remove(batchKey)
                batchSkippedEpisodes.remove(seasonNumber)
                _episodeDownloads.update { all ->
                    val cleaned = all[seasonNumber].orEmpty().mapValues { (_, st) ->
                        if (st is EpisodeDownloadUiState.Queued || st is EpisodeDownloadUiState.Downloading) {
                            EpisodeDownloadUiState.NotDownloaded
                        } else {
                            st
                        }
                    }
                    all + (seasonNumber to cleaned)
                }
                _seasonBatchDownloads.update { it + (seasonNumber to SeasonBatchDownloadState.Idle) }
                seasonBatchJobs.remove(seasonNumber)
                publishNotificationSnapshot()
                syncDownloadedEpisodes(seasonNumber)
                if (!wasCancelled) {
                    if (succeededCount > 0) {
                        _completionEvents.tryEmit(
                            DownloadCompletionEvent.BatchCompleted(
                                seasonNumber = seasonNumber,
                                downloadedCount = succeededCount
                            )
                        )
                    } else {
                        lastFailure?.let { (failedEntry, msg) ->
                            _completionEvents.tryEmit(
                                DownloadCompletionEvent.SingleFailure(
                                    seasonNumber = seasonNumber,
                                    episodeIndex = failedEntry.index,
                                    episodeTitle = failedEntry.title,
                                    errorMessage = msg
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun cancelSeasonDownload(seasonNumber: Int, entries: List<SealPlaylistEntry>? = null) {
        val job = seasonBatchJobs.remove(seasonNumber)
        activeTasks.remove(seasonNumber to -1)
        entries?.forEach { entry ->
            sealEngineManager.cancelDownload(taskIdFor(seasonNumber, entry.index))
        }
        _episodeDownloads.value[seasonNumber]?.keys?.forEach { epIdx ->
            sealEngineManager.cancelDownload(taskIdFor(seasonNumber, epIdx))
        }
        job?.cancel()
        _seasonBatchDownloads.update { it + (seasonNumber to SeasonBatchDownloadState.Idle) }
        _episodeDownloads.update { all ->
            val cleaned = all[seasonNumber].orEmpty().mapValues { (_, st) ->
                if (st is EpisodeDownloadUiState.Queued || st is EpisodeDownloadUiState.Downloading) {
                    EpisodeDownloadUiState.NotDownloaded
                } else {
                    st
                }
            }
            all + (seasonNumber to cleaned)
        }
        publishNotificationSnapshot()
    }

    fun cancelAllDownloads() {
        val allSeasonKeys = seasonBatchJobs.keys.toList()
        allSeasonKeys.forEach { seasonNum ->
            cancelSeasonDownload(seasonNum)
        }
        val singleKeys = singleDownloadJobs.keys.toList()
        singleKeys.forEach { (seasonNum, epIdx) ->
            cancelEpisodeDownload(seasonNum, epIdx)
        }
        activeTasks.clear()
        publishNotificationSnapshot()
    }

    private fun setEpisodeDownloadState(
        seasonNumber: Int,
        episodeIndex: Int,
        state: EpisodeDownloadUiState
    ) {
        _episodeDownloads.update { all ->
            val seasonMap = all[seasonNumber].orEmpty().toMutableMap()
            seasonMap[episodeIndex] = state
            all + (seasonNumber to seasonMap)
        }
    }

    private fun publishNotificationSnapshot() {
        val task = activeTasks.values.firstOrNull { it.isBatch } ?: activeTasks.values.firstOrNull()
        _notificationSnapshot.value = task?.let {
            DownloadNotificationSnapshot(
                seasonNumber = it.seasonNumber,
                episodeIndex = it.episodeIndex,
                episodeTitle = it.episodeTitle,
                progressPercent = it.progressPercent,
                isPreparing = it.isPreparing,
                isBatch = it.isBatch,
                batchCompletedCount = it.batchCompletedCount,
                batchTotalCount = it.batchTotalCount,
                activeTasksCount = activeTasks.size
            )
        }
    }

    private fun taskIdFor(seasonNumber: Int, episodeIndex: Int): String =
        "dl_s${seasonNumber}_ep${episodeIndex}"
}
