package com.sanobld.laststats.system.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import com.sanobld.laststats.R

/**
 * Base for the three counter widgets. Size responsive: tiny (the number), pill (icon and number),
 * full (icon, number and label). The subclasses only say which value they show.
 */
abstract class CountWidgetProvider : AppWidgetProvider() {
    protected abstract val valueKey: String
    protected abstract val tinyLayout: Int
    protected abstract val pillLayout: Int
    protected abstract val fullLayout: Int
    protected abstract fun label(context: Context, username: String): String
    protected abstract fun refresh(context: Context, done: (Boolean) -> Unit)

    /** The value shown. Overridden where a saved value can go out of date (a new day). */
    protected open fun value(data: android.content.SharedPreferences): String = data.getString(valueKey, "0") ?: "0"

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        draw(context, manager, ids)
        // Ask Last.fm for a fresh value, then redraw only if something changed.
        val pending = try { goAsync() } catch (_: Throwable) { null }
        refresh(context) { changed ->
            try {
                if (changed) draw(context, manager, ids)
            } finally {
                pending?.finish()
            }
        }
    }

    // Resizing: redraw so the card background matches the new size and keeps round corners.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        draw(context, manager, intArrayOf(id))
    }

    private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val data = WidgetStore.data(context)
        val value = value(data)
        val username = data.getString("username", "") ?: ""
        val palette = WidgetTheme.resolve(context, data)

        for (id in ids) {
            val tiny = RemoteViews(context.packageName, tinyLayout)
            WidgetBackground.apply(context, manager, id, tiny, palette)
            tiny.setTextViewText(R.id.widget_value, value)
            tiny.setTextColor(R.id.widget_value, palette.text)
            WidgetUtils.setOpenAppIntent(context, tiny, R.id.widget_root)

            val pill = RemoteViews(context.packageName, pillLayout)
            WidgetBackground.apply(context, manager, id, pill, palette)
            pill.setTextViewText(R.id.widget_value, value)
            pill.setTextColor(R.id.widget_value, palette.text)
            WidgetUtils.setOpenAppIntent(context, pill, R.id.widget_root)

            val full = RemoteViews(context.packageName, fullLayout)
            WidgetBackground.apply(context, manager, id, full, palette)
            full.setTextViewText(R.id.widget_value, value)
            full.setTextColor(R.id.widget_value, palette.text)
            full.setTextViewText(R.id.widget_label, label(context, username))
            full.setTextColor(R.id.widget_label, palette.accent)
            WidgetUtils.setOpenAppIntent(context, full, R.id.widget_root)

            manager.updateAppWidget(id, WidgetUtils.responsiveViews(tiny, pill, full))
        }
    }
}

/** Total number of scrobbles, as a card in the main colour. */
class ScrobbleCountWidgetProvider : CardTileWidgetProvider() {
    override val valueKey = "total_scrobbles"
    override val labelRes = R.string.widget_card_total
    override val tone = 0
    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, ScrobbleCountWidgetProvider::class.java, total = true, done = done)
}

/** Number of loved tracks, as a card in the secondary colour. */
class LovedCountWidgetProvider : CardTileWidgetProvider() {
    override val valueKey = "loved_count"
    override val labelRes = R.string.widget_card_loved
    override val tone = 2
    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, LovedCountWidgetProvider::class.java, loved = true, done = done)
}

/** Scrobbles of the last seven days, as a card in the tertiary colour. */
class WeeklyScrobblesWidgetProvider : CardTileWidgetProvider() {
    override val valueKey = "weekly_scrobbles"
    override val labelRes = R.string.widget_card_week
    override val tone = 1
    override fun refresh(context: Context, done: (Boolean) -> Unit) =
        WidgetRefresher.refresh(context, WeeklyScrobblesWidgetProvider::class.java, weekly = true, done = done)
}
