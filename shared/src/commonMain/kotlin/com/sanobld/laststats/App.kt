package com.sanobld.laststats

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.ui.components.M3OverlayHost
import com.sanobld.laststats.ui.navigation.AppNavigation
import com.sanobld.laststats.ui.theme.LastStatsTheme
import com.sanobld.laststats.ui.theme.dismissFocusOnOutsideTouch

/**
 * Root of the app on every platform (phone, tablet, desktop, iPhone).
 * The whole tree is rebuilt when the language changes.
 *
 * [frame] lets a platform put something around the app inside the theme
 * (the desktop title bar). By default it draws the content as it is.
 */
@Composable
fun App(frame: @Composable (content: @Composable () -> Unit) -> Unit = { it() }) {
    val language by LocaleManager.code.collectAsState()
    key(language) {
        LastStatsTheme {
            frame {
                // A touch outside the field being typed in leaves it (the keyboard doesn't come back by itself)
                Box(Modifier.fillMaxSize().dismissFocusOnOutsideTouch()) {
                    AppNavigation()
                    // Bubble menu, confetti, snackbar and update sheet float above every page
                    M3OverlayHost()
                    // A device of the person asks to pair, or sends settings
                    com.sanobld.laststats.ui.screens.settings.DeviceLinkHost()
                }
            }
        }
    }
}
