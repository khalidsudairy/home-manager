import Foundation

// Port of src/lib/payroll.ts. Pure payroll and reminder logic: no UI, no storage.

enum Payroll {
    static func sortedLevels(_ staff: Staff) -> [SalaryLevel] {
        staff.salaryLevels.enumerated()
            .sorted { ($0.element.effectiveMonth, $0.offset) < ($1.element.effectiveMonth, $1.offset) }
            .map(\.element)
    }

    /// Monthly salary in effect for a month. Months before the first level use the starting salary.
    static func salaryForMonth(_ staff: Staff, _ month: MonthKey) -> Double {
        let levels = sortedLevels(staff)
        guard let first = levels.first else { return 0 }
        var amount = first.amount
        for level in levels where level.effectiveMonth <= month {
            amount = level.amount
        }
        return amount
    }

    static func currentSalary(_ staff: Staff, today: ISODate = Dates.todayISO()) -> Double {
        salaryForMonth(staff, Dates.monthKey(of: today))
    }

    static func installmentCount(_ loan: Loan) -> Int {
        guard loan.installment > 0 else { return 0 }
        return Int((loan.amount / loan.installment).rounded(.up))
    }

    /// The installment taken from salary for a month (the last one may be smaller).
    static func loanInstallmentForMonth(_ loan: Loan, _ month: MonthKey) -> Double {
        let count = installmentCount(loan)
        if count == 0 || month < loan.startMonth { return 0 }
        let index = Dates.monthRange(loan.startMonth, month).count - 1
        if index >= count { return 0 }
        if index == count - 1 { return loan.amount - loan.installment * Double(count - 1) }
        return loan.installment
    }

    static func loanLastMonth(_ loan: Loan) -> MonthKey {
        Dates.addMonths(loan.startMonth, max(installmentCount(loan) - 1, 0))
    }

    struct MonthBreakdown: Equatable, Sendable {
        var month: MonthKey
        var gross: Double
        var deductions: Double
        var loanInstallments: Double
        var net: Double
    }

    static func monthBreakdown(_ staff: Staff, _ month: MonthKey, deductions: [Deduction], loans: [Loan]) -> MonthBreakdown {
        let gross = salaryForMonth(staff, month)
        let deducted = deductions
            .filter { $0.staffId == staff.id && $0.month == month }
            .reduce(0) { $0 + $1.amount }
        let installments = loans
            .filter { $0.staffId == staff.id }
            .reduce(0) { $0 + loanInstallmentForMonth($1, month) }
        return MonthBreakdown(
            month: month,
            gross: gross,
            deductions: deducted,
            loanInstallments: installments,
            net: max(gross - deducted - installments, 0)
        )
    }

    static func monthBreakdown(_ staff: Staff, _ month: MonthKey, data: StaffData) -> MonthBreakdown {
        monthBreakdown(staff, month, deductions: data.deductions, loans: data.loans)
    }

    /// Months the person has been employed, from their start month to their last month (or this month).
    static func employedMonths(_ staff: Staff, today: ISODate = Dates.todayISO()) -> [MonthKey] {
        let end: MonthKey
        if staff.status == .left, let endDate = staff.endDate {
            end = Dates.monthKey(of: endDate)
        } else {
            end = Dates.monthKey(of: today)
        }
        return Dates.monthRange(Dates.monthKey(of: staff.startDate), end)
    }

    static func paymentFor(_ payments: [SalaryPayment], staffId: String, month: MonthKey) -> SalaryPayment? {
        payments.first { $0.staffId == staffId && $0.month == month }
    }

    static func paidInYear(_ payments: [SalaryPayment], staffId: String, year: Int) -> Double {
        payments
            .filter { $0.staffId == staffId && Dates.year(of: $0.month) == year }
            .reduce(0) { $0 + $1.amount }
    }

    static func paidAllTime(_ payments: [SalaryPayment], staffId: String) -> Double {
        payments.filter { $0.staffId == staffId }.reduce(0) { $0 + $1.amount }
    }

    static func benefitsTotal(_ benefits: [Benefit], staffId: String) -> Double {
        benefits.filter { $0.staffId == staffId }.reduce(0) { $0 + $1.amount }
    }

    /// Amount of a loan already recovered: installments for months whose salary was paid.
    static func loanRepaid(_ loan: Loan, payments: [SalaryPayment]) -> Double {
        payments
            .filter { $0.staffId == loan.staffId }
            .reduce(0) { $0 + loanInstallmentForMonth(loan, $1.month) }
    }

    static func loanBalance(_ loan: Loan, payments: [SalaryPayment]) -> Double {
        max(loan.amount - loanRepaid(loan, payments: payments), 0)
    }

    static func totalLoanBalance(_ loans: [Loan], payments: [SalaryPayment], staffId: String? = nil) -> Double {
        loans
            .filter { staffId == nil || $0.staffId == staffId }
            .reduce(0) { $0 + loanBalance($1, payments: payments) }
    }

    static func deductionsFor(_ deductions: [Deduction], staffId: String) -> [Deduction] {
        deductions.filter { $0.staffId == staffId }.sorted { $0.month > $1.month }
    }

    /// Effective contract end, after extensions.
    static func contractEnd(_ staff: Staff) -> ISODate? {
        guard let contract = staff.contract else { return nil }
        let latest = contract.extensions.map(\.newEnd).max()
        return latest ?? contract.end
    }

    /// Unpaid months for an active person, oldest first (months paid before the app count as paid).
    static func unpaidMonths(_ staff: Staff, payments: [SalaryPayment], today: ISODate = Dates.todayISO()) -> [MonthKey] {
        guard staff.status == .active else { return [] }
        return employedMonths(staff, today: today).filter { !isMonthPaid(staff, payments: payments, month: $0) }
    }

    /// `paidBeforeApp`: paid outside the app, before the household started using it ("Salary paid
    /// up to" on the staff form).
    static func paidBeforeApp(_ staff: Staff, _ month: MonthKey) -> Bool {
        guard let through = staff.paidThrough, !through.isEmpty else { return false }
        return month <= through
    }

    /// `isMonthPaid`: a month needs no payment: it was paid in the app, or before the app.
    static func isMonthPaid(_ staff: Staff, payments: [SalaryPayment], month: MonthKey) -> Bool {
        paidBeforeApp(staff, month) || paymentFor(payments, staffId: staff.id, month: month) != nil
    }
}

// MARK: - Expiry levels and alerts

enum ExpiryLevel: Equatable, Sendable {
    case expired, soon, upcoming, ok

    init(days: Int) {
        if days < 0 {
            self = .expired
        } else if days <= 30 {
            self = .soon
        } else if days <= 90 {
            self = .upcoming
        } else {
            self = .ok
        }
    }
}

/// `Alert` in payroll.ts (renamed so it doesn't clash with SwiftUI's `Alert`).
struct StaffAlert: Equatable, Sendable, Identifiable {
    enum Kind: String, Sendable {
        case salary, iqama, passport, contract
    }

    var kind: Kind
    var staffId: String
    /// For salary alerts.
    var month: MonthKey?
    var amount: Double?
    /// For dated alerts.
    var date: ISODate?
    var days: Int?
    var sortKey: Int

    var id: String {
        kind == .salary ? "salary-\(staffId)-\(month ?? "")" : "\(kind.rawValue)-\(staffId)"
    }
}

extension Payroll {
    /// Things that need the Admin's attention:
    /// - this month's salary not paid yet (shown from the 25th) and any earlier unpaid month,
    /// - iqama, passport or contract ending within 60 days or already past.
    static func buildAlerts(_ data: StaffData, today: ISODate, staffFilter: (Staff) -> Bool = { _ in true }) -> [StaffAlert] {
        var alerts: [StaffAlert] = []
        let thisMonth = Dates.monthKey(of: today)
        let day = Dates.dayOfMonth(today)
        for s in data.staff where s.status == .active && staffFilter(s) {
            for m in employedMonths(s, today: today) {
                if m == thisMonth && day < 25 { continue }
                if !isMonthPaid(s, payments: data.payments, month: m) {
                    let b = monthBreakdown(s, m, data: data)
                    alerts.append(StaffAlert(kind: .salary, staffId: s.id, month: m, amount: b.net, sortKey: m < thisMonth ? -1000 : 0))
                }
            }
            let dated: [(StaffAlert.Kind, ISODate?)] = [
                (.iqama, s.iqama?.expiry),
                (.passport, s.passport?.expiry),
                (.contract, contractEnd(s)),
            ]
            for (kind, date) in dated {
                guard let date else { continue }
                let days = Dates.daysBetween(today, date)
                if days <= 60 {
                    alerts.append(StaffAlert(kind: kind, staffId: s.id, date: date, days: days, sortKey: days))
                }
            }
        }
        // Stable sort by sortKey, like Array.prototype.sort in JS.
        return alerts.enumerated()
            .sorted { ($0.element.sortKey, $0.offset) < ($1.element.sortKey, $1.offset) }
            .map(\.element)
    }

    /// Unpaid salary of one person: every unpaid month (oldest first) and the total.
    struct SalaryGroup: Equatable, Sendable, Identifiable {
        var staffId: String
        var months: [MonthKey]
        var amount: Double
        var id: String { staffId }
    }

    /// `groupSalaryAlerts`: salary alerts grouped per person, in the order people first appear
    /// (one Home card and one staff-list badge per person).
    static func groupSalaryAlerts(_ alerts: [StaffAlert]) -> [SalaryGroup] {
        var order: [String] = []
        var groups: [String: SalaryGroup] = [:]
        for alert in alerts where alert.kind == .salary {
            guard let month = alert.month else { continue }
            if groups[alert.staffId] == nil {
                order.append(alert.staffId)
                groups[alert.staffId] = SalaryGroup(staffId: alert.staffId, months: [], amount: 0)
            }
            groups[alert.staffId]?.months.append(month)
            groups[alert.staffId]?.amount += alert.amount ?? 0
        }
        return order.compactMap { id in
            guard var group = groups[id] else { return nil }
            group.months.sort()
            return group
        }
    }
}
