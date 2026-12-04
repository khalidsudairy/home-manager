package app.homemanager.logic

import app.homemanager.data.model.Benefit
import app.homemanager.data.model.Deduction
import app.homemanager.data.model.Id
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.Loan
import app.homemanager.data.model.MonthKey
import app.homemanager.data.model.SalaryLevel
import app.homemanager.data.model.SalaryPayment
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffDocument
import app.homemanager.data.model.StaffStatus
import kotlin.math.ceil
import kotlin.math.max

/** The staff collections payroll needs (mirrors `StaffData` in types.ts). */
data class StaffData(
    val staff: List<Staff> = emptyList(),
    val payments: List<SalaryPayment> = emptyList(),
    val deductions: List<Deduction> = emptyList(),
    val loans: List<Loan> = emptyList(),
    val benefits: List<Benefit> = emptyList(),
    val documents: List<StaffDocument> = emptyList(),
)

data class MonthBreakdown(
    val month: MonthKey,
    val gross: Double,
    val deductions: Double,
    val loanInstallments: Double,
    val net: Double,
)

enum class ExpiryLevel { expired, soon, upcoming, ok }

enum class DateAlertKind { iqama, passport, contract }

/** Things that need the Admin's attention (port of `Alert` in payroll.ts). */
sealed interface Alert {
    val staffId: Id
    val sortKey: Int

    data class Salary(override val staffId: Id, val month: MonthKey, val amount: Double, override val sortKey: Int) : Alert

    data class Dated(
        val kind: DateAlertKind,
        override val staffId: Id,
        val date: IsoDate,
        val days: Int,
        override val sortKey: Int,
    ) : Alert
}

/** Port of src/lib/payroll.ts. Pure functions, no Android, easy to test. */
object Payroll {
    fun sortedLevels(staff: Staff): List<SalaryLevel> = staff.salaryLevels.sortedBy { it.effectiveMonth }

    /** Monthly salary in effect for a month. Months before the first level use the starting salary. */
    fun salaryForMonth(staff: Staff, month: MonthKey): Double {
        val levels = sortedLevels(staff)
        if (levels.isEmpty()) return 0.0
        var amount = levels.first().amount
        for (level in levels) {
            if (level.effectiveMonth <= month) amount = level.amount
        }
        return amount
    }

    fun currentSalary(staff: Staff, today: IsoDate): Double = salaryForMonth(staff, Dates.monthKeyOf(today))

    fun installmentCount(loan: Loan): Int {
        if (loan.installment <= 0) return 0
        return ceil(loan.amount / loan.installment).toInt()
    }

    /** The installment taken from salary for a month (the last one may be smaller). */
    fun loanInstallmentForMonth(loan: Loan, month: MonthKey): Double {
        val count = installmentCount(loan)
        if (count == 0 || month < loan.startMonth) return 0.0
        val index = Dates.monthRange(loan.startMonth, month).size - 1
        if (index >= count) return 0.0
        if (index == count - 1) return loan.amount - loan.installment * (count - 1)
        return loan.installment
    }

    fun loanLastMonth(loan: Loan): MonthKey = Dates.addMonths(loan.startMonth, max(installmentCount(loan) - 1, 0))

    fun monthBreakdown(staff: Staff, month: MonthKey, deductions: List<Deduction>, loans: List<Loan>): MonthBreakdown {
        val gross = salaryForMonth(staff, month)
        val deducted = deductions.filter { it.staffId == staff.id && it.month == month }.sumOf { it.amount }
        val installments = loans.filter { it.staffId == staff.id }.sumOf { loanInstallmentForMonth(it, month) }
        return MonthBreakdown(month, gross, deducted, installments, max(gross - deducted - installments, 0.0))
    }

    fun monthBreakdown(staff: Staff, month: MonthKey, data: StaffData): MonthBreakdown =
        monthBreakdown(staff, month, data.deductions, data.loans)

    /** Months the person has been employed, from their start month to their last month (or this month). */
    fun employedMonths(staff: Staff, today: IsoDate): List<MonthKey> {
        val end = if (staff.status == StaffStatus.left && staff.endDate != null) {
            Dates.monthKeyOf(staff.endDate)
        } else {
            Dates.monthKeyOf(today)
        }
        return Dates.monthRange(Dates.monthKeyOf(staff.startDate), end)
    }

    fun paymentFor(payments: List<SalaryPayment>, staffId: Id, month: MonthKey): SalaryPayment? =
        payments.firstOrNull { it.staffId == staffId && it.month == month }

    /** Paid outside the app, before the household started using it ("Salary paid up to" on the staff form). */
    fun paidBeforeApp(staff: Staff, month: MonthKey): Boolean {
        val through = staff.paidThrough
        return !through.isNullOrEmpty() && month <= through
    }

    /** A month needs no payment: it was paid in the app, or before the app. */
    fun isMonthPaid(staff: Staff, payments: List<SalaryPayment>, month: MonthKey): Boolean =
        paidBeforeApp(staff, month) || paymentFor(payments, staff.id, month) != null

    /** Unpaid salary alerts for one person: every unpaid month (oldest first) and the total. */
    data class SalaryGroup(val staffId: Id, val months: List<MonthKey>, val amount: Double)

    /** Unpaid salary alerts grouped per person, in the order people first appear (web groupSalaryAlerts). */
    fun groupSalaryAlerts(alerts: List<Alert>): List<SalaryGroup> {
        val out = LinkedHashMap<Id, SalaryGroup>()
        for (a in alerts) {
            if (a !is Alert.Salary) continue
            val g = out[a.staffId] ?: SalaryGroup(a.staffId, emptyList(), 0.0)
            out[a.staffId] = g.copy(months = g.months + a.month, amount = g.amount + a.amount)
        }
        return out.values.map { it.copy(months = it.months.sorted()) }
    }

    fun paidInYear(payments: List<SalaryPayment>, staffId: Id, year: Int): Double =
        payments.filter { it.staffId == staffId && Dates.yearOf(it.month) == year }.sumOf { it.amount }

    fun paidAllTime(payments: List<SalaryPayment>, staffId: Id): Double =
        payments.filter { it.staffId == staffId }.sumOf { it.amount }

    fun benefitsTotal(benefits: List<Benefit>, staffId: Id): Double =
        benefits.filter { it.staffId == staffId }.sumOf { it.amount }

    /** Amount of a loan already recovered: installments for months whose salary was paid. */
    fun loanRepaid(loan: Loan, payments: List<SalaryPayment>): Double =
        payments.filter { it.staffId == loan.staffId }.sumOf { loanInstallmentForMonth(loan, it.month) }

    fun loanBalance(loan: Loan, payments: List<SalaryPayment>): Double =
        max(loan.amount - loanRepaid(loan, payments), 0.0)

    fun totalLoanBalance(loans: List<Loan>, payments: List<SalaryPayment>, staffId: Id? = null): Double =
        loans.filter { staffId == null || it.staffId == staffId }.sumOf { loanBalance(it, payments) }

    fun deductionsFor(deductions: List<Deduction>, staffId: Id): List<Deduction> =
        deductions.filter { it.staffId == staffId }.sortedByDescending { it.month }

    /** Effective contract end, after extensions. */
    fun contractEnd(staff: Staff): IsoDate? {
        val contract = staff.contract ?: return null
        val last = contract.extensions.maxByOrNull { it.newEnd }
        return last?.newEnd ?: contract.end
    }

    fun expiryLevel(days: Int): ExpiryLevel = when {
        days < 0 -> ExpiryLevel.expired
        days <= 30 -> ExpiryLevel.soon
        days <= 90 -> ExpiryLevel.upcoming
        else -> ExpiryLevel.ok
    }

    /** Day of the month from which this month's unpaid salary is shown as an alert. */
    const val SALARY_ALERT_DAY = 25

    /** Iqama, passport and contract alerts show this many days ahead. */
    const val DATE_ALERT_DAYS = 60

    /**
     * Things that need the Admin's attention:
     * - this month's salary not paid yet (shown from the 25th) and any earlier unpaid month,
     * - iqama, passport or contract ending within 60 days or already past.
     */
    fun buildAlerts(data: StaffData, today: IsoDate, staffFilter: (Staff) -> Boolean = { true }): List<Alert> {
        val alerts = ArrayList<Alert>()
        val thisMonth = Dates.monthKeyOf(today)
        val day = today.substring(8, 10).toIntOrNull() ?: 1
        for (s in data.staff) {
            if (s.status != StaffStatus.active || !staffFilter(s)) continue
            for (m in employedMonths(s, today)) {
                if (m == thisMonth && day < SALARY_ALERT_DAY) continue
                if (!isMonthPaid(s, data.payments, m)) {
                    val b = monthBreakdown(s, m, data)
                    alerts.add(Alert.Salary(s.id, m, b.net, sortKey = if (m < thisMonth) -1000 else 0))
                }
            }
            val dated = listOf(
                DateAlertKind.iqama to s.iqama?.expiry,
                DateAlertKind.passport to s.passport?.expiry,
                DateAlertKind.contract to contractEnd(s),
            )
            for ((kind, date) in dated) {
                if (date == null) continue
                val days = Dates.daysBetween(today, date)
                if (days <= DATE_ALERT_DAYS) alerts.add(Alert.Dated(kind, s.id, date, days, sortKey = days))
            }
        }
        // sortedBy is stable, like Array.prototype.sort in the web app.
        return alerts.sortedBy { it.sortKey }
    }

    /** Unpaid months for an active staff member, oldest first (used by the bottom "Mark paid" bar). */
    fun unpaidMonths(staff: Staff, payments: List<SalaryPayment>, today: IsoDate): List<MonthKey> =
        if (staff.status != StaffStatus.active) {
            emptyList()
        } else {
            employedMonths(staff, today).filter { !isMonthPaid(staff, payments, it) }
        }
}
