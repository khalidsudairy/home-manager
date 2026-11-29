import Foundation

/// "Stock checked 2 hours ago by Lakshmi" — same rules as the web shopping screen.
enum StockCheckText {
    struct Line: Equatable {
        var text: String
        /// Not checked for 3 days or more (or never).
        var stale: Bool
    }

    static func line(_ check: StockCheck?, now: Date = .now) -> Line {
        guard let check, let at = Fmt.timestamp(check.at) else {
            return Line(text: L.t("neverChecked"), stale: true)
        }
        let hours = max(Int(now.timeIntervalSince(at) / 3600), 0)
        if hours < 1 { return Line(text: L.t("justNow", "name", check.byName), stale: false) }
        if hours < 48 {
            return Line(text: L.t("stockCheckedAgo", ["ago": L.plural("hours", hours), "name": check.byName]), stale: false)
        }
        let days = hours / 24
        if days >= 3 { return Line(text: L.t("stockStale", "ago", L.plural("days", days)), stale: true) }
        return Line(text: L.t("stockCheckedAgo", ["ago": L.plural("days", days), "name": check.byName]), stale: false)
    }
}

/// Labels for asset and maintenance reminders (web keys `date_*` and `alertMaintenance`).
enum AssetAlertText {
    static func label(_ kind: AssetAlert.Kind) -> String {
        switch kind {
        case .warranty: L.t("date_warranty")
        case .istimara: L.t("date_istimara")
        case .insurance: L.t("date_insurance")
        case .fahas: L.t("date_fahas")
        case .oilChange: L.t("date_oil")
        case .maintenance: L.t("alertMaintenance")
        }
    }
}

/// The household's name (`useHouseholdName` / `useHouseholdNames` in data/hooks.ts).
enum HouseholdName {
    struct Letter: Equatable, Sendable {
        var en: String
        var ar: String
    }

    /// What the app shows: the Arabic name in Arabic when there is one, else the name, else "Our Home".
    static func display(name: String, nameAr: String, lang: AppLanguage = .current) -> String {
        if lang == .ar, !nameAr.isEmpty { return nameAr }
        return name.isEmpty ? L.t("ourHome", lang: lang) : name
    }

    static func display(_ preferences: Preferences, lang: AppLanguage = .current) -> String {
        display(name: preferences.householdName, nameAr: preferences.householdNameAr, lang: lang)
    }

    /// For the clearance letter: English text uses the name; Arabic text the Arabic name, then the
    /// name, then "منزلنا".
    static func letter(name: String, nameAr: String) -> Letter {
        Letter(en: name.isEmpty ? L.t("ourHome", lang: .en) : name,
               ar: nameAr.isEmpty ? (name.isEmpty ? L.t("ourHome", lang: .ar) : name) : nameAr)
    }
}
