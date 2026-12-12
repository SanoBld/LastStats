package com.sanobld.laststats.desktop

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.sanobld.laststats.App
import com.sanobld.laststats.AppBootstrap
import com.sanobld.laststats.system.DesktopSystem

fun main() {
    // Before any window or notification: Windows then names the app "LastStats" in toasts and the taskbar
    WindowsChrome.setAppId()
    DesktopSystem.install()
    AppBootstrap.start()
    application {
        val icon = BitmapPainter(useResource("icon.png", ::loadImageBitmap))
        val windowState = rememberWindowState(size = DpSize(1180.dp, 800.dp))
        Window(
            onCloseRequest = ::exitApplication,
            title = "LastStats",
            icon = icon,
            state = windowState,
            undecorated = isFramelessOs,
        ) {
            window.minimumSize = java.awt.Dimension(420, 640)
            // A minimized window counts as hidden: polling and background refreshes pause.
            androidx.compose.runtime.LaunchedEffect(windowState.isMinimized) {
                com.sanobld.laststats.core.AppVisibility.set(!windowState.isMinimized)
            }
            App(
                frame = { content ->
                    if (isFramelessOs) {
                        DesktopFrame(windowState, ::exitApplication, content)
                    } else {
                        if (isWindows) {
                            // Native frame (snap, resize, shadow), its title bar painted with the theme
                            val s = androidx.compose.material3.MaterialTheme.colorScheme
                            val dark = s.surface.luminance() < 0.5f
                            androidx.compose.runtime.LaunchedEffect(s.surface, s.onSurface, s.outlineVariant, dark) {
                                var tries = 0
                                while (!window.isDisplayable && tries++ < 40) kotlinx.coroutines.delay(50)
                                WindowsChrome.apply(window, dark, s.surface, s.onSurface, s.outlineVariant.copy(alpha = 0.6f).compositeOver(s.surface))
                            }
                        }
                        content()
                    }
                },
            )
        }
    }
}
