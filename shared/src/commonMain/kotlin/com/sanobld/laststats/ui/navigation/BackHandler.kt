package com.sanobld.laststats.ui.navigation

import androidx.compose.runtime.Composable

/** System back (Android). Other platforms have no back button, so they ignore it. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
