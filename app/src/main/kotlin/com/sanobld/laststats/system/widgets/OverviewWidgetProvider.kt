package com.sanobld.laststats.system.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import com.sanobld.laststats.R
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The overview of the sign-in screen, on the home screen: plays of the year with a bar per
 * month (big card), the three top artists in Material shapes, and the listening calendar.
 * Narrow sizes keep only the plays card. Drawn as one picture, so it looks the same everywhere.
 */
open class OverviewWidgetProvider : AppWidgetProvider() {
    /** 0 = the three cards together, 1 = only the plays card, 2 = only the top artists card. */
    protected open val part: Int = 0

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        draw(context, manager, ids)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        draw(context, manager, intArrayOf(id))
    }

    private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val data = WidgetStore.data(context)
        val palette = WidgetTheme.resolve(context, data)
        val d = context.resources.displayMetrics.density
        val land = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        for (id in ids) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_overview)
                val o = manager.getAppWidgetOptions(id)
                val wDp = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                    .coerceAtLeast(if (part == 0) 110 else 60)
                val hDp = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 140)
                    .coerceAtLeast(60)
                views.setImageViewBitmap(R.id.ov_img, render(context, data, palette, wDp, hDp, d))
                WidgetUtils.setOpenAppIntent(context, views, R.id.widget_root)
                manager.updateAppWidget(id, views)
            } catch (_: Throwable) {
                // A widget never takes the app down.
            }
        }
        // Artist photos not downloaded yet: fetched in the background, then the widget is drawn again
        if (part != 1) WidgetArt.ensure(context, topImages(data)) { draw(context, manager, ids) }
    }

    private fun topImages(data: android.content.SharedPreferences): List<String> =
        if (!data.getBoolean("widget_images", true)) emptyList()
        else (data.getString("ov_top_img", "") ?: "").split('|').map { it.replace("%7C", "|") }

    /** The picture of this widget at [wDp] x [hDp], for the gallery of the app. */
    internal fun renderFor(context: Context, data: android.content.SharedPreferences, p: WidgetPalette, wDp: Int, hDp: Int): Bitmap =
        render(context, data, p, wDp, hDp, context.resources.displayMetrics.density)

    // ── Drawing ──────────────────────────────────────────────────────────────

    private fun blend(base: Int, over: Int, r: Float) = Color.rgb(
        (Color.red(base) * (1 - r) + Color.red(over) * r).toInt(),
        (Color.green(base) * (1 - r) + Color.green(over) * r).toInt(),
        (Color.blue(base) * (1 - r) + Color.blue(over) * r).toInt(),
    )

    private fun alpha(c: Int, a: Float) = Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    private fun luminance(c: Int) = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0

    /** Text on a coloured card: near black on light colours, near white on dark ones. */
    private fun onColor(bg: Int) = if (luminance(bg) > 0.55) blend(Color.BLACK, bg, 0.25f) else blend(Color.WHITE, bg, 0.08f)

    /** Material cookie and clover outlines: a circle with [lobes] soft waves. */
    private fun waves(cx: Float, cy: Float, size: Float, lobes: Int, depth: Float): Path {
        val r = size / 2f
        val p = Path()
        val steps = 144
        for (i in 0..steps) {
            val a = i.toFloat() / steps * (2f * PI.toFloat())
            val k = 1f - depth * (1f - cos(lobes * a)) / 2f
            val x = cx + r * k * cos(a - PI.toFloat() / 2f)
            val y = cy + r * k * sin(a - PI.toFloat() / 2f)
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }

    private fun font(context: Context, bold: Boolean): Typeface = try {
        ResourcesCompat.getFont(context, if (bold) R.font.gsf_bold else R.font.gsf_medium)
            ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    } catch (_: Throwable) {
        if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun render(
        context: Context,
        data: android.content.SharedPreferences,
        p: WidgetPalette,
        wDp: Int,
        hDp: Int,
        d: Float,
    ): Bitmap {
        // Kept small: a widget picture must stay under the system size limit
        val scale = min(1f, 900f / (wDp * d))
        val f = d * scale
        val w = (wDp * f).toInt().coerceAtLeast(10)
        val h = (hDp * f).toInt().coerceAtLeast(10)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val gap = 8 * f
        val bold = font(context, true)
        val medium = font(context, false)

        val total = data.getString("ov_total", null)?.toLongOrNull()
            ?: data.getString("total_scrobbles", "0")?.toLongOrNull() ?: 0L
        val months = (data.getString("ov_months", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }
        val monthNow = (data.getString("ov_month_now", null)?.toIntOrNull()
            ?: (Calendar.getInstance().get(Calendar.MONTH) + 1))
        val top = (data.getString("ov_top", "") ?: "").split('|').filter { it.isNotBlank() }
        val lPlays = data.getString("ov_l_plays", null) ?: "Scrobbles"
        val lTop = data.getString("ov_l_top", null) ?: "Top artists"
        val lCal = data.getString("ov_l_cal", null) ?: "Calendar"

        if (part == 1) {
            drawPlays(context, c, RectF(0f, 0f, w.toFloat(), h.toFloat()), p, f, bold, medium, lPlays, total, months, monthNow)
            return bmp
        }
        if (part == 2) {
            drawTop(context, data, c, RectF(0f, 0f, w.toFloat(), h.toFloat()), p, f, bold, medium, lTop, top)
            return bmp
        }
        val wide = wDp >= 230 && hDp >= 100
        val leftW = if (wide) (w - gap) * 0.52f else w.toFloat()
        drawPlays(context, c, RectF(0f, 0f, leftW, h.toFloat()), p, f, bold, medium, lPlays, total, months, monthNow)
        if (wide) {
            val x = leftW + gap
            val half = (h - gap) / 2f
            drawTop(context, data, c, RectF(x, 0f, w.toFloat(), half), p, f, bold, medium, lTop, top)
            drawCalendar(c, RectF(x, half + gap, w.toFloat(), h.toFloat()), p, f, bold, lCal, heatmap(data))
        }
        return bmp
    }

    /** Big card in the main colour: logo, label, plays of the year, one bar per month. */
    private fun drawPlays(
        context: Context, c: Canvas, r: RectF, p: WidgetPalette, f: Float,
        bold: Typeface, medium: Typeface, label: String, total: Long, months: List<Int>, monthNow: Int,
    ) {
        val bg = CardKit.accentBg(p)
        val fg = onColor(bg)
        CardKit.card(c, r, bg, 32 * f)
        val pad = 16 * f

        // The real logo, in the text colour
        var y = r.top + pad
        try {
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.ic_fg_white)
            if (logo != null) {
                val size = 34 * f
                val lp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                lp.colorFilter = PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN)
                // The foreground keeps a safe margin: crop to its middle part
                val m = (logo.width * 0.25f).toInt()
                c.drawBitmap(logo, Rect(m, m, logo.width - m, logo.height - m), RectF(r.left + pad - 6 * f, y - 6 * f, r.left + pad - 6 * f + size, y - 6 * f + size), lp)
            }
        } catch (_: Throwable) {
        }
        y += 30 * f

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        WidgetLook.shadow(tp)
        val avail = r.width() - 2 * pad
        if (r.height() > 110 * f) {
            tp.typeface = medium
            tp.textSize = 13 * f
            tp.color = alpha(fg, 0.8f)
            c.drawText(TextUtils.ellipsize(label, tp, avail, TextUtils.TruncateAt.END).toString(), r.left + pad, y + 13 * f, tp)
            y += 18 * f
        }
        tp.typeface = bold
        tp.textSize = min(30 * f, r.height() * 0.22f)
        tp.color = fg
        val number = NumberFormat.getIntegerInstance(Locale.getDefault()).format(total)
        // Shrinks a big number so it never leaves the card
        while (tp.measureText(number) > avail && tp.textSize > 12 * f) tp.textSize -= 1 * f
        c.drawText(number, r.left + pad, y + tp.textSize, tp)
        y += tp.textSize + 8 * f

        // Monthly bars at the bottom; the current month is full colour
        val barsTop = y
        val barsBottom = r.bottom - pad
        val barsH = barsBottom - barsTop
        if (barsH < 14 * f) return
        val values = if (months.size == 12) months else List(12) { 0 }
        val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        val n = 12
        val bGap = 4 * f
        val bw = (avail - bGap * (n - 1)) / n
        val bp = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) {
            val v = values[i]
            val bh = (barsH * (v.toFloat() / max)).coerceAtLeast(bw)
            val x = r.left + pad + i * (bw + bGap)
            bp.color = when {
                i + 1 == monthNow -> fg
                i + 1 > monthNow -> alpha(fg, 0.15f)
                else -> alpha(fg, 0.45f)
            }
            c.drawRoundRect(RectF(x, barsBottom - bh, x + bw, barsBottom), bw / 2f, bw / 2f, bp)
        }
    }

    /**
     * Top artists of the year: three Material shapes holding the artist photos (or their rank when
     * there is no photo), a small rank badge on each, and the names with their plays when there is room.
     */
    private fun drawTop(
        context: Context, data: android.content.SharedPreferences,
        c: Canvas, r: RectF, p: WidgetPalette, f: Float, bold: Typeface, medium: Typeface, label: String, top: List<String>,
    ) {
        val bg = CardKit.tertiaryBg(p)
        val fg = onColor(bg)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        CardKit.card(c, r, bg, 28 * f)
        val pad = 14 * f
        CardKit.text(c, label, r.left + pad, r.top + pad + 12 * f, 13 * f, fg, bold, r.width() - 2 * pad)

        val images = topImages(data)
        val plays = (data.getString("ov_top_plays", "") ?: "").split('|')
        fun photo(i: Int): android.graphics.Bitmap? = images.getOrNull(i)?.let { WidgetArt.cached(context, it) }
        fun playsOf(i: Int): String = plays.getOrNull(i)?.toLongOrNull()?.let { context.getString(R.string.widget_card_plays, CardKit.fmt(it)) } ?: ""
        val colors = listOf(p.tertiary, p.accent, p.secondary)
        // Cookie 9, clover 4 and cookie 12, as in the app
        val shapes = listOf(9 to 0.16f, 4 to 0.34f, 12 to 0.12f)
        val labelH = 22 * f
        val areaTop = r.top + pad + labelH
        val colW = (r.width() - 2 * pad) / 3f

        // Tall card: one column per artist, the name (and plays) under each shape
        val nameH = 16 * f
        val playsH = 13 * f
        val withPlays = r.height() >= 170 * f
        val under = r.height() >= 120 * f && colW >= 44 * f
        if (under) {
            val textH = nameH + if (withPlays) playsH else 0f
            val size = minOf(colW * 0.86f, r.bottom - pad - areaTop - textH - 6 * f, 96 * f).coerceAtLeast(24 * f)
            val cy = areaTop + (r.bottom - pad - areaTop - textH - 6 * f) / 2f
            for (i in 0 until 3) {
                val cx = r.left + pad + colW * (i + 0.5f)
                shape(c, paint, i, cx, cy, size, colors[i], shapes[i], photo(i), bold, f)
                val name = top.getOrNull(i) ?: continue
                val ny = cy + size / 2f + 6 * f + 12 * f
                CardKit.text(c, name, cx, ny, 12.5f * f, fg, bold, colW - 6 * f, Paint.Align.CENTER)
                if (withPlays) CardKit.text(c, playsOf(i), cx, ny + playsH, 10.5f * f, CardKit.alpha(fg, 0.75f), medium, colW - 6 * f, Paint.Align.CENTER)
            }
            return
        }

        // Low card: the three shapes side by side, the number one written beside them
        val size = min(44 * f, r.height() - pad * 2 - labelH).coerceAtLeast(18 * f)
        val cy = r.bottom - pad - size / 2f
        val step = size * 0.78f
        // Drawn from the third to the first, so the first stays on top where they overlap
        for (i in 2 downTo 0) {
            val cx = r.left + pad + size / 2f + i * step
            shape(c, paint, i, cx, cy, size, colors[i], shapes[i], photo(i), bold, f)
        }
        val first = top.firstOrNull() ?: return
        val nameX = r.left + pad + size + 2 * step + 10 * f
        val room = r.right - pad - nameX
        if (room < 40 * f) return
        val p1 = playsOf(0)
        CardKit.text(c, first, nameX, cy + if (p1.isEmpty()) 5 * f else -1 * f, 13.5f * f, fg, bold, room)
        if (p1.isNotEmpty()) CardKit.text(c, p1, nameX, cy + 14 * f, 11 * f, CardKit.alpha(fg, 0.75f), medium, room)
    }

    /** One artist: the photo inside the Material shape (or the shape in colour with the rank), and a rank badge. */
    private fun shape(
        c: Canvas, paint: Paint, i: Int, cx: Float, cy: Float, size: Float, color: Int, wave: Pair<Int, Float>,
        bmp: android.graphics.Bitmap?, bold: Typeface, f: Float,
    ) {
        val path = waves(cx, cy, size, wave.first, wave.second)
        if (bmp != null) {
            WidgetArt.drawIn(c, path, RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f), bmp)
            // Small rank badge at the bottom right, like the podium of the app
            val b = (size * 0.32f).coerceIn(14 * f, 24 * f)
            val bx = cx + size * 0.36f
            val by = cy + size * 0.36f
            paint.color = color
            c.drawCircle(bx, by, b / 2f, paint)
            CardKit.number(c, "${i + 1}", bx, by + b * 0.2f, b * 0.58f, 7 * f, onColor(color), bold, b, Paint.Align.CENTER)
        } else {
            paint.color = color
            c.drawPath(path, paint)
            CardKit.number(c, "${i + 1}", cx, cy + size * 0.14f, size * 0.4f, 8 * f, onColor(color), bold, size * 0.7f, Paint.Align.CENTER)
        }
    }

    /** Daily plays of the last weeks, newest at the bottom right. */
    private fun drawCalendar(c: Canvas, r: RectF, p: WidgetPalette, f: Float, bold: Typeface, label: String, days: Map<String, Int>) {
        val bg = CardKit.secondaryBg(p)
        val fg = onColor(bg)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        CardKit.card(c, r, bg, 28 * f)
        val pad = 14 * f
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        WidgetLook.shadow(tp)
        tp.typeface = bold
        tp.textSize = 13 * f
        tp.color = fg
        c.drawText(TextUtils.ellipsize(label, tp, r.width() - 2 * pad, TextUtils.TruncateAt.END).toString(), r.left + pad, r.top + pad + 12 * f, tp)

        val gridTop = r.top + pad + 22 * f
        val gridH = r.bottom - pad - gridTop
        if (gridH < 8 * f) return
        val rows = if (gridH > 60 * f) 7 else 4
        val g = 3 * f
        val cell = ((gridH - g * (rows - 1)) / rows).coerceAtMost(14 * f)
        val cols = ((r.width() - 2 * pad + g) / (cell + g)).toInt().coerceIn(1, 30)
        val max = days.values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val dot = p.secondary
        val day = Calendar.getInstance()
        val today = day.timeInMillis
        val cp = Paint(Paint.ANTI_ALIAS_FLAG)
        for (col in 0 until cols) for (row in 0 until rows) {
            val back = (cols - 1 - col) * rows + (rows - 1 - row)
            day.timeInMillis = today
            day.add(Calendar.DAY_OF_YEAR, -back)
            val key = String.format(
                Locale.US, "%04d-%02d-%02d", day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH),
            )
            val v = (days[key] ?: 0).toFloat() / max
            cp.color = alpha(dot, if (v <= 0f) 0.15f else 0.35f + 0.65f * v)
            val x = r.left + pad + col * (cell + g)
            val y = gridTop + row * (cell + g)
            c.drawRoundRect(RectF(x, y, x + cell, y + cell), cell / 3f, cell / 3f, cp)
        }
    }

    private fun heatmap(data: android.content.SharedPreferences): Map<String, Int> {
        val out = HashMap<String, Int>()
        try {
            val j = JSONObject(data.getString("heatmap_days", "{}") ?: "{}")
            for (k in j.keys()) out[k] = j.optInt(k)
        } catch (_: Throwable) {
        }
        return out
    }
}
