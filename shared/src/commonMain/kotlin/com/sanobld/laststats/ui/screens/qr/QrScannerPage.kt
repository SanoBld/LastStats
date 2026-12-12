package com.sanobld.laststats.ui.screens.qr

import androidx.compose.foundation.background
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

    // The camera sees the same code many times a second: one hit opens the profile, then waits a little.
    fun onCode(raw: String) {
        if (handled) return
        val user = QrLinkService.usernameFromScan(raw)
        if (user != null) {
            handled = true
            haptic(M3Haptic.Medium)
            onProfile(user)
            scope.launch {
                delay(800)
                handled = false
            }
            return
        }
        if (error != null) return
        error = tx("ui_qr_not_recognized_not_")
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
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(240.dp)
                    .border(2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(28.dp)),
            )
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                Text(
                    if (status == QrCameraStatus.PermissionDenied) tx("qr_camera_denied") else tx("qr_camera_failed"),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontSize = 14.sp,
                )
                M3LabelButton(
                    label = L.commonRetry,
                    onClick = {
                        status = QrCameraStatus.Ready
                        attempt += 1
                    },
                    kind = M3ButtonKind.Tonal,
                )
            }
        }

        Box(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 12.dp, top = 8.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .m3Clickable(onClick = { nav.pop() }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 48.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(tx("ui_scan_a_profile_s_qr_co"), color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
            val message = error
            if (message != null) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Red.copy(alpha = 0.85f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(message, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun TypedScanner(nav: NavController, onProfile: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    // A link in any of the three formats, or just the user name.
    fun submit() {
        val raw = text.trim()
        if (raw.isEmpty()) return
        val user = QrLinkService.usernameFromScan(raw)
            ?: raw.takeIf { it.none { c -> c == '/' || c == ':' || c.isWhitespace() } }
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
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(56.dp))
            Text(
                tx("qr_no_camera"),
                style = MaterialTheme.typography.bodyMedium,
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
                label = { Text(tx("qr_paste_hint")) },
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { submit() }),
            )
            M3LabelButton(label = tx("qr_open"), onClick = { submit() }, enabled = text.isNotBlank())
        }
    }
}
