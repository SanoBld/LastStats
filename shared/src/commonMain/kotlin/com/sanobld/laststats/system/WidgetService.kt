package com.sanobld.laststats.system

import com.sanobld.laststats.core.LocalClock
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.ui.theme.accentFromString
import com.sanobld.laststats.ui.theme.buildAppScheme
import com.sanobld.laststats.ui.theme.isNightByHour
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Sends the Last.fm data and the app colours to the home screen widgets.
 * Keep it simple: fetch, save the values, ask the system to redraw each widget.
 */
object WidgetService {
    private val host: WidgetHost get() = SystemHost.widgets

    private var lastFull = 0L
    private var lastNowPlaying = ""
    private var lastHeat = ""

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    /**
     * Fetches fresh data and redraws every widget on the home screen.
     * [force] false: skipped when it already ran in the last 2 minutes (saves battery).
     * [themeOnly] true: only the colours are sent (no network).
     * [background] true: nothing is downloaded when no widget is on the home screen.
     */
    suspend fun updateAll(force: Boolean = true, themeOnly: Boolean = false, background: Boolean = false) {
        if (!host.supported) return
        val t = nowMs()
        if (!themeOnly) {
            if (!force && t - lastFull < 120_000) return
            lastFull = t
        }
        try {
            val container = AppContainer.instance
            val settings = container.settings
            val username = settings.get(Prefs.username)
            val apiKey = settings.get(Prefs.apiKey)
            if (username.isEmpty() || apiKey.isEmpty()) return // not signed in

            val values = LinkedHashMap<String, Any>()
            val accentLight = settings.get(Prefs.accent)
            val accentDark = if (settings.contains(Prefs.accentDark)) settings.get(Prefs.accentDark) else accentLight
            values["theme_style"] = "default"
            values["theme_mode"] = settings.get(Prefs.theme)
            values["accent_light"] = accentLight
            values["accent_dark"] = accentDark
            values["api_key"] = apiKey // for the refresh that runs without the app
            values["widget_tint"] = settings.get(Prefs.widgetTint)
            values["use_dynamic_color"] = settings.get(Prefs.useDynamicColor)
            values["widget_bg"] = settings.get(Prefs.widgetBg)
            values["widget_images"] = settings.get(Prefs.widgetImages)
            values["username"] = username
            values.putAll(schemeValues())
            host.save(values)
            // Colours changed: redraw right away, before any network call.
            host.update(WidgetNames.all)
            if (themeOnly) return
            if (background && !host.anyPlaced()) return

            val api = LastFmService(apiKey = apiKey, username = username)
            val data = LinkedHashMap<String, Any>()
            data["username"] = username
            // The native refresher must not ask Last.fm in ListenBrainz mode.
            data["lb_mode"] = DataSource.lb

            try {
                val user = api.getUserInfo()
                if (user != null) {
                    // Imported files and the other service count too
                    com.sanobld.laststats.data.local.ScrobblesStore.init()
                    data["total_scrobbles"] = com.sanobld.laststats.data.repository.ScrobblesRepository.displayTotal(user.playCount).toString()
                    data["avatar_url"] = user.image.real
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }

            try {
                val last = api.getRecentTracks(limit = 1).tracks.firstOrNull()
                if (last != null) {
                    var art = last.image.real
                    // Last.fm often has no cover: use the same sources as the app.
                    if (art.isEmpty() && last.name.isNotEmpty()) art = resolveArt(last.name, last.artist)
                    data["track_name"] = last.name
                    data["artist_name"] = last.artist
                    data["track_art"] = art
                    data["is_playing"] = last.nowPlaying
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }

            try {
                data["loved_count"] = api.getLovedTracksCount().toString()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }

            try {
                val nowSec = t / 1000
                val week = api.getRecentTracks(limit = 1, from = nowSec - 7 * 24 * 3600, to = nowSec)
                val local = if (com.sanobld.laststats.data.repository.ScrobblesRepository.localIsRicher()) {
                    com.sanobld.laststats.data.repository.ScrobblesRepository.playsBetween(nowSec - 7 * 24 * 3600, nowSec + 1).size.toLong()
                } else {
                    0L
                }
                data["weekly_scrobbles"] = maxOf(week.total.toLong(), local).toString()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }

            val overview = overviewValues()
            data.putAll(overview)
            if (settings.get(Prefs.widgetImages)) data.putAll(artistImages(overview))
            data["updated_at"] = t.toString()
            host.save(data)
            host.update(WidgetNames.all)
            // Calendar, streak and today come from the history on the device too, so these widgets have
            // their data even when the calendar of the dashboard is hidden
            localDays()?.let { pushHeatmap(it) }
            pushHourWeek()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Widgets are best effort: they never crash the caller.
        }
    }

    /**
     * Data of the overview widget, from the history saved on the device (no network): plays of
     * this year and per month, the three top artists of the year, and the labels in the app language.
     */
    private suspend fun overviewValues(): Map<String, Any> = try {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val tz = TimeZone.currentSystemDefault()
            val now = Clock.System.now()
            val year = now.toLocalDateTime(tz).year
            val startTs = kotlinx.datetime.LocalDateTime(year, 1, 1, 0, 0).toInstant(tz).epochSeconds
            val records = com.sanobld.laststats.data.repository.ScrobblesRepository.playsBetween(startTs, now.epochSeconds + 1)
            val months = IntArray(12)
            val artists = HashMap<String, Int>()
            val names = HashMap<String, String>()
            val clock = LocalClock(tz)
            for (s in records) {
                val m = clock.date(s.ts).monthNumber
                months[m - 1]++
                val k = s.artist.trim().lowercase()
                if (k.isEmpty()) continue
                artists[k] = (artists[k] ?: 0) + 1
                names.getOrPut(k) { s.artist.trim() }
            }
            val weekAgo = now.epochSeconds - 7 * 24 * 3600
            val weekArtists = HashMap<String, Int>()
            for (s in records) {
                if (s.ts < weekAgo) continue
                val k = s.artist.trim().lowercase()
                if (k.isNotEmpty()) weekArtists[k] = (weekArtists[k] ?: 0) + 1
            }
            val topWeek = weekArtists.entries.maxByOrNull { it.value }
            val topEntries = artists.entries.sortedByDescending { it.value }.take(3)
            val top = topEntries.map { names[it.key].orEmpty().replace("|", "/") }
            mapOf(
                "top_artist_week" to (topWeek?.let { names[it.key].orEmpty() } ?: "—"),
                "top_artist_plays" to (topWeek?.value?.toString() ?: ""),
                "ov_year" to "$year",
                "ov_total" to records.size.toString(),
                "ov_months" to months.joinToString(","),
                "ov_month_now" to now.toLocalDateTime(tz).monthNumber.toString(),
                "ov_top" to top.joinToString("|"),
                "ov_top_plays" to topEntries.joinToString("|") { it.value.toString() },
                "ov_l_plays" to com.sanobld.laststats.core.tx("su_demo_plays"),
                "ov_l_top" to com.sanobld.laststats.core.tx("su_demo_top"),
                "ov_l_cal" to com.sanobld.laststats.core.tx("su_demo_calendar"),
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    /** Daily plays of the last 53 weeks from the saved history, or null when there is none yet. */
    private var lastHourWeek = ""

    /**
     * Plays by weekday and hour over the last 12 months (the "your week, hour by hour" chart), for its widget:
     * 168 numbers, Monday 0 h first. From the history on the device, no network. Skipped when nothing changed.
     */
    suspend fun pushHourWeek() {
        if (!host.supported) return
        try {
            val grid = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val store = com.sanobld.laststats.data.local.ScrobblesStore
                if (store.getMeta() == null) return@withContext null
                val now = Clock.System.now().epochSeconds
                com.sanobld.laststats.domain.InsightsEngine.hourWeekGrid(
                    com.sanobld.laststats.data.repository.ScrobblesRepository.playsBetween(now - 365L * 86_400L, now + 1), TimeZone.currentSystemDefault(),
                )
            } ?: return
            if (grid.all { it == 0 }) return
            val csv = grid.joinToString(",")
            if (csv == lastHourWeek) return
            lastHourWeek = csv
            host.save(mapOf("hour_week" to csv))
            host.update(listOf(WidgetNames.HOUR_WEEK))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private suspend fun localDays(): Map<String, Int>? = try {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val store = com.sanobld.laststats.data.local.ScrobblesStore
            if (store.getMeta() == null) return@withContext null
            val tz = TimeZone.currentSystemDefault()
            val now = Clock.System.now().epochSeconds
            val out = HashMap<String, Int>()
            val clock = LocalClock(tz)
            for (r in com.sanobld.laststats.data.repository.ScrobblesRepository.playsBetween(now - 371L * 86_400L, now + 1)) {
                val k = clock.date(r.ts).toString()
                out[k] = (out[k] ?: 0) + 1
            }
            out.ifEmpty { null }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /**
     * Photos of the top artists of the year and of the artist of the week, from the same sources
     * as the app, so a widget shows the same picture as the rankings.
     */
    private suspend fun artistImages(overview: Map<String, Any>): Map<String, Any> {
        val out = LinkedHashMap<String, Any>()
        suspend fun photo(name: String): String = if (name.isBlank() || name == "—") "" else try {
            ImageService.resolveArtist(name)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
        val top = (overview["ov_top"] as? String).orEmpty().split('|').filter { it.isNotBlank() }
        if (top.isNotEmpty()) out["ov_top_img"] = top.map { photo(it).replace("|", "%7C") }.joinToString("|")
        (overview["top_artist_week"] as? String)?.let { out["top_artist_img"] = photo(it) }
        return out
    }

    private suspend fun resolveArt(track: String, artist: String): String = try {
        ImageService.resolveTrack(track, artist)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ""
    }

    /**
     * The same colours the app builds (accent, day and night accent, harmony, OLED), so the widgets
     * look like the app and the share images.
     */
    private fun schemeValues(): Map<String, Any> {
        val out = LinkedHashMap<String, Any>()
        try {
            val container = AppContainer.instance
            val settings = container.settings
            val harmony = settings.get(Prefs.colorHarmony)
            var accent = accentFromString(settings.get(Prefs.accent))
            var accentDark = if (settings.contains(Prefs.accentDark)) accentFromString(settings.get(Prefs.accentDark)) else accent
            // Colour from the music: the widgets follow the colour the app really shows.
            if (settings.get(Prefs.useNowPlayingColor)) {
                var live: Color? = container.state.accentOverride.value
                if (live == null) {
                    val lastHex = settings.get(Prefs.lastArtworkColor)
                    val fallbackHex = settings.get(Prefs.nowPlayingFallbackColor)
                    val keep = settings.get(Prefs.keepLastArtworkColor)
                    val hex = if (keep && lastHex.isNotEmpty()) lastHex else fallbackHex
                    if (hex.isNotEmpty()) live = accentFromString(hex)
                }
                if (live != null) {
                    accent = live
                    accentDark = live
                }
            }
            val dayNight = settings.get(Prefs.useDayNightAccent)
            val hours = settings.get(Prefs.dayNightUseHours)
            val night = hours && isNightByHour(
                settings.get(Prefs.dayStartHour), settings.get(Prefs.nightStartHour),
                Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour,
            )
            val lightAccent = if (!dayNight) accent else if (hours) (if (night) accentDark else accent) else accent
            val darkAccent = if (!dayNight) accent else if (hours) (if (night) accentDark else accent) else accentDark
            val light = buildAppScheme(lightAccent, false, harmony)
            var dark = buildAppScheme(darkAccent, true, harmony)
            if (settings.get(Prefs.oledMode)) dark = dark.copy(surface = Color.Black)
            putScheme(out, "l", light)
            putScheme(out, "d", dark)
        } catch (_: Exception) {
        }
        return out
    }

    private fun putScheme(out: MutableMap<String, Any>, prefix: String, c: ColorScheme) {
        fun w(k: String, v: Color) {
            out["sc_${prefix}_$k"] = v.toArgb().toString()
        }
        w("surface", c.surface)
        w("container", c.primaryContainer)
        w("on_surface", c.onSurface)
        w("on_variant", c.onSurfaceVariant)
        w("primary", c.primary)
        w("on_container", c.onPrimaryContainer)
        w("tertiary", c.tertiary)
        w("secondary", c.secondary)
    }

    /**
     * Light push, no network: reuses the track the app already fetched, so it is cheap enough to call
     * on every refresh of the dashboard and keeps the widget live.
     */
    suspend fun pushNowPlaying(track: Track?) {
        if (!host.supported) return
        try {
            val name = track?.name.orEmpty()
            val artist = track?.artist.orEmpty()
            val playing = track?.nowPlaying == true
            // Nothing changed since the last push: do not wake the widgets.
            val sig = "$name|$artist|$playing"
            if (sig == lastNowPlaying) return
            lastNowPlaying = sig
            var art = track?.image?.real.orEmpty()
            if (art.isEmpty() && name.isNotEmpty()) art = resolveArt(name, artist)
            host.save(
                mapOf(
                    "track_name" to name,
                    "artist_name" to artist,
                    "track_art" to art,
                    "is_playing" to playing,
                ),
            )
            host.update(listOf(WidgetNames.RECAP, WidgetNames.CARD_NOW))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best effort: never disturb the refresh of the app.
        }
    }

    /** Sends the daily scrobble counts ("yyyy-MM-dd" to count) to the calendar widget. Skipped when nothing changed. */
    fun pushHeatmap(days: Map<String, Int>) {
        if (!host.supported || days.isEmpty()) return
        try {
            val sig = "${days.size}|${days.values.sum()}|${Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date}"
            if (sig == lastHeat) return
            lastHeat = sig
            val json = days.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { "\"${it.key}\":${it.value}" }
            val tz = TimeZone.currentSystemDefault()
            val today = Clock.System.now().toLocalDateTime(tz).date
            val oneDay = kotlinx.datetime.DatePeriod(days = 1)
            val week = (6 downTo 0).map { back ->
                var dd = today
                repeat(back) { dd = dd.minus(oneDay) }
                days[dd.toString()] ?: 0
            }
            var streak = 0
            var cursor = if ((days[today.toString()] ?: 0) > 0) today else today.minus(oneDay)
            while ((days[cursor.toString()] ?: 0) > 0 && streak < 3650) {
                streak++
                cursor = cursor.minus(oneDay)
            }
            host.save(
                mapOf(
                    "heatmap_days" to json,
                    "today_scrobbles" to (days[today.toString()] ?: 0).toString(),
                    "wk_days" to week.joinToString(","),
                    "streak_days" to streak.toString(),
                    "heat_day" to today.toString(),
                ),
            )
            host.update(
                listOf(
                    WidgetNames.HEATMAP, WidgetNames.OVERVIEW, WidgetNames.TODAY, WidgetNames.STREAK, WidgetNames.WEEK_CHART,
                    WidgetNames.OV_PLAYS, WidgetNames.OV_TOP, WidgetNames.CARD_COUNTERS,
                ),
            )
        } catch (_: Exception) {
        }
    }
}
