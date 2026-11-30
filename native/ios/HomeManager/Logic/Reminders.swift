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
    /// Asset dates show on Home within 30 days (assets.ts / the web Home); maintenance within 14.
    static let windowDays = 30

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

    /// Next oil change (`oilChangeDue` in assets.ts): months after the last change, or earlier when
    /// the km limit is reached at the average distance driven per day.
    static func oilChangeDue(_ vehicle: VehicleInfo) -> ISODate? {
        guard let last = vehicle.lastOil, let months = vehicle.oilEveryMonths, months > 0 else { return nil }
        let byTime = Dates.addMonths(toDate: last.date, months)
        if let every = vehicle.oilEveryKm, every > 0, vehicle.mileage.count >= 2 {
            let sorted = vehicle.mileage.sorted { $0.date < $1.date }
            if let first = sorted.first, let latest = sorted.last {
                let days = max(Dates.daysBetween(first.date, latest.date), 1)
                let perDay = (latest.km - first.km) / Double(days)
                if perDay > 0 {
                    let kmLeft = last.km + every - latest.km
                    let byKm = Dates.addDays(latest.date, Int((kmLeft / perDay).rounded()))
                    return min(byKm, byTime)
                }
            }
        }
        return byTime
    }

    /// Km at which the next oil change is due, and the latest odometer reading.
    static func oilChangeKm(_ vehicle: VehicleInfo) -> (dueAt: Double, current: Double?)? {
        guard let last = vehicle.lastOil, let every = vehicle.oilEveryKm, every > 0 else { return nil }
        // Latest date; on the same date the reading entered last, like `latestKm` in assets.ts.
        let current = vehicle.mileage.enumerated().max { ($0.element.date, $0.offset) < ($1.element.date, $1.offset) }?.element.km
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
    /// `estimatedValue` in assets.ts: the override if set, else the price falling in a straight line
    /// to zero over `lifeYears` (default 10), counted in whole months.
    static func estimatedValue(_ asset: Asset, cost: AssetCost?, today: ISODate) -> Double? {
        guard let cost else { return nil }
        if let value = cost.valueOverride { return value }
        guard let price = cost.purchasePrice, price > 0, let bought = asset.purchaseDate else { return cost.purchasePrice }
        let life = max(asset.lifeYears ?? 10, 1)
        let months = Double(max(Dates.monthsBetween(Dates.monthKey(of: bought), Dates.monthKey(of: today)), 0))
        let left = max(1 - months / (life * 12), 0)
        return (price * left).rounded()
    }

    /// Price plus money spent on the asset (linked expenses and maintenance logs of its jobs).
    static func totalCost(_ asset: Asset, cost: AssetCost?, expenses: [Expense], jobs: [MaintenanceJob], logs: [MaintenanceLog]) -> Double {
        let price = cost?.purchasePrice ?? 0
        let linked = ExpenseMath.counted(expenses).filter { $0.links?.assetId == asset.id }
        let jobIds = Set(jobs.filter { $0.assetId == asset.id }.map(\.id))
        // Logs that already created an expense are counted once, through the expense.
        let logCost = logs
            .filter { jobIds.contains($0.jobId) && $0.expenseId == nil }
            .reduce(0) { $0 + ($1.cost ?? 0) }
        return (price + linked.reduce(0) { $0 + $1.amount } + logCost).rounded()
    }
}

enum Inventory {
    static func isLow(_ item: InventoryItem) -> Bool { item.quantity <= item.lowAt }
}
