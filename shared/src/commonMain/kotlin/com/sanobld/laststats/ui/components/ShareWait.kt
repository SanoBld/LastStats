package com.sanobld.laststats.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Counts the pictures still loading inside a share card. The picture is taken once they are
 * all there (before, a fixed wait sometimes shared a card with grey placeholders).
 */
class ShareWait {
    var pending by mutableIntStateOf(0)
        private set

    /** Number of blocks of the card that still show a loader (data that never arrived). */
    var missing by mutableIntStateOf(0)
        private set

    fun missingBegin() {
        missing++
    }

    fun missingEnd() {
        if (missing > 0) missing--
    }

    fun begin() {
        pending++
    }

    fun end() {
        if (pending > 0) pending--
    }

    /** Waits for the card to settle: every picture loaded (at most [maxMs]), then one more frame. */
    suspend fun awaitReady(maxMs: Long = 7000) {
        delay(350)
        withTimeoutOrNull(maxMs) {
            // A picture often starts loading right after its address is found: wait until
            // nothing has been loading for a short moment
            while (true) {
                snapshotFlow { pending }.first { it == 0 }
                delay(300)
                if (pending == 0) break
            }
        }
        delay(150)
    }
}

/** The share card being drawn, or null outside a share. */
val LocalShareWait = staticCompositionLocalOf<ShareWait?> { null }

/**
 * Marks a block of a share card as "data missing" while it is composed (a loader is on screen).
 * The share is cancelled instead of sending a picture with a loader in it.
 */
@Composable
fun ShareMissing(missing: Boolean) {
    val wait = LocalShareWait.current ?: return
    androidx.compose.runtime.DisposableEffect(missing) {
        if (missing) wait.missingBegin()
        onDispose { if (missing) wait.missingEnd() }
    }
}

/** Content of a share card: no animations (the picture shows the final state) and pictures tracked. */
@Composable
fun ShareContent(wait: ShareWait, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalShareWait provides wait, LocalReducedMotion provides true, com.sanobld.laststats.ui.theme.LocalCapture provides true) { content() }
}
