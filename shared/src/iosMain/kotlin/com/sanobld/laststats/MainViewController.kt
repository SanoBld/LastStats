package com.sanobld.laststats

import androidx.compose.ui.window.ComposeUIViewController
import com.sanobld.laststats.system.IosSystem
import platform.UIKit.UIViewController

/** Entry point called by the Swift host app. */
fun MainViewController(): UIViewController {
    IosSystem.install()
    com.sanobld.laststats.core.IosAppVisibility.install()
    AppBootstrap.start()
    return ComposeUIViewController { App() }
}
