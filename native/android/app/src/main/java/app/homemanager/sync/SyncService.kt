package app.homemanager.sync

import app.homemanager.data.store.DataSource
import app.homemanager.data.store.HouseholdStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

sealed interface SyncStatus {
    data object Off : SyncStatus
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Failed(val message: String) : SyncStatus
}

/**
 * Offline-first sync with Supabase `records`, as docs/DATA_MODEL.md describes:
 * 1. pull rows newer than the saved cursor in pages of 1000 (see [pull]), and save the largest
 *    `updated_at` once the pull has finished,
 * 2. apply them (replace, or remove when `deleted`),
 * 3. push every local change as an upsert (`deleted: true` with the last data for deletes),
 * 4. last write wins; the server stamps `updated_at`.
 *
 * Only runs when the store holds a Supabase household ([DataSource.remote]); sample data never leaves the device.
 */
class SyncService(
    private val api: RecordsApi,
    private val store: HouseholdStore,
    private val pageSize: Int = PAGE_SIZE,
    private val now: () -> Instant = { Instant.now() },
) {
    private val mutex = Mutex()
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Off)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    /** One full pull + push. Throws on network or server errors. */
    suspend fun syncNow() = mutex.withLock {
        val state = store.state.value
        val householdId = state.householdId
        if (state.source != DataSource.remote || householdId == null) {
            _status.value = SyncStatus.Off
            return@withLock
        }
        _status.value = SyncStatus.Syncing
        try {
            pull(householdId)
            push(householdId)
            store.setLastSyncAt(app.homemanager.logic.Iso.instant(now()))
            _status.value = SyncStatus.Idle
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.value = SyncStatus.Failed(e.message ?: e.javaClass.simpleName)
            throw e
        }
    }

    /** Same as [syncNow] but never throws; the error shows in [status]. */
    suspend fun syncQuietly(): Boolean = try {
        syncNow()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    /**
     * The server stamps `updated_at` with the time of the whole push (Postgres `now()`), so many rows
     * share one value. With plain `updated_at > last` paging, a full page that ends inside such a group
     * would skip the rest of it for good. So pages are ordered by (updated_at, collection, id), and after
     * a full page the next one continues with `updated_at >= last`, past the rows already read at that
     * time. The cursor is saved only once the pull has finished: an interrupted pull starts again from
     * the old cursor, and applying a row twice is harmless.
     */
    internal suspend fun pull(householdId: String) {
        var query = PullQuery(store.state.value.since)
        while (true) {
            val rows = api.pull(householdId, query, pageSize)
            if (rows.isEmpty()) break
            store.applyRemote(rows, null)
            val last = rows.last().updatedAt
            if (last.isEmpty()) return // not from the server (it always sends updated_at); keep the old cursor
            if (rows.size < pageSize) {
                query = PullQuery(last)
                break
            }
            // A full page: there may be more rows at `last`.
            query = if (query.inclusive && last == query.since) {
                query.copy(offset = query.offset + rows.size) // the whole page was at `since`
            } else {
                PullQuery(last, inclusive = true, offset = rows.takeLastWhile { it.updatedAt == last }.size)
            }
        }
        query.since?.let(store::setSince)
    }

    internal suspend fun push(householdId: String) {
        val changes = store.pendingChanges()
        for (batch in changes.chunked(PUSH_BATCH)) {
            api.upsert(batch.map { RecordUpsert(householdId, it.collection, it.id, withoutLocalFiles(it.data), it.deleted) })
            store.markPushed(batch)
        }
    }

    /**
     * Keeps syncing while [scope] is active: soon after every local change, and every minute
     * for changes made on other devices. Cancel the returned job to stop (e.g. app in background).
     */
    fun start(scope: CoroutineScope): Job = scope.launch {
        launch {
            store.state.map { it.pendingCount }.distinctUntilChanged().collectLatest { count ->
                if (count > 0) {
                    delay(CHANGE_DELAY_MS)
                    syncQuietly()
                }
            }
        }
        while (isActive) {
            syncQuietly()
            delay(POLL_MS)
        }
    }

    companion object {
        /** `dataUrl` is the sample-mode copy of a file and must never reach the server (DATA_MODEL.md). */
        fun withoutLocalFiles(data: JsonObject): JsonObject = JsonObject(
            data.filterKeys { it != "dataUrl" }.mapValues { (_, v) -> strip(v) },
        )

        private fun strip(e: JsonElement): JsonElement = when (e) {
            is JsonObject -> withoutLocalFiles(e)
            is JsonArray -> JsonArray(e.map(::strip))
            else -> e
        }

        const val PAGE_SIZE = 1000
        const val PUSH_BATCH = 200
        const val CHANGE_DELAY_MS = 1_500L
        const val POLL_MS = 60_000L
    }
}
