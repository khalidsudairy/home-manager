import Foundation

/// A local notification to schedule: shown at 9:00 on `day` (device time).
struct PlannedReminder: Equatable, Sendable, Identifiable {
    var id: String
    var day: ISODate
    var title: String
    var body: String
    /// Opened when the notification is tapped (an asset link, or nil for Home).
    var link: String?
}

/// Plans reminders for the dated things Home flags (FEATURES.md › Reminders and notifications):
/// iqama, passport and contract ends, unpaid salaries, maintenance, bills, subscriptions, and car
/// papers, oil changes and warranties. Each one is reminded on the days in its `offsets` (days
/// before the date; 0 is the day itself). Reports, approvals and low stock depend on what other
/// people do, so they stay on Home (they need push notifications from the server).
enum ReminderPlanner {
    /// iOS keeps at most 64 pending local notifications per app; leave room.
    static let limit = 60

    /// Days before the date. Iqama and passport follow FEATURES.md (60/30/7 and 90/60/30); the
    /// others start when Home first shows them (contract 60, maintenance 14, bills 7,
    /// subscriptions 3, asset dates 30).
    enum Offsets {
        static let iqama = [60, 30, 7]
        static let passport = [90, 60, 30]
        static let contract = [60, 30, 7]
        static let maintenance = [14, 0]
        static let bill = [7, 0]
        static let subscription = [3, 0]
        static let assetDate = [30, 7, 0]
        static let warranty = [30, 7]
    }

    /// Home shows unpaid salaries from the 25th of the month.
    static let salaryDay = 25

    /// One dated thing and the days it's reminded on.
    struct Due: Equatable, Sendable {
        var id: String
        var title: String
        var label: String
        var date: ISODate
        var offsets: [Int]
        var kind: ExpiryText.Kind
        var link: String?
    }

    static func dues(_ data: AppData, today: ISODate) -> [Due] {
        var out: [Due] = []
        // Staff papers and contracts.
        for person in data.staff where person.status == .active {
            if let date = person.iqama?.expiry {
                out.append(Due(id: "iqama-\(person.id)", title: person.name, label: L.t("alertIqama"), date: date,
                               offsets: Offsets.iqama, kind: .document))
            }
            if let date = person.passport?.expiry {
                out.append(Due(id: "passport-\(person.id)", title: person.name, label: L.t("alertPassport"), date: date,
                               offsets: Offsets.passport, kind: .document))
            }
            if let date = Payroll.contractEnd(person) {
                out.append(Due(id: "contract-\(person.id)", title: person.name, label: L.t("alertContract"), date: date,
                               offsets: Offsets.contract, kind: .contract))
            }
        }
        // Maintenance with a due date.
        for job in data.jobs where job.status != .done {
            guard let due = job.nextDue else { continue }
            out.append(Due(id: "job-\(job.id)", title: job.title, label: L.t("alertMaintenance"), date: due,
                           offsets: Offsets.maintenance, kind: .due, link: job.assetId.map(Self.assetLink)))
        }
        // Unpaid bill statements.
        for statement in ExpenseMath.unpaidStatements(data.billStatements) {
            guard let bill = data.bills.first(where: { $0.id == statement.billId }) else { continue }
            out.append(Due(id: "bill-\(statement.id)", title: L.t("alertBill", "name", bill.name), label: Fmt.money(statement.amount),
                           date: statement.dueDate, offsets: Offsets.bill, kind: .due))
        }
        // Subscription renewals.
        for sub in data.subscriptions where sub.active {
            out.append(Due(id: "sub-\(sub.id)", title: sub.name, label: "\(L.t("alertSubscription")) · \(Fmt.money(sub.amount))",
                           date: sub.nextRenewal, offsets: Offsets.subscription, kind: .due))
        }
        // Car papers, oil changes and warranties.
        for asset in data.assets where ![.wishlist, .sold, .disposed].contains(asset.status) {
            for (kind, date) in Reminders.datedItems(for: asset) {
                out.append(Due(id: "asset-\(asset.id)-\(kind.rawValue)", title: asset.name, label: AssetAlertText.label(kind), date: date,
                               offsets: kind == .warranty ? Offsets.warranty : Offsets.assetDate,
                               kind: kind == .oilChange ? .due : .document, link: assetLink(asset.id)))
            }
        }
        return out
    }

    /// Salaries: on the 25th of this month and next month, for active staff not yet paid that month.
    static func salaryReminders(_ data: AppData, today: ISODate) -> [PlannedReminder] {
        let thisMonth = Dates.monthKey(of: today)
        return [thisMonth, Dates.addMonths(thisMonth, 1)].compactMap { month in
            let unpaid = data.staff.filter { person in
                person.status == .active && Dates.monthKey(of: person.startDate) <= month
                    && Payroll.paymentFor(data.payments, staffId: person.id, month: month) == nil
            }
            guard !unpaid.isEmpty else { return nil }
            let total = unpaid.reduce(0) { $0 + Payroll.monthBreakdown($1, month, data: data.staffData).net }
            return PlannedReminder(id: "salary-\(month)", day: "\(month)-\(salaryDay)",
                                   title: L.t("alertSalary", "month", Fmt.month(month)),
                                   body: "\(unpaid.map(\.name).joined(separator: ", ")) · \(Fmt.money(total))")
        }
    }

    /// Everything to schedule from `today` on (today included; the scheduler skips times that
    /// have passed), soonest first, at most `limit`.
    static func plan(_ data: AppData, today: ISODate, limit: Int = limit) -> [PlannedReminder] {
        var out: [PlannedReminder] = []
        for due in dues(data, today: today) {
            for offset in Set(due.offsets) {
                let day = Dates.addDays(due.date, -offset)
                guard day >= today else { continue }
                let days = Dates.daysBetween(day, due.date)
                out.append(PlannedReminder(id: "\(due.id)-\(offset)", day: day, title: due.title,
                                           body: "\(due.label) · \(ExpiryText.text(days: days, date: due.date, kind: due.kind))",
                                           link: due.link))
            }
        }
        out += salaryReminders(data, today: today).filter { $0.day >= today }
        return Array(out.sorted { ($0.day, $0.id) < ($1.day, $1.id) }.prefix(limit))
    }

    static func assetLink(_ id: String) -> String { "homemanager://assets/\(id)" }
}
