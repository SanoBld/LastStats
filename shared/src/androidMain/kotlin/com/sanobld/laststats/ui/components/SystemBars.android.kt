package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sanobld.laststats.AndroidPlatform

@Composable
actual fun HideSystemBars() {
    DisposableEffect(Unit) {
        val window = AndroidPlatform.activity?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        // A swipe from an edge still shows them for a moment
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
