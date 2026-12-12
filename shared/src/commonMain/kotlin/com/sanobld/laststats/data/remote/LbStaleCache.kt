package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.appDataDirectory
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.ByteString.Companion.encodeUtf8

/**
 * Last good ListenBrainz answers, kept on disk so the app still shows data offline.
 * One small file per request, the oldest are removed when there are too many.
 */
object LbStaleCache {
    private const val MAX_BYTES = 300 * 1024
    private const val KEEP = 60
    private const val LIMIT = 80

    private val fs = FileSystem.SYSTEM
    private var writes = 0

    private val dir: Path by lazy { (appDataDirectory() + "/lbhttp").toPath() }

    private fun file(url: String): Path = dir / (url.encodeUtf8().md5().hex() + ".json")

    fun save(url: String, bytes: ByteArray) {
        if (bytes.size > MAX_BYTES) return
        try {
            fs.createDirectories(dir)
            fs.write(file(url)) { write(bytes) }
            if (++writes % 20 == 0) prune()
        } catch (_: Exception) {
        }
    }

    fun load(url: String): ByteArray? = try {
        val f = file(url)
        if (fs.exists(f)) fs.read(f) { readByteArray() } else null
    } catch (_: Exception) {
        null
    }

    private fun prune() {
        try {
            val all = fs.list(dir)
            if (all.size <= LIMIT) return
            val sorted = all.sortedBy { fs.metadataOrNull(it)?.lastModifiedAtMillis ?: 0L }
            for (p in sorted.take(all.size - KEEP)) fs.delete(p)
        } catch (_: Exception) {
        }
    }

    fun clear() {
        try {
            if (fs.exists(dir)) fs.deleteRecursively(dir)
        } catch (_: Exception) {
        }
    }
}
