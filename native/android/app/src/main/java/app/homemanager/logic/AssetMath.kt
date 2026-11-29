package app.homemanager.logic

import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetCost
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.MaintenanceLog
import kotlin.math.max

enum class AssetDateKind { warranty, istimara, insurance, fahas, oil }

data class AssetDate(val kind: AssetDateKind, val date: IsoDate, val days: Int)

enum class JobLevel { overdue, soon, later, none }

/** Port of src/lib/assets.ts: estimated value, total cost of ownership, and dates that need attention. */
object AssetMath {
    /** Straight-line value: purchase price falling to zero over `lifeYears` (default 10). */
    fun estimatedValue(asset: Asset, cost: AssetCost?, today: IsoDate): Double? {
        if (cost == null) return null
        cost.valueOverride?.let { return it }
        val price = cost.purchasePrice
        val purchased = asset.purchaseDate
        if (price == null || price == 0.0 || purchased == null) return price
        val life = max(asset.lifeYears ?: 10.0, 1.0)
        val months = max(Dates.monthsBetween(Dates.monthKeyOf(purchased), Dates.monthKeyOf(today)), 0)
        val left = max(1 - months / (life * 12), 0.0)
        return Math.round(price * left).toDouble()
    }

    /** Price plus every linked approved expense and maintenance cost. */
    fun totalCostOfOwnership(asset: Asset, cost: AssetCost?, expenses: List<Expense>, jobs: List<MaintenanceJob>, logs: List<MaintenanceLog>): Double {
        val linked = expenses.filter { it.links?.assetId == asset.id && it.status == ExpenseStatus.approved }.fold(0.0) { s, e -> s + e.amount }
        val jobIds = jobs.filter { it.assetId == asset.id }.map { it.id }.toSet()
        // Logs that already created a linked expense are counted once, through the expense.
        val logCosts = logs.filter { it.jobId in jobIds && it.expenseId == null }.fold(0.0) { s, l -> s + (l.cost ?: 0.0) }
        return Math.round((cost?.purchasePrice ?: 0.0) + linked + logCosts).toDouble()
    }

    /** Oil change due by time, or earlier by distance (from the average km per day). */
    fun oilChangeDue(asset: Asset): IsoDate? {
        val v = asset.vehicle ?: return null
        val lastOil = v.lastOil ?: return null
        val everyMonths = v.oilEveryMonths ?: return null
        if (everyMonths == 0) return null
        val byTime = "${Dates.addMonths(Dates.monthKeyOf(lastOil.date), everyMonths)}-${lastOil.date.substring(8, 10)}"
        val everyKm = v.oilEveryKm
        if (everyKm != null && everyKm != 0.0 && v.mileage.size >= 2) {
            val sorted = v.mileage.sortedBy { it.date }
            val first = sorted.first()
            val last = sorted.last()
            val days = max(Dates.daysBetween(first.date, last.date), 1)
            val perDay = (last.km - first.km) / days
            if (perDay > 0) {
                val kmLeft = lastOil.km + everyKm - last.km
                val byKm = Dates.addDays(last.date, Math.round(kmLeft / perDay).toInt())
                return if (byKm < byTime) byKm else byTime
            }
        }
        return byTime
    }

    fun latestKm(asset: Asset): Double? = asset.vehicle?.mileage?.takeIf { it.isNotEmpty() }?.sortedBy { it.date }?.last()?.km

    /** Dates for one asset, soonest first. Wishlist, sold and disposed items have none. */
    fun assetDates(asset: Asset, today: IsoDate): List<AssetDate> {
        val out = ArrayList<AssetDate>()
        fun push(kind: AssetDateKind, date: IsoDate?) {
            if (!date.isNullOrEmpty()) out.add(AssetDate(kind, date, Dates.daysBetween(today, date)))
        }
        if (asset.status != AssetStatus.wishlist && asset.status != AssetStatus.sold && asset.status != AssetStatus.disposed) {
            push(AssetDateKind.warranty, asset.warrantyEnd)
            push(AssetDateKind.istimara, asset.vehicle?.istimaraExpiry)
            push(AssetDateKind.insurance, asset.vehicle?.insuranceExpiry)
            push(AssetDateKind.fahas, asset.vehicle?.fahasExpiry)
            push(AssetDateKind.oil, oilChangeDue(asset))
        }
        return out.sortedBy { it.days }
    }

    /** Recurring job: the next due date after it is done on [doneOn]. Same day of the month, or the last day when that month is shorter (as on the web). */
    fun nextDueAfter(job: MaintenanceJob, doneOn: IsoDate): IsoDate? {
        val every = job.everyMonths
        if (job.kind != JobKind.recurring || every == null || every == 0) return null
        val key = Dates.addMonths(Dates.monthKeyOf(doneOn), every)
        val day = minOf(doneOn.substring(8, 10).toInt(), java.time.YearMonth.parse(key).lengthOfMonth())
        return "$key-${day.toString().padStart(2, '0')}"
    }

    fun jobLevel(job: MaintenanceJob, today: IsoDate): JobLevel {
        val due = job.nextDue
        if (job.status == JobStatus.done || due == null) return JobLevel.none
        val d = Dates.daysBetween(today, due)
        return when {
            d < 0 -> JobLevel.overdue
            d <= 14 -> JobLevel.soon
            else -> JobLevel.later
        }
    }
}
