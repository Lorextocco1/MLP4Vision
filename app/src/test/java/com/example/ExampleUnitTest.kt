package com.example

import com.example.engine.seal.EpisodeStorageManager
import com.example.engine.seal.SealAudioQuality
import com.example.engine.seal.SealDownloadPreferences
import com.example.engine.seal.SealRequestBuilder
import com.example.engine.seal.SealVideoFormat
import com.example.engine.seal.SealVideoResolution
import com.example.ui.player.EpisodeWatchProgress
import com.example.ui.player.EpisodeWatchRepository
import com.example.ui.season.SeasonCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Local JVM unit tests for MLP4Vision season catalog, Standard Seal request builder, Download storage,
 * and persistent episode watch progress / resume serialization.
 */
class ExampleUnitTest {

  @Test
  fun allNineSeasonsHaveDistinctPlaylistUrls() {
    val urls = (1..9).map { season ->
      val url = SeasonCatalog.playlistUrlFor(season)
      assertNotNull("Missing playlist URL for season $season", url)
      assertTrue(
        "Unexpected URL format for season $season: $url",
        url!!.startsWith("https://www.youtube.com/playlist?list=PL")
      )
      url
    }
    assertEquals(9, urls.toSet().size)
  }

  @Test
  fun episodeStorageTargetsDownloadHomeSeasonSubfoldersAndSanitizesNames() {
    assertEquals("Stagione 01", EpisodeStorageManager.seasonFolderName(1))
    assertEquals("Stagione 09", EpisodeStorageManager.seasonFolderName(9))
    assertEquals(
      "Download/MLP4Vision/Stagione 03",
      EpisodeStorageManager.relativePathForSeason(3)
    )

    assertEquals(
      "01 - %(title).150B.%(ext)s",
      EpisodeStorageManager.buildSealOutputTemplate(1)
    )
    assertEquals(
      "12 - %(title).150B.%(ext)s",
      EpisodeStorageManager.buildSealOutputTemplate(12)
    )

    assertEquals(
      "01 - L'amicizia è magica.mp4",
      EpisodeStorageManager.ensureNumberedFilename(1, "01 - L'amicizia è magica.mp4")
    )
    assertEquals(
      "04 - Stagione degli urti.mp4",
      EpisodeStorageManager.ensureNumberedFilename(4, "Stagione degli urti.mp4")
    )
    assertEquals(
      "05 - Ep 5 - La festa_.mp4",
      EpisodeStorageManager.ensureNumberedFilename(5, "Ep 5: La festa?.mp4")
    )

    assertEquals(1, EpisodeStorageManager.parseEpisodePrefixNumber("01 - L'amicizia è magica.mp4"))
    assertEquals(26, EpisodeStorageManager.parseEpisodePrefixNumber("26 - Il Gran Galà.mkv"))
    assertNull(EpisodeStorageManager.parseEpisodePrefixNumber("S1 Ep2 Unnumbered.mp4"))

    assertTrue(EpisodeStorageManager.isTemporaryArtifact("01 - Ep.mp4.part"))
    assertTrue(EpisodeStorageManager.isTemporaryArtifact("01 - Ep.mp4.ytdl"))
    assertFalse(EpisodeStorageManager.isTemporaryArtifact("01 - Ep.mp4"))
  }

  @Test
  fun sealRequestBuilderUsesStandardSealDefaultsWith1080pMaxAudioNoSubtitles() {
    val prefs = SealDownloadPreferences(
      videoResolution = SealVideoResolution.RES_1080P,
      audioQuality = SealAudioQuality.HIGHEST,
      videoFormat = SealVideoFormat.DEFAULT,
      concurrentFragments = 1,
      subtitle = false,
      autoSubtitle = false,
      embedSubtitle = false,
      outputTemplate = EpisodeStorageManager.buildSealOutputTemplate(7)
    )

    val formatExpr = SealRequestBuilder.buildFormatExpression(prefs)
    assertTrue(formatExpr.contains("1080"))
    assertTrue(formatExpr.contains("+ba"))

    // Standard Seal default codec sorting must preserve yt-dlp vcodec ranking with res:1080 cap only
    assertEquals("res:1080", SealRequestBuilder.toVideoFormatSorter(prefs))
    assertEquals("0", prefs.audioQuality.ytDlpQualityArg)
    assertFalse(prefs.subtitle)
    assertFalse(prefs.autoSubtitle)
    assertFalse(prefs.embedSubtitle)
  }

  @Test
  fun episodeWatchProgressThresholdsAndRecordRoundTripWorkCorrectly() {
    val unwatched = EpisodeWatchProgress(isWatched = false, positionMs = 2_500L, durationMs = 1_320_000L)
    assertFalse(unwatched.isInProgress)

    val inProgress = EpisodeWatchProgress(isWatched = false, positionMs = 330_000L, durationMs = 1_320_000L)
    assertTrue(inProgress.isInProgress)
    assertEquals(0.25f, inProgress.progressFraction, 0.001f)

    val watched = EpisodeWatchProgress(isWatched = true, positionMs = 0L, durationMs = 1_320_000L)
    assertFalse(watched.isInProgress)
    assertEquals(1f, watched.progressFraction, 0.001f)

    assertFalse(EpisodeWatchProgress.shouldAutoMarkWatched(positionMs = 600_000L, durationMs = 1_320_000L))
    assertTrue(EpisodeWatchProgress.shouldAutoMarkWatched(positionMs = 1_250_000L, durationMs = 1_320_000L))
    assertTrue(EpisodeWatchProgress.shouldAutoMarkWatched(positionMs = 1_310_000L, durationMs = 1_320_000L))

    val encodedInProgress = EpisodeWatchRepository.encodeRecord(inProgress)
    assertEquals(inProgress, EpisodeWatchRepository.decodeRecord(encodedInProgress))

    val encodedWatched = EpisodeWatchRepository.encodeRecord(watched)
    assertEquals(watched, EpisodeWatchRepository.decodeRecord(encodedWatched))

    assertNull(EpisodeWatchRepository.decodeRecord("corrupted"))
    assertNull(EpisodeWatchRepository.decodeRecord("1|abc|1000"))
    assertEquals("ep_4_12", EpisodeWatchRepository.preferenceKeyName(4, 12))
  }
}
