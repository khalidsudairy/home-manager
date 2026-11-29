import Foundation

/// The app's language follows the system per-app language (Settings › Apps › Home Manager › Language).
/// SwiftUI switches the layout to right-to-left for Arabic on its own.
enum AppLanguage: String, Sendable {
    case en, ar

    static var current: AppLanguage {
        let preferred = Bundle.main.preferredLocalizations.first ?? "en"
        return preferred.hasPrefix("ar") ? .ar : .en
    }

    var isRTL: Bool { self == .ar }

    /// Gregorian calendar and Latin digits in both languages (DESIGN.md › Typography).
    var formattingLocale: Locale {
        switch self {
        case .en: Locale(identifier: "en_GB")
        case .ar: Locale(identifier: "ar_SA@calendar=gregorian;numbers=latn")
        }
    }

    var hijriLocale: Locale {
        switch self {
        case .en: Locale(identifier: "en@calendar=islamic-umalqura")
        case .ar: Locale(identifier: "ar_SA@calendar=islamic-umalqura;numbers=latn")
        }
    }
}

/// UI text from Localizable.xcstrings. Keys and wording come from src/i18n/strings.ts, so
/// placeholders keep the web's `{name}` form and plurals use the `_one/_two/_few/_many/_other` keys.
enum L {
    static func t(_ key: String, _ vars: [String: String] = [:]) -> String {
        let value = Bundle.main.localizedString(forKey: key, value: nil, table: nil)
        return fill(value, vars)
    }

    /// Text in a specific language whatever the app language (the bilingual clearance letter).
    static func t(_ key: String, lang: AppLanguage, _ vars: [String: String] = [:]) -> String {
        let bundle = Bundle.main.path(forResource: lang.rawValue, ofType: "lproj").flatMap(Bundle.init(path:)) ?? Bundle.main
        return fill(bundle.localizedString(forKey: key, value: nil, table: nil), vars)
    }

    /// Convenience for one placeholder.
    static func t(_ key: String, _ name: String, _ value: String) -> String {
        t(key, [name: value])
    }

    /// `plural('years', 3)` → "3 years" / "3 سنوات". `{n}` is filled with the number.
    static func plural(_ base: String, _ n: Int, _ vars: [String: String] = [:]) -> String {
        let category = pluralCategory(AppLanguage.current, n)
        let key = "\(base)_\(category)"
        var value = Bundle.main.localizedString(forKey: key, value: "\u{0}", table: nil)
        if value == "\u{0}" || value == key {
            value = Bundle.main.localizedString(forKey: "\(base)_other", value: nil, table: nil)
        }
        var all = vars
        all["n"] = String(n)
        return fill(value, all)
    }

    /// Same rules as `pluralCategory` in src/i18n/index.ts.
    static func pluralCategory(_ lang: AppLanguage, _ n: Int) -> String {
        if lang == .ar {
            if n == 1 { return "one" }
            if n == 2 { return "two" }
            let mod100 = n % 100
            if mod100 >= 3 && mod100 <= 10 { return "few" }
            if mod100 >= 11 && mod100 <= 99 { return "many" }
            return "other"
        }
        return n == 1 ? "one" : "other"
    }

    static func fill(_ template: String, _ vars: [String: String]) -> String {
        guard !vars.isEmpty, template.contains("{") else { return template }
        var out = template
        for (name, value) in vars {
            out = out.replacingOccurrences(of: "{\(name)}", with: value)
        }
        return out
    }
}
