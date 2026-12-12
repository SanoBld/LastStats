package com.sanobld.laststats.system.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sanobld.laststats.system.BackgroundTasks

/** Runs one named background task. The name comes from the work request input. */
abstract class TaskWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    protected open val fixedTask: String? = null

    override suspend fun doWork(): Result {
        val name = fixedTask ?: inputData.getString(WorkScheduler.KEY_TASK) ?: return Result.success()
        // BackgroundTasks never throws, so a failing job is not retried in a loop.
        BackgroundTasks.run(name)
        return Result.success()
    }
}

/** Milestone, recap, update and news reminders. The task name is in the input data. */
class NotificationWorker(context: Context, params: WorkerParameters) : TaskWorker(context, params)
