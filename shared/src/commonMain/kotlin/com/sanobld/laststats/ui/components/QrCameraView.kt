package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** What the camera preview reports to the scanner page. */
enum class QrCameraStatus { Ready, PermissionDenied, Failed }

/** Whether this platform can read a QR code with a camera (Android and iPhone). */
expect object QrCamera {
    val supported: Boolean
}

/**
 * Live camera preview that reads QR codes. [onCode] gets the text of every code seen (many times a second
 * while one stays in view). It asks for the camera permission itself and reports problems with [onStatus].
 * Only shown when [QrCamera.supported] is true.
 */
@Composable
expect fun QrCameraView(
    modifier: Modifier,
    onCode: (String) -> Unit,
    onStatus: (QrCameraStatus) -> Unit,
)
