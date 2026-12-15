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
