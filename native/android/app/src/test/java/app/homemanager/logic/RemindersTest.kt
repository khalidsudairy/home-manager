package app.homemanager.logic

import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.AssetType
import app.homemanager.data.model.Bill
import app.homemanager.data.model.BillStatement
import app.homemanager.data.model.Contract
import app.homemanager.data.model.IdPaper
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.MileageEntry
import app.homemanager.data.model.SalaryLevel
import app.homemanager.data.model.Staff
import app.homemanager.data.model.Subscription
import app.homemanager.data.model.VehicleInfo
import app.homemanager.data.store.AppData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** The phone reminder schedule in docs/FEATURES.md › "Reminders and notifications" (owner's decision). */
class RemindersTest {
    private val due = "2027-01-31"

    /** Days before [due] (negative: after it) on which [data] gives a reminder of [kind], from 100 before to 30 after. */
    private fun reminderDays(data: AppData, kind: Reminders.Kind, assetDate: AssetDateKind? = null): List<Int> =
        (-30..100).filter { offset ->
            val today = Dates.addDays(due, -offset)
            Reminders.due(data, today).any { it.kind == kind && (assetDate == null || it.assetDateKind == assetDate) }
        }.sortedDescending()

    private fun person(iqama: String? = null, passport: String? = null, contractEnd: String? = null) = Staff(
        id = "s1",
        name = "Test Worker",
        startDate = "2025-01-01",
        salaryLevels = listOf(SalaryLevel("l1", "2025-01", 2000.0)),
        iqama = iqama?.let { IdPaper("1", it) },
        passport = passport?.let { IdPaper("P1", it) },
        contract = contractEnd?.let { Contract("2025-01-01", it) },
    )

    private val overdueWeeks = listOf(-7, -14, -21, -28)

    @Test fun iqamaContractAndPassport() {
        assertEquals(listOf(60, 30, 7) + overdueWeeks, reminderDays(AppData(staff = listOf(person(iqama = due))), Reminders.Kind.iqama))
        assertEquals(listOf(60, 30, 7) + overdueWeeks, reminderDays(AppData(staff = listOf(person(contractEnd = due))), Reminders.Kind.contract))
        assertEquals(listOf(90, 60, 30) + overdueWeeks, reminderDays(AppData(staff = listOf(person(passport = due))), Reminders.Kind.passport))
    }

    @Test fun carPapersOilAndWarranty() {
        val car = Asset(
            id = "car",
            type = AssetType.vehicle,
            name = "Car",
            warrantyEnd = due,
            vehicle = VehicleInfo(istimaraExpiry = due, insuranceExpiry = due, fahasExpiry = due),
        )
        for (k in listOf(AssetDateKind.istimara, AssetDateKind.insurance, AssetDateKind.fahas)) {
            assertEquals(k.name, listOf(30, 7, 0) + overdueWeeks, reminderDays(AppData(assets = listOf(car)), Reminders.Kind.assetDate, k))
        }
        // An expired warranty is information, not a task: no weekly repeats.
        assertEquals(listOf(30, 7), reminderDays(AppData(assets = listOf(car)), Reminders.Kind.assetDate, AssetDateKind.warranty))
        // Oil change due by time: 6 months after the last change on 31 Jul 2026.
        val oil = car.copy(vehicle = VehicleInfo(lastOil = MileageEntry("2026-07-31", 1000.0), oilEveryMonths = 6))
        assertEquals(due, AssetMath.oilChangeDue(oil))
        assertEquals(listOf(30, 7, 0) + overdueWeeks, reminderDays(AppData(assets = listOf(oil)), Reminders.Kind.assetDate, AssetDateKind.oil))
        // Sold, disposed and wishlist items are not reminded.
        for (status in listOf(AssetStatus.sold, AssetStatus.disposed, AssetStatus.wishlist)) {
            assertEquals(emptyList<Int>(), reminderDays(AppData(assets = listOf(car.copy(status = status))), Reminders.Kind.assetDate))
        }
    }

    @Test fun maintenanceBillsAndSubscriptions() {
        val job = MaintenanceJob("j", title = "AC service", kind = JobKind.recurring, everyMonths = 6, nextDue = due)
        assertEquals(listOf(14, 0) + overdueWeeks, reminderDays(AppData(jobs = listOf(job)), Reminders.Kind.maintenance))
        assertEquals(emptyList<Int>(), reminderDays(AppData(jobs = listOf(job.copy(status = JobStatus.done))), Reminders.Kind.maintenance))

        val bill = Bill("b", name = "Electricity")
        val statement = BillStatement("bs", "b", "2027-01", 400.0, due)
        assertEquals(listOf(7, 0) + overdueWeeks, reminderDays(AppData(bills = listOf(bill), billStatements = listOf(statement)), Reminders.Kind.bill))
        val paid = statement.copy(paidOn = "2027-01-20")
        assertEquals(emptyList<Int>(), reminderDays(AppData(bills = listOf(bill), billStatements = listOf(paid)), Reminders.Kind.bill))

        val sub = Subscription("sub", "Streaming", 50.0, nextRenewal = due)
        assertEquals(listOf(3, 0) + overdueWeeks, reminderDays(AppData(subscriptions = listOf(sub)), Reminders.Kind.subscription))
        assertEquals(emptyList<Int>(), reminderDays(AppData(subscriptions = listOf(sub.copy(active = false))), Reminders.Kind.subscription))
    }

    @Test fun overdueRepeatsOnTheSameWeekday() {
        val data = AppData(staff = listOf(person(iqama = due)))
        val days = (1..60).map { Dates.addDays(due, it) }.filter { d -> Reminders.due(data, d).any { it.kind == Reminders.Kind.iqama } }
        assertEquals(listOf("2027-02-07", "2027-02-14", "2027-02-21", "2027-02-28", "2027-03-07", "2027-03-14", "2027-03-21", "2027-03-28"), days)
        val weekday = Dates.parseIsoDate(due).dayOfWeek
        assertTrue(days.all { Dates.parseIsoDate(it).dayOfWeek == weekday })
    }

    @Test fun unpaidSalaryOnThe25thThe1stThenWeekly() {
        val data = AppData(staff = listOf(person().copy(startDate = "2026-10-01", salaryLevels = listOf(SalaryLevel("l1", "2026-10", 2000.0)))))
        val days = (0..51).map { Dates.addDays("2026-10-20", it) }
        fun salaryDays(month: String) = days.filter { d -> Reminders.due(data, d).any { it.kind == Reminders.Kind.salary && it.date == "$month-01" } }
        // October unpaid: 25 Oct, 1 Nov, then weekly on the 1st's weekday from 8 November.
        assertEquals(listOf("2026-10-25", "2026-11-01", "2026-11-08", "2026-11-15", "2026-11-22", "2026-11-29", "2026-12-06"), salaryDays("2026-10"))
        // November unpaid: 25 Nov, 1 Dec, 8 Dec.
        assertEquals(listOf("2026-11-25", "2026-12-01", "2026-12-08"), salaryDays("2026-11"))
        // Paid: no more reminders for that month.
        val paid = data.copy(payments = listOf(app.homemanager.data.model.SalaryPayment("p", "s1", "2026-10", 2000.0, "2026-11-03")))
        assertTrue(Reminders.due(paid, "2026-11-08").none { it.kind == Reminders.Kind.salary })
    }

    @Test fun monthsPaidBeforeTheAppGetNoSalaryReminders() {
        val worker = person().copy(startDate = "2026-10-01", salaryLevels = listOf(SalaryLevel("l1", "2026-10", 2000.0)), paidThrough = "2026-10")
        val data = AppData(staff = listOf(worker))
        val days = (0..51).map { Dates.addDays("2026-10-20", it) }
        assertTrue(days.none { d -> Reminders.due(data, d).any { it.kind == Reminders.Kind.salary && it.date == "2026-10-01" } })
        assertEquals(
            listOf("2026-11-25", "2026-12-01", "2026-12-08"),
            days.filter { d -> Reminders.due(data, d).any { it.kind == Reminders.Kind.salary && it.date == "2026-11-01" } },
        )
    }

    @Test fun nextRunIsAtNine() {
        assertEquals(60 * 60 * 1000L, Reminders.delayToNextRun(LocalDateTime.of(2026, 11, 30, 8, 0)))
        assertEquals(23 * 60 * 60 * 1000L, Reminders.delayToNextRun(LocalDateTime.of(2026, 11, 30, 10, 0)))
        assertEquals(24 * 60 * 60 * 1000L, Reminders.delayToNextRun(LocalDateTime.of(2026, 11, 30, 9, 0)))
        assertFalse(Reminders.isReminderDay(-3, setOf(0)))
        assertFalse(Reminders.isReminderDay(-7, setOf(0), repeatOverdue = false))
    }
}
