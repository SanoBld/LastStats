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

private fun hardShadow(fg: Color): Shadow? = if (fg == Color.White) Shadow(Color(0x99000000), Offset.Zero, 18f) else null

/**
 * Colours of the slide being drawn, read when it is drawn: [YrSlideScheme] gives each slide the colours
 * of what is really behind it (text for a picture, or the plain theme for a slide without one).
 * One scheme for the whole story made white text on the light background of slides without a picture.
 */
private object YrSlideColors {
    @Composable
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): ColorScheme = MaterialTheme.colorScheme
}

/**
 * Builds every slide of the year story.
 * [heroFg] is the text colour of the #1 slides, [summary] the last slide.
 */
internal fun buildYearSlides(
    d: YearRecapData,
    year: Int,
    heroFg: Color,
    friends: YearFriends?,
    twinTrack: RankedEntry?,
    summary: @Composable ColumnScope.() -> Unit,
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
    var cur: PvReq? = null
    // Song of the slide before: a sealed pack keeps it playing until its #1 card turns
    var lastPv: PvReq? = null
    var pendingAsk: YrAskDef? = null
    fun add(
        hero: Boolean = false, interactive: Boolean = false, bg: PvReq? = null, noBg: Boolean = false,
        shareable: () -> Boolean = { true }, content: @Composable () -> Unit,
    ) {
        // A question waiting for this slide: asked first, then the slide's data answers it in place
        val ask = pendingAsk
        pendingAsk = null
        val body: @Composable () -> Unit = if (ask == null) content else {
            { YrAsk(s, ask.key, ask.title, ask.sub, ask.icon, ask.shape) { content() } }
        }
        out.add(YrSlideDef(hero, if (noBg) null else bg ?: cur ?: bgFallback, cur, body, interactive, shareable))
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

    // Songs of the card packs, chosen first so the other slides do not take them, and never twice
    // the same song (the top artist's favourite track is often the top track itself).
    val songTaken = HashSet<String>()
    fun songKey(q: PvReq) = "${q.type}|${q.artist}|${q.name}".lowercase()
    val packSongs = HashMap<String, PvReq>()
    fun songOf(type: String, r: RankedEntry): PvReq {
        val k = "$type|${r.artist}|${r.name}".lowercase()
        packSongs[k]?.let { return it }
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
        packSongs[k] = req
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
        return tx("yr_day_fmt", mapOf("d" to "${p[2].toInt()}", "m" to if (m - 1 < monthsGen.size) monthsGen[m - 1] else p[1]))
    }

    // 1. Opening: the year in dancing shapes, a teasing headline, and how to move on
    val introSong = if (d.tracksAll.size > 5) uniqT(d.tracksAll[2 + Random(year + 1).nextInt(min(20, d.tracksAll.size - 2))]) else null
    cur = introSong
    add {
        YrSlide {
            YrYearTiles("$year", s)
            Spacer(Modifier.height(36.dp))
            YrBlurTitle(
                ytx("yr_open_h", mapOf("year" to "$year")),
                TextStyle(color = s.onPrimaryContainer, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp, textAlign = TextAlign.Center),
                delayMs = 900,
            )
            Spacer(Modifier.height(14.dp))
            YrReveal(2000) {
                Text(tx("yr_open_s"), textAlign = TextAlign.Center, color = s.primary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (!LocalYrInstant.current) {
                Spacer(Modifier.height(48.dp))
                YrReveal(2600) { YrSwipeHint(yrSoft(s), tx("yr_swipe_hint")) }
            }
        }
    }

    // 2. Teaser, then the total lands after a short suspense (same song keeps playing)
    cur = introSong
    teaser(tx("yr_total_t"), tx("yr_total_s"), Icons.Rounded.Calculate, yrPulseShapes[0])
    val tier = when {
        d.total < 2000 -> 1
        d.total < 10000 -> 2
        d.total < 30000 -> 3
        else -> 4
    }
    cur = introSong
    add {
        YrSlide {
            Label(s, ytx("yr_total_h", mapOf("year" to "$year")))
            Spacer(Modifier.height(18.dp))
            val cookie = MaterialShapes.Cookie12
            YrSuspense(
                waitMs = 2000,
                before = { t ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(56.dp))
                        Box(
                            Modifier.graphicsLayer {
                                rotationZ = kotlin.math.sin(t * 70f) * 1.7f * t
                                val k = 0.92f + 0.1f * t
                                scaleX = k
                                scaleY = k
                            },
                        ) {
                            PulseBlob(250.dp, s.primaryContainer, cookie) {
                                Text(
                                    yrScramble(d.total, t), color = s.primary.copy(alpha = 0.45f + 0.5f * t),
                                    fontSize = 56.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp, maxLines = 1,
                                )
                            }
                        }
                        Spacer(Modifier.height(78.dp))
                    }
                },
                after = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(46.dp), contentAlignment = Alignment.Center) {
                            YrBlurTitle(tx("yr_tier_$tier"), TextStyle(color = s.primary, fontSize = 34.sp, fontWeight = FontWeight.Black, lineHeight = 36.sp))
                        }
                        Spacer(Modifier.height(10.dp))
                        PulseBlob(250.dp, s.primaryContainer, cookie) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                YrCountUp(d.total, TextStyle(color = s.primary, fontSize = 56.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp), durationMs = 650)
                                Spacer(Modifier.height(4.dp))
                                Text(tx("yr_scrobbles"), color = yrSoft(s), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.height(64.dp), contentAlignment = Alignment.TopCenter) {
                            YrReveal(700) {
                    val raw = ytx("yr_hours", mapOf("h" to yrFmt(hours)))
                    val m = Regex("\\s*[\\(（]([^\\)）]*)[\\)）]").find(raw)
                    val main = if (m == null) raw else raw.replaceFirst(m.value, "")
                    YrReveal(0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(main, textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 14.sp)
                            if (m != null) {
                                Text(
                                    m.groupValues[1], textAlign = TextAlign.Center, color = yrSoft(s).copy(alpha = 0.6f),
                                    fontSize = 10.sp, fontStyle = FontStyle.Italic,
                                )
                            }
                        }
                    }
                            }
                        }
                    }
                },
            )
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
        add(hero = true) {
            YrHeroSlide(center = {
                HeroLabel(ytx("yr_first_h", mapOf("year" to "$year")), heroFg)
                Spacer(Modifier.height(16.dp))
                HeroName(first.name, heroFg)
                HeroArtist(first.artist, heroFg)
                Spacer(Modifier.height(22.dp))
                YrReveal(1100) {
                    Row(
                        Modifier.clip(RoundedCornerShape(24.dp)).background(heroFg.copy(alpha = 0.16f))
                            .padding(start = 8.dp, top = 8.dp, end = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(32.dp).clip(com.sanobld.laststats.ui.theme.CookieShape(8, 0.1f))
                                .background(heroFg.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.material3.Icon(
                                androidx.compose.material.icons.Icons.Rounded.Event, null,
                                tint = heroFg, modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            tx("yr_first_s", mapOf("d" to dayLabel(key), "t" to hm)),
                            color = heroFg, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                            style = androidx.compose.material3.LocalTextStyle.current.merge(TextStyle(shadow = hardShadow(heroFg))),
                        )
                    }
                }
            })
        }
    }

    // 2-4. Top artists, tracks and albums: collectible card packs (as in the original app)
    fun pct(n: Int): String {
        val p = if (d.total <= 0) 0.0 else n * 100.0 / d.total
        return if (p < 10) "${(p * 10).toInt() / 10.0} %" else "${(p + 0.5).toInt()} %"
    }
    fun cardStats(type: String, r: RankedEntry): List<Pair<String, String>> {
        val inf = d.cardInfo[com.sanobld.laststats.data.model.yearCardKey(type, r.artist, r.name)]
        val first = if (inf == null || inf.first.isEmpty()) "—" else dayLabel(inf.first)
        val ex = inf?.extra.orEmpty()
        return listOf(
            tx("yr_card_plays") to yrFmt(r.count),
            tx("yr_card_share") to pct(r.count),
            tx("yr_card_since") to first,
            if (type == "tracks") tx("yr_card_month") to (ex.toIntOrNull()?.let { monthFull(it) }?.ifEmpty { null } ?: "—")
            else tx("yr_card_fav") to ex.ifEmpty { "—" },
        )
    }
    fun pack(type: String, items: List<RankedEntry>, titleKey: String, label: String) {
        if (items.isEmpty()) return
        val key = "$year:$type"
        val pick = items.getOrNull(YrPackMemory.picked[key] ?: 0) ?: items.first()
        // Sealed: the song of the slide before keeps playing; the card's song is the drop
        cur = if (YrPackMemory.opened[key] == true) songOf(type, pick) else lastPv
        // Sealed: not its own picture behind (it would tell who is #1) but the one of the slide before,
        // so the slide is never bare; the song of the slide before goes on too
        val opened = YrPackMemory.opened[key] == true
        val before = out.lastOrNull()?.bg
        add(interactive = true, bg = if (opened) PvReq.of(type, pick) else before, noBg = !opened && before == null) {
            val play = LocalYrPlay.current
            YrPack(
                key, year, type, ytx(titleKey), label, items,
                stats = { cardStats(type, it) },
                onReveal = { play(songOf(type, items.first())) },
                onPick = { play(songOf(type, it)) },
            )
        }
    }
    // Top artists: "you listened to N artists, your five favourites are inside…"
    if (d.artists.isNotEmpty()) {
        cur = PvReq.of("artists", d.artists.first())
        teaser(tx("yr_artists_t", mapOf("n" to yrFmt(d.uniqueArtists))), tx("yr_pack_intro"), Icons.Rounded.Person, yrPulseShapes[2])
    }
    pack("artists", d.artists, "yr_pack_title", tx("yr_top_artists"))

    // Your #1 artist in the world: public Last.fm stats next to your own plays
    d.artists.firstOrNull()?.let { top ->
        cur = lastPv
        add(bg = PvReq.of("artists", top)) { YrWorldSlide(s, top, year) }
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
            YrSlide {
                Label(s, ytx("yr_st_h"))
                Spacer(Modifier.height(22.dp))
                // Fixed height: the label above does not jump when the verdict lands
                Box(Modifier.height(380.dp), contentAlignment = Alignment.Center) {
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
                            PulseBlob(170.dp, s.primaryContainer, MaterialShapes.Cookie12) {
                                Text("?", color = s.primary, fontSize = 88.sp, fontWeight = FontWeight.Black, lineHeight = 88.sp)
                            }
                        }
                    },
                    after = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when (kind) {
                    "tri" -> Box(Modifier.width(250.dp).height(150.dp), contentAlignment = Alignment.Center) {
                        YrImg(a1.name, "", "artists", 132.dp, Modifier.align(Alignment.CenterStart).graphicsLayer { rotationZ = -5f }, shapeIndex = 2)
                        YrImg(a2!!.name, "", "artists", 132.dp, Modifier.align(Alignment.CenterEnd).graphicsLayer { rotationZ = 5f }, shapeIndex = 5)
                        YrReveal(500, pop = true) { StatusHeart(s, 56.dp) }
                    }
                    "soul" -> Box(Modifier.width(190.dp).height(170.dp), contentAlignment = Alignment.Center) {
                        YrImg(a1.name, "", "artists", 160.dp, shapeIndex = 2)
                        YrReveal(500, pop = true, modifier = Modifier.align(Alignment.BottomEnd)) { StatusHeart(s, 58.dp) }
                    }
                    else -> PulseBlob(170.dp, s.primaryContainer, if (kind == "exp") MaterialShapes.Cookie9 else MaterialShapes.Cookie12) {
                        androidx.compose.material3.Icon(
                            if (kind == "exp") androidx.compose.material.icons.Icons.Rounded.Explore
                            else androidx.compose.material.icons.Icons.Rounded.AllInclusive,
                            null, tint = s.onPrimaryContainer, modifier = Modifier.size(76.dp),
                        )
                    }
                }
                Spacer(Modifier.height(26.dp))
                YrBlurTitle(
                    tx("yr_st_$kind"),
                    TextStyle(color = s.primary, fontSize = 34.sp, fontWeight = FontWeight.Black, lineHeight = 37.sp, textAlign = TextAlign.Center),
                    delayMs = 300,
                )
                Spacer(Modifier.height(12.dp))
                YrReveal(900) {
                    Text(
                        boldMarks(desc(), s.primary), textAlign = TextAlign.Center,
                        color = s.onPrimaryContainer, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp,
                    )
                }
                }
                    },
                )
                }
            }
        }
    }

    // Top tracks and top albums: same cards
    pack("tracks", d.tracks, "yr_pack_title_t", tx("yr_top_tracks"))

    // Your #1 song next to the whole world (Last.fm public numbers)
    d.tracks.firstOrNull()?.let { top ->
        cur = lastPv
        add(bg = PvReq.of("tracks", top)) { YrSongWorldSlide(s, top, year) }
    }
    // Hidden gem: the song of your top 15 that the fewest people listen to
    if (d.tracks.size >= 5) {
        cur = lastPv
        add { YrGemSlide(s, d.tracks.take(15)) }
    }
    pack("albums", d.albums, "yr_pack_title_a", tx("yr_top_albums"))

    // 5. Month by month
    val maxM = d.monthly.fold(0) { m, v -> if (v > m) v else m }
    val bestMonth = d.monthly.indexOf(maxM)
    cur = d.monthTrack?.let { PvReq.of("tracks", it) } ?: uniqT(d.busiestTrack)
    add {
        YrSlide {
            Label(s, ytx("yr_months_h"))
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth().height(170.dp), verticalAlignment = Alignment.Bottom) {
                for (i in 0 until 12) {
                    val f = if (maxM == 0) 0f else d.monthly[i].toFloat() / maxM
                    Column(Modifier.weight(1f).padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            AnimatedBar(
                                f.coerceIn(0.02f, 1f), 500 + i * 80, 6,
                                if (i == bestMonth) s.primary else s.primary.copy(alpha = 0.35f),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (i < months.size) months[i].take(1) else "",
                            color = yrSoft(s), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                ytx("yr_best_month", mapOf("m" to monthFull(bestMonth), "n" to yrFmt(maxM))),
                textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
            )
            val bd = d.busiestDay
            if (bd != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    ytx("yr_best_day", mapOf("d" to dayLabel(bd), "n" to yrFmt(d.busiestDayCount))),
                    textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 14.sp,
                )
            }
            d.monthTrack?.let { CtxTrack(s, tx("yr_ctx_month", mapOf("m" to monthFull(bestMonth))), it) }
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
        YrSlide {
            Label(s, ytx("yr_when_h"))
            Spacer(Modifier.height(14.dp))
            YrBlurTitle(
                ytx("yr_p_${persona.first}"),
                TextStyle(color = s.primary, fontSize = 28.sp, fontWeight = FontWeight.Black),
                delayMs = 150,
            )
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth().height(110.dp), verticalAlignment = Alignment.Bottom) {
                for (h in 0 until 24) {
                    val f = if (maxH == 0) 0f else d.hourly[h].toFloat() / maxH
                    Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 1.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(f.coerceIn(0.03f, 1f)).clip(RoundedCornerShape(3.dp))
                                .background(if (h == peakHour) s.primary else s.primary.copy(alpha = 0.35f)),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                for (t in listOf("0h", "6h", "12h", "18h", "23h")) Text(t, color = yrSoft(s), fontSize = 10.sp)
            }
            Spacer(Modifier.height(22.dp))
            Text(
                ytx("yr_peak", mapOf("h" to "$peakHour", "d" to if (favDay in weekdays.indices) weekdays[favDay] else "")),
                textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
            )
            d.peakTrack?.let { CtxTrack(s, tx("yr_ctx_peak"), it) }
        }
    }

    // 7. Consistency
    cur = uniqT(if (d.tracksAll.size > 8) d.tracksAll[4 + Random(year + 7).nextInt(min(25, d.tracksAll.size - 4))] else null)
    add {
        YrSlide {
            Label(s, ytx("yr_streak_h"))
            Spacer(Modifier.height(22.dp))
            YrCountUp(d.longestStreak, TextStyle(color = s.primary, fontSize = 72.sp, fontWeight = FontWeight.Black, lineHeight = 72.sp), delayMs = 300, durationMs = 1400)
            Spacer(Modifier.height(6.dp))
            Text(
                tx("yr_streak", mapOf("n" to "${d.longestStreak}")),
                textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                ytx("yr_active", mapOf("n" to "${d.activeDays}", "t" to "${d.daysInRange}")),
                textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 14.sp,
            )
        }
    }

    // 7a. Streak song and the biggest single day song
    val streakT = d.streakTrack
    if (streakT != null && d.longestStreak > 1) {
        cur = PvReq.of("tracks", streakT)
        add(hero = true) { TrackSlide(ytx("yr_flame_h"), streakT, streakT.count, ytx("yr_flame_s", mapOf("n" to "${d.longestStreak}")), heroFg) }
    }
    val dayT = d.dayRecord
    if (dayT != null && dayT.count >= 2) {
        cur = PvReq.of("tracks", dayT)
        add(hero = true) { TrackSlide(ytx("yr_day_h"), dayT, dayT.count, tx("yr_day_s", mapOf("d" to d.dayRecordDate)), heroFg) }
    }

    // 7b. Where the plays go
    if (d.artistsWide.size > 1) {
        val firstName = d.artists.firstOrNull()?.name
        cur = d.artistTrack?.let { PvReq.of("tracks", it) }
            ?: PvReq.of("artists", d.artistsWide.firstOrNull { firstName == null || it.name != firstName } ?: d.artistsWide.first())
        add {
            YrSlide {
                Label(s, ytx("yr_share_h"))
                Spacer(Modifier.height(16.dp))
                ShareDonut(d.artistsWide, { it.name }, { it.count.toLong() })
                val at = d.artistTrack
                if (at != null && firstName != null) CtxTrack(s, tx("yr_ctx_artist", mapOf("a" to firstName)), at)
            }
        }
    }

    // 7c. Genres of the year: the radar of the Charts page, for the year picked (shareable as any slide)
    val g = genres
    if (g != null && g.tags.size >= 2) {
        cur = uniqT(d.tracksAll.firstOrNull { it.artist.equals(g.leadArtist, ignoreCase = true) })
        val top = g.tags.first()
        val pct = (top.count * 100.0 / g.tags.sumOf { it.count }.coerceAtLeast(1L)).let { kotlin.math.round(it).toInt() }
        val topName = top.name.replaceFirstChar { it.titlecase() }
        add {
            YrSlide {
                Label(s, ytx("yr_genres_h"))
                Spacer(Modifier.height(12.dp))
                YrBlurTitle(
                    topName,
                    TextStyle(color = s.primary, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center),
                    delayMs = 150,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    ytx("yr_genres_s", mapOf("p" to "$pct")),
                    textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(14.dp))
                Box(Modifier.widthIn(max = 300.dp).fillMaxWidth()) {
                    com.sanobld.laststats.ui.screens.charts.GenreChart(g.tags)
                }
                if (g.leadArtist.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        boldMarks(ytx("yr_genres_lead", mapOf("a" to g.leadArtist, "g" to topName)), s.primary),
                        textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 14.sp,
                    )
                }
            }
        }
    }

    // 8. Discoveries
    cur = d.discTrack?.let { PvReq.of("tracks", it) } ?: uniqT(d.randomTrack)
    add {
        YrSlide {
            Label(s, tx("yr_disc_h"))
            Spacer(Modifier.height(22.dp))
            val na = d.newArtists
            if (na != null) {
                YrCountUp(na, TextStyle(color = s.primary, fontSize = 72.sp, fontWeight = FontWeight.Black, lineHeight = 72.sp), delayMs = 300, durationMs = 1400)
                Spacer(Modifier.height(6.dp))
                Text(ytx("yr_new"), textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(18.dp))
            }
            Text(
                ytx("yr_unique", mapOf("a" to yrFmt(d.uniqueArtists), "t" to yrFmt(d.uniqueTracks))),
                textAlign = TextAlign.Center,
                color = if (na != null) yrSoft(s) else s.onPrimaryContainer,
                fontSize = if (na != null) 14.sp else 20.sp,
                fontWeight = if (na != null) FontWeight.SemiBold else FontWeight.ExtraBold,
            )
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
        val maxT = rows.first().total
        if (d.tracksAll.isNotEmpty()) cur = uniqT(d.tracksAll[(myRank - 1).coerceIn(0, d.tracksAll.size - 1)])
        add {
            YrSlide {
                Label(s, ytx("yr_friends_h"))
                Spacer(Modifier.height(10.dp))
                YrBlurTitle(rankLine(), TextStyle(color = s.primary, fontSize = 28.sp, fontWeight = FontWeight.Black), delayMs = 250)
                Spacer(Modifier.height(22.dp))
                // Podium for the top 3, then the others as bars (you are always shown)
                FriendPodium(s, rows.take(3), maxT)
                val rest = shown.filter { rows.indexOf(it) >= 3 }
                if (rest.isNotEmpty()) Spacer(Modifier.height(14.dp))
                rest.forEachIndexed { i, r ->
                    YrReveal(1300 + i * 150, modifier = Modifier.fillMaxWidth()) {
                        FriendBar(s, r, maxT, 1400 + i * 150, rows.indexOf(r) + 1)
                    }
                }
            }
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
            YrSlide {
                YrBlurTitle(ytx("yr_link_h"), TextStyle(color = s.primary, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center), delayMs = 100)
                Spacer(Modifier.height(4.dp))
                YrReveal(300) { Text(twin, textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(18.dp))
                YrLink(
                    s, friends.myImage, ytx("yr_you"), friends.images[twin] ?: "", twin, friends.shared, friends.sharedCount,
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
            YrSlide {
                YrBlurTitle(ytx("yr_tree_h"), TextStyle(color = s.primary, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center), delayMs = 100)
                Spacer(Modifier.height(4.dp))
                YrReveal(300) { Text(ytx("yr_tree_s"), textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(14.dp))
                YrTree(s, friends.myImage, branches)
            }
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
    add { YrSlide(summary) }
    return out
}

// ── Pieces ───────────────────────────────────────────────────────────────────

/** Text with **bold** parts in the accent colour. */
private fun boldMarks(text: String, accent: Color): androidx.compose.ui.text.AnnotatedString =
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
private fun StatusHeart(s: ColorScheme, size: androidx.compose.ui.unit.Dp) {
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

@Composable
private fun Label(s: ColorScheme, t: String) {
    Text(t.uppercase(), textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
}

/** Bar that grows to [fraction] of the height of its box. */
@Composable
private fun AnimatedBar(fraction: Float, durationMs: Int, radius: Int, color: Color) {
    val skip = LocalYrInstant.current
    val p = remember(fraction) { Animatable(if (skip) fraction else 0f) }
    LaunchedEffect(fraction) {
        if (p.value != fraction) p.animateTo(fraction, tween(durationMs, easing = EaseOutCubic))
    }
    Box(Modifier.fillMaxWidth().fillMaxHeight(p.value.coerceIn(0.02f, 1f)).clip(RoundedCornerShape(radius.dp)).background(color))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SharedArtists(s: ColorScheme, names: List<String>) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        names.forEachIndexed { i, n ->
            YrReveal(1400 + i * 160) {
                Text(
                    n, color = s.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(s.primaryContainer).padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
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

@Composable
private fun FriendPodium(s: ColorScheme, top: List<YearFriendTotal>, maxT: Int) {
    // Same podium as the rankings page: 2 - 1 - 3, shaped pictures, rank badge, step with the rank inside
    val order = listOf(1, 0, 2).filter { it < top.size }
    val heights = listOf(96.dp, 128.dp, 78.dp)
    val sizes = listOf(56.dp, 68.dp, 48.dp)
    val shapes = listOf(0, 2, 7)
    val ladder = com.sanobld.laststats.ui.theme.podiumColors(s)
    val bars = ladder.map { it.first }
    val barsOn = ladder.map { it.second }
    val skip = LocalYrInstant.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        for ((col, di) in order.withIndex()) {
            val r = top[di]
            val me = r.name.isEmpty()
            val name = if (me) ytx("yr_you") else r.name
            val pos = listOf(1, 0, 2).indexOf(di)
            val h = remember { Animatable(if (skip) 1f else 0f) }
            LaunchedEffect(Unit) { if (h.value != 1f) h.animateTo(1f, tween(650 + col * 120, easing = EaseOutCubic)) }
            Column(
                Modifier.weight(1f).padding(horizontal = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
            ) {
                YrReveal(300 + col * 150) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            M3NetImage(url = r.image, size = sizes[pos], seed = name, shapeIndex = shapes[pos])
                            Box(
                                Modifier.align(Alignment.BottomEnd).size(22.dp).background(s.surface, CircleShape).padding(2.dp)
                                    .background(s.primary, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { com.sanobld.laststats.ui.components.BadgeNumber("${di + 1}", s.onPrimary) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            color = if (me) s.primary else s.onPrimaryContainer, fontSize = 12.sp,
                            fontWeight = if (me) FontWeight.Black else FontWeight.Bold,
                        )
                        Text("${yrFmt(r.total)} ${L.commonPlays}", color = yrSoft(s), fontSize = 10.sp, maxLines = 1)
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(heights[pos] * h.value)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                        .background(bars[di]),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Text(
                        "${di + 1}", Modifier.padding(top = 10.dp).graphicsLayer { alpha = h.value.coerceIn(0f, 1f) },
                        style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = barsOn[di],
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendBar(s: ColorScheme, r: YearFriendTotal, maxT: Int, delayMs: Int, rank: Int) {
    val me = r.name.isEmpty()
    val f = if (maxT == 0) 0f else r.total.toFloat() / maxT
    val skip = LocalYrInstant.current
    val p = remember(f) { Animatable(if (skip) f else 0f) }
    LaunchedEffect(f) {
        if (p.value != f) p.animateTo(f, tween(900 + delayMs / 4, easing = EaseOutCubic))
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$rank", Modifier.width(26.dp), color = if (me) s.primary else yrSoft(s), fontSize = 15.sp, fontWeight = FontWeight.Black)
            YrAvatar(r.image, if (me) ytx("yr_you") else r.name, 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                if (me) ytx("yr_you") else r.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = s.onPrimaryContainer, fontSize = 14.sp, fontWeight = if (me) FontWeight.Black else FontWeight.Bold,
            )
            YrCountUp(
                r.total, TextStyle(color = if (me) s.primary else yrSoft(s), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                delayMs = delayMs, durationMs = 1100,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.padding(start = 68.dp).clip(RoundedCornerShape(6.dp))) {
            M3LinearProgress(
                Modifier.fillMaxWidth(), value = p.value.coerceIn(0.02f, 1f), minHeight = 10.dp,
                color = if (me) s.primary else s.primary.copy(alpha = 0.4f),
                backgroundColor = s.primary.copy(alpha = 0.12f),
            )
        }
    }
}

// ── Hero slides: the cover fills the slide, the name is big in the middle ───

private fun heroFont(name: String): Float {
    val n = name.length
    return if (n <= 12) 54f else if (n <= 22) 44f else if (n <= 36) 36f else 28f
}

private fun heroShape(type: String) = if (type == "artists") 2 else if (type == "tracks") 4 else 0

/** Shapes for ranks 2 and below: never the shape of the #1 nor its look-alike. */
private fun listShape(type: String, i: Int): Int {
    val hero = heroShape(type)
    val pool = (0 until 8).filter { k -> k != hero && !((hero == 0 || hero == 4) && (k == 0 || k == 4)) }
    val off = if (type == "artists") 0 else if (type == "tracks") 2 else 4
    return pool[((i - 1 + off) % pool.size + pool.size) % pool.size]
}

@Composable
private fun HeroLabel(t: String, fg: Color) {
    Text(
        t.uppercase(), textAlign = TextAlign.Center, color = fg.copy(alpha = 0.88f), fontSize = 14.sp,
        fontWeight = FontWeight.ExtraBold, letterSpacing = 2.2.sp, style = androidx.compose.material3.LocalTextStyle.current.merge(TextStyle(shadow = hardShadow(fg))),
    )
}

@Composable
private fun HeroName(t: String, fg: Color) {
    YrReveal(350) {
        val size = heroFont(t)
        Text(
            t, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis, color = fg,
            fontSize = size.sp, fontWeight = FontWeight.Black, lineHeight = (size * 1.05f).sp,
            style = androidx.compose.material3.LocalTextStyle.current.merge(TextStyle(shadow = hardShadow(fg))),
        )
    }
}

@Composable
private fun HeroArtist(t: String, fg: Color) {
    if (t.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    YrReveal(650) {
        Text(
            t, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, color = fg.copy(alpha = 0.92f),
            fontSize = 20.sp, fontWeight = FontWeight.Bold, style = androidx.compose.material3.LocalTextStyle.current.merge(TextStyle(shadow = hardShadow(fg))),
        )
    }
}

@Composable
private fun TrackSlide(label: String, r: RankedEntry, bigN: Int, sub: String, fg: Color) {
    YrHeroSlide(
        center = {
            HeroLabel(label, fg)
            Spacer(Modifier.height(16.dp))
            HeroName(r.name, fg)
            HeroArtist(r.artist, fg)
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                YrCountUp(
                    bigN, TextStyle(color = fg, fontSize = 56.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp, shadow = hardShadow(fg)),
                    delayMs = 300, durationMs = 1400,
                )
                Text("×", color = fg, fontSize = 56.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp, style = androidx.compose.material3.LocalTextStyle.current.merge(TextStyle(shadow = hardShadow(fg))))
            }
            Spacer(Modifier.height(8.dp))
            YrReveal(900) {
                Text(
                    sub, textAlign = TextAlign.Center, color = fg.copy(alpha = 0.9f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.material3.LocalTextStyle.current.merge(TextStyle(shadow = hardShadow(fg))),
                )
            }
        },
    )
}

@Composable
private fun TopSlide(items: List<RankedEntry>, type: String, label: String, s: ColorScheme, fg: Color) {
    val first = items.first()
    val rest = items.drop(1).take(4)
    val list: @Composable () -> Unit = { RankList(rest, type, 2, 1300, fg) }
    YrHeroSlide(
        center = {
            HeroLabel(label, fg)
            Spacer(Modifier.height(16.dp))
            HeroName(first.name, fg)
            HeroArtist(first.artist, fg)
            Spacer(Modifier.height(10.dp))
            YrCountUp(
                first.count, TextStyle(color = fg, fontSize = 22.sp, fontWeight = FontWeight.Black, shadow = hardShadow(fg)),
                delayMs = 900, durationMs = 1000, fmt = { tx("yr_plays", mapOf("n" to yrFmt(it))) },
            )
        },
        bottom = if (rest.isEmpty()) null else list,
    )
}

/** Rows are revealed from the last to the first. */
@Composable
private fun RankList(items: List<RankedEntry>, type: String, startAt: Int, baseDelay: Int, fg: Color) {
    val instant = LocalYrInstant.current
    val cNum = fg.copy(alpha = 0.78f)
    val cSub = fg.copy(alpha = 0.78f)
    Column(Modifier.fillMaxWidth()) {
        items.forEachIndexed { i, e ->
            YrReveal(baseDelay + (items.size - 1 - i) * 240, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(vertical = if (instant) 3.dp else 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${startAt + i}", Modifier.width(28.dp), color = cNum, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    YrImg(e.name, e.artist, type, 46.dp, shapeIndex = listShape(type, i))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (e.artist.isNotEmpty()) {
                            Text(e.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = cSub, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(tx("yr_plays", mapOf("n" to yrFmt(e.count))), color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

/** You and your twin in two shapes, a line drawing from one to the other, your shared artists around. */
@Composable
private fun YrLink(s: ColorScheme, meUrl: String, meLabel: String, twinUrl: String, twin: String, shared: List<String>, sharedCount: Int, song: RankedEntry? = null) {
    val pulse = LocalYrPulse.current
    val instant = LocalYrInstant.current
    val line = remember { androidx.compose.animation.core.Animatable(if (instant) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (line.value < 1f) {
            kotlinx.coroutines.delay(650)
            line.animateTo(1f, androidx.compose.animation.core.tween(900, easing = EaseOutCubic))
        }
    }
    @Composable
    fun person(url: String, label: String, parity: Int) {
        // Just the profile picture in a circle, with a thin ring that beats with the music
        Box(
            Modifier.size(118.dp).graphicsLayer {
                val k = 1f + 0.03f * pulse.beat * (if (parity == 0) 1f else 0.8f)
                scaleX = k
                scaleY = k
            }.clip(androidx.compose.foundation.shape.CircleShape).background(s.primary),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(110.dp).clip(androidx.compose.foundation.shape.CircleShape)) {
                YrAvatarCircle(url, label, 110.dp)
            }
        }
    }
    val sentence = if (shared.size >= 2) {
        ytx("yr_link_s", mapOf("a" to shared[0], "b" to shared[1], "n" to "$sharedCount"))
    } else {
        ytx("yr_link_s1", mapOf("a" to (shared.firstOrNull() ?: twin), "n" to "$sharedCount"))
    }
    // Shrinks on narrow screens so the two pictures, the link and the artists always fit
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val k = (maxWidth.value / 290f).coerceAtMost(1f)
    Box(Modifier.size((290 * k).dp)) {
    Box(Modifier.requiredSize(290.dp).align(Alignment.Center).graphicsLayer { scaleX = k; scaleY = k }) {
        // The link: draws from you to your twin, then glows on each beat
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val a = Offset(65.dp.toPx(), 65.dp.toPx())
            val b = Offset(size.width - 65.dp.toPx(), size.height - 65.dp.toPx())
            val e = Offset(a.x + (b.x - a.x) * line.value, a.y + (b.y - a.y) * line.value)
            val glow = if (line.value >= 1f) pulse.beat else 0f
            drawLine(s.primary.copy(alpha = 0.25f + 0.3f * glow), a, e, strokeWidth = (10 + 8 * glow).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(s.primary, a, e, strokeWidth = 5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        YrReveal(200, pop = true, modifier = Modifier.align(Alignment.TopStart)) { person(meUrl, meLabel, 0) }
        YrReveal(450, pop = true, modifier = Modifier.align(Alignment.BottomEnd)) { person(twinUrl, twin, 1) }
        if (shared.isNotEmpty()) {
            YrReveal(1500, pop = true, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                YrImg(shared[0], "", "artists", 96.dp, Modifier.graphicsLayer { rotationZ = 5f }, shapeIndex = 5)
            }
        }
        if (shared.size > 1) {
            YrReveal(1700, pop = true, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                YrImg(shared[1], "", "artists", 96.dp, Modifier.graphicsLayer { rotationZ = -5f }, shapeIndex = 3)
            }
        }
    }
    }
    }
    Spacer(Modifier.height(22.dp))
    YrReveal(2100) {
        Text(
            boldMarks(sentence, s.primary), textAlign = TextAlign.Center,
            color = s.onPrimaryContainer, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp,
        )
    }
    if (song != null) {
        Spacer(Modifier.height(10.dp))
        YrReveal(2500) {
            Text(
                boldMarks(ytx("yr_link_t", mapOf("t" to song.name, "a" to song.artist)), s.primary), textAlign = TextAlign.Center,
                color = yrSoft(s), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp,
            )
        }
    }
}

/**
 * You in the middle, your most active friends around you, one branch to each. On each branch, what links you:
 * a song you both play (solid, glowing branch) or, failing that, an artist you share (dashed branch).
 * A dotted branch means nothing links you yet. A legend below names each friend and the link in words.
 */
@Composable
private fun YrTree(s: ColorScheme, meUrl: String, nodes: List<YearFriendLink>) {
    val instant = LocalYrInstant.current
    val pulse = LocalYrPulse.current
    val grow = remember { Animatable(if (instant) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (grow.value < 1f) {
            kotlinx.coroutines.delay(500)
            grow.animateTo(1f, tween(1500, easing = EaseOutCubic))
        }
    }
    val n = nodes.size
    // Friends around you, the first one on top; with an even count, the first pair sits left and right of the top
    val angles = List(n) { i ->
        val start = if (n % 2 == 0) -90.0 + 180.0 / n else -90.0
        (start + 360.0 * i / n) * kotlin.math.PI / 180.0
    }
    val box = 300f
    val cx = 150f
    val cy = 150f
    val radius = 118f
    val meSize = 84f
    val friendSize = 60f
    val coverSize = 30f
    // Where the cover sits on its branch: halfway between your picture and your friend's
    val coverR = (meSize / 2f + radius - friendSize / 2f) / 2f
    fun at(r: Float, a: Double) = Offset(cx + r * kotlin.math.cos(a).toFloat(), cy + r * kotlin.math.sin(a).toFloat())
    // Each branch starts a little after the one before
    fun branchGrow(i: Int): Float {
        val step = if (n > 1) 0.5f / (n - 1) else 0f
        return ((grow.value - i * step) / 0.5f).coerceIn(0f, 1f)
    }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    // The tree fits the width and, when the height is known, what is left under the title once the legend has its room:
    // it grows a little on wide screens (and in the shared picture) and shrinks on small ones
    val legendH = n * 46f + 14f
    val byWidth = maxWidth.value / box
    // In a shared picture the height is not bounded here: the room of the card is used instead (title and text above take ~90 dp)
    val room = com.sanobld.laststats.ui.components.LocalShareRoom.current
    val byHeight = when {
        constraints.hasBoundedHeight -> (maxHeight.value - legendH) / box
        room != null -> (room.value - 90f - legendH) / box
        else -> Float.MAX_VALUE
    }
    val k = minOf(byWidth, byHeight).coerceIn(0.55f, 1.2f)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size((box * k).dp)) {
                Box(Modifier.requiredSize(box.dp).align(Alignment.Center).graphicsLayer { scaleX = k; scaleY = k }) {
                    // Branches: solid for a song you both play, dashed for an artist you share, dotted when nothing links you yet
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val px = size.width / box
                        val glow = if (grow.value >= 1f) pulse.beat else 0f
                        nodes.forEachIndexed { i, node ->
                            val g = branchGrow(i)
                            if (g <= 0f) return@forEachIndexed
                            val a = at(meSize / 2f - 4f, angles[i])
                            val b = at(radius - friendSize / 2f + 4f, angles[i])
                            val e = Offset(a.x + (b.x - a.x) * g, a.y + (b.y - a.y) * g)
                            val pa = Offset(a.x * px, a.y * px)
                            val pe = Offset(e.x * px, e.y * px)
                            val linked = node.track.isNotEmpty() || node.artist.isNotEmpty()
                            when {
                                node.both -> {
                                    drawLine(s.primary.copy(alpha = 0.22f + 0.3f * glow), pa, pe, strokeWidth = (11 + 7 * glow) * px, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                    drawLine(s.primary, pa, pe, strokeWidth = 5 * px, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                }
                                linked -> drawLine(
                                    s.primary.copy(alpha = 0.8f), pa, pe, strokeWidth = 4 * px,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 8.dp.toPx())),
                                )
                                else -> drawLine(
                                    yrSoft(s).copy(alpha = 0.5f), pa, pe, strokeWidth = 3 * px,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 7.dp.toPx())),
                                )
                            }
                        }
                    }
                    // You, in the middle
                    YrReveal(200, pop = true, modifier = Modifier.offset((cx - meSize / 2f).dp, (cy - meSize / 2f).dp)) {
                        Box(
                            Modifier.size(meSize.dp).graphicsLayer {
                                val kk = 1f + 0.04f * pulse.beat
                                scaleX = kk
                                scaleY = kk
                            }.clip(CircleShape).background(s.primary),
                            contentAlignment = Alignment.Center,
                        ) { YrAvatarCircle(meUrl, ytx("yr_you"), (meSize - 8f).dp) }
                    }
                    nodes.forEachIndexed { i, node ->
                        val p = at(radius, angles[i])
                        val linked = node.track.isNotEmpty() || node.artist.isNotEmpty()
                        // The friend: picture in a ring, name below
                        val labelW = 80f
                        YrReveal(
                            650 + i * 180, pop = true,
                            modifier = Modifier.offset((p.x - labelW / 2f).dp, (p.y - friendSize / 2f).dp).width(labelW.dp),
                        ) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(friendSize.dp).clip(CircleShape)
                                        .background(if (node.both) s.primary else if (linked) s.primary.copy(alpha = 0.6f) else yrSoft(s).copy(alpha = 0.4f)),
                                    contentAlignment = Alignment.Center,
                                ) { YrAvatarCircle(node.image, node.name, (friendSize - 6f).dp) }
                                Text(
                                    node.name, color = s.onPrimaryContainer, fontSize = 12.sp, fontWeight = FontWeight.Black,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                        // What links you, sitting on the branch
                        if (linked) {
                            val c = at(coverR, angles[i])
                            YrReveal(
                                1300 + i * 180, pop = true,
                                modifier = Modifier.offset((c.x - coverSize / 2f).dp, (c.y - coverSize / 2f).dp),
                            ) {
                                if (node.both) {
                                    YrImg(node.track, node.artist, "tracks", coverSize.dp, shapeIndex = treeShape(i))
                                } else {
                                    YrImg(node.artist, "", "artists", coverSize.dp, shapeIndex = treeShape(i))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // Legend: who each branch goes to, and the song (or artist) on it
        nodes.forEachIndexed { i, node ->
            YrReveal(1900 + i * 140, modifier = Modifier.fillMaxWidth()) {
                YrTreeRow(s, node, i)
            }
        }
    }
    }
}

/** Shape of the picture on branch [i]: the same on the tree and in the legend. */
private fun treeShape(i: Int): Int = (i * 3 + 1) % yrPulseShapes.size

/** One line of the tree legend: the friend, their plays, and what links you to them. */
@Composable
private fun YrTreeRow(s: ColorScheme, node: YearFriendLink, i: Int) {
    val linked = node.track.isNotEmpty() || node.artist.isNotEmpty()
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        YrAvatarCircle(node.image, node.name, 34.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    node.name, color = s.onPrimaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Black,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    "  ·  " + tx("yr_plays", mapOf("n" to yrFmt(node.total))),
                    color = yrSoft(s), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                )
            }
            val line = when {
                node.both -> tx("yr_tree_both", mapOf("t" to node.track, "a" to node.artist))
                linked -> tx("yr_tree_artist", mapOf("a" to node.artist))
                else -> tx("yr_tree_none")
            }
            Text(
                line, color = if (node.both) s.primary else yrSoft(s), fontSize = 12.sp,
                fontWeight = if (node.both) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (linked) {
            Spacer(Modifier.width(10.dp))
            if (node.both) {
                YrImg(node.track, node.artist, "tracks", 34.dp, shapeIndex = treeShape(i))
            } else {
                YrImg(node.artist, "", "artists", 34.dp, shapeIndex = treeShape(i))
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
private fun YrWorldSlide(s: ColorScheme, top: RankedEntry, year: Int) {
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
    YrSlide {
        Label(s, tx("yr_world_h", mapOf("name" to top.name)))
        Spacer(Modifier.height(18.dp))
        YrReveal(200, pop = true) { YrImg(top.name, "", "artists", 150.dp, shapeIndex = 4) }
        Spacer(Modifier.height(22.dp))
        val a = info
        ShareMissing(a == null || a.listeners <= 0)
        if (a == null || a.listeners <= 0) {
            com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 48.dp)
        } else {
            YrCountUp(
                a.listeners.toInt(),
                TextStyle(color = s.primary, fontSize = 52.sp, fontWeight = FontWeight.Black, lineHeight = 52.sp),
                durationMs = 1200,
            )
            Text(
                tx("yr_world_listeners_x", mapOf("name" to top.name)), color = s.onPrimaryContainer, fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            YrReveal(1100) { YrWorldExplain(s, a.playCount, a.listeners, top.count, year, "yr_world_plays_x") }
        }
    }
}

/** Your #1 song: how many people play it on Last.fm, and how much more you play it than them. */
@Composable
private fun YrSongWorldSlide(s: ColorScheme, top: RankedEntry, year: Int) {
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
    YrSlide {
        Label(s, ytx("yr_song_world_h"))
        Spacer(Modifier.height(16.dp))
        YrReveal(150, pop = true) { YrImg(top.name, top.artist, "tracks", 140.dp, shapeIndex = 2) }
        Spacer(Modifier.height(10.dp))
        Text(top.name, color = s.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 2)
        Text(top.artist, color = yrSoft(s), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(18.dp))
        val t = info
        ShareMissing(t == null || t.listeners <= 0)
        if (t == null || t.listeners <= 0) {
            com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 48.dp)
        } else {
            YrCountUp(
                t.listeners.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                TextStyle(color = s.primary, fontSize = 48.sp, fontWeight = FontWeight.Black, lineHeight = 48.sp),
                durationMs = 1200,
            )
            Text(tx("yr_song_listeners_x"), color = s.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            YrReveal(1100) { YrWorldExplain(s, t.playCount, t.listeners, top.count, year, "yr_song_plays_x") }
        }
    }
}

/** The song of your top that the fewest people listen to on Last.fm: your hidden gem. */
@Composable
private fun YrGemSlide(s: ColorScheme, tracks: List<RankedEntry>) {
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
    YrSlide {
        Label(s, ytx("yr_gem_h"))
        Spacer(Modifier.height(18.dp))
        val g = gem
        ShareMissing(g == null)
        if (g == null) {
            com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 48.dp)
        } else {
            YrReveal(100, pop = true) { YrImg(g.first.name, g.first.artist, "tracks", 160.dp, shapeIndex = 5) }
            Spacer(Modifier.height(14.dp))
            Text(g.first.name, color = s.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 2)
            Text(g.first.artist, color = yrSoft(s), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(16.dp))
            YrReveal(700) {
                Text(
                    boldMarks(ytx("yr_gem_text", mapOf("n" to yrFmt(g.second.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()), "mine" to yrFmt(g.first.count))), s.primary),
                    textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp,
                )
            }
        }
    }
}

/**
 * Plain words for the public numbers: how many plays all the listeners made, how many times
 * one listener plays it on average, and how you compare (your plays of this year).
 */
@Composable
private fun YrWorldExplain(s: ColorScheme, plays: Long, listeners: Long, mine: Int, year: Int, playsKey: String) {
    fun f(v: Long) = yrFmt(v.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (plays > 0) {
            Text(
                boldMarks(tx(playsKey, mapOf("n" to f(plays))), s.primary),
                textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp,
            )
        }
        if (plays > 0 && listeners > 0 && mine > 0) {
            val avg = plays.toDouble() / listeners
            Spacer(Modifier.height(10.dp))
            Text(
                boldMarks(ytx("yr_world_avg", mapOf("avg" to f(kotlin.math.round(avg).toLong().coerceAtLeast(1)), "mine" to yrFmt(mine), "year" to "$year")), s.primary),
                textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp,
            )
            val x = mine / avg
            if (x >= 1.5) {
                Spacer(Modifier.height(8.dp))
                Text(
                    boldMarks(tx("yr_world_more", mapOf("x" to "${kotlin.math.round(x).toInt()}")), s.primary),
                    textAlign = TextAlign.Center, color = s.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                )
            }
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
