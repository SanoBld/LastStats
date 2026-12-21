package com.sanobld.laststats.ui.theme

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/** Where the text field being typed in is, so a touch anywhere else can close it. */
internal object FocusedField {
    var bounds: Rect? = null
}

/** Put on a text field: while it is focused, a touch outside it closes the keyboard and leaves the field. */
fun Modifier.leaveOnOutsideTouch(): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged {
            focused = it.isFocused
            if (!it.isFocused) FocusedField.bounds = null
        }
        .onGloballyPositioned { if (focused) FocusedField.bounds = it.boundsInRoot() }
}

/**
 * Put once on the root of the app: a touch outside the focused field (on a button, a card, empty space)
 * clears the focus and hides the keyboard, so it doesn't come back on its own later.
 * It only watches: the touch still reaches what was touched.
 */
fun Modifier.dismissFocusOnOutsideTouch(): Modifier = composed {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val b = FocusedField.bounds ?: return@awaitEachGesture
            if (!b.contains(down.position)) {
                keyboard?.hide()
                focus.clearFocus(force = true)
                FocusedField.bounds = null
            }
        }
    }
}
