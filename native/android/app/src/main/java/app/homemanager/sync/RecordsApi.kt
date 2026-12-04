package app.homemanager.sync

import app.homemanager.data.store.RemoteRecord
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** One row upserted into `records` (conflict target `household_id, collection, id`). */
@Serializable
data class RecordUpsert(
    @SerialName("household_id") val householdId: String,
    val collection: String,
    val id: String,
    val data: JsonObject,
    val deleted: Boolean,
)

/** Where a pulled page starts (docs/DATA_MODEL.md › Sync › Pull). */
data class PullQuery(
    /** Rows after this `updated_at`; every row when null (a first sync). */
    val since: String?,
    /** `updated_at >= since` instead of `>`, to carry on inside a group of rows that share one time. */
    val inclusive: Boolean = false,
    /** Rows to skip at the start: the ones at [since] already read. */
    val offset: Int = 0,
)

/** The two calls sync needs. An interface so the sync rules can be tested without a server. */
interface RecordsApi {
    /** Rows from [query] on, ordered by (updated_at, collection, id), at most [limit]. */
    suspend fun pull(householdId: String, query: PullQuery, limit: Int): List<RemoteRecord>

    suspend fun upsert(rows: List<RecordUpsert>)
}

class SupabaseRecordsApi(private val client: SupabaseClient) : RecordsApi {
    override suspend fun pull(householdId: String, query: PullQuery, limit: Int): List<RemoteRecord> =
        client.from(TABLE).select(columns = Columns.list("collection", "id", "data", "deleted", "updated_at")) {
            filter {
                eq("household_id", householdId)
                val since = query.since
                if (since != null) {
                    if (query.inclusive) gte("updated_at", since) else gt("updated_at", since)
                }
            }
            // Each call adds a column: order=updated_at.asc,collection.asc,id.asc
            order(column = "updated_at", order = Order.ASCENDING)
            order(column = "collection", order = Order.ASCENDING)
            order(column = "id", order = Order.ASCENDING)
            range(query.offset.toLong(), (query.offset + limit - 1).toLong())
        }.decodeList<RemoteRecord>()

    override suspend fun upsert(rows: List<RecordUpsert>) {
        if (rows.isEmpty()) return
        client.from(TABLE).upsert(rows) {
            onConflict = "household_id,collection,id"
        }
    }

    private companion object {
        const val TABLE = "records"
    }
}
