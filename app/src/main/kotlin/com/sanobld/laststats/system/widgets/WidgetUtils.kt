package com.sanobld.laststats.system.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import com.sanobld.laststats.MainActivity
import com.sanobld.laststats.system.WidgetHost
import com.sanobld.laststats.system.WidgetNames
import com.sanobld.laststats.system.WidgetInfo
import com.sanobld.laststats.R

/** Where the values for the widgets are kept. The app writes them, the widgets read them. */
object WidgetStore {
    private const val FILE = "laststats_widgets"

    fun data(context: Context): SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/** Small helpers shared by every home screen widget. */
object WidgetUtils {
    /** Opens the app when the person taps the widget. */
    fun setOpenAppIntent(context: Context, views: RemoteViews, viewId: Int) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val pending = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(viewId, pending)
    }

    /**
     * A widget that follows its size. Android 12 and later picks the layout itself while the widget is
     * resized: only the number, then a pill, then the full card. Older versions get the full layout.
     */
    fun responsiveViews(tiny: RemoteViews, pill: RemoteViews, full: RemoteViews): RemoteViews =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews(
                mapOf(
                    SizeF(40f, 40f) to tiny,
                    SizeF(110f, 40f) to pill,
                    SizeF(130f, 130f) to full,
                ),
            )
        } else {
            full
        }

    /** Provider classes by the names the shared code uses. */
    fun providerClass(name: String): Class<*>? = when (name) {
        WidgetNames.SCROBBLES -> ScrobbleCountWidgetProvider::class.java
        WidgetNames.LOVED -> LovedCountWidgetProvider::class.java
        WidgetNames.WEEKLY -> WeeklyScrobblesWidgetProvider::class.java
        WidgetNames.RECAP -> RecapWidgetProvider::class.java
        WidgetNames.HEATMAP -> HeatmapWidgetProvider::class.java
        WidgetNames.OVERVIEW -> OverviewWidgetProvider::class.java
        WidgetNames.OV_PLAYS -> OverviewPlaysWidgetProvider::class.java
        WidgetNames.OV_TOP -> OverviewTopWidgetProvider::class.java
        WidgetNames.TODAY -> TodayWidgetProvider::class.java
        WidgetNames.STREAK -> StreakWidgetProvider::class.java
        WidgetNames.TOP_ARTIST -> TopArtistWidgetProvider::class.java
        WidgetNames.WEEK_CHART -> WeekChartWidgetProvider::class.java
        WidgetNames.CARD_NOW -> CardNowPlayingWidgetProvider::class.java
        WidgetNames.CARD_COUNTERS -> CardCountersWidgetProvider::class.java
        WidgetNames.HOUR_WEEK -> HourWeekWidgetProvider::class.java
        else -> null
    }
}

/** What the shared code uses to send values to the widgets and to ask for a redraw. */
class AndroidWidgets(private val context: Context) : WidgetHost {
    override val supported: Boolean = true

    override fun save(values: Map<String, Any>) {
        val edit = WidgetStore.data(context).edit()
        for ((k, v) in values) {
            when (v) {
                is String -> edit.putString(k, v)
                is Boolean -> edit.putBoolean(k, v)
                is Long -> edit.putLong(k, v)
                is Int -> edit.putLong(k, v.toLong())
                else -> edit.putString(k, v.toString())
            }
        }
        edit.apply()
    }

    override fun update(providers: List<String>) {
        try {
            val manager = AppWidgetManager.getInstance(context)
            for (name in providers) {
                val cls = WidgetUtils.providerClass(name) ?: continue
                val ids = manager.getAppWidgetIds(ComponentName(context, cls))
                if (ids.isEmpty()) continue
                context.sendBroadcast(
                    Intent(context, cls)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                )
            }
        } catch (_: Throwable) {
        }
        // Android 15+: the picker shows the widgets with the person's real data (throttled inside)
        CardWidgets.publishPreviews(context)
    }

    override fun anyPlaced(): Boolean = try {
        val manager = AppWidgetManager.getInstance(context)
        WidgetNames.all.any { name ->
            val cls = WidgetUtils.providerClass(name)
            cls != null && manager.getAppWidgetIds(ComponentName(context, cls)).isNotEmpty()
        }
    } catch (_: Throwable) {
        true
    }

    override val canPin: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && try {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        } catch (_: Throwable) {
            false
        }

    override fun pin(name: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val cls = WidgetUtils.providerClass(name) ?: return false
        return try {
            AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, cls), null, null)
        } catch (_: Throwable) {
            false
        }
    }

    override fun gallery(): List<WidgetInfo> {
        val manager = try { AppWidgetManager.getInstance(context) } catch (_: Throwable) { null }
        fun count(name: String): Int = try {
            val cls = WidgetUtils.providerClass(name) ?: return 0
            manager?.getAppWidgetIds(ComponentName(context, cls))?.size ?: 0
        } catch (_: Throwable) {
            0
        }
        fun s(id: Int) = context.getString(id)
        return listOf(
            WidgetInfo(WidgetNames.OVERVIEW, s(R.string.widget_label_overview), s(R.string.widget_desc_overview), 300, 150, count(WidgetNames.OVERVIEW)),
            WidgetInfo(WidgetNames.CARD_COUNTERS, s(R.string.widget_label_counters), s(R.string.widget_desc_counters), 250, 180, count(WidgetNames.CARD_COUNTERS)),
            WidgetInfo(WidgetNames.HOUR_WEEK, s(R.string.widget_label_hour_week), s(R.string.widget_desc_hour_week), 300, 180, count(WidgetNames.HOUR_WEEK)),
            WidgetInfo(WidgetNames.CARD_NOW, s(R.string.widget_label_now_card), s(R.string.widget_desc_now_card), 260, 110, count(WidgetNames.CARD_NOW)),
            WidgetInfo(WidgetNames.TODAY, s(R.string.widget_label_today), s(R.string.widget_desc_today_card), 160, 160, count(WidgetNames.TODAY)),
            WidgetInfo(WidgetNames.STREAK, s(R.string.widget_label_streak), s(R.string.widget_desc_streak), 180, 120, count(WidgetNames.STREAK)),
            WidgetInfo(WidgetNames.TOP_ARTIST, s(R.string.widget_label_top_artist), s(R.string.widget_desc_top_artist), 220, 110, count(WidgetNames.TOP_ARTIST)),
            WidgetInfo(WidgetNames.SCROBBLES, s(R.string.widget_label_scrobbles), s(R.string.widget_desc_scrobbles), 140, 140, count(WidgetNames.SCROBBLES)),
            WidgetInfo(WidgetNames.WEEKLY, s(R.string.widget_label_weekly), s(R.string.widget_desc_weekly), 140, 140, count(WidgetNames.WEEKLY)),
            WidgetInfo(WidgetNames.LOVED, s(R.string.widget_label_loved), s(R.string.widget_desc_loved), 140, 140, count(WidgetNames.LOVED)),
            WidgetInfo(WidgetNames.OV_PLAYS, s(R.string.widget_label_overview_plays), s(R.string.widget_desc_overview_plays), 160, 160, count(WidgetNames.OV_PLAYS)),
            WidgetInfo(WidgetNames.OV_TOP, s(R.string.widget_label_overview_top), s(R.string.widget_desc_overview_top), 180, 110, count(WidgetNames.OV_TOP)),
        )
    }

    override fun preview(name: String, wDp: Int, hDp: Int): ByteArray? = try {
        val data = WidgetStore.data(context)
        val palette = WidgetTheme.resolve(context, data)
        val cls = WidgetUtils.providerClass(name)
        val bmp = when {
            cls == null -> null
            CardWidgetProvider::class.java.isAssignableFrom(cls) -> CardWidgets.instance(cls)?.render(context, data, palette, wDp, hDp)
            OverviewWidgetProvider::class.java.isAssignableFrom(cls) ->
                (cls.getDeclaredConstructor().newInstance() as OverviewWidgetProvider).renderFor(context, data, palette, wDp, hDp)
            else -> null
        }
        bmp?.let {
            val out = java.io.ByteArrayOutputStream()
            it.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    } catch (_: Throwable) {
        null
    }
}
