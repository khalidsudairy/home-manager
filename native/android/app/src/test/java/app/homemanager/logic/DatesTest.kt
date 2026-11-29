package app.homemanager.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DatesTest {
    @Test fun isoDateRoundTrip() {
        assertEquals("2026-03-07", Dates.toIsoDate(LocalDate.of(2026, 3, 7)))
        assertEquals(LocalDate.of(2026, 3, 7), Dates.parseIsoDate("2026-03-07"))
    }

    @Test fun parseIsLenientLikeJavaScriptDate() {
        // new Date(2026, 1, 31) rolls over to 3 March.
        assertEquals(LocalDate.of(2026, 3, 3), Dates.parseIsoDate("2026-02-31"))
        assertEquals(LocalDate.of(2026, 1, 1), Dates.parseIsoDate("2026"))
    }

    @Test fun validation() {
        assertTrue(Dates.isValidIsoDate("2024-02-29"))
        assertFalse(Dates.isValidIsoDate("2026-02-29"))
        assertFalse(Dates.isValidIsoDate("2026-2-1"))
        assertFalse(Dates.isValidIsoDate(null))
        assertTrue(Dates.isValidMonthKey("2026-12"))
        assertFalse(Dates.isValidMonthKey("2026-13"))
        assertFalse(Dates.isValidMonthKey("2026-00"))
    }

    @Test fun addDaysAndDaysBetween() {
        assertEquals("2027-01-01", Dates.addDays("2026-12-31", 1))
        assertEquals("2026-02-28", Dates.addDays("2026-03-01", -1))
        assertEquals(365, Dates.daysBetween("2026-01-01", "2027-01-01"))
        assertEquals(-3, Dates.daysBetween("2026-11-29", "2026-11-26"))
    }

    @Test fun months() {
        assertEquals("2027-01", Dates.addMonths("2026-12", 1))
        assertEquals("2025-12", Dates.addMonths("2026-01", -1))
        assertEquals("2024-11", Dates.addMonths("2026-11", -24))
        assertEquals(listOf("2026-11", "2026-12", "2027-01"), Dates.monthRange("2026-11", "2027-01"))
        assertTrue(Dates.monthRange("2027-01", "2026-11").isEmpty())
        assertEquals(14, Dates.monthsBetween("2025-11", "2027-01"))
        assertEquals("2024-02-29", Dates.lastDayOfMonth("2024-02"))
        assertEquals("2026-11", Dates.monthKeyOf("2026-11-29"))
        assertEquals(2026, Dates.yearOf("2026-11"))
    }

    @Test fun lengthOfService() {
        assertEquals(Dates.Service(4, 7), Dates.lengthOfService("2022-04-10", "2026-11-29"))
        // The day hasn't come round yet: one month less.
        assertEquals(Dates.Service(0, 11), Dates.lengthOfService("2025-12-30", "2026-11-29"))
        assertEquals(Dates.Service(0, 0), Dates.lengthOfService("2026-12-01", "2026-11-29"))
    }
}
