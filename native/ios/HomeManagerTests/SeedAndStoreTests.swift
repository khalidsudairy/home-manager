import Foundation
import Testing
@testable import HomeManager

@Suite("Sample household (port of src/data/seed.ts)")
struct SeedTests {
    let today = "2026-11-10"
    var seed: AppData { Seed.build(today: today) }

    @Test func hasTheFourStaffAndTwoProperties() {
        #expect(seed.properties.map(\.id) == ["prop-home", "prop-farm"])
        #expect(seed.staff.map(\.id) == ["staff-driver", "staff-nanny", "staff-cook", "staff-farm"])
        #expect(seed.documents.count == 12)
        #expect(seed.documents.allSatisfy { $0.ownerType == .staff })
    }

    @Test func onlyTheNannyIsPaidThisMonth() {
        let thisMonth = Dates.monthKey(of: today)
        let paidThisMonth = seed.payments.filter { $0.month == thisMonth }.map(\.staffId)
        #expect(paidThisMonth == ["staff-nanny"])
        for person in seed.staff where person.id != "staff-nanny" {
            #expect(Payroll.unpaidMonths(person, payments: seed.payments, today: today) == [thisMonth])
        }
    }

    @Test func driverLoanIsHalfRepaid() {
        let loan = seed.loans[0]
        // Installments of 500 from four months ago; four of those months are paid.
        #expect(Payroll.loanRepaid(loan, payments: seed.payments) == 2000)
        #expect(Payroll.loanBalance(loan, payments: seed.payments) == 1000)
    }

    @Test func alertsBefore25thAreOnlyPapers() {
        let alerts = Payroll.buildAlerts(seed.staffData, today: today)
        // Cook iqama expired 3 days ago, driver iqama in 21 days, cook contract in 45 days.
        #expect(alerts.map(\.id) == ["iqama-staff-cook", "iqama-staff-driver", "contract-staff-cook"])
        #expect(alerts.map(\.days) == [-3, 21, 45])
    }

    @Test func otherFeaturesHaveSampleData() {
        #expect(seed.categories.count == BuiltInCategories.all().count)
        #expect(!seed.expenses.isEmpty)
        #expect(seed.expenses.contains { $0.status == .pending })
        #expect(seed.assets.contains { $0.type == .vehicle })
        #expect(!seed.jobs.isEmpty)
        #expect(!seed.inventory.isEmpty)
        #expect(seed.stockChecks.count == 1)
        let alerts = Reminders.assetAlerts(assets: seed.assets, jobs: seed.jobs, today: today)
        #expect(alerts.contains { $0.kind == .fahas && $0.assetId == "asset-car" })
        #expect(alerts.contains { $0.kind == .maintenance && $0.jobId == "job-pest" })
        // An ended warranty isn't a reminder.
        #expect(!alerts.contains { $0.assetId == "asset-heater" })
    }
}

@Suite("Expenses and assets logic")
struct FeatureLogicTests {
    private func expense(_ id: String, _ date: ISODate, _ amount: Double, _ category: String, status: ExpenseStatus = .approved) -> Expense {
        Expense(id: id, date: date, amount: amount, categoryId: category, propertyId: "p", method: .mada, paidByName: "A", status: status, source: .manual)
    }

    @Test func totalsCountOnlyApprovedExpenses() {
        let items = [
            expense("1", "2026-11-02", 100, "food"),
            expense("2", "2026-11-03", 50, "fuel"),
            expense("3", "2026-11-04", 70, "food"),
            expense("4", "2026-11-05", 999, "food", status: .pending),
            expense("5", "2026-10-30", 10, "food"),
        ]
        #expect(ExpenseMath.total(items, month: "2026-11") == 220)
        #expect(ExpenseMath.byCategory(items, month: "2026-11") == [
            .init(categoryId: "food", total: 170), .init(categoryId: "fuel", total: 50),
        ])
        let groups = ExpenseMath.groupedByMonth(items)
        #expect(groups.map(\.month) == ["2026-11", "2026-10"])
        #expect(groups[0].items.map(\.id) == ["4", "3", "2", "1"])
    }

    @Test func estimatedValueFallsOverItsLife() {
        let asset = Asset(id: "a", propertyId: "p", type: .appliance, name: "AC", purchaseDate: "2024-11-29", status: .working, lifeYears: 10, hue: 0)
        let cost = AssetCost(id: "c", assetId: "a", purchasePrice: 1000)
        let value = AssetMath.estimatedValue(asset, cost: cost, today: "2026-11-29") ?? 0
        #expect(abs(value - 800) < 2)
        #expect(AssetMath.estimatedValue(asset, cost: AssetCost(id: "c", assetId: "a", purchasePrice: 1000, valueOverride: 650), today: "2026-11-29") == 650)
        #expect(AssetMath.estimatedValue(asset, cost: nil, today: "2026-11-29") == nil)
    }

    @Test func oilChangeIsDueByDate() {
        let vehicle = VehicleInfo(oilEveryKm: 10000, oilEveryMonths: 6, lastOil: MileageEntry(date: "2026-06-15", km: 58000))
        #expect(Reminders.oilChangeDue(vehicle) == "2026-12-15")
        #expect(Reminders.oilChangeKm(vehicle)?.dueAt == 68000)
    }
}

@Suite("Local store and sync bookkeeping")
@MainActor
struct StoreTests {
    private func makeStore() -> HouseholdStore {
        let store = HouseholdStore(container: LocalDatabase.makeContainer(inMemory: true))
        store.wipeLocalData()
        store.useHousehold("test-household", seedSample: false)
        return store
    }

    @Test func savesMarkRecordsForSync() {
        let store = makeStore()
        #expect(store.pendingCount == 0)
        store.save(Property(id: "p1", name: "", kind: .home))
        #expect(store.data.properties.count == 1)
        #expect(store.pendingCount == 1)
        let rows = store.pendingRows()
        #expect(rows.first?.collection == "properties")
        #expect(rows.first?.deleted == false)
        store.markPushed(rows)
        #expect(store.pendingCount == 0)
    }

    @Test func deletesArePushedWithLastData() throws {
        let store = makeStore()
        let property = Property(id: "p1", name: "Farm", kind: .farm)
        store.save(property)
        store.markPushed(store.pendingRows())
        store.delete(property)
        #expect(store.data.properties.isEmpty)
        let row = try #require(store.pendingRows().first)
        #expect(row.deleted)
        #expect(try JSONCoding.object(fromJSON: row.json)["name"] == .string("Farm"))
    }

    @Test func pullDoesNotOverwriteUnpushedChanges() {
        let store = makeStore()
        store.save(Property(id: "p1", name: "Mine", kind: .home))
        store.applyRemote(collection: "properties", id: "p1", object: ["id": .string("p1"), "name": .string("Theirs"), "kind": .string("home")],
                          deleted: false, updatedAt: "2026-11-29T10:00:00+00:00")
        #expect(store.data.properties.first?.name == "Mine")
        store.markPushed(store.pendingRows())
        store.applyRemote(collection: "properties", id: "p1", object: ["id": .string("p1"), "name": .string("Theirs"), "kind": .string("home")],
                          deleted: false, updatedAt: "2026-11-29T10:00:01+00:00")
        #expect(store.data.properties.first?.name == "Theirs")
    }

    @Test func pulledDeletesRemoveRecords() {
        let store = makeStore()
        store.applyRemote(collection: "properties", id: "p1", object: ["id": .string("p1"), "name": .string(""), "kind": .string("farm")],
                          deleted: false, updatedAt: "1")
        #expect(store.data.properties.count == 1)
        store.applyRemote(collection: "properties", id: "p1", object: [:], deleted: true, updatedAt: "2")
        #expect(store.data.properties.isEmpty)
    }

    @Test func unknownCollectionsAreKeptButNotShown() {
        let store = makeStore()
        store.applyRemote(collection: "future_things", id: "x1", object: ["id": .string("x1")], deleted: false, updatedAt: "1")
        store.finishRemoteBatch()
        store.reloadFromStorage()
        #expect(store.pendingCount == 0)
        #expect(store.data == AppData())
    }

    @Test func lowStockGoesOnTheShoppingListOnce() {
        let store = makeStore()
        let rice = InventoryItem(id: "inv-rice", propertyId: "p1", name: "Rice", unit: "kg", quantity: 5, lowAt: 2)
        store.save(rice)
        store.setQuantity(rice, to: 2, addedBy: "Lakshmi")
        #expect(store.data.shopping.count == 1)
        #expect(store.data.shopping.first?.inventoryItemId == "inv-rice")
        if let updated = store.data.inventory.first {
            store.setQuantity(updated, to: 1, addedBy: "Lakshmi")
        }
        #expect(store.data.shopping.count == 1)
    }

    @Test func stockCheckSavesCountsAndARecord() {
        let store = makeStore()
        store.save(InventoryItem(id: "i1", propertyId: "p1", name: "Oil", quantity: 3, lowAt: 1))
        store.finishStockCheck(propertyId: "p1", counts: ["i1": 1], byName: "Lakshmi", staffId: "staff-cook")
        #expect(store.data.inventory.first?.quantity == 1)
        #expect(store.data.stockChecks.count == 1)
        #expect(store.data.shopping.count == 1)
    }

    @Test func markPaidReplacesThePaymentForThatMonth() {
        let store = makeStore()
        store.markPaid(staffId: "s1", month: "2026-11", amount: 2000, paidOn: "2026-11-28", method: .bank)
        store.markPaid(staffId: "s1", month: "2026-11", amount: 2100, paidOn: "2026-11-29", method: .cash)
        #expect(store.data.payments.count == 1)
        #expect(store.data.payments.first?.amount == 2100)
    }

    @Test func staffFormKeepsRaises() {
        let base = PayrollTests.person(levels: [("2024-01", 2000), ("2025-01", 2200)])
        let input = StaffInput(name: " New Name ", role: .cook, nationality: "X", phone: "", startDate: "2024-02-01", salary: 9999,
                               propertyIds: ["p1"], mainPropertyId: "p9", status: .active, endDate: nil, iqama: nil, passport: nil, contract: nil,
                               leaveAllowanceDays: 30)
        let updated = HouseholdStore.apply(input, to: base)
        #expect(updated.name == "New Name")
        #expect(updated.phone == nil)
        #expect(updated.mainPropertyId == "p1")
        #expect(updated.salaryLevels.map(\.amount) == [2000, 2200])
        #expect(updated.salaryLevels.first?.effectiveMonth == "2024-02")
    }
}
