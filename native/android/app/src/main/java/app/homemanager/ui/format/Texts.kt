package app.homemanager.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.data.model.IsoDate
import app.homemanager.logic.Dates
import app.homemanager.logic.ExpiryLevel
import app.homemanager.logic.Payroll
import app.homemanager.ui.components.Tone
import java.time.Duration
import java.time.Instant

// Composable text helpers. Numbers go into strings already formatted (Latin digits).

@Composable
fun plural(id: Int, n: Int): String = pluralStringResource(id, n, LocalFmt.current.number(n))

fun toneForDays(days: Int): Tone = when (Payroll.expiryLevel(days)) {
    ExpiryLevel.expired, ExpiryLevel.soon -> Tone.danger
    ExpiryLevel.upcoming -> Tone.warning
    ExpiryLevel.ok -> Tone.success
}

/** "Expires in 21 days", "Expired 3 days ago", or "Valid until 12 Mar 2027" when far away (port of status.ts). */
@Composable
fun expiryText(days: Int, date: IsoDate, contract: Boolean = false): String = when {
    days == 0 -> stringResource(R.string.expiresToday)
    days < 0 -> plural(if (contract) R.plurals.endedDaysAgo else R.plurals.expiredDaysAgo, -days)
    days > 90 -> stringResource(R.string.validUntil, LocalFmt.current.date(date))
    else -> plural(if (contract) R.plurals.endsInDays else R.plurals.expiresInDays, days)
}

/** "Due in 3 days", "Overdue by 2 days", "Due today". */
@Composable
fun dueText(days: Int): String = when {
    days == 0 -> stringResource(R.string.dueToday)
    days < 0 -> plural(R.plurals.overdueDays, -days)
    else -> plural(R.plurals.dueInDays, days)
}

@Composable
fun durationText(service: Dates.Service): String {
    if (service.years == 0 && service.months == 0) return stringResource(R.string.lessThanAMonth)
    val y = if (service.years > 0) plural(R.plurals.years, service.years) else ""
    val m = if (service.months > 0) plural(R.plurals.months, service.months) else ""
    return if (y.isNotEmpty() && m.isNotEmpty()) stringResource(R.string.durationJoin, y, m) else y.ifEmpty { m }
}

/** "2 hours", "3 days" for "Stock checked {ago} ago by {name}". Null means "just now". */
@Composable
fun agoText(at: String, now: Instant = Instant.now()): String? {
    val then = try {
        Instant.parse(at)
    } catch (_: Exception) {
        return null
    }
    val minutes = Duration.between(then, now).toMinutes()
    return when {
        minutes < 1 -> null
        minutes < 60 -> plural(R.plurals.minutes, minutes.toInt())
        minutes < 48 * 60 -> plural(R.plurals.hours, (minutes / 60).toInt())
        else -> plural(R.plurals.days, (minutes / (60 * 24)).toInt())
    }
}
