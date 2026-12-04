package app.homemanager.logic

import app.homemanager.data.model.Bill
import app.homemanager.data.model.BillStatement
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.ProblemReport
import app.homemanager.data.model.ReportStatus
import app.homemanager.data.model.Subscription
import app.homemanager.data.store.AppData

/** One "Needs attention" card on Home. The screen turns each into words and a destination. */
sealed interface AttentionItem {
    val key: String
    val sort: Int

    /** One card per person, however many months are unpaid. */
    data class Salary(val group: Payroll.SalaryGroup, override val key: String, override val sort: Int) : AttentionItem
    data class StaffDate(val alert: Alert.Dated, override val key: String, override val sort: Int) : AttentionItem
    data class Job(val job: MaintenanceJob, val days: Int, val overdue: Boolean, override val key: String, override val sort: Int) : AttentionItem
    data class BillDue(val statement: BillStatement, val bill: Bill?, val days: Int, override val key: String, override val sort: Int) : AttentionItem
    data class SubscriptionRenews(val subscription: Subscription, override val key: String, override val sort: Int) : AttentionItem
    data class AssetDue(val assetId: String, val assetName: String, val date: AssetDate, override val key: String, override val sort: Int) : AttentionItem
    data class PendingExpenses(val items: List<Expense>, override val key: String, override val sort: Int) : AttentionItem
    data class Reports(val items: List<ProblemReport>, override val key: String, override val sort: Int) : AttentionItem
    data class LowStock(val items: List<InventoryItem>, override val key: String, override val sort: Int) : AttentionItem
    data class LeaveOverlap(val overlap: StaffExtras.Overlap, override val key: String, override val sort: Int) : AttentionItem
}

/** Port of the card rules in src/app/(tabs)/index.tsx (AdminHome). */
object Attention {
    /** Tier 0 (people and pay) before tier 1 (cars, bills, maintenance) before tier 2; soonest first within a tier. */
    fun tier(level: Int, days: Int): Int = level * 2000 + days.coerceIn(-999, 999)

    /** [active] is a property id or "all". */
    fun build(data: AppData, today: IsoDate, active: String): List<AttentionItem> {
        val all = active == "all"
        fun at(propertyId: String) = all || propertyId == active
        val thisMonth = Dates.monthKeyOf(today)
        val cards = ArrayList<AttentionItem>()

        val staffAlerts = Payroll.buildAlerts(data.staffData, today) { all || active in it.propertyIds }
        for (g in Payroll.groupSalaryAlerts(staffAlerts)) {
            cards.add(AttentionItem.Salary(g, "sal-${g.staffId}", if (g.months.first() < thisMonth) -999 else -500))
        }
        for (a in staffAlerts.filterIsInstance<Alert.Dated>()) cards.add(AttentionItem.StaffDate(a, "${a.kind}-${a.staffId}", tier(0, a.days)))
        for (j in data.jobs.filter { at(it.propertyId) }) {
            val level = AssetMath.jobLevel(j, today)
            val due = j.nextDue
            if ((level == JobLevel.overdue || level == JobLevel.soon) && due != null) {
                val days = Dates.daysBetween(today, due)
                cards.add(AttentionItem.Job(j, days, level == JobLevel.overdue, "job-${j.id}", tier(1, days)))
            }
        }
        val bills = data.bills.filter { at(it.propertyId) }
        val billIds = bills.map { it.id }.toSet()
        for (s in Spending.unpaidStatements(data.billStatements.filter { it.billId in billIds })) {
            val days = Dates.daysBetween(today, s.dueDate)
            if (days > 7) continue
            cards.add(AttentionItem.BillDue(s, bills.firstOrNull { it.id == s.billId }, days, "bill-${s.id}", tier(1, days)))
        }
        for (sub in data.subscriptions.filter { it.active }) {
            val days = Dates.daysBetween(today, sub.nextRenewal)
            if (days <= 3) cards.add(AttentionItem.SubscriptionRenews(sub, "sub-${sub.id}", tier(2, days)))
        }
        for (a in data.assets.filter { at(it.propertyId) }) {
            for (d in AssetMath.assetDates(a, today)) {
                // An expired warranty is information, not a task.
                if (d.days > 30 || (d.kind == AssetDateKind.warranty && d.days < 0)) continue
                cards.add(AttentionItem.AssetDue(a.id, a.name, d, "as-${a.id}-${d.kind}", tier(if (d.kind == AssetDateKind.warranty) 2 else 1, d.days)))
            }
        }
        val pending = data.expenses.filter { it.status == ExpenseStatus.pending && at(it.propertyId) }
        if (pending.isNotEmpty()) cards.add(AttentionItem.PendingExpenses(pending, "pending", tier(1, 0)))
        val reports = data.reports.filter { it.status == ReportStatus.new && at(it.propertyId) }
        if (reports.isNotEmpty()) cards.add(AttentionItem.Reports(reports, "reports", tier(0, 0)))
        val low = data.inventory.filter { at(it.propertyId) && it.quantity <= it.lowAt }
        if (low.isNotEmpty()) cards.add(AttentionItem.LowStock(low, "low", tier(2, 0)))
        for (o in StaffExtras.leaveOverlaps(data.leaves, today).take(2)) {
            cards.add(AttentionItem.LeaveOverlap(o, "ov-${o.a.id}-${o.b.id}", tier(1, Dates.daysBetween(today, o.start))))
        }
        return cards.sortedBy { it.sort }
    }
}
