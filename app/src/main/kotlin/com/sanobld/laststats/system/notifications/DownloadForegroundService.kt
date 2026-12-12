package com.sanobld.laststats.system.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sanobld.laststats.system.NotifChannel
import com.sanobld.laststats.system.NotifStyle
import com.sanobld.laststats.system.NotificationSpec

/**
 * Keeps the process alive while an update or a file is downloaded, and shows the progress notification.
 * The progress itself is updated by the normal notification host with the same id.
 */
class DownloadForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val spec = NotificationSpec(
            id = intent?.getIntExtra(ID, 20) ?: 20,
            channel = intent?.getStringExtra(CHANNEL)?.let { n -> NotifChannel.values().firstOrNull { it.name == n } } ?: NotifChannel.Download,
            title = intent?.getStringExtra(TITLE).orEmpty(),
            body = intent?.getStringExtra(BODY).orEmpty(),
            style = NotifStyle.Plain,
            colorArgb = intent?.getIntExtra(COLOR, 0) ?: 0,
            ongoing = true,
            autoCancel = false,
            onlyAlertOnce = true,
            progress = intent?.getIntExtra(PROGRESS, -1) ?: -1,
            progressMax = intent?.getIntExtra(MAX, 0) ?: 0,
            indeterminate = intent?.getBooleanExtra(INDETERMINATE, false) ?: false,
        )
        val notification = NotificationBuilder.build(this, spec)
        try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, spec.id, notification, type)
        } catch (_: Throwable) {
            // startForegroundService() obliges the service to call startForeground(): without it Android
            // kills the app. A plain call (no type) first, and only then give up.
            try {
                startForeground(spec.id, notification)
            } catch (_: Throwable) {
            }
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        // Detach, so the final "done" notification posted with the same id is not removed by the stop.
        try {
            stopForeground(STOP_FOREGROUND_DETACH)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    companion object {
        private const val ID = "id"
        private const val TITLE = "title"
        private const val BODY = "body"
        private const val CHANNEL = "channel"
        private const val COLOR = "color"
        private const val PROGRESS = "progress"
        private const val MAX = "max"
        private const val INDETERMINATE = "indeterminate"

        fun start(context: Context, spec: NotificationSpec) {
            val intent = Intent(context, DownloadForegroundService::class.java)
                .putExtra(ID, spec.id)
                .putExtra(TITLE, spec.title)
                .putExtra(BODY, spec.body)
                .putExtra(CHANNEL, spec.channel.name)
                .putExtra(COLOR, spec.colorArgb)
                .putExtra(PROGRESS, spec.progress)
                .putExtra(MAX, spec.progressMax)
                .putExtra(INDETERMINATE, spec.indeterminate)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
