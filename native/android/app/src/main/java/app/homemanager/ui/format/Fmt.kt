package app.homemanager.ui.format

import androidx.compose.runtime.staticCompositionLocalOf
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.MonthKey
import app.homemanager.data.settings.Lang
import app.homemanager.logic.Dates
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Numbers, money and dates as the web app shows them: Gregorian calendar and Latin digits in both
 * languages (Arabic month names in Arabic). Plain Kotlin, so it is cheap to create.
 */
class Fmt(val lang: Lang, private val sar: String) {
    private val locale: Locale = if (lang == Lang.ar) Locale.forLanguageTag("ar") else Locale.UK
    private val numbers = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
    private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    private val dayMonthFmt = DateTimeFormatter.ofPattern("d MMM", locale)
    private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM", locale)
    private val monthShortFmt = DateTimeFormatter.ofPattern("MMM", locale)

    val isRtl: Boolean get() = lang == Lang.ar

    fun number(n: Double): String = numbers.format(n)

    fun number(n: Int): String = numbers.format(n.toLong())

    fun money(n: Double): String = "${number(n)} $sar"

    /** "−160 SAR" with a real minus sign. */
    fun minusMoney(n: Double): String = "−${money(n)}"

    fun date(iso: IsoDate): String = safe(iso) { Dates.parseIsoDate(iso).format(dateFmt) }

    fun dayMonth(iso: IsoDate): String = safe(iso) { Dates.parseIsoDate(iso).format(dayMonthFmt) }

    fun month(key: MonthKey, withYear: Boolean = true, short: Boolean = false): String = safe(key) {
        val d = Dates.parseIsoDate("$key-01")
        d.format(if (short) monthShortFmt else if (withYear) monthYearFmt else monthFmt)
    }

    /** "+12%" / "−5%" like the web `percent`. */
    fun percent(fraction: Double): String = "${if (fraction >= 0) "+" else "−"}${(abs(fraction) * 100).roundToInt()}%"

    fun listJoin(items: List<String>): String = items.joinToString(if (lang == Lang.ar) "، " else ", ")

    private inline fun safe(fallback: String, block: () -> String): String = try {
        block()
    } catch (_: Exception) {
        fallback
    }
}

val LocalFmt = staticCompositionLocalOf { Fmt(Lang.en, "SAR") }
