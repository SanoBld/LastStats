import Foundation
import UIKit

/// Everything a LastStats widget can show, read straight from Last.fm by the widget itself
/// (the app and its widgets cannot share files in an unsigned build).
struct WidgetStats: Codable {
    var total: Int = 0
    var loved: Int = 0
    /// Plays per day, oldest first, today last.
    var days: [Int] = []
    var track: String = ""
    var artist: String = ""
    var playing: Bool = false
    var trackArt: String = ""
    var avatar: String = ""
    var topArtist: String = ""
    var topPlays: Int = 0
    var topImage: String = ""

    var today: Int { days.last ?? 0 }
    var week: Int { days.suffix(7).reduce(0, +) }
    var last7: [Int] {
        let w = Array(days.suffix(7))
        return Array(repeating: 0, count: max(0, 7 - w.count)) + w
    }
    var activeDays: Int { days.suffix(7).filter { $0 > 0 }.count }
    var average: Int { Int((Double(week) / 7.0).rounded()) }

    /// Days in a row with plays, ending today (or yesterday when nothing was played yet today).
    var streak: Int {
        var list = days
        if list.last == 0 { list.removeLast() }
        var n = 0
        for v in list.reversed() {
            if v > 0 { n += 1 } else { break }
        }
        return n
    }

    static let sample = WidgetStats(
        total: 48_213, loved: 812, days: [12, 30, 0, 44, 25, 61, 18, 9, 22, 35, 40, 0, 15, 28, 33, 47, 12, 0, 21, 36, 52, 18, 27, 31, 0, 14, 39, 45, 22, 17, 30, 41, 26, 19, 23],
        track: "Midnight City", artist: "M83", playing: true, topArtist: "Daft Punk", topPlays: 64
    )
}

/// What a widget needs: more days for the calendar and the streak, the top artist for its widget.
struct Needs: OptionSet {
    let rawValue: Int
    static let base = Needs(rawValue: 1)
    static let month = Needs(rawValue: 2)
    static let top = Needs(rawValue: 4)
}

enum LastFm {
    private static let root = "https://ws.audioscrobbler.com/2.0/"
    private static let store = UserDefaults.standard

    /// The person's own key, else one of the keys built into the app.
    static func key(_ own: String?, user: String) -> String {
        if let own, !own.trimmingCharacters(in: .whitespaces).isEmpty { return own.trimmingCharacters(in: .whitespaces) }
        let pool = WidgetKeys.pool.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        if pool.isEmpty { return "" }
        // Always the same key for the same person
        let i = (user.lowercased().unicodeScalars.reduce(0) { ($0 &* 31) &+ Int($1.value) } & Int.max) % pool.count
        return pool[i]
    }

    static func load(user: String, apiKey: String, needs: Needs) async throws -> WidgetStats {
        var s = WidgetStats()
        async let info = call(["method": "user.getinfo", "user": user], apiKey)
        async let loved = call(["method": "user.getlovedtracks", "user": user, "limit": "1"], apiKey)
        async let recent = call(["method": "user.getrecenttracks", "user": user, "limit": "1"], apiKey)

        let infoJson = try await info
        let u = infoJson["user"] as? [String: Any]
        s.total = int(u?["playcount"])
        s.avatar = image(u?["image"])
        let lovedJson: [String: Any]? = try? await loved
        let lovedAttr = (lovedJson?["lovedtracks"] as? [String: Any])?["@attr"] as? [String: Any]
        s.loved = int(lovedAttr?["total"])
        let recentJson: [String: Any]? = try? await recent
        if let rt = recentJson?["recenttracks"] as? [String: Any] {
            let first: [String: Any]? = (rt["track"] as? [[String: Any]])?.first ?? rt["track"] as? [String: Any]
            if let t = first {
                s.track = t["name"] as? String ?? ""
                s.artist = ((t["artist"] as? [String: Any])?["#text"] as? String) ?? ""
                s.playing = ((t["@attr"] as? [String: Any])?["nowplaying"] as? String) == "true"
                s.trackArt = image(t["image"])
            }
        }
        s.days = await days(user: user, apiKey: apiKey, count: needs.contains(.month) ? 35 : 8)
        if needs.contains(.top) {
            let top = try? await call(["method": "user.gettopartists", "user": user, "period": "7day", "limit": "1"], apiKey)
            if let a = ((top?["topartists"] as? [String: Any])?["artist"] as? [[String: Any]])?.first {
                s.topArtist = a["name"] as? String ?? ""
                s.topPlays = int(a["playcount"])
                s.topImage = await artistPhoto(s.topArtist)
            }
        }
        // Kept for when the network is down
        if let data = try? JSONEncoder().encode(s) { store.set(data, forKey: "last:\(user.lowercased())") }
        return s
    }

    /// The last values that loaded, for when Last.fm cannot be reached.
    static func cached(user: String) -> WidgetStats? {
        guard let data = store.data(forKey: "last:\(user.lowercased())") else { return nil }
        return try? JSONDecoder().decode(WidgetStats.self, from: data)
    }

    /// Plays of each of the last [count] days. A past day never changes: it is asked once, then kept.
    private static func days(user: String, apiKey: String, count: Int) async -> [Int] {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyy-MM-dd"
        var out = [Int](repeating: 0, count: count)
        await withTaskGroup(of: (Int, Int).self) { group in
            var running = 0
            for i in 0..<count {
                guard let start = cal.date(byAdding: .day, value: i - (count - 1), to: today) else { continue }
                let isToday = i == count - 1
                let k = "day:\(user.lowercased()):\(fmt.string(from: start))"
                if !isToday, store.object(forKey: k) != nil {
                    out[i] = store.integer(forKey: k)
                    continue
                }
                // A few requests at a time, to stay polite with Last.fm
                if running >= 4, let r = await group.next() {
                    out[r.0] = r.1
                    running -= 1
                }
                running += 1
                group.addTask {
                    let from = Int(start.timeIntervalSince1970)
                    let to = isToday ? Int(Date().timeIntervalSince1970) : from + 86_399
                    guard let r = try? await call([
                        "method": "user.getrecenttracks", "user": user, "limit": "1",
                        "from": String(from), "to": String(to),
                    ], apiKey) else { return (i, -1) }
                    let n = int(((r["recenttracks"] as? [String: Any])?["@attr"] as? [String: Any])?["total"])
                    if !isToday { store.set(n, forKey: k) }
                    return (i, n)
                }
            }
            for await r in group { out[r.0] = r.1 }
        }
        return out.map { max(0, $0) }
    }

    /// Artist photo from Deezer (Last.fm no longer gives artist pictures).
    private static func artistPhoto(_ name: String) async -> String {
        guard !name.isEmpty,
              var c = URLComponents(string: "https://api.deezer.com/search/artist") else { return "" }
        c.queryItems = [URLQueryItem(name: "q", value: name), URLQueryItem(name: "limit", value: "1")]
        guard let url = c.url,
              let result = try? await URLSession.shared.data(from: url),
              let j = try? JSONSerialization.jsonObject(with: result.0) as? [String: Any],
              let first = (j["data"] as? [[String: Any]])?.first else { return "" }
        return first["picture_medium"] as? String ?? ""
    }

    private static func call(_ params: [String: String], _ apiKey: String) async throws -> [String: Any] {
        var c = URLComponents(string: root)!
        c.queryItems = params.map { URLQueryItem(name: $0.key, value: $0.value) } + [
            URLQueryItem(name: "api_key", value: apiKey), URLQueryItem(name: "format", value: "json"),
        ]
        var req = URLRequest(url: c.url!)
        req.timeoutInterval = 15
        req.setValue("LastStats-Widget", forHTTPHeaderField: "User-Agent")
        let (data, _) = try await URLSession.shared.data(for: req)
        guard let j = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { throw URLError(.cannotParseResponse) }
        if j["error"] != nil { throw URLError(.userAuthenticationRequired) }
        return j
    }

    private static func int(_ v: Any?) -> Int {
        if let s = v as? String { return Int(s) ?? 0 }
        if let n = v as? Int { return n }
        return 0
    }

    /// Biggest picture of a Last.fm image list (empty when it is the grey star placeholder).
    private static func image(_ v: Any?) -> String {
        guard let list = v as? [[String: Any]] else { return "" }
        let url = (list.last?["#text"] as? String) ?? ""
        return url.contains("2a96cbd8b46e442fc41c2b86b821562f") ? "" : url
    }
}

/// Pictures downloaded for one timeline, small enough for the widget memory limit.
enum WidgetImages {
    static func fetch(_ url: String) async -> UIImage? {
        guard !url.isEmpty, let u = URL(string: url),
              let result = try? await URLSession.shared.data(from: u),
              let img = UIImage(data: result.0) else { return nil }
        return img.preparingThumbnail(of: CGSize(width: 240, height: 240)) ?? img
    }
}
