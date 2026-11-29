package app.homemanager.logic

import app.homemanager.data.model.Contract
import app.homemanager.data.model.ContractExtension
import app.homemanager.data.model.Deduction
import app.homemanager.data.model.IdPaper
import app.homemanager.data.model.Loan
import app.homemanager.data.model.PaymentMethod
import app.homemanager.data.model.SalaryLevel
import app.homemanager.data.model.SalaryPayment
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PayrollTest {
    private val staff = Staff(
        id = "s1",
        name = "Test",
        startDate = "2025-01-15",
        salaryLevels = listOf(
            // Deliberately out of order: the code must sort.
            SalaryLevel("l3", "2026-06", 2500.0),
            SalaryLevel("l1", "2025-01", 2000.0),
            SalaryLevel("l2", "2026-01", 2200.0),
        ),
    )

    private fun paid(month: String, amount: Double = 1.0) = SalaryPayment("p-$month", "s1", month, amount, "$month-28", PaymentMethod.bank)

    @Test fun salaryForMonthFollowsLevels() {
        assertEquals(2000.0, Payroll.salaryForMonth(staff, "2024-06"), 0.0) // before the first level: starting salary
        assertEquals(2000.0, Payroll.salaryForMonth(staff, "2025-12"), 0.0)
        assertEquals(2200.0, Payroll.salaryForMonth(staff, "2026-01"), 0.0)
        assertEquals(2200.0, Payroll.salaryForMonth(staff, "2026-05"), 0.0)
        assertEquals(2500.0, Payroll.salaryForMonth(staff, "2026-11"), 0.0)
        assertEquals(0.0, Payroll.salaryForMonth(staff.copy(salaryLevels = emptyList()), "2026-11"), 0.0)
    }

    @Test fun loanInstallmentsWithSmallerLastOne() {
        val loan = Loan("l", "s1", "2026-01-10", 1300.0, 500.0, "2026-02")
        assertEquals(3, Payroll.installmentCount(loan))
        assertEquals(0.0, Payroll.loanInstallmentForMonth(loan, "2026-01"), 0.0)
        assertEquals(500.0, Payroll.loanInstallmentForMonth(loan, "2026-02"), 0.0)
        assertEquals(500.0, Payroll.loanInstallmentForMonth(loan, "2026-03"), 0.0)
        assertEquals(300.0, Payroll.loanInstallmentForMonth(loan, "2026-04"), 0.0)
        assertEquals(0.0, Payroll.loanInstallmentForMonth(loan, "2026-05"), 0.0)
        assertEquals("2026-04", Payroll.loanLastMonth(loan))
        assertEquals(0, Payroll.installmentCount(loan.copy(installment = 0.0)))
    }

    @Test fun monthBreakdownSubtractsDeductionsAndInstallments() {
        val deductions = listOf(
            Deduction("d1", "s1", "2026-11", 160.0, "Unpaid leave"),
            Deduction("d2", "other", "2026-11", 999.0, "Not this person"),
        )
        val loans = listOf(Loan("l", "s1", "2026-09-01", 3000.0, 500.0, "2026-10"))
        val b = Payroll.monthBreakdown(staff, "2026-11", deductions, loans)
        assertEquals(2500.0, b.gross, 0.0)
        assertEquals(160.0, b.deductions, 0.0)
        assertEquals(500.0, b.loanInstallments, 0.0)
        assertEquals(1840.0, b.net, 0.0)
        // Net never goes below zero.
        val big = listOf(Deduction("d3", "s1", "2026-11", 5000.0, "x"))
        assertEquals(0.0, Payroll.monthBreakdown(staff, "2026-11", big, emptyList()).net, 0.0)
    }

    @Test fun loanBalanceCountsOnlyPaidMonths() {
        val loan = Loan("l", "s1", "2026-07-01", 3000.0, 500.0, "2026-07")
        val payments = listOf(paid("2026-06"), paid("2026-07"), paid("2026-08"), paid("2026-10"))
        assertEquals(1500.0, Payroll.loanRepaid(loan, payments), 0.0)
        assertEquals(1500.0, Payroll.loanBalance(loan, payments), 0.0)
        assertEquals(1500.0, Payroll.totalLoanBalance(listOf(loan), payments, "s1"), 0.0)
        assertEquals(0.0, Payroll.totalLoanBalance(listOf(loan), payments, "other"), 0.0)
    }

    @Test fun totalsAndContractEnd() {
        val payments = listOf(paid("2025-12", 2000.0), paid("2026-01", 2200.0), paid("2026-02", 2200.0))
        assertEquals(4400.0, Payroll.paidInYear(payments, "s1", 2026), 0.0)
        assertEquals(6400.0, Payroll.paidAllTime(payments, "s1"), 0.0)
        assertNull(Payroll.contractEnd(staff))
        val withContract = staff.copy(
            contract = Contract(
                "2025-01-15",
                "2027-01-14",
                listOf(
                    ContractExtension("e2", "2029-01-14", "2026-01-01"),
                    ContractExtension("e1", "2028-01-14", "2025-06-01"),
                ),
            ),
        )
        assertEquals("2029-01-14", Payroll.contractEnd(withContract))
    }

    @Test fun employedMonthsStopsAtLastDay() {
        val left = staff.copy(status = StaffStatus.left, endDate = "2025-03-10")
        assertEquals(listOf("2025-01", "2025-02", "2025-03"), Payroll.employedMonths(left, "2026-11-29"))
        assertEquals(23, Payroll.employedMonths(staff, "2026-11-29").size)
    }

    @Test fun expiryLevels() {
        assertEquals(ExpiryLevel.expired, Payroll.expiryLevel(-1))
        assertEquals(ExpiryLevel.soon, Payroll.expiryLevel(0))
        assertEquals(ExpiryLevel.soon, Payroll.expiryLevel(30))
        assertEquals(ExpiryLevel.upcoming, Payroll.expiryLevel(31))
        assertEquals(ExpiryLevel.upcoming, Payroll.expiryLevel(90))
        assertEquals(ExpiryLevel.ok, Payroll.expiryLevel(91))
    }

    @Test fun currentMonthSalaryAlertShowsFromThe25th() {
        val s = staff.copy(startDate = "2026-10-01")
        val data = StaffData(staff = listOf(s), payments = listOf(paid("2026-10")))
        val on24 = Payroll.buildAlerts(data, "2026-11-24")
        assertTrue(on24.isEmpty())
        val on25 = Payroll.buildAlerts(data, "2026-11-25")
        assertEquals(1, on25.size)
        val alert = on25.single() as Alert.Salary
        assertEquals("2026-11", alert.month)
        assertEquals(2500.0, alert.amount, 0.0)
        assertEquals(0, alert.sortKey)
    }

    @Test fun earlierUnpaidMonthsComeFirst() {
        val s = staff.copy(startDate = "2026-09-01", iqama = IdPaper("1", "2026-12-01"))
        val data = StaffData(staff = listOf(s), payments = listOf(paid("2026-10")))
        val alerts = Payroll.buildAlerts(data, "2026-11-26")
        // Earlier unpaid months sort first (-1000), then this month (0), then the iqama (5 days → 5).
        assertEquals(3, alerts.size)
        assertEquals("2026-09", (alerts[0] as Alert.Salary).month)
        assertEquals("2026-11", (alerts[1] as Alert.Salary).month)
        val iqama = alerts[2] as Alert.Dated
        assertEquals(DateAlertKind.iqama, iqama.kind)
        assertEquals(5, iqama.days)
    }

    @Test fun dateAlertsWithin60DaysOrPast() {
        val s = staff.copy(
            startDate = "2026-11-01",
            iqama = IdPaper("1", "2027-01-28"), // 60 days → shown
            passport = IdPaper("2", "2027-01-29"), // 61 days → not shown
            contract = Contract("2025-01-01", "2026-11-20"), // ended 9 days ago → shown
        )
        val alerts = Payroll.buildAlerts(StaffData(staff = listOf(s), payments = listOf(paid("2026-11"))), "2026-11-29")
        val kinds = alerts.filterIsInstance<Alert.Dated>().map { it.kind to it.days }
        assertEquals(listOf(DateAlertKind.contract to -9, DateAlertKind.iqama to 60), kinds)
    }

    @Test fun formerAndFilteredStaffHaveNoAlerts() {
        val left = staff.copy(status = StaffStatus.left, endDate = "2026-05-01", iqama = IdPaper("1", "2026-12-01"))
        assertTrue(Payroll.buildAlerts(StaffData(staff = listOf(left)), "2026-11-29").isEmpty())
        val active = staff.copy(iqama = IdPaper("1", "2026-12-01"))
        assertTrue(Payroll.buildAlerts(StaffData(staff = listOf(active)), "2026-11-29") { false }.isEmpty())
    }

    @Test fun unpaidMonths() {
        val s = staff.copy(startDate = "2026-09-01")
        assertEquals(listOf("2026-09", "2026-11"), Payroll.unpaidMonths(s, listOf(paid("2026-10")), "2026-11-03"))
    }
}
