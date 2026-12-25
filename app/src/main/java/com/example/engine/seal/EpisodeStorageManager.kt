package com.example.engine.seal

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LocalEpisodeFile(
    val seasonNumber: Int,
    val episodeIndex: Int,
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long
)

/**
 * Manages dedicated, season-categorized public phone storage in the device's Download home folder:
 *   Download/MLP4Vision/Stagione 01/01 - <Episode Title>.<ext>
 *   Download/MLP4Vision/Stagione 02/01 - <Episode Title>.<ext>
 *
 * Uses MediaStore.Downloads on Android 10+ (zero broad storage permissions required) so Seal's
 * standard output containers (.mp4, .mkv, .webm) save cleanly and stay strictly ordered in any
 * file manager or external video app.
 */
class EpisodeStorageManager(private val appContext: Context) {

    fun prepareStagingDirectory(seasonNumber: Int, episodeIndex: Int): File {
        val stagingRoot = File(
            appContext.filesDir,
            "seal_staging/season_%02d/ep_%02d".format(seasonNumber, episodeIndex)
        )
        if (stagingRoot.exists()) {
            stagingRoot.deleteRecursively()
        }
        stagingRoot.mkdirs()
        return stagingRoot
    }

    fun cleanupStagingDirectory(stagingDir: File) {
        runCatching { stagingDir.deleteRecursively() }
    }

    suspend fun scanSeasonDownloadedEpisodes(seasonNumber: Int): Map<Int, LocalEpisodeFile> =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                scanMediaStoreSeason(seasonNumber)
            } else {
                scanLegacySeasonDirectories(seasonNumber)
            }
        }

    suspend fun publishDownloadedEpisode(
        seasonNumber: Int,
        episodeIndex: Int,
        stagedFile: File
    ): LocalEpisodeFile = withContext(Dispatchers.IO) {
        val normalizedName = ensureNumberedFilename(episodeIndex, stagedFile.name)
        val sizeBytes = stagedFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            publishToMediaStore(
                seasonNumber = seasonNumber,
                episodeIndex = episodeIndex,
                stagedFile = stagedFile,
                displayName = normalizedName,
                sizeBytes = sizeBytes
            )
        } else {
            publishToLegacyFolder(
                seasonNumber = seasonNumber,
                episodeIndex = episodeIndex,
                stagedFile = stagedFile,
                displayName = normalizedName,
                sizeBytes = sizeBytes
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun scanMediaStoreSeason(seasonNumber: Int): Map<Int, LocalEpisodeFile> {
        val results = linkedMapOf<Int, LocalEpisodeFile>()
        queryMediaStoreCollection(
            collectionUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            targetRelativePath = relativePathForSeason(seasonNumber),
            seasonNumber = seasonNumber,
            results = results
        )
        // Secondary read-only scans for previously saved files in legacy Equestria Hub folders
        queryMediaStoreCollection(
            collectionUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            targetRelativePath = legacyEquestriaDownloadsRelativePathForSeason(seasonNumber),
            seasonNumber = seasonNumber,
            results = results
        )
        queryMediaStoreCollection(
            collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            targetRelativePath = legacyMoviesRelativePathForSeason(seasonNumber),
            seasonNumber = seasonNumber,
            results = results
        )
        return results
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun queryMediaStoreCollection(
        collectionUri: Uri,
        targetRelativePath: String,
        seasonNumber: Int,
        results: MutableMap<Int, LocalEpisodeFile>
    ) {
        val resolver = appContext.contentResolver
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.RELATIVE_PATH
        )
        val selection =
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
        val selectionArgs = arrayOf("$targetRelativePath%")

        runCatching {
            resolver.query(
                collectionUri,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: continue
                    val size = cursor.getLong(sizeCol)
                    if (size <= 0L || isTemporaryArtifact(displayName)) continue
                    val epNum = parseEpisodePrefixNumber(displayName) ?: continue
                    if (!results.containsKey(epNum)) {
                        val uri = ContentUris.withAppendedId(collectionUri, id)
                        results[epNum] = LocalEpisodeFile(
                            seasonNumber = seasonNumber,
                            episodeIndex = epNum,
                            uri = uri,
                            displayName = displayName,
                            sizeBytes = size
                        )
                    }
                }
            }
        }
    }

    private fun scanLegacySeasonDirectories(seasonNumber: Int): Map<Int, LocalEpisodeFile> {
        val results = linkedMapOf<Int, LocalEpisodeFile>()
        val candidateDirs = listOfNotNull(
            legacyPublicDownloadsSeasonDir(seasonNumber),
            legacyAppExternalDownloadsSeasonDir(seasonNumber),
            legacyPublicMoviesSeasonDir(seasonNumber),
            legacyAppExternalMoviesSeasonDir(seasonNumber)
        )
        candidateDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.length() > 0L && !isTemporaryArtifact(file.name)) {
                        val epNum = parseEpisodePrefixNumber(file.name)
                        if (epNum != null && !results.containsKey(epNum)) {
                            results[epNum] = LocalEpisodeFile(
                                seasonNumber = seasonNumber,
                                episodeIndex = epNum,
                                uri = Uri.fromFile(file),
                                displayName = file.name,
                                sizeBytes = file.length()
                            )
                        }
                    }
                }
            }
        }
        return results
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun publishToMediaStore(
        seasonNumber: Int,
        episodeIndex: Int,
        stagedFile: File,
        displayName: String,
        sizeBytes: Long
    ): LocalEpisodeFile {
        val resolver = appContext.contentResolver
        val relativePath = relativePathForSeason(seasonNumber)
        val mimeType = mimeTypeForExtension(stagedFile.extension)
        val downloadsUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI

        // Remove older app-owned versions of this numbered episode in the season folder
        val prefix = episodeNumberPrefix(episodeIndex)
        runCatching {
            resolver.delete(
                downloadsUri,
                "${MediaStore.Downloads.RELATIVE_PATH} LIKE ? AND ${MediaStore.Downloads.DISPLAY_NAME} LIKE ?",
                arrayOf("$relativePath%", "$prefix%")
            )
        }

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(downloadsUri, values)
            ?: throw IllegalStateException("Impossibile salvare il video in $relativePath")

        try {
            resolver.openOutputStream(itemUri)?.use { out ->
                stagedFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("Impossibile aprire lo stream di destinazione")

            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)
            stagedFile.delete()

            return LocalEpisodeFile(
                seasonNumber = seasonNumber,
                episodeIndex = episodeIndex,
                uri = itemUri,
                displayName = displayName,
                sizeBytes = sizeBytes
            )
        } catch (e: Exception) {
            runCatching { resolver.delete(itemUri, null, null) }
            throw e
        }
    }

    private fun publishToLegacyFolder(
        seasonNumber: Int,
        episodeIndex: Int,
        stagedFile: File,
        displayName: String,
        sizeBytes: Long
    ): LocalEpisodeFile {
        val publicDir = legacyPublicDownloadsSeasonDir(seasonNumber)
        val targetDir = if (publicDir != null && (publicDir.exists() || publicDir.mkdirs()) && publicDir.canWrite()) {
            publicDir
        } else {
            legacyAppExternalDownloadsSeasonDir(seasonNumber).apply { mkdirs() }
        }

        val prefix = episodeNumberPrefix(episodeIndex)
        targetDir.listFiles()?.forEach { existing ->
            if (existing.isFile && existing.name.startsWith(prefix)) {
                existing.delete()
            }
        }

        val destination = File(targetDir, displayName)
        stagedFile.inputStream().use { input ->
            destination.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }
        stagedFile.delete()

        MediaScannerConnection.scanFile(
            appContext,
            arrayOf(destination.absolutePath),
            arrayOf(mimeTypeForExtension(destination.extension)),
            null
        )

        return LocalEpisodeFile(
            seasonNumber = seasonNumber,
            episodeIndex = episodeIndex,
            uri = Uri.fromFile(destination),
            displayName = displayName,
            sizeBytes = sizeBytes
        )
    }

    @Suppress("DEPRECATION")
    private fun legacyPublicDownloadsSeasonDir(seasonNumber: Int): File? {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(File(downloads, APP_ROOT_FOLDER), seasonFolderName(seasonNumber))
    }

    private fun legacyAppExternalDownloadsSeasonDir(seasonNumber: Int): File {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(appContext.filesDir, "downloads")
        return File(File(base, APP_ROOT_FOLDER), seasonFolderName(seasonNumber))
    }

    @Suppress("DEPRECATION")
    private fun legacyPublicMoviesSeasonDir(seasonNumber: Int): File? {
        val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES) ?: return null
        return File(File(movies, APP_ROOT_FOLDER), seasonFolderName(seasonNumber))
    }

    private fun legacyAppExternalMoviesSeasonDir(seasonNumber: Int): File {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(appContext.filesDir, "movies")
        return File(File(base, APP_ROOT_FOLDER), seasonFolderName(seasonNumber))
    }

    companion object {
        const val APP_ROOT_FOLDER = "MLP4Vision"
        const val LEGACY_APP_ROOT_FOLDER = "Equestria Hub"
        const val DOWNLOADS_ROOT_DIR = "Download"
        const val LEGACY_MOVIES_ROOT_DIR = "Movies"
        private val prefixRegex = Regex("^(\\d{2,3})\\s*-\\s*")
        private val invalidFilenameCharsRegex = Regex("[?*%<>|\"/\\\\\\u0000-\\u001F]")
        private val multiSpaceRegex = Regex("\\s{2,}")

        fun seasonFolderName(seasonNumber: Int): String =
            "Stagione %02d".format(seasonNumber)

        fun relativePathForSeason(seasonNumber: Int): String =
            "$DOWNLOADS_ROOT_DIR/$APP_ROOT_FOLDER/${seasonFolderName(seasonNumber)}"

        fun legacyEquestriaDownloadsRelativePathForSeason(seasonNumber: Int): String =
            "$DOWNLOADS_ROOT_DIR/$LEGACY_APP_ROOT_FOLDER/${seasonFolderName(seasonNumber)}"

        fun legacyMoviesRelativePathForSeason(seasonNumber: Int): String =
            "$LEGACY_MOVIES_ROOT_DIR/$LEGACY_APP_ROOT_FOLDER/${seasonFolderName(seasonNumber)}"

        fun episodeNumberPrefix(episodeIndex: Int): String =
            "%02d - ".format(episodeIndex)

        fun buildSealOutputTemplate(episodeIndex: Int): String =
            "%02d - %%(title).150B.%%(ext)s".format(episodeIndex)

        fun sanitizeFilename(rawName: String): String {
            val cleaned = rawName
                .replace(": ", " - ")
                .replace(':', '-')
                .replace(invalidFilenameCharsRegex, "_")
                .replace(multiSpaceRegex, " ")
                .trim()
                .trimStart('.')
            return cleaned.ifBlank { "episodio.mp4" }
        }

        fun ensureNumberedFilename(episodeIndex: Int, rawName: String): String {
            val sanitized = sanitizeFilename(rawName)
            val prefix = episodeNumberPrefix(episodeIndex)
            return if (sanitized.startsWith(prefix)) sanitized else "$prefix$sanitized"
        }

        fun parseEpisodePrefixNumber(displayName: String): Int? {
            return prefixRegex.find(displayName)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }

        fun isTemporaryArtifact(fileName: String): Boolean {
            return fileName.endsWith(".part", ignoreCase = true) ||
                fileName.endsWith(".ytdl", ignoreCase = true) ||
                fileName.endsWith(".temp", ignoreCase = true)
        }

        private fun mimeTypeForExtension(ext: String): String {
            return when (ext.lowercase()) {
                "mp4", "m4v" -> "video/mp4"
                "webm" -> "video/webm"
                "mkv" -> "video/x-matroska"
                "mov" -> "video/quicktime"
                else -> "video/*"
            }
        }
    }
}
