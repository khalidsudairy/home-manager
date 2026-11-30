package app.homemanager.sync

import app.homemanager.data.json.AppJson
import app.homemanager.data.model.Property
import app.homemanager.data.model.PropertyKind
import app.homemanager.data.store.Collections
import app.homemanager.data.store.HouseholdStore
import app.homemanager.data.store.InMemoryTextFile
import app.homemanager.data.store.RemoteRecord
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.Executor

class SyncServiceTest {
    private class FakeApi(private val server: List<RemoteRecord>) : RecordsApi {
        val pulls = mutableListOf<String?>()
        val upserts = mutableListOf<RecordUpsert>()

        override suspend fun pull(householdId: String, since: String?, limit: Int): List<RemoteRecord> {
            pulls.add(since)
            return server.filter { since == null || it.updatedAt > since }.sortedBy { it.updatedAt }.take(limit)
        }

        override suspend fun upsert(rows: List<RecordUpsert>) {
            upserts.addAll(rows)
        }
    }

    private fun row(i: Int) = RemoteRecord(
        collection = "properties",
        id = "p$i",
        data = AppJson.parseToJsonElement("""{"id":"p$i","name":"P$i","kind":"other"}""").jsonObject,
        updatedAt = "2026-11-29T10:%02d:%02d.%03d+00:00".format(i / 3600 % 60, i / 60 % 60, i % 1000),
    )

    private fun store() = HouseholdStore(InMemoryTextFile(), { LocalDate.of(2026, 11, 29) }, Executor { it.run() })

    @Test fun sampleDataIsNeverPushed() = runTest {
        val store = store()
        store.upsert(Collections.properties, Property("x", "X", PropertyKind.home))
        val api = FakeApi(emptyList())
        SyncService(api, store).syncNow()
        assertTrue(api.pulls.isEmpty())
        assertTrue(api.upserts.isEmpty())
    }

    /** A new cloud household's default property must reach the server (bug found on the web). */
    @Test fun newHouseholdPushesItsDefaultProperty() = runTest {
        val api = FakeApi(emptyList())
        val store = store()
        store.switchToRemote("hh-new")
        SessionController.seedNewHousehold(store)
        assertEquals(listOf(Property("prop-home", "", PropertyKind.home)), store.data.properties)

        SyncService(api, store) { Instant.parse("2026-11-29T12:00:00Z") }.syncNow()

        val home = api.upserts.single { it.collection == "properties" }
        assertEquals("hh-new", home.householdId)
        assertEquals("prop-home", home.id)
        assertEquals(false, home.deleted)
        assertEquals("""{"id":"prop-home","name":"","kind":"home"}""", home.data.toString())
        // The built-in categories go with it (fixed ids, the same on every device).
        assertEquals(12, api.upserts.count { it.collection == "categories" })
        assertEquals(0, store.state.value.pendingCount)
    }

    @Test fun pullsInPagesThenPushes() = runTest {
        val server = (1..2500).map(::row).sortedBy { it.updatedAt }
        val api = FakeApi(server)
        val store = store()
        store.switchToRemote("hh")
        store.upsert(Collections.properties, Property("local", "Local", PropertyKind.home))

        SyncService(api, store) { Instant.parse("2026-11-29T12:00:00Z") }.syncNow()

        // Three pages: 1000 + 1000 + 500, each starting after the last updated_at seen.
        assertEquals(3, api.pulls.size)
        assertEquals(null, api.pulls[0])
        assertEquals(server[999].updatedAt, api.pulls[1])
        assertEquals(2501, store.data.properties.size)
        assertEquals(server.last().updatedAt, store.state.value.since)

        val pushed = api.upserts.single()
        assertEquals("hh", pushed.householdId)
        assertEquals("properties", pushed.collection)
        assertEquals("local", pushed.id)
        assertEquals(false, pushed.deleted)
        assertEquals(0, store.state.value.pendingCount)
        assertEquals("2026-11-29T12:00:00.000Z", store.state.value.lastSyncAt)
    }
}

class LocalFilesNeverPushedTest {
    @org.junit.Test fun dataUrlsAreStripped() {
        val data = app.homemanager.data.json.AppJson.parseToJsonElement(
            """{"id":"a","photos":[{"id":"p","dataUrl":"data:image/jpeg;base64,AAA","mime":"image/jpeg"}],"photo":{"dataUrl":"x","path":"h/staff/s/photo.jpg"}}""",
        ).jsonObject
        val out = SyncService.withoutLocalFiles(data).toString()
        org.junit.Assert.assertFalse(out, out.contains("dataUrl"))
        org.junit.Assert.assertTrue(out.contains("h/staff/s/photo.jpg"))
    }
}
