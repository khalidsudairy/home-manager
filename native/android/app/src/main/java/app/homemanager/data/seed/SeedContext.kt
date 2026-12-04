package app.homemanager.data.seed

import app.homemanager.data.model.IsoDate
import app.homemanager.logic.Dates
import java.time.Instant
import java.time.LocalDate

/** Date helpers shared by the seed files (same as the closures at the top of buildSeed in seed.ts). */
internal class SeedContext(now: LocalDate, val instant: Instant) {
    val today: IsoDate = Dates.toIsoDate(now)
    val thisMonth = Dates.currentMonthKey(now)

    fun ago(months: Int, day: Int): IsoDate = "${Dates.addMonths(thisMonth, -months)}-${day.toString().padStart(2, '0')}"

    fun yearsAgo(y: Int, monthsExtra: Int = 0, day: Int = 1): IsoDate = ago(y * 12 + monthsExtra, day)

    fun clampToday(d: IsoDate): IsoDate = if (d > today) today else d

    fun days(n: Int): IsoDate = Dates.addDays(today, n)
}
