package com.example.engine.seal

/**
 * Seal-compatible download preferences mirroring JunkFood02/Seal defaults,
 * configured with 1080p max video resolution and maximum audio quality.
 */
enum class SealVideoResolution(val code: Int, val heightPx: Int?) {
    BEST(code = 0, heightPx = null),
    RES_2160P(code = 1, heightPx = 2160),
    RES_1440P(code = 2, heightPx = 1440),
    RES_1080P(code = 3, heightPx = 1080),
    RES_720P(code = 4, heightPx = 720),
    RES_480P(code = 5, heightPx = 480),
    RES_360P(code = 6, heightPx = 360),
    LOWEST(code = 7, heightPx = null);

    companion object {
        fun fromCode(code: Int): SealVideoResolution =
            entries.firstOrNull { it.code == code } ?: RES_1080P
    }
}

enum class SealAudioQuality(val code: Int, val ytDlpQualityArg: String, val sortToken: String?) {
    DEFAULT(code = 0, ytDlpQualityArg = "0", sortToken = null),
    HIGHEST(code = 1, ytDlpQualityArg = "0", sortToken = "abr"),
    HIGH_192(code = 2, ytDlpQualityArg = "2", sortToken = "abr~192"),
    MEDIUM_128(code = 3, ytDlpQualityArg = "5", sortToken = "abr~128"),
    LOW_64(code = 4, ytDlpQualityArg = "8", sortToken = "abr~64"),
    ULTRA_LOW_32(code = 5, ytDlpQualityArg = "10", sortToken = "abr~32");

    companion object {
        fun fromCode(code: Int): SealAudioQuality =
            entries.firstOrNull { it.code == code } ?: HIGHEST
    }
}

enum class SealVideoFormat(val code: Int) {
    DEFAULT(0),
    COMPATIBILITY_MP4(1),
    QUALITY_WEBM(2);

    companion object {
        fun fromCode(code: Int): SealVideoFormat =
            entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}

enum class SealAudioFormat(val code: Int, val cliValue: String?) {
    DEFAULT(code = 0, cliValue = null),
    MP3(code = 1, cliValue = "mp3"),
    M4A(code = 2, cliValue = "m4a"),
    OPUS(code = 3, cliValue = "opus");

    companion object {
        fun fromCode(code: Int): SealAudioFormat =
            entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}

data class SealDownloadPreferences(
    // User-requested Seal overrides
    val videoResolution: SealVideoResolution = SealVideoResolution.RES_1080P,
    val audioQuality: SealAudioQuality = SealAudioQuality.HIGHEST,

    // Standard Seal defaults
    val extractAudio: Boolean = false,
    val audioConvert: Boolean = false,
    val audioFormat: SealAudioFormat = SealAudioFormat.DEFAULT,
    val videoFormat: SealVideoFormat = SealVideoFormat.DEFAULT,
    val formatSorting: Boolean = false,
    val sortingFields: String = "",
    val concurrentFragments: Int = 1,
    val aria2c: Boolean = false,
    val subtitle: Boolean = false,
    val autoSubtitle: Boolean = false,
    val embedSubtitle: Boolean = false,
    val keepSubtitleFiles: Boolean = false,
    val thumbnail: Boolean = false,
    val embedMetadata: Boolean = false,
    val cropArtwork: Boolean = false,
    val mergeMultiAudioStream: Boolean = false,
    val restrictFilenames: Boolean = false,
    val downloadPlaylist: Boolean = false,
    val cellularDownload: Boolean = false,
    val sponsorBlock: Boolean = false,
    val cookies: Boolean = false,
    val outputTemplate: String = DEFAULT_OUTPUT_TEMPLATE
) {
    companion object {
        const val DEFAULT_OUTPUT_TEMPLATE = "%(title).200B [%(id)s].%(ext)s"
    }
}
