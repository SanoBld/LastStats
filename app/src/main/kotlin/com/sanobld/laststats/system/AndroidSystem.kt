package com.sanobld.laststats.system

import android.app.Application
import com.sanobld.laststats.system.icon.AndroidAppIcon
import com.sanobld.laststats.system.notifications.AndroidNotifications
import com.sanobld.laststats.system.share.AndroidFiles
import com.sanobld.laststats.system.update.AndroidInstaller
import com.sanobld.laststats.system.widgets.AndroidWidgets
import com.sanobld.laststats.system.work.WorkScheduler

/** Puts the Android implementations into [SystemHost]. Call it once in Application.onCreate. */
object AndroidSystem {
    private lateinit var notifications: AndroidNotifications
    private lateinit var icon: AndroidAppIcon

    fun install(app: Application) {
        notifications = AndroidNotifications(app)
        icon = AndroidAppIcon(app)
        SystemHost.notifications = notifications
        SystemHost.widgets = AndroidWidgets(app)
        SystemHost.background = WorkScheduler(app)
        SystemHost.installer = AndroidInstaller(app)
        SystemHost.appIcon = icon
        SystemHost.files = AndroidFiles(app)
    }

    /** Call after the shared start-up, when the strings are ready. */
    fun createChannels() {
        notifications.ensureChannels()
    }

    /** Applies a launcher icon change that was waiting. */
    fun applyPendingIcon() {
        icon.applyPending()
    }
}
