package app.homemanager.logic

import app.homemanager.data.model.Clearance
import app.homemanager.data.model.ClearanceLine
import app.homemanager.data.model.ClearanceLineKind
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.Leave
import app.homemanager.data.model.LeaveType
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StaffTaskRepeat
import app.homemanager.data.model.TaskCompletion
import kotlin.math.max

/** Port of src/lib/staffExtras.ts: leave, the staff calendar, daily tasks and the clearance letter. */
object StaffExtras {
    /** Days in a leave, both ends included. */
    fun leaveDays(start: IsoDate, end: IsoDate): Int = max(Dates.daysBetween(start, end) + 1, 0)

    fun leaveDays(l: Leave): Int = leaveDays(l.start, l.end)

    /** Days of each leave type taken within a calendar year (leaves crossing the year are split). */
    fun daysTakenInYear(leaves: List<Leave>, staffId: String, year: Int): Map<LeaveType, Int> {
        val out = LeaveType.entries.associateWith { 0 }.toMutableMap()
        val yStart = "$year-01-01"
        val yEnd = "$year-12-31"
        for (l in leaves) {
            if (l.staffId != staffId) continue
            val s = if (l.start > yStart) l.start else yStart
            val e = if (l.end < yEnd) l.end else yEnd
            if (s <= e) out[l.type] = (out[l.type] ?: 0) + leaveDays(s, e)
        }
        return out
    }

    fun overlaps(aStart: IsoDate, aEnd: IsoDate, bStart: IsoDate, bEnd: IsoDate): Boolean = aStart <= bEnd && bStart <= aEnd

    data class Overlap(val a: Leave, val b: Leave, val start: IsoDate, val end: IsoDate)

    /** Pairs of leaves by different people that share at least one day, upcoming or current only. */
    fun leaveOverlaps(leaves: List<Leave>, today: IsoDate): List<Overlap> {
        val live = leaves.filter { it.end >= today }.sortedBy { it.start }
        val out = ArrayList<Overlap>()
        for (i in live.indices) {
            for (j in i + 1 until live.size) {
                val a = live[i]
                val b = live[j]
                if (a.staffId != b.staffId && overlaps(a.start, a.end, b.start, b.end)) {
                    out.add(Overlap(a, b, if (a.start > b.start) a.start else b.start, if (a.end < b.end) a.end else b.end))
                }
            }
        }
        return out
    }

    fun onLeave(leaves: List<Leave>, staffId: String, date: IsoDate): Leave? =
        leaves.firstOrNull { it.staffId == staffId && it.start <= date && date <= it.end }

    /** 0 = Sunday … 6 = Saturday, like JavaScript `getDay()`. */
    fun weekday(date: IsoDate): Int = Dates.parseIsoDate(date).dayOfWeek.value % 7

    /** Tasks a staff member should do on a date. */
    fun tasksForDay(tasks: List<StaffTask>, date: IsoDate, staffId: String? = null): List<StaffTask> {
        val day = weekday(date)
        return tasks.filter { t ->
            if (!t.active || (staffId != null && t.staffId != staffId)) return@filter false
            when (t.repeat) {
                StaffTaskRepeat.daily -> true
                StaffTaskRepeat.weekly -> day in t.weekdays.orEmpty()
                StaffTaskRepeat.once -> t.dueDate == date
            }
        }
    }

    fun isDone(completions: List<TaskCompletion>, taskId: String, date: IsoDate): TaskCompletion? =
        completions.firstOrNull { it.taskId == taskId && it.date == date }

    /**
     * Starting lines for a clearance letter, from the records. Amounts the law decides (end-of-service
     * award, leave pay) are left for the Admin to fill in, because the rules must be checked, not guessed.
     */
    fun defaultClearanceLines(staff: Staff, data: StaffData, lastDay: IsoDate, newId: () -> String): List<ClearanceLine> {
        val lines = ArrayList<ClearanceLine>()
        val months = Payroll.employedMonths(staff.copy(status = StaffStatus.left, endDate = lastDay), lastDay)
        val unpaid = months.filter { Payroll.paymentFor(data.payments, staff.id, it) == null }
        for (m in unpaid) {
            val b = Payroll.monthBreakdown(staff, m, data)
            lines.add(ClearanceLine(newId(), "Salary for $m", "راتب $m", b.gross, ClearanceLineKind.owed))
        }
        lines.add(ClearanceLine(newId(), "End-of-service award", "مكافأة نهاية الخدمة", 0.0, ClearanceLineKind.owed))
        lines.add(ClearanceLine(newId(), "Unused annual leave", "رصيد الإجازة السنوية", 0.0, ClearanceLineKind.owed))
        lines.add(ClearanceLine(newId(), "Return ticket", "تذكرة العودة", 0.0, ClearanceLineKind.owed))
        val loansLeft = data.loans.filter { it.staffId == staff.id }.fold(0.0) { s, l -> s + Payroll.loanBalance(l, data.payments) }
        // Installments for the unpaid months are part of those months' gross; deduct what is left on loans.
        if (loansLeft > 0) lines.add(ClearanceLine(newId(), "Outstanding loan balance", "المتبقي من السلف", loansLeft, ClearanceLineKind.deducted))
        return lines
    }

    fun clearanceTotal(lines: List<ClearanceLine>): Double =
        lines.fold(0.0) { s, l -> s + if (l.kind == ClearanceLineKind.owed) l.amount else -l.amount }

    fun clearanceTotal(c: Clearance): Double = clearanceTotal(c.lines)

    /** Day rate used to suggest leave pay (monthly ÷ 30). */
    fun dailyRate(staff: Staff, date: IsoDate): Double = Math.round(Payroll.salaryForMonth(staff, date.take(7)) / 30 * 100) / 100.0
}
