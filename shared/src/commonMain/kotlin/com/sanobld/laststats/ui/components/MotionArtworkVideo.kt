package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.MotionPlayer
import com.sanobld.laststats.core.createMotionPlayer
import com.sanobld.laststats.data.local.VideoDiskCache
import com.sanobld.laststats.data.remote.MotionArtworkService
import kotlinx.coroutines.delay
import kotlin.math.max

private const val CONFIRM_TIMEOUT_MS = 10_000L

/** Live players, so Settings > Storage can show the video memory in use. */
object MotionArtworkVideoStats {
    private val live = HashSet<MotionPlayer>()

    val liveCount: Int get() = live.size

    /** Rough decoded-frame memory: width x height x 4 bytes x about 4 buffered frames. */
    val liveBytes: Long
        get() {
            var total = 0L
            for (p in live.toList()) total += p.videoWidth.toLong() * p.videoHeight.toLong() * 16L
            return total
        }

    internal fun add(p: MotionPlayer) {
        live.add(p)
    }

    internal fun remove(p: MotionPlayer) {
        live.remove(p)
    }

    /** Pauses every running player (the covers stay as they are until the pages are built again). */
    fun releaseAll() {
        for (p in live.toList()) {
            try {
                p.pause()
            } catch (_: Exception) {
            }
        }
    }
}

/** Percent-decoding of a web address piece (UTF-8). */
private fun percentDecode(s: String): String {
    val out = ArrayList<Byte>()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '%' && i + 2 < s.length) {
            val v = s.substring(i + 1, i + 3).toIntOrNull(16)
            if (v != null) {
                out.add(v.toByte())
                i += 3
                continue
            }
        }
        if (c == '+') out.add(' '.code.toByte()) else out.addAll(c.toString().encodeToByteArray().toList())
        i++
    }
    return out.toByteArray().decodeToString()
}

/**
 * Silent looping video drawn on top of the static cover (Apple Music or YouTube motion artwork).
 * It stays invisible until the first frame is ready and goes away on any error,
 * so the static image is always the fallback. [onFailed] is called once when nothing can be played.
 *
 * YouTube links end with "#yt=<start>,<len>" (seconds), and maybe "&fb=<fallback link>" (the safe 360p stream).
 */
@Composable
fun MotionArtworkVideo(url: String, modifier: Modifier = Modifier, onFailed: (() -> Unit)? = null, onRatio: ((Float) -> Unit)? = null) {
    // A looping video is an animation: battery saver, light mode and reduced animations keep the still cover
    if (com.sanobld.laststats.ui.theme.LocalReducedMotion.current) return
    val failedCallback by rememberUpdatedState(onFailed)
    val player = remember(url) { createMotionPlayer() }
    var ready by remember(url) { mutableStateOf(false) }
    var ytStart by remember(url) { mutableStateOf(0) }
    var ytLen by remember(url) { mutableStateOf(12) }
    var isYt by remember(url) { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    val pageActive = com.sanobld.laststats.ui.theme.LocalPageActive.current
    val appVisible by com.sanobld.laststats.core.AppVisibility.visible.collectAsState()

    LaunchedEffect(url) {
        if (!player.supported) {
            failedCallback?.invoke()
            return@LaunchedEffect
        }
        val ytAt = url.indexOf("#yt=")
        val yt = ytAt >= 0
        isYt = yt
        val main = if (yt) url.substring(0, ytAt) else url
        var fallback: String? = null
        if (yt) {
            val tail = url.substring(ytAt + 4)
            val fbAt = tail.indexOf("&fb=")
            val head = if (fbAt < 0) tail else tail.substring(0, fbAt)
            if (fbAt >= 0) fallback = percentDecode(tail.substring(fbAt + 4))
            val parts = head.split(',')
            ytStart = parts.first().toIntOrNull() ?: 0
            if (parts.size > 1) ytLen = parts[1].toIntOrNull() ?: 12
        }
        val from = if (yt) ytStart * 1000L else 0L

        // Main link first. For YouTube, the safe 360p link when the main one is refused or never starts
        for (link in listOfNotNull(main, fallback)) {
            var opened = false
            try {
                opened = openLink(player, link, yt, from)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            if (opened) {
                MotionArtworkVideoStats.add(player)
                ready = true
                return@LaunchedEffect
            }
        }
        // Nothing plays: keep the static cover and tell the page, which hides its video toggle
        ready = false
        failedCallback?.invoke()
    }

    DisposableEffect(url) {
        onDispose {
            MotionArtworkVideoStats.remove(player)
            player.release()
        }
    }

    // No decoding when the window is in the background, the app hidden, or the page covered or in a
    // hidden tab: saves battery, CPU and video memory.
    LaunchedEffect(focused, ready, pageActive, appVisible) {
        if (ready) {
            if (focused && pageActive && appVisible) player.play() else player.pause()
        }
    }

    // A YouTube clip loops over one short moment, not the whole video
    // Only while the clip is on screen: a paused clip could otherwise be restarted in the background
    LaunchedEffect(ready, isYt, ytStart, ytLen, focused, pageActive, appVisible) {
        if (!ready || !isYt || !(focused && pageActive && appVisible)) return@LaunchedEffect
        while (true) {
            delay(250)
            if (player.hasError) {
                ready = false
                break
            }
            val pos = player.positionMs
            val dur = player.durationMs
            if (pos >= (ytStart + ytLen) * 1000L || (dur > 0L && pos >= dur && !player.isPlaying)) {
                player.seekTo(ytStart * 1000L)
                player.play()
            }
        }
    }

    // The picture of a non looping non YouTube clip also fails after it started: drop it then
    LaunchedEffect(ready) {
        if (!ready || isYt) return@LaunchedEffect
        while (true) {
            delay(1000)
            if (player.hasError) {
                ready = false
                break
            }
        }
    }

    val alpha by animateFloatAsState(if (ready) 1f else 0f, tween(400), label = "motionVideoAlpha")
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds().graphicsLayer { this.alpha = alpha }) {
        if (ready && alpha > 0f) {
            val density = LocalDensity.current
            val vw = player.videoWidth
            val vh = player.videoHeight
            if (vw > 0 && vh > 0) {
                LaunchedEffect(vw, vh) { onRatio?.invoke(vw.toFloat() / vh) }
                // Cover the box like a "centre crop": scale the video until both sides are filled
                val boxW = with(density) { maxWidth.toPx() }
                val boxH = with(density) { maxHeight.toPx() }
                val scale = max(boxW / vw, boxH / vh)
                val w = with(density) { (vw * scale).toDp() }
                val h = with(density) { (vh * scale).toDp() }
                Box(Modifier.align(Alignment.Center).requiredSize(w, h)) {
                    player.Surface(Modifier.fillMaxSize())
                }
            } else {
                Box(Modifier.fillMaxSize()) { player.Surface(Modifier.fillMaxSize()) }
            }
        }
    }
}

/** Tries one link. True = it plays. The stream is accepted only when it really starts. */
private suspend fun openLink(player: MotionPlayer, link: String, isYt: Boolean, fromMs: Long): Boolean {
    var ok = false
    var fromDisk = false
    // Prefer the saved copy (offline, no new download), else stream.
    // YouTube links expire and are never saved.
    if (!isYt) {
        val path = VideoDiskCache.localPath(link)
        if (path != null) {
            ok = player.prepare(path, emptyMap(), true)
            fromDisk = ok
        }
    }
    if (!ok) {
        // YouTube refuses links sent with another User-Agent than the client that made them
        val headers = if (isYt) mapOf("User-Agent" to MotionArtworkService.ytUserAgentFor(link)) else emptyMap()
        ok = player.prepare(link, headers, !isYt)
    }
    if (!ok) return false
    if (isYt && fromMs > 0L) player.seekTo(fromMs)
    player.play()
    // A YouTube link can open fine and then be refused while reading: wait until the picture moves
    if (isYt && !confirmPlaying(player, fromMs)) return false
    if (!isYt && !fromDisk) VideoDiskCache.storeInBackground(AppContainer.instance.appScope, link)
    return true
}

/** Waits at most 10 s until the video really goes past [fromMs]. */
private suspend fun confirmPlaying(player: MotionPlayer, fromMs: Long): Boolean {
    var waited = 0L
    while (waited < CONFIRM_TIMEOUT_MS) {
        if (player.hasError) return false
        if (player.isPlaying && player.positionMs > fromMs + 250L) return true
        delay(150)
        waited += 150
    }
    return false
}
