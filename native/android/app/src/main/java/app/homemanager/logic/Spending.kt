package app.homemanager.logic

import app.homemanager.data.model.Bill
import app.homemanager.data.model.BillStatement
import app.homemanager.data.model.Budget
import app.homemanager.data.model.CashTransaction
import app.homemanager.data.model.Category
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.Id
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.MonthKey
import app.homemanager.data.model.ReceiptQR
import app.homemanager.data.model.Store
import app.homemanager.data.model.Subscription
import app.homemanager.data.model.SubscriptionCycle
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth
import kotlin.math.abs

/** Port of src/lib/expenses.ts: totals, breakdowns, budgets, duplicates, cash floats, bills and CSV export. */
object Spending {
    /** Expenses that count in totals: approved ones (pending staff expenses wait for an Admin). */
    fun counted(expenses: List<Expense>): List<Expense> = expenses.filter { it.status == ExpenseStatus.approved }

    fun inMonth(expenses: List<Expense>, month: MonthKey): List<Expense> = expenses.filter { Dates.monthKeyOf(it.date) == month }

    fun total(expenses: List<Expense>): Double = round2(expenses.fold(0.0) { s, e -> s + e.amount })

    /** Same as JavaScript `Math.round(n * 100) / 100`. */
    fun round2(n: Double): Double = Math.round(n * 100) / 100.0

    data class Slice(val key: String, val amount: Double, val count: Int)

    /** Sums by key, largest first (insertion order breaks ties, like the web's stable sort). */
    fun groupBy(expenses: List<Expense>, keyOf: (Expense) -> String?): List<Slice> {
        val map = LinkedHashMap<String, Pair<Double, Int>>()
        for (e in expenses) {
            val key = keyOf(e) ?: ""
            val (amount, count) = map[key] ?: (0.0 to 0)
            map[key] = (amount + e.amount) to (count + 1)
        }
        return map.map { (k, v) -> Slice(k, round2(v.first), v.second) }.sortedByDescending { it.amount }
    }

    data class MonthTotal(val month: MonthKey, val amount: Double)

    /** Totals for the last [count] months ending at [end], oldest first. */
    fun monthlyTotals(expenses: List<Expense>, end: MonthKey, count: Int): List<MonthTotal> =
        (count - 1 downTo 0).map { i ->
            val m = Dates.addMonths(end, -i)
            MonthTotal(m, total(inMonth(expenses, m)))
        }

    enum class BudgetLevel { ok, warning, over }

    data class BudgetStatus(val budget: Budget, val spent: Double, val fraction: Double, val level: BudgetLevel)

    fun budgetStatus(budgets: List<Budget>, expenses: List<Expense>, month: MonthKey): List<BudgetStatus> {
        val monthExpenses = counted(inMonth(expenses, month))
        return budgets.map { budget ->
            val spent = total(monthExpenses.filter { it.categoryId == budget.categoryId })
            val fraction = if (budget.monthlyLimit > 0) spent / budget.monthlyLimit else 0.0
            val level = when {
                fraction >= 1 -> BudgetLevel.over
                fraction >= 0.8 -> BudgetLevel.warning
                else -> BudgetLevel.ok
            }
            BudgetStatus(budget, spent, fraction, level)
        }
    }

    /** What a new or edited expense looks like, for the duplicate check. */
    data class Draft(val id: Id? = null, val date: IsoDate, val amount: Double, val storeId: Id? = null, val qr: ReceiptQR? = null)

    /** Another expense that looks like the same receipt: same QR, or same store + date + amount. */
    fun findDuplicate(expenses: List<Expense>, draft: Draft): Expense? = expenses.firstOrNull { e ->
        if (draft.id != null && e.id == draft.id) return@firstOrNull false
        val q1 = e.receipt?.qr
        val q2 = draft.qr
        if (q1 != null && q2 != null && q1.vatNumber == q2.vatNumber && q1.timestamp == q2.timestamp && q1.total == q2.total) {
            return@firstOrNull true
        }
        draft.storeId != null && e.storeId == draft.storeId && e.date == draft.date && abs(e.amount - draft.amount) < 0.01
    }

    fun cashBalance(cash: List<CashTransaction>, staffId: Id): Double =
        round2(cash.filter { it.staffId == staffId }.fold(0.0) { s, c -> s + c.amount })

    /** Bill statements not yet paid, soonest due first. */
    fun unpaidStatements(statements: List<BillStatement>): List<BillStatement> =
        statements.filter { it.paidOn == null }.sortedBy { it.dueDate }

    fun statementsFor(statements: List<BillStatement>, billId: Id): List<BillStatement> =
        statements.filter { it.billId == billId }.sortedBy { it.month }

    /** Flags a statement much higher than the same bill's average (possible leak or fault). */
    fun isUnusual(statement: BillStatement, history: List<BillStatement>): Boolean {
        val others = history.filter { it.id != statement.id && it.month < statement.month }.takeLast(6)
        if (others.size < 3) return false
        val avg = others.fold(0.0) { s, x -> s + x.amount } / others.size
        return statement.amount > avg * 1.6
    }

    fun nextRenewal(sub: Subscription): IsoDate {
        if (sub.cycle == SubscriptionCycle.yearly) {
            val parts = sub.nextRenewal.split("-").map { it.toIntOrNull() ?: 0 }
            return "${parts[0] + 1}-${pad2(parts.getOrElse(1) { 0 })}-${pad2(parts.getOrElse(2) { 0 })}"
        }
        val next = Dates.addMonths(Dates.monthKeyOf(sub.nextRenewal), 1)
        val day = sub.nextRenewal.substring(8, 10).toIntOrNull() ?: 1
        val (y, m) = next.split("-").map { it.toInt() }
        val last = YearMonth.of(y, m).lengthOfMonth()
        return "$next-${pad2(minOf(day, last))}"
    }

    fun monthlyCost(sub: Subscription): Double = if (sub.cycle == SubscriptionCycle.yearly) round2(sub.amount / 12) else sub.amount

    fun <T> dueSoon(items: List<T>, dateOf: (T) -> IsoDate?, today: IsoDate, withinDays: Int): List<T> =
        items.filter { t -> dateOf(t)?.let { Dates.daysBetween(today, it) <= withinDays } ?: false }

    fun billLabel(bill: Bill?): String = bill?.name ?: ""

    /** JavaScript `Number.prototype.toFixed(2)`: rounds the exact binary value half up. */
    fun toFixed2(n: Double): String = BigDecimal(n).setScale(2, RoundingMode.HALF_UP).toPlainString()

    private fun csvCell(value: String?): String {
        val s = value ?: ""
        return if (s.contains('"') || s.contains(',') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    /** CSV for a month of expenses (opens in Excel). Same columns and format as the web export. */
    fun expensesCSV(
        stores: List<Store>,
        expenses: List<Expense>,
        property: (Id) -> String,
        category: (Id) -> String,
    ): String {
        val header = listOf("Date", "Amount (SAR)", "VAT", "Store", "Category", "Property", "Paid by", "Method", "Status", "Note")
        val rows = expenses.sortedBy { it.date }.map { e ->
            listOf(
                e.date,
                toFixed2(e.amount),
                e.vat?.let(::toFixed2),
                stores.firstOrNull { it.id == e.storeId }?.name,
                category(e.categoryId),
                property(e.propertyId),
                e.paidByName,
                e.method.name,
                e.status.name,
                e.note,
            )
        }
        // A byte-order mark makes Excel read Arabic text correctly.
        return "﻿" + (listOf(header) + rows).joinToString("\n") { r -> r.joinToString(",") { csvCell(it) } }
    }

    /** Display name of a category id in the current language. */
    fun categoryName(categories: List<Category>, id: Id?, arabic: Boolean): String {
        val c = categories.firstOrNull { it.id == id } ?: return "—"
        return if (arabic && !c.nameAr.isNullOrBlank()) c.nameAr else c.name
    }

    private fun pad2(n: Int) = n.toString().padStart(2, '0')
}
