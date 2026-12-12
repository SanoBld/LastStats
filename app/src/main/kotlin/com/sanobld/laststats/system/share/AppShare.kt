package com.sanobld.laststats.system.share

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.system.ActivityBridge
import com.sanobld.laststats.system.FileHost
import com.sanobld.laststats.system.PickedFile
import kotlinx.coroutines.withContext
import java.io.File

/** File dialogs, folder access and the share sheet on Android. */
class AndroidFiles(private val context: Context) : FileHost {
    private val output = FileOutput(context)

    override val canPickFolder: Boolean = true

    override suspend fun saveFile(suggestedName: String, bytes: ByteArray, mime: String): Boolean {
        val uri = ActivityBridge.createDocument(suggestedName, mime) ?: return false
        return withContext(IoDispatcher) {
            try {
                val out = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext false
                out.use { it.write(bytes) }
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    override suspend fun pickFile(mimes: List<String>): PickedFile? {
        val uri = ActivityBridge.openDocument(mimes) ?: return null
        return withContext(IoDispatcher) {
            try {
                var name = "file"
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0 && c.moveToFirst()) name = c.getString(i) ?: name
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext null
                PickedFile(name, bytes)
            } catch (_: Throwable) {
                null
            }
        }
    }

    override suspend fun pickFolder(): String? {
        val uri = ActivityBridge.openTree() ?: return null
        try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: Throwable) {
        }
        return uri.toString()
    }

    override fun writeInFolder(folder: String, name: String, bytes: ByteArray): Boolean = output.write(folder, name, bytes)

    override fun listFolder(folder: String): List<String> = output.list(folder)

    override fun deleteInFolder(folder: String, name: String) = output.delete(folder, name)

    override fun folderExists(folder: String): Boolean = output.exists(folder)

    override suspend fun shareFile(path: String, mime: String, text: String?): Boolean = try {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.updatefileprovider", File(path))
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Many apps read the clip rather than the extras: the text goes in it too, beside the file,
        // or they send the picture without the clickable link.
        send.clipData = ClipData(
            ClipDescription("", arrayOf(mime, ClipDescription.MIMETYPE_TEXT_PLAIN)),
            ClipData.Item(text, null, uri),
        )
        if (!text.isNullOrEmpty()) send.putExtra(Intent.EXTRA_TEXT, text)
        val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val host = ActivityBridge.activity
        if (host != null) {
            host.startActivity(chooser)
        } else {
            context.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        true
    } catch (_: Throwable) {
        false
    }
}
