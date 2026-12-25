package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.appDataDirectory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import okio.ByteString.Companion.encodeUtf8

/**
 * Song extracts of the year recap, kept so that opening it again downloads nothing.
 * An extract not used for [KEEP_MS] is deleted, and the oldest ones leave first when [maxBytes] is passed.
 * Entries are found by song (not by link: Deezer links expire after a while).
 * Pictures are not here: [OfflineImageCache] already keeps them.
 */
object RecapAudioCache {
    @Serializable
    class Entry(
        val url: String,
        val title: String,
        val cover: String,
        val id: String,
        val file: String,
        val usedAt: Long,
    )

    @Serializable
    private class Index(val e: Map<String, Entry> = emptyMap())

    private const val KEEP_MS = 30L * 24 * 60 * 60 * 1000
    private val maxBytes: Long = (if (PlatformCaps.lowEnd) 60L else 150L) * 1024 * 1024

    private val dir by lazy { StorageIo.path(appDataDirectory(), "yr_audio") }
    private val indexFile by lazy { dir / "index.json" }

    private val lock = Mutex()
    private var meta: LinkedHashMap<String, Entry>? = null

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    private suspend fun <T> locked(block: (LinkedHashMap<String, Entry>) -> T): T =
        lock.withLock { withContext(IoDispatcher) { block(loadLocked()) } }

    private fun loadLocked(): LinkedHashMap<String, Entry> {
        meta?.let { return it }
        val out = LinkedHashMap<String, Entry>()
        try {
            StorageIo.readText(indexFile)?.let { out.putAll(AppJson.decodeFromString(Index.serializer(), it).e) }
        } catch (_: Exception) {
        }
        meta = out
        return out
    }

    private fun saveLocked(m: Map<String, Entry>) {
        try {
            StorageIo.writeText(indexFile, AppJson.encodeToString(Index.serializer(), Index(m)))
        } catch (_: Exception) {
        }
    }

    fun pathOf(entry: Entry): String = (dir / entry.file).toString()

    /** The saved extract of the song [key], or null. Using it starts its 30 days again. */
    suspend fun find(key: String): Entry? = locked { m ->
        val e = m[key] ?: return@locked null
        if (nowMs() - e.usedAt > KEEP_MS || !StorageIo.exists(dir / e.file)) {
            m.remove(key)
            saveLocked(m)
            return@locked null
        }
        val used = Entry(e.url, e.title, e.cover, e.id, e.file, nowMs())
        m[key] = used
        saveLocked(m)
        used
    }

    /**
     * Saves the extract of the song [key] and returns the path of its file, or null when it could not be kept.
     * Without [bytes], only remembers that [key] plays the file already saved for [url].
     */
    suspend fun save(key: String, url: String, title: String, cover: String, id: String, bytes: ByteArray? = null): String? = locked { m ->
        val name = "s" + url.encodeUtf8Hash() + ".mp3"
        val file = dir / name
        if (bytes != null) {
            if (!StorageIo.writeAtomic(file, bytes)) return@locked null
        } else if (!StorageIo.exists(file)) {
            return@locked null
        }
        m[key] = Entry(url, title, cover, id, name, nowMs())
        saveLocked(m)
        file.toString()
    }

    /** Deletes what is too old or too much. Call at app start and when the recap closes. */
    suspend fun prune() = locked { m ->
        // Extracts were stored here before, and only until the recap closed
        StorageIo.delete(StorageIo.path(appDataDirectory(), "yr_tmp"))
        val now = nowMs()
        var total = 0L
        val kept = HashSet<String>()
        for ((key, e) in m.entries.sortedByDescending { it.value.usedAt }.map { it.key to it.value }) {
            val size = StorageIo.size(dir / e.file)
            val extra = if (e.file in kept) 0L else size
            if (now - e.usedAt > KEEP_MS || size == 0L || total + extra > maxBytes) {
                m.remove(key)
            } else {
                total += extra
                kept.add(e.file)
            }
        }
        for (f in StorageIo.list(dir)) if (f.name != indexFile.name && f.name !in kept) StorageIo.delete(f)
        if (StorageIo.exists(dir)) saveLocked(m)
    }

    suspend fun totalBytes(): Long = locked { _ -> StorageIo.list(dir).sumOf { StorageIo.size(it) } }

    suspend fun clear() = locked { m ->
        m.clear()
        StorageIo.delete(dir)
    }

    private fun String.encodeUtf8Hash(): String = encodeUtf8().sha1().hex()
}
