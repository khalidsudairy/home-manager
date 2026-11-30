package app.homemanager.data.store

import app.homemanager.data.json.AppJson
import app.homemanager.data.json.RecordJson
import app.homemanager.data.model.ActivityAction
import app.homemanager.data.model.ActivityEntry
import app.homemanager.data.model.Id
import app.homemanager.data.seed.Seed
import app.homemanager.logic.Ids
import app.homemanager.logic.Iso
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * The household's data on this device: every collection as raw JSON (so unknown fields survive),
 * typed lists for the UI in [state], and a queue of local changes for [app.homemanager.sync.SyncService].
 *
 * Thread-safe; every change emits a new [StoreState] and is written to [file] in the background.
 */
class HouseholdStore(
    private val file: TextFile,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val writer: Executor = Executors.newSingleThreadExecutor(),
) {
    private val lock = Any()
    private var source = DataSource.sample
    private var householdId: String? = null
    private val raw = LinkedHashMap<String, LinkedHashMap<String, JsonObject>>()
    private val pending = LinkedHashMap<String, PendingChange>()
    private var seq = 0L
    private var since: String? = null
    private var lastSyncAt: String? = null
    private val activity = ArrayList<ActivityEntry>()

    /** Who is making changes, for the activity log ("You", a name, or a staff member). */
    @Volatile var actor: String = "You"

    private companion object {
        const val MAX_ACTIVITY = 300
    }

    private val _state = MutableStateFlow(StoreState())
    val state: StateFlow<StoreState> = _state.asStateFlow()

    @Volatile private var latestSnapshot: String? = null
    @Volatile private var writeScheduled = false

    init {
        synchronized(lock) {
            if (!loadFromFile()) loadSample()
            publish(rebuildAll = true)
        }
    }

    // ---------- Reading ----------

    val data: AppData get() = _state.value.data

    /** Raw JSON of one record, as stored (including fields this app doesn't know). */
    fun rawRecord(collection: String, id: Id): JsonObject? = synchronized(lock) { raw[collection]?.get(id) }

    // ---------- Local changes ----------

    /** Groups several changes into one state update and one write. */
    inner class Transaction internal constructor() {
        internal val touched = HashSet<String>()

        fun <T : Any> upsert(c: Coll<T>, item: T) {
            val id = c.idOf(item)
            val records = raw.getOrPut(c.remote) { LinkedHashMap() }
            val encoded = RecordJson.encode(c.serializer, item)
            val merged = RecordJson.mergePreservingUnknown(records[id], encoded, c.serializer.descriptor)
            val existed = records.containsKey(id)
            records[id] = merged
            track(c.remote, id, deleted = false, data = merged)
            log(c.key, if (existed) ActivityAction.change else ActivityAction.add, merged)
            touched.add(c.remote)
        }

        fun <T : Any> upsertAll(c: Coll<T>, items: List<T>) = items.forEach { upsert(c, it) }

        /** The collection as it stands inside this transaction, including changes made so far. */
        fun <T : Any> current(c: Coll<T>): List<T> =
            raw[c.remote]?.values?.mapNotNull { RecordJson.decodeOrNull(c.serializer, it) } ?: emptyList()

        fun <T : Any> delete(c: Coll<T>, id: Id) {
            val removed = raw[c.remote]?.remove(id) ?: return
            track(c.remote, id, deleted = true, data = removed)
            log(c.key, ActivityAction.delete, removed)
            touched.add(c.remote)
        }

        /** Updates a record in place if it exists. */
        fun <T : Any> modify(c: Coll<T>, id: Id, change: (T) -> T) {
            val stored = raw[c.remote]?.get(id) ?: return
            val current = RecordJson.decodeOrNull(c.serializer, stored) ?: return
            upsert(c, change(current))
        }
    }

    fun edit(block: Transaction.() -> Unit) {
        synchronized(lock) {
            val tx = Transaction()
            tx.block()
            if (tx.touched.isNotEmpty()) publish(collections = tx.touched)
        }
    }

    fun <T : Any> upsert(c: Coll<T>, item: T) = edit { upsert(c, item) }

    fun <T : Any> delete(c: Coll<T>, id: Id) = edit { delete(c, id) }

    fun <T : Any> modify(c: Coll<T>, id: Id, change: (T) -> T) = edit { modify(c, id, change) }

    private fun log(collectionKey: String, action: ActivityAction, data: JsonObject) {
        activity.add(0, ActivityEntry(Ids.newId("act"), Iso.instant(), actor, collectionKey, action, labelFor(data)))
        while (activity.size > MAX_ACTIVITY) activity.removeAt(activity.size - 1)
    }

    /** A short description of a record for the activity log: its name, or who and when. */
    private fun labelFor(data: JsonObject): String {
        fun field(k: String) = (data[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
        field("name")?.let { return it }
        field("title")?.let { return it }
        field("description")?.let { return it }
        val parts = ArrayList<String>()
        field("staffId")?.let { sid -> raw[Collections.staff.remote]?.get(sid)?.get("name")?.jsonPrimitive?.content?.let(parts::add) }
        field("storeId")?.let { sid -> raw[Collections.stores.remote]?.get(sid)?.get("name")?.jsonPrimitive?.content?.let(parts::add) }
        (field("month") ?: field("date"))?.let(parts::add)
        (data["amount"] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.let(parts::add)
        if (parts.isEmpty()) (field("reason") ?: field("note") ?: field("byName"))?.let(parts::add)
        return parts.joinToString(" · ")
    }

    private fun track(collection: String, id: Id, deleted: Boolean, data: JsonObject) {
        seq += 1
        pending["$collection/$id"] = PendingChange(collection, id, deleted, data, seq)
    }

    // ---------- Sync ----------

    fun pendingChanges(): List<PendingChange> = synchronized(lock) { pending.values.toList() }

    /** Removes pushed changes, unless the record changed again while the push was running. */
    fun markPushed(changes: List<PendingChange>) {
        synchronized(lock) {
            var removed = false
            for (c in changes) {
                val key = "${c.collection}/${c.id}"
                if (pending[key]?.seq == c.seq) {
                    pending.remove(key)
                    removed = true
                }
            }
            if (removed) publish()
        }
    }

    /**
     * Applies pulled rows: replace the local object with `data`, or remove it when `deleted`.
     * Rows for records with an unpushed local change are skipped; the push that follows wins
     * (the server stamps it later, so it is the last write).
     */
    fun applyRemote(rows: List<RemoteRecord>, newSince: String?) {
        synchronized(lock) {
            val touched = HashSet<String>()
            for (row in rows) {
                if (pending.containsKey("${row.collection}/${row.id}")) continue
                val records = raw.getOrPut(row.collection) { LinkedHashMap() }
                if (row.deleted) records.remove(row.id) else records[row.id] = row.data
                touched.add(row.collection)
            }
            if (newSince != null) since = newSince
            publish(collections = touched)
        }
    }

    /** Saves the pull cursor; [app.homemanager.sync.SyncService] calls it once a whole pull has finished. */
    fun setSince(value: String) {
        synchronized(lock) {
            if (since == value) return
            since = value
            publish()
        }
    }

    fun setLastSyncAt(at: String) {
        synchronized(lock) {
            lastSyncAt = at
            publish()
        }
    }

    // ---------- Switching data ----------

    /** Starts empty for a Supabase household; the next pull fills it. Sample data is dropped, never uploaded. */
    fun switchToRemote(householdId: String) {
        synchronized(lock) {
            if (source == DataSource.remote && this.householdId == householdId) return
            clearAll()
            source = DataSource.remote
            this.householdId = householdId
            publish(rebuildAll = true)
        }
    }

    /** Puts back the example household and removes every local change. */
    fun resetToSample() {
        synchronized(lock) {
            clearAll()
            loadSample()
            publish(rebuildAll = true)
        }
    }

    private fun clearAll() {
        raw.clear()
        pending.clear()
        activity.clear()
        since = null
        lastSyncAt = null
        householdId = null
        source = DataSource.sample
    }

    private fun loadSample() {
        val seed = Seed.build(today())
        source = DataSource.sample
        for (c in Collections.all) putSeed(c, seed)
    }

    private fun <T : Any> putSeed(c: Coll<T>, seed: AppData) {
        val items = c.get(seed)
        if (items.isEmpty()) return
        val records = raw.getOrPut(c.remote) { LinkedHashMap() }
        for (item in items) records[c.idOf(item)] = RecordJson.encode(c.serializer, item)
    }

    // ---------- State and persistence ----------

    private fun publish(collections: Set<String> = emptySet(), rebuildAll: Boolean = false) {
        var data = _state.value.data
        val targets = if (rebuildAll) Collections.all else Collections.all.filter { it.remote in collections }
        for (c in targets) data = decodeInto(data, c)
        val decodedCount = Collections.all.sumOf { it.get(data).size }
        val storedCount = Collections.all.sumOf { raw[it.remote]?.size ?: 0 }
        _state.value = StoreState(
            data = data,
            source = source,
            householdId = householdId,
            pendingCount = pending.size,
            since = since,
            lastSyncAt = lastSyncAt,
            unreadableCount = storedCount - decodedCount,
            activity = activity.toList(),
        )
        scheduleWrite()
    }

    private fun <T : Any> decodeInto(data: AppData, c: Coll<T>): AppData {
        val items = raw[c.remote]?.values?.mapNotNull { RecordJson.decodeOrNull(c.serializer, it) } ?: emptyList()
        return c.put(data, items)
    }

    private fun snapshot(): PersistedStore = PersistedStore(
        source = source,
        householdId = householdId,
        records = raw.mapValues { (_, v) -> LinkedHashMap(v) },
        pending = pending.values.toList(),
        since = since,
        seq = seq,
        lastSyncAt = lastSyncAt,
        activity = activity.toList(),
    )

    private fun scheduleWrite() {
        latestSnapshot = AppJson.encodeToString(PersistedStore.serializer(), snapshot())
        if (writeScheduled) return
        writeScheduled = true
        writer.execute {
            writeScheduled = false
            latestSnapshot?.let { text ->
                try {
                    file.write(text)
                } catch (_: Exception) {
                    // Storage full or blocked: keep running with what is in memory.
                }
            }
        }
    }

    private fun loadFromFile(): Boolean {
        val text = try {
            file.read()
        } catch (_: Exception) {
            null
        } ?: return false
        val stored = try {
            AppJson.decodeFromString(PersistedStore.serializer(), text)
        } catch (_: IllegalArgumentException) {
            return false
        }
        source = stored.source
        householdId = stored.householdId
        for ((collection, records) in stored.records) raw[collection] = LinkedHashMap(records)
        for (change in stored.pending) pending["${change.collection}/${change.id}"] = change
        since = stored.since
        seq = stored.seq
        lastSyncAt = stored.lastSyncAt
        activity.addAll(stored.activity)
        return true
    }
}
