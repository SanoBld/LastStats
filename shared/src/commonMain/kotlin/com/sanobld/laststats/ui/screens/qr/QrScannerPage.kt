@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sanobld.laststats.ui.screens.qr

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import com.sanobld.laststats.system.devices.DeviceLink
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.QrLinkService
import com.sanobld.laststats.ui.components.M3AppBar
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.QrCamera
import com.sanobld.laststats.ui.components.QrCameraStatus
import com.sanobld.laststats.ui.components.QrCameraView
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opens the profile scanner. [onProfile] gets the user name of a recognised code
 * (the caller shows the profile sheet with the add / remove friend button).
 */
fun NavController.openQrScanner(onProfile: (String) -> Unit) {
    push("qr_scanner") { nav -> QrScannerPage(nav, onProfile) }
}

/**
 * Android and iPhone read the code with the camera. The desktop app has no camera access,
 * so it asks for a profile link or a user name instead.
 */
@Composable
fun QrScannerPage(nav: NavController, onProfile: (String) -> Unit) {
    if (QrCamera.supported) {
        CameraScanner(nav, onProfile)
    } else {
        TypedScanner(nav, onProfile)
    }
}

@Composable
private fun CameraScanner(nav: NavController, onProfile: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptics()
    var handled by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf(QrCameraStatus.Ready) }
    var attempt by remember { mutableStateOf(0) }
    var typing by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    // The camera sees the same code many times a second: one hit opens the profile, then waits a little.
    fun onCode(raw: String) {
        if (handled) return
        // The QR code of another device of the person: pair with it
        val link = DeviceLink.parseQr(raw)
        if (link != null) {
            handled = true
            haptic(M3Haptic.Success)
            com.sanobld.laststats.AppContainer.instance.appScope.launch {
                DeviceLink.hold("scan")
                val r = DeviceLink.pair(link.host, link.port, token = link.token)
                DeviceLink.release("scan")
                com.sanobld.laststats.ui.components.M3Overlay.toast(
                    if (r == DeviceLink.Result.Ok) tx("dev_paired_with", mapOf("name" to link.name)) else tx("dev_unreachable"),
                )
            }
            nav.pop()
            return
        }
        val user = QrLinkService.usernameFromScan(raw)
        if (user != null) {
            handled = true
            haptic(M3Haptic.Success)
            onProfile(user)
            scope.launch {
                delay(800)
                handled = false
            }
            return
        }
        if (error != null) return
        error = tx("ui_qr_not_recognized_not_")
        haptic(M3Haptic.Error)
        scope.launch {
            delay(2000)
            error = null
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        key(attempt) {
            QrCameraView(
                modifier = Modifier.fillMaxSize(),
                onCode = { onCode(it) },
                onStatus = { status = it },
            )
        }

        if (status == QrCameraStatus.Ready) {
            ScanFrame(Modifier.fillMaxSize())
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier.size(88.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(40.dp)) }
                Text(
                    if (status == QrCameraStatus.PermissionDenied) tx("qr_camera_denied") else tx("qr_camera_failed"),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
                M3LabelButton(
                    label = L.commonRetry,
                    onClick = {
                        status = QrCameraStatus.Ready
                        attempt += 1
                    },
                    kind = M3ButtonKind.Filled,
                )
            }
        }

        // Close on the left, like the back button of every page, and the same tonal group look
        M3AppBarActionsOnly(
            onBack = { nav.pop() },
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 12.dp, top = 8.dp),
        )

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 32.dp, start = 20.dp, end = 20.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val message = error
            androidx.compose.animation.AnimatedVisibility(message != null) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(scheme.errorContainer).padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(message.orEmpty(), color = scheme.onErrorContainer, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(scheme.surfaceContainerHigh).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    tx("ui_scan_a_profile"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                    color = scheme.primary,
                )
                Text(
                    tx("ui_scan_a_profile_s_qr_co"), style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
                M3LabelButton(
                    label = tx("qr_paste_hint"), onClick = { typing = true }, modifier = Modifier.fillMaxWidth(),
                    kind = M3ButtonKind.Tonal, icon = Icons.Rounded.Keyboard, height = 48.dp,
                )
            }
        }
    }

    if (typing) {
        var text by remember { mutableStateOf("") }
        var typedError by remember { mutableStateOf<String?>(null) }
        fun submit() {
            val user = userFromTyped(text)
            if (user == null) { typedError = tx("ui_qr_not_recognized_not_"); return }
            typing = false
            onProfile(user)
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { typing = false },
            icon = { Icon(Icons.Rounded.Keyboard, null) },
            title = { Text(tx("ui_scan_a_profile")) },
            text = {
                OutlinedTextField(
                    value = text, onValueChange = { text = it; typedError = null }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text(tx("qr_paste_hint")) }, isError = typedError != null,
                    supportingText = typedError?.let { m -> { Text(m) } },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { submit() }),
                )
            },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel, onDismiss = { typing = false },
                    confirmLabel = tx("qr_open"), onConfirm = { submit() }, confirmEnabled = text.isNotBlank(),
                )
            },
        )
    }
}

/** A link in any of the three formats, or just the user name. */
private fun userFromTyped(text: String): String? {
    val raw = text.trim()
    if (raw.isEmpty()) return null
    return QrLinkService.usernameFromScan(raw)
        ?: raw.takeIf { it.none { c -> c == '/' || c == ':' || c.isWhitespace() } }
}

/** Only the back (close) button of a top bar, for pages drawn over a picture or a camera. */
@Composable
private fun M3AppBarActionsOnly(onBack: () -> Unit, modifier: Modifier = Modifier) {
    com.sanobld.laststats.ui.components.M3BackButton(onBack, modifier)
}

/**
 * The viewfinder: the camera is dimmed around a rounded square, whose corners are drawn in the theme
 * colour and breathe gently, with a soft line sweeping down (still with reduced motion).
 */
@Composable
private fun ScanFrame(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val reduced = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "scan")
    val breathe by inf.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "breathe",
    )
    val sweep by inf.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(2200, easing = androidx.compose.animation.core.LinearEasing),
        ),
        label = "sweep",
    )
    val accent = scheme.primaryContainer
    androidx.compose.foundation.Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val side = minOf(size.width, size.height) * 0.68f
        val grow = if (reduced) 0f else breathe * 6.dp.toPx()
        val half = side / 2f + grow
        val c = center.copy(y = center.y - 40.dp.toPx())
        val tl = Offset(c.x - half, c.y - half)
        val box = Size(half * 2, half * 2)
        val r = CornerRadius(36.dp.toPx())
        // Dim everything but the square
        drawRect(Color.Black.copy(alpha = 0.5f))
        drawRoundRect(Color.Transparent, tl, box, r, blendMode = BlendMode.Clear)
        // Corners
        val len = side * 0.22f
        val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        val rr = r.x
        for ((sx, sy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
            val cx = c.x + sx * half
            val cy = c.y + sy * half
            val path = Path().apply {
                moveTo(cx, cy - sy * len)
                lineTo(cx, cy - sy * rr)
                quadraticTo(cx, cy, cx - sx * rr, cy)
                lineTo(cx - sx * len, cy)
            }
            drawPath(path, accent, style = stroke)
        }
        // Sweeping line
        if (!reduced) {
            val y = tl.y + 16.dp.toPx() + (box.height - 32.dp.toPx()) * sweep
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, accent, Color.Transparent), tl.x + 20.dp.toPx(), tl.x + box.width - 20.dp.toPx()),
                Offset(tl.x + 20.dp.toPx(), y), Offset(tl.x + box.width - 20.dp.toPx(), y),
                strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round, alpha = 0.8f,
            )
        }
    }
}

@Composable
private fun TypedScanner(nav: NavController, onProfile: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val user = userFromTyped(text)
        if (user == null) {
            error = tx("ui_qr_not_recognized_not_")
            return
        }
        error = null
        onProfile(user)
    }

    Column(Modifier.fillMaxSize().background(scheme.surface)) {
        M3AppBar(title = tx("ui_scan_a_profile"), onBack = { nav.pop() })
        Column(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(scheme.surfaceContainer).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier.size(96.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(44.dp)) }
                Text(
                    tx("qr_no_camera"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    label = { Text(tx("qr_paste_hint")) },
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { submit() }),
                )
                M3LabelButton(label = tx("qr_open"), onClick = { submit() }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
