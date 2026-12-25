package com.example.engine.seal

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sealDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "seal_engine_preferences"
)

/**
 * Persists Seal download engine settings via Jetpack DataStore.
 * Unset keys fall back directly to SealDownloadPreferences defaults (1080p + Max Audio).
 */
class SealPreferencesRepository(private val context: Context) {

    private object Keys {
        val VIDEO_RESOLUTION = intPreferencesKey("video_resolution")
        val AUDIO_QUALITY = intPreferencesKey("audio_quality")
        val EXTRACT_AUDIO = booleanPreferencesKey("extract_audio")
        val AUDIO_CONVERT = booleanPreferencesKey("audio_convert")
        val AUDIO_FORMAT = intPreferencesKey("audio_format")
        val VIDEO_FORMAT = intPreferencesKey("video_format")
        val FORMAT_SORTING = booleanPreferencesKey("format_sorting")
        val SORTING_FIELDS = stringPreferencesKey("sorting_fields")
        val CONCURRENT_FRAGMENTS = intPreferencesKey("concurrent_fragments")
        val ARIA2C = booleanPreferencesKey("aria2c")
        val SUBTITLE = booleanPreferencesKey("subtitle")
        val AUTO_SUBTITLE = booleanPreferencesKey("auto_subtitle")
        val EMBED_SUBTITLE = booleanPreferencesKey("embed_subtitle")
        val KEEP_SUBTITLE_FILES = booleanPreferencesKey("keep_subtitle_files")
        val THUMBNAIL = booleanPreferencesKey("thumbnail")
        val EMBED_METADATA = booleanPreferencesKey("embed_metadata")
        val CROP_ARTWORK = booleanPreferencesKey("crop_artwork")
        val MERGE_MULTI_AUDIO = booleanPreferencesKey("merge_multi_audio")
        val RESTRICT_FILENAMES = booleanPreferencesKey("restrict_filenames")
        val DOWNLOAD_PLAYLIST = booleanPreferencesKey("download_playlist")
        val CELLULAR_DOWNLOAD = booleanPreferencesKey("cellular_download")
        val SPONSORBLOCK = booleanPreferencesKey("sponsorblock")
        val COOKIES = booleanPreferencesKey("cookies")
        val OUTPUT_TEMPLATE = stringPreferencesKey("output_template")
    }

    private val defaults = SealDownloadPreferences()

    val preferencesFlow: Flow<SealDownloadPreferences> = context.sealDataStore.data.map { prefs ->
        SealDownloadPreferences(
            videoResolution = SealVideoResolution.fromCode(
                prefs[Keys.VIDEO_RESOLUTION] ?: defaults.videoResolution.code
            ),
            audioQuality = SealAudioQuality.fromCode(
                prefs[Keys.AUDIO_QUALITY] ?: defaults.audioQuality.code
            ),
            extractAudio = prefs[Keys.EXTRACT_AUDIO] ?: defaults.extractAudio,
            audioConvert = prefs[Keys.AUDIO_CONVERT] ?: defaults.audioConvert,
            audioFormat = SealAudioFormat.fromCode(
                prefs[Keys.AUDIO_FORMAT] ?: defaults.audioFormat.code
            ),
            videoFormat = SealVideoFormat.fromCode(
                prefs[Keys.VIDEO_FORMAT] ?: defaults.videoFormat.code
            ),
            formatSorting = prefs[Keys.FORMAT_SORTING] ?: defaults.formatSorting,
            sortingFields = prefs[Keys.SORTING_FIELDS] ?: defaults.sortingFields,
            concurrentFragments = prefs[Keys.CONCURRENT_FRAGMENTS] ?: defaults.concurrentFragments,
            aria2c = prefs[Keys.ARIA2C] ?: defaults.aria2c,
            subtitle = prefs[Keys.SUBTITLE] ?: defaults.subtitle,
            autoSubtitle = prefs[Keys.AUTO_SUBTITLE] ?: defaults.autoSubtitle,
            embedSubtitle = prefs[Keys.EMBED_SUBTITLE] ?: defaults.embedSubtitle,
            keepSubtitleFiles = prefs[Keys.KEEP_SUBTITLE_FILES] ?: defaults.keepSubtitleFiles,
            thumbnail = prefs[Keys.THUMBNAIL] ?: defaults.thumbnail,
            embedMetadata = prefs[Keys.EMBED_METADATA] ?: defaults.embedMetadata,
            cropArtwork = prefs[Keys.CROP_ARTWORK] ?: defaults.cropArtwork,
            mergeMultiAudioStream = prefs[Keys.MERGE_MULTI_AUDIO] ?: defaults.mergeMultiAudioStream,
            restrictFilenames = prefs[Keys.RESTRICT_FILENAMES] ?: defaults.restrictFilenames,
            downloadPlaylist = prefs[Keys.DOWNLOAD_PLAYLIST] ?: defaults.downloadPlaylist,
            cellularDownload = prefs[Keys.CELLULAR_DOWNLOAD] ?: defaults.cellularDownload,
            sponsorBlock = prefs[Keys.SPONSORBLOCK] ?: defaults.sponsorBlock,
            cookies = prefs[Keys.COOKIES] ?: defaults.cookies,
            outputTemplate = prefs[Keys.OUTPUT_TEMPLATE] ?: defaults.outputTemplate
        )
    }

    suspend fun updatePreferences(transform: (SealDownloadPreferences) -> SealDownloadPreferences) {
        context.sealDataStore.edit { mutablePrefs ->
            val current = SealDownloadPreferences(
                videoResolution = SealVideoResolution.fromCode(
                    mutablePrefs[Keys.VIDEO_RESOLUTION] ?: defaults.videoResolution.code
                ),
                audioQuality = SealAudioQuality.fromCode(
                    mutablePrefs[Keys.AUDIO_QUALITY] ?: defaults.audioQuality.code
                ),
                extractAudio = mutablePrefs[Keys.EXTRACT_AUDIO] ?: defaults.extractAudio,
                audioConvert = mutablePrefs[Keys.AUDIO_CONVERT] ?: defaults.audioConvert,
                audioFormat = SealAudioFormat.fromCode(
                    mutablePrefs[Keys.AUDIO_FORMAT] ?: defaults.audioFormat.code
                ),
                videoFormat = SealVideoFormat.fromCode(
                    mutablePrefs[Keys.VIDEO_FORMAT] ?: defaults.videoFormat.code
                ),
                formatSorting = mutablePrefs[Keys.FORMAT_SORTING] ?: defaults.formatSorting,
                sortingFields = mutablePrefs[Keys.SORTING_FIELDS] ?: defaults.sortingFields,
                concurrentFragments = mutablePrefs[Keys.CONCURRENT_FRAGMENTS] ?: defaults.concurrentFragments,
                aria2c = mutablePrefs[Keys.ARIA2C] ?: defaults.aria2c,
                subtitle = mutablePrefs[Keys.SUBTITLE] ?: defaults.subtitle,
                autoSubtitle = mutablePrefs[Keys.AUTO_SUBTITLE] ?: defaults.autoSubtitle,
                embedSubtitle = mutablePrefs[Keys.EMBED_SUBTITLE] ?: defaults.embedSubtitle,
                keepSubtitleFiles = mutablePrefs[Keys.KEEP_SUBTITLE_FILES] ?: defaults.keepSubtitleFiles,
                thumbnail = mutablePrefs[Keys.THUMBNAIL] ?: defaults.thumbnail,
                embedMetadata = mutablePrefs[Keys.EMBED_METADATA] ?: defaults.embedMetadata,
                cropArtwork = mutablePrefs[Keys.CROP_ARTWORK] ?: defaults.cropArtwork,
                mergeMultiAudioStream = mutablePrefs[Keys.MERGE_MULTI_AUDIO] ?: defaults.mergeMultiAudioStream,
                restrictFilenames = mutablePrefs[Keys.RESTRICT_FILENAMES] ?: defaults.restrictFilenames,
                downloadPlaylist = mutablePrefs[Keys.DOWNLOAD_PLAYLIST] ?: defaults.downloadPlaylist,
                cellularDownload = mutablePrefs[Keys.CELLULAR_DOWNLOAD] ?: defaults.cellularDownload,
                sponsorBlock = mutablePrefs[Keys.SPONSORBLOCK] ?: defaults.sponsorBlock,
                cookies = mutablePrefs[Keys.COOKIES] ?: defaults.cookies,
                outputTemplate = mutablePrefs[Keys.OUTPUT_TEMPLATE] ?: defaults.outputTemplate
            )
            val updated = transform(current)
            mutablePrefs[Keys.VIDEO_RESOLUTION] = updated.videoResolution.code
            mutablePrefs[Keys.AUDIO_QUALITY] = updated.audioQuality.code
            mutablePrefs[Keys.EXTRACT_AUDIO] = updated.extractAudio
            mutablePrefs[Keys.AUDIO_CONVERT] = updated.audioConvert
            mutablePrefs[Keys.AUDIO_FORMAT] = updated.audioFormat.code
            mutablePrefs[Keys.VIDEO_FORMAT] = updated.videoFormat.code
            mutablePrefs[Keys.FORMAT_SORTING] = updated.formatSorting
            mutablePrefs[Keys.SORTING_FIELDS] = updated.sortingFields
            mutablePrefs[Keys.CONCURRENT_FRAGMENTS] = updated.concurrentFragments
            mutablePrefs[Keys.ARIA2C] = updated.aria2c
            mutablePrefs[Keys.SUBTITLE] = updated.subtitle
            mutablePrefs[Keys.AUTO_SUBTITLE] = updated.autoSubtitle
            mutablePrefs[Keys.EMBED_SUBTITLE] = updated.embedSubtitle
            mutablePrefs[Keys.KEEP_SUBTITLE_FILES] = updated.keepSubtitleFiles
            mutablePrefs[Keys.THUMBNAIL] = updated.thumbnail
            mutablePrefs[Keys.EMBED_METADATA] = updated.embedMetadata
            mutablePrefs[Keys.CROP_ARTWORK] = updated.cropArtwork
            mutablePrefs[Keys.MERGE_MULTI_AUDIO] = updated.mergeMultiAudioStream
            mutablePrefs[Keys.RESTRICT_FILENAMES] = updated.restrictFilenames
            mutablePrefs[Keys.DOWNLOAD_PLAYLIST] = updated.downloadPlaylist
            mutablePrefs[Keys.CELLULAR_DOWNLOAD] = updated.cellularDownload
            mutablePrefs[Keys.SPONSORBLOCK] = updated.sponsorBlock
            mutablePrefs[Keys.COOKIES] = updated.cookies
            mutablePrefs[Keys.OUTPUT_TEMPLATE] = updated.outputTemplate
        }
    }

    suspend fun resetToDefaults() {
        context.sealDataStore.edit { it.clear() }
    }
}
