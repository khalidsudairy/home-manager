package app.homemanager.sync

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType

/** Uploads files to the private `household-files` bucket, at the paths in docs/DATA_MODEL.md "Files". */
class FileUploader(private val client: SupabaseClient) {

    suspend fun upload(path: String, bytes: ByteArray, contentType: String?): String {
        client.storage.from(SupabaseFactory.BUCKET).upload(path, bytes) {
            upsert = true
            if (contentType != null) this.contentType = ContentType.parse(contentType)
        }
        return path
    }

    companion object {
        /** Keeps letters, digits, dot, dash and underscore; everything else becomes "-". */
        fun safeName(fileName: String): String =
            fileName.trim().replace(Regex("[^A-Za-z0-9._-]"), "-").trim('-').ifEmpty { "file" }.takeLast(80)

        fun staffPath(householdId: String, staffId: String, docId: String, fileName: String) =
            "$householdId/staff/$staffId/$docId-${safeName(fileName)}"

        fun assetPath(householdId: String, assetId: String, docId: String, fileName: String) =
            "$householdId/assets/$assetId/$docId-${safeName(fileName)}"

        fun receiptPath(householdId: String, userId: String, expenseId: String, fileName: String) =
            "$householdId/receipts/$userId/$expenseId-${safeName(fileName)}"
    }
}
