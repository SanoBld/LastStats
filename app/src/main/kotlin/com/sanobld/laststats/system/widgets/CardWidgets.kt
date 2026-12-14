package com.sanobld.laststats.system.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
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
import android.os.Build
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
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Drawing kit of the "card" widgets: the same Material cards as the overview of the sign-in screen
 * (big rounded cards in the app colours, Material cookie and clover shapes, the real logo).
 * Each widget is drawn as one picture, so it looks the same on every launcher.
 */
/**
 * The background chosen in the settings (Appearance → widgets) for the card widgets:
 * - poster: the colourful Material cards (default);
 * - plain: calm cards in the surface colour (lightly tinted with "coloured widgets" on);
 * - none: no card, white text with a soft shadow straight on the wallpaper (inner tiles stay as light glass).
 */
internal object WidgetLook {
    enum class Mode { Poster, Plain, None }

    @Volatile
    var mode: Mode = Mode.Poster
        private set

    @Volatile
    private var tint = false

    /** Nothing interface style chosen in the app: monochrome cards and the Nothing fonts. */
    @Volatile
    var nothing = false
        private set

    fun load(data: SharedPreferences) {
        nothing = data.getString("ui_style", "material") == "nothing"
        mode = when (data.getString("widget_bg", "poster")) {
            "plain" -> Mode.Plain
            "none" -> Mode.None
            else -> Mode.Poster
        }
        tint = data.getBoolean("widget_tint", false)
    }

    /** Card colour for the look: [poster] is the colour of the poster look. */
    fun bg(p: WidgetPalette, poster: Int): Int = when (mode) {
        Mode.Poster -> poster
        Mode.Plain -> CardKit.blend(p.surface, poster, if (tint) 0.20f else 0.07f)
        // A dark stand-in: the text drawn on it is light, as it sits on the wallpaper
        Mode.None -> Color.rgb(24, 24, 24)
    }

    /** Text of the "none" look gets a shadow so it reads on any wallpaper. */
    fun shadow(tp: Paint, f: Float = 3f) {
        if (mode == Mode.None) tp.setShadowLayer(f, 0f, f / 3f, Color.argb(150, 0, 0, 0))
    }
}

internal object CardKit {
    fun blend(base: Int, over: Int, r: Float) = Color.rgb(
        (Color.red(base) * (1 - r) + Color.red(over) * r).toInt(),
        (Color.green(base) * (1 - r) + Color.green(over) * r).toInt(),
        (Color.blue(base) * (1 - r) + Color.blue(over) * r).toInt(),
    )

    fun alpha(c: Int, a: Float) = Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    private fun luminance(c: Int) = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0

    /** Text on a coloured card: near black on light colours, near white on dark ones. */
    fun onColor(bg: Int) = if (luminance(bg) > 0.55) blend(Color.BLACK, bg, 0.25f) else blend(Color.WHITE, bg, 0.08f)

    /** The four card tones of the overview: main colour, tertiary, secondary and container. */
    // Nothing: no coloured cards, only black, white and greys (the red stays for small details)
    fun accentBg(p: WidgetPalette) = WidgetLook.bg(p, p.accent)
    fun tertiaryBg(p: WidgetPalette) = WidgetLook.bg(p, if (WidgetLook.nothing) p.tertiary else blend(p.surface, p.tertiary, if (p.dark) 0.38f else 0.28f))
    fun secondaryBg(p: WidgetPalette) = WidgetLook.bg(p, if (WidgetLook.nothing) p.secondary else blend(p.surface, p.secondary, if (p.dark) 0.30f else 0.22f))
    fun containerBg(p: WidgetPalette) = WidgetLook.bg(p, p.chip)

    /** Material cookie and clover outlines: a circle with [lobes] soft waves. */
    fun waves(cx: Float, cy: Float, size: Float, lobes: Int, depth: Float, turn: Float = 0f): Path {
        val r = size / 2f
        val p = Path()
        val steps = 160
        for (i in 0..steps) {
            val a = i.toFloat() / steps * (2f * PI.toFloat())
            // Nothing style: plain circles, no Material waves
            val k = if (WidgetLook.nothing) 1f else 1f - depth * (1f - cos(lobes * a)) / 2f
            val x = cx + r * k * cos(a - PI.toFloat() / 2f + turn)
            val y = cy + r * k * sin(a - PI.toFloat() / 2f + turn)
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }

    /** Cookie 9, clover 4, cookie 12 and sunny (8 soft points), as in the app. */
    fun cookie9(cx: Float, cy: Float, s: Float) = waves(cx, cy, s, 9, 0.16f)
    fun clover4(cx: Float, cy: Float, s: Float) = waves(cx, cy, s, 4, 0.34f, PI.toFloat() / 4f)
    fun cookie12(cx: Float, cy: Float, s: Float) = waves(cx, cy, s, 12, 0.12f)
    fun sunny(cx: Float, cy: Float, s: Float) = waves(cx, cy, s, 8, 0.10f)

    fun font(context: Context, bold: Boolean): Typeface {
        // Nothing style (Nothing OS 5.0): NType 82 headline for bold (big numbers then use the dot font),
        // Geist for plain text; loaded from the app's shared resources
        if (WidgetLook.nothing) {
            val f = if (bold) "ntype82_headline.otf" else "geist_regular.ttf"
            (NothingFonts.get(context, f) ?: NothingFonts.get(context, "ntype82_regular.otf"))?.let { return it }
        }
        return materialFont(context, bold)
    }

    private fun materialFont(context: Context, bold: Boolean): Typeface = try {
        ResourcesCompat.getFont(context, if (bold) R.font.gsf_bold else R.font.gsf_medium)
            ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    } catch (_: Throwable) {
        if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    fun card(c: Canvas, r: RectF, color: Int, radius: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = color
        if (WidgetLook.mode == WidgetLook.Mode.None) {
            // No background: the whole card is left out, smaller tiles inside become light glass
            val outer = r.width() >= c.width - 2f && r.height() >= c.height - 2f
            if (outer) return
            paint.color = Color.argb(70, 0, 0, 0)
        }
        val rad = min(radius, min(r.width(), r.height()) / 2f)
        c.drawRoundRect(r, rad, rad, paint)
    }

    /** One line of text, cut with "…" when it does not fit [maxW]. [y] is the baseline. */
    fun text(
        c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, face: Typeface, maxW: Float,
        align: Paint.Align = Paint.Align.LEFT,
    ): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.typeface = face
        tp.textSize = size
        tp.color = color
        tp.textAlign = align
        WidgetLook.shadow(tp, size / 6f)
        val out = TextUtils.ellipsize(s, tp, maxW.coerceAtLeast(1f), TextUtils.TruncateAt.END).toString()
        c.drawText(out, x, y, tp)
        return tp.measureText(out)
    }

    /** A big number that shrinks until it fits [maxW]. Returns the text size used. */
    fun number(c: Canvas, s: String, x: Float, y: Float, size: Float, min: Float, color: Int, face: Typeface, maxW: Float, align: Paint.Align = Paint.Align.LEFT): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        // Nothing: big numbers in the dot-matrix font, as the Nothing clock and widgets
        val dot = if (WidgetLook.nothing && NothingFonts.isHeadline(face)) NothingFonts.get(null, "ndot55_regular.otf") else null
        tp.typeface = dot ?: face
        tp.textSize = size
        tp.color = color
        tp.textAlign = align
        WidgetLook.shadow(tp, size / 8f)
        while (tp.measureText(s) > maxW && tp.textSize > min) tp.textSize -= 1f
        c.drawText(s, x, y, tp)
        return tp.textSize
    }

    /** The real logo (foreground of the launcher icon), in one colour. */
    fun logo(context: Context, c: Canvas, x: Float, y: Float, size: Float, color: Int) {
        try {
            val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.ic_fg_white) ?: return
            val lp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            lp.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
            val m = (bmp.width * 0.25f).toInt() // the foreground keeps a safe margin: crop to its middle
            c.drawBitmap(bmp, Rect(m, m, bmp.width - m, bmp.height - m), RectF(x, y, x + size, y + size), lp)
        } catch (_: Throwable) {
        }
    }

    fun fmt(n: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(n)

    fun dayKey(cal: Calendar): String = String.format(
        Locale.US, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH),
    )

    fun heatmap(data: SharedPreferences): Map<String, Int> {
        val out = HashMap<String, Int>()
        try {
            val j = JSONObject(data.getString("heatmap_days", "{}") ?: "{}")
            for (k in j.keys()) out[k] = j.optInt(k)
        } catch (_: Throwable) {
        }
        return out
    }

    /**
     * Plays of the last seven days, oldest first, read from the saved calendar so that a widget never
     * shows yesterday's number as today's after midnight.
     */
    fun week(data: SharedPreferences): List<Int> {
        val days = heatmap(data)
        val cal = Calendar.getInstance()
        val out = ArrayList<Int>(7)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        for (i in 0 until 7) {
            out.add(days[dayKey(cal)] ?: 0)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        if (out.all { it == 0 }) {
            // No calendar saved yet: the last pushed week, as it was
            val raw = (data.getString("wk_days", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }
            if (raw.size == 7 && sameDay(data)) return raw
        }
        return out
    }

    /** Plays of today, or 0 when the saved value is from another day. */
    fun today(data: SharedPreferences): Int {
        val days = heatmap(data)
        val key = dayKey(Calendar.getInstance())
        days[key]?.let { return it }
        return if (sameDay(data)) data.getString("today_scrobbles", "0")?.toIntOrNull() ?: 0 else 0
    }

    /** Days in a row with at least one play, ending today (or yesterday when nothing was played yet today). */
    fun streak(data: SharedPreferences): Int {
        val days = heatmap(data)
        if (days.isEmpty()) return if (sameDay(data)) data.getString("streak_days", "0")?.toIntOrNull() ?: 0 else 0
        val cal = Calendar.getInstance()
        if ((days[dayKey(cal)] ?: 0) <= 0) cal.add(Calendar.DAY_OF_YEAR, -1)
        var n = 0
        while ((days[dayKey(cal)] ?: 0) > 0 && n < 3650) {
            n++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        // The saved calendar only covers some months: a longer streak pushed by the app wins
        val pushed = if (sameDay(data)) data.getString("streak_days", "0")?.toIntOrNull() ?: 0 else 0
        return maxOf(n, pushed)
    }

    private fun sameDay(data: SharedPreferences): Boolean =
        (data.getString("heat_day", "") ?: "") == dayKey(Calendar.getInstance())

    /** Photo URLs of a widget when the person keeps photos on (Settings > Widgets), else nothing. */
    fun photos(data: SharedPreferences, vararg keys: String): List<String> =
        if (!data.getBoolean("widget_images", true)) emptyList()
        else keys.map { data.getString(it, "") ?: "" }.filter { it.isNotEmpty() }

    /**
     * The corner picture of a card: the photo of [url] in a Material cookie when it is downloaded,
     * else the app logo, in the same [size] box at [x], [y].
     */
    fun cornerPhoto(context: Context, c: Canvas, url: String?, x: Float, y: Float, size: Float, logoColor: Int) {
        val bmp = url?.let { WidgetArt.cached(context, it) }
        if (bmp == null) {
            logo(context, c, x - size * 0.2f, y - size * 0.2f, size * 1.2f, logoColor)
            return
        }
        val box = RectF(x, y, x + size, y + size)
        WidgetArt.drawIn(c, cookie12(box.centerX(), box.centerY(), size), box, bmp)
    }

    /** Shape of a tile: 0 main colour, 1 tertiary, 2 secondary, 3 container. */
    fun tileShape(tone: Int, cx: Float, cy: Float, s: Float): Path = when (tone) {
        0 -> cookie9(cx, cy, s)
        1 -> sunny(cx, cy, s)
        2 -> clover4(cx, cy, s)
        else -> cookie12(cx, cy, s)
    }

    /**
     * Second value of a counter tile, shown inside its Material shape, with a few words under it:
     * total -> plays added today, this week -> days with plays out of 7, loved -> days in a row,
     * today -> average plays per day over the last seven days.
     */
    fun tileExtra(context: Context, data: SharedPreferences, tone: Int): Pair<String, String> {
        val week = week(data)
        return when (tone) {
            0 -> "+" + fmt(today(data).toLong()) to context.getString(R.string.widget_shape_today)
            1 -> "${week.count { it > 0 }}/7" to context.getString(R.string.widget_shape_active)
            2 -> fmt(streak(data).toLong()) to context.getString(R.string.widget_shape_streak)
            else -> fmt(Math.round(week.sum() / 7.0)) to context.getString(R.string.widget_shape_avg)
        }
    }

    /** A Material shape filled with [color], holding [value] and, when there is room, [caption] under it. */
    fun badge(
        c: Canvas, path: Path, cx: Float, cy: Float, s: Float, color: Int, value: String, caption: String,
        bold: Typeface, medium: Typeface, f: Float,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = color
        c.drawPath(path, paint)
        if (s < 24 * f) return
        val on = onColor(color)
        val inner = s * 0.66f
        if (s >= 46 * f && caption.isNotEmpty()) {
            val capSize = (s * 0.14f).coerceIn(8f * f, 11f * f)
            number(c, value, cx, cy + s * 0.05f, s * 0.30f, 8 * f, on, bold, inner, Paint.Align.CENTER)
            number(c, caption, cx, cy + s * 0.05f + capSize + 3 * f, capSize, 6.5f * f, alpha(on, 0.85f), medium, s * 0.8f, Paint.Align.CENTER)
        } else {
            val size = s * 0.34f
            number(c, value, cx, cy + size * 0.36f, size, 7 * f, on, bold, inner, Paint.Align.CENTER)
        }
    }

    /** Narrow day letters of the last seven days, oldest first. */
    fun dayLetters(): List<String> {
        val fmt = java.text.SimpleDateFormat("EEEEE", Locale.getDefault())
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        return List(7) {
            val s = fmt.format(cal.time).uppercase(Locale.getDefault())
            cal.add(Calendar.DAY_OF_YEAR, 1)
            s
        }
    }

    /** Monthly bars or daily bars: pill shaped, the highlighted one full colour. */
    fun bars(c: Canvas, r: RectF, values: List<Int>, hi: Int, fg: Int, gapPx: Float, future: Int = Int.MAX_VALUE) {
        val n = values.size
        if (n == 0 || r.height() < 4f) return
        val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        val bw = (r.width() - gapPx * (n - 1)) / n
        val bp = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) {
            val v = values[i]
            val bh = (r.height() * (v.toFloat() / max)).coerceAtLeast(min(bw, r.height()))
            val x = r.left + i * (bw + gapPx)
            bp.color = when {
                i == hi -> fg
                i > future -> alpha(fg, 0.15f)
                v == 0 -> alpha(fg, 0.22f)
                else -> alpha(fg, 0.45f)
            }
            c.drawRoundRect(RectF(x, r.bottom - bh, x + bw, r.bottom), bw / 2f, bw / 2f, bp)
        }
    }
}

/**
 * Base of the card widgets: works out the real size of the widget, draws one picture and opens the app
 * on tap. Subclasses only paint their card.
 */
abstract class CardWidgetProvider : AppWidgetProvider() {
    /** Asks the network for fresh values (when the app is closed); [done] gets true when something changed. */
    protected open fun refresh(context: Context, done: (Boolean) -> Unit) = done(false)

    /** Paints the card in a [w] x [h] pixel canvas. [f] is pixels per dp. */
    internal abstract fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette)

    /** Photos this widget shows; the missing ones are downloaded and the widget is drawn again. */
    protected open fun images(data: SharedPreferences): List<String> = emptyList()

    /** Size used for the preview of the widget picker, in dp. */
    internal open val previewDp: Pair<Int, Int> = 180 to 180

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        draw(context, manager, ids)
        val pending = try { goAsync() } catch (_: Throwable) { null }
        refresh(context) { changed ->
            try {
                if (changed) draw(context, manager, ids)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        draw(context, manager, intArrayOf(id))
    }

    protected fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val data = WidgetStore.data(context)
        val palette = WidgetTheme.resolve(context, data)
        val land = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        for (id in ids) {
            try {
                val o = manager.getAppWidgetOptions(id)
                val wDp = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, previewDp.first)
                    .coerceAtLeast(50)
                val hDp = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, previewDp.second)
                    .coerceAtLeast(50)
                val views = RemoteViews(context.packageName, R.layout.widget_overview)
                views.setImageViewBitmap(R.id.ov_img, render(context, data, palette, wDp, hDp))
                WidgetUtils.setOpenAppIntent(context, views, R.id.widget_root)
                manager.updateAppWidget(id, views)
            } catch (_: Throwable) {
                // A widget never takes the app down.
            }
        }
        WidgetArt.ensure(context, images(data)) { draw(context, manager, ids) }
    }

    internal fun render(context: Context, data: SharedPreferences, p: WidgetPalette, wDp: Int, hDp: Int): Bitmap {
        val d = context.resources.displayMetrics.density
        // Kept small: a widget picture must stay under the system size limit
        val scale = min(1f, 900f / (maxOf(wDp, hDp) * d))
        val f = d * scale
        val w = (wDp * f).toInt().coerceAtLeast(10)
        val h = (hDp * f).toInt().coerceAtLeast(10)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        paint(context, Canvas(bmp), w.toFloat(), h.toFloat(), f, data, p)
        return bmp
    }
}

// ── Today ────────────────────────────────────────────────────────────────────

/** Plays of today on the main colour, with the seven last days as bars (today full colour). */
open class CardTodayWidgetProvider : CardWidgetProvider() {
    override val previewDp = 160 to 160

    // The cover of the last song in the corner
    override fun images(data: SharedPreferences): List<String> = CardKit.photos(data, "track_art")

    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, this::class.java, today = true, done = done)

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = CardKit.accentBg(p)
        val fg = CardKit.onColor(bg)
        val r = RectF(0f, 0f, w, h)
        CardKit.card(c, r, bg, 32 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 16 * f
        val avail = w - 2 * pad
        var y = pad
        val tall = h > 120 * f
        if (tall) {
            CardKit.cornerPhoto(context, c, images(data).firstOrNull(), pad, y - 2 * f, 28 * f, fg)
            y += 30 * f
        }
        CardKit.text(c, context.getString(R.string.widget_card_today), pad, y + 13 * f, 13 * f, CardKit.alpha(fg, 0.8f), medium, avail)
        y += 18 * f
        val size = CardKit.number(c, CardKit.fmt(CardKit.today(data).toLong()), pad, y + min(34 * f, h * 0.26f), min(34 * f, h * 0.26f), 12 * f, fg, bold, avail)
        y += size + 10 * f
        val letters = h > 150 * f
        val bottom = h - pad - if (letters) 14 * f else 0f
        if (bottom - y >= 14 * f) {
            val values = CardKit.week(data)
            CardKit.bars(c, RectF(pad, y, w - pad, bottom), values, 6, fg, 5 * f)
            if (letters) {
                val ls = CardKit.dayLetters()
                val bw = (avail - 5 * f * 6) / 7f
                for (i in 0 until 7) {
                    CardKit.text(c, ls[i], pad + i * (bw + 5 * f) + bw / 2f, h - pad, 10 * f, CardKit.alpha(fg, if (i == 6) 1f else 0.7f), if (i == 6) bold else medium, bw + 5 * f, Paint.Align.CENTER)
                }
            }
        }
    }
}

// ── Streak ───────────────────────────────────────────────────────────────────

/** Days in a row in a big Material cookie, with the last seven days as dots. */
open class CardStreakWidgetProvider : CardWidgetProvider() {
    override val previewDp = 180 to 120

    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, this::class.java, today = true, done = done)

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = CardKit.tertiaryBg(p)
        val fg = CardKit.onColor(bg)
        CardKit.card(c, RectF(0f, 0f, w, h), bg, 28 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 14 * f
        val streak = CardKit.streak(data)
        val shapeColor = p.tertiary
        val onShape = CardKit.onColor(shapeColor)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val wide = w >= 150 * f && w > h * 1.15f
        if (wide) {
            val s = min(h - 2 * pad, w * 0.42f)
            val cx = pad + s / 2f
            val cy = h / 2f
            paint.color = shapeColor
            c.drawPath(CardKit.cookie9(cx, cy, s), paint)
            CardKit.number(c, CardKit.fmt(streak.toLong()), cx, cy + s * 0.16f, s * 0.42f, 10 * f, onShape, bold, s * 0.7f, Paint.Align.CENTER)
            val x = pad + s + 12 * f
            val room = w - pad - x
            CardKit.text(c, context.getString(R.string.widget_card_streak), x, cy - 10 * f, 15 * f, fg, bold, room)
            // Seven dots: a day with plays is filled
            val week = CardKit.week(data)
            val dot = min(12 * f, (room - 6 * 4 * f) / 7f)
            for (i in 0 until 7) {
                paint.color = if (week[i] > 0) shapeColor else CardKit.alpha(fg, 0.2f)
                val dx = x + i * (dot + 4 * f) + dot / 2f
                c.drawCircle(dx, cy + 14 * f, dot / 2f, paint)
            }
        } else {
            val labelH = if (h > 110 * f) 22 * f else 0f
            val s = min(w - 2 * pad, h - 2 * pad - labelH)
            val cx = w / 2f
            val cy = pad + s / 2f
            paint.color = shapeColor
            c.drawPath(CardKit.cookie9(cx, cy, s), paint)
            CardKit.number(c, CardKit.fmt(streak.toLong()), cx, cy + s * 0.16f, s * 0.42f, 10 * f, onShape, bold, s * 0.7f, Paint.Align.CENTER)
            if (labelH > 0f) CardKit.text(c, context.getString(R.string.widget_card_streak), cx, h - pad, 12 * f, fg, medium, w - 2 * pad, Paint.Align.CENTER)
        }
    }
}

// ── Now playing ──────────────────────────────────────────────────────────────

/** The song playing (or the last one) with its cover in a Material cookie. */
class CardNowPlayingWidgetProvider : CardWidgetProvider() {
    override val previewDp = 260 to 110

    override fun refresh(context: Context, done: (Boolean) -> Unit) {
        WidgetRefresher.refresh(context, this::class.java, track = true) { changed ->
            // The cover comes from the network: fetched once per song, then the card is drawn again
            val url = WidgetStore.data(context).getString("track_art", "") ?: ""
            if (url.isNotEmpty() && url != ArtMemory.url) {
                thread {
                    val bmp = WidgetImageLoader.fetch(url, maxPx = 320, cornerFraction = 0f)
                    if (bmp != null) {
                        ArtMemory.url = url
                        ArtMemory.bitmap = bmp
                    }
                    done(bmp != null || changed)
                }
            } else {
                done(changed)
            }
        }
    }

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = CardKit.secondaryBg(p)
        val fg = CardKit.onColor(bg)
        CardKit.card(c, RectF(0f, 0f, w, h), bg, 28 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 14 * f
        val name = data.getString("track_name", "") ?: ""
        val artist = data.getString("artist_name", "") ?: ""
        val playing = data.getBoolean("is_playing", false)
        val url = data.getString("track_art", "") ?: ""
        val s = min(h - 2 * pad, w * 0.42f)
        val cx = pad + s / 2f
        val cy = h / 2f
        val shape = CardKit.cookie9(cx, cy, s)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val art = if (url.isNotEmpty() && url == ArtMemory.url) ArtMemory.bitmap else null
        if (art != null) {
            // One clip only: the Material shape itself (no rounded square inside it)
            c.save()
            c.clipPath(shape)
            c.drawBitmap(art, null, RectF(cx - s / 2f, cy - s / 2f, cx + s / 2f, cy + s / 2f), paint)
            c.restore()
        } else {
            paint.color = p.secondary
            c.drawPath(shape, paint)
            CardKit.logo(context, c, cx - s * 0.32f, cy - s * 0.32f, s * 0.64f, CardKit.onColor(p.secondary))
        }
        val x = pad + s + 12 * f
        val room = w - pad - x
        if (room < 30 * f) return
        if (name.isEmpty()) {
            CardKit.text(c, context.getString(R.string.widget_no_scrobble), x, cy + 5 * f, 14 * f, fg, bold, room)
            return
        }
        // Status chip
        val chip = context.getString(if (playing) R.string.widget_card_now else R.string.widget_card_last)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.typeface = bold
        tp.textSize = 10.5f * f
        val chipW = min(room, tp.measureText(chip) + 20 * f + if (playing) 14 * f else 0f)
        val chipTop = cy - 34 * f
        val chipBg = if (playing) p.accent else CardKit.alpha(fg, 0.12f)
        val chipFg = if (playing) CardKit.onColor(p.accent) else fg
        CardKit.card(c, RectF(x, chipTop, x + chipW, chipTop + 20 * f), chipBg, 10 * f)
        var tx = x + 10 * f
        if (playing) {
            // Three little equaliser bars
            val bp = Paint(Paint.ANTI_ALIAS_FLAG)
            bp.color = chipFg
            val hs = floatArrayOf(0.5f, 1f, 0.7f)
            for (i in 0 until 3) {
                val bh = 9 * f * hs[i]
                val bx = tx + i * 3.5f * f
                c.drawRoundRect(RectF(bx, chipTop + 10 * f + 4.5f * f - bh, bx + 2.2f * f, chipTop + 14.5f * f), 1.1f * f, 1.1f * f, bp)
            }
            tx += 14 * f
        }
        CardKit.text(c, chip, tx, chipTop + 14 * f, 10.5f * f, chipFg, bold, chipW - (tx - x) - 6 * f)
        CardKit.text(c, name, x, cy + 8 * f, min(17 * f, h * 0.17f), fg, bold, room)
        CardKit.text(c, artist, x, cy + 26 * f, 13 * f, CardKit.alpha(fg, 0.75f), medium, room)
    }
}

/** Cover of the current song, kept in memory between two draws. */
internal object ArtMemory {
    @Volatile var url: String = ""
    @Volatile var bitmap: Bitmap? = null
}

// ── Top artist of the week ───────────────────────────────────────────────────

/** Most played artist of the last seven days: their initial in a Material clover, name and plays. */
open class CardTopArtistWidgetProvider : CardWidgetProvider() {
    override val previewDp = 220 to 110

    override fun images(data: SharedPreferences): List<String> = CardKit.photos(data, "top_artist_img")

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = CardKit.containerBg(p)
        val fg = p.onChip
        CardKit.card(c, RectF(0f, 0f, w, h), bg, 28 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 14 * f
        val name = (data.getString("top_artist_week", "") ?: "").takeIf { it.isNotBlank() && it != "—" }
        val plays = data.getString("top_artist_plays", "") ?: ""
        val s = min(h - 2 * pad, w * 0.40f)
        val cx = pad + s / 2f
        val cy = h / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val clover = CardKit.clover4(cx, cy, s)
        // The artist photo inside the clover, or their initial when there is no photo
        val photo = images(data).firstOrNull()?.let { WidgetArt.cached(context, it) }
        if (name != null && photo != null) {
            WidgetArt.drawIn(c, clover, RectF(cx - s / 2f, cy - s / 2f, cx + s / 2f, cy + s / 2f), photo)
        } else {
            paint.color = p.accent
            c.drawPath(clover, paint)
            val initial = name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "♪"
            CardKit.number(c, initial, cx, cy + s * 0.15f, s * 0.42f, 10 * f, CardKit.onColor(p.accent), bold, s * 0.6f, Paint.Align.CENTER)
        }
        val x = pad + s + 12 * f
        val room = w - pad - x
        if (room < 30 * f) return
        CardKit.text(c, context.getString(R.string.widget_card_top), x, cy - 14 * f, 11.5f * f, CardKit.alpha(fg, 0.75f), medium, room)
        CardKit.text(c, name ?: context.getString(R.string.widget_no_scrobble), x, cy + 6 * f, min(18 * f, h * 0.18f), fg, bold, room)
        if (plays.isNotEmpty()) CardKit.text(c, context.getString(R.string.widget_card_plays, plays), x, cy + 24 * f, 12 * f, CardKit.alpha(fg, 0.75f), medium, room)
    }
}

// ── Counters ─────────────────────────────────────────────────────────────────

/** Four counters in four Material cards: total, this week, loved, today. Fewer cards when small. */
class CardCountersWidgetProvider : CardWidgetProvider() {
    override val previewDp = 250 to 180

    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, this::class.java, total = true, loved = true, weekly = true, today = true, done = done)

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val gap = 8 * f
        fun n(k: String) = data.getString(k, "0")?.toLongOrNull() ?: 0L
        class Tile(val label: String, val value: Long, val bg: Int, val shape: Int)
        val all = listOf(
            Tile(context.getString(R.string.widget_card_total), n("total_scrobbles"), CardKit.accentBg(p), 0),
            Tile(context.getString(R.string.widget_card_week), n("weekly_scrobbles"), CardKit.tertiaryBg(p), 1),
            Tile(context.getString(R.string.widget_card_loved), n("loved_count"), CardKit.secondaryBg(p), 2),
            Tile(context.getString(R.string.widget_card_today), CardKit.today(data).toLong(), CardKit.containerBg(p), 3),
        )
        val cols = if (w >= 150 * f) 2 else 1
        val rows = if (h >= 130 * f) 2 else 1
        val tiles = all.take(cols * rows)
        val tw = (w - gap * (cols - 1)) / cols
        val th = (h - gap * (rows - 1)) / rows
        tiles.forEachIndexed { i, t ->
            val x = (i % cols) * (tw + gap)
            val y = (i / cols) * (th + gap)
            val r = RectF(x, y, x + tw, y + th)
            CardKit.card(c, r, t.bg, 24 * f)
            val fg = if (t.shape == 3) p.onChip else CardKit.onColor(t.bg)
            val pad = 10 * f
            // A Material shape in the corner holding a second value of the tile
            val gs = minOf(th * 0.52f, tw * 0.42f, 56 * f)
            val gx = r.right - pad - gs / 2f
            val gy = r.top + pad + gs / 2f
            val (extra, caption) = CardKit.tileExtra(context, data, t.shape)
            CardKit.badge(c, CardKit.tileShape(t.shape, gx, gy, gs), gx, gy, gs, CardKit.alpha(fg, 0.92f), extra, caption, bold, medium, f)
            CardKit.text(c, t.label, r.left + pad + 2 * f, r.top + pad + 13 * f, 11.5f * f, CardKit.alpha(fg, 0.8f), medium, tw - 2 * pad - gs - 6 * f)
            // The number goes under the shape when there is room, else beside it
            val numSize = min(26 * f, th * 0.34f)
            val clear = r.bottom - pad - numSize > r.top + pad + gs
            CardKit.number(c, CardKit.fmt(t.value), r.left + pad + 2 * f, r.bottom - pad, numSize, 10 * f, fg, bold, if (clear) tw - 2 * pad else tw - 2 * pad - gs - 6 * f)
        }
    }
}

/** One counter alone, as one tile of the counters card: label, big number and a small Material shape. */
abstract class CardTileWidgetProvider : CardWidgetProvider() {
    override val previewDp = 140 to 140

    // The profile picture in the corner
    override fun images(data: SharedPreferences): List<String> = CardKit.photos(data, "avatar_url")
    protected abstract val valueKey: String
    protected abstract val labelRes: Int
    /** 0 main colour, 1 tertiary, 2 secondary, 3 container. */
    protected abstract val tone: Int

    override fun paint(context: Context, c: Canvas, w: Float, h: Float, f: Float, data: SharedPreferences, p: WidgetPalette) {
        val bg = when (tone) {
            0 -> CardKit.accentBg(p)
            1 -> CardKit.tertiaryBg(p)
            2 -> CardKit.secondaryBg(p)
            else -> CardKit.containerBg(p)
        }
        val fg = if (tone == 3) p.onChip else CardKit.onColor(bg)
        CardKit.card(c, RectF(0f, 0f, w, h), bg, 28 * f)
        val bold = CardKit.font(context, true)
        val medium = CardKit.font(context, false)
        val pad = 12 * f
        // A Material shape in the corner holding a second value of the tile
        val gs = minOf(h * 0.48f, w * 0.46f, 68 * f)
        val gx = w - pad - gs / 2f
        val gy = pad + gs / 2f
        val (extra, caption) = CardKit.tileExtra(context, data, tone)
        CardKit.badge(c, CardKit.tileShape(tone, gx, gy, gs), gx, gy, gs, CardKit.alpha(fg, 0.92f), extra, caption, bold, medium, f)
        if (h > 90 * f && w - gs - 2 * pad > 34 * f) CardKit.cornerPhoto(context, c, images(data).firstOrNull(), pad, pad, 26 * f, fg)
        val value = data.getString(valueKey, "0")?.toLongOrNull() ?: 0L
        val numSize = min(30 * f, h * 0.3f)
        val base = h - pad - if (h > 80 * f) 18 * f else 0f
        // The number goes under the shape when there is room, else beside it
        val clear = base - numSize > pad + gs
        CardKit.number(c, CardKit.fmt(value), pad, base, numSize, 10 * f, fg, bold, if (clear) w - 2 * pad else w - 2 * pad - gs - 6 * f)
        if (h > 80 * f) CardKit.text(c, context.getString(labelRes), pad, h - pad, 12 * f, CardKit.alpha(fg, 0.8f), medium, w - 2 * pad)
    }
}

/** Every card and overview widget, for the redraws, the picker previews and the in-app gallery. */
internal object CardWidgets {
    val all: List<Class<out AppWidgetProvider>> = listOf(
        ScrobbleCountWidgetProvider::class.java,
        LovedCountWidgetProvider::class.java,
        WeeklyScrobblesWidgetProvider::class.java,
        TodayWidgetProvider::class.java,
        StreakWidgetProvider::class.java,
        TopArtistWidgetProvider::class.java,
        CardNowPlayingWidgetProvider::class.java,
        CardCountersWidgetProvider::class.java,
        RecapWidgetProvider::class.java,
        HeatmapWidgetProvider::class.java,
        WeekChartWidgetProvider::class.java,
    )

    fun instance(cls: Class<*>): CardWidgetProvider? = try {
        cls.getDeclaredConstructor().newInstance() as? CardWidgetProvider
    } catch (_: Throwable) {
        null
    }

    /**
     * Android 15 and later: the widget picker shows a real preview drawn with the person's own data and
     * colours. The system allows only a few calls an hour: done at most every 6 hours.
     */
    fun publishPreviews(context: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val data = WidgetStore.data(context)
        val now = System.currentTimeMillis()
        if (now - data.getLong("preview_at", 0L) < 6 * 3600_000L) return
        if ((data.getString("username", "") ?: "").isEmpty()) return
        data.edit().putLong("preview_at", now).apply()
        thread {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val palette = WidgetTheme.resolve(context, data)
                for (cls in all) {
                    val w = instance(cls) ?: continue
                    val (pw, ph) = w.previewDp
                    val views = RemoteViews(context.packageName, R.layout.widget_overview)
                    views.setImageViewBitmap(R.id.ov_img, w.render(context, data, palette, pw, ph))
                    try {
                        if (Build.VERSION.SDK_INT >= 35) {
                            manager.setWidgetPreview(ComponentName(context, cls), AppWidgetProviderInfoCompat.HOME, views)
                        }
                    } catch (_: Throwable) {
                        // Rate limited or refused: the static preview stays
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }
}

internal object AppWidgetProviderInfoCompat {
    const val HOME = android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
}
