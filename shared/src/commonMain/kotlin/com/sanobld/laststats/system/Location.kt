package com.sanobld.laststats.system

import androidx.compose.runtime.Composable

/** Answer of a location request. */
sealed interface LocationAnswer {
    data class Found(val lat: Double, val lon: Double) : LocationAnswer
    data object Denied : LocationAnswer
    data object Unavailable : LocationAnswer
}

/**
 * Asks where the device is, once, with the system permission dialog the first time. Null where the
 * device cannot tell (computer). Only an approximate position is asked for.
 */
@Composable
expect fun rememberLocationRequest(onAnswer: (LocationAnswer) -> Unit): (() -> Unit)?
