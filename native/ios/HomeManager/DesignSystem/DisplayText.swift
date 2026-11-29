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
