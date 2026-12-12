package com.sanobld.laststats.core

import com.sanobld.laststats.ui.components.M3Overlay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Launches work started by a button. An uncaught error in a screen coroutine would crash the
 * whole app on Android: here it becomes a short message instead. Cancellation still works.
 */
fun CoroutineScope.launchSafely(block: suspend CoroutineScope.() -> Unit): Job = launch {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        M3Overlay.toast(e.message?.takeIf { it.isNotBlank() } ?: e.toString())
    }
}
