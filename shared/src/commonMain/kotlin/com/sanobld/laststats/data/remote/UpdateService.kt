package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.AppConstants
import com.sanobld.laststats.core.BuildKeys
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.platformKey
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.model.DownloadKind
import com.sanobld.laststats.data.model.UpdateChannel
import com.sanobld.laststats.data.model.UpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonObject

/** Looks for new versions in the GitHub releases of the project. */
object UpdateService {
    val currentVersion: String get() = BuildKeys.VERSION_NAME

    /** A build made by the CI for a branch, not a release. */
    val isUnknownVersion: Boolean
        get() = currentVersion == "0.0.0" || currentVersion.contains("-dev")

    /** "v5.0.0", or null for a dev build. */
    val displayVersion: String? get() = if (isUnknownVersion) null else "v$currentVersion"

    fun isInstalledRelease(releaseVersion: String): Boolean = !isUnknownVersion && releaseVersion == currentVersion

    fun isNewerThanInstalled(v: String): Boolean = isNewer(v, currentVersion)

    /** The newest release when it is newer than the installed version, else null. */
    suspend fun checkForUpdate(channel: UpdateChannel = UpdateChannel.Stable): UpdateInfo? {
        val latest = fetchReleaseHistory(channel, 10).firstOrNull() ?: return null
        return if (isNewer(latest.version, currentVersion)) latest else null
    }

    /**
     * Every release, betas included, from the newest to the very first: GitHub gives 100 per page at most, so
     * the pages are read until one comes back short (the history used to stop after 30, around v2.5.0).
     */
    suspend fun fetchAllReleases(): List<UpdateInfo> {
        val all = ArrayList<UpdateInfo>()
        for (page in 1..10) {
            val part = fetchReleaseHistory(UpdateChannel.Beta, 100, page)
            all += part
            if (part.size < 100) break
        }
        return all.distinctBy { it.version }
    }

    suspend fun fetchReleaseHistory(channel: UpdateChannel = UpdateChannel.Stable, perPage: Int = 30, page: Int = 1): List<UpdateInfo> {
        return try {
            val res = ApiHttp.get(
                "${AppConstants.RELEASES_API}?per_page=$perPage&page=$page",
                headers = mapOf("Accept" to "application/vnd.github+json"),
                timeoutMs = 10_000,
            )
            if (res.status != 200) return emptyList()
            val list = parseJson(res.text).asArray() ?: return emptyList()
            list.mapNotNull { it.asObject() }
                .filter { !it["draft"].bool() }
                .filter { channel == UpdateChannel.Beta || !it["prerelease"].bool() }
                .map { r ->
                    val tag = r["tag_name"].text()
                    val assets = r["assets"].asArray()?.mapNotNull { it.asObject() } ?: emptyList()
                    val (url, kind) = bestAsset(assets)
                    UpdateInfo(
                        version = tag.removePrefix("v"),
                        releaseUrl = r["html_url"].text(),
                        downloadUrl = url,
                        downloadKind = kind,
                        notes = r["body"].text(),
                        publishedAt = parseDate(r["published_at"].text()),
                        isBeta = r["prerelease"].bool(),
                    )
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Picks the file made for this platform. Names come from the build workflows. */
    private fun bestAsset(assets: List<JsonObject>): Pair<String?, DownloadKind> {
        fun find(name: String): String? =
            assets.firstOrNull { it["name"].text() == name }?.get("browser_download_url")?.text()?.ifEmpty { null }

        val universal = find("app-universal-release.apk")
        return when (platformKey()) {
            "android_arm64" -> (find("app-arm64-v8a-release.apk") ?: universal) to DownloadKind.Apk
            "android_arm" -> (find("app-armeabi-v7a-release.apk") ?: universal) to DownloadKind.Apk
            "android_x64" -> (find("app-x86_64-release.apk") ?: universal) to DownloadKind.Apk
            "windows_x64", "windows_arm64" -> {
                val exe = find("LastStats-Setup.exe")
                if (exe != null) exe to DownloadKind.Installer else find("laststats-windows.zip") to DownloadKind.Zip
            }
            // macOS and Linux: the disk image / the package the app was installed from, installed in the app;
            // the zip (opened in the browser) only when there is none
            "macos_arm64" -> find("LastStats-macos-arm64.dmg")?.let { it to DownloadKind.Installer }
                ?: ((find("laststats-macos-arm64.zip") ?: find("laststats-macos.zip")) to DownloadKind.Zip)
            "macos_x64" -> find("LastStats-macos-x64.dmg")?.let { it to DownloadKind.Installer }
                ?: ((find("laststats-macos-x64.zip") ?: find("laststats-macos.zip")) to DownloadKind.Zip)
            "linux_arm64" -> linuxPackageAsset(::find, "-arm64")
                ?: ((find("laststats-linux-arm64.zip") ?: find("laststats-linux.zip")) to DownloadKind.Zip)
            "linux_x64" -> linuxPackageAsset(::find, "") ?: (find("laststats-linux.zip") to DownloadKind.Zip)
            "ios_arm64" -> find("LastStats.ipa") to DownloadKind.Zip
            else -> universal to (if (universal != null) DownloadKind.Apk else DownloadKind.None)
        }
    }

    /** The .deb or .rpm matching how the app was installed (null for the zip version). */
    private fun linuxPackageAsset(find: (String) -> String?, suffix: String): Pair<String, DownloadKind>? {
        val pkg = runCatching { com.sanobld.laststats.system.SystemHost.installer.linuxPackage }.getOrNull() ?: return null
        return find("laststats-linux$suffix.$pkg")?.let { it to DownloadKind.Installer }
    }

    /** Compares the first three numbers only: a pre-release suffix is ignored. */
    private fun isNewer(latest: String, current: String): Boolean {
        val l = parts(latest)
        val c = parts(current)
        for (i in 0 until 3) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }

    private fun parts(v: String): List<Int> = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    private fun parseDate(s: String): Long? =
        if (s.isEmpty()) null else try {
            Instant.parse(s).toEpochMilliseconds()
        } catch (_: Exception) {
            null
        }
}
