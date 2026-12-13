package com.sanobld.laststats.system.notifications

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sanobld.laststats.MainActivity
import com.sanobld.laststats.R
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.system.ActiveNotification
import com.sanobld.laststats.system.ActivityBridge
import com.sanobld.laststats.system.NotifAction
import com.sanobld.laststats.system.NotifChannel
import com.sanobld.laststats.system.NotificationCenter
import com.sanobld.laststats.system.NotifStyle
import com.sanobld.laststats.system.NotificationHost
import com.sanobld.laststats.system.NotificationSpec

/** Names of the extras that travel with a notification, a button or a tap. */
object NotifIntents {
    const val PAYLOAD = "ls_payload"
    const val ACTION = "ls_action"
    const val ID = "ls_nid"
}

/** Builds the Android notification for one [NotificationSpec]. */
object NotificationBuilder {
    private fun label(a: NotifAction): String = when (a) {
        NotifAction.MarkRead -> tx("ntf_act_read")
        NotifAction.MarkAll -> tx("ntf_act_read_all")
        NotifAction.Install -> tx("ntf_act_install")
        NotifAction.DownloadUpdate -> L.settingsDownload
    }

    private fun icon(a: NotifAction): Int = when (a) {
        NotifAction.MarkRead -> R.drawable.ic_ntf_done
        NotifAction.MarkAll -> R.drawable.ic_ntf_done_all
        NotifAction.Install -> R.drawable.ic_ntf_install
        NotifAction.DownloadUpdate -> R.drawable.ic_ntf_download
    }

    /** What kind of notification it is, so the system sorts it and shows it well (lock screen, watch, car). */
    private fun category(c: NotifChannel): String = when (c) {
        NotifChannel.Milestone, NotifChannel.Grand -> NotificationCompat.CATEGORY_EVENT
        NotifChannel.Recap -> NotificationCompat.CATEGORY_RECOMMENDATION
        NotifChannel.Update, NotifChannel.News -> NotificationCompat.CATEGORY_STATUS
        NotifChannel.Download, NotifChannel.Sync -> NotificationCompat.CATEGORY_PROGRESS
    }

    /**
     * Accent of the notification. With Material You (Android 12+) the brand red becomes the accent of the
     * wallpaper, like the system notifications; the colours of the news types (alerts, fixes...) stay.
     */
    private fun accent(context: Context, spec: NotificationSpec): Int {
        if (spec.colorArgb != NotificationCenter.BRAND_RED || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return spec.colorArgb
        return try {
            val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            context.getColor(if (night) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
        } catch (_: Throwable) {
            spec.colorArgb
        }
    }

    private val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun openApp(context: Context, spec: NotificationSpec, action: NotifAction?, code: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(NotifIntents.PAYLOAD, spec.payload)
            .putExtra(NotifIntents.ID, spec.id)
        if (action != null) intent.putExtra(NotifIntents.ACTION, action.id)
        return PendingIntent.getActivity(context, code, intent, flags)
    }

    private fun broadcast(context: Context, spec: NotificationSpec, action: NotifAction, code: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction("com.sanobld.laststats.NOTIFICATION_ACTION")
            .putExtra(NotifIntents.ACTION, action.id)
            .putExtra(NotifIntents.PAYLOAD, spec.payload)
            .putExtra(NotifIntents.ID, spec.id)
        return PendingIntent.getBroadcast(context, code, intent, flags)
    }

    fun build(context: Context, spec: NotificationSpec): Notification {
        // Android 16: the new native progress style (rounded, coloured bar, live chip in the status bar)
        if (Build.VERSION.SDK_INT >= 36 && (spec.progress >= 0 || spec.indeterminate)) {
            try {
                return buildProgress36(context, spec)
            } catch (_: Throwable) {
                // falls back to the classic bar below
            }
        }
        val progress = spec.progress >= 0 || spec.indeterminate
        val b = NotificationCompat.Builder(context, spec.channel.id)
            .setSmallIcon(R.drawable.ic_stat_laststats)
            .setColor(accent(context, spec))
            .setCategory(category(spec.channel))
            // Header line: "LastStats • Recaps" (the kind of message, as system apps do)
            .setSubText(NotificationCenter.channelName(spec.channel))
            .setShowWhen(!progress)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentTitle(spec.title)
            .setContentText(spec.body)
            .setAutoCancel(spec.autoCancel)
            .setOngoing(spec.ongoing)
            .setOnlyAlertOnce(spec.onlyAlertOnce)
            .setPriority(if (spec.important) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp(context, spec, null, spec.id * 16))
            .addExtras(Bundle().apply { putString(NotifIntents.PAYLOAD, spec.payload) })

        when (spec.style) {
            NotifStyle.Plain -> Unit
            NotifStyle.BigText -> b.setStyle(NotificationCompat.BigTextStyle().bigText(spec.body))
            NotifStyle.Inbox -> {
                val s = NotificationCompat.InboxStyle().setBigContentTitle(spec.title)
                for (line in spec.lines) s.addLine(line)
                if (spec.lines.isEmpty()) s.addLine(spec.body)
                b.setStyle(s)
            }
        }

        if (spec.progress >= 0 || spec.indeterminate) {
            b.setProgress(spec.progressMax.coerceAtLeast(0), spec.progress.coerceAtLeast(0), spec.indeterminate)
        }

        spec.actions.forEachIndexed { index, a ->
            val code = spec.id * 16 + 1 + index
            // Buttons that show the app (install, download) go straight to the activity: Android 12 blocks
            // starting an activity from a receiver.
            val pending = when (a) {
                NotifAction.Install, NotifAction.DownloadUpdate -> openApp(context, spec, a, code)
                else -> broadcast(context, spec, a, code)
            }
            // The icon shows on watches, in the car and on some phones; the label everywhere
            b.addAction(NotificationCompat.Action.Builder(icon(a), label(a), pending).setShowsUserInterface(a == NotifAction.Install || a == NotifAction.DownloadUpdate).build())
        }
        return b.build()
    }

    @android.annotation.TargetApi(36)
    private fun buildProgress36(context: Context, spec: NotificationSpec): Notification {
        val max = spec.progressMax.coerceAtLeast(1)
        val style = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(listOf(Notification.ProgressStyle.Segment(max).setColor(accent(context, spec))))
        if (spec.indeterminate) style.setProgressIndeterminate(true) else style.setProgress(spec.progress.coerceIn(0, max))
        // The app logo rides along the bar, like the system downloads
        try {
            style.setProgressTrackerIcon(android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_stat_laststats))
        } catch (_: Throwable) {
        }
        val b = Notification.Builder(context, spec.channel.id)
            .setSmallIcon(R.drawable.ic_stat_laststats)
            .setColor(accent(context, spec))
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setSubText(NotificationCenter.channelName(spec.channel))
            .setShowWhen(false)
            .setContentTitle(spec.title)
            .setContentText(spec.body)
            .setAutoCancel(spec.autoCancel)
            .setOngoing(spec.ongoing)
            .setOnlyAlertOnce(spec.onlyAlertOnce)
            .setContentIntent(openApp(context, spec, null, spec.id * 16))
            .setStyle(style)
            .addExtras(
                Bundle().apply {
                    putString(NotifIntents.PAYLOAD, spec.payload)
                    // Live update: the progress is promoted to the top of the shade and shows as a chip
                    // with the percent in the status bar (Notification.EXTRA_REQUEST_PROMOTED_ONGOING)
                    if (spec.ongoing) putBoolean("android.requestPromotedOngoing", true)
                },
            )
        if (!spec.indeterminate) {
            // Percent shown in the status bar chip while it downloads
            b.setShortCriticalText("${(spec.progress.toLong() * 100 / max)} %")
        }
        spec.actions.forEachIndexed { index, a ->
            val code = spec.id * 16 + 1 + index
            val pending = when (a) {
                NotifAction.Install, NotifAction.DownloadUpdate -> openApp(context, spec, a, code)
                else -> broadcast(context, spec, a, code)
            }
            b.addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(context, icon(a)), label(a), pending).build())
        }
        return b.build()
    }
}

/** Shows notifications on Android. */
class AndroidNotifications(private val context: Context) : NotificationHost {
    private val manager = NotificationManagerCompat.from(context)

    override val supported: Boolean = true

    @Volatile
    private var channelsReady = false

    /** Creates the channels once strings are loaded (names are translated). */
    fun ensureChannels() {
        if (channelsReady) return
        channelsReady = true
        try {
            NotificationChannels.create(context)
        } catch (_: Throwable) {
        }
    }

    override fun hasPermission(): Boolean = manager.areNotificationsEnabled()

    override suspend fun requestPermission(): Boolean {
        if (hasPermission()) return true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return hasPermission()
        }
        ActivityBridge.requestNotifications()
        return hasPermission()
    }

    @android.annotation.SuppressLint("MissingPermission")
    override fun post(spec: NotificationSpec) {
        if (!hasPermission()) return
        ensureChannels()
        try {
            manager.notify(spec.id, NotificationBuilder.build(context, spec))
        } catch (_: Throwable) {
        }
    }

    override fun cancel(id: Int) {
        manager.cancel(id)
    }

    override fun active(): List<ActiveNotification> = try {
        val system = context.getSystemService(android.app.NotificationManager::class.java)
        system.activeNotifications.map {
            val extras = it.notification.extras
            ActiveNotification(
                id = it.id,
                channelId = it.notification.channelId.orEmpty(),
                body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                payload = extras.getString(NotifIntents.PAYLOAD).orEmpty(),
            )
        }
    } catch (_: Throwable) {
        emptyList()
    }

    override fun startDownloadService(spec: NotificationSpec) {
        ensureChannels()
        try {
            DownloadForegroundService.start(context, spec)
        } catch (_: Throwable) {
            // The system refused a foreground service: a normal notification still shows the progress.
            post(spec)
        }
    }

    override fun stopDownloadService() {
        try {
            context.stopService(Intent(context, DownloadForegroundService::class.java))
        } catch (_: Throwable) {
        }
    }
}
