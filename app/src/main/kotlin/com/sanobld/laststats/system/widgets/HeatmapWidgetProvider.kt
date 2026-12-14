package com.sanobld.laststats.system.widgets

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.sanobld.laststats.R
import java.util.Calendar

/**
 * Listening calendar: one small square per day (newest on the right), on a Material card in the app
 * colours. Same class as before, so widgets already placed keep working.
 */
class HeatmapWidgetProvider : CardWidgetProvider() {
    override val previewDp = 250 to 130

    // Only today's number is fetched here (cheap). Older days come from the app.
    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, this::class.java, today = true, done = done)

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = CardKit.containerBg(p)
        val fg = p.onChip
        CardKit.card(c, RectF(0f, 0f, w, h), bg, 28 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 14 * f
        val counts = CardKit.heatmap(data)

        // Title and today's plays on top when there is room
        var top = pad
        if (h >= 110 * f) {
            CardKit.text(c, context.getString(R.string.widget_card_calendar), pad, pad + 12 * f, 12 * f, CardKit.alpha(fg, 0.8f), medium, w * 0.6f)
            CardKit.number(
                c, CardKit.fmt(CardKit.today(data).toLong()), w - pad, pad + 13 * f, 15 * f, 9 * f, fg, bold, w * 0.3f,
                Paint.Align.RIGHT,
            )
            top += 24 * f
        }
        val gap = 3 * f
        val areaH = h - top - pad
        // Seven rows fill the height, columns fill the width
        val cell = ((areaH - 6 * gap) / 7f).coerceIn(4 * f, 22 * f)
        val cols = (((w - 2 * pad + gap) / (cell + gap)).toInt()).coerceIn(2, 53)
        val gridW = cols * cell + (cols - 1) * gap
        val gridH = 7 * cell + 6 * gap
        val left = (w - gridW) / 2f
        val y0 = top + (areaH - gridH) / 2f

        val today = Calendar.getInstance()
        val startOffset = (today.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday = 0
        val max = counts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF()
        val day = Calendar.getInstance()
        for (col in 0 until cols) for (row in 0 until 7) {
            val back = (cols - 1 - col) * 7 + (startOffset - row)
            if (back < 0) continue
            day.timeInMillis = today.timeInMillis
            day.add(Calendar.DAY_OF_YEAR, -back)
            val n = counts[CardKit.dayKey(day)] ?: 0
            paint.color = if (n == 0) {
                CardKit.alpha(fg, 0.10f)
            } else {
                val r = n.toFloat() / max
                CardKit.blend(bg, p.accent, when { r > 0.75f -> 1f; r > 0.5f -> 0.75f; r > 0.25f -> 0.5f; else -> 0.3f })
            }
            val x = left + col * (cell + gap)
            val y = y0 + row * (cell + gap)
            rect.set(x, y, x + cell, y + cell)
            c.drawRoundRect(rect, cell * 0.3f, cell * 0.3f, paint)
        }
    }
}
