import SwiftUI
import UIKit
import WidgetKit

// The same cards as the Android widgets: big rounded cards in the app colours, Material cookie and
// clover shapes, photos inside the shapes. In the Nothing style: black and white, circles, dot numbers.

struct Card<Content: View>: View {
    let entry: StatsEntry
    let background: (Palette) -> Color
    @ViewBuilder let content: (Palette, Fonts, Color) -> Content
    @Environment(\.colorScheme) var scheme

    var body: some View {
        let p = Palette(style: entry.style, accent: entry.accent, dark: scheme == .dark)
        let bg = background(p)
        let fg = bg == p.container ? p.onContainer : p.on(bg)
        let f = Fonts(nothing: p.nothing)
        Group {
            if entry.needsSetup {
                SetupView(fonts: f, fg: fg)
            } else if entry.failed {
                Text(tr("widget_error")).font(f.body(13)).foregroundStyle(fg.opacity(0.8)).padding(14)
            } else {
                content(p, f, fg)
            }
        }
        .containerBackground(for: .widget) { bg }
        .widgetURL(URL(string: "laststats://open"))
    }
}

private struct SetupView: View {
    let fonts: Fonts
    let fg: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Image(systemName: "person.crop.circle.badge.plus").font(.system(size: 22, weight: .semibold))
            Text(tr("widget_setup")).font(fonts.body(12)).minimumScaleFactor(0.7)
        }
        .foregroundStyle(fg)
        .padding(14)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }
}

/// A Material shape holding a value and, when it is big enough, a few words under it.
struct Badge: View {
    let shape: Waves
    let color: Color
    let value: String
    let caption: String
    let fonts: Fonts
    let palette: Palette

    var body: some View {
        GeometryReader { g in
            let s = min(g.size.width, g.size.height)
            let on = palette.on(color)
            ZStack {
                shape.fill(color)
                VStack(spacing: 1) {
                    Text(value).font(fonts.number(s * 0.30)).lineLimit(1).minimumScaleFactor(0.4)
                    if s >= 46 && !caption.isEmpty {
                        Text(caption).font(fonts.label(max(8, s * 0.13))).lineLimit(1).minimumScaleFactor(0.6).opacity(0.85)
                    }
                }
                .foregroundStyle(on)
                .padding(s * 0.17)
            }
            .frame(width: s, height: s)
        }
    }
}

/// A photo inside a shape, or the shape in a colour with a symbol when there is no photo.
struct ShapedPhoto: View {
    let image: UIImage?
    let shape: Waves
    let fill: Color
    let symbol: String
    let palette: Palette

    var body: some View {
        ZStack {
            if let image {
                Image(uiImage: image).resizable().scaledToFill().clipShape(shape)
            } else {
                shape.fill(fill)
                Image(systemName: symbol).font(.system(size: 14, weight: .bold)).foregroundStyle(palette.on(fill))
            }
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

/// Pill bars of the last seven days, today full colour.
struct WeekBars: View {
    let values: [Int]
    let fg: Color

    var body: some View {
        GeometryReader { g in
            let maxV = max(values.max() ?? 1, 1)
            let gap: CGFloat = 5
            let bw = (g.size.width - gap * 6) / 7
            HStack(alignment: .bottom, spacing: gap) {
                ForEach(0..<values.count, id: \.self) { i in
                    let v = values[i]
                    let h = max(min(bw, g.size.height), g.size.height * CGFloat(v) / CGFloat(maxV))
                    Capsule()
                        .fill(i == values.count - 1 ? fg : fg.opacity(v == 0 ? 0.22 : 0.45))
                        .frame(width: bw, height: h)
                }
            }
            .frame(width: g.size.width, height: g.size.height, alignment: .bottom)
        }
    }
}

private func tileColor(_ tone: Int, _ p: Palette) -> Color {
    switch tone {
    case 0: return p.accentCard
    case 1: return p.tertiaryCard
    case 2: return p.secondaryCard
    default: return p.container
    }
}

/// Second value of a counter, shown inside its shape (as on Android).
private func tileExtra(_ tone: Int, _ s: WidgetStats) -> (String, String) {
    switch tone {
    case 0: return ("+" + formatted(s.today), tr("widget_shape_today"))
    case 1: return ("\(s.activeDays)/7", tr("widget_shape_active"))
    case 2: return (formatted(s.streak), tr("widget_shape_streak"))
    default: return (formatted(s.average), tr("widget_shape_avg"))
    }
}

// MARK: - One counter

struct TileView: View {
    let entry: StatsEntry
    /// 0 total, 1 this week, 2 loved
    let tone: Int

    var body: some View {
        Card(entry: entry, background: { tileColor(tone, $0) }) { p, f, fg in
            let s = entry.stats
            let value = tone == 0 ? s.total : (tone == 1 ? s.week : s.loved)
            let label = tr(tone == 0 ? "widget_card_total" : (tone == 1 ? "widget_card_week" : "widget_card_loved"))
            let extra = tileExtra(tone, s)
            ZStack(alignment: .topTrailing) {
                VStack(alignment: .leading, spacing: 2) {
                    ShapedPhoto(image: entry.avatar, shape: .cookie12(p.nothing), fill: fg.opacity(0.18), symbol: "music.note", palette: p)
                        .frame(width: 26, height: 26)
                    Spacer(minLength: 0)
                    Text(formatted(value)).font(f.number(30)).lineLimit(1).minimumScaleFactor(0.4)
                    Text(label).font(f.label(12)).lineLimit(1).opacity(0.8)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                Badge(shape: .tile(tone, p.nothing), color: fg.opacity(0.92), value: extra.0, caption: extra.1, fonts: f, palette: p)
                    .frame(width: 66, height: 66)
            }
            .foregroundStyle(fg)
            .padding(12)
        }
    }
}

// MARK: - Today

struct TodayView: View {
    let entry: StatsEntry

    var body: some View {
        Card(entry: entry, background: { $0.accentCard }) { p, f, fg in
            VStack(alignment: .leading, spacing: 4) {
                ShapedPhoto(image: entry.trackArt, shape: .cookie12(p.nothing), fill: fg.opacity(0.18), symbol: "music.note", palette: p)
                    .frame(width: 28, height: 28)
                Text(tr("widget_card_today")).font(f.label(13)).opacity(0.8)
                Text(formatted(entry.stats.today)).font(f.number(34)).lineLimit(1).minimumScaleFactor(0.4)
                WeekBars(values: entry.stats.last7, fg: fg)
            }
            .foregroundStyle(fg)
            .padding(16)
        }
    }
}

// MARK: - Streak

struct StreakView: View {
    let entry: StatsEntry
    @Environment(\.widgetFamily) var family

    var body: some View {
        Card(entry: entry, background: { $0.tertiaryCard }) { p, f, fg in
            let s = entry.stats
            HStack(spacing: 14) {
                ZStack {
                    Waves.cookie9(p.nothing).fill(fg)
                    Text(formatted(s.streak)).font(f.number(34)).lineLimit(1).minimumScaleFactor(0.4)
                        .foregroundStyle(p.on(fg)).padding(14)
                }
                .aspectRatio(1, contentMode: .fit)
                if family != .systemSmall {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(tr("widget_card_streak")).font(f.title(16)).lineLimit(2)
                        HStack(spacing: 6) {
                            ForEach(0..<7, id: \.self) { i in
                                Circle().fill(s.last7[i] > 0 ? fg : fg.opacity(0.22)).frame(width: 12, height: 12)
                            }
                        }
                        Text(String(format: tr("widget_card_today_short"), formatted(s.today))).font(f.label(12)).opacity(0.8)
                    }
                }
            }
            .foregroundStyle(fg)
            .padding(14)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        }
    }
}

// MARK: - Now playing

struct NowPlayingView: View {
    let entry: StatsEntry

    var body: some View {
        Card(entry: entry, background: { $0.secondaryCard }) { p, f, fg in
            let s = entry.stats
            HStack(spacing: 12) {
                ShapedPhoto(image: entry.trackArt, shape: .cookie9(p.nothing), fill: p.accent, symbol: "music.note", palette: p)
                VStack(alignment: .leading, spacing: 4) {
                    if s.track.isEmpty {
                        Text(tr("widget_no_scrobble")).font(f.title(15))
                    } else {
                        HStack(spacing: 5) {
                            if s.playing { Image(systemName: "waveform").font(.system(size: 10, weight: .bold)) }
                            Text(tr(s.playing ? "widget_card_now" : "widget_card_last")).font(f.label(11)).lineLimit(1)
                        }
                        .padding(.horizontal, 9).padding(.vertical, 4)
                        .foregroundStyle(s.playing ? p.on(p.accent) : fg)
                        .background(Capsule().fill(s.playing ? p.accent : fg.opacity(0.12)))
                        Text(s.track).font(f.title(17)).lineLimit(1)
                        Text(s.artist).font(f.body(13)).lineLimit(1).opacity(0.75)
                    }
                }
                Spacer(minLength: 0)
            }
            .foregroundStyle(fg)
            .padding(14)
        }
    }
}

// MARK: - Top artist of the week

struct TopArtistView: View {
    let entry: StatsEntry

    var body: some View {
        Card(entry: entry, background: { $0.container }) { p, f, fg in
            let s = entry.stats
            HStack(spacing: 12) {
                ShapedPhoto(image: entry.topImage, shape: .clover4(p.nothing), fill: p.accent, symbol: "music.mic", palette: p)
                VStack(alignment: .leading, spacing: 3) {
                    Text(tr("widget_card_top")).font(f.label(11.5)).opacity(0.75)
                    Text(s.topArtist.isEmpty ? tr("widget_no_scrobble") : s.topArtist).font(f.title(18)).lineLimit(1)
                    if s.topPlays > 0 {
                        Text(String(format: tr("widget_card_plays"), formatted(s.topPlays))).font(f.body(12)).opacity(0.75)
                    }
                }
                Spacer(minLength: 0)
            }
            .foregroundStyle(fg)
            .padding(14)
        }
    }
}

// MARK: - Four counters

struct CountersView: View {
    let entry: StatsEntry

    var body: some View {
        Card(entry: entry, background: { $0.surface }) { p, f, _ in
            let s = entry.stats
            let tiles: [(String, Int, Int)] = [
                (tr("widget_card_total"), s.total, 0),
                (tr("widget_card_week"), s.week, 1),
                (tr("widget_card_loved"), s.loved, 2),
                (tr("widget_card_today"), s.today, 3),
            ]
            Grid(horizontalSpacing: 8, verticalSpacing: 8) {
                ForEach(0..<2, id: \.self) { row in
                    GridRow {
                        ForEach(0..<2, id: \.self) { col in
                            let t = tiles[row * 2 + col]
                            CounterTile(label: t.0, value: t.1, tone: t.2, stats: s, palette: p, fonts: f)
                        }
                    }
                }
            }
            .padding(8)
        }
    }
}

private struct CounterTile: View {
    let label: String
    let value: Int
    let tone: Int
    let stats: WidgetStats
    let palette: Palette
    let fonts: Fonts

    var body: some View {
        let bg = tileColor(tone, palette)
        let fg = tone == 3 ? palette.onContainer : palette.on(bg)
        let extra = tileExtra(tone, stats)
        ZStack(alignment: .topTrailing) {
            VStack(alignment: .leading, spacing: 0) {
                Text(label).font(fonts.label(11.5)).lineLimit(1).opacity(0.8).padding(.trailing, 40)
                Spacer(minLength: 0)
                Text(formatted(value)).font(fonts.number(24)).lineLimit(1).minimumScaleFactor(0.4)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            Badge(shape: .tile(tone, palette.nothing), color: fg.opacity(0.92), value: extra.0, caption: extra.1, fonts: fonts, palette: palette)
                .frame(width: 40, height: 40)
        }
        .foregroundStyle(fg)
        .padding(10)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(bg))
    }
}

// MARK: - Recap

struct RecapView: View {
    let entry: StatsEntry

    var body: some View {
        Card(entry: entry, background: { $0.secondaryCard }) { p, f, fg in
            let s = entry.stats
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 10) {
                    ShapedPhoto(image: entry.trackArt, shape: .cookie9(p.nothing), fill: p.accent, symbol: "music.note", palette: p)
                        .frame(width: 40, height: 40)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(s.track.isEmpty ? tr("widget_no_scrobble") : s.track).font(f.title(14)).lineLimit(1)
                        if !s.artist.isEmpty { Text(s.artist).font(f.body(12)).lineLimit(1).opacity(0.75) }
                    }
                }
                .foregroundStyle(fg)
                HStack(spacing: 6) {
                    RecapTile(label: tr("widget_recap_total"), value: s.total, bg: p.accentCard, fg: p.on(p.accentCard), fonts: f)
                    RecapTile(label: tr("widget_recap_week"), value: s.week, bg: p.tertiaryCard, fg: p.on(p.tertiaryCard), fonts: f)
                    RecapTile(label: tr("widget_recap_loved"), value: s.loved, bg: p.container, fg: p.onContainer, fonts: f)
                }
            }
            .padding(14)
        }
    }
}

private struct RecapTile: View {
    let label: String
    let value: Int
    let bg: Color
    let fg: Color
    let fonts: Fonts

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Spacer(minLength: 0)
            Text(formatted(value)).font(fonts.number(22)).lineLimit(1).minimumScaleFactor(0.4)
            Text(label).font(fonts.label(10)).lineLimit(1).opacity(0.8)
        }
        .foregroundStyle(fg)
        .padding(9)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(bg))
    }
}

// MARK: - Calendar

struct CalendarView: View {
    let entry: StatsEntry

    var body: some View {
        Card(entry: entry, background: { $0.container }) { p, f, fg in
            let s = entry.stats
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text(tr("widget_card_calendar")).font(f.label(12)).opacity(0.8)
                    Spacer()
                    Text(formatted(s.today)).font(f.number(15))
                }
                HeatGrid(days: s.days, empty: fg.opacity(0.10), base: p.container, accent: p.accent)
            }
            .foregroundStyle(fg)
            .padding(14)
        }
    }
}

/// One square per day, newest on the right, Monday on top.
private struct HeatGrid: View {
    let days: [Int]
    let empty: Color
    let base: Color
    let accent: Color

    var body: some View {
        GeometryReader { g in
            let gap: CGFloat = 3
            let cell = max(4, min(22, (g.size.height - 6 * gap) / 7))
            let cols = max(2, min(53, Int((g.size.width + gap) / (cell + gap))))
            let weekday = (Calendar.current.component(.weekday, from: Date()) + 5) % 7 // Monday = 0
            let maxV = max(days.max() ?? 1, 1)
            HStack(spacing: gap) {
                ForEach(0..<cols, id: \.self) { col in
                    VStack(spacing: gap) {
                        ForEach(0..<7, id: \.self) { row in
                            let back = (cols - 1 - col) * 7 + (weekday - row)
                            let idx = days.count - 1 - back
                            let n = back >= 0 && idx >= 0 ? days[idx] : 0
                            RoundedRectangle(cornerRadius: cell * 0.3, style: .continuous)
                                .fill(back < 0 ? Color.clear : color(n, maxV))
                                .frame(width: cell, height: cell)
                        }
                    }
                }
            }
            .frame(width: g.size.width, height: g.size.height)
        }
    }

    private func color(_ n: Int, _ maxV: Int) -> Color {
        if n == 0 { return empty }
        let r = Double(n) / Double(maxV)
        return accent.opacity(r > 0.75 ? 1 : (r > 0.5 ? 0.75 : (r > 0.25 ? 0.5 : 0.3)))
    }
}
