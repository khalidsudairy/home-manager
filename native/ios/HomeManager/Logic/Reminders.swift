import Foundation

// Reminders for assets and maintenance, and small money helpers for Expenses, Assets and Projects.
// The web app hasn't built these yet; rules follow docs/FEATURES.md and reuse the 60-day window
// of the staff alerts.

extension Dates {
    /// Adds whole months to a date, keeping the day where possible (Jan 31 + 1 month → Feb 28/29).
    static func addMonths(toDate iso: ISODate, _ n: Int) -> ISODate {
        let d = parse(iso)
        let key = addMonths("\(d.year)-\(pad(d.month))", n)
        let parts = key.split(separator: "-").map { Int($0) ?? 1 }
        let year = parts.first ?? d.year
        let month = parts.count > 1 ? parts[1] : d.month
        return format(YMD(year: year, month: month, day: min(d.day, daysInMonth(year: year, month: month))))
    }
}

struct AssetAlert: Equatable, Sendable, Identifiable {
    enum Kind: String, Sendable {
        case warranty, istimara, insurance, fahas, oilChange, maintenance
    }

    var kind: Kind
    var assetId: String?
    var jobId: String?
    var date: ISODate
    var days: Int

    var id: String { "\(kind.rawValue)-\(assetId ?? "")-\(jobId ?? "")" }
}

enum Reminders {
    static let windowDays = 60

    /// Dated papers of an asset: warranty, and for vehicles istimara, insurance, Fahas and the next oil change.
    static func datedItems(for asset: Asset) -> [(AssetAlert.Kind, ISODate)] {
        var items: [(AssetAlert.Kind, ISODate)] = []
        if let date = asset.warrantyEnd { items.append((.warranty, date)) }
        if let vehicle = asset.vehicle {
            if let date = vehicle.istimaraExpiry { items.append((.istimara, date)) }
            if let date = vehicle.insuranceExpiry { items.append((.insurance, date)) }
            if let date = vehicle.fahasExpiry { items.append((.fahas, date)) }
            if let date = oilChangeDue(vehicle) { items.append((.oilChange, date)) }
        }
        return items
    }

    /// Next oil change by date (months since the last change). The km rule is shown separately.
    static func oilChangeDue(_ vehicle: VehicleInfo) -> ISODate? {
        guard let last = vehicle.lastOil, let months = vehicle.oilEveryMonths, months > 0 else { return nil }
        return Dates.addMonths(toDate: last.date, months)
    }

    /// Km at which the next oil change is due, and the latest odometer reading.
    static func oilChangeKm(_ vehicle: VehicleInfo) -> (dueAt: Double, current: Double?)? {
        guard let last = vehicle.lastOil, let every = vehicle.oilEveryKm, every > 0 else { return nil }
        let current = vehicle.mileage.max { $0.date < $1.date }?.km
        return (last.km + every, current)
    }

    static func assetAlerts(assets: [Asset], jobs: [MaintenanceJob], today: ISODate, propertyFilter: (String) -> Bool = { _ in true }) -> [AssetAlert] {
        var out: [AssetAlert] = []
        for asset in assets where propertyFilter(asset.propertyId) && ![.sold, .disposed, .wishlist].contains(asset.status) {
            for (kind, date) in datedItems(for: asset) {
                let days = Dates.daysBetween(today, date)
                // An ended warranty is history, not a task: only show it while it's about to end.
                if kind == .warranty && days < 0 { continue }
                if days <= windowDays { out.append(AssetAlert(kind: kind, assetId: asset.id, date: date, days: days)) }
            }
        }
        for job in jobs where job.status != .done && propertyFilter(job.propertyId) {
            guard let due = job.nextDue else { continue }
            let days = Dates.daysBetween(today, due)
            if days <= 14 { out.append(AssetAlert(kind: .maintenance, assetId: job.assetId, jobId: job.id, date: due, days: days)) }
        }
        return out.enumerated().sorted { ($0.element.days, $0.offset) < ($1.element.days, $1.offset) }.map(\.element)
    }
}

enum ExpenseMath {
    /// Only approved expenses count in totals (staff expenses wait for approval, FEATURES.md §2).
    static func counted(_ expenses: [Expense]) -> [Expense] {
        expenses.filter { $0.status == .approved }
    }

    static func total(_ expenses: [Expense], month: MonthKey) -> Double {
        counted(expenses).filter { Dates.monthKey(of: $0.date) == month }.reduce(0) { $0 + $1.amount }
    }

    struct CategoryTotal: Identifiable, Equatable, Sendable {
        var categoryId: String
        var total: Double
        var id: String { categoryId }
    }

    struct MonthGroup: Identifiable, Equatable, Sendable {
        var month: MonthKey
        var items: [Expense]
        var id: String { month }
    }

    /// Category totals for a month, biggest first.
    static func byCategory(_ expenses: [Expense], month: MonthKey) -> [CategoryTotal] {
        var totals: [String: Double] = [:]
        for e in counted(expenses) where Dates.monthKey(of: e.date) == month {
            totals[e.categoryId, default: 0] += e.amount
        }
        return totals.map { CategoryTotal(categoryId: $0.key, total: $0.value) }
            .sorted { $0.total == $1.total ? $0.categoryId < $1.categoryId : $0.total > $1.total }
    }

    /// Expenses grouped by month, newest month first; each group newest first.
    static func groupedByMonth(_ expenses: [Expense]) -> [MonthGroup] {
        let groups = Dictionary(grouping: expenses) { Dates.monthKey(of: $0.date) }
        return groups.keys.sorted(by: >).map { key in
            MonthGroup(month: key, items: (groups[key] ?? []).sorted { $0.date == $1.date ? $0.id > $1.id : $0.date > $1.date })
        }
    }

    static func projectSpent(_ expenses: [Expense], projectId: String) -> Double {
        counted(expenses).filter { $0.links?.projectId == projectId }.reduce(0) { $0 + $1.amount }
    }
}

enum AssetMath {
    /// Estimated value: the override if set, else the price falling in a straight line to zero over `lifeYears`.
    static func estimatedValue(_ asset: Asset, cost: AssetCost?, today: ISODate) -> Double? {
        if let value = cost?.valueOverride { return value }
        guard let price = cost?.purchasePrice else { return nil }
        guard let life = asset.lifeYears, life > 0, let bought = asset.purchaseDate else { return price }
        let years = Double(max(Dates.daysBetween(bought, today), 0)) / 365.25
        return max(price * (1 - years / life), 0)
    }

    /// Price plus money spent on the asset (linked expenses and maintenance logs of its jobs).
    static func totalCost(_ asset: Asset, cost: AssetCost?, expenses: [Expense], jobs: [MaintenanceJob], logs: [MaintenanceLog]) -> Double {
        let price = cost?.purchasePrice ?? 0
        let linked = ExpenseMath.counted(expenses).filter { $0.links?.assetId == asset.id }
        let linkedIds = Set(linked.map(\.id))
        let jobIds = Set(jobs.filter { $0.assetId == asset.id }.map(\.id))
        // Logs that already created an expense are counted once, through the expense.
        let logCost = logs
            .filter { jobIds.contains($0.jobId) && !($0.expenseId.map(linkedIds.contains) ?? false) }
            .reduce(0) { $0 + ($1.cost ?? 0) }
        return price + linked.reduce(0) { $0 + $1.amount } + logCost
    }
}

enum Inventory {
    static func isLow(_ item: InventoryItem) -> Bool { item.quantity <= item.lowAt }
}
