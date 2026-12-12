package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.data.local.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * Silent backup into a folder the person picked once. It runs when the app starts and, where the
 * platform allows, from the background task. Nothing happens unless a backup is due.
 */
object AutoBackupService {
    /** How many old automatic backups stay in the folder. */
    const val KEEP_COUNT = 5

    private const val PREFIX = "laststats_autobackup_"

    private val settings get() = AppContainer.instance.settings

    /** When the next backup is due, as epoch milliseconds. [lastMs] 0 means "never". Pure, so it can be tested. */
    fun nextDue(lastMs: Long, freq: String, tz: TimeZone = TimeZone.currentSystemDefault()): Long {
        val last = Instant.fromEpochMilliseconds(lastMs)
        val next = when (freq) {
            "daily" -> last.plus(1, DateTimeUnit.DAY, tz)
            "monthly" -> last.plus(1, DateTimeUnit.MONTH, tz)
            "yearly" -> last.plus(1, DateTimeUnit.YEAR, tz)
            else -> last.plus(7, DateTimeUnit.DAY, tz)
        }
        return next.toEpochMilliseconds()
    }

    /** Next backup date for the settings screen, or null when automatic backups are off. */
    fun nextDueDate(): Long? {
        if (!settings.get(Prefs.autoBackupEnabled)) return null
        val last = settings.get(Prefs.autoBackupLast).let { if (it > 0) it else Clock.System.now().toEpochMilliseconds() }
        return nextDue(last, settings.get(Prefs.autoBackupFreq))
    }

    /** Folder in use: the chosen one, or the app's own backup folder. */
    fun effectiveDir(): String {
        val chosen = settings.get(Prefs.autoBackupDir)
        if (chosen.isNotEmpty() && SystemHost.files.folderExists(chosen)) return chosen
        return defaultDir()
    }

    private fun defaultDir(): String = "${appDataDirectory()}/backups"

    private fun writeToDefault(name: String, bytes: ByteArray): Boolean = try {
        val dir = defaultDir().toPath()
        FileSystem.SYSTEM.createDirectories(dir)
        FileSystem.SYSTEM.write(dir / name) { write(bytes) }
        true
    } catch (_: Exception) {
        false
    }

    private fun listDefault(): List<String> = try {
        val dir = defaultDir().toPath()
        if (FileSystem.SYSTEM.exists(dir)) FileSystem.SYSTEM.list(dir).map { it.name } else emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun deleteDefault(name: String) {
        try {
            FileSystem.SYSTEM.delete(defaultDir().toPath() / name)
        } catch (_: Exception) {
        }
    }

    /** Runs a backup when one is due. Never throws. Returns true when a file was written. */
    suspend fun checkAndRunIfDue(): Boolean {
        try {
            if (!settings.get(Prefs.autoBackupEnabled)) return false
            val now = Clock.System.now().toEpochMilliseconds()
            val last = settings.get(Prefs.autoBackupLast)
            if (last > 0 && now < nextDue(last, settings.get(Prefs.autoBackupFreq))) return false // not due yet

            // No point saving an app that has no account.
            // ListenBrainz accounts have a token and no Last.fm key: they count too.
            val lfm = settings.get(Prefs.username).isNotEmpty() && settings.get(Prefs.apiKey).isNotEmpty()
            val lb = settings.get(Prefs.lbToken).isNotEmpty()
            if (!lfm && !lb) return false

            val payload = BackupService.buildBackupJson(
                BackupOptions(includeScrobbles = settings.get(Prefs.autoBackupIncludeScrobbles)),
            )
            val bytes = payload.encodeToByteArray()
            val name = "$PREFIX$now.json"

            val chosen = settings.get(Prefs.autoBackupDir)
            val files = SystemHost.files
            // The chosen folder can be gone (USB drive unplugged, card removed): use the app folder then.
            val toChosen = chosen.isNotEmpty() && files.folderExists(chosen)
            val ok = if (toChosen) files.writeInFolder(chosen, name, bytes) || writeToDefault(name, bytes) else writeToDefault(name, bytes)
            if (!ok) return false

            settings.put(Prefs.autoBackupLast, now)
            prune(if (toChosen) chosen else null)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
    }

    /** Keeps only the newest [KEEP_COUNT] automatic backups, so the disk does not fill up over the months. */
    private fun prune(folder: String?) {
        try {
            val files = SystemHost.files
            val names = (if (folder != null) files.listFolder(folder) else listDefault())
                .filter { it.contains(PREFIX) }
                .sortedDescending() // the biggest time stamp first
            for (n in names.drop(KEEP_COUNT)) {
                if (folder != null) files.deleteInFolder(folder, n) else deleteDefault(n)
            }
        } catch (_: Exception) {
        }
    }
}
