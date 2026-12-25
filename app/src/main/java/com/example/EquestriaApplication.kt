package com.example

import android.app.Application
import com.example.engine.seal.EpisodeDownloadCoordinator
import com.example.engine.seal.SealEngineManager
import com.example.engine.seal.SealPreferencesRepository
import com.example.ui.player.EpisodePlaybackController
import com.example.ui.player.EpisodeWatchRepository

class EquestriaApplication : Application() {

    lateinit var sealPreferencesRepository: SealPreferencesRepository
        private set

    lateinit var sealEngineManager: SealEngineManager
        private set

    lateinit var downloadCoordinator: EpisodeDownloadCoordinator
        private set

    lateinit var watchRepository: EpisodeWatchRepository
        private set

    lateinit var playbackController: EpisodePlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        sealPreferencesRepository = SealPreferencesRepository(applicationContext)
        sealEngineManager = SealEngineManager(applicationContext).apply {
            initializeInBackground()
        }
        downloadCoordinator = EpisodeDownloadCoordinator(
            appContext = applicationContext,
            sealEngineManager = sealEngineManager
        )
        watchRepository = EpisodeWatchRepository(applicationContext)
        playbackController = EpisodePlaybackController(
            appContext = applicationContext,
            downloadCoordinator = downloadCoordinator,
            watchRepository = watchRepository
        )
    }
}
