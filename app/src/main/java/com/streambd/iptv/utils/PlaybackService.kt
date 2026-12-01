package com.streambd.iptv.utils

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
import androidx.core.app.ServiceCompat
import com.streambd.iptv.MainActivity
import com.streambd.iptv.R

/**
 * Keeps the process (and therefore audio) alive when the app is no longer in
 * the foreground.
 *
 * Responsibilities are deliberately narrow: it owns a low-importance ongoing
 * notification so Android does not reclaim the process mid-stream. It does not
 * control playback — the player is owned by the activity-level MediaSession.
 *
 * Lifecycle notes
 * ---------------
 * - [START_NOT_STICKY]: the old START_STICKY restarted the service after a
 *   process kill with a null intent, which left an orphaned "Playing in
 *   background" notification with nothing playing. Nothing restarts the
 *   service now except real playback.
 * - [ServiceCompat.startForeground] passes the declared
 *   `mediaPlayback` foreground-service type, which Android 14 requires when
 *   the manifest declares one (a plain `startForeground(id, notification)`
 *   triggers a `MissingForegroundServiceTypeException` in that case).
 * - Start/stop is driven by AppNavigation and debounced there, so zapping does
 *   not create/destroy the service several times per channel change.
 */
class PlaybackService : Service() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            createNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
        )
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps StreamBD audio playing in the background"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(this, MainActivity::class.java)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("StreamBD IPTV")
            .setContentText("Playing — tap to return")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "playback_channel"
        const val NOTIFICATION_ID = 1
    }
}
