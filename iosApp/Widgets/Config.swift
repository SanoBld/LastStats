import AppIntents
import SwiftUI
import UIKit
import WidgetKit

enum WidgetStyle: String, AppEnum {
    case material, nothing

    static var typeDisplayRepresentation: TypeDisplayRepresentation = "widget_cfg_style"
    static var caseDisplayRepresentations: [WidgetStyle: DisplayRepresentation] = [
        .material: "Material You",
        .nothing: "Nothing",
    ]
}

/// The accent colours of the app (Appearance > Accent colour).
enum WidgetAccent: String, AppEnum {
    case purple, blue, green, red, orange, pink, teal

    static var typeDisplayRepresentation: TypeDisplayRepresentation = "widget_cfg_accent"
    static var caseDisplayRepresentations: [WidgetAccent: DisplayRepresentation] = [
        .purple: "accent_purple", .blue: "accent_blue", .green: "accent_green", .red: "accent_red",
        .orange: "accent_orange", .pink: "accent_pink", .teal: "accent_teal",
    ]

    var color: Color {
        switch self {
        case .purple: return Color(hex: 0x7C3AED)
        case .blue: return Color(hex: 0x1D4ED8)
        case .green: return Color(hex: 0x059669)
        case .red: return Color(hex: 0xDC2626)
        case .orange: return Color(hex: 0xD97706)
        case .pink: return Color(hex: 0xDB2777)
        case .teal: return Color(hex: 0x0F766E)
        }
    }
}

/// Set from the widget itself (touch and hold, Edit widget).
struct WidgetConfig: WidgetConfigurationIntent {
    static var title: LocalizedStringResource = "widget_cfg_title"
    static var description = IntentDescription("widget_cfg_desc")

    @Parameter(title: "widget_cfg_user")
    var username: String?

    @Parameter(title: "widget_cfg_style", default: .material)
    var style: WidgetStyle

    @Parameter(title: "widget_cfg_accent", default: .purple)
    var accent: WidgetAccent

    @Parameter(title: "widget_cfg_key")
    var apiKey: String?
}

struct StatsEntry: TimelineEntry {
    let date: Date
    let stats: WidgetStats
    let style: WidgetStyle
    let accent: WidgetAccent
    /// No username yet: the widget explains how to set it.
    var needsSetup = false
    var failed = false
    var trackArt: UIImage?
    var avatar: UIImage?
    var topImage: UIImage?
}

struct StatsProvider: AppIntentTimelineProvider {
    let needs: Needs

    func placeholder(in context: Context) -> StatsEntry {
        StatsEntry(date: Date(), stats: .sample, style: .material, accent: .purple)
    }

    func snapshot(for configuration: WidgetConfig, in context: Context) async -> StatsEntry {
        if context.isPreview || (configuration.username ?? "").isEmpty {
            return StatsEntry(date: Date(), stats: .sample, style: configuration.style, accent: configuration.accent)
        }
        return await entry(for: configuration)
    }

    func timeline(for configuration: WidgetConfig, in context: Context) async -> Timeline<StatsEntry> {
        let e = await entry(for: configuration)
        // Every 30 minutes; iOS may wait longer to save battery
        return Timeline(entries: [e], policy: .after(Date().addingTimeInterval(30 * 60)))
    }

    private func entry(for c: WidgetConfig) async -> StatsEntry {
        let user = (c.username ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        if user.isEmpty {
            return StatsEntry(date: Date(), stats: .sample, style: c.style, accent: c.accent, needsSetup: true)
        }
        let key = LastFm.key(c.apiKey, user: user)
        var stats: WidgetStats
        var failed = false
        do {
            stats = try await LastFm.load(user: user, apiKey: key, needs: needs)
        } catch {
            stats = LastFm.cached(user: user) ?? WidgetStats()
            failed = LastFm.cached(user: user) == nil
        }
        var e = StatsEntry(date: Date(), stats: stats, style: c.style, accent: c.accent, failed: failed)
        async let art = WidgetImages.fetch(stats.trackArt)
        async let avatar = WidgetImages.fetch(stats.avatar)
        async let top = WidgetImages.fetch(stats.topImage)
        e.trackArt = await art
        e.avatar = await avatar
        e.topImage = await top
        return e
    }
}
