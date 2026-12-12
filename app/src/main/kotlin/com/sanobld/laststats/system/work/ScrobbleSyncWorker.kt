package com.sanobld.laststats.system.work

import android.content.Context
import androidx.work.WorkerParameters
import com.sanobld.laststats.system.BackgroundTasks

/** Downloads the new scrobbles in the background. */
class ScrobbleSyncWorker(context: Context, params: WorkerParameters) : TaskWorker(context, params) {
    override val fixedTask: String = BackgroundTasks.SCROBBLE_SYNC
}
