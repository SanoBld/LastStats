package com.sanobld.laststats.system.share

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * Reads and writes inside a backup folder. A folder is either a plain path or a content address
 * given by the folder picker (storage access framework).
 */
class FileOutput(private val context: Context) {
    private fun isContent(folder: String) = folder.startsWith("content://")

    private fun tree(folder: String): DocumentFile? = try {
        DocumentFile.fromTreeUri(context, Uri.parse(folder))
    } catch (_: Throwable) {
        null
    }

    private fun mimeOf(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    fun write(folder: String, name: String, bytes: ByteArray): Boolean = try {
        if (isContent(folder)) {
            val dir = tree(folder)
            if (dir == null || !dir.canWrite()) {
                false
            } else {
                dir.findFile(name)?.delete()
                val file = dir.createFile(mimeOf(name), name)
                val out = file?.let { context.contentResolver.openOutputStream(it.uri, "wt") }
                if (out == null) {
                    false
                } else {
                    out.use { it.write(bytes) }
                    true
                }
            }
        } else {
            val dir = File(folder)
            dir.mkdirs()
            File(dir, name).writeBytes(bytes)
            true
        }
    } catch (_: Throwable) {
        false
    }

    fun list(folder: String): List<String> = try {
        if (isContent(folder)) {
            tree(folder)?.listFiles()?.mapNotNull { it.name }.orEmpty()
        } else {
            File(folder).list()?.toList().orEmpty()
        }
    } catch (_: Throwable) {
        emptyList()
    }

    fun delete(folder: String, name: String) {
        try {
            if (isContent(folder)) {
                tree(folder)?.findFile(name)?.delete()
            } else {
                File(folder, name).delete()
            }
        } catch (_: Throwable) {
        }
    }

    fun exists(folder: String): Boolean = try {
        if (isContent(folder)) {
            val dir = tree(folder)
            dir != null && dir.exists() && dir.canWrite()
        } else {
            File(folder).isDirectory
        }
    } catch (_: Throwable) {
        false
    }
}
