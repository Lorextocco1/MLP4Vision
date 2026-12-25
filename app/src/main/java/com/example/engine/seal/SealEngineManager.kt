package com.example.engine.seal

import android.content.Context
import android.os.Environment
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

sealed interface SealEngineStatus {
    data object Uninitialized : SealEngineStatus
    data object Initializing : SealEngineStatus
    data object Ready : SealEngineStatus
    data class Error(val message: String) : SealEngineStatus
}

data class SealMediaInfo(
    val id: String,
    val title: String,
    val uploader: String?,
    val durationSec: Int,
    val thumbnailUrl: String?,
    val ext: String?
)

data class SealPlaylistEntry(
    val index: Int,
    val id: String,
    val title: String,
    val videoUrl: String,
    val thumbnailUrl: String?,
    val durationSec: Int?,
    val uploader: String?
)

data class SealPlaylistInfo(
    val id: String,
    val title: String,
    val playlistUrl: String,
    val entries: List<SealPlaylistEntry>
)

sealed interface SealDownloadState {
    data class Preparing(val taskId: String) : SealDownloadState
    data class Running(
        val taskId: String,
        val progressPercent: Float,
        val etaSeconds: Long,
        val logLine: String
    ) : SealDownloadState

    data class Completed(
        val taskId: String,
        val localFile: LocalEpisodeFile,
        val logOutput: String
    ) : SealDownloadState

    data class Failed(
        val taskId: String,
        val message: String
    ) : SealDownloadState
}

/**
 * Core Seal download & extraction engine backed by JunkFood02's youtubedl-android (yt-dlp + FFmpeg + Aria2c + QuickJS).
 */
class SealEngineManager(private val appContext: Context) {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private val updateMutex = Mutex()
    private val activeProcessIds = ConcurrentHashMap<String, String>()
    private var ytDlpUpdateChecked = false

    val storageManager: EpisodeStorageManager = EpisodeStorageManager(appContext)

    private val _engineStatus = MutableStateFlow<SealEngineStatus>(SealEngineStatus.Uninitialized)
    val engineStatus: StateFlow<SealEngineStatus> = _engineStatus.asStateFlow()

    fun initializeInBackground() {
        engineScope.launch {
            val initResult = ensureInitialized()
            if (initResult.isSuccess) {
                ensureYtDlpUpdatedOnce()
            }
        }
    }

    suspend fun ensureInitialized(): Result<Unit> = initMutex.withLock {
        if (_engineStatus.value is SealEngineStatus.Ready) {
            return Result.success(Unit)
        }
        _engineStatus.value = SealEngineStatus.Initializing
        return withContext(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(appContext)
                FFmpeg.getInstance().init(appContext)
                Aria2c.getInstance().init(appContext)
                _engineStatus.value = SealEngineStatus.Ready
                Result.success(Unit)
            } catch (e: YoutubeDLException) {
                val msg = e.message ?: "Seal engine initialization error"
                _engineStatus.value = SealEngineStatus.Error(msg)
                Result.failure(e)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = e.message ?: "Unexpected Seal engine initialization failure"
                _engineStatus.value = SealEngineStatus.Error(msg)
                Result.failure(e)
            }
        }
    }

    private suspend fun ensureYtDlpUpdatedOnce() {
        updateMutex.withLock {
            if (ytDlpUpdateChecked) return
            ytDlpUpdateChecked = true
            withContext(Dispatchers.IO) {
                runCatching {
                    YoutubeDL.getInstance().updateYoutubeDL(
                        appContext,
                        YoutubeDL.UpdateChannel._STABLE
                    )
                }.onFailure {
                    runCatching {
                        YoutubeDL.getInstance().updateYoutubeDL(
                            appContext,
                            YoutubeDL.UpdateChannel._NIGHTLY
                        )
                    }
                }
            }
        }
    }

    private fun ytdlpCacheDirectory(): File {
        return File(appContext.cacheDir, "ytdlp_cache").apply {
            if (!exists()) {
                mkdirs()
            }
        }
    }

    fun defaultDownloadsDirectory(): File {
        val baseDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(appContext.filesDir, "downloads")
        return File(baseDir, "MLP4Vision").apply {
            if (!exists()) {
                mkdirs()
            }
        }
    }

    suspend fun fetchMediaInfo(
        url: String,
        preferences: SealDownloadPreferences = SealDownloadPreferences()
    ): Result<SealMediaInfo> {
        val initResult = ensureInitialized()
        if (initResult.isFailure) {
            return Result.failure(initResult.exceptionOrNull() ?: IllegalStateException("Engine not ready"))
        }

        return withContext(Dispatchers.IO) {
            try {
                val request = SealRequestBuilder.buildInfoRequest(
                    url = url,
                    preferences = preferences,
                    cacheDirectory = ytdlpCacheDirectory()
                )
                val info: VideoInfo = YoutubeDL.getInstance().getInfo(request)
                Result.success(
                    SealMediaInfo(
                        id = info.id.orEmpty(),
                        title = info.title.orEmpty(),
                        uploader = info.uploader,
                        durationSec = info.duration,
                        thumbnailUrl = info.thumbnail,
                        ext = info.ext
                    )
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    suspend fun fetchPlaylist(
        playlistUrl: String,
        processId: String = "playlist_${playlistUrl.hashCode()}"
    ): Result<SealPlaylistInfo> {
        val initResult = ensureInitialized()
        if (initResult.isFailure) {
            return Result.failure(initResult.exceptionOrNull() ?: IllegalStateException("Engine not ready"))
        }

        return withContext(Dispatchers.IO) {
            try {
                val request = SealRequestBuilder.buildPlaylistInfoRequest(
                    url = playlistUrl,
                    cacheDirectory = ytdlpCacheDirectory()
                )
                val response = YoutubeDL.getInstance().execute(request, processId) { _, _, _ -> }
                val rawOut = response.out.orEmpty()
                Result.success(parsePlaylistJson(rawOut = rawOut, fallbackUrl = playlistUrl))
            } catch (e: Exception) {
                if (e is CancellationException) {
                    cancelDownload(processId)
                    throw e
                }
                Result.failure(e)
            }
        }
    }

    private fun parsePlaylistJson(rawOut: String, fallbackUrl: String): SealPlaylistInfo {
        val jsonStart = rawOut.indexOf('{')
        val jsonEnd = rawOut.lastIndexOf('}')
        if (jsonStart < 0 || jsonEnd <= jsonStart) {
            throw IllegalStateException("Dati playlist non validi restituiti da Seal")
        }

        val root = JSONObject(rawOut.substring(jsonStart, jsonEnd + 1))
        val playlistId = root.optString("id", "")
        val playlistTitle = root.optString("title", "").ifBlank { "Playlist" }
        val entriesJson = root.optJSONArray("entries") ?: JSONArray()

        val parsedEntries = ArrayList<SealPlaylistEntry>(entriesJson.length())
        var displayIndex = 1

        for (i in 0 until entriesJson.length()) {
            val item = entriesJson.optJSONObject(i) ?: continue
            val videoId = item.optString("id", "").trim()
            val title = item.optString("title", "").trim()

            if (videoId.isBlank() && title.isBlank()) continue
            if (title == "[Private video]" || title == "[Deleted video]") continue

            val rawUrl = item.optString("webpage_url", "").ifBlank {
                item.optString("url", "")
            }.trim()
            val resolvedUrl = when {
                rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                videoId.isNotBlank() -> "https://www.youtube.com/watch?v=$videoId"
                else -> fallbackUrl
            }

            val rawDuration = item.optDouble("duration", Double.NaN)
            val durationSec = if (!rawDuration.isNaN() && rawDuration > 0.0) {
                rawDuration.roundToInt()
            } else {
                null
            }

            val thumbnailUrl = extractBestThumbnailUrl(item = item, videoId = videoId)
            val uploader = item.optString("uploader", "").ifBlank {
                item.optString("channel", "").ifBlank { null }
            }

            parsedEntries.add(
                SealPlaylistEntry(
                    index = displayIndex++,
                    id = videoId.ifBlank { "ep_$i" },
                    title = title.ifBlank { "Episodio ${displayIndex - 1}" },
                    videoUrl = resolvedUrl,
                    thumbnailUrl = thumbnailUrl,
                    durationSec = durationSec,
                    uploader = uploader
                )
            )
        }

        return SealPlaylistInfo(
            id = playlistId,
            title = playlistTitle,
            playlistUrl = fallbackUrl,
            entries = parsedEntries
        )
    }

    private fun extractBestThumbnailUrl(item: JSONObject, videoId: String): String? {
        val thumbs = item.optJSONArray("thumbnails")
        var bestUrl: String? = null
        var bestArea = -1

        if (thumbs != null) {
            for (tIdx in 0 until thumbs.length()) {
                val thumbObj = thumbs.optJSONObject(tIdx) ?: continue
                val url = thumbObj.optString("url", "").trim()
                if (url.isBlank()) continue
                val width = thumbObj.optInt("width", 0)
                val height = thumbObj.optInt("height", 0)
                val area = width * height
                if (area > bestArea || (bestArea <= 0 && area == 0)) {
                    bestArea = area
                    bestUrl = url
                }
            }
        }

        if (bestUrl.isNullOrBlank()) {
            bestUrl = item.optString("thumbnail", "").trim().ifBlank { null }
        }
        if (bestUrl.isNullOrBlank() && videoId.length in 8..16) {
            bestUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        }

        return bestUrl?.let { raw ->
            if (raw.startsWith("http://")) "https://${raw.removePrefix("http://")}" else raw
        }
    }

    /**
     * Downloads a single episode using Seal's standard codec & format defaults with 1080p max video,
     * maximum audio quality, zero subtitles, numbered prefix ("01 - Title.ext"), and saves it into
     * Download/Equestria Hub/Stagione XX.
     */
    fun downloadEpisode(
        taskId: String,
        seasonNumber: Int,
        episode: SealPlaylistEntry
    ): Flow<SealDownloadState> = callbackFlow {
        trySend(SealDownloadState.Preparing(taskId))

        val initResult = ensureInitialized()
        if (initResult.isFailure) {
            trySend(
                SealDownloadState.Failed(
                    taskId = taskId,
                    message = initResult.exceptionOrNull()?.message ?: "Seal engine initialization failed"
                )
            )
            close()
            return@callbackFlow
        }

        ensureYtDlpUpdatedOnce()

        val job = launch(Dispatchers.IO) {
            val stagingDir = storageManager.prepareStagingDirectory(seasonNumber, episode.index)
            val tempDir = File(stagingDir, "tmp").apply { mkdirs() }
            val cacheDir = ytdlpCacheDirectory()
            val prefs = SealDownloadPreferences(
                videoResolution = SealVideoResolution.RES_1080P,
                audioQuality = SealAudioQuality.HIGHEST,
                videoFormat = SealVideoFormat.DEFAULT,
                concurrentFragments = 1,
                subtitle = false,
                autoSubtitle = false,
                embedSubtitle = false,
                outputTemplate = EpisodeStorageManager.buildSealOutputTemplate(episode.index)
            )

            try {
                val clientAttempts = listOf<String?>(
                    null,
                    "youtube:player_client=android_vr,mweb,web"
                )
                var responseOut = ""
                var lastFailure: Exception? = null

                for ((attemptIdx, extractorArgs) in clientAttempts.withIndex()) {
                    if (attemptIdx > 0) {
                        stagingDir.listFiles()?.forEach { it.deleteRecursively() }
                        tempDir.mkdirs()
                    }
                    val processId = "${taskId}_a${attemptIdx}_${System.nanoTime()}"
                    activeProcessIds[taskId] = processId
                    try {
                        val request = SealRequestBuilder.buildDownloadRequest(
                            url = episode.videoUrl,
                            outputDirectory = stagingDir,
                            preferences = prefs,
                            cacheDirectory = cacheDir,
                            tempDirectory = tempDir,
                            youtubeExtractorArgs = extractorArgs
                        )
                        val response = YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                            trySend(
                                SealDownloadState.Running(
                                    taskId = taskId,
                                    progressPercent = progress.coerceIn(0f, 100f),
                                    etaSeconds = etaInSeconds,
                                    logLine = line.orEmpty()
                                )
                            )
                        }
                        responseOut = response.out.orEmpty()
                        lastFailure = null
                        break
                    } catch (e: Exception) {
                        if (e is CancellationException || e is YoutubeDL.CanceledException || e is InterruptedException) {
                            throw CancellationException("Download annullato", e)
                        }
                        lastFailure = e
                    }
                }

                if (lastFailure != null) {
                    throw lastFailure
                }

                val stagedVideoFile = stagingDir.listFiles()
                    ?.filter { it.isFile && it.length() > 0L && !EpisodeStorageManager.isTemporaryArtifact(it.name) }
                    ?.maxByOrNull { it.length() }
                    ?: throw IllegalStateException("File video scaricato non trovato al termine del processo Seal.")

                val publishedFile = storageManager.publishDownloadedEpisode(
                    seasonNumber = seasonNumber,
                    episodeIndex = episode.index,
                    stagedFile = stagedVideoFile
                )

                trySend(
                    SealDownloadState.Completed(
                        taskId = taskId,
                        localFile = publishedFile,
                        logOutput = responseOut
                    )
                )
            } catch (e: Exception) {
                if (e is CancellationException) {
                    cancelDownload(taskId)
                    throw e
                }
                val cleanMessage = e.message
                    ?.lineSequence()
                    ?.lastOrNull { it.isNotBlank() }
                    ?.trim()
                    ?: "Download non riuscito"
                trySend(
                    SealDownloadState.Failed(
                        taskId = taskId,
                        message = cleanMessage
                    )
                )
            } finally {
                activeProcessIds.remove(taskId)
                storageManager.cleanupStagingDirectory(stagingDir)
                close()
            }
        }

        awaitClose {
            if (job.isActive) {
                cancelDownload(taskId)
                job.cancel()
            }
        }
    }

    fun cancelDownload(taskId: String): Boolean {
        val actualProcessId = activeProcessIds.remove(taskId) ?: taskId
        val cancelledActual = try {
            YoutubeDL.getInstance().destroyProcessById(actualProcessId)
        } catch (_: Exception) {
            false
        }
        val cancelledBase = if (actualProcessId != taskId) {
            try {
                YoutubeDL.getInstance().destroyProcessById(taskId)
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
        return cancelledActual || cancelledBase
    }
}
