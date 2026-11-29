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

/** The two calls sync needs. An interface so the sync rules can be tested without a server. */
interface RecordsApi {
    /** Rows with `updated_at > since`, oldest first, at most [limit]. */
    suspend fun pull(householdId: String, since: String?, limit: Int): List<RemoteRecord>

    suspend fun upsert(rows: List<RecordUpsert>)
}

class SupabaseRecordsApi(private val client: SupabaseClient) : RecordsApi {
    override suspend fun pull(householdId: String, since: String?, limit: Int): List<RemoteRecord> =
        client.from(TABLE).select(columns = Columns.list("collection", "id", "data", "deleted", "updated_at")) {
            filter {
                eq("household_id", householdId)
                if (since != null) gt("updated_at", since)
            }
            order(column = "updated_at", order = Order.ASCENDING)
            limit(limit.toLong())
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
