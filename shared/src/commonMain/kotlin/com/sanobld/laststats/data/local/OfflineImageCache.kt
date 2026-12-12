package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.data.remote.ApiHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable

/**
 * Pictures saved on disk so covers show offline and without downloading twice.
 * Every picture is one file. A small index file keeps the last time each one was used, to remove the oldest first.
 * The most used pictures are also kept in memory.
 */
object OfflineImageCache {
    @Serializable
    private class Entry(val f: String, val a: Long, val s: Long)

    @Serializable
    private class Index(val id: Int = 0, val e: Map<String, Entry> = emptyMap())

    private const val MEM_MAX_BYTES = 64L * 1024 * 1024
    private const val MEM_MAX_ENTRIES = 400
    private const val DOWNLOAD_TIMEOUT_MS = 8_000L
    private const val TOUCH_AFTER_MS = 10L * 60 * 1000

    /** Size limit in bytes chosen by the person. 0 means no limit. */
    var maxBytes: Long = 0L

    private val dir by lazy { StorageIo.path(appDataDirectory(), "img_cache") }
    private val indexFile by lazy { dir / "meta.json" }

    private val lock = Mutex()
    private val meta = LinkedHashMap<String, Entry>()
    private val mem = LinkedHashMap<String, ByteArray>()
    private val inflight = HashMap<String, CompletableDeferred<Unit>>()
    private var memBytes = 0L
    private var usedBytes = 0L
    private var nextId = 0
    private var loaded = false
    private var touched = 0

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    private fun binFile(key: String) = dir / "$key.bin"

    // ── Index ────────────────────────────────────────────────────────────────

    /** Call once at start so the index is ready for the first picture. */
    suspend fun init() {
        lock.withLock { withContext(IoDispatcher) { loadLocked() } }
    }

    private fun loadLocked() {
        if (loaded) return
        loaded = true
        StorageIo.ensureDir(dir)
        val raw = StorageIo.readText(indexFile) ?: return
        try {
            val idx = AppJson.decodeFromString(Index.serializer(), raw)
            nextId = idx.id
            meta.clear()
            usedBytes = 0L
            for ((url, e) in idx.e) {
                meta[url] = e
                usedBytes += e.s
            }
        } catch (_: Exception) {
        }
    }

    private fun saveIndexLocked() {
        try {
            val text = AppJson.encodeToString(Index.serializer(), Index(nextId, LinkedHashMap(meta)))
            StorageIo.writeText(indexFile, text)
            touched = 0
        } catch (_: Exception) {
        }
    }

    // ── Memory copy ──────────────────────────────────────────────────────────

    private fun memPut(url: String, bytes: ByteArray) {
        mem.remove(url)?.let { memBytes -= it.size }
        mem[url] = bytes
        memBytes += bytes.size
        while ((memBytes > MEM_MAX_BYTES || mem.size > MEM_MAX_ENTRIES) && mem.isNotEmpty()) {
            val first = mem.keys.first()
            memBytes -= mem.remove(first)!!.size
        }
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    private fun readLocked(url: String): ByteArray? {
        val entry = meta[url] ?: return null
        var bytes = mem[url]
        if (bytes != null) {
            memPut(url, bytes) // moves it to the end: most recently used
        } else {
            bytes = StorageIo.readBytes(binFile(entry.f))
            if (bytes == null) {
                // The file is gone, so forget the entry.
                usedBytes -= entry.s
                meta.remove(url)
                return null
            }
            memPut(url, bytes)
        }
        // Remember the time of use, but write the index rarely.
        val now = nowMs()
        if (now - entry.a > TOUCH_AFTER_MS) {
            meta[url] = Entry(entry.f, now, entry.s)
            if (++touched >= 25) saveIndexLocked()
        }
        return bytes
    }

    /** The saved bytes of a picture, or null when it is not saved. Never downloads. */
    suspend fun peek(url: String): ByteArray? {
        if (url.isBlank()) return null
        return lock.withLock { withContext(IoDispatcher) { loadLocked(); readLocked(url) } }
    }

    suspend fun has(url: String): Boolean =
        lock.withLock { loadLocked(); meta.containsKey(url) }

    /** Bytes of a picture: from the cache when saved, otherwise downloaded once and saved. */
    suspend fun bytesFor(url: String): ByteArray? {
        if (url.isBlank()) return null
        peek(url)?.let { return it }
        download(url)
        return peek(url)
    }

    // ── Download ─────────────────────────────────────────────────────────────

    private suspend fun download(url: String) {
        val mine = CompletableDeferred<Unit>()
        val other = lock.withLock {
            val running = inflight[url]
            if (running == null) inflight[url] = mine
            running
        }
        if (other != null) {
            other.await()
            return
        }
        try {
            val res = ApiHttp.get(url, timeoutMs = DOWNLOAD_TIMEOUT_MS)
            if (res.ok && res.bytes.isNotEmpty()) put(url, res.bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        } finally {
            lock.withLock { inflight.remove(url) }
            mine.complete(Unit)
        }
    }

    /** Starts a download in the background so the next read finds the picture saved. */
    fun warm(scope: CoroutineScope, url: String) {
        if (url.isBlank()) return
        scope.launch(IoDispatcher) {
            if (!has(url)) download(url)
        }
    }

    // ── Write ────────────────────────────────────────────────────────────────

    /** Saves a picture. Old pictures are removed first when the size limit would be passed. */
    suspend fun put(url: String, bytes: ByteArray) {
        if (url.isBlank() || bytes.isEmpty()) return
        lock.withLock {
            withContext(IoDispatcher) {
                loadLocked()
                val limit = maxBytes
                val old = meta[url]
                if (old != null) {
                    usedBytes += bytes.size - old.s
                    meta[url] = Entry(old.f, nowMs(), bytes.size.toLong())
                    StorageIo.writeAtomic(binFile(old.f), bytes)
                    memPut(url, bytes)
                    saveIndexLocked()
                    return@withContext
                }
                if (limit > 0L) {
                    if (bytes.size > limit) return@withContext
                    val overflow = usedBytes + bytes.size - limit
                    if (overflow > 0L) evictLocked(overflow)
                }
                val key = (nextId++).toString()
                if (!StorageIo.writeAtomic(binFile(key), bytes)) return@withContext
                meta[url] = Entry(key, nowMs(), bytes.size.toLong())
                usedBytes += bytes.size
                memPut(url, bytes)
                saveIndexLocked()
            }
        }
    }

    // ── Clean up ─────────────────────────────────────────────────────────────

    private fun evictLocked(bytesToFree: Long) {
        if (bytesToFree <= 0L || meta.isEmpty()) return
        val oldestFirst = meta.entries.sortedBy { it.value.a }
        var freed = 0L
        for ((url, e) in oldestFirst) {
            if (freed >= bytesToFree) break
            StorageIo.delete(binFile(e.f))
            freed += e.s
            usedBytes -= e.s
            meta.remove(url)
            mem.remove(url)?.let { memBytes -= it.size }
        }
        saveIndexLocked()
    }

    /** Removes the least recently used pictures until [bytesToFree] bytes are free. */
    suspend fun evictLru(bytesToFree: Long) {
        lock.withLock { withContext(IoDispatcher) { loadLocked(); evictLocked(bytesToFree) } }
    }

    /** Brings the cache under [maxBytes]. */
    suspend fun enforce() {
        val limit = maxBytes
        if (limit <= 0L) return
        lock.withLock {
            withContext(IoDispatcher) {
                loadLocked()
                if (usedBytes > limit) evictLocked(usedBytes - limit)
            }
        }
    }

    suspend fun totalBytes(): Long = lock.withLock { withContext(IoDispatcher) { loadLocked(); usedBytes } }

    suspend fun count(): Int = lock.withLock { withContext(IoDispatcher) { loadLocked(); meta.size } }

    suspend fun clear() {
        lock.withLock {
            withContext(IoDispatcher) {
                mem.clear()
                memBytes = 0L
                meta.clear()
                usedBytes = 0L
                nextId = 0
                StorageIo.clearDir(dir)
                loaded = true
            }
        }
    }
}
