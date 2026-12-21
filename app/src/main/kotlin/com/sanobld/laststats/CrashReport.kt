package com.sanobld.laststats

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.sanobld.laststats.core.tx
import java.io.File
import java.io.RandomAccessFile

/**
 * When the app closed on an error last time, the next launch shows that error in a plain Android dialog
 * (no Compose, so it works even if the screen code is what crashes), with a Copy button, before the app opens.
 * Without it a crash at start-up leaves no way to read the crash log, which lives in the settings.
 */
internal object CrashReport {
    private const val PREFS = "crash_report"
    private const val SEEN = "seen_bytes"

    /** The last "uncaught" entry of the log written since the previous check, or null. */
    private fun newCrash(context: Context): String? = try {
        val file = File(context.filesDir, "logs/crash_log.txt")
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val length = if (file.exists()) file.length() else 0L
        var seen = prefs.getLong(SEEN, 0L)
        if (seen > length) seen = 0L // the log was cut or cleared
        prefs.edit().putLong(SEEN, length).apply()
        if (length <= seen) {
            null
        } else {
            val bytes = ByteArray((length - seen).coerceAtMost(256 * 1024).toInt())
            RandomAccessFile(file, "r").use { it.seek(length - bytes.size); it.readFully(bytes) }
            val text = bytes.decodeToString()
            val start = text.lastIndexOf("[uncaught]")
            if (start < 0) null else text.substring(text.lastIndexOf("── ", start).coerceAtLeast(0)).trim()
        }
    } catch (_: Throwable) {
        null
    }

    /** Shows the last crash if there is a new one, then calls [then]; otherwise calls [then] right away. */
    fun showIfAny(activity: Activity, then: () -> Unit) {
        val crash = newCrash(activity) ?: return then()
        try {
            val pad = (16 * activity.resources.displayMetrics.density).toInt()
            val text = TextView(activity).apply {
                setText(tx("crash_body") + "\n\n" + crash)
                setTextIsSelectable(true)
                textSize = 12f
                setPadding(pad, pad, pad, pad)
            }
            AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(tx("crash_title"))
                .setView(ScrollView(activity).apply { addView(text) })
                .setCancelable(false)
                .setNeutralButton(tx("crash_copy"), null)
                .setPositiveButton(tx("crash_continue")) { _, _ -> then() }
                .create()
                .apply {
                    setOnShowListener {
                        // Copy without closing the dialog
                        getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("LastStats crash", crash))
                            Toast.makeText(activity, tx("crash_copy") + " ✓", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .show()
        } catch (_: Throwable) {
            then()
        }
    }
}
