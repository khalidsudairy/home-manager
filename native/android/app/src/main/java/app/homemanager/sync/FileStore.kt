package app.homemanager.sync

import app.homemanager.data.model.StoredFile
import kotlinx.coroutines.CancellationException
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Saving and showing photos and documents (port of src/sync/files.ts).
 * Connected account: upload to `household-files/<householdId>/<folder>/<name>` and keep only the
 * path; show it through a signed URL that lasts an hour. Sample-data mode: keep a copy of files up
 * to 2 MB on the device as a `data:` URL, which is never synced (SyncService strips it).
 */
class FileStore(
    private val uploader: FileUploader?,
    /** Household id when signed in to Supabase, else null (sample data). */
    private val cloudHousehold: () -> String?,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    sealed interface SaveResult {
        data class Ok(val file: StoredFile) : SaveResult
        data object TooLarge : SaveResult
        data class Failed(val message: String) : SaveResult
    }

    val isCloud: Boolean get() = uploader != null && cloudHousehold() != null

    /** Stores [bytes]. [folder] is the part after the household id, e.g. `assets/<assetId>`. */
    suspend fun save(bytes: ByteArray, mime: String, folder: String, name: String): SaveResult {
        val householdId = cloudHousehold()
        if (uploader != null && householdId != null) {
            val path = "$householdId/$folder/${safeName(name)}"
            return try {
                uploader.upload(path, bytes, mime)
                SaveResult.Ok(StoredFile(path = path, mime = mime, size = bytes.size.toDouble()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveResult.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
        if (bytes.size > LOCAL_LIMIT_BYTES) return SaveResult.TooLarge
        return SaveResult.Ok(StoredFile(dataUrl = dataUrl(bytes, mime), mime = mime, size = bytes.size.toDouble()))
    }

    suspend fun delete(file: StoredFile?) {
        val path = file?.path ?: return
        try {
            uploader?.delete(path)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The record goes either way; a leftover file is harmless.
        }
    }

    private data class Signed(val url: String, val expires: Long)

    private val signed = ConcurrentHashMap<String, Signed>()

    /** Where to show a stored file: its data URL, or a signed URL (cached until a minute before it ends). */
    suspend fun url(file: StoredFile?): String? {
        if (file == null) return null
        file.dataUrl?.let { return it }
        val path = file.path ?: return null
        signed[path]?.takeIf { it.expires > now() + 60_000 }?.let { return it.url }
        val up = uploader ?: return null
        return try {
            val url = up.signedUrl(path, SIGNED_SECONDS)
            signed[path] = Signed(url, now() + SIGNED_SECONDS * 1000)
            url
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** The file's bytes: decoded from the data URL, or downloaded (for opening a PDF in a viewer). */
    suspend fun bytes(file: StoredFile?): ByteArray? {
        if (file == null) return null
        file.dataUrl?.let { return decodeDataUrl(it) }
        val path = file.path ?: return null
        return try {
            uploader?.download(path)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        /** Sample-data mode keeps files under this size, like the web app. */
        const val LOCAL_LIMIT_BYTES = 2_000_000
        const val SIGNED_SECONDS = 3600L

        /** Same as the web: anything but letters, digits, `_`, `.`, `-` becomes `_`; at most 80 characters. */
        fun safeName(name: String): String = name.replace(Regex("[^A-Za-z0-9_.\\-]+"), "_").takeLast(80)

        fun dataUrl(bytes: ByteArray, mime: String): String = "data:$mime;base64," + Base64.getEncoder().encodeToString(bytes)

        fun decodeDataUrl(dataUrl: String): ByteArray? = try {
            Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1))
        } catch (_: IllegalArgumentException) {
            null
        }

        fun hasFile(file: StoredFile?): Boolean = file != null && (file.path != null || file.dataUrl != null)
    }
}
