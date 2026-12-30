package com.sanobld.laststats.ui.navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

/** Tab a composable belongs to, or -1 on a page opened above the tabs. */
internal val LocalTabIndex = compositionLocalOf { -1 }

/** Sent when the tab already on screen is tapped again. */
internal object TabReselect {
    val events = MutableSharedFlow<Int>(extraBufferCapacity = 1)
}

/** Tapping the current tab again brings [state] back to the top, as in most apps. */
@Composable
internal fun ScrollTopOnReselect(state: ScrollableState) {
    val tab = LocalTabIndex.current
    LaunchedEffect(state, tab) {
        TabReselect.events.filter { it == tab }.collectLatest {
            try {
                when (state) {
                    is LazyListState -> {
                        // Very far down: jump close first, so the way up stays short
                        if (state.firstVisibleItemIndex > 12) state.scrollToItem(12)
                        state.animateScrollToItem(0)
                    }
                    is ScrollState -> state.animateScrollTo(0)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // A finger on the list takes over: keep listening for the next tap
                kotlin.coroutines.coroutineContext.ensureActive()
            }
        }
    }
}
