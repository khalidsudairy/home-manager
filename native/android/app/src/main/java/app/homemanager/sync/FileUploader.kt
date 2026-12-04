package app.homemanager.sync

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlin.time.Duration.Companion.seconds

/** The private `household-files` bucket (paths in docs/DATA_MODEL.md "Files"). */
class FileUploader(private val client: SupabaseClient) {
    private val bucket get() = client.storage.from(SupabaseFactory.BUCKET)

    suspend fun upload(path: String, bytes: ByteArray, contentType: String?): String {
        bucket.upload(path, bytes) {
            upsert = true
            if (contentType != null) this.contentType = ContentType.parse(contentType)
        }
        return path
    }

    suspend fun delete(path: String) {
        bucket.delete(listOf(path))
    }

    suspend fun signedUrl(path: String, seconds: Long): String = bucket.createSignedUrl(path, seconds.seconds)

    suspend fun download(path: String): ByteArray = bucket.downloadAuthenticated(path)
}
