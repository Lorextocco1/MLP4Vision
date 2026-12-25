package com.example.ui.player

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private val Context.watchProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mlp4vision_watch_progress"
)

data class EpisodeWatchProgress(
    val isWatched: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val isInProgress: Boolean
        get() = !isWatched && positionMs >= RESUME_THRESHOLD_MS

    val progressFraction: Float
        get() = when {
            isWatched -> 1f
            durationMs > 0L -> (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    companion object {
        const val RESUME_THRESHOLD_MS = 3_000L
        const val AUTO_WATCHED_TAIL_MS = 15_000L
        const val AUTO_WATCHED_RATIO = 0.94f

        fun shouldAutoMarkWatched(positionMs: Long, durationMs: Long): Boolean {
            if (durationMs <= 0L) return false
            val safePos = positionMs.coerceAtLeast(0L)
            val ratio = safePos.toFloat() / durationMs.toFloat()
            val remaining = durationMs - safePos
            return ratio >= AUTO_WATCHED_RATIO ||
                (durationMs >= 60_000L && remaining in 0L..AUTO_WATCHED_TAIL_MS)
        }
    }
}

/**
 * Persists watched status and exact playback resume timestamps per (seasonNumber, episodeIndex)
 * using Jetpack DataStore so progress survives app closure, process termination, and device power-off.
 */
class EpisodeWatchRepository(private val appContext: Context) {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _watchProgress =
        MutableStateFlow<Map<Int, Map<Int, EpisodeWatchProgress>>>(emptyMap())
    val watchProgress: StateFlow<Map<Int, Map<Int, EpisodeWatchProgress>>> =
        _watchProgress.asStateFlow()

    init {
        repoScope.launch {
            val initial = readFromDataStore()
            _watchProgress.update { inMemory ->
                mergeMaps(disk = initial, pending = inMemory)
            }
            appContext.watchProgressDataStore.data
                .catch { exception ->
                    if (exception is IOException) {
                        emit(emptyPreferences())
                    } else {
                        throw exception
                    }
                }
                .map { prefs -> decodePreferences(prefs) }
                .collect { decoded ->
                    _watchProgress.value = decoded
                }
        }
    }

    fun progressFor(seasonNumber: Int, episodeIndex: Int): EpisodeWatchProgress {
        return _watchProgress.value[seasonNumber]?.get(episodeIndex) ?: EpisodeWatchProgress()
    }

    fun savePlaybackPosition(
        seasonNumber: Int,
        episodeIndex: Int,
        positionMs: Long,
        durationMs: Long
    ) {
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDuration = durationMs.coerceAtLeast(0L)
        val existing = progressFor(seasonNumber, episodeIndex)

        val next = when {
            EpisodeWatchProgress.shouldAutoMarkWatched(safePos, safeDuration) -> {
                EpisodeWatchProgress(
                    isWatched = true,
                    positionMs = 0L,
                    durationMs = safeDuration.coerceAtLeast(existing.durationMs)
                )
            }
            existing.isWatched -> {
                // Keep explicitly/completed watched episodes marked watched unless user toggles off
                existing.copy(
                    durationMs = safeDuration.coerceAtLeast(existing.durationMs)
                )
            }
            safePos >= EpisodeWatchProgress.RESUME_THRESHOLD_MS -> {
                EpisodeWatchProgress(
                    isWatched = false,
                    positionMs = safePos,
                    durationMs = safeDuration.coerceAtLeast(existing.durationMs)
                )
            }
            else -> return
        }

        if (next == existing) return
        applyAndPersist(seasonNumber, episodeIndex, next)
    }

    fun markCompleted(seasonNumber: Int, episodeIndex: Int, durationMs: Long) {
        val existing = progressFor(seasonNumber, episodeIndex)
        val next = EpisodeWatchProgress(
            isWatched = true,
            positionMs = 0L,
            durationMs = durationMs.coerceAtLeast(existing.durationMs)
        )
        applyAndPersist(seasonNumber, episodeIndex, next)
    }

    fun toggleWatched(seasonNumber: Int, episodeIndex: Int) {
        val existing = progressFor(seasonNumber, episodeIndex)
        val next = if (existing.isWatched) {
            EpisodeWatchProgress(
                isWatched = false,
                positionMs = 0L,
                durationMs = existing.durationMs
            )
        } else {
            EpisodeWatchProgress(
                isWatched = true,
                positionMs = 0L,
                durationMs = existing.durationMs
            )
        }
        applyAndPersist(seasonNumber, episodeIndex, next)
    }

    fun setWatched(seasonNumber: Int, episodeIndex: Int, watched: Boolean) {
        val existing = progressFor(seasonNumber, episodeIndex)
        val next = EpisodeWatchProgress(
            isWatched = watched,
            positionMs = if (watched) 0L else existing.positionMs,
            durationMs = existing.durationMs
        )
        applyAndPersist(seasonNumber, episodeIndex, next)
    }

    private fun applyAndPersist(
        seasonNumber: Int,
        episodeIndex: Int,
        next: EpisodeWatchProgress
    ) {
        _watchProgress.update { all ->
            val seasonMap = all[seasonNumber].orEmpty().toMutableMap()
            if (!next.isWatched && next.positionMs < EpisodeWatchProgress.RESUME_THRESHOLD_MS && next.durationMs <= 0L) {
                seasonMap.remove(episodeIndex)
            } else {
                seasonMap[episodeIndex] = next
            }
            all + (seasonNumber to seasonMap)
        }
        repoScope.launch {
            withContext(NonCancellable) {
                appContext.watchProgressDataStore.edit { prefs ->
                    val key = stringPreferencesKey(preferenceKeyName(seasonNumber, episodeIndex))
                    if (!next.isWatched && next.positionMs <= 0L && next.durationMs <= 0L) {
                        prefs.remove(key)
                    } else {
                        prefs[key] = encodeRecord(next)
                    }
                }
            }
        }
    }

    private suspend fun readFromDataStore(): Map<Int, Map<Int, EpisodeWatchProgress>> {
        val prefs = appContext.watchProgressDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .first()
        return decodePreferences(prefs)
    }

    private fun mergeMaps(
        disk: Map<Int, Map<Int, EpisodeWatchProgress>>,
        pending: Map<Int, Map<Int, EpisodeWatchProgress>>
    ): Map<Int, Map<Int, EpisodeWatchProgress>> {
        if (pending.isEmpty()) return disk
        val merged = disk.toMutableMap()
        pending.forEach { (season, epMap) ->
            val combined = merged[season].orEmpty().toMutableMap()
            combined.putAll(epMap)
            merged[season] = combined
        }
        return merged
    }

    companion object {
        private val prefKeyRegex = Regex("^ep_(\\d+)_(\\d+)$")

        fun preferenceKeyName(seasonNumber: Int, episodeIndex: Int): String =
            "ep_${seasonNumber}_${episodeIndex}"

        fun encodeRecord(progress: EpisodeWatchProgress): String =
            "${if (progress.isWatched) 1 else 0}|${progress.positionMs.coerceAtLeast(0L)}|${progress.durationMs.coerceAtLeast(0L)}"

        fun decodeRecord(raw: String): EpisodeWatchProgress? {
            val parts = raw.split('|')
            if (parts.size != 3) return null
            val watched = parts[0] == "1"
            val pos = parts[1].toLongOrNull()?.coerceAtLeast(0L) ?: return null
            val dur = parts[2].toLongOrNull()?.coerceAtLeast(0L) ?: return null
            return EpisodeWatchProgress(
                isWatched = watched,
                positionMs = pos,
                durationMs = dur
            )
        }

        private fun decodePreferences(prefs: Preferences): Map<Int, Map<Int, EpisodeWatchProgress>> {
            val result = linkedMapOf<Int, MutableMap<Int, EpisodeWatchProgress>>()
            prefs.asMap().forEach { (key, value) ->
                val rawString = value as? String ?: return@forEach
                val match = prefKeyRegex.matchEntire(key.name) ?: return@forEach
                val seasonNum = match.groupValues[1].toIntOrNull() ?: return@forEach
                val epIndex = match.groupValues[2].toIntOrNull() ?: return@forEach
                val decoded = decodeRecord(rawString) ?: return@forEach
                result.getOrPut(seasonNum) { linkedMapOf() }[epIndex] = decoded
            }
            return result
        }
    }
}
