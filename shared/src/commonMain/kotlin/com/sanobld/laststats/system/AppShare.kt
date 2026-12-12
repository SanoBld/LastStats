package com.sanobld.laststats.system

import com.sanobld.laststats.core.appDataDirectory
import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * "Share this file" on every platform. Phones use the share sheet. Computers copy the file to the
 * Downloads folder and show it there (the native share panel does not work for apps that are not packaged).
 */
object AppShare {
    private val fs = FileSystem.SYSTEM

    private fun shareDir() = (SystemHost.installer.tempDir().ifEmpty { "${appDataDirectory()}/tmp" } + "/share").toPath()

    private fun safeName(name: String): String = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifEmpty { "file" }

    /** Shares image or other bytes: written to a temporary file, then shared. */
    suspend fun shareBytes(name: String, bytes: ByteArray, text: String? = null, mime: String = "image/png"): Boolean {
        return try {
            val dir = shareDir()
            fs.createDirectories(dir)
            val file = dir / safeName(name)
            fs.write(file) { write(bytes) }
            shareFile(file.toString(), text, mime)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun shareFile(path: String, text: String? = null, mime: String = "application/octet-stream"): Boolean =
        try {
            SystemHost.files.shareFile(path, mime, text)
        } catch (_: Exception) {
            false
        }
}

/** Selectable launcher icon (Android). The other platforms report it as not supported. */
object AppIconService {
    val keys = listOf("default", "white", "nothing_white", "blue", "red", "google", "google_rose", "google_magenta", "google_violet", "google_blue", "google_cyan", "google_turquoise", "google_green", "google_lime", "google_yellow", "google_orange", "google_gray", "old_default", "old_white", "old_nothing_black", "old_nothing_white", "old_blue", "old_red")

    val supported: Boolean get() = SystemHost.appIcon.supported

    fun current(): String = if (supported) SystemHost.appIcon.current() else "default"

    fun set(key: String): Boolean = supported && SystemHost.appIcon.set(key)

    /** Adds a home screen shortcut with this icon. */
    fun pin(key: String): Boolean = supported && SystemHost.appIcon.pin(key)
}
