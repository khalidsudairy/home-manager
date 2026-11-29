package app.homemanager.logic

import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.store.AppData

/**
 * Which reminders a phone notification should carry today. Reminder days follow docs/FEATURES.md:
 * iqama 60, 30 and 7 days before; passport 90, 60 and 30; contracts 60, 30 and 7; car papers,
 * warranties and maintenance 30, 7 and 1; bills 3 and 1 days before the due date; subscriptions
 * 3 and 1. Everything also reminds on the day itself and, for past dates, once a week.
 * Pure so it can be tested; app.homemanager.platform.ReminderWorker posts them.
 */
object Reminders {
    enum class Kind { iqama, passport, contract, salary, assetDate, maintenance, bill, subscription }

    data class Reminder(
        val key: String,
        val kind: Kind,
        /** Who or what it is about (a person, a car, a bill). */
        val subject: String,
        val date: IsoDate,
        val days: Int,
        /** For asset dates: which one (warranty, istimara, insurance, Fahas, oil). */
        val assetDateKind: AssetDateKind? = null,
    )

    private val IQAMA = setOf(60, 30, 7, 0)
    private val PASSPORT = setOf(90, 60, 30, 0)
    private val CONTRACT = setOf(60, 30, 7, 0)
    private val THINGS = setOf(30, 7, 1, 0)
    private val BILLS = setOf(3, 1, 0)

    /** On a reminder day, or overdue (a weekly nudge from the day after). */
    fun isReminderDay(days: Int, offsets: Set<Int>): Boolean = days in offsets || (days < 0 && (-days) % 7 == 0)

    fun due(data: AppData, today: IsoDate, includeAdminOnly: Boolean = true): List<Reminder> {
        val out = ArrayList<Reminder>()
        if (includeAdminOnly) {
            for (s in data.staff.filter { it.status == StaffStatus.active }) {
                s.iqama?.let { p ->
                    val d = Dates.daysBetween(today, p.expiry)
                    if (isReminderDay(d, IQAMA)) out.add(Reminder("iqama-${s.id}-${p.expiry}", Kind.iqama, s.name, p.expiry, d))
                }
                s.passport?.let { p ->
                    val d = Dates.daysBetween(today, p.expiry)
                    if (isReminderDay(d, PASSPORT)) out.add(Reminder("passport-${s.id}-${p.expiry}", Kind.passport, s.name, p.expiry, d))
                }
                Payroll.contractEnd(s)?.let { end ->
                    val d = Dates.daysBetween(today, end)
                    if (isReminderDay(d, CONTRACT)) out.add(Reminder("contract-${s.id}-$end", Kind.contract, s.name, end, d))
                }
            }
            // This month's salaries from the 25th (once, on the 25th) and the 1st for last month's still unpaid.
            val day = today.substring(8, 10).toIntOrNull() ?: 1
            if (day == Payroll.SALARY_ALERT_DAY || day == 1) {
                for (a in Payroll.buildAlerts(data.staffData, today).filterIsInstance<Alert.Salary>()) {
                    val name = data.staff.firstOrNull { it.id == a.staffId }?.name.orEmpty()
                    out.add(Reminder("salary-${a.staffId}-${a.month}-$today", Kind.salary, name, "${a.month}-01", 0))
                }
            }
            for (b in data.bills) {
                for (st in Spending.unpaidStatements(data.billStatements.filter { it.billId == b.id })) {
                    val d = Dates.daysBetween(today, st.dueDate)
                    if (isReminderDay(d, BILLS)) out.add(Reminder("bill-${st.id}", Kind.bill, b.name, st.dueDate, d))
                }
            }
            for (sub in data.subscriptions.filter { it.active }) {
                val d = Dates.daysBetween(today, sub.nextRenewal)
                if (d in BILLS) out.add(Reminder("sub-${sub.id}-${sub.nextRenewal}", Kind.subscription, sub.name, sub.nextRenewal, d))
            }
            for (j in data.jobs) {
                val due = j.nextDue ?: continue
                if (AssetMath.jobLevel(j, today) == JobLevel.none) continue
                val d = Dates.daysBetween(today, due)
                if (isReminderDay(d, THINGS)) out.add(Reminder("job-${j.id}-$due", Kind.maintenance, j.title, due, d))
            }
        }
        for (a in data.assets) {
            for (ad in AssetMath.assetDates(a, today)) {
                if (ad.kind == AssetDateKind.warranty && ad.days < 0) continue
                if (isReminderDay(ad.days, THINGS)) {
                    out.add(Reminder("asset-${a.id}-${ad.kind}-${ad.date}", Kind.assetDate, a.name, ad.date, ad.days, ad.kind))
                }
            }
        }
        return out.sortedBy { it.days }
    }
}
