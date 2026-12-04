import SwiftUI
import UIKit

// Design tokens from docs/DESIGN.md (and src/theme/tokens.ts). Keep the three in sync.

extension Color {
    /// A color that follows light/dark mode.
    static func dynamic(light: UInt32, dark: UInt32, lightAlpha: Double = 1, darkAlpha: Double = 1) -> Color {
        Color(uiColor: UIColor { traits in
            traits.userInterfaceStyle == .dark ? UIColor(hex: dark, alpha: darkAlpha) : UIColor(hex: light, alpha: lightAlpha)
        })
    }

    init(hex: UInt32, alpha: Double = 1) {
        self.init(uiColor: UIColor(hex: hex, alpha: alpha))
    }

    /// Parses "#RRGGBB" (store tile colors). Falls back to gray.
    init(hexString: String) {
        let cleaned = hexString.trimmingCharacters(in: CharacterSet(charactersIn: "# "))
        self.init(hex: UInt32(cleaned, radix: 16) ?? 0x6A6A6A)
    }
}

extension UIColor {
    convenience init(hex: UInt32, alpha: Double = 1) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: alpha
        )
    }
}

/// Neutrals and status colors. Status colors are separate from the accent so "overdue"
/// looks the same whatever color a person picks.
enum Palette {
    static let bg = Color.dynamic(light: 0xFFFFFF, dark: 0x121212)
    static let ink = Color.dynamic(light: 0x222222, dark: 0xF5F5F5)
    static let muted = Color.dynamic(light: 0x6A6A6A, dark: 0xA3A3A3)
    static let line = Color.dynamic(light: 0xEBEBEB, dark: 0x262626)
    static let lineStrong = Color.dynamic(light: 0xDDDDDD, dark: 0x3A3A3A)
    static let soft = Color.dynamic(light: 0xF4F4F4, dark: 0x1F1F1F)
    static let shadow = Color.dynamic(light: 0x000000, dark: 0x000000, lightAlpha: 0.12, darkAlpha: 0.55)

    static let danger = Color.dynamic(light: 0xC62F2F, dark: 0xFF7A7A)
    static let dangerSoft = Color.dynamic(light: 0xFDE8E8, dark: 0x3A1C1C)
    static let warning = Color.dynamic(light: 0x9A5800, dark: 0xF2B24C)
    static let warningSoft = Color.dynamic(light: 0xFDF0DC, dark: 0x3A2C14)
    static let success = Color.dynamic(light: 0x1E7B45, dark: 0x4CC38A)
    static let successSoft = Color.dynamic(light: 0xE3F4EA, dark: 0x173226)

    /// Soft "photo" gradients used where a real photo is missing (avatars, cards).
    static let photoGradients: [(UInt32, UInt32)] = [
        (0xA3C6E3, 0x3A6890),
        (0xE2D3BF, 0x8A735C),
        (0xB9D7B0, 0x4F7A47),
        (0xE7C2C8, 0x9A5662),
        (0xCFC6E8, 0x5E5490),
        (0xE9D7A8, 0x9A7A2E),
        (0xBFD9D6, 0x3E7570),
        (0xD9CFC6, 0x6E6258),
    ]

    static func photoGradient(_ hue: Int) -> LinearGradient {
        let index = ((hue % photoGradients.count) + photoGradients.count) % photoGradients.count
        let pair = photoGradients[index]
        return LinearGradient(colors: [Color(hex: pair.0), Color(hex: pair.1)], startPoint: .topLeading, endPoint: .bottomTrailing)
    }
}

/// The 8 accent colors. Each has light and dark values (DESIGN.md › Accent colors).
enum AccentKey: String, CaseIterable, Codable, Sendable, Identifiable {
    case coral, tangerine, green, teal, ocean, indigo, plum, graphite

    var id: String { rawValue }

    struct Values: Sendable {
        var accent: UInt32
        var accentEnd: UInt32
        var accentText: UInt32
        var onAccent: UInt32
    }

    var light: Values {
        switch self {
        case .coral: Values(accent: 0xF2545B, accentEnd: 0xDC2F62, accentText: 0xD83A55, onAccent: 0xFFFFFF)
        case .tangerine: Values(accent: 0xEE6C1F, accentEnd: 0xC94A10, accentText: 0xB9470C, onAccent: 0xFFFFFF)
        case .green: Values(accent: 0x2C9A5A, accentEnd: 0x1D7745, accentText: 0x1C7A45, onAccent: 0xFFFFFF)
        case .teal: Values(accent: 0x0F9585, accentEnd: 0x0A6F66, accentText: 0x0B7C70, onAccent: 0xFFFFFF)
        case .ocean: Values(accent: 0x2F7CEB, accentEnd: 0x1C5BCB, accentText: 0x1F62D1, onAccent: 0xFFFFFF)
        case .indigo: Values(accent: 0x5A5CF0, accentEnd: 0x4136C9, accentText: 0x4A45DC, onAccent: 0xFFFFFF)
        case .plum: Values(accent: 0xA14FCF, accentEnd: 0x7B2FA6, accentText: 0x8A39B8, onAccent: 0xFFFFFF)
        case .graphite: Values(accent: 0x3D3D3D, accentEnd: 0x1A1A1A, accentText: 0x222222, onAccent: 0xFFFFFF)
        }
    }

    var dark: Values {
        switch self {
        case .coral: Values(accent: 0xF2545B, accentEnd: 0xDC2F62, accentText: 0xFF6F83, onAccent: 0xFFFFFF)
        case .tangerine: Values(accent: 0xF07A2E, accentEnd: 0xCC5216, accentText: 0xFF9A57, onAccent: 0xFFFFFF)
        case .green: Values(accent: 0x2FA562, accentEnd: 0x1F7F49, accentText: 0x57D08A, onAccent: 0xFFFFFF)
        case .teal: Values(accent: 0x12A08F, accentEnd: 0x0B776C, accentText: 0x3CCDB8, onAccent: 0xFFFFFF)
        case .ocean: Values(accent: 0x3B86F0, accentEnd: 0x2164D6, accentText: 0x78AAFF, onAccent: 0xFFFFFF)
        case .indigo: Values(accent: 0x6466F3, accentEnd: 0x4A3FD6, accentText: 0x9FA1FF, onAccent: 0xFFFFFF)
        case .plum: Values(accent: 0xA85AD6, accentEnd: 0x8236AE, accentText: 0xCB8CF0, onAccent: 0xFFFFFF)
        case .graphite: Values(accent: 0xEDEDED, accentEnd: 0xBDBDBD, accentText: 0xF5F5F5, onAccent: 0x121212)
        }
    }

    /// Fill of primary buttons and selected controls.
    var accent: Color { .dynamic(light: light.accent, dark: dark.accent) }
    var accentEnd: Color { .dynamic(light: light.accentEnd, dark: dark.accentEnd) }
    /// Text and icons on the background (readable contrast). Used as the app tint.
    var accentText: Color { .dynamic(light: light.accentText, dark: dark.accentText) }
    /// Text on top of `accent`.
    var onAccent: Color { .dynamic(light: light.onAccent, dark: dark.onAccent) }

    var gradient: LinearGradient {
        LinearGradient(colors: [accent, accentEnd], startPoint: .leading, endPoint: .trailing)
    }

    var labelKey: String { "accent_\(rawValue)" }
}

extension EnvironmentValues {
    /// The person's accent. Set once at the root from `Preferences.accent`.
    @Entry var accent: AccentKey = .coral
}

/// Corner radii (DESIGN.md › Shape and spacing).
enum Radius {
    static let photo: CGFloat = 14
    static let card: CGFloat = 14
    static let tile: CGFloat = 12
    static let button: CGFloat = 10
    static let sheet: CGFloat = 24
}

/// 4-point spacing scale; screen side padding is 20.
enum Space {
    static let xs: CGFloat = 4
    static let sm: CGFloat = 8
    static let md: CGFloat = 12
    static let lg: CGFloat = 16
    static let xl: CGFloat = 20
    static let xxl: CGFloat = 24
    static let screen: CGFloat = 20
    /// Readable width for detail content on iPad and large windows.
    static let readableWidth: CGFloat = 720
}

extension Tone {
    var foreground: Color {
        switch self {
        case .danger: Palette.danger
        case .warning: Palette.warning
        case .success: Palette.success
        case .neutral: Palette.ink
        case .accent: Palette.ink
        }
    }

    var background: Color {
        switch self {
        case .danger: Palette.dangerSoft
        case .warning: Palette.warningSoft
        case .success: Palette.successSoft
        case .neutral, .accent: Palette.soft
        }
    }
}
