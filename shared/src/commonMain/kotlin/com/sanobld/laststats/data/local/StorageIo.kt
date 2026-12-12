package com.sanobld.laststats.data.local

import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/** Small file helpers shared by every disk cache. Nothing here throws: failures return null, false or 0. */
internal object StorageIo {
    val fs: FileSystem = FileSystem.SYSTEM

    fun path(vararg parts: String): Path {
        var p = parts[0].toPath()
        for (i in 1 until parts.size) p = p / parts[i]
        return p
    }

    fun ensureDir(dir: Path): Boolean = try {
        fs.createDirectories(dir)
        true
    } catch (_: Exception) {
        false
    }

    /** Writes to a temporary file first, then renames it, so a crash never leaves a half-written file. */
    fun writeAtomic(target: Path, bytes: ByteArray): Boolean = try {
        target.parent?.let { fs.createDirectories(it) }
        val tmp = target.parent!! / (target.name + ".tmp")
        fs.write(tmp) { write(bytes) }
        try {
            fs.atomicMove(tmp, target)
        } catch (_: Exception) {
            // Some systems refuse to replace an existing file.
            fs.delete(target)
            fs.atomicMove(tmp, target)
        }
        true
    } catch (_: Exception) {
        false
    }

    fun writeText(target: Path, text: String): Boolean = writeAtomic(target, text.encodeToByteArray())

    fun readBytes(file: Path): ByteArray? = try {
        if (fs.exists(file)) fs.read(file) { readByteArray() } else null
    } catch (_: Exception) {
        null
    }

    fun readText(file: Path): String? = readBytes(file)?.decodeToString()

    fun exists(p: Path): Boolean = try {
        fs.exists(p)
    } catch (_: Exception) {
        false
    }

    fun delete(p: Path) {
        try {
            if (fs.exists(p)) fs.deleteRecursively(p)
        } catch (_: Exception) {
        }
    }

    fun list(dir: Path): List<Path> = try {
        if (fs.exists(dir)) fs.list(dir) else emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    fun size(file: Path): Long = try {
        fs.metadataOrNull(file)?.size ?: 0L
    } catch (_: Exception) {
        0L
    }

    fun isDirectory(p: Path): Boolean = try {
        fs.metadataOrNull(p)?.isDirectory == true
    } catch (_: Exception) {
        false
    }

    fun modified(p: Path): Long = try {
        fs.metadataOrNull(p)?.lastModifiedAtMillis ?: 0L
    } catch (_: Exception) {
        0L
    }

    /** Total size of a file or of everything inside a folder. */
    fun totalSize(p: Path): Long {
        if (!exists(p)) return 0L
        if (!isDirectory(p)) return size(p)
        var total = 0L
        for (child in list(p)) total += totalSize(child)
        return total
    }

    /** Empties a folder but keeps the folder itself. */
    fun clearDir(dir: Path) {
        for (child in list(dir)) delete(child)
        ensureDir(dir)
    }
}
