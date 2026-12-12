package com.sanobld.laststats.system.work

import android.content.Context
import androidx.work.WorkerParameters
import com.sanobld.laststats.system.BackgroundTasks

/** Refreshes the home screen widgets. */
class WidgetRefreshWorker(context: Context, params: WorkerParameters) : TaskWorker(context, params) {
    override val fixedTask: String = BackgroundTasks.WIDGET_REFRESH
}
