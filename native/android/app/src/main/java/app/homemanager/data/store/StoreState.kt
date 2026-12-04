package app.homemanager.data.store

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import app.homemanager.data.model.ActivityEntry
import kotlinx.serialization.json.JsonObject

/** Where the data on this device came from. Sample data is never pushed to a server. */
@Serializable
enum class DataSource { sample, remote }

/** A local add, change or delete waiting to be pushed to Supabase `records`. */
@Serializable
data class PendingChange(
    val collection: String,
    val id: String,
    val deleted: Boolean,
    /** For a delete: the last known data, as the contract asks. */
    val data: JsonObject,
    val seq: Long,
)

/** A row pulled from `records`. */
@Serializable
data class RemoteRecord(
    val collection: String,
    val id: String,
    val data: JsonObject,
    val deleted: Boolean = false,
    @SerialName("updated_at") val updatedAt: String = "",
)

/** What the store writes to the device. */
@Serializable
data class PersistedStore(
    val version: Int = 1,
    val source: DataSource = DataSource.sample,
    val householdId: String? = null,
    /** Supabase collection name → record id → raw JSON (unknown fields included). */
    val records: Map<String, Map<String, JsonObject>> = emptyMap(),
    val pending: List<PendingChange> = emptyList(),
    /** Largest `updated_at` pulled so far. */
    val since: String? = null,
    val seq: Long = 0,
    val lastSyncAt: String? = null,
    val activity: List<ActivityEntry> = emptyList(),
)

data class StoreState(
    val data: AppData = AppData(),
    val source: DataSource = DataSource.sample,
    val householdId: String? = null,
    val pendingCount: Int = 0,
    val since: String? = null,
    val lastSyncAt: String? = null,
    /** Records that could not be read by this version (kept and re-synced untouched). */
    val unreadableCount: Int = 0,
    /** Newest first, at most 300 (web: MAX_ACTIVITY). */
    val activity: List<ActivityEntry> = emptyList(),
)
