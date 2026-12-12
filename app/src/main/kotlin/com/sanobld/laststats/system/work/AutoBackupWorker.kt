package com.sanobld.laststats.system.work

import android.content.Context
import androidx.work.WorkerParameters
import com.sanobld.laststats.system.BackgroundTasks

/** Saves the automatic backup when it is due. */
class AutoBackupWorker(context: Context, params: WorkerParameters) : TaskWorker(context, params) {
    override val fixedTask: String = BackgroundTasks.AUTO_BACKUP
}
