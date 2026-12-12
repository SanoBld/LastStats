package com.sanobld.laststats.system

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/**
 * Periodic jobs that run while the app is open (desktop and iPhone have no system scheduler for us).
 * The first run comes after a short delay, then every interval.
 */
class InProcessScheduler(private val firstDelayMinutes: Long = 2) : BackgroundHost {
    override val supported: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val jobs = HashMap<String, Job>()
    private val mutex = Mutex()

    // Tiny critical sections only, so a short spin is fine (no synchronized in common code).
    private inline fun <T> locked(block: () -> T): T {
        while (!mutex.tryLock()) { /* wait */ }
        try {
            return block()
        } finally {
            mutex.unlock()
        }
    }

    override fun schedule(task: BackgroundTaskSpec) {
        locked {
            val old = jobs[task.name]
            if (!task.replace && old != null && old.isActive) return
            old?.cancel()
            jobs[task.name] = scope.launch {
                delay(firstDelayMinutes.coerceAtMost(task.intervalMinutes) * 60_000L)
                while (true) {
                    try {
                        BackgroundTasks.run(task.name)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                    delay(task.intervalMinutes.coerceAtLeast(1) * 60_000L)
                }
            }
        }
    }

    override fun cancel(name: String) {
        locked {
            jobs.remove(name)?.cancel()
        }
    }

    override fun cancelAll() {
        locked {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
        }
    }
}
