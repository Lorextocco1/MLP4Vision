package com.example.engine.seal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.EquestriaApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground service exposing live Seal episode and season download progress in the Android
 * status bar and notification drawer, plus completion/error notifications when downloads end.
 */
class EpisodeDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectorJob: Job? = null
    private var completionJob: Job? = null
    private var lastNotifyElapsedMs = 0L
    private var lastNotifiedPercent = -1
    private var lastNotifiedEpIndex = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as EquestriaApplication
        val coordinator = app.downloadCoordinator

        if (intent?.action == ACTION_CANCEL_ALL) {
            coordinator.cancelAllDownloads()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannels()
        val initialSnapshot = coordinator.notificationSnapshot.value
        val initialNotification = buildOngoingNotification(initialSnapshot)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, ONGOING_NOTIFICATION_ID, initialNotification, fgType)

        if (initialSnapshot == null) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startCollectorsIfNeeded(coordinator)
        return START_NOT_STICKY
    }

    private fun startCollectorsIfNeeded(coordinator: EpisodeDownloadCoordinator) {
        if (completionJob == null) {
            completionJob = serviceScope.launch {
                coordinator.completionEvents.collect { event ->
                    postCompletionNotification(event)
                }
            }
        }
        if (collectorJob != null) return

        collectorJob = serviceScope.launch {
            coordinator.notificationSnapshot.collect { snapshot ->
                if (snapshot == null) {
                    ServiceCompat.stopForeground(this@EpisodeDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collect
                }

                val nowMs = System.currentTimeMillis()
                val roundedPct = snapshot.progressPercent.roundToInt().coerceIn(0, 100)
                val episodeChanged = snapshot.episodeIndex != lastNotifiedEpIndex
                val stepElapsed = nowMs - lastNotifyElapsedMs >= 350L
                val pctChanged = roundedPct != lastNotifiedPercent

                if (episodeChanged || stepElapsed && pctChanged || roundedPct >= 99) {
                    lastNotifyElapsedMs = nowMs
                    lastNotifiedPercent = roundedPct
                    lastNotifiedEpIndex = snapshot.episodeIndex
                    postOngoingNotification(buildOngoingNotification(snapshot))
                }
            }
        }
    }

    private fun buildOngoingNotification(snapshot: DownloadNotificationSnapshot?): Notification {
        val title = when {
            snapshot == null -> getString(R.string.app_name)
            snapshot.isBatch -> getString(
                R.string.notif_download_batch_title,
                snapshot.seasonNumber,
                (snapshot.batchCompletedCount + 1).coerceAtMost(snapshot.batchTotalCount.coerceAtLeast(1)),
                snapshot.batchTotalCount.coerceAtLeast(1)
            )
            else -> getString(
                R.string.notif_download_single_title,
                snapshot.seasonNumber,
                snapshot.episodeIndex
            )
        }

        val pctInt = snapshot?.progressPercent?.roundToInt()?.coerceIn(0, 100) ?: 0
        val indeterminate = snapshot == null || snapshot.isPreparing
        val epLabel = snapshot?.episodeTitle?.takeIf { it.isNotBlank() }
            ?: if (snapshot != null) "EP %02d".format(snapshot.episodeIndex) else ""

        val contentText = when {
            snapshot == null || indeterminate -> getString(R.string.notif_download_preparing)
            else -> getString(R.string.notif_download_percent, epLabel, pctInt)
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, EpisodeDownloadService::class.java).apply {
            action = ACTION_CANCEL_ALL
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            REQ_CANCEL_ALL,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_notification_download)
            .setContentTitle(title)
            .setContentText(contentText)
            .setProgress(100, pctInt, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                getString(R.string.notif_download_cancel_action),
                cancelPendingIntent
            )
            .build()
    }

    private fun postOngoingNotification(notification: Notification) {
        try {
            NotificationManagerCompat.from(this).notify(ONGOING_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Ignored gracefully when POST_NOTIFICATIONS is denied on API 33+; ForegroundService still runs
        }
    }

    private fun postCompletionNotification(event: DownloadCompletionEvent) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (title, body) = when (event) {
            is DownloadCompletionEvent.SingleSuccess -> {
                getString(R.string.notif_download_complete_title) to
                    getString(
                        R.string.notif_download_complete_single,
                        event.seasonNumber,
                        event.episodeIndex
                    )
            }
            is DownloadCompletionEvent.BatchCompleted -> {
                getString(R.string.notif_download_complete_title) to
                    getString(
                        R.string.notif_download_complete_batch,
                        event.seasonNumber,
                        event.downloadedCount
                    )
            }
            is DownloadCompletionEvent.SingleFailure -> {
                getString(
                    R.string.notif_download_failed_title,
                    event.seasonNumber,
                    event.episodeIndex
                ) to event.errorMessage
            }
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_STATUS_ID)
            .setSmallIcon(R.drawable.ic_notification_download)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(STATUS_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Ignored when notification permission is not granted
        }
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return

        if (manager.getNotificationChannel(CHANNEL_PROGRESS_ID) == null) {
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS_ID,
                getString(R.string.notif_channel_download_progress_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_download_progress_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(progressChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_STATUS_ID) == null) {
            val statusChannel = NotificationChannel(
                CHANNEL_STATUS_ID,
                getString(R.string.notif_channel_download_status_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notif_channel_download_status_desc)
                setShowBadge(true)
            }
            manager.createNotificationChannel(statusChannel)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_PROGRESS_ID = "mlp4vision_download_progress"
        const val CHANNEL_STATUS_ID = "mlp4vision_download_status"
        private const val ONGOING_NOTIFICATION_ID = 4001
        private const val STATUS_NOTIFICATION_ID = 4002
        private const val REQ_OPEN_APP = 4101
        private const val REQ_CANCEL_ALL = 4102
        const val ACTION_CANCEL_ALL = "com.example.ACTION_CANCEL_ALL_DOWNLOADS"

        fun start(context: Context) {
            val intent = Intent(context, EpisodeDownloadService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
