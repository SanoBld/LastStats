package com.sanobld.laststats.system.widgets

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.sanobld.laststats.R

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

/** Bar chart of the scrobbles of the last seven days, as a Material card in the app colours (same class as before). */
class WeekChartWidgetProvider : CardWidgetProvider() {
    override val previewDp = 220 to 130

    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, this::class.java, today = true, done = done)

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = CardKit.tertiaryBg(p)
        val fg = CardKit.onColor(bg)
        CardKit.card(c, RectF(0f, 0f, w, h), bg, 28 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 14 * f
        val values = CardKit.week(data)
        var top = pad
        if (h >= 110 * f) {
            CardKit.text(c, context.getString(R.string.widget_card_week), pad, pad + 12 * f, 12 * f, CardKit.alpha(fg, 0.8f), medium, w * 0.6f)
            CardKit.number(c, CardKit.fmt(values.sum().toLong()), w - pad, pad + 13 * f, 15 * f, 9 * f, fg, bold, w * 0.35f, Paint.Align.RIGHT)
            top += 26 * f
        }
        val letters = h >= 80 * f
        val bottom = h - pad - if (letters) 14 * f else 0f
        if (bottom - top < 8 * f) return
        val gap = 6 * f
        CardKit.bars(c, RectF(pad, top, w - pad, bottom), values, 6, fg, gap)
        if (letters) {
            val ls = CardKit.dayLetters()
            val bw = (w - 2 * pad - gap * 6) / 7f
            for (i in 0 until 7) {
                CardKit.text(
                    c, ls[i], pad + i * (bw + gap) + bw / 2f, h - pad, 10 * f,
                    CardKit.alpha(fg, if (i == 6) 1f else 0.7f), if (i == 6) bold else medium, bw + gap, Paint.Align.CENTER,
                )
            }
        }
    }
}
