package app.homemanager.data

import app.homemanager.data.actions.ExpenseActions
import app.homemanager.data.actions.HouseActions
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.CashKind
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseSource
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.ReportStatus
import app.homemanager.data.model.StaffTaskKind
import app.homemanager.data.model.StoredFile
import app.homemanager.data.store.HouseholdStore
import app.homemanager.data.store.InMemoryTextFile
import app.homemanager.logic.Spending
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.Executor

/** What the phase-2 screens rely on: the web's store rules for expenses, bills, jobs, reports and stock. */
class ActionsTest {
    private val today = LocalDate.of(2026, 11, 29)
    private val store = HouseholdStore(InMemoryTextFile(), { today }, Executor { it.run() })
    private val expenses = ExpenseActions(store) { today }
    private val house = HouseActions(store, now = { Instant.parse("2026-11-29T12:00:00Z") }, today = { today })

    private fun staffPurchase(id: String) = Expense(
        id = id,
        date = "2026-11-29",
        amount = 45.0,
        propertyId = "prop-home",
        method = ExpenseMethod.staffCash,
        paidByName = "Lakshmi Perera",
        paidByStaffId = "staff-cook",
        status = ExpenseStatus.pending,
    )

    @Test fun approvingAStaffCashPurchaseDeductsItOnce() {
        val before = Spending.cashBalance(store.data.cash, "staff-cook")
        val e = staffPurchase("exp-test")
        expenses.save(e, byStaff = true)
        assertEquals(before, Spending.cashBalance(store.data.cash, "staff-cook"), 0.0)
        expenses.setStatus(e, ExpenseStatus.approved)
        expenses.setStatus(store.data.expenses.first { it.id == "exp-test" }, ExpenseStatus.approved)
        assertEquals(before - 45.0, Spending.cashBalance(store.data.cash, "staff-cook"), 0.001)
        assertEquals(1, store.data.cash.count { it.expenseId == "exp-test" && it.kind == CashKind.expense })
        // Deleting the expense takes the cash entry with it.
        expenses.delete(store.data.expenses.first { it.id == "exp-test" })
        assertEquals(before, Spending.cashBalance(store.data.cash, "staff-cook"), 0.001)
    }

    @Test fun anAdminsStaffCashExpenseKeepsOneLinkedEntryInStep() {
        val e = staffPurchase("exp-admin").copy(status = ExpenseStatus.approved)
        expenses.save(e, byStaff = false)
        expenses.save(e.copy(amount = 60.0), byStaff = false)
        val linked = store.data.cash.filter { it.expenseId == "exp-admin" }
        assertEquals(1, linked.size)
        assertEquals(-60.0, linked.single().amount, 0.0)
        // Paid by card instead: the cash entry goes.
        expenses.save(e.copy(method = ExpenseMethod.mada), byStaff = false)
        assertTrue(store.data.cash.none { it.expenseId == "exp-admin" })
    }

    @Test fun markPaidOnABillCreatesTheExpense() {
        val bill = store.data.bills.first { it.id == "bill-elec-home" }
        // On 29 Nov every sample bill is paid, so add December's.
        expenses.addStatement(bill, "2026-12", 410.0, "2026-12-20")
        val open = Spending.unpaidStatements(store.data.billStatements.filter { it.billId == bill.id }).single()
        expenses.payStatement(bill, open)
        val paid = store.data.billStatements.first { it.id == open.id }
        assertEquals("2026-11-29", paid.paidOn)
        val expense = store.data.expenses.first { it.id == paid.expenseId }
        assertEquals(open.amount, expense.amount, 0.0)
        assertEquals(ExpenseSource.bill, expense.source)
        assertEquals("cat-utilities", expense.categoryId)
        assertEquals(open.id, expense.links?.billStatementId)
    }

    @Test fun renewedLogsTheExpenseAndMovesTheDate() {
        val sub = store.data.subscriptions.first { it.id == "sub-1" }
        expenses.renewed(sub)
        assertEquals(Spending.nextRenewal(sub), store.data.subscriptions.first { it.id == "sub-1" }.nextRenewal)
        val logged = store.data.expenses.single { it.links?.subscriptionId == "sub-1" && it.date == "2026-11-29" }
        assertEquals(sub.amount, logged.amount, 0.0)
        assertEquals(ExpenseSource.subscription, logged.source)
    }

    @Test fun doneJobLogsCostAsAnExpenseAndMovesTheNextDate() {
        house.completeJob("job-tank", "2026-11-29", 350.0, "Cleaned", asExpense = true)
        val job = store.data.jobs.first { it.id == "job-tank" }
        assertEquals("2027-05-29", job.nextDue)
        assertEquals(JobStatus.open, job.status)
        val log = store.data.jobLogs.first { it.jobId == "job-tank" && it.date == "2026-11-29" }
        val expense = store.data.expenses.first { it.id == log.expenseId }
        assertEquals("cat-maintenance", expense.categoryId)
        assertEquals("as-tank", expense.links?.assetId)
        assertEquals("job-tank", expense.links?.jobId)
    }

    @Test fun aReportBecomesARepairJobAndTheAssetNeedsRepair() {
        val report = store.data.reports.first { it.id == "rep-2" }
        val jobId = house.convertReport(report)
        assertEquals(ReportStatus.converted, store.data.reports.first { it.id == "rep-2" }.status)
        assertEquals(jobId, store.data.reports.first { it.id == "rep-2" }.jobId)
        assertEquals(AssetStatus.needsRepair, store.data.assets.first { it.id == "as-fridge" }.status)
        // Finishing the repair puts it back to working, and a one-off repair is then done.
        house.completeJob(jobId, "2026-11-29", null, null, asExpense = true)
        assertEquals(AssetStatus.working, store.data.assets.first { it.id == "as-fridge" }.status)
        assertEquals(JobStatus.done, store.data.jobs.first { it.id == jobId }.status)
        assertTrue(store.data.expenses.none { it.links?.jobId == jobId })
    }

    @Test fun aReportKeepsItsPhotoAndId() {
        val photo = StoredFile(path = "hh-1/receipts/user-1/report-rep-x.jpg", mime = "image/jpeg", size = 1234.0)
        house.sendReport("prop-home", "as-heater", "No hot water", null, "Rahim Uddin", "staff-driver", photo, id = "rep-x")
        val saved = store.data.reports.first { it.id == "rep-x" }
        assertEquals(photo, saved.photo)
        assertEquals(ReportStatus.new, saved.status)
    }

    @Test fun goingShoppingAsksForOneStockCheckAndTheCountTicksIt() {
        val who = house.requestStockCheck("prop-home", "Stock check before shopping")
        assertNotNull(who)
        house.requestStockCheck("prop-home", "Stock check before shopping")
        val tasks = store.data.tasks.filter { it.kind == StaffTaskKind.stockCheck && it.dueDate == "2026-11-29" && it.staffId == who?.id }
        assertEquals(1, tasks.size)
        house.finishStockCheck("prop-home", emptyMap(), who?.name.orEmpty(), who?.id, tasks.single().id)
        house.finishStockCheck("prop-home", emptyMap(), who?.name.orEmpty(), who?.id, tasks.single().id)
        assertEquals(1, store.data.taskCompletions.count { it.taskId == tasks.single().id && it.date == "2026-11-29" })
    }

    @Test fun budgetsAreSetAndRemoved() {
        expenses.saveBudgets(mapOf("cat-dining" to 500.0, "cat-groceries" to null))
        assertEquals(500.0, store.data.budgets.first { it.categoryId == "cat-dining" }.monthlyLimit, 0.0)
        assertNull(store.data.budgets.firstOrNull { it.categoryId == "cat-groceries" })
    }
}
