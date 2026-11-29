package app.homemanager.logic

import app.homemanager.data.model.Asset
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.Id
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MonthKey
import app.homemanager.data.model.Project
import app.homemanager.data.model.Quote
import app.homemanager.data.model.ShoppingItem

/** One month of expenses with totals per category. */
data class ExpenseMonth(
    val month: MonthKey,
    val total: Double,
    val byCategory: List<Pair<Id, Double>>,
    val items: List<Expense>,
)

object ExpenseLogic {
    /** Only approved expenses count in totals (staff-added ones wait for approval). */
    fun counts(e: Expense): Boolean = e.status == ExpenseStatus.approved

    /** Newest month first; categories by total, largest first; items newest first. */
    fun groupByMonth(expenses: List<Expense>): List<ExpenseMonth> =
        expenses.groupBy { Dates.monthKeyOf(it.date) }
            .toSortedMap(compareByDescending { it })
            .map { (month, items) ->
                val counted = items.filter(::counts)
                ExpenseMonth(
                    month = month,
                    total = counted.sumOf { it.amount },
                    byCategory = counted.groupBy { it.categoryId }
                        .map { (cat, list) -> cat to list.sumOf { it.amount } }
                        .sortedByDescending { it.second },
                    items = items.sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id }),
                )
            }

    fun totalForMonth(expenses: List<Expense>, month: MonthKey): Double =
        expenses.filter { counts(it) && Dates.monthKeyOf(it.date) == month }.sumOf { it.amount }
}

/** A dated item on an asset (warranty, istimara, insurance, Fahas). */
data class AssetDate(val kind: AssetDateKind, val date: IsoDate, val days: Int)

enum class AssetDateKind { warranty, istimara, insurance, fahas }

object AssetLogic {
    fun dates(asset: Asset, today: IsoDate): List<AssetDate> {
        val list = buildList {
            asset.warrantyEnd?.let { add(AssetDateKind.warranty to it) }
            asset.vehicle?.istimaraExpiry?.let { add(AssetDateKind.istimara to it) }
            asset.vehicle?.insuranceExpiry?.let { add(AssetDateKind.insurance to it) }
            asset.vehicle?.fahasExpiry?.let { add(AssetDateKind.fahas to it) }
        }
        return list.map { (kind, date) -> AssetDate(kind, date, Dates.daysBetween(today, date)) }.sortedBy { it.days }
    }

    /** The soonest date that is past or within 90 days, if any. */
    fun nextAttention(asset: Asset, today: IsoDate): AssetDate? = dates(asset, today).firstOrNull { it.days <= 90 }

    /** Latest odometer reading. */
    fun latestKm(asset: Asset): Double? = asset.vehicle?.mileage?.maxByOrNull { it.date }?.km
}

object MaintenanceLogic {
    /** Open/scheduled jobs, those with the nearest due date first, undated last. */
    fun upcoming(jobs: List<MaintenanceJob>): List<MaintenanceJob> =
        jobs.filter { it.status != JobStatus.done }
            .sortedWith(compareBy<MaintenanceJob> { it.nextDue == null }.thenBy { it.nextDue ?: "" })

    /** Next due date after completing a recurring job on [doneOn]. */
    fun nextDueAfter(job: MaintenanceJob, doneOn: IsoDate): IsoDate? {
        val every = job.everyMonths ?: return null
        if (every <= 0) return null
        val month = Dates.addMonths(Dates.monthKeyOf(doneOn), every)
        val day = doneOn.takeLast(2).toIntOrNull() ?: 1
        val last = Dates.lastDayOfMonth(month)
        val lastDay = last.takeLast(2).toIntOrNull() ?: 28
        return "$month-${minOf(day, lastDay).toString().padStart(2, '0')}"
    }
}

object InventoryLogic {
    fun isLow(item: InventoryItem): Boolean = item.quantity <= item.lowAt

    /** True when an open (not ticked) shopping item already covers this item at the property. */
    fun isOnList(shopping: List<ShoppingItem>, propertyId: Id, name: String, inventoryItemId: Id?): Boolean =
        shopping.any { s ->
            !s.done && s.propertyId == propertyId &&
                ((inventoryItemId != null && s.inventoryItemId == inventoryItemId) || s.name.trim().equals(name.trim(), ignoreCase = true))
        }
}

object ProjectLogic {
    fun acceptedQuote(project: Project): Quote? = project.quotes.firstOrNull { it.accepted == true }

    /** Spent so far: approved expenses linked to the project. */
    fun spent(project: Project, expenses: List<Expense>): Double =
        expenses.filter { ExpenseLogic.counts(it) && it.links?.projectId == project.id }.sumOf { it.amount }
}
