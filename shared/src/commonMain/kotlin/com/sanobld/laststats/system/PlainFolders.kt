package com.sanobld.laststats.system

import okio.FileSystem
import okio.Path.Companion.toPath

/** File operations on a folder given as a plain path (desktop, iPhone). */
object PlainFolders {
    private val fs get() = FileSystem.SYSTEM

    fun write(folder: String, name: String, bytes: ByteArray): Boolean = try {
        val dir = folder.toPath()
        fs.createDirectories(dir)
        fs.write(dir / name) { write(bytes) }
        true
    } catch (_: Exception) {
        false
    }

    fun list(folder: String): List<String> = try {
        val dir = folder.toPath()
        if (fs.exists(dir)) fs.list(dir).map { it.name } else emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    fun delete(folder: String, name: String) {
        try {
            fs.delete(folder.toPath() / name)
        } catch (_: Exception) {
        }
    }

    fun exists(folder: String): Boolean = try {
        val meta = fs.metadataOrNull(folder.toPath())
        meta != null && meta.isDirectory
    } catch (_: Exception) {
        false
    }
}
