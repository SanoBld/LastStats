package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.UpdateChannel
import com.sanobld.laststats.data.model.UpdateInfo
import com.sanobld.laststats.data.remote.UpdateService
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock

/** Looks for an update when the app starts. There is no dialog: the news bell on the dashboard shows it. */
object UpdateStartup {
    /** Returns the update found, or null. Call it once after the first screen is shown. */
    suspend fun run(): UpdateInfo? {
        delay(800)
        UpdateInstaller.cleanupUpdateFiles()
        val settings = AppContainer.instance.settings
        if (!settings.get(Prefs.autoUpdateCheck)) return null
        val channel = if (settings.get(Prefs.betaChannel)) UpdateChannel.Beta else UpdateChannel.Stable
        val info = UpdateService.checkForUpdate(channel)
        settings.put(Prefs.lastUpdateCheck, Clock.System.now().toEpochMilliseconds())
        return info
    }
}
