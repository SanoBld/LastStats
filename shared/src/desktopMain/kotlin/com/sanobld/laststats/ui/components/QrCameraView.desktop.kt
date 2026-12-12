package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier

/** The desktop app has no camera access: the scanner page offers a link or username field instead. */
actual object QrCamera {
    actual val supported: Boolean = false
}

@Composable
actual fun QrCameraView(
    modifier: Modifier,
    onCode: (String) -> Unit,
    onStatus: (QrCameraStatus) -> Unit,
) {
    LaunchedEffect(Unit) { onStatus(QrCameraStatus.Failed) }
}
