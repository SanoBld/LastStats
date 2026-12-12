package com.sanobld.laststats.desktop

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString

internal val isWindows: Boolean = System.getProperty("os.name").lowercase().contains("win")

/**
 * The native Windows window, dressed with the app theme. Windows keeps doing what it does best
 * (Snap layouts, Aero snap, resize edges and cursors, shadow, rounded corners, Alt+Space menu),
 * and the title bar takes the colours of Material You: background, text and border (Windows 11),
 * or at least the dark or light frame (Windows 10).
 */
internal object WindowsChrome {
    private interface Dwm : Library {
        fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, value: Pointer, size: Int): Int
    }

    private interface Shell : Library {
        fun SetCurrentProcessExplicitAppUserModelID(id: WString): Int
    }

    private val dwm: Dwm? by lazy { runCatching { Native.load("dwmapi", Dwm::class.java) }.getOrNull() }

    /** Same id as the Start menu shortcut made by the installer: notifications then show "LastStats" and its icon. */
    const val APP_ID = "SanoBld.LastStats"

    fun setAppId() {
        if (!isWindows) return
        try {
            Native.load("shell32", Shell::class.java).SetCurrentProcessExplicitAppUserModelID(WString(APP_ID))
        } catch (_: Throwable) {
        }
    }

    private fun set(hwnd: Pointer, attribute: Int, value: Int): Boolean {
        val api = dwm ?: return false
        return try {
            val mem = Memory(4)
            mem.setInt(0, value)
            api.DwmSetWindowAttribute(hwnd, attribute, mem, 4) == 0
        } catch (_: Throwable) {
            false
        }
    }

    /** Colour as Windows wants it: 0x00BBGGRR. */
    private fun colorRef(c: Color): Int {
        val argb = c.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (b shl 16) or (g shl 8) or r
    }

    /** Paints the title bar of [window]. Call again when the theme changes. */
    fun apply(window: java.awt.Window, dark: Boolean, caption: Color, text: Color, border: Color) {
        if (!isWindows || !window.isDisplayable) return
        val hwnd = try {
            Native.getWindowPointer(window)
        } catch (_: Throwable) {
            null
        } ?: return
        // 20 = DWMWA_USE_IMMERSIVE_DARK_MODE (19 on early Windows 10 builds)
        if (!set(hwnd, 20, if (dark) 1 else 0)) set(hwnd, 19, if (dark) 1 else 0)
        // 33 = DWMWA_WINDOW_CORNER_PREFERENCE, 2 = round (Windows 11)
        set(hwnd, 33, 2)
        // 35 = DWMWA_CAPTION_COLOR, 36 = DWMWA_TEXT_COLOR, 34 = DWMWA_BORDER_COLOR (Windows 11)
        set(hwnd, 35, colorRef(caption))
        set(hwnd, 36, colorRef(text))
        set(hwnd, 34, colorRef(border))
    }
}
