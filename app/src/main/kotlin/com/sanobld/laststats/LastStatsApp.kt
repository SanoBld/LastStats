package com.sanobld.laststats

import android.app.Application
import com.sanobld.laststats.system.AndroidSystem

class LastStatsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        AndroidPlatform.app = this
        // The hosts must exist before the shared start-up and before any background worker runs.
        AndroidSystem.install(this)
        AppBootstrap.start()
        AndroidSystem.createChannels()
    }

    /**
     * The system needs memory: the decoded pictures are dropped (they come back from the disk cache).
     * Called on the main thread, as [com.sanobld.laststats.ui.components.ImageMemory] requires.
     */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND || level == TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_RUNNING_CRITICAL) {
            com.sanobld.laststats.ui.components.ImageMemory.clear()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        com.sanobld.laststats.ui.components.ImageMemory.clear()
    }

    companion object {
        lateinit var instance: LastStatsApp
            private set
    }
}
