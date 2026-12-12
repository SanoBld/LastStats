package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Work that starts with the app, once the storage is ready: reminders, automatic backup, widgets. */
object SystemStartup {
    private var started = false

    private suspend fun safely(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun start(container: AppContainer) {
        if (started) return
        started = true
        container.appScope.launch {
            container.storageReady.first { it }
            safely { BackgroundTasks.scheduleAll() }
            safely { AutoBackupService.checkAndRunIfDue() }
            safely { WidgetService.updateAll(force = false) }
        }
    }
}
