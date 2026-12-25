package com.example.ui.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.EquestriaApplication
import com.example.MainActivity
import com.example.R

/**
 * Media3 MediaSessionService exposing system Notification Panel and Lock Screen playback
 * controls (Play/Pause, Seek bar, Previous/Next Episode, Artwork thumbnail, and Tap-to-Resume)
 * for MLP4Vision.
 */
@OptIn(UnstableApi::class)
class EpisodePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as EquestriaApplication
        val playbackController = app.playbackController

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID_PLAYBACK)
            .setChannelName(R.string.notif_channel_playback_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_play)
            }
        setMediaNotificationProvider(notificationProvider)

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            REQ_SESSION_ACTIVITY,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sessionPlayer = EpisodeSessionPlayer(playbackController)
        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val app = application as EquestriaApplication
        app.playbackController.saveCurrentPlaybackPositionNow()
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private class EpisodeSessionPlayer(
        private val controller: EpisodePlaybackController
    ) : ForwardingPlayer(controller.exoPlayer) {

        override fun getAvailableCommands(): Player.Commands {
            val state = controller.playerUiState.value
            val builder = super.getAvailableCommands().buildUpon()
            if (state?.hasPrevious == true) {
                builder.add(COMMAND_SEEK_TO_PREVIOUS)
                builder.add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            } else {
                builder.remove(COMMAND_SEEK_TO_PREVIOUS)
                builder.remove(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            }
            if (state?.hasNext == true) {
                builder.add(COMMAND_SEEK_TO_NEXT)
                builder.add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            } else {
                builder.remove(COMMAND_SEEK_TO_NEXT)
                builder.remove(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            }
            return builder.build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            val state = controller.playerUiState.value
            return when (command) {
                COMMAND_SEEK_TO_PREVIOUS,
                COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> state?.hasPrevious == true
                COMMAND_SEEK_TO_NEXT,
                COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> state?.hasNext == true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun hasPreviousMediaItem(): Boolean {
            return controller.playerUiState.value?.hasPrevious == true
        }

        override fun hasNextMediaItem(): Boolean {
            return controller.playerUiState.value?.hasNext == true
        }

        override fun seekToPrevious() {
            controller.playPreviousEpisode()
        }

        override fun seekToPreviousMediaItem() {
            controller.playPreviousEpisode()
        }

        override fun seekToNext() {
            controller.playNextEpisode()
        }

        override fun seekToNextMediaItem() {
            controller.playNextEpisode()
        }
    }

    companion object {
        const val CHANNEL_ID_PLAYBACK = "mlp4vision_playback_channel"
        private const val REQ_SESSION_ACTIVITY = 4201
    }
}
