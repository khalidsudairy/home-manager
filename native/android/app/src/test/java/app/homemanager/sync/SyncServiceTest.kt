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
    /** Answers pulls the way PostgREST does for the query [RecordsApi.pull] describes. */
    private class FakeApi(private val server: List<RemoteRecord>, private val failOnPull: Int? = null) : RecordsApi {
        val pulls = mutableListOf<PullQuery>()
        val upserts = mutableListOf<RecordUpsert>()

        override suspend fun pull(householdId: String, query: PullQuery, limit: Int): List<RemoteRecord> {
            pulls.add(query)
            if (pulls.size == failOnPull) throw IllegalStateException("offline")
            val since = query.since
            return server
                .filter { since == null || (if (query.inclusive) it.updatedAt >= since else it.updatedAt > since) }
                .sortedWith(compareBy({ it.updatedAt }, { it.collection }, { it.id }))
                .drop(query.offset)
                .take(limit)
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

        // Three pages: 1000 + 1000 + 500, each starting at the last updated_at seen, past the row read there.
        assertEquals(3, api.pulls.size)
        assertEquals(PullQuery(null), api.pulls[0])
        assertEquals(PullQuery(server[999].updatedAt, inclusive = true, offset = 1), api.pulls[1])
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

    private fun at(id: String, time: String, collection: String = "properties") = RemoteRecord(
        collection = collection,
        id = id,
        data = AppJson.parseToJsonElement("""{"id":"$id","name":"$id","kind":"other"}""").jsonObject,
        updatedAt = time,
    )

    /** One push stamps all its rows with the same time; a page that ends inside that group must not skip the rest. */
    @Test fun pageBoundaryInsideRowsWithTheSameTimeSkipsNothing() = runTest {
        val t1 = "2026-11-29T10:00:00.000001+00:00"
        val t2 = "2026-11-29T10:00:00.000002+00:00"
        val t3 = "2026-11-29T10:00:00.000003+00:00"
        // Page size 2, three rows at t2: the first page ends after b, partway through the group.
        val api = FakeApi(listOf(at("a", t1), at("b", t2), at("c", t2), at("d", t2), at("e", t3)))
        val store = store()
        store.switchToRemote("hh")

        SyncService(api, store, pageSize = 2).pull("hh")

        assertEquals(listOf("a", "b", "c", "d", "e"), store.data.properties.map { it.id }.sorted())
        assertEquals(
            listOf(
                PullQuery(null),
                PullQuery(t2, inclusive = true, offset = 1), // b already read at t2
                PullQuery(t2, inclusive = true, offset = 3), // the whole page was at t2
            ),
            api.pulls,
        )
        assertEquals(t3, store.state.value.since)
    }

    @Test fun groupLargerThanAPageIsReadWhole() = runTest {
        val t = "2026-11-29T10:00:00+00:00"
        // Same time, ordered by collection and then id: categories/z, properties/x, properties/y.
        val api = FakeApi(listOf(at("y", t), at("x", t), at("z", t, collection = "categories")))
        val store = store()
        store.switchToRemote("hh")

        SyncService(api, store, pageSize = 2).pull("hh")

        assertEquals(listOf("x", "y"), store.data.properties.map { it.id }.sorted())
        assertEquals(listOf(PullQuery(null), PullQuery(t, inclusive = true, offset = 2)), api.pulls)
        assertEquals(t, store.state.value.since)
    }

    /** The cursor is saved only when the whole pull has finished, so an interrupted pull starts over. */
    @Test fun interruptedPullKeepsTheOldCursor() = runTest {
        val t = "2026-11-29T10:00:00+00:00"
        val api = FakeApi(listOf(at("a", t), at("b", t), at("c", t)), failOnPull = 2)
        val store = store()
        store.switchToRemote("hh")

        val failed = runCatching { SyncService(api, store, pageSize = 2).pull("hh") }

        assertTrue(failed.isFailure)
        assertEquals(null, store.state.value.since)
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
