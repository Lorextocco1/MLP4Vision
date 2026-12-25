package com.example.engine.seal

import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

/**
 * Translates SealDownloadPreferences into yt-dlp arguments for youtubedl-android,
 * preserving JunkFood02/Seal's standard codec and format defaults with a 1080p video cap
 * and maximum audio quality.
 */
object SealRequestBuilder {

    fun toVideoFormatSorter(preferences: SealDownloadPreferences): String {
        if (preferences.formatSorting && preferences.sortingFields.isNotBlank()) {
            return preferences.sortingFields
        }

        val formatTokens = mutableListOf<String>()
        when (preferences.videoResolution) {
            SealVideoResolution.BEST -> Unit
            SealVideoResolution.LOWEST -> formatTokens += "+res"
            else -> preferences.videoResolution.heightPx?.let { h ->
                formatTokens += "res:$h"
            }
        }

        when (preferences.videoFormat) {
            SealVideoFormat.DEFAULT -> Unit
            SealVideoFormat.COMPATIBILITY_MP4 -> {
                formatTokens += "vcodec:h264"
                formatTokens += "ext:mp4:m4a"
            }
            SealVideoFormat.QUALITY_WEBM -> {
                formatTokens += "vcodec:vp9.2"
                formatTokens += "acodec:opus"
            }
        }

        // Only append audio sorting overrides when a specific non-default bitrate cap is requested.
        // Standard Seal + HIGHEST audio relies on +ba and yt-dlp's native standard codec/bitrate hierarchy
        // so video codec preferences remain strictly standard.
        if (preferences.audioQuality != SealAudioQuality.DEFAULT &&
            preferences.audioQuality != SealAudioQuality.HIGHEST
        ) {
            preferences.audioQuality.sortToken?.let { formatTokens += it }
        }

        return formatTokens.joinToString(",")
    }

    fun toAudioFormatSorter(preferences: SealDownloadPreferences): String {
        val tokens = mutableListOf<String>()
        when (preferences.audioFormat) {
            SealAudioFormat.DEFAULT -> Unit
            SealAudioFormat.MP3 -> tokens += "acodec:mp3"
            SealAudioFormat.M4A -> tokens += "acodec:aac"
            SealAudioFormat.OPUS -> tokens += "acodec:opus"
        }
        preferences.audioQuality.sortToken?.let { tokens += it }
        return tokens.joinToString(",")
    }

    fun buildFormatExpression(preferences: SealDownloadPreferences): String {
        if (preferences.extractAudio) {
            return "ba/b"
        }
        val heightCap = preferences.videoResolution.heightPx
        return when {
            preferences.videoResolution == SealVideoResolution.LOWEST -> "wv*+wa/w"
            heightCap != null -> "bv*[height<=$heightCap]+ba/b[height<=$heightCap]/bv*+ba/b"
            else -> "bv*+ba/b"
        }
    }

    fun buildInfoRequest(
        url: String,
        preferences: SealDownloadPreferences = SealDownloadPreferences(),
        cacheDirectory: File? = null
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(url)
        request.addOption("--no-check-certificates")
        if (cacheDirectory != null) {
            request.addOption("--cache-dir", cacheDirectory.absolutePath)
        }
        request.addOption("--remote-components", "ejs:github")
        if (!preferences.downloadPlaylist) {
            request.addOption("--no-playlist")
        }
        return request
    }

    fun buildPlaylistInfoRequest(
        url: String,
        cacheDirectory: File? = null
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(url)
        request.addOption("--no-check-certificates")
        if (cacheDirectory != null) {
            request.addOption("--cache-dir", cacheDirectory.absolutePath)
        }
        request.addOption("--flat-playlist")
        request.addOption("--dump-single-json")
        request.addOption("--yes-playlist")
        request.addOption("--no-warnings")
        return request
    }

    fun buildDownloadRequest(
        url: String,
        outputDirectory: File,
        preferences: SealDownloadPreferences = SealDownloadPreferences(),
        cacheDirectory: File? = null,
        tempDirectory: File? = null,
        youtubeExtractorArgs: String? = null
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(url)
        request.addOption("--no-mtime")
        request.addOption("--no-check-certificates")
        request.addOption("--windows-filenames")

        if (cacheDirectory != null) {
            request.addOption("--cache-dir", cacheDirectory.absolutePath)
        }
        request.addOption("--remote-components", "ejs:github")

        if (!youtubeExtractorArgs.isNullOrBlank()) {
            request.addOption("--extractor-args", youtubeExtractorArgs)
        }

        if (!preferences.downloadPlaylist) {
            request.addOption("--no-playlist")
        } else {
            request.addOption("--yes-playlist")
        }

        val formatExpression = buildFormatExpression(preferences)
        request.addOption("-f", formatExpression)

        if (preferences.extractAudio) {
            request.addOption("-x")
            request.addOption("--audio-quality", preferences.audioQuality.ytDlpQualityArg)
            if (preferences.audioConvert && preferences.audioFormat.cliValue != null) {
                request.addOption("--audio-format", preferences.audioFormat.cliValue)
            }
            val audioSort = toAudioFormatSorter(preferences)
            if (audioSort.isNotBlank()) {
                request.addOption("-S", audioSort)
            }
        } else {
            request.addOption("--audio-quality", preferences.audioQuality.ytDlpQualityArg)
            val videoSort = toVideoFormatSorter(preferences)
            if (videoSort.isNotBlank()) {
                request.addOption("-S", videoSort)
            }
            if (preferences.mergeMultiAudioStream) {
                request.addOption("--audio-multistreams")
            }
        }

        if (preferences.concurrentFragments > 1) {
            request.addOption("--concurrent-fragments", preferences.concurrentFragments)
        }
        if (preferences.aria2c) {
            request.addOption("--downloader", "libaria2c.so")
        }

        if (preferences.subtitle) {
            request.addOption("--write-subs")
            if (preferences.autoSubtitle) {
                request.addOption("--write-auto-subs")
            }
            if (preferences.embedSubtitle && !preferences.extractAudio) {
                request.addOption("--embed-subs")
            }
        }

        if (preferences.thumbnail) {
            request.addOption("--embed-thumbnail")
        }
        if (preferences.embedMetadata) {
            request.addOption("--embed-metadata")
        }
        if (preferences.restrictFilenames) {
            request.addOption("--restrict-filenames")
        }

        val template = preferences.outputTemplate.ifBlank {
            SealDownloadPreferences.DEFAULT_OUTPUT_TEMPLATE
        }
        request.addOption("-P", outputDirectory.absolutePath)
        if (tempDirectory != null) {
            request.addOption("-P", "temp:${tempDirectory.absolutePath}")
        }
        request.addOption("-o", template)

        return request
    }
}
