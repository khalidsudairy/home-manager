import Foundation

// Port of src/lib/expenses.ts: breakdowns, budgets, duplicates, staff cash floats, bills and
// subscriptions. (`counted`, `total(month:)`, `byCategory` and `groupedByMonth` are in Reminders.swift.)

extension ExpenseMath {
    /// `Math.round(n * 100) / 100` as on the web: halves round up (-12.345 → -12.34), where
    /// Swift's `.rounded()` would round away from zero (-12.35).
    static func round2(_ n: Double) -> Double { (n * 100 + 0.5).rounded(.down) / 100 }

    static func inMonth(_ expenses: [Expense], _ month: MonthKey) -> [Expense] {
        expenses.filter { Dates.monthKey(of: $0.date) == month }
    }

    static func sum(_ expenses: [Expense]) -> Double {
        round2(expenses.reduce(0) { $0 + $1.amount })
    }

    struct Slice: Identifiable, Equatable, Sendable {
        var key: String
        var amount: Double
        var count: Int
        var id: String { key }
    }

    /// Groups by a key, biggest amount first (ties keep first-seen order, like the web).
    static func groupBy(_ expenses: [Expense], key keyOf: (Expense) -> String?) -> [Slice] {
        var order: [String] = []
        var map: [String: Slice] = [:]
        for e in expenses {
            let key = keyOf(e) ?? ""
            if map[key] == nil { order.append(key) }
            var slice = map[key] ?? Slice(key: key, amount: 0, count: 0)
            slice.amount += e.amount
            slice.count += 1
            map[key] = slice
        }
        return order.compactMap { map[$0] }
            .map { Slice(key: $0.key, amount: round2($0.amount), count: $0.count) }
            .enumerated()
            .sorted { $0.element.amount == $1.element.amount ? $0.offset < $1.offset : $0.element.amount > $1.element.amount }
            .map(\.element)
    }

    struct MonthTotal: Identifiable, Equatable, Sendable {
        var month: MonthKey
        var amount: Double
        var id: String { month }
    }

    /// Totals for the last `count` months ending at `end`, oldest first.
    static func monthlyTotals(_ expenses: [Expense], end: MonthKey, count: Int) -> [MonthTotal] {
        (0..<count).reversed().map { i in
            let month = Dates.addMonths(end, -i)
            return MonthTotal(month: month, amount: sum(inMonth(expenses, month)))
        }
    }

    struct BudgetStatus: Identifiable, Equatable, Sendable {
        enum Level: Sendable { case ok, warning, over }
        var budget: Budget
        var spent: Double
        var fraction: Double
        var level: Level
        var id: String { budget.id }
    }

    /// Spending against each budget for a month: warning at 80%, over at 100%.
    static func budgetStatus(_ budgets: [Budget], expenses: [Expense], month: MonthKey) -> [BudgetStatus] {
        let monthExpenses = counted(inMonth(expenses, month))
        return budgets.map { budget in
            let spent = sum(monthExpenses.filter { $0.categoryId == budget.categoryId })
            let fraction = budget.monthlyLimit > 0 ? spent / budget.monthlyLimit : 0
            let level: BudgetStatus.Level = fraction >= 1 ? .over : fraction >= 0.8 ? .warning : .ok
            return BudgetStatus(budget: budget, spent: spent, fraction: fraction, level: level)
        }
    }

    /// Another expense that looks like the same receipt: same QR, or same store + date + amount.
    static func findDuplicate(_ expenses: [Expense], id: String?, date: ISODate, amount: Double, storeId: String?, qr: ReceiptQR?) -> Expense? {
        expenses.first { e in
            if let id, e.id == id { return false }
            if let q1 = e.receipt?.qr, let q2 = qr, q1.vatNumber == q2.vatNumber, q1.timestamp == q2.timestamp, q1.total == q2.total {
                return true
            }
            guard let storeId else { return false }
            return e.storeId == storeId && e.date == date && abs(e.amount - amount) < 0.01
        }
    }

    static func cashBalance(_ cash: [CashTransaction], staffId: String) -> Double {
        round2(cash.filter { $0.staffId == staffId }.reduce(0) { $0 + $1.amount })
    }

    /// Bill statements not yet paid, soonest due first.
    static func unpaidStatements(_ statements: [BillStatement]) -> [BillStatement] {
        statements.filter { $0.paidOn == nil }.sorted { $0.dueDate < $1.dueDate }
    }

    static func statementsFor(_ statements: [BillStatement], billId: String) -> [BillStatement] {
        statements.filter { $0.billId == billId }.sorted { $0.month < $1.month }
    }

    /// Flags a statement much higher (60%+) than the average of the same bill's previous 6 months
    /// (a possible leak or fault). Needs at least 3 earlier months.
    static func isUnusual(_ statement: BillStatement, history: [BillStatement]) -> Bool {
        let others = Array(history.filter { $0.id != statement.id && $0.month < statement.month }.suffix(6))
        guard others.count >= 3 else { return false }
        let average = others.reduce(0) { $0 + $1.amount } / Double(others.count)
        return statement.amount > average * 1.6
    }

    /// The renewal after `nextRenewal`: a year later, or a month later, with the day clamped to the
    /// month (unlike the web, a 29 Feb yearly renewal becomes 28 Feb instead of an invalid date).
    static func nextRenewal(_ sub: SubscriptionItem) -> ISODate {
        Dates.addMonths(toDate: sub.nextRenewal, sub.cycle == .yearly ? 12 : 1)
    }

    static func monthlyCost(_ sub: SubscriptionItem) -> Double {
        sub.cycle == .yearly ? round2(sub.amount / 12) : sub.amount
    }
}

extension ExpenseMath {
    private static func csvCell(_ value: String?) -> String {
        let s = value ?? ""
        guard s.contains(",") || s.contains("\"") || s.contains("\n") else { return s }
        return "\"\(s.replacingOccurrences(of: "\"", with: "\"\""))\""
    }

    /// CSV for a month of expenses (`expensesCSV` in expenses.ts). Starts with a byte-order mark so
    /// Excel reads Arabic text correctly.
    static func csv(_ expenses: [Expense], storeName: (String?) -> String?, category: (String) -> String, property: (String) -> String) -> String {
        let header = ["Date", "Amount (SAR)", "VAT", "Store", "Category", "Property", "Paid by", "Method", "Status", "Note"]
        let rows = expenses.sorted { $0.date < $1.date }.map { e -> [String?] in
            [e.date, String(format: "%.2f", e.amount), e.vat.map { String(format: "%.2f", $0) }, storeName(e.storeId),
             category(e.categoryId), property(e.propertyId), e.paidByName, e.method.rawValue, e.status.rawValue, e.note]
        }
        return "\u{FEFF}" + ([header.map { Optional($0) }] + rows).map { $0.map(csvCell).joined(separator: ",") }.joined(separator: "\n")
    }
}
