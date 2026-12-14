import SwiftUI
import WidgetKit

// The LastStats widgets for iOS 17 and later, the same ones as on Android.
// Each widget asks for the Last.fm username in its settings (touch and hold, Edit widget).

@main
struct LastStatsWidgets: WidgetBundle {
    var body: some Widget {
        ScrobblesWidget()
        WeekWidget()
        LovedWidget()
        TodayWidget()
        StreakWidget()
        NowPlayingWidget()
        TopArtistWidget()
        CountersWidget()
        RecapWidget()
        CalendarWidget()
    }
}

struct ScrobblesWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.scrobbles", intent: WidgetConfig.self, provider: StatsProvider(needs: .base)) { TileView(entry: $0, tone: 0) }
            .configurationDisplayName("widget_label_scrobbles")
            .description("widget_desc_scrobbles")
            .supportedFamilies([.systemSmall])
            .contentMarginsDisabled()
    }
}

struct WeekWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.week", intent: WidgetConfig.self, provider: StatsProvider(needs: .base)) { TileView(entry: $0, tone: 1) }
            .configurationDisplayName("widget_label_weekly")
            .description("widget_desc_weekly")
            .supportedFamilies([.systemSmall])
            .contentMarginsDisabled()
    }
}

struct LovedWidget: Widget {
    var body: some WidgetConfiguration {
        // The loved tile shows the streak in its shape: it needs the last weeks
        AppIntentConfiguration(kind: "ls.loved", intent: WidgetConfig.self, provider: StatsProvider(needs: [.base, .month])) { TileView(entry: $0, tone: 2) }
            .configurationDisplayName("widget_label_loved")
            .description("widget_desc_loved")
            .supportedFamilies([.systemSmall])
            .contentMarginsDisabled()
    }
}

struct TodayWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.today", intent: WidgetConfig.self, provider: StatsProvider(needs: .base)) { TodayView(entry: $0) }
            .configurationDisplayName("widget_label_today")
            .description("widget_desc_today_card")
            .supportedFamilies([.systemSmall])
            .contentMarginsDisabled()
    }
}

struct StreakWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.streak", intent: WidgetConfig.self, provider: StatsProvider(needs: [.base, .month])) { StreakView(entry: $0) }
            .configurationDisplayName("widget_label_streak")
            .description("widget_desc_streak")
            .supportedFamilies([.systemSmall, .systemMedium])
            .contentMarginsDisabled()
    }
}

struct NowPlayingWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.now", intent: WidgetConfig.self, provider: StatsProvider(needs: .base)) { NowPlayingView(entry: $0) }
            .configurationDisplayName("widget_label_now_card")
            .description("widget_desc_now_card")
            .supportedFamilies([.systemMedium])
            .contentMarginsDisabled()
    }
}

struct TopArtistWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.topartist", intent: WidgetConfig.self, provider: StatsProvider(needs: [.base, .top])) { TopArtistView(entry: $0) }
            .configurationDisplayName("widget_label_top_artist")
            .description("widget_desc_top_artist")
            .supportedFamilies([.systemMedium])
            .contentMarginsDisabled()
    }
}

struct CountersWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.counters", intent: WidgetConfig.self, provider: StatsProvider(needs: .base)) { CountersView(entry: $0) }
            .configurationDisplayName("widget_label_counters")
            .description("widget_desc_counters")
            .supportedFamilies([.systemMedium, .systemLarge])
            .contentMarginsDisabled()
    }
}

struct RecapWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.recap", intent: WidgetConfig.self, provider: StatsProvider(needs: .base)) { RecapView(entry: $0) }
            .configurationDisplayName("widget_label_recap")
            .description("widget_desc_recap")
            .supportedFamilies([.systemMedium])
            .contentMarginsDisabled()
    }
}

struct CalendarWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "ls.calendar", intent: WidgetConfig.self, provider: StatsProvider(needs: [.base, .month])) { CalendarView(entry: $0) }
            .configurationDisplayName("widget_label_heatmap")
            .description("widget_desc_heatmap")
            .supportedFamilies([.systemMedium, .systemLarge])
            .contentMarginsDisabled()
    }
}
