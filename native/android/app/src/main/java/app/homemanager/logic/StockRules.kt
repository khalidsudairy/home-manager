package app.homemanager.logic

import app.homemanager.data.model.StaffRole
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffStatus
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StaffTaskKind
import app.homemanager.data.model.StockCheck
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Timestamps written like JavaScript `toISOString()` ("2026-11-28T10:00:00.000Z"), so all apps match. */
object Iso {
    private val FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

    fun instant(i: Instant = Instant.now()): String = FORMAT.format(i)

    fun parse(text: String): Instant? = try {
        Instant.parse(text)
    } catch (_: Exception) {
        null
    }
}

/** Pure parts of src/data/inventory.ts. */
object StockRules {
    /** Latest stock check at a property (any property when [propertyId] is null). */
    fun lastCheck(checks: List<StockCheck>, propertyId: String?): StockCheck? =
        checks.filter { propertyId == null || it.propertyId == propertyId }.maxByOrNull { it.at }

    /** Whole hours since a timestamp, never negative. */
    fun hoursSince(iso: String, now: Instant = Instant.now()): Long {
        val then = Iso.parse(iso) ?: return 0
        return maxOf(0, Duration.between(then, now).toMillis() / 3_600_000)
    }

    /** What the "stock checked …" line says (same thresholds as the web Shopping screen). */
    sealed interface Age {
        data object Never : Age
        data object JustNow : Age
        data class Hours(val hours: Int) : Age
        data class Days(val days: Int, val stale: Boolean) : Age
    }

    fun age(check: StockCheck?, now: Instant = Instant.now()): Age {
        if (check == null) return Age.Never
        val h = hoursSince(check.at, now)
        if (h < 1) return Age.JustNow
        if (h < 48) return Age.Hours(h.toInt())
        val d = (h / 24).toInt()
        return Age.Days(d, stale = d >= 3)
    }

    /**
     * "I'm going shopping": who should do a stock check now at a property. The person with a
     * stock-check task there, else the cook, else anyone working there.
     */
    fun pickChecker(staff: List<Staff>, tasks: List<StaffTask>, propertyId: String): Staff? {
        val here = staff.filter { it.status == StaffStatus.active && propertyId in it.propertyIds }
        return here.firstOrNull { s -> tasks.any { it.active && it.kind == StaffTaskKind.stockCheck && it.staffId == s.id && it.propertyId == propertyId } }
            ?: here.firstOrNull { it.role == StaffRole.cook }
            ?: here.firstOrNull()
    }
}
