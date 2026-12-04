import Foundation
import Testing
@testable import HomeManager

// Expected values were produced by running the web's src/lib/*.ts with the same inputs.

@Suite("ZATCA receipt QR (port of src/lib/zatca.ts)")
struct ZatcaTests {
    let arabic = ReceiptQR(seller: "شركة بندة للتجزئة", vatNumber: "300000000000003", timestamp: "2026-11-29T10:15:00Z", total: 128.75, vat: 16.79)

    @Test func encodesExactlyLikeTheWeb() {
        #expect(Zatca.encode(arabic) == "ASDYtNix2YPYqSDYqNmG2K/YqSDZhNmE2KrYrNiy2KbYqQIPMzAwMDAwMDAwMDAwMDAzAxQyMDI2LTExLTI5VDEwOjE1OjAwWgQGMTI4Ljc1BQUxNi43OQ==")
    }

    @Test func roundTripsArabicSellerNames() throws {
        let decoded = try #require(Zatca.decode(Zatca.encode(arabic)))
        #expect(decoded == arabic)
        #expect(Zatca.date(decoded) == "2026-11-29")
    }

    @Test func acceptsURLSafeAndUnpaddedBase64() throws {
        let standard = Zatca.encode(arabic)
        let urlSafe = standard.replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
        #expect(Zatca.decode(urlSafe) == arabic)
        #expect(Zatca.decode("  " + standard + "\n") == arabic)
    }

    @Test func rejectsThingsThatAreNotReceipts() {
        #expect(Zatca.decode("hello world") == nil)
        #expect(Zatca.decode("AQID") == nil)
        #expect(Zatca.decode("") == nil)
        #expect(Zatca.decode("https://example.com/receipt") == nil)
    }

    @Test func readsLongFormLengths() throws {
        let seller = String(repeating: "س", count: 80) // 160 bytes, needs 0x81 nn
        var bytes: [UInt8] = [1, 0x81, UInt8(seller.utf8.count)] + Array(seller.utf8)
        bytes += [4, 5] + Array("10.00".utf8)
        let decoded = try #require(Zatca.decode(Data(bytes).base64EncodedString()))
        #expect(decoded.seller == seller)
        #expect(decoded.total == 10)
        #expect(decoded.vat == 0)
    }
}

@Suite("Name matching (port of src/lib/match.ts)")
struct MatchTests {
    @Test func normalizes() {
        #expect(Match.normalize("  Pàndá  SUPERmarkt!! ") == "pàndá supermarkt")
        #expect(Match.normalize("مَكْتَبَة جرير") == "مكتبه جرير")
        #expect(Match.normalize("إسماعيل ى ة") == "اسماعيل ي ه")
    }

    @Test func findsTheClosestName() {
        let shops = [Shop(id: "1", name: "Panda", icon: "cart", color: "#000000"),
                     Shop(id: "2", name: "Danube", icon: "cart", color: "#000000"),
                     Shop(id: "3", name: "Tamimi Markets", icon: "cart", color: "#000000")]
        #expect(Match.best("panda supermarkt", in: shops) { [$0.name] }?.item.id == "1")
        #expect(Match.best("tamimi", in: shops) { [$0.name] } == nil)
        #expect(Match.best("xyz", in: shops) { [$0.name] } == nil)
        #expect(abs(Match.similarity("tomatos", "Tomatoes") - 0.875) < 0.0001)
    }

    @Test func matchesStoresByVATNumberFirst() {
        let shops = [Shop(id: "1", name: "Panda", icon: "cart", color: "#000000", vatNumber: "300000000000003"),
                     Shop(id: "2", name: "Panda Retail Co.", icon: "cart", color: "#000000")]
        #expect(Match.shop(named: "Panda Retail Co.", vatNumber: "300000000000003", in: shops)?.id == "1")
        #expect(Match.shop(named: "Panda Retail Co.", vatNumber: "", in: shops)?.id == "2")
    }
}

@Suite("Leave, tasks and clearance (port of src/lib/staffExtras.ts)")
struct StaffExtrasTests {
    let leaves = [
        Leave(id: "l1", staffId: "a", type: .annual, start: "2026-12-28", end: "2027-01-05"),
        Leave(id: "l2", staffId: "b", type: .sick, start: "2027-01-03", end: "2027-01-10"),
        Leave(id: "l3", staffId: "a", type: .unpaid, start: "2026-03-01", end: "2026-03-02"),
        Leave(id: "l4", staffId: "c", type: .annual, start: "2026-01-01", end: "2026-01-10"),
    ]

    @Test func weekdaysStartOnSunday() {
        #expect(StaffExtras.weekday("2026-11-29") == 0)
        #expect(StaffExtras.weekday("2026-11-01") == 0)
        #expect(StaffExtras.weekday("2026-12-04") == 5)
        #expect(StaffExtras.weekday("1970-01-01") == 4)
    }

    @Test func tasksForADay() {
        let tasks = [
            StaffTask(id: "a", staffId: "s", propertyId: "p", title: "", repeat: .daily, active: true),
            StaffTask(id: "b", staffId: "s", propertyId: "p", title: "", repeat: .weekly, weekdays: [0, 5], active: true),
            StaffTask(id: "c", staffId: "s", propertyId: "p", title: "", repeat: .once, dueDate: "2026-11-30", active: true),
            StaffTask(id: "d", staffId: "t", propertyId: "p", title: "", repeat: .daily, active: true),
            StaffTask(id: "e", staffId: "s", propertyId: "p", title: "", repeat: .daily, active: false),
        ]
        #expect(StaffExtras.tasksForDay(tasks, date: "2026-11-29", staffId: "s").map(\.id) == ["a", "b"])
        #expect(StaffExtras.tasksForDay(tasks, date: "2026-11-30", staffId: "s").map(\.id) == ["a", "c"])
        #expect(StaffExtras.tasksForDay(tasks, date: "2026-12-04").map(\.id) == ["a", "b", "d"])
    }

    @Test func daysTakenAreSplitAcrossYears() {
        let in2026 = StaffExtras.daysTakenInYear(leaves, staffId: "a", year: 2026)
        #expect(in2026[.annual] == 4)
        #expect(in2026[.unpaid] == 2)
        #expect(in2026[.sick] == 0)
        #expect(StaffExtras.daysTakenInYear(leaves, staffId: "a", year: 2027)[.annual] == 5)
        #expect(StaffExtras.leaveDays(start: "2026-12-28", end: "2027-01-05") == 9)
        #expect(StaffExtras.leaveDays(start: "2026-12-28", end: "2026-12-01") == 0)
    }

    @Test func overlapsBetweenDifferentPeople() {
        let overlaps = StaffExtras.leaveOverlaps(leaves, today: "2026-11-29")
        #expect(overlaps.count == 1)
        #expect(overlaps.first?.a.id == "l1")
        #expect(overlaps.first?.b.id == "l2")
        #expect(overlaps.first?.start == "2027-01-03")
        #expect(overlaps.first?.end == "2027-01-05")
        #expect(StaffExtras.onLeave(leaves, staffId: "a", date: "2027-01-01")?.id == "l1")
        #expect(StaffExtras.onLeave(leaves, staffId: "a", date: "2027-01-06") == nil)
    }

    @Test func clearanceStartsFromTheRecords() {
        let person = PayrollTests.person(start: "2026-09-01", levels: [("2026-09", 2000)])
        let loan = Loan(id: "L", staffId: "s1", date: "2026-09-10", amount: 1500, installment: 500, startMonth: "2026-10")
        let payments = [SalaryPayment(id: "p1", staffId: "s1", month: "2026-09", amount: 2000, paidOn: "2026-09-28", method: .bank),
                        SalaryPayment(id: "p2", staffId: "s1", month: "2026-10", amount: 1500, paidOn: "2026-10-28", method: .bank)]
        let data = StaffData(staff: [person], payments: payments, deductions: [], loans: [loan], benefits: [], documents: [])
        var n = 0
        let lines = StaffExtras.defaultClearanceLines(person, data: data, lastDay: "2026-11-20") { n += 1; return "cl\(n)" }
        #expect(lines.map(\.labelEn) == ["Salary for 2026-11", "End-of-service award", "Unused annual leave", "Return ticket", "Outstanding loan balance"])
        #expect(lines.first?.labelAr == "راتب 2026-11")
        #expect(lines.first?.amount == 2000)
        #expect(lines.last?.kind == .deducted)
        #expect(lines.last?.amount == 1000)
        #expect(StaffExtras.clearanceTotal(lines) == 1000)
    }
}

@Suite("Bills, budgets, duplicates and cash (port of src/lib/expenses.ts)")
struct ExpenseRulesTests {
    private func expense(_ id: String, _ date: ISODate, _ amount: Double, _ category: String,
                         status: ExpenseStatus = .approved, store: String? = nil) -> Expense {
        Expense(id: id, date: date, amount: amount, storeId: store, categoryId: category, propertyId: "p", method: .mada,
                paidByName: "A", status: status, source: .manual)
    }

    var expenses: [Expense] {
        [expense("1", "2026-11-02", 1500, "g"), expense("2", "2026-11-03", 300, "g"), expense("3", "2026-11-04", 500, "d"),
         expense("4", "2026-11-05", 900, "f", status: .pending), expense("5", "2026-10-05", 700, "f")]
    }

    @Test func budgetLevels() {
        let budgets = [Budget(id: "b1", categoryId: "g", monthlyLimit: 2000), Budget(id: "b2", categoryId: "d", monthlyLimit: 500),
                       Budget(id: "b3", categoryId: "f", monthlyLimit: 1000)]
        let status = ExpenseMath.budgetStatus(budgets, expenses: expenses, month: "2026-11")
        #expect(status.map(\.spent) == [1800, 500, 0])
        #expect(status.map(\.level) == [.warning, .over, .ok])
    }

    @Test func groupsAndMonthlyTotals() {
        let groups = ExpenseMath.groupBy(expenses) { $0.categoryId }
        #expect(groups.map(\.key) == ["g", "f", "d"])
        #expect(groups.map(\.amount) == [1800, 1600, 500])
        #expect(groups.map(\.count) == [2, 2, 1])
        let months = ExpenseMath.monthlyTotals(expenses, end: "2026-11", count: 3)
        #expect(months.map(\.month) == ["2026-09", "2026-10", "2026-11"])
        #expect(months.map(\.amount) == [0, 700, 3200])
    }

    @Test func duplicates() {
        let saved = [expense("9", "2026-11-02", 99.5, "g", store: "st-1")]
        #expect(ExpenseMath.findDuplicate(saved, id: nil, date: "2026-11-02", amount: 99.5, storeId: "st-1", qr: nil)?.id == "9")
        #expect(ExpenseMath.findDuplicate(saved, id: "9", date: "2026-11-02", amount: 99.5, storeId: "st-1", qr: nil) == nil)
        #expect(ExpenseMath.findDuplicate(saved, id: nil, date: "2026-11-03", amount: 99.5, storeId: "st-1", qr: nil) == nil)
        var withQR = expense("10", "2026-11-05", 50, "g")
        let qr = ReceiptQR(seller: "X", vatNumber: "3001", timestamp: "2026-11-05T10:00:00Z", total: 50, vat: 6.52)
        withQR.receipt = ExpenseReceipt(qr: qr)
        #expect(ExpenseMath.findDuplicate([withQR], id: nil, date: "2026-11-06", amount: 1, storeId: nil, qr: qr)?.id == "10")
    }

    @Test func unusualBills() {
        func statement(_ id: String, _ month: MonthKey, _ amount: Double) -> BillStatement {
            BillStatement(id: id, billId: "b", month: month, amount: amount, dueDate: "\(month)-20")
        }
        let history = [statement("1", "2026-01", 300), statement("2", "2026-02", 310), statement("3", "2026-03", 290),
                       statement("4", "2026-04", 600), statement("5", "2026-05", 400)]
        #expect(history.map { ExpenseMath.isUnusual($0, history: history) } == [false, false, false, true, false])
    }

    @Test func renewals() {
        func sub(_ next: ISODate, _ cycle: SubscriptionCycle, _ amount: Double = 120) -> SubscriptionItem {
            SubscriptionItem(id: "s", name: "S", amount: amount, cycle: cycle, nextRenewal: next, categoryId: "c", method: .credit, active: true)
        }
        #expect(ExpenseMath.nextRenewal(sub("2026-01-31", .monthly)) == "2026-02-28")
        #expect(ExpenseMath.nextRenewal(sub("2026-12-15", .monthly)) == "2027-01-15")
        #expect(ExpenseMath.nextRenewal(sub("2026-06-10", .yearly)) == "2027-06-10")
        #expect(ExpenseMath.nextRenewal(sub("2028-02-29", .yearly)) == "2029-02-28")
        #expect(ExpenseMath.monthlyCost(sub("2026-01-01", .yearly, 3600)) == 300)
    }

    @Test func cashBalanceAndCSV() {
        let cash = [CashTransaction(id: "1", staffId: "s", date: "2026-11-01", amount: 1000, kind: .topup),
                    CashTransaction(id: "2", staffId: "s", date: "2026-11-02", amount: -260.4, kind: .expense),
                    CashTransaction(id: "3", staffId: "t", date: "2026-11-02", amount: 500, kind: .topup)]
        #expect(ExpenseMath.cashBalance(cash, staffId: "s") == 739.6)
        var e = expense("1", "2026-11-02", 15, "g")
        e.note = "Milk, \"fresh\""
        let csv = ExpenseMath.csv([e], storeName: { _ in nil }, category: { $0 }, property: { $0 })
        #expect(csv.hasPrefix("\u{FEFF}Date,Amount (SAR)"))
        #expect(csv.hasSuffix(#"2026-11-02,15.00,,,g,p,A,mada,approved,"Milk, ""fresh""""#))
    }
}

@Suite("Signatures")
struct SignatureTests {
    @Test func parsesThePathFormat() {
        let strokes = SignaturePath.strokes(from: "M10 20 L30 40 L50.5 60 M100 110")
        #expect(strokes.count == 2)
        #expect(strokes[0] == [CGPoint(x: 10, y: 20), CGPoint(x: 30, y: 40), CGPoint(x: 50.5, y: 60)])
        #expect(strokes[1] == [CGPoint(x: 100, y: 110)])
        #expect(SignaturePath.strokes(from: "").isEmpty)
    }

    @Test func formatsLikeJavaScript() {
        #expect(SignaturePath.format(12) == "12")
        #expect(SignaturePath.format(12.34) == "12.3")
        #expect(SignaturePath.format(12.36) == "12.4")
        #expect(SignaturePath.point(CGPoint(x: 150, y: 70), in: CGSize(width: 600, height: 240)) == "75 35")
    }
}

@Suite("Store actions for the new screens")
@MainActor
struct ExtraStoreTests {
    private func makeStore() -> HouseholdStore {
        let store = HouseholdStore(container: LocalDatabase.makeContainer(inMemory: true))
        store.wipeLocalData()
        store.useHousehold("test-extras", seedSample: false)
        return store
    }

    private func staffCashExpense(status: ExpenseStatus) -> Expense {
        Expense(id: "e1", date: "2026-11-10", amount: 96.5, categoryId: "g", propertyId: "p", method: .staffCash,
                paidByName: "Lakshmi", paidByStaffId: "cook", status: status, source: .manual)
    }

    @Test func approvingStaffCashDeductsItOnce() {
        let store = makeStore()
        store.saveExpense(staffCashExpense(status: .pending), byStaff: true)
        #expect(store.data.cash.isEmpty)
        if let pending = store.data.expenses.first { store.setStatus(pending, .approved) }
        if let approved = store.data.expenses.first { store.setStatus(approved, .approved) }
        #expect(store.data.cash.count == 1)
        #expect(store.data.cash.first?.amount == -96.5)
        #expect(ExpenseMath.cashBalance(store.data.cash, staffId: "cook") == -96.5)
        if let e = store.data.expenses.first { store.deleteExpense(e) }
        #expect(store.data.cash.isEmpty)
        #expect(store.data.expenses.isEmpty)
    }

    @Test func adminStaffCashExpenseKeepsCashInStep() {
        let store = makeStore()
        var expense = staffCashExpense(status: .approved)
        store.saveExpense(expense, byStaff: false)
        #expect(store.data.cash.count == 1)
        expense.method = .mada
        store.saveExpense(expense, byStaff: false)
        #expect(store.data.cash.isEmpty)
    }

    @Test func payingABillLogsAnExpense() {
        let store = makeStore()
        let bill = Bill(id: "b1", kind: .electricity, name: "Electricity", propertyId: "p")
        store.save(bill)
        store.addStatement(bill: bill, month: "2026-11", amount: 610, dueDate: "2026-11-20")
        store.addStatement(bill: bill, month: "2026-11", amount: 620, dueDate: "2026-11-20")
        #expect(store.data.billStatements.count == 1)
        if let statement = store.data.billStatements.first { store.pay(statement, bill: bill, paidByName: "Admin", date: "2026-11-21") }
        let statement = store.data.billStatements.first
        #expect(statement?.paidOn == "2026-11-21")
        let expense = store.data.expenses.first
        #expect(expense?.amount == 620)
        #expect(expense?.source == .bill)
        #expect(expense?.categoryId == "cat-utilities")
        #expect(expense?.links?.billStatementId == statement?.id)
        #expect(statement?.expenseId == expense?.id)
    }

    @Test func renewingASubscription() {
        let store = makeStore()
        let sub = SubscriptionItem(id: "s1", name: "Streaming", amount: 49, cycle: .monthly, nextRenewal: "2026-12-05",
                                   categoryId: "cat-subscriptions", method: .credit, active: true)
        store.save(sub)
        store.renew(sub, propertyId: "p", paidByName: "Admin", date: "2026-12-05")
        #expect(store.data.subscriptions.first?.nextRenewal == "2027-01-05")
        #expect(store.data.expenses.first?.links?.subscriptionId == "s1")
        #expect(store.data.expenses.first?.source == .subscription)
    }

    @Test func budgetsAreSetAndRemoved() {
        let store = makeStore()
        store.setBudgets(["g": 2000, "d": 500])
        #expect(store.data.budgets.count == 2)
        store.setBudgets(["g": 2500, "d": nil])
        #expect(store.data.budgets.count == 1)
        #expect(store.data.budgets.first?.monthlyLimit == 2500)
    }

    @Test func reportsBecomeRepairJobs() {
        let store = makeStore()
        store.save(Asset(id: "a1", propertyId: "p", type: .system, name: "Pump", status: .working, hue: 0))
        store.addReport(propertyId: "p", assetId: "a1", description: " Loud noise ", reportedByName: "Rahim", staffId: "driver")
        guard let report = store.data.reports.first else {
            Issue.record("No report")
            return
        }
        #expect(report.description == "Loud noise")
        let job = store.convertToJob(report)
        #expect(job.kind == .repair)
        #expect(job.reportId == report.id)
        #expect(store.data.reports.first?.status == .converted)
        #expect(store.data.reports.first?.jobId == job.id)
        #expect(store.asset("a1")?.status == .needsRepair)
    }

    @Test func tasksTickAndStockChecksComplete() {
        let store = makeStore()
        let task = StaffTask(id: "t1", staffId: "cook", propertyId: "p", title: "Pantry check", repeat: .daily, kind: .stockCheck, active: true)
        store.save(task)
        store.toggleTask(task, doneBy: "Lakshmi", date: "2026-11-29")
        #expect(store.data.taskCompletions.count == 1)
        store.toggleTask(task, doneBy: "Lakshmi", date: "2026-11-29")
        #expect(store.data.taskCompletions.isEmpty)
        store.save(InventoryItem(id: "i1", propertyId: "p", name: "Rice", quantity: 5, lowAt: 2))
        store.finishStockCheck(propertyId: "p", counts: ["i1": 1], byName: "Lakshmi", staffId: "cook", taskId: "t1")
        store.finishStockCheck(propertyId: "p", counts: ["i1": 1], byName: "Lakshmi", staffId: "cook", taskId: "t1")
        #expect(store.data.taskCompletions.count == 1)
        #expect(store.data.stockChecks.count == 2)
        #expect(store.data.shopping.count == 1)
    }

    @Test func leaveAndClearanceSave() {
        let store = makeStore()
        store.addLeave(staffId: "cook", type: .annual, start: "2026-12-01", end: "2026-12-10", note: "  ")
        #expect(store.data.leaves.first?.note == nil)
        #expect(store.data.leaves.first.map { StaffExtras.leaveDays($0) } == 10)
        let clearance = Clearance(id: "c1", staffId: "cook", createdOn: "2026-11-29", lastDay: "2026-11-30",
                                  lines: [ClearanceLine(id: "l", labelEn: "Return ticket", labelAr: "تذكرة العودة", amount: 1800, kind: .owed)],
                                  employerSignature: "M1 1 L2 2", workerSignature: "M3 3 L4 4", signedOn: "2026-11-29")
        store.save(clearance)
        #expect(store.data.clearances.first?.employerSignature == "M1 1 L2 2")
    }
}

@Suite("Deep links")
struct DeepLinkTests {
    @Test func assetLinks() throws {
        #expect(DeepLink.assetID(from: try #require(URL(string: "homemanager://assets/asset-car"))) == "asset-car")
        #expect(DeepLink.assetID(from: try #require(URL(string: "homemanager://staff/x"))) == nil)
        #expect(DeepLink.assetID(from: try #require(URL(string: "https://assets/asset-car"))) == nil)
    }
}
