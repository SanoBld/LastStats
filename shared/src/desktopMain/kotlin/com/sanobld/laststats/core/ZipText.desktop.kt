package com.sanobld.laststats.core

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

actual fun forEachZipText(bytes: ByteArray, wanted: (String) -> Boolean, block: (path: String, text: String) -> Unit): Boolean = try {
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory && wanted(entry.name)) block(entry.name, zip.readBytes().decodeToString())
            zip.closeEntry()
        }
    }
    true
} catch (_: Exception) {
    false
}
