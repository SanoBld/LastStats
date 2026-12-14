import SwiftUI
import UIKit

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0
        )
    }
}

/// RGB maths on colours, as the Android widgets do.
private struct RGB {
    var r: Double, g: Double, b: Double

    init(_ c: Color) {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        UIColor(c).getRed(&r, green: &g, blue: &b, alpha: &a)
        self.r = Double(r); self.g = Double(g); self.b = Double(b)
    }

    init(r: Double, g: Double, b: Double) { self.r = r; self.g = g; self.b = b }

    var color: Color { Color(red: r, green: g, blue: b) }
    var luminance: Double { 0.299 * r + 0.587 * g + 0.114 * b }

    func mix(_ o: RGB, _ t: Double) -> RGB { RGB(r: r + (o.r - r) * t, g: g + (o.g - g) * t, b: b + (o.b - b) * t) }

    /// Same colour, hue turned by [deg] degrees.
    func turned(_ deg: Double) -> RGB {
        var h: CGFloat = 0, s: CGFloat = 0, v: CGFloat = 0, a: CGFloat = 0
        UIColor(red: r, green: g, blue: b, alpha: 1).getHue(&h, saturation: &s, brightness: &v, alpha: &a)
        let nh = (Double(h) + deg / 360.0).truncatingRemainder(dividingBy: 1.0)
        return RGB(UIColor(hue: nh, saturation: s, brightness: v, alpha: 1).swiftUI)
    }
}

private extension UIColor {
    var swiftUI: Color { Color(uiColor: self) }
}

/// Colours of the cards: Material You built from the accent, or the black and white of Nothing.
struct Palette {
    let surface: Color
    let container: Color
    let onContainer: Color
    let accentCard: Color
    let tertiaryCard: Color
    let secondaryCard: Color
    let accent: Color
    let muted: Color
    let nothing: Bool

    init(style: WidgetStyle, accent: WidgetAccent, dark: Bool) {
        if style == .nothing {
            nothing = true
            let red = Color(hex: 0xD71921)
            self.accent = red
            if dark {
                surface = .black
                // Nothing OS widgets: dark grey tiles, one red tile for the main value
                container = Color(hex: 0x1C1C1C)
                onContainer = .white
                accentCard = red
                tertiaryCard = Color(hex: 0x2A2A2A)
                secondaryCard = Color(hex: 0x1C1C1C)
                muted = Color(hex: 0xB1B3B3)
            } else {
                surface = .white
                // Light: white and black tiles, the red one for the main value
                container = Color(hex: 0xF2F2F2)
                onContainer = .black
                accentCard = red
                tertiaryCard = .black
                secondaryCard = .white
                muted = Color(hex: 0x5E5E5E)
            }
            return
        }
        nothing = false
        let seed = RGB(accent.color)
        let white = RGB(r: 1, g: 1, b: 1)
        let night = RGB(r: 0.07, g: 0.07, b: 0.09)
        let tertiary = seed.turned(60)
        let secondary = seed.mix(RGB(r: 0.5, g: 0.5, b: 0.5), 0.45)
        if dark {
            let s = night.mix(seed, 0.10)
            surface = s.color
            container = night.mix(seed, 0.24).color
            onContainer = white.mix(seed, 0.08).color
            self.accent = seed.mix(white, 0.35).color
            accentCard = seed.mix(white, 0.35).color
            tertiaryCard = s.mix(tertiary, 0.45).color
            secondaryCard = s.mix(secondary, 0.35).color
            muted = white.mix(seed, 0.2).mix(night, 0.3).color
        } else {
            let s = white.mix(seed, 0.06)
            surface = s.color
            container = white.mix(seed, 0.18).color
            onContainer = night.mix(seed, 0.25).color
            self.accent = seed.color
            accentCard = seed.color
            tertiaryCard = s.mix(tertiary, 0.30).color
            secondaryCard = s.mix(secondary, 0.24).color
            muted = night.mix(white, 0.4).color
        }
    }

    /// Text and shapes drawn on [bg]: dark on light colours, light on dark ones.
    func on(_ bg: Color) -> Color {
        let c = RGB(bg)
        return c.luminance > 0.55 ? RGB(r: 0, g: 0, b: 0).mix(c, 0.25).color : RGB(r: 1, g: 1, b: 1).mix(c, 0.08).color
    }
}

/// Material cookie and clover outlines: a circle with soft waves (a plain circle in the Nothing style).
struct Waves: Shape {
    var lobes: Int
    var depth: CGFloat
    var turn: CGFloat = 0

    func path(in rect: CGRect) -> Path {
        var p = Path()
        let r = min(rect.width, rect.height) / 2
        let c = CGPoint(x: rect.midX, y: rect.midY)
        let steps = 160
        for i in 0...steps {
            let a = CGFloat(i) / CGFloat(steps) * 2 * .pi
            let k = 1 - depth * (1 - cos(CGFloat(lobes) * a)) / 2
            let pt = CGPoint(x: c.x + r * k * cos(a - .pi / 2 + turn), y: c.y + r * k * sin(a - .pi / 2 + turn))
            if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
        }
        p.closeSubpath()
        return p
    }

    static func cookie9(_ nothing: Bool) -> Waves { Waves(lobes: 9, depth: nothing ? 0 : 0.16) }
    static func clover4(_ nothing: Bool) -> Waves { Waves(lobes: 4, depth: nothing ? 0 : 0.34, turn: .pi / 4) }
    static func cookie12(_ nothing: Bool) -> Waves { Waves(lobes: 12, depth: nothing ? 0 : 0.12) }
    static func sunny(_ nothing: Bool) -> Waves { Waves(lobes: 8, depth: nothing ? 0 : 0.10) }

    /// Shape of a counter: 0 main colour, 1 tertiary, 2 secondary, 3 container.
    static func tile(_ tone: Int, _ nothing: Bool) -> Waves {
        switch tone {
        case 0: return cookie9(nothing)
        case 1: return sunny(nothing)
        case 2: return clover4(nothing)
        default: return cookie12(nothing)
        }
    }
}

/// Fonts: the rounded system font for Material You; for Nothing, as Nothing OS 5.0: dot matrix numbers,
/// NType 82 titles, Geist text and Geist Mono labels. The font files come with the widget.
struct Fonts {
    let nothing: Bool

    func number(_ size: CGFloat) -> Font {
        nothing ? .custom("Ndot55Regular", size: size) : .system(size: size, weight: .bold, design: .rounded)
    }

    func title(_ size: CGFloat) -> Font {
        nothing ? .custom("NType82Regular", size: size) : .system(size: size, weight: .bold, design: .rounded)
    }

    func body(_ size: CGFloat) -> Font {
        nothing ? .custom("Geist-Regular", size: size) : .system(size: size, weight: .medium, design: .rounded)
    }

    func label(_ size: CGFloat) -> Font {
        nothing ? .custom("GeistMono-Regular", size: size - 1) : .system(size: size, weight: .medium, design: .rounded)
    }
}

func formatted(_ n: Int) -> String {
    let f = NumberFormatter()
    f.numberStyle = .decimal
    return f.string(from: NSNumber(value: n)) ?? String(n)
}

func tr(_ key: String) -> String { NSLocalizedString(key, comment: "") }

/// Narrow letters of the last seven days, oldest first.
func dayLetters() -> [String] {
    let f = DateFormatter()
    f.dateFormat = "EEEEE"
    let cal = Calendar.current
    return (0..<7).map { i in
        let d = cal.date(byAdding: .day, value: i - 6, to: Date()) ?? Date()
        return f.string(from: d).uppercased()
    }
}
