package com.sanobld.laststats.system.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.sanobld.laststats.system.NotifChannel
import com.sanobld.laststats.system.NotificationCenter

/** Creates the notification channels. Safe to call again: the system only updates the names. */
object NotificationChannels {
    private fun importance(c: NotifChannel): Int = when (c) {
        NotifChannel.Milestone -> NotificationManager.IMPORTANCE_DEFAULT
        NotifChannel.Grand -> NotificationManager.IMPORTANCE_HIGH
        NotifChannel.Recap -> NotificationManager.IMPORTANCE_LOW
        NotifChannel.Update -> NotificationManager.IMPORTANCE_HIGH
        NotifChannel.News -> NotificationManager.IMPORTANCE_DEFAULT
        NotifChannel.Download -> NotificationManager.IMPORTANCE_LOW
        NotifChannel.Sync -> NotificationManager.IMPORTANCE_LOW
    }

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        for (c in NotifChannel.entries) {
            val channel = NotificationChannel(c.id, NotificationCenter.channelName(c), importance(c))
            channel.description = NotificationCenter.channelDescription(c)
            if (c == NotifChannel.Download || c == NotifChannel.Sync) {
                channel.setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
