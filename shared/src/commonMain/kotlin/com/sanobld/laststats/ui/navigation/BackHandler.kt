package com.sanobld.laststats.ui.navigation

import androidx.compose.runtime.Composable

/** System back (Android). Other platforms have no back button, so they ignore it. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/**
 * System back with Android's predictive back gesture: while the finger drags from the edge, [onProgress] gets
 * the progress (0 to 1) and whether the swipe started on the left edge, so the page can follow it. [onBack]
 * runs when the gesture is released (or the back button pressed), [onCancel] when it is abandoned.
 * Other platforms have no back gesture and ignore it.
 */
@Composable
expect fun PlatformPredictiveBackHandler(
    enabled: Boolean,
    onProgress: (progress: Float, fromLeft: Boolean) -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
)
