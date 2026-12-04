package app.homemanager.data

import app.homemanager.data.actions.HouseActions
import app.homemanager.data.actions.StaffActions
import app.homemanager.data.model.PaymentMethod
import app.homemanager.data.model.Property
import app.homemanager.data.model.PropertyKind
import app.homemanager.data.seed.Seed
import app.homemanager.data.store.Collections
import app.homemanager.data.store.DataSource
import app.homemanager.data.store.HouseholdStore
import app.homemanager.data.store.InMemoryTextFile
import app.homemanager.data.store.RemoteRecord
import app.homemanager.data.json.AppJson
import app.homemanager.logic.Alert
import app.homemanager.logic.Payroll
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.Executor

class StoreAndSeedTest {
    private val today = LocalDate.of(2026, 11, 29)
    private val sync = Executor { it.run() }

    private fun newStore(file: InMemoryTextFile = InMemoryTextFile()) = HouseholdStore(file, { today }, sync)

    @Test fun seedMatchesTheWebSample() {
        val data = Seed.build(today, Instant.parse("2026-11-29T12:00:00Z"))
        assertEquals(4, data.staff.size)
        assertEquals(2, data.properties.size)
        assertEquals(12, data.categories.size)
        assertEquals(12, data.documents.count { it.ownerType.name == "staff" })
        // Only the nanny is paid this month.
        val thisMonth = data.payments.filter { it.month == "2026-11" }
        assertEquals(listOf("staff-nanny"), thisMonth.map { it.staffId })
        // The cook's iqama expired 3 days ago; the driver's ends in 21 days.
        val alerts = Payroll.buildAlerts(data.staffData, "2026-11-29")
        assertTrue(alerts.any { it is Alert.Dated && it.staffId == "staff-cook" && it.days == -3 })
        assertTrue(alerts.any { it is Alert.Dated && it.staffId == "staff-driver" && it.days == 21 })
        // Before the 25th this month's salaries don't show yet.
        val early = Payroll.buildAlerts(Seed.build(LocalDate.of(2026, 11, 10)).staffData, "2026-11-10")
        assertFalse(early.any { it is Alert.Salary })
        // Farm worker paid in cash.
        assertEquals(PaymentMethod.cash, data.payments.first { it.staffId == "staff-farm" }.method)
        assertEquals("2026-11-28T10:00:00.000Z", data.stockChecks.single().at)
        // Paid bill statements each have an expense.
        val billExpenses = data.expenses.filter { it.links?.billStatementId != null }
        assertEquals(data.billStatements.count { it.paidOn != null }, billExpenses.size)
    }

    @Test fun startsWithSampleDataAndTracksChanges() {
        val store = newStore()
        assertEquals(DataSource.sample, store.state.value.source)
        assertEquals(4, store.data.staff.size)
        assertEquals(0, store.state.value.pendingCount)
        assertEquals(0, store.state.value.unreadableCount)

        StaffActions(store, { today }).addProperty("Rest house", PropertyKind.restHouse)
        assertEquals(3, store.data.properties.size)
        assertEquals(1, store.state.value.pendingCount)
        val change = store.pendingChanges().single()
        assertEquals("properties", change.collection)
        assertFalse(change.deleted)
    }

    @Test fun persistsAndReloads() {
        val file = InMemoryTextFile()
        val store = newStore(file)
        StaffActions(store, { today }).markPaid("staff-driver", "2026-11", 2300.0, "2026-11-29", PaymentMethod.bank)
        val reloaded = newStore(file)
        assertNotNull(Payroll.paymentFor(reloaded.data.payments, "staff-driver", "2026-11"))
        assertEquals(1, reloaded.state.value.pendingCount)
    }

    @Test fun markPaidReplacesThePreviousPayment() {
        val store = newStore()
        val actions = StaffActions(store, { today })
        actions.markPaid("staff-nanny", "2026-11", 100.0, "2026-11-29", PaymentMethod.cash)
        val payments = store.data.payments.filter { it.staffId == "staff-nanny" && it.month == "2026-11" }
        assertEquals(1, payments.size)
        assertEquals(100.0, payments.single().amount, 0.0)
        // One delete (the seeded payment) and one add are pending.
        assertEquals(setOf(true, false), store.pendingChanges().map { it.deleted }.toSet())
    }

    @Test fun deletesArePushedWithTheLastData() {
        val store = newStore()
        store.delete(Collections.properties, "prop-farm")
        val change = store.pendingChanges().single()
        assertTrue(change.deleted)
        assertEquals("farm", change.data["kind"]?.jsonPrimitive?.content)
    }

    @Test fun remoteRowsApplyButLocalChangesWin() {
        val store = newStore()
        store.switchToRemote("hh-1")
        assertTrue(store.data.staff.isEmpty())
        store.upsert(Collections.properties, Property("prop-home", "Mine", PropertyKind.home))
        val rows = listOf(
            RemoteRecord("properties", "prop-home", AppJson.parseToJsonElement("""{"id":"prop-home","name":"Server","kind":"home"}""").jsonObject, updatedAt = "2026-11-29T10:00:00+00:00"),
            RemoteRecord("properties", "prop-farm", AppJson.parseToJsonElement("""{"id":"prop-farm","name":"","kind":"farm","extra":1}""").jsonObject, updatedAt = "2026-11-29T10:00:01+00:00"),
            RemoteRecord("future_things", "x", AppJson.parseToJsonElement("""{"id":"x"}""").jsonObject, updatedAt = "2026-11-29T10:00:02+00:00"),
        )
        store.applyRemote(rows, "2026-11-29T10:00:02+00:00")
        assertEquals("Mine", store.data.properties.first { it.id == "prop-home" }.name)
        assertEquals(2, store.data.properties.size)
        assertEquals("2026-11-29T10:00:02+00:00", store.state.value.since)
        // Unknown collections are kept on the device too.
        assertNotNull(store.rawRecord("future_things", "x"))

        // A pushed change no longer blocks the server copy.
        store.markPushed(store.pendingChanges())
        store.applyRemote(listOf(rows[0]), "2026-11-29T10:00:03+00:00")
        assertEquals("Server", store.data.properties.first { it.id == "prop-home" }.name)

        // Deleted rows are removed.
        store.applyRemote(listOf(rows[1].copy(deleted = true)), null)
        assertEquals(1, store.data.properties.size)
    }

    @Test fun markPushedKeepsChangesMadeDuringThePush() {
        val store = newStore()
        store.upsert(Collections.properties, Property("p", "A", PropertyKind.home))
        val pushed = store.pendingChanges()
        store.upsert(Collections.properties, Property("p", "B", PropertyKind.home))
        store.markPushed(pushed)
        assertEquals(1, store.state.value.pendingCount)
    }

    @Test fun lowStockGoesOnTheShoppingList() {
        val store = newStore()
        val house = HouseActions(store, now = { Instant.parse("2026-11-29T12:00:00Z") }, today = { today })
        // Drinking water: 5 cartons, low at 2. Not on the list yet.
        assertFalse(store.data.shopping.any { it.inventoryItemId == "inv-5" })
        house.changeQuantity("inv-5", -2.0, "You")
        assertFalse(store.data.shopping.any { it.inventoryItemId == "inv-5" })
        house.changeQuantity("inv-5", -1.0, "You")
        assertEquals(1, store.data.shopping.count { it.inventoryItemId == "inv-5" && !it.done })
        // Not added twice.
        house.changeQuantity("inv-5", -1.0, "You")
        assertEquals(1, store.data.shopping.count { it.inventoryItemId == "inv-5" && !it.done })
    }

    @Test fun stockCheckSavesCountsAndRecordsTheCheck() {
        val store = newStore()
        // The sample check is stamped 26 hours before the real clock, so from 2026-11-30 14:00 UTC on it
        // would be newer than the fixed time below and come back as the last check.
        store.edit { delete(Collections.stockChecks, "chk-1") }
        val house = HouseActions(store, now = { Instant.parse("2026-11-29T12:00:00Z") }, today = { today })
        house.finishStockCheck("prop-home", mapOf("inv-3" to 2.0, "inv-6" to 3.0), "Lakshmi Perera", "staff-cook")
        assertEquals(2.0, store.data.inventory.first { it.id == "inv-3" }.quantity, 0.0)
        assertTrue(store.data.shopping.any { it.inventoryItemId == "inv-3" && !it.done })
        val last = house.lastStockCheck("prop-home")
        assertEquals("2026-11-29T12:00:00.000Z", last?.at)
        assertEquals("Lakshmi Perera", last?.byName)
    }
}
