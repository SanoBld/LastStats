package com.sanobld.laststats.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
actual fun rememberSystemAnimationsDisabled(): State<Boolean> = remember { mutableStateOf(false) }

/**
 * Desktop "Material You": the accent colour of the operating system (Windows accent colour,
 * macOS accent colour, GNOME accent colour) is the seed of the app colours. It follows the
 * system while the app is open. Returns null where the system has no accent colour.
 */
@Composable
actual fun systemColorScheme(dark: Boolean): ColorScheme? {
    val seed by produceState<Color?>(initialValue = DesktopAccent.cached) {
        while (true) {
            // Each read starts a system process: only while the window is shown, and not too often
            com.sanobld.laststats.core.AppVisibility.awaitVisible()
            val c = withContext(Dispatchers.IO) { DesktopAccent.read() }
            if (c != value) value = c
            delay(10_000)
        }
    }
    val s = seed ?: return null
    return remember(s, dark) { buildAppScheme(s, dark, "classic") }
}

@Composable
actual fun SystemBarsStyle(dark: Boolean) {}

private object DesktopAccent {
    @Volatile var cached: Color? = null
        private set

    private val os = System.getProperty("os.name").orEmpty().lowercase()

    private fun run(vararg cmd: String): String? = try {
        val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(3, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            null
        } else if (p.exitValue() == 0) {
            out.trim()
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    private fun rgb(v: Int) = Color(0xFF000000.toInt() or (v and 0xFFFFFF))

    fun read(): Color? {
        val c = try {
            when {
                os.contains("win") -> windows()
                os.contains("mac") -> mac()
                else -> linux()
            }
        } catch (_: Exception) {
            null
        }
        cached = c
        return c
    }

    private fun regDword(key: String, name: String): Long? {
        val out = run("reg", "query", key, "/v", name) ?: return null
        val hex = Regex("0x([0-9a-fA-F]+)").find(out.substringAfter(name))?.groupValues?.get(1) ?: return null
        return hex.toLongOrNull(16)
    }

    /** AccentColor is stored as 0xAABBGGRR, ColorizationColor as 0xAARRGGBB. */
    private fun windows(): Color? {
        regDword("HKCU\\Software\\Microsoft\\Windows\\DWM", "AccentColor")?.let { v ->
            val r = (v and 0xFF).toInt()
            val g = ((v shr 8) and 0xFF).toInt()
            val b = ((v shr 16) and 0xFF).toInt()
            return rgb((r shl 16) or (g shl 8) or b)
        }
        regDword("HKCU\\Software\\Microsoft\\Windows\\DWM", "ColorizationColor")?.let { v ->
            return rgb((v and 0xFFFFFF).toInt())
        }
        return null
    }

    private fun mac(): Color {
        // No value means the default blue accent
        return when (run("defaults", "read", "-g", "AppleAccentColor")?.toIntOrNull()) {
            -1 -> rgb(0x8E8E93)
            0 -> rgb(0xFF5257)
            1 -> rgb(0xF7821B)
            2 -> rgb(0xFFC600)
            3 -> rgb(0x62BA46)
            5 -> rgb(0xA550A7)
            6 -> rgb(0xF74F9E)
            else -> rgb(0x007AFF)
        }
    }

    private fun linux(): Color? {
        val name = run("gsettings", "get", "org.gnome.desktop.interface", "accent-color")
            ?.trim('\'', '"', ' ') ?: return null
        return when (name) {
            "blue" -> rgb(0x3584E4)
            "teal" -> rgb(0x2190A4)
            "green" -> rgb(0x3A944A)
            "yellow" -> rgb(0xC88800)
            "orange" -> rgb(0xED5B00)
            "red" -> rgb(0xE62D42)
            "pink" -> rgb(0xD56199)
            "purple" -> rgb(0x9141AC)
            "slate" -> rgb(0x6F8396)
            else -> null
        }
    }
}
