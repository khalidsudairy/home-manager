package app.homemanager.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import app.homemanager.ui.platform.PickedFile
import java.io.File

/** Copies picked or scanned files into private storage (`files/documents/…`) and opens them later. */
class LocalFiles(private val context: Context) {
    private val root = File(context.filesDir, "documents")

    /** Copies [uri] into the app. Returns null if it can't be read. */
    fun importUri(uri: Uri, fallbackName: String, pages: Int? = null): PickedFile? {
        val resolver = context.contentResolver
        val name = displayName(uri) ?: fallbackName
        val mime = resolver.getType(uri)
        val folder = File(root, System.currentTimeMillis().toString(36)).apply { mkdirs() }
        val target = File(folder, name.replace(Regex("[\\\\/:*?\"<>|]"), "_"))
        return try {
            resolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return null
            PickedFile(target.absolutePath, target.name, mime, pages)
        } catch (_: Exception) {
            null
        }
    }

    fun open(localPath: String, mimeType: String?): Boolean {
        val file = File(localPath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeType ?: context.contentResolver.getType(uri) ?: "*/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    /** Finds a file saved for a document id (files are kept as `documents/<folder>/<name>`). */
    fun find(fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        return root.listFiles()?.asSequence()?.mapNotNull { dir -> File(dir, fileName).takeIf { it.exists() } }?.firstOrNull()
    }

    private fun displayName(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}
