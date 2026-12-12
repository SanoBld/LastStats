package com.sanobld.laststats.core

import com.sanobld.laststats.domain.EcoModeController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Whether the person can see the app (Android: between onStart and onStop, desktop: window not minimized).
 * Polling loops wait on it, so nothing touches the network or the CPU while the app is hidden.
 */
object AppVisibility {
    private val _visible = MutableStateFlow(true)
    val visible: StateFlow<Boolean> = _visible

    fun set(value: Boolean) {
        if (_visible.value == value) return
        _visible.value = value
        EcoModeController.setForeground(value)
    }

    /** Suspends while the app is hidden. */
    suspend fun awaitVisible() {
        if (!_visible.value) _visible.first { it }
    }
}
