package com.sanobld.laststats.core

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

actual fun readZipTexts(bytes: ByteArray, wanted: (String) -> Boolean): Map<String, String>? = try {
    val out = LinkedHashMap<String, String>()
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory && wanted(entry.name)) out[entry.name] = zip.readBytes().decodeToString()
            zip.closeEntry()
        }
    }
    out
} catch (_: Exception) {
    null
}
