package com.sanobld.laststats.system.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import java.io.File
import kotlin.concurrent.thread

/**
 * Artist photos for the widgets: downloaded once, kept on disk (so they are there after a reboot)
 * and in memory. A widget draws what is ready and asks for the rest, then draws again.
 */
object WidgetArt {
    private const val PX = 320
    private val mem = LruCache<String, Bitmap>(12)
    private val loading = HashSet<String>()

    private fun dir(context: Context) = File(context.cacheDir, "widget_art").apply { mkdirs() }

    private fun file(context: Context, url: String) = File(dir(context), "a" + (url.hashCode().toLong() and 0xffffffffL) + ".png")

    /** The photo of [url] when it is already downloaded, else null. */
    fun cached(context: Context, url: String): Bitmap? {
        if (url.isEmpty()) return null
        mem.get(url)?.let { return it }
        val f = file(context, url)
        if (!f.exists()) return null
        return try {
            BitmapFactory.decodeFile(f.path)?.also { mem.put(url, it) }
        } catch (_: Throwable) {
            null
        }
    }

    /** Downloads the photos of [urls] that are missing, then calls [then] once when at least one arrived. */
    fun ensure(context: Context, urls: List<String>, then: () -> Unit) {
        val missing = synchronized(loading) {
            urls.filter { it.isNotEmpty() && cached(context, it) == null && loading.add(it) }
        }
        if (missing.isEmpty()) return
        val app = context.applicationContext
        thread {
            var got = false
            for (u in missing) {
                try {
                    val bmp = WidgetImageLoader.fetch(u, maxPx = PX, cornerFraction = 0f) ?: continue
                    file(app, u).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    mem.put(u, bmp)
                    got = true
                } catch (_: Throwable) {
                } finally {
                    synchronized(loading) { loading.remove(u) }
                }
            }
            prune(app, urls)
            if (got) try { then() } catch (_: Throwable) {}
        }
    }

    /** Keeps the folder small: photos not used for a week go away. */
    private fun prune(context: Context, keep: List<String>) {
        val names = keep.map { file(context, it).name }.toSet()
        val old = System.currentTimeMillis() - 7 * 24 * 3600_000L
        dir(context).listFiles()?.forEach { if (it.name !in names && it.lastModified() < old) it.delete() }
    }

    /** Draws [bmp] filling [path] (anti-aliased edges), cropped to the square [box]. */
    fun drawIn(c: Canvas, path: Path, box: RectF, bmp: Bitmap) {
        val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val m = Matrix()
        val scale = maxOf(box.width() / bmp.width, box.height() / bmp.height)
        m.setScale(scale, scale)
        m.postTranslate(box.centerX() - bmp.width * scale / 2f, box.centerY() - bmp.height * scale / 2f)
        shader.setLocalMatrix(m)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        p.shader = shader
        c.drawPath(path, p)
    }
}
