package app.homemanager.logic

import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.MaintenanceJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SmallLogicTest {
    @Test fun parseAmounts() {
        assertEquals(2500.0, Amounts.parse("2,500") ?: -1.0, 0.0)
        assertEquals(2500.5, Amounts.parse(" 2500.5 ") ?: -1.0, 0.0)
        assertEquals(1234.0, Amounts.parse("١٢٣٤") ?: -1.0, 0.0)
        assertEquals(12.5, Amounts.parse("١٢٫٥") ?: -1.0, 0.0)
        assertNull(Amounts.parse("12a"))
        assertNull(Amounts.parse("-5"))
        assertNull(Amounts.parse(""))
        assertNull(Amounts.parsePositive("0"))
    }

    @Test fun staffLoginEmail() {
        assertEquals("rahim@staff.home-manager.invalid", StaffLogin.emailFor("  Rahim "))
        assertTrue(StaffLogin.isValidUsername("maria.s"))
        assertFalse(StaffLogin.isValidUsername("a"))
        assertFalse(StaffLogin.isValidUsername("has space"))
        assertTrue(StaffLogin.isValidPin("004512"))
        assertFalse(StaffLogin.isValidPin("12345"))
        assertFalse(StaffLogin.isValidPin("12345a"))
    }

    @Test fun idsHaveTheContractShape() {
        val id = Ids.newId("pay", nowMillis = 1_700_000_000_000, random = Random(1))
        assertTrue(id, Regex("""^pay-[0-9a-z]+-[0-9a-z]{6}$""").matches(id))
    }

    @Test fun expensesGroupedByMonth() {
        fun e(id: String, date: String, amount: Double, cat: String, status: ExpenseStatus = ExpenseStatus.approved) =
            Expense(id = id, date = date, amount = amount, categoryId = cat, status = status)
        val months = ExpenseLogic.groupByMonth(
            listOf(
                e("1", "2026-10-03", 100.0, "a"),
                e("2", "2026-11-02", 50.0, "a"),
                e("3", "2026-11-05", 80.0, "b"),
                e("4", "2026-11-06", 70.0, "a"),
                e("5", "2026-11-07", 999.0, "a", ExpenseStatus.pending),
            ),
        )
        assertEquals(listOf("2026-11", "2026-10"), months.map { it.month })
        assertEquals(200.0, months[0].total, 0.0)
        assertEquals(listOf("a" to 120.0, "b" to 80.0), months[0].byCategory)
        assertEquals("5", months[0].items.first().id)
    }

    @Test fun recurringJobNextDue() {
        val job = MaintenanceJob("j", title = "AC", kind = JobKind.recurring, everyMonths = 6)
        assertEquals("2027-05-30", MaintenanceLogic.nextDueAfter(job, "2026-11-30"))
        assertEquals("2027-02-28", MaintenanceLogic.nextDueAfter(job.copy(everyMonths = 3), "2026-11-30")) // last day of a shorter month, as on the web
        assertNull(MaintenanceLogic.nextDueAfter(job.copy(everyMonths = null), "2026-11-30"))
    }
}

class RulesTest {
    private val now = java.time.Instant.parse("2026-11-29T12:00:00Z")

    @org.junit.Test fun stockCheckAge() {
        fun check(at: String) = app.homemanager.data.model.StockCheck("c", "p", at, "Lakshmi")
        assertEquals(StockRules.Age.Never, StockRules.age(null, now))
        assertEquals(StockRules.Age.JustNow, StockRules.age(check("2026-11-29T11:30:00.000Z"), now))
        assertEquals(StockRules.Age.Hours(26), StockRules.age(check("2026-11-28T10:00:00.000Z"), now))
        assertEquals(StockRules.Age.Days(2, false), StockRules.age(check("2026-11-27T10:00:00.000Z"), now))
        assertEquals(StockRules.Age.Days(4, true), StockRules.age(check("2026-11-25T10:00:00.000Z"), now))
    }

    @org.junit.Test fun goingShoppingAsksTheStockChecker() {
        val data = app.homemanager.data.seed.Seed.build(java.time.LocalDate.of(2026, 11, 29), now)
        assertEquals("staff-cook", StockRules.pickChecker(data.staff, data.tasks, "prop-home")?.id)
        assertEquals("staff-driver", StockRules.pickChecker(data.staff, emptyList(), "prop-farm")?.id)
    }

    @org.junit.Test fun remindersOnTheRightDays() {
        assertTrue(Reminders.isReminderDay(60, setOf(60, 30, 7, 0)))
        assertFalse(Reminders.isReminderDay(59, setOf(60, 30, 7, 0)))
        assertTrue(Reminders.isReminderDay(-7, setOf(0)))
        assertFalse(Reminders.isReminderDay(-3, setOf(0)))
        val data = app.homemanager.data.seed.Seed.build(java.time.LocalDate.of(2026, 11, 29), now)
        // The driver's iqama ends in 21 days: no reminder today; at 7 days there is one.
        assertTrue(Reminders.due(data, "2026-11-29").none { it.kind == Reminders.Kind.iqama && it.subject == "Rahim Uddin" })
        assertTrue(Reminders.due(data, "2026-12-13").any { it.kind == Reminders.Kind.iqama && it.subject == "Rahim Uddin" && it.days == 7 })
        // Staff logins only get asset reminders.
        assertTrue(Reminders.due(data, "2026-12-13", includeAdminOnly = false).all { it.kind == Reminders.Kind.assetDate })
    }
}
