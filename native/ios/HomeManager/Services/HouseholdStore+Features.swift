import Foundation

// Actions for Expenses, Assets, Maintenance, Projects, Inventory and Shopping.

extension HouseholdStore {
    // MARK: Expenses

    func approve(_ expense: Expense) { setStatus(expense, .approved) }

    func reject(_ expense: Expense) { setStatus(expense, .rejected) }

    /// Finds an existing store by name or alias (case-insensitive), so "panda supermarket"
    /// links to Panda instead of creating a duplicate.
    func matchingShop(named name: String) -> Shop? {
        let needle = name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !needle.isEmpty else { return nil }
        return data.stores.first { shop in
            shop.name.lowercased() == needle || (shop.aliases ?? []).contains { $0.lowercased() == needle }
        }
    }

    /// Adds a store typed in the expense form, or returns the one it matches.
    func shopForTypedName(_ name: String, defaultCategoryId: String?) -> Shop {
        if let existing = matchingShop(named: name) { return existing }
        let palette = ["#2C9A5A", "#1F62D1", "#C62F2F", "#EE6C1F", "#0F9585", "#A14FCF", "#DC2F62", "#3D3D3D"]
        let shop = Shop(id: IDs.new("store"), name: name.trimmingCharacters(in: .whitespacesAndNewlines),
                        icon: category(defaultCategoryId)?.icon ?? "tag",
                        color: palette[data.stores.count % palette.count], defaultCategoryId: defaultCategoryId)
        save(shop)
        return shop
    }

    // MARK: Maintenance

    /// Logs the job as done today. Recurring jobs move their next due date on by `everyMonths`.
    func completeJob(_ job: MaintenanceJob, cost: Double?, providerId: String?, note: String?, date: ISODate = Dates.todayISO()) {
        batch {
            save(MaintenanceLog(id: IDs.new("log"), jobId: job.id, date: date, cost: cost, providerId: providerId ?? job.providerId, note: Self.clean(note)))
            var updated = job
            if job.kind == .recurring, let months = job.everyMonths, months > 0 {
                updated.nextDue = Dates.addMonths(toDate: date, months)
                updated.status = .scheduled
            } else {
                updated.status = .done
            }
            save(updated)
        }
    }

    func logs(forJob id: String) -> [MaintenanceLog] {
        data.jobLogs.filter { $0.jobId == id }.sorted { $0.date > $1.date }
    }

    /// Total spent with a provider: their maintenance logs.
    func spent(withProvider id: String) -> Double {
        data.jobLogs.filter { $0.providerId == id }.reduce(0) { $0 + ($1.cost ?? 0) }
    }

    // MARK: Inventory and shopping

    /// Sets a stock level. When it drops to `lowAt` or below, the item goes on the shopping list
    /// (once: not if an open shopping item already points at it).
    func setQuantity(_ item: InventoryItem, to quantity: Double, addedBy: String) {
        batch {
            var updated = item
            updated.quantity = max(quantity, 0)
            save(updated)
            if Inventory.isLow(updated) { addToShoppingIfMissing(updated, addedBy: addedBy) }
        }
    }

    func addToShoppingIfMissing(_ item: InventoryItem, addedBy: String) {
        let alreadyListed = data.shopping.contains { !$0.done && ($0.inventoryItemId == item.id || $0.name.lowercased() == item.name.lowercased()) && $0.propertyId == item.propertyId }
        guard !alreadyListed else { return }
        save(ShoppingItem(id: IDs.new("shop"), propertyId: item.propertyId, name: item.name, addedByName: addedBy, done: false, inventoryItemId: item.id))
    }

    /// Finishes a stock count: saves the counted quantities and a `StockCheck` record, and ticks off
    /// the stock-check task it was opened from (inventory/count.tsx).
    func finishStockCheck(propertyId: String, counts: [String: Double], byName: String, staffId: String?, taskId: String? = nil) {
        batch {
            completeTaskIfNeeded(taskId: taskId, doneBy: byName)
            for item in data.inventory where item.propertyId == propertyId {
                if let counted = counts[item.id], counted != item.quantity {
                    setQuantity(item, to: counted, addedBy: byName)
                } else if Inventory.isLow(item) {
                    addToShoppingIfMissing(item, addedBy: byName)
                }
            }
            save(StockCheck(id: IDs.new("sc"), propertyId: propertyId, at: ISO8601DateFormatter().string(from: .now), byName: byName, staffId: staffId))
        }
    }

    /// "I'm going shopping" (`requestStockCheck` in data/inventory.ts): asks whoever does the stock
    /// check at this property to do one now, with a one-off stock-check task for today. Picks the
    /// person with a stock-check task there, else the cook, else anyone working there. Returns the
    /// person asked, or nil when nobody works there.
    @discardableResult
    func requestStockCheck(propertyId: String, title: String, today: ISODate = Dates.todayISO()) -> Staff? {
        let here = data.staff.filter { $0.status == .active && $0.propertyIds.contains(propertyId) }
        let checker = here.first { person in
            data.tasks.contains { $0.active && $0.kind == .stockCheck && $0.staffId == person.id && $0.propertyId == propertyId }
        } ?? here.first { $0.role == .cook } ?? here.first
        guard let checker else { return nil }
        let already = data.tasks.contains {
            $0.kind == .stockCheck && $0.repeat == .once && $0.dueDate == today && $0.staffId == checker.id && $0.active
        }
        if !already {
            save(StaffTask(id: IDs.new("task"), staffId: checker.id, propertyId: propertyId, title: title,
                           repeat: .once, kind: .stockCheck, dueDate: today, active: true))
        }
        return checker
    }

    /// What happened when adding to the shopping list.
    enum ShoppingAddResult: Equatable {
        case added(ShoppingItem)
        case alreadyListed(ShoppingItem)
    }

    /// Adds a typed item (after auto-correct) to the shopping list (shopping.tsx `addItem`): not if
    /// it's already open on the list; linked to the stock item it matches closely (0.85).
    func addShoppingItem(name: String, original: String?, quantity: String?, propertyId: String, addedBy: String) -> ShoppingAddResult {
        let open = data.shopping.filter { !$0.done && $0.propertyId == propertyId }
        if let existing = open.first(where: { $0.name.lowercased() == name.lowercased() }) { return .alreadyListed(existing) }
        let stock = data.inventory.filter { $0.propertyId == propertyId }
        let linked = Match.best(name, in: stock, names: { [$0.name] }, threshold: 0.85)?.item
        let trimmedQty = quantity?.trimmingCharacters(in: .whitespaces)
        let item = ShoppingItem(id: IDs.new("sh"), propertyId: propertyId, name: name, nameOriginal: original,
                                quantity: (trimmedQty?.isEmpty ?? true) ? nil : trimmedQty, addedByName: addedBy,
                                done: false, inventoryItemId: linked?.id)
        save(item)
        return .added(item)
    }

    /// Names auto-correct matches shopping items against: stock at the property and open items.
    func knownShoppingNames(propertyId: String) -> [String] {
        data.inventory.filter { $0.propertyId == propertyId }.map(\.name)
            + data.shopping.filter { !$0.done && $0.propertyId == propertyId }.map(\.name)
    }

    func latestStockCheck(propertyId: String?) -> StockCheck? {
        data.stockChecks
            .filter { propertyId == nil || $0.propertyId == propertyId }
            .max { $0.at < $1.at }
    }

    func toggle(_ item: ShoppingItem) {
        var updated = item
        updated.done.toggle()
        save(updated)
    }

    func clearDoneShopping(propertyFilter: (String) -> Bool) {
        batch {
            for item in data.shopping where item.done && propertyFilter(item.propertyId) {
                delete(item)
            }
        }
    }
}
