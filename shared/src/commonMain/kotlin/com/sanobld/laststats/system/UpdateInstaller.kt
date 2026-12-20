package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.platformKey
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.DownloadKind
import com.sanobld.laststats.data.remote.UpdateService
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.onDownload
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import okio.FileSystem
import okio.Path.Companion.toPath

/** What happened when the person asked to install an update. */
enum class InstallOutcome {
    /** The installer was started. */
    Ok,

    /** The system settings were opened: the person must allow installs, then tap again. */
    Permission,

    /** Nothing was done here: open the link in the browser instead. */
    Fallback,
}

/** Downloads a release file and starts its installer, or saves it to the Downloads folder. */
object UpdateInstaller {
    private val host: InstallerHost get() = SystemHost.installer
    private val fs = FileSystem.SYSTEM

    private val client: HttpClient by lazy {
        HttpClient {
            expectSuccess = false
            followRedirects = true
            install(HttpTimeout) {
                connectTimeoutMillis = 20_000
                requestTimeoutMillis = 30 * 60_000L
                socketTimeoutMillis = 60_000
            }
        }
    }

    private fun updateDir() = (host.tempDir().ifEmpty { "${appDataDirectory()}/tmp" } + "/update").toPath()

    /** A downloaded package stays this long: an install that failed can be tried again at once. */
    private const val KEEP_MS = 30 * 60_000L

    private fun nowMs() = Clock.System.now().toEpochMilliseconds()

    /** The package of [url] downloaded less than 30 minutes ago, or null (an older one is deleted). */
    private fun kept(url: String, name: String): okio.Path? {
        val settings = AppContainer.instance.settings
        val file = updateDir() / name
        val fresh = settings.get(Prefs.updateKeptUrl) == url && nowMs() - settings.get(Prefs.updateKeptAt) < KEEP_MS
        return try {
            if (fresh && fs.exists(file) && (fs.metadata(file).size ?: 0L) > 0L) file else null.also { dropKept() }
        } catch (_: Exception) {
            null
        }
    }

    /** Remembers the package just downloaded, and deletes it after 30 minutes if it is still there. */
    private fun keep(url: String) {
        val settings = AppContainer.instance.settings
        val at = nowMs()
        settings.put(Prefs.updateKeptUrl, url)
        settings.put(Prefs.updateKeptAt, at)
        AppContainer.instance.appScope.launch {
            kotlinx.coroutines.delay(KEEP_MS + 1_000)
            // A newer download replaced it in the meantime: that one has its own timer
            if (settings.get(Prefs.updateKeptAt) == at) dropKept()
        }
    }

    /** Deletes the kept package. */
    private fun dropKept() {
        try {
            val dir = updateDir()
            if (fs.exists(dir)) fs.deleteRecursively(dir)
        } catch (_: Exception) {
        }
        val settings = AppContainer.instance.settings
        settings.remove(Prefs.updateKeptUrl)
        settings.remove(Prefs.updateKeptAt)
    }

    /**
     * Downloads [url] into the update folder. The job does not depend on any screen: closing the sheet
     * keeps it running, and a progress notification keeps the app alive when the person allowed them.
     */
    private suspend fun fetch(url: String, tempName: String, title: String, onProgress: (Double?) -> Unit): okio.Path? {
        val dir = updateDir()
        try {
            if (fs.exists(dir)) fs.deleteRecursively(dir)
            fs.createDirectories(dir)
        } catch (_: Exception) {
            return null
        }
        val file = dir / tempName
        var lastTick = 0L
        // The progress notification needs the permission (Android 13+): ask once if it is missing
        if (!NotificationCenter.hasPermission()) {
            try {
                NotificationCenter.requestPermission()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        try {
            NotificationCenter.showDownloadProgress(title, 0.0)
            var total = 0L
            var got = 0L
            // The body goes straight to the file in small pieces. Keeping the whole package in memory
            // (twice, with a copy) ran out of memory on phones just as the download reached 100 %.
            client.prepareGet(url) {
                onDownload { sent, length ->
                    total = length ?: 0L
                    val p = if (total > 0) sent.toDouble() / total else null
                    // Never shows 100 % before the file is fully written
                    onProgress(p?.coerceAtMost(0.99))
                    val now = Clock.System.now().toEpochMilliseconds()
                    if (now - lastTick > 500) {
                        lastTick = now
                        NotificationCenter.showDownloadProgress(title, p?.coerceAtMost(0.99))
                    }
                }
            }.execute { res ->
                if (res.status.value != 200) throw IllegalStateException("http ${res.status.value}")
                val channel = res.bodyAsChannel()
                val buffer = ByteArray(64 * 1024)
                fs.write(file) {
                    while (true) {
                        val n = channel.readAvailable(buffer, 0, buffer.size)
                        if (n < 0) break
                        if (n > 0) {
                            write(buffer, 0, n)
                            got += n
                        }
                    }
                }
            }
            if (total > 0 && got != total) throw IllegalStateException("incomplete")
            onProgress(1.0)
            return file
        } catch (e: CancellationException) {
            NotificationCenter.cancelDownload()
            throw e
        } catch (_: Throwable) {
            // Any failure (also out of memory or a full disk) ends in the "failed" sheet, never a crash
            try {
                fs.delete(file)
            } catch (_: Throwable) {
            }
            NotificationCenter.showDownloadDone(title, tx("ntf_dl_failed"))
            return null
        }
    }

    /** Downloads the update then starts its installer. */
    suspend fun install(url: String, kind: DownloadKind, onProgress: (Double?) -> Unit, version: String? = null): InstallOutcome {
        val android = PlatformCaps.name == "android" && kind == DownloadKind.Apk && host.canInstallApk
        val desktop = PlatformCaps.name == "desktop" && kind == DownloadKind.Installer && host.canRunInstaller
        val windows = desktop && platformKey().startsWith("windows")
        if (!android && !desktop) return InstallOutcome.Fallback

        if (android && !host.canInstall()) {
            host.openInstallSettings()
            return InstallOutcome.Permission
        }

        val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase()
        val name = when {
            android -> "update.apk"
            windows -> "LastStats-Setup.exe"
            ext == "dmg" || ext == "deb" || ext == "rpm" -> "LastStats-update.$ext"
            else -> return InstallOutcome.Fallback
        }
        // Downloaded less than 30 minutes ago (an install that failed or was closed): straight to the installer
        val file = kept(url, name)?.also { onProgress(1.0) }
            ?: fetch(url, name, "LastStats", onProgress)?.also { keep(url) }
            ?: return InstallOutcome.Fallback

        if (android) {
            if (version != null) AppContainer.instance.settings.put(Prefs.updatePendingVersion, version)
            NotificationCenter.showDownloadDone(
                tx("ntf_dl_ready"), tx("ntf_dl_install_hint"),
                payload = NotificationCenter.simplePayload("install", file.toString()), install = true,
            )
            return if (host.installApk(file.toString())) InstallOutcome.Ok else InstallOutcome.Fallback
        }
        NotificationCenter.cancelDownload()
        val started = host.runInstallerAndExit(
            file.toString(),
            if (windows) listOf("/SILENT", "/SUPPRESSMSGBOXES", "/CLOSEAPPLICATIONS", "/RESTARTAPPLICATIONS") else emptyList(),
        )
        return if (started) InstallOutcome.Ok else InstallOutcome.Fallback
    }

    /**
     * Downloads a release file into the Downloads folder (no browser, no install).
     * Returns where it was saved, or null when it failed (open the link instead).
     */
    suspend fun saveDownload(url: String, fileName: String, onProgress: (Double?) -> Unit): String? {
        if (PlatformCaps.name == "ios") return null
        val file = fetch(url, fileName, fileName, onProgress) ?: return null
        val saved = try {
            host.saveToDownloads(file.toString(), fileName)
        } catch (_: Exception) {
            null
        }
        if (saved.isNullOrEmpty()) {
            NotificationCenter.showDownloadDone(fileName, tx("ntf_dl_failed"))
            return null
        }
        try {
            fs.delete(file)
        } catch (_: Exception) {
        }
        NotificationCenter.showDownloadDone(
            fileName, tx("up_saved"), payload = NotificationCenter.simplePayload("downloads", saved),
        )
        return saved
    }

    /** Installs a package that is already downloaded (used by the notification button). */
    fun installApkAt(path: String) {
        if (path.isEmpty() || !host.canInstallApk || !fs.exists(path.toPath())) return
        if (!host.canInstall()) {
            host.openInstallSettings()
            return
        }
        host.installApk(path)
    }

    fun openDownloadsFolder(where: String?) {
        try {
            host.openDownloads(where?.ifEmpty { null })
        } catch (_: Exception) {
        }
    }

    /** Deletes downloaded update files once the update is installed (or never needed). */
    fun cleanupUpdateFiles() {
        try {
            val settings = AppContainer.instance.settings
            // Kept for an install to try again: gone after 30 minutes, whatever happened
            val keptAt = settings.get(Prefs.updateKeptAt)
            if (keptAt > 0L && nowMs() - keptAt >= KEEP_MS) dropKept()
            val pending = settings.get(Prefs.updatePendingVersion)
            if (UpdateService.currentVersion == "0.0.0") return
            if (pending.isNotEmpty() && UpdateService.isNewerThanInstalled(pending)) return // not installed yet
            val dir = updateDir()
            if (fs.exists(dir)) fs.deleteRecursively(dir)
            settings.remove(Prefs.updatePendingVersion)
        } catch (_: Exception) {
        }
    }
}
