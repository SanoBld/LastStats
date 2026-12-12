package com.sanobld.laststats.system.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.widget.RemoteViews
import com.sanobld.laststats.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the widget card in the "poster" style of the share images: one flat colour, big rounded corners
 * and soft cookie shaped blobs in the corners.
 */
object WidgetBackground {
    private const val MAX_SIDE = 640

    /** Same maths as the cookie border of the app shapes. */
    private fun cookie(cx: Float, cy: Float, size: Float, lobes: Int, amplitude: Float): Path {
        val r = size / 2f
        val path = Path()
        val steps = 120
        for (i in 0..steps) {
            val a = (i.toFloat() / steps) * (PI.toFloat() * 2f)
            val k = 1f - amplitude * (1f - cos(lobes * a)) / 2f
            val x = cx + r * k * cos(a)
            val y = cy + r * k * sin(a)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun withAlpha(color: Int, alpha: Float): Int =
        Color.argb((alpha * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private fun blend(base: Int, over: Int, ratio: Float): Int = Color.rgb(
        (Color.red(base) * (1 - ratio) + Color.red(over) * ratio).toInt(),
        (Color.green(base) * (1 - ratio) + Color.green(over) * ratio).toInt(),
        (Color.blue(base) * (1 - ratio) + Color.blue(over) * ratio).toInt(),
    )

    /** Size of one widget in pixels (capped, so the bitmap stays small) and the scale that was applied. */
    private fun sizePx(context: Context, manager: AppWidgetManager, id: Int): Triple<Int, Int, Float> {
        val d = context.resources.displayMetrics.density
        val o = manager.getAppWidgetOptions(id)
        val land = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val wDp = o.getInt(
            if (land) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0,
        )
        val hDp = o.getInt(
            if (land) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0,
        )
        var w = (if (wDp > 0) wDp else 160) * d
        var h = (if (hDp > 0) hDp else 160) * d
        val big = maxOf(w, h)
        var f = 1f
        if (big > MAX_SIDE) {
            f = MAX_SIDE / big
            w *= f
            h *= f
        }
        return Triple(w.toInt().coerceAtLeast(40), h.toInt().coerceAtLeast(40), f)
    }

    fun render(context: Context, p: WidgetPalette, w: Int, h: Int, scale: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val corner = min(context.resources.getDimension(R.dimen.widget_corner) * scale, min(w, h) / 2f)
        // Flat poster colour: the surface plus a touch of the container colour.
        paint.color = blend(p.surface, p.chip, p.posterMix)
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), corner, corner, paint)

        // Blobs only where the card is already drawn (keeps the rounded corners).
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        val s = min(w, h).toFloat()
        paint.color = withAlpha(p.accent, 0.12f)
        c.drawPath(cookie(w - 0.12f * s, 0.12f * s, 0.9f * s, 8, 0.07f), paint)
        paint.color = withAlpha(p.tertiary, 0.11f)
        c.drawPath(cookie(0.02f * s, h - 0.02f * s, 0.8f * s, 12, 0.07f), paint)
        paint.color = withAlpha(p.secondary, 0.08f)
        c.drawPath(cookie(w + 0.05f * s, h * 0.58f, 0.6f * s, 6, 0.12f), paint)
        return bmp
    }

    // The tiny, pill and full layouts of one widget share the same background: draw it once and reuse it.
    private val cache = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 6
    }

    @Synchronized
    private fun cached(context: Context, p: WidgetPalette, w: Int, h: Int, f: Float): Bitmap {
        val key = "$w:$h:${p.surface}:${p.chip}:${p.accent}:${p.tertiary}:${p.secondary}:${p.posterMix}"
        return cache.getOrPut(key) { render(context, p, w, h, f) }
    }

    /** Sets the card background of widget [id] on [views]. The person picks "poster", "plain" or "none". */
    fun apply(context: Context, manager: AppWidgetManager, id: Int, views: RemoteViews, p: WidgetPalette) {
        val mode = WidgetStore.data(context).getString("widget_bg", "poster") ?: "poster"
        if (mode == "plain" || mode == "none") {
            views.setImageViewResource(R.id.card_bg, R.drawable.widget_card_shape)
            if (mode == "none") {
                views.setInt(R.id.card_bg, "setImageAlpha", 0)
            } else {
                views.setInt(R.id.card_bg, "setColorFilter", if (p.dark) Color.BLACK else Color.WHITE)
            }
            return
        }
        try {
            val (w, h, f) = sizePx(context, manager, id)
            views.setImageViewBitmap(R.id.card_bg, cached(context, p, w, h, f))
        } catch (_: Throwable) {
            views.setInt(R.id.card_bg, "setColorFilter", p.surface)
        }
    }
}
