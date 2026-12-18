package com.sanobld.laststats.system.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.widget.RemoteViews
import com.sanobld.laststats.R
import java.util.Calendar
import java.util.Locale

/** Only the plays card of the overview (plays of the year, one bar per month). */
class OverviewPlaysWidgetProvider : OverviewWidgetProvider() {
    override val part = 1
}

/** Only the top artists card of the overview. */
class OverviewTopWidgetProvider : OverviewWidgetProvider() {
    override val part = 2
}

/** Same class as before (widgets already placed keep working), drawn as a Material card. */
class TodayWidgetProvider : CardTodayWidgetProvider()

/** Same class as before (widgets already placed keep working), drawn as a Material card. */
class StreakWidgetProvider : CardStreakWidgetProvider()

/** Same class as before (widgets already placed keep working), drawn as a Material card. */
class TopArtistWidgetProvider : CardTopArtistWidgetProvider()

/** Bar chart of the scrobbles of the last seven days, in the same colours as the other widgets. */
class WeekChartWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, manager, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        draw(context, manager, intArrayOf(id))

    private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val data = WidgetStore.data(context)
        val palette = WidgetTheme.resolve(context, data)
        val days = CardKit.week(data)
        val d = context.resources.displayMetrics.density
        for (id in ids) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_week_chart)
                WidgetBackground.apply(context, manager, id, views, palette)
                val o = manager.getAppWidgetOptions(id)
                val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).coerceAtLeast(60)
                val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110).coerceAtLeast(40)
                views.setImageViewBitmap(R.id.week_img, render(days, palette, (wDp * d).toInt(), (hDp * d).toInt(), d))
                WidgetUtils.setOpenAppIntent(context, views, R.id.widget_root)
                manager.updateAppWidget(id, views)
            } catch (_: Throwable) {
            }
        }
    }

    private fun mix(base: Int, over: Int, r: Float) = Color.rgb(
        (Color.red(base) * (1 - r) + Color.red(over) * r).toInt(),
        (Color.green(base) * (1 - r) + Color.green(over) * r).toInt(),
        (Color.blue(base) * (1 - r) + Color.blue(over) * r).toInt(),
    )

    private fun render(days: List<Int>, p: WidgetPalette, w: Int, h: Int, d: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceIn(10, 900), h.coerceIn(10, 900), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val pad = 14 * d
        val gap = 6 * d
        val labelH = 14 * d
        val values = if (days.size == 7) days else List(7 - days.size) { 0 } + days
        val max = values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val barW = ((bw - 2 * pad - 6 * gap) / 7f).coerceAtLeast(2f)
        val chartH = (bh - 2 * pad - labelH).coerceAtLeast(8f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mix(p.surface, p.text, 0.6f)
            textSize = (10 * d).coerceAtMost(barW)
            textAlign = Paint.Align.CENTER
        }
        val fmt = java.text.SimpleDateFormat("EEEEE", Locale.getDefault())
        val cal = Calendar.getInstance()
        val rect = RectF()
        for (i in 0 until 7) {
            cal.timeInMillis = System.currentTimeMillis()
            cal.add(Calendar.DAY_OF_YEAR, i - 6)
            val v = values[i]
            val hh = if (v == 0) 4 * d else (chartH * v / max).coerceAtLeast(6 * d)
            val x = pad + i * (barW + gap)
            val bottom = pad + chartH
            rect.set(x, bottom - hh, x + barW, bottom)
            paint.color = if (i == 6) p.accent else mix(p.surface, p.accent, if (v == 0) 0.18f else 0.55f)
            c.drawRoundRect(rect, barW / 2f, barW / 2f, paint)
            c.drawText(fmt.format(cal.time).uppercase(Locale.getDefault()), x + barW / 2f, bh - pad * 0.55f, text)
        }
        return bmp
    }
}

/**
 * "Your week, hour by hour" (the chart of the app): plays by weekday and hour over the last 12 months, one
 * rounded cell per hour, the deeper the colour the more you listen. The busiest hour is lit and named on top.
 */
class HourWeekWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, manager, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        draw(context, manager, intArrayOf(id))

    private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val data = WidgetStore.data(context)
        val palette = WidgetTheme.resolve(context, data)
        val grid = (data.getString("hour_week", "") ?: "").split(',').mapNotNull { it.trim().toIntOrNull() }
            .takeIf { it.size == 168 } ?: List(168) { 0 }
        val d = context.resources.displayMetrics.density
        // Monday first, short names in the language of the phone ("lun.", "Mon")
        val fmt = java.text.SimpleDateFormat("EEE", Locale.getDefault())
        val cal = Calendar.getInstance()
        val days = (0 until 7).map {
            cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            cal.add(Calendar.DAY_OF_YEAR, it)
            fmt.format(cal.time).trimEnd('.').replaceFirstChar { c -> c.titlecase(Locale.getDefault()) }
        }
        for (id in ids) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_hour_week)
                WidgetBackground.apply(context, manager, id, views, palette)
                val o = manager.getAppWidgetOptions(id)
                val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).coerceAtLeast(60)
                val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160).coerceAtLeast(40)
                val title = context.getString(R.string.widget_hour_week_title)
                views.setImageViewBitmap(R.id.hourweek_img, render(grid, days, title, palette, (wDp * d).toInt(), (hDp * d).toInt(), d))
                WidgetUtils.setOpenAppIntent(context, views, R.id.widget_root)
                manager.updateAppWidget(id, views)
            } catch (_: Throwable) {
            }
        }
    }

    private fun mix(base: Int, over: Int, r: Float) = Color.rgb(
        (Color.red(base) * (1 - r) + Color.red(over) * r).toInt(),
        (Color.green(base) * (1 - r) + Color.green(over) * r).toInt(),
        (Color.blue(base) * (1 - r) + Color.blue(over) * r).toInt(),
    )

    private fun render(grid: List<Int>, days: List<String>, title: String, p: WidgetPalette, w: Int, h: Int, d: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceIn(10, 1000), h.coerceIn(10, 1000), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val pad = 16 * d
        val max = grid.maxOrNull() ?: 0
        val peak = if (max > 0) grid.indexOf(max) else -1
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.text; isFakeBoldText = true; textSize = 13 * d }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mix(p.surface, p.text, 0.62f); textSize = 9.5f * d }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF()

        // Title and busiest hour on one line (the title is left out when the widget is very small)
        var top = pad
        val showTitle = bh > 120 * d
        if (showTitle) {
            val peakTxt = if (peak >= 0) "${days[peak / 24]} · ${peak % 24} h" else ""
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent }
            val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CardKit.onColor(p.accent); isFakeBoldText = true; textSize = 11 * d }
            val pillW = if (peakTxt.isEmpty()) 0f else pillText.measureText(peakTxt) + 20 * d
            val room = bw - 2 * pad - pillW - 8 * d
            var t = title
            while (t.length > 4 && text.measureText(t) > room) t = t.dropLast(2) + "…"
            c.drawText(t, pad, top + 14 * d, text)
            if (pillW > 0) {
                rect.set(bw - pad - pillW, top, bw - pad, top + 20 * d)
                c.drawRoundRect(rect, 10 * d, 10 * d, pillPaint)
                c.drawText(peakTxt, rect.left + 10 * d, top + 14.5f * d, pillText)
            }
            top += 30 * d
        }

        // Hour labels, then seven rows of 24 cells
        val labelW = days.maxOf { muted.measureText(it) } + 8 * d
        val gap = 2 * d
        val gridW = bw - 2 * pad - labelW
        val cellW = ((gridW - 23 * gap) / 24f).coerceAtLeast(1f)
        val hourH = 12 * d
        val availH = bh - pad - top - hourH
        val cellH = ((availH - 6 * gap * 1.5f) / 7f).coerceIn(3 * d, cellW * 1.6f)
        val rowGap = gap * 1.5f
        val blockH = hourH + 7 * cellH + 6 * rowGap
        val y0 = top + ((bh - pad - top) - blockH).coerceAtLeast(0f) / 2f
        val x0 = pad + labelW
        for (hh in listOf(0, 6, 12, 18)) c.drawText("${hh}h", x0 + hh * (cellW + gap), y0 + 9 * d, muted)
        val empty = mix(p.surface, p.text, 0.08f)
        val radius = (minOf(cellW, cellH) * 0.35f)
        for (row in 0 until 7) {
            val y = y0 + hourH + row * (cellH + rowGap)
            val dayPaint = if (peak / 24 == row) Paint(muted).apply { color = p.accent; isFakeBoldText = true } else muted
            c.drawText(days[row], pad, y + cellH / 2f + 3.5f * d, dayPaint)
            for (col in 0 until 24) {
                val i = row * 24 + col
                val v = grid[i]
                paint.color = when {
                    i == peak -> p.tertiary.takeIf { it != p.accent } ?: mix(p.accent, Color.WHITE, 0.35f)
                    v == 0 || max == 0 -> empty
                    else -> mix(p.surface, p.accent, 0.18f + 0.82f * v / max)
                }
                val x = x0 + col * (cellW + gap)
                rect.set(x, y, x + cellW, y + cellH)
                c.drawRoundRect(rect, radius, radius, paint)
            }
        }
        return bmp
    }
}
