package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.appDataDirectory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import okio.buffer

/**
 * Small text file with the errors the app did not expect.
 * The person can share it from the backup screen when they report a bug.
 */
object CrashLogStore {
    private const val MAX_BYTES = 512 * 1024
    private const val STACK_LINES = 12

    private val lock = Mutex()
    private val dir by lazy { StorageIo.path(appDataDirectory(), "logs") }
    private val file by lazy { dir / "crash_log.txt" }

    /** Path of the log file. */
    fun path(): String = file.toString()

    /** Adds one entry. It never throws: a failing log must not break what already failed. */
    suspend fun logError(error: Throwable, context: String? = null) {
        try {
            val stamp = Clock.System.now().toString()
            val stack = error.stackTraceToString().lines().take(STACK_LINES).joinToString("\n")
            val tag = if (context != null) "[$context] " else ""
            val entry = "── $stamp $tag────────────\n${error.toString()}\n$stack\n\n"
            lock.withLock { withContext(IoDispatcher) { append(entry) } }
        } catch (_: Exception) {
        }
    }

    /** Same as [logError] but without waiting. Used from the crash handler, where the app is about to stop. */
    fun logErrorBlocking(error: Throwable, context: String? = null) {
        try {
            val stamp = Clock.System.now().toString()
            val stack = error.stackTraceToString().lines().take(STACK_LINES).joinToString("\n")
            val tag = if (context != null) "[$context] " else ""
            append("── $stamp $tag────────────\n${error.toString()}\n$stack\n\n")
        } catch (_: Exception) {
        }
    }

    private fun append(text: String) {
        StorageIo.ensureDir(dir)
        val sink = StorageIo.fs.appendingSink(file).buffer()
        try {
            sink.writeUtf8(text)
        } finally {
            sink.close()
        }
        // Cut the top when the file gets big, so a recurring error does not grow it forever.
        if (StorageIo.size(file) > MAX_BYTES) {
            val content = StorageIo.readText(file) ?: return
            StorageIo.writeText(file, content.takeLast(MAX_BYTES / 2))
        }
    }

    suspend fun hasEntries(): Boolean = withContext(IoDispatcher) { StorageIo.size(file) > 0L }

    /** The whole text of the log, empty when there is none. */
    suspend fun read(): String = withContext(IoDispatcher) { StorageIo.readText(file).orEmpty() }

    suspend fun clear() {
        lock.withLock { withContext(IoDispatcher) { StorageIo.delete(file) } }
    }
}
