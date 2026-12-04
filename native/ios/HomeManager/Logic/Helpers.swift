import Foundation

enum IDs {
    /// `<prefix>-<time36>-<random6>`, like `newId` in the web store.
    static func new(_ prefix: String, now: Date = .now) -> String {
        let millis = Int64(now.timeIntervalSince1970 * 1000)
        let time = String(millis, radix: 36)
        let alphabet = Array("0123456789abcdefghijklmnopqrstuvwxyz")
        var random = ""
        for _ in 0..<6 {
            random.append(alphabet.randomElement() ?? "0")
        }
        return "\(prefix)-\(time)-\(random)"
    }
}

enum Amounts {
    /// Parses a typed amount like "2,500" or "٢٥٠٠" → 2500. Returns nil for anything else.
    /// Port of `parseAmount` in src/components/status.ts (nil instead of NaN).
    static func parse(_ value: String) -> Double? {
        let arabicIndic: [Character: Character] = [
            "٠": "0", "١": "1", "٢": "2", "٣": "3", "٤": "4", "٥": "5", "٦": "6", "٧": "7", "٨": "8", "٩": "9",
            "۰": "0", "۱": "1", "۲": "2", "۳": "3", "۴": "4", "۵": "5", "۶": "6", "۷": "7", "۸": "8", "۹": "9",
            "٫": ".",
        ]
        var cleaned = ""
        for ch in value {
            if ch == "," || ch == "٬" || ch.isWhitespace { continue }
            cleaned.append(arabicIndic[ch] ?? ch)
        }
        guard cleaned.range(of: #"^[0-9]+(\.[0-9]+)?$"#, options: .regularExpression) != nil else { return nil }
        // A very long run of digits would be huge or infinite and crash `editable`.
        guard let amount = Double(cleaned), amount.isFinite, amount < 1e12 else { return nil }
        return amount
    }

    /// Like `parse`, but only for values above zero.
    static func positive(_ value: String) -> Double? {
        guard let amount = parse(value), amount > 0 else { return nil }
        return amount
    }

    /// Text for an amount field: "2300" or "87.5".
    static func editable(_ value: Double) -> String {
        // Int64(_:) traps on huge or infinite values (stored data isn't limited like typed text).
        value.rounded() == value && abs(value) < 1e15 ? String(Int64(value)) : String(value)
    }
}

/// Visual tone of a badge or status. Status colors never change with the accent (DESIGN.md).
enum Tone: Sendable, Equatable {
    case danger, warning, success, neutral, accent

    /// `toneForDays` in status.ts.
    init(days: Int) {
        switch ExpiryLevel(days: days) {
        case .expired, .soon: self = .danger
        case .upcoming: self = .warning
        case .ok: self = .success
        }
    }
}

extension String {
    /// nil for an empty string.
    var nonEmpty: String? { isEmpty ? nil : self }
}
