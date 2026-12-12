package com.sanobld.laststats.system.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.system.NotifAction
import com.sanobld.laststats.system.NotificationCenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Handles the buttons under a notification that do not need the screen ("Mark as read"). */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = NotifAction.of(intent.getStringExtra(NotifIntents.ACTION)) ?: return
        val payload = intent.getStringExtra(NotifIntents.PAYLOAD)
        val id = intent.getIntExtra(NotifIntents.ID, -1)
        // The system gives a receiver about ten seconds: keep it alive for the work.
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + IoDispatcher).launch {
            try {
                val container = AppContainer.instanceOrNull
                if (container != null) {
                    withTimeoutOrNull(7_000) { container.storageReady.first { it } }
                    NotificationCenter.handleAction(action, payload)
                    container.settings.flush()
                }
            } catch (_: Throwable) {
            } finally {
                if (id >= 0) {
                    try {
                        context.getSystemService(NotificationManager::class.java)?.cancel(id)
                    } catch (_: Throwable) {
                    }
                }
                pending.finish()
            }
        }
    }
}
