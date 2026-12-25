package com.sanobld.laststats.ui.screens.recap

import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.core.L
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.ui.graphics.vector.ImageVector
import com.sanobld.laststats.ui.theme.MaterialShapes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import kotlinx.coroutines.async
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.datetime.toLocalDateTime
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.sanobld.laststats.ui.components.LocalShareWait
import com.sanobld.laststats.ui.components.ShareMissing
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.YearFriendLink
import com.sanobld.laststats.data.model.YearFriendTotal
import com.sanobld.laststats.data.model.YearFriends
import com.sanobld.laststats.data.model.YearRecapData
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.screens.charts.ShareDonut
import kotlin.math.min
import kotlin.random.Random

/** Average length of a track, used for the "hours of music" estimate (Last.fm gives no durations). */
internal const val YR_AVG_TRACK_MINUTES = 3.5

internal fun yrHours(total: Int): Int = (total * YR_AVG_TRACK_MINUTES / 60 + 0.5).toInt()

private val EaseOutCubic = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)

/**
 * Colours of the slide being drawn, read when it is drawn: [YrSlideScheme] gives each slide the colours
 * of what is really behind it (text for a picture, or the plain theme for a slide without one).
 * One scheme for the whole story made white text on the light background of slides without a picture.
 */
private object YrSlideColors {
    @Composable
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): ColorScheme = MaterialTheme.colorScheme
}

/** Fewer plays than this the year before (an account just opened) make no comparison. */
private const val MIN_PREVIOUS = 100

/**
 * Builds every slide of the year story.
 * [summary] is the last slide.
 */
internal fun buildYearSlides(
    d: YearRecapData,
    year: Int,
    friends: YearFriends?,
    twinTrack: RankedEntry?,
    summary: @Composable () -> Unit,
    blend: (@Composable () -> Unit)? = null,
    /** True once the friend comparison has a result (only then can its slide be shared). */
    blendReady: () -> Boolean = { false },
    /** Genres of the year (Last.fm tags of the top artists), null when unknown. */
    genres: YrGenres? = null,
): List<YrSlideDef> {
    if (d.total == 0) return emptyList()
    val s by YrSlideColors
    val out = ArrayList<YrSlideDef>()
    val bgFallback: PvReq? = when {
        d.tracks.isNotEmpty() -> PvReq.of("tracks", d.tracks.first())
        d.artists.isNotEmpty() -> PvReq.of("artists", d.artists.first())
        else -> null
    }
    val hours = yrHours(d.total)
    // Outside a composable, the "All years" wording is chosen by its key
    val allKey = if (year == com.sanobld.laststats.domain.YEAR_ALL) "_all" else ""
    var cur: PvReq? = null
    // Song of the slide before, for the slides that let it go on
    var lastPv: PvReq? = null
    var pendingAsk: YrAskDef? = null
    fun add(
        interactive: Boolean = false, bg: PvReq? = null, noBg: Boolean = false,
        shareable: () -> Boolean = { true }, content: @Composable () -> Unit,
    ) {
        // A question waiting for this slide: asked first, then the slide's data answers it in place
        val ask = pendingAsk
        pendingAsk = null
        val body: @Composable () -> Unit = if (ask == null) content else {
            { YrAsk(s, ask.key, ask.title, ask.sub, ask.icon, ask.shape) { content() } }
        }
        out.add(YrSlideDef(if (noBg) null else bg ?: cur ?: bgFallback, cur, body, interactive, shareable))
        if (cur != null) lastPv = cur
        cur = null
    }
    // A question no longer gets a slide of its own: the next slide asks it, then shows the answer
    fun teaser(title: String, sub: String, icon: ImageVector, shape: androidx.graphics.shapes.RoundedPolygon) {
        pendingAsk = YrAskDef("$year:${out.size}:$title", title, sub, icon, shape)
    }

    val used = HashSet<String>()
    fun kk(r: RankedEntry) = "${r.artist}|${r.name}".lowercase()
    val reserved = HashSet<String>().apply {
        if (d.tracks.isNotEmpty()) add(kk(d.tracks.first()))
        d.streakTrack?.let { add(kk(it)) }
        d.dayRecord?.let { add(kk(it)) }
    }
    fun uniqT(r: RankedEntry?): PvReq? {
        if (r != null && !used.contains(kk(r)) && !reserved.contains(kk(r))) {
            used.add(kk(r))
            return PvReq.of("tracks", r)
        }
        for (c in d.tracksAll) {
            if (!used.contains(kk(c)) && !reserved.contains(kk(c))) {
                used.add(kk(c))
                return PvReq.of("tracks", c)
            }
        }
        return if (r == null) null else PvReq.of("tracks", r)
    }

    // Songs of the top fives, chosen first so the other slides do not take them, and never twice
    // the same song (the top artist's favourite track is often the top track itself).
    val songTaken = HashSet<String>()
    fun songKey(q: PvReq) = "${q.type}|${q.artist}|${q.name}".lowercase()
    val topSongs = HashMap<String, PvReq>()
    fun songOf(type: String, r: RankedEntry): PvReq {
        val k = "$type|${r.artist}|${r.name}".lowercase()
        topSongs[k]?.let { return it }
        val req = if (type == "tracks") {
            PvReq.of("tracks", r)
        } else {
            val artist = if (type == "artists") r.name else r.artist
            val fav = d.cardInfo[com.sanobld.laststats.data.model.yearCardKey(type, r.artist, r.name)]?.extra.orEmpty()
            val favReq = if (fav.isNotEmpty()) PvReq("tracks", fav, artist) else null
            if (favReq != null && songKey(favReq) !in songTaken) {
                favReq
            } else {
                // Another song of the same artist from the year, not used anywhere else
                d.tracksAll.firstOrNull { t ->
                    t.artist.equals(artist, ignoreCase = true) && songKey(PvReq.of("tracks", t)) !in songTaken
                }?.let { PvReq.of("tracks", it) } ?: PvReq.of(type, r)
            }
        }
        songTaken.add(songKey(req))
        topSongs[k] = req
        if (req.type == "tracks") reserved.add("${req.artist}|${req.name}".lowercase())
        return req
    }
    d.tracks.firstOrNull()?.let { songOf("tracks", it) }
    d.artists.firstOrNull()?.let { songOf("artists", it) }
    d.albums.firstOrNull()?.let { songOf("albums", it) }

    val months = tx("yr_months").split(",")
    val monthsFull = tx("yr_months_full").split(",")
    val monthsGen = tx("yr_months_gen").split(",")
    val weekdays = tx("yr_weekdays_full").split(",")
    fun monthFull(i: Int) = if (i in monthsFull.indices) monthsFull[i] else ""

    // "13 octobre" / "October 13" depending on the language
    fun dayLabel(key: String): String {
        val p = key.split("-")
        val m = p[1].toInt()
        val day = tx("yr_day_fmt", mapOf("d" to "${p[2].toInt()}", "m" to if (m - 1 < monthsGen.size) monthsGen[m - 1] else p[1]))
        // Over all years the day alone does not say when
        return if (year == com.sanobld.laststats.domain.YEAR_ALL) "$day ${p[0]}" else day
    }

    // 1. Opening: the year in dancing shapes, a teasing headline, and how to move on
    val introSong = if (d.tracksAll.size > 5) uniqT(d.tracksAll[2 + Random(year + 1).nextInt(min(20, d.tracksAll.size - 2))]) else null
    cur = introSong
    add {
        YrMetroSlide {
            YrMetroCover(d, year)
            YrReveal(1200) {
                Text(tx("yr_open_s"), color = yrPoster().ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (!LocalYrInstant.current) {
                YrReveal(1800) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { YrSwipeHint(yrPoster().ink.copy(alpha = 0.7f), tx("yr_swipe_hint")) } }
            }
        }
    }

    // 2. Teaser, then the total lands after a short suspense (same song keeps playing)
    cur = introSong
    teaser(tx("yr_total_t$allKey"), tx("yr_total_s"), Icons.Rounded.Calculate, yrPulseShapes[0])
    val tier = when {
        d.total < 2000 -> 1
        d.total < 10000 -> 2
        d.total < 30000 -> 3
        else -> 4
    }
    cur = introSong
    add {
        YrMetroSlide {
            val raw = ytx("yr_hours", mapOf("h" to yrFmt(hours)))
            val m = Regex("\\s*[\\(（]([^\\)）]*)[\\)）]").find(raw)
            YrSticker(ytx("yr_total_h", mapOf("year" to "$year")), delayMillis = 60)
            YrMetroTotal(d, tx("yr_tier_$tier"), if (m == null) raw else raw.replaceFirst(m.value, ""))
        }
    }

    // First song of the year, with its date and time (as in the original app)
    val first = d.firstTrack
    if (first != null && d.firstTs > 0) {
        val dt = kotlinx.datetime.Instant.fromEpochSeconds(d.firstTs)
            .toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())
        val key = "${dt.year}-${dt.monthNumber.toString().padStart(2, '0')}-${dt.dayOfMonth.toString().padStart(2, '0')}"
        val hm = "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
        cur = PvReq.of("tracks", first)
        used.add(kk(first))
        add {
            YrMetroSlide {
                YrMetroItem("tracks", first.name, first.artist, YrPattern.DIAL, MaterialShapes.Cookie9, ytx("yr_first_h", mapOf("year" to "$year"))) {
                    YrPills(listOf(tx("yr_first_s", mapOf("d" to dayLabel(key), "t" to hm))))
                }
            }
        }
    }

    // 2-4. Top artists, tracks and albums: Metrolist's leader chapters
    fun pct(n: Int): String {
        val p = if (d.total <= 0) 0.0 else n * 100.0 / d.total
        return if (p < 10) "${(p * 10).toInt() / 10.0} %" else "${(p + 0.5).toInt()} %"
    }
    fun leaderPills(type: String, r: RankedEntry): List<String> {
        val extra = d.cardInfo[com.sanobld.laststats.data.model.yearCardKey(type, r.artist, r.name)]?.extra.orEmpty()
        val more = if (type == "tracks") {
            extra.toIntOrNull()?.let { monthFull(it) }?.ifEmpty { null }?.let { "${tx("yr_card_month")} · $it" }
        } else {
            extra.ifEmpty { null }?.let { "${tx("yr_card_fav")} · $it" }
        }
        return listOfNotNull(
            r.artist.ifEmpty { null },
            tx("yr_plays", mapOf("n" to yrFmt(r.count))),
            tx("yrm_share$allKey", mapOf("p" to pct(r.count))),
            more,
        )
    }
    fun leaders(type: String, items: List<RankedEntry>, titleKey: String, hint: Boolean = false) {
        if (items.isEmpty()) return
        val five = items.take(5)
        cur = songOf(type, five.first())
        add(bg = PvReq.of(type, five.first())) {
            val play = LocalYrPlay.current
            YrMetroSlide(maxWidth = 1000.dp) {
                YrMetroLeaders(
                    type, five, ytx(titleKey), pills = { leaderPills(type, it) },
                    hint = if (hint) tx("yr_card_tap") else null,
                    onPick = { play(songOf(type, it)) },
                )
            }
        }
    }
    // Top artists: "you listened to N artists, and your five favourites are…"
    if (d.artists.isNotEmpty()) {
        teaser(tx("yr_artists_t$allKey", mapOf("n" to yrFmt(d.uniqueArtists))), tx("yr_pack_intro"), Icons.Rounded.Person, yrPulseShapes[2])
    }
    leaders("artists", d.artists, "yr_pack_title", hint = true)

    // Your #1 artist in the world: public Last.fm stats next to your own plays
    d.artists.firstOrNull()?.let { top ->
        cur = lastPv
        add(bg = PvReq.of("artists", top)) { YrWorldSlide(top, year) }
    }

    // Musical status: soul mate, love triangle, explorer or loyal (as in the original app)
    if (d.artists.isNotEmpty()) {
        val a1 = d.artists.first()
        val a2 = d.artists.getOrNull(1)
        fun pct(l: List<RankedEntry>): Int =
            if (d.total <= 0) 0 else (l.sumOf { it.count } * 100.0 / d.total + 0.5).toInt()
        val top10 = pct(d.artistsWide.take(10).ifEmpty { d.artists.take(10) })
        val kind = when {
            a2 != null && a1.count >= 10 && a2.count >= a1.count * 0.88 -> "tri"
            a1.count.toDouble() / maxOf(1, d.total) >= 0.12 -> "soul"
            top10 < 25 -> "exp"
            else -> "loyal"
        }
        // Read in the slide: a share card says it in the first person
        val desc: @Composable () -> String = { when (kind) {
            "tri" -> tx("yr_st_tri_s", mapOf("a" to a1.name, "b" to (a2?.name ?: ""), "n" to yrFmt(a1.count - (a2?.count ?: 0))))
            "soul" -> ytx("yr_st_soul_s", mapOf("a" to a1.name, "p" to "${pct(listOf(a1))}"))
            "exp" -> ytx("yr_st_exp_s", mapOf("p" to "$top10"))
            else -> ytx("yr_st_loyal_s", mapOf("p" to "${pct(d.artists.take(5))}"))
        } }
        val song = PvReq.of("artists", if (kind == "tri" && a2 != null) a2 else a1)
        cur = song
        teaser(tx("yr_st_t"), tx("yr_st_s"), Icons.Rounded.Favorite, yrPulseShapes[5])
        cur = song
        add {
            YrMetroSlide {
                YrStage(YrPattern.RINGS) { side ->
                    YrSuspense(
                        waitMs = 2300,
                        confetti = true,
                        before = { t ->
                            Box(
                                Modifier.graphicsLayer {
                                    rotationZ = kotlin.math.sin(t * 60f) * 2.9f * t
                                    val k = 0.9f + 0.15f * t
                                    scaleX = k
                                    scaleY = k
                                },
                            ) {
                                PulseBlob(side * 0.5f, yrPoster().sticker, MaterialShapes.Cookie12) {
                                    Text("?", color = yrPoster().onSticker, fontSize = 88.sp, fontWeight = FontWeight.Black, lineHeight = 88.sp)
                                }
                            }
                        },
                        after = {
                            when (kind) {
                                "tri" -> Box(Modifier.width(side * 0.94f).height(side * 0.62f), contentAlignment = Alignment.Center) {
                                    YrShapedArtwork("artists", a1.name, "", MaterialShapes.Cookie9, Modifier.align(Alignment.CenterStart).size(side * 0.52f), turnMillis = 20_000, tilt = -5f)
                                    a2?.let { YrShapedArtwork("artists", it.name, "", MaterialShapes.Sunny, Modifier.align(Alignment.CenterEnd).size(side * 0.52f), delayMillis = 140, turnMillis = 24_000, tilt = 5f) }
                                    YrReveal(500, pop = true) { StatusHeart(s, side * 0.2f) }
                                }
                                "soul" -> Box(Modifier.size(side * 0.66f), contentAlignment = Alignment.Center) {
                                    YrShapedArtwork("artists", a1.name, "", MaterialShapes.Cookie9, Modifier.fillMaxSize(), turnMillis = 20_000)
                                    YrReveal(500, pop = true, modifier = Modifier.align(Alignment.BottomEnd)) { StatusHeart(s, side * 0.22f) }
                                }
                                else -> PulseBlob(side * 0.56f, yrPoster().sticker, if (kind == "exp") MaterialShapes.Cookie9 else MaterialShapes.Cookie12) {
                                    androidx.compose.material3.Icon(
                                        if (kind == "exp") androidx.compose.material.icons.Icons.Rounded.Explore
                                        else androidx.compose.material.icons.Icons.Rounded.AllInclusive,
                                        null, tint = yrPoster().onSticker, modifier = Modifier.size(side * 0.26f),
                                    )
                                }
                            }
                        },
                    )
                }
                YrSticker(ytx("yr_st_h"))
                YrSuspense(
                    waitMs = 2300,
                    before = { Spacer(Modifier.fillMaxWidth().height(1.dp)) },
                    after = {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            YrHeadline(tx("yr_st_$kind"), Modifier.fillMaxWidth())
                            Text(boldMarks(desc(), s.primary), Modifier.yrEntrance(4), color = yrPoster().ink, style = MaterialTheme.typography.bodyLarge, fontSize = 18.sp, lineHeight = 25.sp)
                        }
                    },
                )
            }
        }
    }

    // Top tracks and top albums: same chapter
    leaders("tracks", d.tracks, "yr_pack_title_t")

    // Your #1 song next to the whole world (Last.fm public numbers)
    d.tracks.firstOrNull()?.let { top ->
        cur = lastPv
        add(bg = PvReq.of("tracks", top)) { YrSongWorldSlide(top, year) }
    }
    // Hidden gem: the song of your top 15 that the fewest people listen to
    if (d.tracks.size >= 5) {
        cur = lastPv
        add { YrGemSlide(d.tracks.take(15)) }
    }
    leaders("albums", d.albums, "yr_pack_title_a")

    // 5. Month by month
    val maxM = d.monthly.fold(0) { m, v -> if (v > m) v else m }
    val bestMonth = d.monthly.indexOf(maxM)
    cur = d.monthTrack?.let { PvReq.of("tracks", it) } ?: uniqT(d.busiestTrack)
    add {
        YrMetroSlide {
            YrMetroMonths(d, months, monthFull(bestMonth))
            d.monthTrack?.let { CtxTrack(s, tx("yr_ctx_month", mapOf("m" to monthFull(bestMonth))), it) }
        }
    }

    // 5a. Who led each month (one year only, and enough months to make a list)
    if (year != com.sanobld.laststats.domain.YEAR_ALL && d.monthArtists.count { it != null } >= 3) {
        cur = uniqT(d.randomTrack)
        add {
            YrMetroSlide { YrMetroMonthArtists(d.monthArtists, List(12) { monthFull(it) }) }
        }
    }

    // 5a'. Against the year before, when it says something
    if (year != com.sanobld.laststats.domain.YEAR_ALL && d.prevTotal >= MIN_PREVIOUS) {
        cur = uniqT(d.streakTrack)
        add {
            YrMetroSlide { YrMetroVersus(d, year) }
        }
    }

    // 5b. The biggest day of the year, as a calendar page
    d.busiestDay?.let { kotlinx.datetime.LocalDate.parse(it) }?.let { best ->
        cur = d.busiestTrack?.let { PvReq.of("tracks", it) } ?: uniqT(null)
        add {
            YrMetroSlide {
                YrMetroDay(
                    best.dayOfMonth, monthFull(best.monthNumber - 1), tx("yrm_biggest_day"), dayLabel(best.toString()),
                    listOfNotNull(tx("yrm_scrobbles", mapOf("n" to yrFmt(d.busiestDayCount))), weekdays.getOrNull(best.dayOfWeek.ordinal)),
                )
            }
        }
    }

    // 6. When you listen
    cur = d.peakTrack?.let { PvReq.of("tracks", it) }
    val night = (0 until 24).filter { it < 5 || it >= 22 }.sumOf { d.hourly[it] }
    val morning = (5 until 12).sumOf { d.hourly[it] }
    val day = (12 until 18).sumOf { d.hourly[it] }
    val evening = (18 until 22).sumOf { d.hourly[it] }
    val buckets = listOf("night" to night, "morning" to morning, "day" to day, "evening" to evening)
    var persona = buckets[0]
    for (b in buckets) if (b.second > persona.second) persona = b
    val maxH = d.hourly.fold(0) { m, v -> if (v > m) v else m }
    val peakHour = d.hourly.indexOf(maxH)
    val maxW = d.weekday.fold(0) { m, v -> if (v > m) v else m }
    val favDay = d.weekday.indexOf(maxW)
    add {
        YrMetroSlide {
            YrMetroHours(d, ytx("yr_p_${persona.first}"), if (favDay in weekdays.indices) weekdays[favDay] else "")
            d.peakTrack?.let { CtxTrack(s, tx("yr_ctx_peak"), it) }
        }
    }

    // 7. Consistency
    cur = uniqT(if (d.tracksAll.size > 8) d.tracksAll[4 + Random(year + 7).nextInt(min(25, d.tracksAll.size - 4))] else null)
    add {
        YrMetroSlide { YrMetroStreak(d, year, ::dayLabel) }
    }

    // 7a. Streak song and the biggest single day song
    val streakT = d.streakTrack
    if (streakT != null && d.longestStreak > 1) {
        cur = PvReq.of("tracks", streakT)
        add { TrackSlide(ytx("yr_flame_h"), streakT, ytx("yr_flame_s", mapOf("n" to "${d.longestStreak}")), YrPattern.STRIPES, MaterialShapes.SoftBurst) }
    }
    val dayT = d.dayRecord
    if (dayT != null && dayT.count >= 2) {
        cur = PvReq.of("tracks", dayT)
        add { TrackSlide(ytx("yr_day_h"), dayT, tx("yr_day_s", mapOf("d" to d.dayRecordDate)), YrPattern.GROOVES, MaterialShapes.Cookie12) }
    }

    // 7b. Where the plays go
    if (d.artistsWide.size > 1) {
        val firstName = d.artists.firstOrNull()?.name
        cur = d.artistTrack?.let { PvReq.of("tracks", it) }
            ?: PvReq.of("artists", d.artistsWide.firstOrNull { firstName == null || it.name != firstName } ?: d.artistsWide.first())
        add {
            YrMetroSlide {
                YrMetroMix(
                    d.artistsWide, ytx("yr_share_h"), tx("yrm_artists", mapOf("n" to yrFmt(d.uniqueArtists))),
                    listOfNotNull(d.artistsWide.firstOrNull()?.name, tx("yrm_tracks", mapOf("n" to yrFmt(d.uniqueTracks)))),
                )
                val at = d.artistTrack
                if (at != null && firstName != null) CtxTrack(s, tx("yr_ctx_artist", mapOf("a" to firstName)), at)
            }
        }
    }

    // 7c. Genres of the year: the stream of the Charts page, month by month (shareable as any slide)
    val g = genres
    if (g != null && g.tags.size >= 2) {
        cur = uniqT(d.tracksAll.firstOrNull { it.artist.equals(g.leadArtist, ignoreCase = true) })
        val top = g.tags.first()
        // The figures come from what is drawn: the stream when there is one, else the shares
        val main = g.stream?.let { st -> st.tags.indices.maxByOrNull { st.share(it) } }
        val mainName = if (g.stream != null && main != null) g.stream.tags[main] else top.name
        val share = if (g.stream != null && main != null) g.stream.share(main) else top.count.toDouble() / g.tags.sumOf { it.count }.coerceAtLeast(1L)
        val pct = (share * 100).let { kotlin.math.round(it).toInt() }
        val topName = mainName.replaceFirstChar { it.titlecase() }
        add {
            YrMetroSlide {
                YrMetroGenres(g, ytx("yr_genres_h"), topName, ytx("yr_genres_s", mapOf("p" to "$pct")))
                if (g.leadArtist.isNotEmpty() && mainName.equals(top.name, ignoreCase = true)) {
                    Text(boldMarks(ytx("yr_genres_lead", mapOf("a" to g.leadArtist, "g" to topName)), yrPoster().fill), color = yrPoster().ink, fontSize = 15.sp)
                }
            }
        }
    }

    // 8. Discoveries
    cur = d.discTrack?.let { PvReq.of("tracks", it) } ?: uniqT(d.randomTrack)
    add {
        YrMetroSlide {
            val na = d.newArtists
            val pills = listOf(tx("yrm_artists", mapOf("n" to yrFmt(d.uniqueArtists))), tx("yrm_tracks", mapOf("n" to yrFmt(d.uniqueTracks))))
            if (na != null) {
                YrMetroDisc(na, tx("yr_disc_h"), ytx("yr_new"), pills)
            } else {
                YrMetroDisc(d.uniqueArtists, tx("yr_disc_h"), ytx("yr_unique", mapOf("a" to yrFmt(d.uniqueArtists), "t" to yrFmt(d.uniqueTracks))), emptyList())
            }
            d.discTrack?.let { CtxTrack(s, ytx("yr_ctx_disc"), it) }
        }
    }

    // 9. Friends: yearly leaderboard
    if (friends != null && friends.board.isNotEmpty()) {
        val rows = (friends.board + YearFriendTotal("", d.total, friends.myImage)).sortedByDescending { it.total }
        val myRank = rows.indexOfFirst { it.name.isEmpty() } + 1
        val rankLine: @Composable () -> String = { ytx("yr_rank", mapOf("r" to "$myRank", "n" to "${rows.size}")) }
        val shown = rows.take(6).toMutableList()
        if (shown.none { it.name.isEmpty() }) shown[shown.size - 1] = rows[myRank - 1]
        if (d.tracksAll.isNotEmpty()) cur = uniqT(d.tracksAll[(myRank - 1).coerceIn(0, d.tracksAll.size - 1)])
        add {
            YrMetroSlide { YrMetroFriends(rows, shown, rankLine()) }
        }
    }

    // Friends: what links you to your music twin (teaser first, as in the original app)
    val twin = friends?.twin
    if (friends != null && twin != null) {
        // The song that links you plays even when an earlier slide used it: it is the point of this slide
        val twinSong = twinTrack?.let { used.add(kk(it)); PvReq.of("tracks", it) } ?: uniqT(null)
        cur = twinSong
        teaser(tx("yr_twinq_t"), tx("yr_twinq_s"), Icons.Rounded.PeopleAlt, yrPulseShapes[5])
        cur = twinSong
        add {
            YrMetroSlide {
                YrMetroTwin(
                    friends.myImage, friends.images[twin] ?: "", twin, friends.shared, friends.sharedCount,
                    song = if (friends.linkBoth) friends.linkTrack else null,
                )
            }
        }
    }

    // Friend tree: your most active friends, each linked to you by a song you share
    val branches = friends?.tree.orEmpty()
    if (friends != null && branches.size >= 2) {
        branches.firstOrNull { it.both }?.let { b ->
            cur = PvReq.of("tracks", RankedEntry(name = b.track, artist = b.artist, count = 1))
        }
        add {
            YrMetroSlide { YrMetroTree(friends.myImage, branches) }
        }
    }

    // 10. Compare with a friend (Blend style): pick someone, their whole year is downloaded and compared.
    // Played with (buttons, list, text field): taps do not change the slide.
    if (blend != null) {
        // Its own song while choosing a friend (it played nothing before)
        cur = uniqT(d.tracks.getOrNull(1))
        add(interactive = true, noBg = true, shareable = blendReady) { blend() }
    }

    // 11. Summary and share
    if (d.tracks.isNotEmpty()) cur = PvReq.of("tracks", d.tracks.first())
    add { YrMetroSlide { summary() } }
    return out
}

// ── Pieces ───────────────────────────────────────────────────────────────────

/** Text with **bold** parts in the accent colour. */
internal fun boldMarks(text: String, accent: Color): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        val parts = text.split("**")
        for ((i, p) in parts.withIndex()) {
            if (i % 2 == 1) {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = accent, fontWeight = FontWeight.Black))
                append(p)
                pop()
            } else {
                append(p)
            }
        }
    }

@Composable
internal fun StatusHeart(s: ColorScheme, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(com.sanobld.laststats.ui.theme.CookieShape(8, 0.12f)).background(s.primary),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Rounded.Favorite, null,
            tint = s.onPrimary, modifier = Modifier.size(size * 0.5f),
        )
    }
}

/** The most played song of a chart, shown under it. */
@Composable
private fun CtxTrack(s: ColorScheme, label: String, r: RankedEntry) {
    YrReveal(1500) {
        Row(
            Modifier.padding(top = 20.dp).clip(RoundedCornerShape(28.dp)).background(s.primaryContainer.copy(alpha = 0.55f))
                .padding(start = 10.dp, top = 10.dp, end = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            YrImg(r.name, r.artist, "tracks", 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis, color = yrSoft(s), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(r.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = s.onPrimaryContainer, fontSize = 15.sp, fontWeight = FontWeight.Black)
                val plays = tx("yr_plays", mapOf("n" to yrFmt(r.count)))
                Text(
                    if (r.artist.isEmpty()) plays else "${r.artist} · $plays",
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = yrSoft(s), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** A song with a number of plays to remember: its art on a pattern, then the count. */
@Composable
private fun TrackSlide(label: String, r: RankedEntry, sub: String, pattern: YrPattern, shape: androidx.graphics.shapes.RoundedPolygon) {
    YrMetroSlide {
        YrMetroItem("tracks", r.name, r.artist, pattern, shape, label, stage = 0.86f) {
            Column {
                YrFigure(r.count.toLong(), { "${yrFmt(it.toInt())}×" }, maxFontSize = 88.sp)
                Text(sub, Modifier.yrEntrance(4), color = yrPoster().ink, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Public Last.fm numbers used by the slides, kept so they are downloaded only once. */
private object YrStats {
    val artists = HashMap<String, com.sanobld.laststats.data.model.Artist>()
    val tracks = HashMap<Pair<String, String>, com.sanobld.laststats.data.model.Track>()
}

private suspend fun yrArtistInfo(service: LastFmService?, name: String) =
    YrStats.artists[name] ?: service?.getArtistInfo(name)?.also { YrStats.artists[name] = it }

private suspend fun yrTrackInfo(service: LastFmService?, name: String, artist: String) =
    YrStats.tracks[name to artist] ?: service?.getTrackInfo(name, artist)?.also { YrStats.tracks[name to artist] = it }

/** Downloads the public numbers of the "world" and "hidden gem" slides during the loading screen. */
internal suspend fun yrPrefetchStats(service: LastFmService, d: YearRecapData) {
    kotlinx.coroutines.withTimeoutOrNull(30_000) {
        d.artists.firstOrNull()?.let { yrArtistInfo(service, it.name) }
        // 5 at a time, to stay gentle with the API
        d.tracks.take(15).chunked(5).forEach { group ->
            kotlinx.coroutines.coroutineScope {
                group.map { async { yrTrackInfo(service, it.name, it.artist) } }.forEach { it.await() }
            }
        }
    }
}

/** Public Last.fm numbers of the #1 artist (listeners, plays) and the share of them that is yours. */
@Composable
private fun YrWorldSlide(top: RankedEntry, year: Int) {
    val service = LocalYrService.current
    val wait = LocalShareWait.current
    val info by androidx.compose.runtime.produceState<com.sanobld.laststats.data.model.Artist?>(YrStats.artists[top.name], top.name, service) {
        if (value != null && value!!.listeners > 0) return@produceState
        // The share picture waits for this download (and is cancelled if it fails)
        wait?.begin()
        try {
            value = try {
                yrArtistInfo(service, top.name)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } finally {
            wait?.end()
        }
    }
    YrMetroSlide {
        YrMetroItem("artists", top.name, "", YrPattern.RINGS, MaterialShapes.Clover4, tx("yr_world_h", mapOf("name" to top.name)), named = false) {
            val a = info
            ShareMissing(a == null || a.listeners <= 0)
            if (a == null || a.listeners <= 0) com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 48.dp)
            else YrWorldNumbers(a.listeners, tx("yr_world_listeners_x", mapOf("name" to top.name)), a.playCount, top.count, year, "yr_world_plays_x")
        }
    }
}

/** Your #1 song: how many people play it on Last.fm, and how much more you play it than them. */
@Composable
private fun YrSongWorldSlide(top: RankedEntry, year: Int) {
    val service = LocalYrService.current
    val wait = LocalShareWait.current
    val info by androidx.compose.runtime.produceState<com.sanobld.laststats.data.model.Track?>(YrStats.tracks[top.name to top.artist], top.name, top.artist, service) {
        if (value != null && value!!.listeners > 0) return@produceState
        wait?.begin()
        try {
            value = try {
                yrTrackInfo(service, top.name, top.artist)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } finally {
            wait?.end()
        }
    }
    YrMetroSlide {
        YrMetroItem("tracks", top.name, top.artist, YrPattern.CHEVRONS, MaterialShapes.Cookie9, ytx("yr_song_world_h"), stage = 0.7f) {
            val t = info
            ShareMissing(t == null || t.listeners <= 0)
            if (t == null || t.listeners <= 0) com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 48.dp)
            else YrWorldNumbers(t.listeners, tx("yr_song_listeners_x"), t.playCount, top.count, year, "yr_song_plays_x")
        }
    }
}

/** The song of your top that the fewest people listen to on Last.fm: your hidden gem. */
@Composable
private fun YrGemSlide(tracks: List<RankedEntry>) {
    val service = LocalYrService.current
    val wait = LocalShareWait.current
    val gem by androidx.compose.runtime.produceState<Pair<RankedEntry, Long>?>(
        tracks.map { it to (YrStats.tracks[it.name to it.artist]?.listeners ?: 0L) }.filter { it.second > 0 }.minByOrNull { it.second },
        tracks, service,
    ) {
        // Every song already known: nothing to download
        if (tracks.all { (YrStats.tracks[it.name to it.artist]?.listeners ?: 0L) > 0 } && value != null) return@produceState
        wait?.begin()
        try {
            value = try {
                kotlinx.coroutines.coroutineScope {
                    // 5 at a time, like the preload, to stay gentle with the API
                    tracks.chunked(5).flatMap { group ->
                        group.map { t ->
                            async {
                                val l = yrTrackInfo(service, t.name, t.artist)?.listeners ?: 0L
                                t to l
                            }
                        }.map { it.await() }
                    }
                }.filter { it.second > 0 }.minByOrNull { it.second }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } finally {
            wait?.end()
        }
    }
    YrMetroSlide {
        val g = gem
        ShareMissing(g == null)
        if (g == null) {
            YrSticker(ytx("yr_gem_h"))
            com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 48.dp)
        } else {
            YrMetroItem("tracks", g.first.name, g.first.artist, YrPattern.RAYS, MaterialShapes.SoftBurst, ytx("yr_gem_h")) {
                Text(
                    boldMarks(ytx("yr_gem_text", mapOf("n" to yrFmt(g.second.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()), "mine" to yrFmt(g.first.count))), yrPoster().fill),
                    Modifier.yrEntrance(3), color = yrPoster().ink, style = MaterialTheme.typography.bodyLarge, fontSize = 18.sp, lineHeight = 25.sp,
                )
            }
        }
    }
}

/**
 * Plain words for the public numbers: how many people listen, how many plays they made, how many times
 * one listener plays it on average, and how you compare (your plays of this year).
 */
@Composable
private fun YrWorldNumbers(listeners: Long, listenersText: String, plays: Long, mine: Int, year: Int, playsKey: String) {
    fun f(v: Long) = yrFmt(v.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
    val p = yrPoster()
    Column {
        YrFigure(listeners.coerceAtMost(Int.MAX_VALUE.toLong()), { f(it) }, maxFontSize = 80.sp)
        Text(listenersText, style = yrLabelStyle(), color = p.ink)
    }
    if (plays <= 0) return
    Column(Modifier.yrEntrance(5), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val style = MaterialTheme.typography.bodyLarge
        Text(boldMarks(tx(playsKey, mapOf("n" to f(plays))), p.fill), color = p.ink, style = style)
        if (listeners > 0 && mine > 0) {
            val avg = plays.toDouble() / listeners
            Text(
                boldMarks(ytx("yr_world_avg", mapOf("avg" to f(kotlin.math.round(avg).toLong().coerceAtLeast(1)), "mine" to yrFmt(mine), "year" to "$year")), p.fill),
                color = p.ink, style = style,
            )
            val x = mine / avg
            if (x >= 1.5) YrPills(listOf(tx("yr_world_more", mapOf("x" to "${kotlin.math.round(x).toInt()}")).replace("**", "")), delayMillis = 900)
        }
    }
}

/** A question asked at the start of the next slide (see [YrAsk]). */
internal class YrAskDef(
    val key: String,
    val title: String,
    val sub: String,
    val icon: ImageVector,
    val shape: androidx.graphics.shapes.RoundedPolygon,
)
