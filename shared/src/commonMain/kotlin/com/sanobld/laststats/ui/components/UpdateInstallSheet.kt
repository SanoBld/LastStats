package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.DownloadKind
import com.sanobld.laststats.data.model.UpdateInfo
import com.sanobld.laststats.data.remote.UpdateService
import com.sanobld.laststats.system.InstallOutcome
import com.sanobld.laststats.system.SystemHost
import com.sanobld.laststats.system.UpdateInstaller
import com.sanobld.laststats.ui.theme.M3Switcher
import kotlinx.coroutines.delay

/** One request to download (and maybe install) a release file. */
class UpdateRequest(val url: String, val kind: DownloadKind, val version: String?, val save: Boolean)

/**
 * Entry points for every update button. They show the sheet or open the link.
 * [UpdateInstallHost] (inside M3OverlayHost) draws the sheet.
 */
object UpdateSheets {
    internal var request by mutableStateOf<UpdateRequest?>(null)

    private fun inApp(kind: DownloadKind): Boolean {
        val host = SystemHost.installer
        return (PlatformCaps.name == "android" && kind == DownloadKind.Apk && host.canInstallApk) ||
            (PlatformCaps.name == "desktop" && kind == DownloadKind.Installer && host.canRunInstaller)
    }

    private fun canSave(): Boolean = PlatformCaps.name != "ios"

    private fun fileNameOf(url: String): String {
        val last = url.substringBefore('?').substringAfterLast('/')
        return last.ifEmpty { "LastStats-update" }
    }

    /** Downloads the release file into the Downloads folder (no browser, no install). */
    fun downloadToFolder(info: UpdateInfo) {
        val link = info.downloadUrl
        if (!info.hasDownload || link == null || !canSave()) {
            M3Overlay.openUrl(if (link != null && info.hasDownload) link else info.releaseUrl)
            return
        }
        request = UpdateRequest(link, info.downloadKind, info.version, save = true)
    }

    /** Newer release with a file: install in the app. Otherwise open the link. */
    fun installOrOpen(info: UpdateInfo) {
        val link = info.downloadUrl
        if (info.hasDownload && link != null && UpdateService.isNewerThanInstalled(info.version)) {
            show(link, info.downloadKind, info.version)
        } else {
            M3Overlay.openUrl(if (link != null && info.hasDownload) link else info.releaseUrl)
        }
    }

    /** For links from news and notifications: the kind is guessed from the file name. */
    fun openUpdateUrl(url: String) {
        val f = url.lowercase().substringBefore('?')
        val kind = when {
            f.endsWith(".apk") -> DownloadKind.Apk
            f.endsWith(".exe") || f.endsWith(".dmg") || f.endsWith(".deb") || f.endsWith(".rpm") -> DownloadKind.Installer
            else -> DownloadKind.None
        }
        if (kind == DownloadKind.None) M3Overlay.openUrl(url) else show(url, kind, null)
    }

    fun show(url: String, kind: DownloadKind, version: String? = null) {
        if (!inApp(kind)) {
            M3Overlay.openUrl(url)
            return
        }
        request = UpdateRequest(url, kind, version, save = false)
    }

    internal fun fileName(url: String) = fileNameOf(url)
}

/** Draws the update sheet when a request is waiting. */
@Composable
fun UpdateInstallHost() {
    val r = UpdateSheets.request ?: return
    UpdateInstallSheet(r, onDismiss = { UpdateSheets.request = null })
}

private enum class UpdatePhase { Downloading, Permission, Launching, Saved, Failed }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateInstallSheet(request: UpdateRequest, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val text = MaterialTheme.typography
    var phase by remember { mutableStateOf(UpdatePhase.Downloading) }
    var progress by remember { mutableStateOf<Double?>(0.0) }
    var where by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }

    val bad = phase == UpdatePhase.Permission || phase == UpdatePhase.Failed
    val done = phase == UpdatePhase.Saved
    val canClose = bad || done

    LaunchedEffect(attempt) {
        phase = UpdatePhase.Downloading
        progress = 0.0
        var result: InstallOutcome = InstallOutcome.Fallback
        var savedAt: String? = null
        try {
            if (request.save) {
                savedAt = UpdateInstaller.saveDownload(request.url, UpdateSheets.fileName(request.url)) { progress = it }
            } else {
                result = UpdateInstaller.install(request.url, request.kind, { progress = it }, request.version)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
        }
        if (request.save) {
            if (savedAt != null) {
                where = savedAt
                phase = UpdatePhase.Saved
            } else {
                phase = UpdatePhase.Failed
            }
        } else when (result) {
            InstallOutcome.Ok -> {
                phase = UpdatePhase.Launching
                delay(700)
                onDismiss()
            }
            InstallOutcome.Permission -> phase = UpdatePhase.Permission
            InstallOutcome.Fallback -> phase = UpdatePhase.Failed
        }
    }

    val title = when (phase) {
        UpdatePhase.Downloading -> tx("up_downloading")
        UpdatePhase.Permission -> tx("up_perm_title")
        UpdatePhase.Launching -> tx("up_installing")
        UpdatePhase.Saved -> tx("up_saved")
        UpdatePhase.Failed -> tx("up_failed")
    }
    val body = when (phase) {
        UpdatePhase.Downloading -> if (request.version != null) "v${request.version}" else tx("up_title")
        UpdatePhase.Permission -> tx("up_perm_body")
        UpdatePhase.Launching -> if (request.kind == DownloadKind.Installer) tx("up_restart") else tx("up_title")
        UpdatePhase.Saved -> where
        UpdatePhase.Failed -> tx("up_failed_body")
    }

    val canCloseNow = rememberUpdatedState(canClose)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { canCloseNow.value || it != androidx.compose.material3.SheetValue.Hidden },
    )
    ModalBottomSheet(
        onDismissRequest = { if (canClose) onDismiss() },
        sheetState = sheetState,
        containerColor = scheme.surface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp, 8.dp, 24.dp, 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            M3CookieBadge(color = if (bad) scheme.errorContainer else scheme.primaryContainer, size = 64.dp) {
                Icon(
                    imageVector = when {
                        bad -> Icons.Rounded.ErrorOutline
                        done -> Icons.Rounded.DownloadDone
                        request.save -> Icons.Rounded.Download
                        else -> Icons.Rounded.SystemUpdate
                    },
                    contentDescription = null,
                    tint = if (bad) scheme.onErrorContainer else scheme.onPrimaryContainer,
                    modifier = Modifier.padding(0.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            M3Switcher(title, label = "updateTitle") {
                Text(it, textAlign = TextAlign.Center, style = text.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(6.dp))
            Text(body, textAlign = TextAlign.Center, style = text.bodyMedium, color = scheme.onSurfaceVariant)

            if (phase == UpdatePhase.Downloading || phase == UpdatePhase.Launching) {
                Spacer(Modifier.height(20.dp))
                val value = if (phase == UpdatePhase.Launching) 1f else (progress ?: 0.0).toFloat().coerceIn(0f, 1f)
                // Material 3 Expressive wavy line, as in the rest of the app: it ripples while the package comes in
                if (phase == UpdatePhase.Downloading && progress == null) {
                    androidx.compose.material3.LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    val v by androidx.compose.animation.core.animateFloatAsState(value, label = "updateProgress")
                    androidx.compose.material3.LinearWavyProgressIndicator(progress = { v }, modifier = Modifier.fillMaxWidth())
                }
                val p = progress
                if (phase == UpdatePhase.Downloading && p != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${(p * 100).toInt().coerceIn(0, 100)} %",
                        style = text.labelLarge,
                        color = scheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (phase == UpdatePhase.Downloading) {
                    Spacer(Modifier.height(16.dp))
                    SheetButton(tx("up_background"), scheme.surfaceContainerHighest, scheme.onSurface) { onDismiss() }
                }
            }
            if (done) {
                Spacer(Modifier.height(20.dp))
                SheetButton(tx("up_open_downloads"), scheme.primaryContainer, scheme.onPrimaryContainer) {
                    UpdateInstaller.openDownloadsFolder(where)
                }
                Spacer(Modifier.height(8.dp))
                SheetButton(tx("up_close"), scheme.surfaceContainerHighest, scheme.onSurface) { onDismiss() }
            }
            if (bad) {
                Spacer(Modifier.height(20.dp))
                SheetButton(tx("up_retry"), scheme.primaryContainer, scheme.onPrimaryContainer) { attempt++ }
                Spacer(Modifier.height(8.dp))
                if (phase == UpdatePhase.Failed) {
                    SheetButton(tx("up_browser"), scheme.surfaceContainerHighest, scheme.onSurface) {
                        M3Overlay.openUrl(request.url)
                        onDismiss()
                    }
                    Spacer(Modifier.height(8.dp))
                }
                SheetButton(tx("up_close"), scheme.surfaceContainerHighest, scheme.onSurface) { onDismiss() }
            }
        }
    }
}

@Composable
private fun SheetButton(label: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    M3TonalButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = bg) {
        Text(label, color = fg, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
    }
}
