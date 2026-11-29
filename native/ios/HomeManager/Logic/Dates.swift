import Foundation

// Port of src/lib/dates.ts. Dates are plain strings so data stays timezone-free.
// ISO date: 'YYYY-MM-DD'. Month key: 'YYYY-MM'. All arithmetic is on the proleptic Gregorian
// calendar with integer day numbers, so results never depend on the device calendar or time zone.

typealias ISODate = String
typealias MonthKey = String

enum Dates {
    struct YMD: Equatable, Sendable {
        var year: Int
        var month: Int
        var day: Int
    }

    // MARK: Day numbers (days since 1970-01-01), Howard Hinnant's civil-date algorithms.

    static func dayNumber(_ d: YMD) -> Int {
        // Normalise month overflow the way JS `new Date(y, m, d)` does.
        var y = d.year
        var m = d.month
        if m < 1 || m > 12 {
            let total = y * 12 + (m - 1)
            y = Int((Double(total) / 12).rounded(.down))
            m = total - y * 12 + 1
        }
        let yy = m <= 2 ? y - 1 : y
        let era = (yy >= 0 ? yy : yy - 399) / 400
        let yoe = yy - era * 400
        let mp = (m + 9) % 12
        let doy = (153 * mp + 2) / 5
        let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146_097 + doe - 719_468 + (d.day - 1)
    }

    static func civil(fromDayNumber z0: Int) -> YMD {
        let z = z0 + 719_468
        let era = (z >= 0 ? z : z - 146_096) / 146_097
        let doe = z - era * 146_097
        let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365
        let y = yoe + era * 400
        let doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        let mp = (5 * doy + 2) / 153
        let d = doy - (153 * mp + 2) / 5 + 1
        let m = mp < 10 ? mp + 3 : mp - 9
        return YMD(year: m <= 2 ? y + 1 : y, month: m, day: d)
    }

    static func daysInMonth(year: Int, month: Int) -> Int {
        switch month {
        case 1, 3, 5, 7, 8, 10, 12: 31
        case 4, 6, 9, 11: 30
        default: (year % 4 == 0 && year % 100 != 0) || year % 400 == 0 ? 29 : 28
        }
    }

    // MARK: Formatting and parsing

    static func pad(_ n: Int) -> String { n < 10 && n >= 0 ? "0\(n)" : "\(n)" }

    static func format(_ d: YMD) -> ISODate {
        let y = String(d.year)
        let year = d.year >= 0 && d.year < 1000 ? String(repeating: "0", count: 4 - y.count) + y : y
        return "\(year)-\(pad(d.month))-\(pad(d.day))"
    }

    /// Like `parseISODate` in dates.ts: missing or bad parts become 1 (month 1, day 1).
    static func parse(_ iso: ISODate) -> YMD {
        let parts = iso.split(separator: "-", omittingEmptySubsequences: false).map { Int($0) ?? 0 }
        let y = parts.first ?? 1970
        let m = parts.count > 1 && parts[1] != 0 ? parts[1] : 1
        let d = parts.count > 2 && parts[2] != 0 ? parts[2] : 1
        // Normalise overflow (e.g. Feb 30 → Mar 2) the way JS Date does.
        return civil(fromDayNumber: dayNumber(YMD(year: y, month: m, day: 1)) + d - 1)
    }

    static func isValidISODate(_ value: String?) -> Bool {
        guard let value, value.count == 10, value.range(of: #"^[0-9]{4}-[0-9]{2}-[0-9]{2}$"#, options: .regularExpression) != nil else {
            return false
        }
        return format(parse(value)) == value
    }

    static func isValidMonthKey(_ value: String?) -> Bool {
        guard let value else { return false }
        return value.range(of: #"^[0-9]{4}-(0[1-9]|1[0-2])$"#, options: .regularExpression) != nil
    }

    // MARK: Today

    /// Always the Gregorian calendar in the device's time zone (Saudi devices may default to Hijri).
    static var gregorian: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        calendar.locale = Locale(identifier: "en_US_POSIX")
        return calendar
    }

    static func toISODate(_ date: Date, calendar: Calendar = gregorian) -> ISODate {
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        return format(YMD(year: c.year ?? 1970, month: c.month ?? 1, day: c.day ?? 1))
    }

    static func todayISO(_ now: Date = .now) -> ISODate { toISODate(now) }

    static func currentMonthKey(_ now: Date = .now) -> MonthKey { monthKey(of: todayISO(now)) }

    /// Noon on that day in the device time zone (safe for DatePicker round trips).
    static func date(from iso: ISODate, calendar: Calendar = gregorian) -> Date {
        let d = parse(iso)
        let components = DateComponents(year: d.year, month: d.month, day: d.day, hour: 12)
        return calendar.date(from: components) ?? .now
    }

    // MARK: Arithmetic (same names as dates.ts)

    static func addDays(_ iso: ISODate, _ days: Int) -> ISODate {
        format(civil(fromDayNumber: dayNumber(parse(iso)) + days))
    }

    /// Whole days from `from` to `to` (negative if `to` is earlier).
    static func daysBetween(_ from: ISODate, _ to: ISODate) -> Int {
        dayNumber(parse(to)) - dayNumber(parse(from))
    }

    static func monthKey(of iso: ISODate) -> MonthKey { String(iso.prefix(7)) }

    private static func monthParts(_ key: MonthKey) -> (Int, Int) {
        let parts = key.split(separator: "-").map { Int($0) ?? 0 }
        return (parts.first ?? 1970, parts.count > 1 ? parts[1] : 1)
    }

    static func addMonths(_ key: MonthKey, _ n: Int) -> MonthKey {
        let (y, m) = monthParts(key)
        let total = y * 12 + (m - 1) + n
        let year = Int((Double(total) / 12).rounded(.down))
        let month = total - year * 12 + 1
        return "\(year)-\(pad(month))"
    }

    /// Inclusive list of month keys from `from` to `to`. Empty if `from` is after `to`.
    static func monthRange(_ from: MonthKey, _ to: MonthKey) -> [MonthKey] {
        guard from <= to else { return [] }
        var out: [MonthKey] = []
        var key = from
        // Guard against malformed keys looping forever.
        while key <= to, out.count < 2400 {
            out.append(key)
            key = addMonths(key, 1)
        }
        return out
    }

    static func monthsBetween(_ from: MonthKey, _ to: MonthKey) -> Int {
        let (y1, m1) = monthParts(from)
        let (y2, m2) = monthParts(to)
        return (y2 - y1) * 12 + (m2 - m1)
    }

    static func lastDayOfMonth(_ key: MonthKey) -> ISODate {
        let (y, m) = monthParts(key)
        return format(YMD(year: y, month: m, day: daysInMonth(year: y, month: m)))
    }

    static func year(of key: String) -> Int { Int(key.prefix(4)) ?? 0 }

    static func dayOfMonth(_ iso: ISODate) -> Int { parse(iso).day }

    /// Completed years and months between two dates.
    static func lengthOfService(start: ISODate, end: ISODate) -> (years: Int, months: Int) {
        let a = parse(start)
        let b = parse(end)
        var months = (b.year - a.year) * 12 + (b.month - a.month)
        if b.day < a.day { months -= 1 }
        if months < 0 { months = 0 }
        return (months / 12, months % 12)
    }
}
