package app.homemanager.data.actions

import app.homemanager.data.model.Bill
import app.homemanager.data.model.BillStatement
import app.homemanager.data.model.Budget
import app.homemanager.data.model.CashKind
import app.homemanager.data.model.CashTransaction
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseLinks
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseSource
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.Id
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.MonthKey
import app.homemanager.data.model.Store
import app.homemanager.data.model.Subscription
import app.homemanager.data.store.Collections
import app.homemanager.data.store.HouseholdStore
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.Spending
import java.time.LocalDate

/** Expenses, bills, subscriptions, budgets, staff cash and stores (the web screens' store calls). */
class ExpenseActions(
    private val store: HouseholdStore,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private fun todayIso() = Dates.toIsoDate(today())

    /**
     * Saves an expense from the form. Staff purchases wait for approval; an Admin's approved
     * "staff cash" purchase comes out of that worker's cash (one linked entry, kept in step).
     */
    fun save(expense: Expense, byStaff: Boolean) {
        store.edit {
            upsert(Collections.expenses, expense)
            val linked = store.data.cash.firstOrNull { it.expenseId == expense.id }
            val payer = expense.paidByStaffId
            when {
                byStaff -> Unit // Comes out of their cash when an Admin approves it.
                expense.method == ExpenseMethod.staffCash && payer != null && expense.status == ExpenseStatus.approved ->
                    upsert(
                        Collections.cash,
                        CashTransaction(linked?.id ?: Ids.newId("cash"), payer, expense.date, -expense.amount, CashKind.expense, expenseId = expense.id),
                    )
                linked != null -> delete(Collections.cash, linked.id)
            }
        }
    }

    /** Approve or reject a staff expense. Approving a staff-cash purchase deducts it from their cash once. */
    fun setStatus(expense: Expense, status: ExpenseStatus) {
        store.edit {
            upsert(Collections.expenses, expense.copy(status = status))
            val payer = expense.paidByStaffId
            if (status == ExpenseStatus.approved && expense.method == ExpenseMethod.staffCash && payer != null &&
                store.data.cash.none { it.expenseId == expense.id }
            ) {
                upsert(Collections.cash, CashTransaction(Ids.newId("cash"), payer, expense.date, -expense.amount, CashKind.expense, expenseId = expense.id))
            }
        }
    }

    fun delete(expense: Expense) {
        store.edit {
            store.data.cash.firstOrNull { it.expenseId == expense.id }?.let { delete(Collections.cash, it.id) }
            delete(Collections.expenses, expense.id)
        }
    }

    // ---------- Stores ----------

    fun createStore(name: String, icon: String, categoryId: Id?, vatNumber: String?): Store {
        val s = Store(Ids.newId("st"), name.trim(), icon, STORE_COLORS[store.data.stores.size % STORE_COLORS.size], categoryId, vatNumber)
        store.upsert(Collections.stores, s)
        return s
    }

    fun saveStore(s: Store) = store.upsert(Collections.stores, s)

    fun deleteStore(id: Id) = store.delete(Collections.stores, id)

    // ---------- Bills ----------

    fun saveBill(bill: Bill) = store.upsert(Collections.bills, bill)

    fun deleteBill(id: Id) = store.delete(Collections.bills, id)

    /** Adds (or replaces) a month's bill. */
    fun addStatement(bill: Bill, month: MonthKey, amount: Double, dueDate: IsoDate) {
        val existing = Spending.statementsFor(store.data.billStatements, bill.id).firstOrNull { it.month == month }
        store.upsert(Collections.billStatements, BillStatement(existing?.id ?: Ids.newId("bs"), bill.id, month, amount, dueDate))
    }

    /** Paying a bill creates the expense and links it back. */
    fun payStatement(bill: Bill, statement: BillStatement) {
        val expenseId = Ids.newId("exp")
        val day = todayIso()
        store.edit {
            upsert(
                Collections.expenses,
                Expense(
                    id = expenseId,
                    date = day,
                    amount = statement.amount,
                    categoryId = "cat-utilities",
                    propertyId = bill.propertyId,
                    method = ExpenseMethod.bank,
                    paidByName = YOU,
                    status = ExpenseStatus.approved,
                    source = ExpenseSource.bill,
                    note = bill.name,
                    links = ExpenseLinks(billStatementId = statement.id),
                ),
            )
            upsert(Collections.billStatements, statement.copy(paidOn = day, expenseId = expenseId))
        }
    }

    // ---------- Subscriptions ----------

    fun saveSubscription(sub: Subscription) = store.upsert(Collections.subscriptions, sub)

    fun deleteSubscription(id: Id) = store.delete(Collections.subscriptions, id)

    /** "Renewed": logs the payment as an expense and moves the renewal date on. */
    fun renewed(sub: Subscription) {
        store.edit {
            upsert(
                Collections.expenses,
                Expense(
                    id = Ids.newId("exp"),
                    date = todayIso(),
                    amount = sub.amount,
                    categoryId = sub.categoryId,
                    propertyId = store.data.properties.firstOrNull()?.id.orEmpty(),
                    method = sub.method,
                    paidByName = YOU,
                    status = ExpenseStatus.approved,
                    source = ExpenseSource.subscription,
                    note = sub.name,
                    links = ExpenseLinks(subscriptionId = sub.id),
                ),
            )
            upsert(Collections.subscriptions, sub.copy(nextRenewal = Spending.nextRenewal(sub)))
        }
    }

    // ---------- Budgets and cash ----------

    /** Category id → monthly limit; null or 0 removes the budget. */
    fun saveBudgets(limits: Map<Id, Double?>) {
        store.edit {
            for ((categoryId, limit) in limits) {
                val existing = store.data.budgets.firstOrNull { it.categoryId == categoryId }
                if (limit != null && limit > 0) {
                    upsert(Collections.budgets, Budget(existing?.id ?: Ids.newId("bud"), categoryId, limit))
                } else if (existing != null) {
                    delete(Collections.budgets, existing.id)
                }
            }
        }
    }

    /** Cash given to a worker (positive) or returned by them (negative). */
    fun addCash(staffId: Id, kind: CashKind, amount: Double, date: IsoDate, note: String?) {
        val signed = if (kind == CashKind.topup) amount else -amount
        store.upsert(Collections.cash, CashTransaction(Ids.newId("cash"), staffId, date, signed, kind, note = note?.trim()?.ifEmpty { null }))
    }

    companion object {
        /** What the web writes for "paid by" when an Admin paid (shown as "You" / "أنت"). */
        const val YOU = "You"
        val STORE_COLORS = listOf("#2F8F5B", "#2C5AA0", "#C0392B", "#D9822B", "#1F7A8C", "#6B4FA0", "#5B6770", "#B4472E")
        val STORE_FORM_COLORS = listOf("#2F8F5B", "#2C5AA0", "#C0392B", "#D9822B", "#1F7A8C", "#6B4FA0", "#5B6770", "#B4472E", "#D62828", "#4F7A47", "#C41E3A", "#222222")
        val STORE_ICONS = listOf("cart", "utensils", "pulse", "fuel", "wrench", "box", "leaf", "smile", "bolt", "tv", "gift", "tag")
    }
}
