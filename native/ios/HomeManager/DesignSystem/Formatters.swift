import Foundation

/// Numbers, money and dates in the app's language. Gregorian dates and Latin digits in both
/// languages; Hijri only where asked for (under the iqama expiry). Ports `makeI18n` in src/i18n/index.ts.
enum Fmt {
    private static let lang = AppLanguage.current

    nonisolated(unsafe) private static let numberFormatter: NumberFormatter = {
        let f = NumberFormatter()
        f.locale = Locale(identifier: "en_US")
        f.numberStyle = .decimal
        f.minimumFractionDigits = 0
        f.maximumFractionDigits = 2
        return f
    }()

    private static func dateFormatter(_ template: String, calendar: Calendar.Identifier = .gregorian, locale: Locale? = nil) -> DateFormatter {
        let f = DateFormatter()
        var cal = Calendar(identifier: calendar)
        cal.timeZone = .current
        f.calendar = cal
        f.locale = locale ?? lang.formattingLocale
        f.timeZone = .current
        f.setLocalizedDateFormatFromTemplate(template)
        return f
    }

    nonisolated(unsafe) private static let dayMonthYear = dateFormatter("dMMMy")
    nonisolated(unsafe) private static let dayMonthOnly = dateFormatter("dMMM")
    nonisolated(unsafe) private static let monthYearLong = dateFormatter("MMMMy")
    nonisolated(unsafe) private static let monthYearShort = dateFormatter("MMMy")
    nonisolated(unsafe) private static let monthLong = dateFormatter("MMMM")
    nonisolated(unsafe) private static let monthShort = dateFormatter("MMM")
    nonisolated(unsafe) private static let hijriFormatter = dateFormatter("dMMMMy", calendar: .islamicUmmAlQura, locale: lang.hijriLocale)
    nonisolated(unsafe) private static let relativeFormatter: RelativeDateTimeFormatter = {
        let f = RelativeDateTimeFormatter()
        f.locale = lang.formattingLocale
        f.unitsStyle = .full
        return f
    }()

    nonisolated(unsafe) private static let symbols: DateFormatter = {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = lang.formattingLocale
        return f
    }()

    /// Weekday names, Sunday first (index = `StaffTask.weekdays` value).
    static var shortWeekdays: [String] { symbols.shortWeekdaySymbols ?? [] }
    static var narrowWeekdays: [String] { symbols.veryShortWeekdaySymbols ?? [] }
    static var weekdays: [String] { symbols.weekdaySymbols ?? [] }

    /// "14:05" in the app's language.
    static func time(_ date: Date) -> String {
        timeFormatter.string(from: date)
    }

    nonisolated(unsafe) private static let timeFormatter = dateFormatter("jjmm")

    static func number(_ value: Double) -> String {
        numberFormatter.string(from: NSNumber(value: value)) ?? String(value)
    }

    /// "2,300 SAR" / "2,300 ر.س".
    static func money(_ value: Double) -> String {
        "\(number(value)) \(L.t("sar"))"
    }

    /// "−160 SAR" with a real minus sign.
    static func minusMoney(_ value: Double) -> String {
        "−\(money(value))"
    }

    /// "12 Mar 2027".
    static func date(_ iso: ISODate) -> String {
        guard Dates.isValidISODate(iso) else { return iso }
        return dayMonthYear.string(from: Dates.date(from: iso))
    }

    nonisolated(unsafe) private static let englishDate = dateFormatter("dMMMy", locale: AppLanguage.en.formattingLocale)
    nonisolated(unsafe) private static let arabicDate = dateFormatter("dMMMy", locale: AppLanguage.ar.formattingLocale)

    /// A date in a specific language (Gregorian, Latin digits), e.g. for the bilingual letter.
    static func date(_ iso: ISODate, lang: AppLanguage) -> String {
        guard Dates.isValidISODate(iso) else { return iso }
        return (lang == .ar ? arabicDate : englishDate).string(from: Dates.date(from: iso))
    }

    static func dayMonth(_ iso: ISODate) -> String {
        guard Dates.isValidISODate(iso) else { return iso }
        return dayMonthOnly.string(from: Dates.date(from: iso))
    }

    enum MonthStyle { case long, short }

    /// "March 2026", "Mar 2026", "March" or "Mar".
    static func month(_ key: MonthKey, _ style: MonthStyle = .long, withYear: Bool = true) -> String {
        guard Dates.isValidMonthKey(key) else { return key }
        let date = Dates.date(from: "\(key)-01")
        switch (style, withYear) {
        case (.long, true): return monthYearLong.string(from: date)
        case (.short, true): return monthYearShort.string(from: date)
        case (.long, false): return monthLong.string(from: date)
        case (.short, false): return monthShort.string(from: date)
        }
    }

    /// The Hijri (Umm al-Qura) date, e.g. "14 Ramadan 1448".
    static func hijri(_ iso: ISODate) -> String? {
        guard Dates.isValidISODate(iso) else { return nil }
        return hijriFormatter.string(from: Dates.date(from: iso))
    }

    /// "4 years, 7 months" / "4 سنوات و7 أشهر".
    static func duration(years: Int, months: Int) -> String {
        if years == 0 && months == 0 { return L.t("lessThanAMonth") }
        let y = years > 0 ? L.plural("years", years) : ""
        let m = months > 0 ? L.plural("months", months) : ""
        if !y.isEmpty && !m.isEmpty { return L.t("durationJoin", ["a": y, "b": m]) }
        return y.isEmpty ? m : y
    }

    /// "+12%" or "−5%".
    static func percent(_ fraction: Double) -> String {
        "\(fraction >= 0 ? "+" : "−")\(Int((abs(fraction) * 100).rounded()))%"
    }

    /// "2 hours ago".
    static func relative(_ date: Date, now: Date = .now) -> String {
        relativeFormatter.localizedString(for: date, relativeTo: now)
    }

    /// Parses an ISO 8601 date-time (with or without fractional seconds).
    static func timestamp(_ value: String) -> Date? {
        let withFraction = ISO8601DateFormatter()
        withFraction.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return withFraction.date(from: value) ?? ISO8601DateFormatter().date(from: value)
    }
}

/// Expiry copy shared by Home, the staff list and Papers (`expiryText` in status.ts).
enum ExpiryText {
    enum Kind { case document, contract, due }

    /// "Expires in 21 days", "Expired 3 days ago", or "Valid until 12 Mar 2027" when far away.
    /// `.due` is for maintenance: "Due in 9 days", "Overdue by 2 days".
    static func text(days: Int, date: ISODate, kind: Kind = .document) -> String {
        if kind == .due {
            if days == 0 { return L.t("dueToday") }
            if days < 0 { return L.plural("overdueDays", -days) }
            if days > 90 { return L.t("dueOn", "date", Fmt.date(date)) }
            return L.plural("dueInDays", days)
        }
        if days == 0 { return L.t("expiresToday") }
        if days < 0 { return L.plural(kind == .contract ? "endedDaysAgo" : "expiredDaysAgo", -days) }
        if days > 90 { return L.t("validUntil", "date", Fmt.date(date)) }
        return L.plural(kind == .contract ? "endsInDays" : "expiresInDays", days)
    }
}
