package com.sanobld.laststats.system.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.sanobld.laststats.system.BackgroundHost
import com.sanobld.laststats.system.BackgroundTaskSpec
import com.sanobld.laststats.system.BackgroundTasks
import java.util.concurrent.TimeUnit

/** Runs the periodic jobs with WorkManager. The unique work name is the task name. */
class WorkScheduler(private val context: Context) : BackgroundHost {
    override val supported: Boolean = true

    private val manager: WorkManager get() = WorkManager.getInstance(context)

    override fun schedule(task: BackgroundTaskSpec) {
        // WorkManager never repeats faster than every 15 minutes.
        val minutes = task.intervalMinutes.coerceAtLeast(15)
        val builder = when (task.name) {
            BackgroundTasks.SCROBBLE_SYNC -> PeriodicWorkRequest.Builder(ScrobbleSyncWorker::class.java, minutes, TimeUnit.MINUTES)
            BackgroundTasks.AUTO_BACKUP -> PeriodicWorkRequest.Builder(AutoBackupWorker::class.java, minutes, TimeUnit.MINUTES)
            BackgroundTasks.WIDGET_REFRESH -> PeriodicWorkRequest.Builder(WidgetRefreshWorker::class.java, minutes, TimeUnit.MINUTES)
            else -> PeriodicWorkRequest.Builder(NotificationWorker::class.java, minutes, TimeUnit.MINUTES)
        }
        val request = builder
            .setInputData(Data.Builder().putString(KEY_TASK, task.name).build())
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (task.needsNetwork) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
                    .build(),
            )
            .build()
        val policy = if (task.replace) {
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        manager.enqueueUniquePeriodicWork(task.name, policy, request)
    }

    override fun cancel(name: String) {
        manager.cancelUniqueWork(name)
    }

    override fun cancelAll() {
        for (n in listOf(
            BackgroundTasks.MILESTONE, BackgroundTasks.RECAP, BackgroundTasks.UPDATE, BackgroundTasks.NEWS,
            BackgroundTasks.SCROBBLE_SYNC, BackgroundTasks.WIDGET_REFRESH, BackgroundTasks.AUTO_BACKUP,
        )) {
            manager.cancelUniqueWork(n)
        }
    }

    companion object {
        const val KEY_TASK = "task"
    }
}
