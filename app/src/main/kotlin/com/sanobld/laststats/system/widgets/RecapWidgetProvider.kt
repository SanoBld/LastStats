package com.sanobld.laststats.system.widgets

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.sanobld.laststats.R
import kotlin.math.min

/**
 * Small recap card: the last song (its cover in a Material cookie) and three counters in Material tiles
 * (total, this week, loved). Same class as before, so widgets already placed keep working; now drawn as a
 * card in the app colours like every other widget.
 */
class RecapWidgetProvider : CardWidgetProvider() {
    override val previewDp = 250 to 140

    override fun images(data: SharedPreferences): List<String> = CardKit.photos(data, "track_art")

    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, this::class.java, track = true, total = true, loved = true, weekly = true, done = done)

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = CardKit.secondaryBg(p)
        val fg = CardKit.onColor(bg)
        CardKit.card(c, RectF(0f, 0f, w, h), bg, 28 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 14 * f
        val gap = 6 * f
        val track = data.getString("track_name", "") ?: ""
        val artist = data.getString("artist_name", "") ?: ""

        // Last song: the cover in a cookie (or the logo), title and artist
        val tall = h >= 96 * f
        val head = if (tall) min(40 * f, h * 0.3f) else 0f
        if (tall) {
            val url = images(data).firstOrNull()
            val bmp = url?.let { WidgetArt.cached(context, it) }
            val box = RectF(pad, pad, pad + head, pad + head)
            val shape = CardKit.cookie9(box.centerX(), box.centerY(), head)
            if (bmp != null) {
                WidgetArt.drawIn(c, shape, box, bmp)
            } else {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.color = p.accent
                c.drawPath(shape, paint)
                CardKit.logo(context, c, box.left + head * 0.18f, box.top + head * 0.18f, head * 0.64f, CardKit.onColor(p.accent))
            }
            val x = pad + head + 10 * f
            val room = w - pad - x
            if (track.isEmpty()) {
                CardKit.text(c, context.getString(R.string.widget_no_scrobble), x, pad + head / 2f + 5 * f, 14 * f, fg, bold, room)
            } else {
                CardKit.text(c, track, x, pad + head / 2f - 1 * f, 14 * f, fg, bold, room)
                CardKit.text(c, artist, x, pad + head / 2f + 14 * f, 12 * f, CardKit.alpha(fg, 0.75f), medium, room)
            }
        }

        // Three counters, one Material tile each
        class Tile(val label: Int, val key: String, val bg: Int)
        val tiles = listOf(
            Tile(R.string.widget_recap_total, "total_scrobbles", CardKit.accentBg(p)),
            Tile(R.string.widget_recap_week, "weekly_scrobbles", CardKit.tertiaryBg(p)),
            Tile(R.string.widget_recap_loved, "loved_count", CardKit.containerBg(p)),
        )
        val top = if (tall) pad + head + 10 * f else pad
        val bottom = h - pad
        if (bottom - top < 28 * f) return
        val tw = (w - 2 * pad - gap * 2) / 3f
        tiles.forEachIndexed { i, t ->
            val x = pad + i * (tw + gap)
            val r = RectF(x, top, x + tw, bottom)
            CardKit.card(c, r, t.bg, 18 * f)
            val on = if (i == 2) p.onChip else CardKit.onColor(t.bg)
            val ip = 9 * f
            val value = data.getString(t.key, "0")?.toLongOrNull() ?: 0L
            val labelRoom = r.height() >= 46 * f
            val numSize = min(22 * f, r.height() * 0.42f)
            val base = if (labelRoom) r.bottom - ip - 14 * f else r.centerY() + numSize * 0.36f
            CardKit.number(c, CardKit.fmt(value), r.left + ip, base, numSize, 9 * f, on, bold, tw - 2 * ip)
            if (labelRoom) {
                CardKit.text(c, context.getString(t.label), r.left + ip, r.bottom - ip, 10 * f, CardKit.alpha(on, 0.8f), medium, tw - 2 * ip)
            }
        }
    }
}
