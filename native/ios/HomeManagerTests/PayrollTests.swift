import Testing
@testable import HomeManager

@Suite("Payroll (port of src/lib/payroll.ts)")
struct PayrollTests {
    static func person(
        id: String = "s1",
        start: ISODate = "2024-01-15",
        levels: [(MonthKey, Double)] = [("2024-01", 2000), ("2025-01", 2200)],
        status: StaffStatus = .active,
        endDate: ISODate? = nil
    ) -> Staff {
        Staff(
            id: id, name: "Test Person", role: .driver, nationality: "Test", startDate: start, status: status, endDate: endDate,
            propertyIds: ["p1"], mainPropertyId: "p1",
            salaryLevels: levels.enumerated().map { SalaryLevel(id: "l\($0.offset)", effectiveMonth: $0.element.0, amount: $0.element.1) },
            hue: 0
        )
    }

    @Test func salaryForMonthUsesTheLevelInEffect() {
        let s = Self.person(levels: [("2025-01", 2200), ("2024-01", 2000), ("2026-06", 2500)])
        #expect(Payroll.salaryForMonth(s, "2023-06") == 2000) // before the first level: starting salary
        #expect(Payroll.salaryForMonth(s, "2024-12") == 2000)
        #expect(Payroll.salaryForMonth(s, "2025-01") == 2200)
        #expect(Payroll.salaryForMonth(s, "2026-05") == 2200)
        #expect(Payroll.salaryForMonth(s, "2026-06") == 2500)
        #expect(Payroll.salaryForMonth(Self.person(levels: []), "2026-06") == 0)
    }

    @Test func loanInstallmentsWithSmallerLastOne() {
        let loan = Loan(id: "L", staffId: "s1", date: "2026-05-10", amount: 1100, installment: 500, startMonth: "2026-06")
        #expect(Payroll.installmentCount(loan) == 3)
        #expect(Payroll.loanInstallmentForMonth(loan, "2026-05") == 0)
        #expect(Payroll.loanInstallmentForMonth(loan, "2026-06") == 500)
        #expect(Payroll.loanInstallmentForMonth(loan, "2026-07") == 500)
        #expect(Payroll.loanInstallmentForMonth(loan, "2026-08") == 100)
        #expect(Payroll.loanInstallmentForMonth(loan, "2026-09") == 0)
        #expect(Payroll.loanLastMonth(loan) == "2026-08")

        let zero = Loan(id: "Z", staffId: "s1", date: "2026-05-10", amount: 1000, installment: 0, startMonth: "2026-06")
        #expect(Payroll.installmentCount(zero) == 0)
        #expect(Payroll.loanInstallmentForMonth(zero, "2026-06") == 0)
    }

    @Test func monthBreakdownSubtractsDeductionsAndInstallments() {
        let s = Self.person()
        let loans = [Loan(id: "L", staffId: "s1", date: "2026-05-10", amount: 3000, installment: 500, startMonth: "2026-06")]
        let deductions = [
            Deduction(id: "d1", staffId: "s1", month: "2026-06", amount: 160, reason: "Unpaid leave"),
            Deduction(id: "d2", staffId: "other", month: "2026-06", amount: 999, reason: "Not this person"),
        ]
        let b = Payroll.monthBreakdown(s, "2026-06", deductions: deductions, loans: loans)
        #expect(b.gross == 2200)
        #expect(b.deductions == 160)
        #expect(b.loanInstallments == 500)
        #expect(b.net == 1540)

        let big = [Deduction(id: "d3", staffId: "s1", month: "2026-07", amount: 5000, reason: "More than the salary")]
        #expect(Payroll.monthBreakdown(s, "2026-07", deductions: big, loans: []).net == 0)
    }

    @Test func loanBalanceComesFromPaidMonths() {
        let loan = Loan(id: "L", staffId: "s1", date: "2026-05-10", amount: 3000, installment: 500, startMonth: "2026-06")
        let payments = ["2026-05", "2026-06", "2026-07", "2026-08"].map {
            SalaryPayment(id: "p\($0)", staffId: "s1", month: $0, amount: 1700, paidOn: "\($0)-28", method: .bank)
        }
        #expect(Payroll.loanRepaid(loan, payments: payments) == 1500)
        #expect(Payroll.loanBalance(loan, payments: payments) == 1500)
        #expect(Payroll.totalLoanBalance([loan], payments: payments, staffId: "s1") == 1500)
        #expect(Payroll.totalLoanBalance([loan], payments: payments, staffId: "other") == 0)
    }

    @Test func employedMonthsEndAtLastDayOrToday() {
        let active = Self.person(start: "2026-09-20")
        #expect(Payroll.employedMonths(active, today: "2026-11-29") == ["2026-09", "2026-10", "2026-11"])
        let left = Self.person(start: "2026-01-05", status: .left, endDate: "2026-03-10")
        #expect(Payroll.employedMonths(left, today: "2026-11-29") == ["2026-01", "2026-02", "2026-03"])
    }

    @Test func totals() {
        let payments = [
            SalaryPayment(id: "a", staffId: "s1", month: "2025-12", amount: 2000, paidOn: "2025-12-30", method: .bank),
            SalaryPayment(id: "b", staffId: "s1", month: "2026-01", amount: 2200, paidOn: "2026-01-30", method: .cash),
            SalaryPayment(id: "c", staffId: "s2", month: "2026-01", amount: 1500, paidOn: "2026-01-30", method: .cash),
        ]
        #expect(Payroll.paidInYear(payments, staffId: "s1", year: 2026) == 2200)
        #expect(Payroll.paidAllTime(payments, staffId: "s1") == 4200)
        let benefits = [Benefit(id: "x", staffId: "s1", date: "2026-02-01", type: .ticket, amount: 2450)]
        #expect(Payroll.benefitsTotal(benefits, staffId: "s1") == 2450)
    }

    @Test func contractEndUsesTheLatestExtension() {
        var s = Self.person()
        #expect(Payroll.contractEnd(s) == nil)
        s.contract = Contract(start: "2024-01-15", end: "2026-01-14", extensions: [
            ContractExtension(id: "e2", newEnd: "2028-01-14", addedOn: "2026-12-01"),
            ContractExtension(id: "e1", newEnd: "2027-01-14", addedOn: "2025-12-01"),
        ])
        #expect(Payroll.contractEnd(s) == "2028-01-14")
    }

    @Test func expiryLevels() {
        #expect(ExpiryLevel(days: -1) == .expired)
        #expect(ExpiryLevel(days: 0) == .soon)
        #expect(ExpiryLevel(days: 30) == .soon)
        #expect(ExpiryLevel(days: 31) == .upcoming)
        #expect(ExpiryLevel(days: 90) == .upcoming)
        #expect(ExpiryLevel(days: 91) == .ok)
        #expect(Tone(days: 10) == .danger)
        #expect(Tone(days: 45) == .warning)
        #expect(Tone(days: 200) == .success)
    }
}

@Suite("Alerts")
struct AlertTests {
    private func data(_ staff: [Staff], payments: [SalaryPayment] = []) -> StaffData {
        StaffData(staff: staff, payments: payments, deductions: [], loans: [], benefits: [], documents: [])
    }

    private func paid(_ staffId: String, _ months: [MonthKey]) -> [SalaryPayment] {
        months.map { SalaryPayment(id: "\(staffId)-\($0)", staffId: staffId, month: $0, amount: 2000, paidOn: "\($0)-28", method: .bank) }
    }

    @Test func thisMonthSalaryShowsFromThe25th() {
        let s = PayrollTests.person(start: "2026-10-01")
        let d = data([s], payments: paid("s1", ["2026-10"]))
        #expect(Payroll.buildAlerts(d, today: "2026-11-24").isEmpty)
        let alerts = Payroll.buildAlerts(d, today: "2026-11-25")
        #expect(alerts.count == 1)
        #expect(alerts.first?.kind == .salary)
        #expect(alerts.first?.month == "2026-11")
        #expect(alerts.first?.sortKey == 0)
    }

    @Test func earlierUnpaidMonthsAlwaysShowFirst() {
        let s = PayrollTests.person(start: "2026-09-01")
        var withIqama = s
        withIqama.iqama = NumberedPaper(number: "1", expiry: "2026-12-05")
        let alerts = Payroll.buildAlerts(data([withIqama], payments: paid("s1", ["2026-10"])), today: "2026-11-29")
        // Sort keys: earlier unpaid month −1000, this month 0, then papers by days left.
        #expect(alerts.map(\.kind) == [.salary, .salary, .iqama])
        #expect(alerts[0].month == "2026-09")
        #expect(alerts[1].month == "2026-11")
        #expect(alerts[2].days == 6)
    }

    @Test func papersWithin60DaysOrPast() {
        var s = PayrollTests.person(start: "2026-11-01")
        s.iqama = NumberedPaper(number: "1", expiry: "2026-11-26")      // expired 3 days ago
        s.passport = NumberedPaper(number: "2", expiry: "2027-01-28")   // 60 days: shown
        s.contract = Contract(start: "2026-01-01", end: "2027-01-29")  // 61 days: not shown
        let alerts = Payroll.buildAlerts(data([s], payments: paid("s1", ["2026-11"])), today: "2026-11-29")
        #expect(alerts.map(\.kind) == [.iqama, .passport])
        #expect(alerts[0].days == -3)
        #expect(alerts[1].days == 60)
    }

    @Test func formerStaffAndFilteredStaffHaveNoAlerts() {
        var left = PayrollTests.person(id: "s1", start: "2026-01-01", status: .left, endDate: "2026-03-01")
        left.iqama = NumberedPaper(number: "1", expiry: "2026-11-30")
        let other = PayrollTests.person(id: "s2", start: "2026-11-01")
        let d = data([left, other])
        #expect(Payroll.buildAlerts(d, today: "2026-11-29").map(\.staffId) == ["s2"])
        #expect(Payroll.buildAlerts(d, today: "2026-11-29") { $0.id != "s2" }.isEmpty)
    }
}

@Suite("Salary paid before the app (payroll.test.ts › salary paid before the app)")
struct PaidBeforeAppTests {
    /// The web test's worker: started 10 March 2024, 1,800 then 2,000 from January 2025.
    static let staff = Staff(
        id: "s1", name: "Test", role: .driver, nationality: "X", startDate: "2024-03-10", status: .active,
        propertyIds: ["p"], mainPropertyId: "p",
        salaryLevels: [SalaryLevel(id: "a", effectiveMonth: "2024-03", amount: 1800),
                       SalaryLevel(id: "b", effectiveMonth: "2025-01", amount: 2000)],
        hue: 0
    )

    private func data(_ staff: [Staff], payments: [SalaryPayment] = []) -> StaffData {
        StaffData(staff: staff, payments: payments, deductions: [], loans: [], benefits: [], documents: [])
    }

    private func paidThrough(_ month: MonthKey) -> Staff {
        var s = Self.staff
        s.paidThrough = month
        return s
    }

    @Test func treatsMonthsUpToPaidUpToAsPaid() {
        let s = paidThrough("2026-09")
        #expect(Payroll.isMonthPaid(s, payments: [], month: "2026-09"))
        #expect(!Payroll.isMonthPaid(s, payments: [], month: "2026-10"))
        #expect(!Payroll.isMonthPaid(Self.staff, payments: [], month: "2024-03"))
        let payment = SalaryPayment(id: "p", staffId: "s1", month: "2024-03", amount: 1800, paidOn: "2024-03-28", method: .cash)
        #expect(Payroll.isMonthPaid(Self.staff, payments: [payment], month: "2024-03"))
        #expect(Payroll.paidBeforeApp(s, "2025-06"))
        #expect(!Payroll.paidBeforeApp(Self.staff, "2025-06"))
    }

    @Test func raisesNoAlertsForThoseMonthsAndGroupsTheRestPerPerson() {
        let all = Payroll.buildAlerts(data([Self.staff]), today: "2026-11-29").filter { $0.kind == .salary }
        #expect(all.count == 33) // March 2024 to November 2026 (shown from the 25th)
        let grouped = Payroll.groupSalaryAlerts(all)
        #expect(grouped.count == 1)
        #expect(grouped.first?.months.first == "2024-03")
        #expect(grouped.first?.amount == all.reduce(0) { $0 + ($1.amount ?? 0) })
        let settled = Payroll.buildAlerts(data([paidThrough("2026-10")]), today: "2026-11-29").filter { $0.kind == .salary }
        #expect(settled.compactMap(\.month) == ["2026-11"])
    }

    @Test func groupsKeepPeopleApartAndMonthsInOrder() {
        var other = Self.staff
        other.id = "s2"
        other.startDate = "2026-09-01"
        let alerts = Payroll.buildAlerts(data([paidThrough("2026-09"), other]), today: "2026-11-29")
        let grouped = Payroll.groupSalaryAlerts(alerts)
        #expect(grouped.map(\.staffId).sorted() == ["s1", "s2"])
        #expect(grouped.first { $0.staffId == "s1" }?.months == ["2026-10", "2026-11"])
        #expect(grouped.first { $0.staffId == "s2" }?.months == ["2026-09", "2026-10", "2026-11"])
    }

    @Test func profileClearanceAndRemindersSkipMonthsPaidBeforeTheApp() {
        let s = paidThrough("2026-10")
        #expect(Payroll.unpaidMonths(s, payments: [], today: "2026-11-29") == ["2026-11"])
        var n = 0
        let lines = StaffExtras.defaultClearanceLines(s, data: data([s]), lastDay: "2026-11-20") { n += 1; return "cl\(n)" }
        #expect(lines.filter { $0.labelEn.hasPrefix("Salary for") }.map(\.labelEn) == ["Salary for 2026-11"])
        var appData = AppData()
        appData.staff = [s]
        let plan = ReminderPlanner.plan(appData, today: "2026-11-29")
        #expect(!plan.contains { $0.id.hasPrefix("salary-2026-10") || $0.id.hasPrefix("salary-2024") })
        #expect(plan.contains { $0.id == "salary-2026-11-1" })
    }

    @Test @MainActor func staffFormSavesPaidUpTo() throws {
        let input = StaffInput(name: "Test", role: .driver, nationality: "X", startDate: "2024-03-10", salary: 1800,
                               propertyIds: ["p"], mainPropertyId: "p", status: .active, paidThrough: "2026-10")
        #expect(HouseholdStore.apply(input, to: Self.staff).paidThrough == "2026-10")
        var cleared = input
        cleared.paidThrough = nil
        #expect(HouseholdStore.apply(cleared, to: paidThrough("2026-10")).paidThrough == nil)
        let decoded = try JSONCoding.decode(Staff.self, from: try JSONCoding.object(from: paidThrough("2026-09")))
        #expect(decoded.paidThrough == "2026-09")
    }
}
