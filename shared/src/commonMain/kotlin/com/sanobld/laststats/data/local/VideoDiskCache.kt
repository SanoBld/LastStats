package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.data.remote.ApiHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8
import okio.Path

/**
 * Saves the animated covers (motion artwork) on disk, one folder per video named after the SHA-1 of its address,
 * so they play offline and are not downloaded again.
 *  - HLS (.m3u8): the lowest quality variant is downloaded segment by segment, and a local playlist
 *    with relative names is written last.
 *  - Plain files (.mp4 and others): downloaded as one file.
 * A folder counts only once its `index` file exists, so a half-downloaded video is never played.
 * The oldest folders (by time of last play) are removed first.
 *
 * Only Android plays local HLS reliably, so other platforms keep streaming.
 */
object VideoDiskCache {
    /** True on the platforms that can play the saved files. */
    val supported: Boolean get() = PlatformCaps.name == "android"

    /** Size limit in bytes: 0 is no limit, a negative value turns the disk cache off. */
    var maxBytes: Long = 500L * 1024 * 1024

    private val dir by lazy { StorageIo.path(appDataDirectory(), "video_cache") }
    private val busy = HashSet<String>()
    private val lock = Mutex()

    private const val PLAYLIST_TIMEOUT_MS = 20_000L
    private const val FILE_TIMEOUT_MS = 60_000L

    private fun idOf(url: String) = url.encodeUtf8().sha1().hex()

    private fun folderOf(url: String): Path = dir / idOf(url)

    private fun isReady(url: String): Boolean = StorageIo.exists(folderOf(url) / "index")

    /** Moves the folder time forward, so the video is kept longer. */
    private fun touch(folder: Path) {
        val mark = folder / ".last_played"
        StorageIo.writeText(mark, "1")
        StorageIo.delete(mark)
    }

    /** Local file to play for [url], or null when the video is not saved. */
    suspend fun localPath(url: String): String? {
        if (!supported || maxBytes < 0L) return null
        return withContext(IoDispatcher) {
            try {
                if (!isReady(url)) return@withContext null
                val folder = folderOf(url)
                touch(folder)
                val name = StorageIo.readText(folder / "target")?.trim().orEmpty()
                if (name.isEmpty()) return@withContext null
                val file = folder / name
                if (StorageIo.exists(file)) file.toString() else null
            } catch (_: Exception) {
                null
            }
        }
    }

    /** Downloads [url] in the background. It does nothing when the video is saved or already loading. */
    fun storeInBackground(scope: CoroutineScope, url: String) {
        if (!supported || maxBytes < 0L) return
        scope.launch(IoDispatcher) {
            val mine = lock.withLock { busy.add(url) }
            if (!mine) return@launch
            try {
                store(url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                lock.withLock { busy.remove(url) }
            }
        }
    }

    private suspend fun store(url: String) {
        if (isReady(url)) return
        val folder = folderOf(url)
        StorageIo.delete(folder)
        StorageIo.ensureDir(folder)
        try {
            val target: String
            if (url.substringBefore('?').endsWith(".m3u8")) {
                target = storeHls(url, folder)
            } else {
                val bytes = fetchBytes(url, FILE_TIMEOUT_MS)
                if (!StorageIo.writeAtomic(folder / "video.mp4", bytes)) error("write failed")
                target = "video.mp4"
            }
            StorageIo.writeText(folder / "target", target)
            StorageIo.writeText(folder / "index", "1") // written last
            enforce(maxBytes)
        } catch (e: CancellationException) {
            StorageIo.delete(folder)
            throw e
        } catch (_: Exception) {
            StorageIo.delete(folder)
        }
    }

    private suspend fun fetchBytes(url: String, timeoutMs: Long): ByteArray {
        val res = ApiHttp.get(url, timeoutMs = timeoutMs)
        if (!res.ok || res.bytes.isEmpty()) error("http ${res.status}")
        return res.bytes
    }

    private suspend fun fetchText(url: String): String = fetchBytes(url, PLAYLIST_TIMEOUT_MS).decodeToString()

    /** Downloads an HLS playlist and its segments. Returns the name of the local playlist file. */
    private suspend fun storeHls(url: String, folder: Path): String {
        var base = url
        var text = fetchText(base)

        // Master playlist: keep the variant with the lowest bandwidth. The cover is small.
        if (text.contains("#EXT-X-STREAM-INF")) {
            val lines = text.lines()
            var best: String? = null
            var bestBandwidth = Long.MAX_VALUE
            for (i in 0 until lines.size - 1) {
                val line = lines[i]
                if (!line.startsWith("#EXT-X-STREAM-INF")) continue
                val bw = BANDWIDTH.find(line)?.groupValues?.get(1)?.toLongOrNull() ?: bestBandwidth
                if (bw < bestBandwidth) {
                    bestBandwidth = bw
                    best = lines[i + 1].trim()
                }
            }
            val variant = best ?: error("no variant")
            base = resolve(base, variant)
            text = fetchText(base)
        }
        if (text.contains("#EXT-X-KEY")) error("encrypted")

        val out = StringBuilder()
        var n = 0
        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXT-X-MAP")) {
                val m = URI_ATTR.find(line)
                if (m != null) {
                    val ref = m.groupValues[1]
                    val bytes = fetchBytes(resolve(base, ref), FILE_TIMEOUT_MS)
                    if (!StorageIo.writeAtomic(folder / "init.mp4", bytes)) error("write failed")
                    out.append(line.replace(ref, "init.mp4")).append('\n')
                    continue
                }
            }
            if (line.startsWith("#")) {
                out.append(line).append('\n')
                continue
            }
            val name = "seg" + n++ + extensionOf(line)
            val bytes = fetchBytes(resolve(base, line), FILE_TIMEOUT_MS)
            if (!StorageIo.writeAtomic(folder / name, bytes)) error("write failed")
            out.append(name).append('\n')
        }
        if (!StorageIo.writeText(folder / "local.m3u8", out.toString())) error("write failed")
        return "local.m3u8"
    }

    private val BANDWIDTH = Regex("BANDWIDTH=(\\d+)")
    private val URI_ATTR = Regex("URI=\"([^\"]+)\"")

    private fun extensionOf(ref: String): String {
        val path = ref.substringBefore('?').substringBefore('#')
        val i = path.lastIndexOf('.')
        return if (i < 0 || path.length - i > 6 || path.indexOf('/', i) >= 0) ".bin" else path.substring(i)
    }

    /** Turns a relative address from a playlist into a full one. */
    internal fun resolve(base: String, ref: String): String {
        if (ref.startsWith("http://") || ref.startsWith("https://")) return ref
        val schemeEnd = base.indexOf("://")
        if (schemeEnd < 0) return ref
        val scheme = base.substring(0, schemeEnd)
        val rest = base.substring(schemeEnd + 3)
        val slash = rest.indexOf('/')
        val host = if (slash < 0) rest else rest.substring(0, slash)
        val basePath = (if (slash < 0) "/" else rest.substring(slash)).substringBefore('?').substringBefore('#')
        if (ref.startsWith("//")) return "$scheme:$ref"

        val query = if (ref.contains('?')) "?" + ref.substringAfter('?').substringBefore('#') else ""
        val refPath = ref.substringBefore('?').substringBefore('#')
        val full = if (refPath.startsWith("/")) refPath else basePath.substringBeforeLast('/') + "/" + refPath

        val parts = ArrayList<String>()
        for (seg in full.split('/')) {
            when (seg) {
                "", "." -> {}
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                else -> parts.add(seg)
            }
        }
        return "$scheme://$host/" + parts.joinToString("/") + query
    }

    // ── Size and clean up ────────────────────────────────────────────────────

    suspend fun totalBytes(): Long {
        if (!supported) return 0L
        return withContext(IoDispatcher) { StorageIo.totalSize(dir) }
    }

    /**
     * Removes the least recently played videos until the cache is under [limit] bytes.
     * A negative limit removes everything. 0 means no limit.
     */
    suspend fun enforce(limit: Long) {
        if (!supported || limit == 0L) return
        if (limit < 0L) return clear()
        withContext(IoDispatcher) {
            val folders = StorageIo.list(dir).filter { StorageIo.isDirectory(it) }.sortedBy { StorageIo.modified(it) }
            var total = folders.sumOf { StorageIo.totalSize(it) }
            for (f in folders) {
                if (total <= limit) break
                total -= StorageIo.totalSize(f)
                StorageIo.delete(f)
            }
        }
    }

    suspend fun clear() {
        if (!supported) return
        withContext(IoDispatcher) { StorageIo.clearDir(dir) }
    }
}
