import Foundation

/// A local notification to schedule: shown at 9:00 on `day` (device time), and when `weekly`,
/// again every week on that weekday until the plan no longer has it.
struct PlannedReminder: Equatable, Sendable, Identifiable {
    var id: String
    var day: ISODate
    var title: String
    var body: String
    /// Opened when the notification is tapped (an asset link, or nil for Home).
    var link: String?
    /// The weekly reminder for something overdue (FEATURES.md: "once a week until it is handled").
    var weekly = false
}

/// The phone reminder schedule in docs/FEATURES.md › Reminders and notifications (the owner's
/// decision, the same on iPhone and Android). At 9:00, Admins only, turned on in Settings:
///
/// | What | When |
/// |---|---|
/// | Iqama, contract end | 60, 30 and 7 days before |
/// | Passport | 90, 60 and 30 days before |
/// | Istimara, insurance, Fahas, oil change | 30 and 7 days before, and on the day |
/// | Warranty end | 30 and 7 days before |
/// | Maintenance due | 14 days before, and on the day |
/// | Bills due | 7 days before, and on the day |
/// | Subscription renewals | 3 days before, and on the day |
/// | Unpaid salary | the 25th of the month, then the 1st of the next month |
/// | Anything overdue | once a week until it's handled |
///
/// Overdue means the date has passed (for a salary: the 1st of the next month has passed). The weekly
/// reminder falls on the date's weekday, first 7 days after the date, and is planned again whenever
/// the app opens or the data changes, so handled items stop. An ended warranty is history rather
/// than something to handle (Home doesn't show it either), so it gets no weekly reminder.
/// Reports, approvals, low stock and leave overlaps depend on other people and need server push.
enum ReminderPlanner {
    /// iOS keeps at most 64 pending local notifications per app; the nearest 60 are scheduled.
    static let limit = 60

    /// Days before the date (0 is the day itself).
    enum Offsets {
        static let iqama = [60, 30, 7]
        static let contract = [60, 30, 7]
        static let passport = [90, 60, 30]
        static let carPapers = [30, 7, 0]
        static let warranty = [30, 7]
        static let maintenance = [14, 0]
        static let bill = [7, 0]
        static let subscription = [3, 0]
    }

    /// Unpaid salary: the 25th of the month, then the 1st of the next month.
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
        /// False only for warranties.
        var weeklyWhenOverdue = true
    }

    static func dues(_ data: AppData) -> [Due] {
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
                let isWarranty = kind == .warranty
                out.append(Due(id: "asset-\(asset.id)-\(kind.rawValue)", title: asset.name, label: AssetAlertText.label(kind), date: date,
                               offsets: isWarranty ? Offsets.warranty : Offsets.carPapers,
                               kind: kind == .oilChange ? .due : .document, link: assetLink(asset.id),
                               weeklyWhenOverdue: !isWarranty))
            }
        }
        return out
    }

    /// The next weekly reminder for a date that has passed: the date's weekday, at least 7 days
    /// after it, and today or later.
    static func nextWeekly(after date: ISODate, today: ISODate) -> ISODate {
        let passed = max(Dates.daysBetween(date, today), 1)
        let weeks = max(1, (passed + 6) / 7)
        return Dates.addDays(date, weeks * 7)
    }

    /// Fixed text for a weekly reminder (the same words every week): "Expired on 20 Nov 2026".
    static func overdueText(date: ISODate, kind: ExpiryText.Kind) -> String {
        switch kind {
        case .document: L.t("expiredOn", "date", Fmt.date(date))
        case .contract: L.t("endedOn", "date", Fmt.date(date))
        case .due: L.t("overdueSince", "date", Fmt.date(date))
        }
    }

    /// Unpaid salaries, one reminder a day for all the people unpaid for that month: the 25th, the
    /// 1st of the next month, then weekly. Covers every unpaid month of active staff up to this
    /// month, and next month.
    static func salaryReminders(_ data: AppData, today: ISODate) -> [PlannedReminder] {
        let thisMonth = Dates.monthKey(of: today)
        let nextMonth = Dates.addMonths(thisMonth, 1)
        var unpaidByMonth: [MonthKey: [Staff]] = [:]
        for person in data.staff where person.status == .active {
            for month in Payroll.employedMonths(person, today: today) + [nextMonth]
            where Dates.monthKey(of: person.startDate) <= month && Payroll.paymentFor(data.payments, staffId: person.id, month: month) == nil {
                unpaidByMonth[month, default: []].append(person)
            }
        }
        var out: [PlannedReminder] = []
        for (month, people) in unpaidByMonth {
            let total = people.reduce(0) { $0 + Payroll.monthBreakdown($1, month, data: data.staffData).net }
            let title = L.t("alertSalary", "month", Fmt.month(month))
            let body = "\(people.map(\.name).joined(separator: ", ")) · \(Fmt.money(total))"
            let reminderDay = "\(month)-\(salaryDay)"
            let firstOfNext = "\(Dates.addMonths(month, 1))-01"
            if reminderDay >= today {
                out.append(PlannedReminder(id: "salary-\(month)-25", day: reminderDay, title: title, body: body))
            }
            if firstOfNext >= today {
                out.append(PlannedReminder(id: "salary-\(month)-1", day: firstOfNext, title: title, body: body))
            } else {
                out.append(PlannedReminder(id: "salary-\(month)-weekly", day: nextWeekly(after: firstOfNext, today: today), title: title,
                                           body: "\(body) · \(L.t("alertSalaryBody"))", weekly: true))
            }
        }
        return out
    }

    /// Everything to schedule from `today` on (today included; the scheduler skips times that have
    /// passed), nearest first, at most `limit`.
    static func plan(_ data: AppData, today: ISODate, limit: Int = limit) -> [PlannedReminder] {
        var out: [PlannedReminder] = []
        for due in dues(data) {
            for offset in Set(due.offsets) {
                let day = Dates.addDays(due.date, -offset)
                guard day >= today else { continue }
                let days = Dates.daysBetween(day, due.date)
                out.append(PlannedReminder(id: "\(due.id)-\(offset)", day: day, title: due.title,
                                           body: "\(due.label) · \(ExpiryText.text(days: days, date: due.date, kind: due.kind))",
                                           link: due.link))
            }
            if due.weeklyWhenOverdue && due.date < today {
                out.append(PlannedReminder(id: "\(due.id)-weekly", day: nextWeekly(after: due.date, today: today), title: due.title,
                                           body: "\(due.label) · \(overdueText(date: due.date, kind: due.kind))",
                                           link: due.link, weekly: true))
            }
        }
        out += salaryReminders(data, today: today)
        return Array(out.sorted { ($0.day, $0.id) < ($1.day, $1.id) }.prefix(limit))
    }

    static func assetLink(_ id: String) -> String { "homemanager://assets/\(id)" }
}
