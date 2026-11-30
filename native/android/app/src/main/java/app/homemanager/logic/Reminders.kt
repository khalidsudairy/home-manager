package app.homemanager.logic

import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.store.AppData
import java.time.Duration
import java.time.LocalDateTime

/**
 * Which reminders the 9:00 phone notification carries today. The schedule is the owner's decision in
 * docs/FEATURES.md › "Reminders and notifications" (the same on iPhone and Android), for Admins only:
 *
 * - iqama 60, 30 and 7 days before expiry; contract end 60, 30 and 7; passport 90, 60 and 30;
 * - car papers (istimara, insurance, Fahas) and oil change 30 and 7 days before, and on the day;
 * - warranty end 30 and 7 days before;
 * - maintenance due 14 days before, and on the day; bills due 7 days before, and on the day;
 *   subscription renewals 3 days before, and on the day;
 * - unpaid salary on the 25th of the month, then on the 1st of the next month;
 * - anything overdue: once a week at 9:00 until it is handled, on the same weekday as the missed
 *   date, starting 7 days after it. An unpaid salary counts from the 1st of the next month, so
 *   October's is reminded weekly from 8 November. An ended warranty gets no weekly reminder (there
 *   is nothing to do). Same days as native/ios ReminderPlanner.
 *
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

    /** Days before the date (0 is the day itself), per FEATURES.md. */
    object Offsets {
        val IQAMA = setOf(60, 30, 7)
        val CONTRACT = setOf(60, 30, 7)
        val PASSPORT = setOf(90, 60, 30)
        val CAR_PAPERS_AND_OIL = setOf(30, 7, 0)
        val WARRANTY = setOf(30, 7)
        val MAINTENANCE = setOf(14, 0)
        val BILL = setOf(7, 0)
        val SUBSCRIPTION = setOf(3, 0)
    }

    /** Local time of day the notification is posted. */
    const val HOUR = 9

    /** Milliseconds from [now] to the next 9:00 (today if it is still before 9:00). */
    fun delayToNextRun(now: LocalDateTime): Long {
        var next = now.toLocalDate().atTime(HOUR, 0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }

    /** On one of its days before the date, or overdue by a whole number of weeks (7, 14, … days late). */
    fun isReminderDay(days: Int, offsets: Set<Int>, repeatOverdue: Boolean = true): Boolean =
        days in offsets || (repeatOverdue && days < 0 && (-days) % 7 == 0)

    /** Everything to remind an Admin of on [today]. Staff logins get no phone reminders. */
    fun due(data: AppData, today: IsoDate): List<Reminder> {
        val out = ArrayList<Reminder>()
        for (s in data.staff.filter { it.status == StaffStatus.active }) {
            s.iqama?.let { p ->
                val d = Dates.daysBetween(today, p.expiry)
                if (isReminderDay(d, Offsets.IQAMA)) out.add(Reminder("iqama-${s.id}-${p.expiry}", Kind.iqama, s.name, p.expiry, d))
            }
            s.passport?.let { p ->
                val d = Dates.daysBetween(today, p.expiry)
                if (isReminderDay(d, Offsets.PASSPORT)) out.add(Reminder("passport-${s.id}-${p.expiry}", Kind.passport, s.name, p.expiry, d))
            }
            Payroll.contractEnd(s)?.let { end ->
                val d = Dates.daysBetween(today, end)
                if (isReminderDay(d, Offsets.CONTRACT)) out.add(Reminder("contract-${s.id}-$end", Kind.contract, s.name, end, d))
            }
        }
        // Unpaid salary for month M: on M-25, on the 1st of the next month, then weekly from 7 days
        // after that 1st (October's: 25 Oct, 1 Nov, then 8, 15, 22 Nov …), one line per person.
        for (s in data.staff.filter { it.status == StaffStatus.active }) {
            for (m in Payroll.employedMonths(s, today)) {
                if (Payroll.paymentFor(data.payments, s.id, m) != null) continue
                val missed = "${Dates.addMonths(m, 1)}-01"
                val late = Dates.daysBetween(missed, today)
                if (today == "$m-${Payroll.SALARY_ALERT_DAY}" || late == 0 || (late > 0 && late % 7 == 0)) {
                    out.add(Reminder("salary-${s.id}-$m-$today", Kind.salary, s.name, "$m-01", -late))
                }
            }
        }
        for (b in data.bills) {
            for (st in Spending.unpaidStatements(data.billStatements.filter { it.billId == b.id })) {
                val d = Dates.daysBetween(today, st.dueDate)
                if (isReminderDay(d, Offsets.BILL)) out.add(Reminder("bill-${st.id}", Kind.bill, b.name, st.dueDate, d))
            }
        }
        for (sub in data.subscriptions.filter { it.active }) {
            val d = Dates.daysBetween(today, sub.nextRenewal)
            if (isReminderDay(d, Offsets.SUBSCRIPTION)) out.add(Reminder("sub-${sub.id}-${sub.nextRenewal}", Kind.subscription, sub.name, sub.nextRenewal, d))
        }
        for (j in data.jobs.filter { it.status != JobStatus.done }) {
            val due = j.nextDue ?: continue
            val d = Dates.daysBetween(today, due)
            if (isReminderDay(d, Offsets.MAINTENANCE)) out.add(Reminder("job-${j.id}-$due", Kind.maintenance, j.title, due, d))
        }
        for (a in data.assets.filter { it.status != AssetStatus.wishlist && it.status != AssetStatus.sold && it.status != AssetStatus.disposed }) {
            for (ad in AssetMath.assetDates(a, today)) {
                val warranty = ad.kind == AssetDateKind.warranty
                val offsets = if (warranty) Offsets.WARRANTY else Offsets.CAR_PAPERS_AND_OIL
                if (isReminderDay(ad.days, offsets, repeatOverdue = !warranty)) {
                    out.add(Reminder("asset-${a.id}-${ad.kind}-${ad.date}", Kind.assetDate, a.name, ad.date, ad.days, ad.kind))
                }
            }
        }
        return out.sortedBy { it.days }
    }
}
