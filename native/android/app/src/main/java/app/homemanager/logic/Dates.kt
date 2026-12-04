package app.homemanager.logic

import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.MonthKey
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Port of src/lib/dates.ts. Dates stay plain strings so data is timezone-free:
 * ISO date 'YYYY-MM-DD', month key 'YYYY-MM'.
 */
object Dates {
    private val ISO_DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val MONTH_KEY = Regex("""^\d{4}-(0[1-9]|1[0-2])$""")

    private fun pad2(n: Int) = n.toString().padStart(2, '0')
    private fun pad4(n: Int) = n.toString().padStart(4, '0')

    fun toIsoDate(d: LocalDate): IsoDate = "${pad4(d.year)}-${pad2(d.monthValue)}-${pad2(d.dayOfMonth)}"

    fun todayIso(today: LocalDate = LocalDate.now()): IsoDate = toIsoDate(today)

    /**
     * Lenient like the web version (`new Date(y, m - 1, d)`): out-of-range days or months roll over,
     * and a missing month or day counts as 1.
     */
    fun parseIsoDate(iso: IsoDate): LocalDate {
        val parts = iso.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: 1970
        val m = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it != 0 } ?: 1
        val d = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it != 0 } ?: 1
        return LocalDate.of(y, 1, 1).plusMonths((m - 1).toLong()).plusDays((d - 1).toLong())
    }

    fun isValidIsoDate(value: String?): Boolean {
        if (value == null || !ISO_DATE.matches(value)) return false
        return toIsoDate(parseIsoDate(value)) == value
    }

    fun isValidMonthKey(value: String?): Boolean = value != null && MONTH_KEY.matches(value)

    fun addDays(iso: IsoDate, days: Int): IsoDate = toIsoDate(parseIsoDate(iso).plusDays(days.toLong()))

    /** Whole days from [from] to [to] (negative if [to] is earlier). */
    fun daysBetween(from: IsoDate, to: IsoDate): Int =
        ChronoUnit.DAYS.between(parseIsoDate(from), parseIsoDate(to)).toInt()

    fun monthKeyOf(iso: IsoDate): MonthKey = iso.take(7)

    fun currentMonthKey(today: LocalDate = LocalDate.now()): MonthKey = monthKeyOf(toIsoDate(today))

    private fun splitMonth(key: MonthKey): Pair<Int, Int> {
        val parts = key.split("-")
        return (parts.getOrNull(0)?.toIntOrNull() ?: 1970) to (parts.getOrNull(1)?.toIntOrNull() ?: 1)
    }

    fun addMonths(key: MonthKey, n: Int): MonthKey {
        val (y, m) = splitMonth(key)
        val total = y * 12 + (m - 1) + n
        return "${pad4(Math.floorDiv(total, 12))}-${pad2(Math.floorMod(total, 12) + 1)}"
    }

    /** Inclusive list of month keys from [from] to [to]. Empty if [from] is after [to]. */
    fun monthRange(from: MonthKey, to: MonthKey): List<MonthKey> {
        val out = ArrayList<MonthKey>()
        var k = from
        while (k <= to) {
            out.add(k)
            k = addMonths(k, 1)
        }
        return out
    }

    fun monthsBetween(from: MonthKey, to: MonthKey): Int {
        val (y1, m1) = splitMonth(from)
        val (y2, m2) = splitMonth(to)
        return (y2 - y1) * 12 + (m2 - m1)
    }

    fun lastDayOfMonth(key: MonthKey): IsoDate {
        val (y, m) = splitMonth(key)
        return toIsoDate(YearMonth.of(y, m).atEndOfMonth())
    }

    fun yearOf(keyOrDate: String): Int = keyOrDate.take(4).toIntOrNull() ?: 0

    data class Service(val years: Int, val months: Int)

    /** Completed years and months between two dates. */
    fun lengthOfService(start: IsoDate, end: IsoDate): Service {
        val a = parseIsoDate(start)
        val b = parseIsoDate(end)
        var months = (b.year - a.year) * 12 + (b.monthValue - a.monthValue)
        if (b.dayOfMonth < a.dayOfMonth) months -= 1
        if (months < 0) months = 0
        return Service(years = months / 12, months = months % 12)
    }
}
