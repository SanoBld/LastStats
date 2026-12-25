package com.sanobld.laststats.core

import kotlinx.datetime.Clock
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.openZip
import okio.use

/**
 * Gives [block] the bytes of each entry of a zip archive whose path passes [wanted], one at a time, on every
 * platform (iPhone included). The archive is put in a temporary file of [tmpDir] while it is read.
 * False when the archive is broken.
 */
fun forEachZipEntry(tmpDir: String, bytes: ByteArray, wanted: (String) -> Boolean, block: (path: String, bytes: ByteArray) -> Unit): Boolean {
    val fs = FileSystem.SYSTEM
    val tmp = tmpDir.toPath() / "import-${Clock.System.now().toEpochMilliseconds()}-${bytes.size}.zip"
    return try {
        tmp.parent?.let { fs.createDirectories(it) }
        fs.write(tmp) { write(bytes) }
        val zip = fs.openZip(tmp)
        for (p in zip.listRecursively("/".toPath())) {
            val name = p.toString().removePrefix("/")
            if (zip.metadataOrNull(p)?.isRegularFile == true && wanted(name)) {
                block(name, zip.read(p) { readByteArray() })
            }
        }
        true
    } catch (_: Exception) {
        false
    } finally {
        try {
            fs.delete(tmp)
        } catch (_: Exception) {
        }
    }
}
