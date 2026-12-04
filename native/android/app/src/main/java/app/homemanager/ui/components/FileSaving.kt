package app.homemanager.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.data.model.StoredFile
import app.homemanager.sync.FileStore
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.platform.PickedBytes

/** A saved file, or the message to show (too big for sample-data mode, or the upload failed). */
class SaveOutcome(val file: StoredFile?, val error: String?)

/** Saves picked bytes through [FileStore] and words any failure the way the web app does. */
class FileSaver(private val files: FileStore, private val tooLarge: String, private val failed: String) {
    suspend fun save(picked: PickedBytes, folder: String, name: String): SaveOutcome =
        when (val r = files.save(picked.bytes, picked.mime, folder, name)) {
            is FileStore.SaveResult.Ok -> SaveOutcome(r.file, null)
            FileStore.SaveResult.TooLarge -> SaveOutcome(null, tooLarge)
            is FileStore.SaveResult.Failed -> SaveOutcome(null, failed.replace(SENTINEL, r.message))
        }

    private companion object {
        const val SENTINEL = "\u0000"
    }
}

@Composable
fun rememberFileSaver(): FileSaver {
    val env = LocalAppEnv.current
    val tooLarge = stringResource(R.string.fileTooLarge)
    val failed = stringResource(R.string.uploadFailed, "\u0000")
    return remember(env.files, tooLarge, failed) { FileSaver(env.files, tooLarge, failed) }
}

/** A picked file as a preview-only StoredFile (shown before it is saved). */
fun PickedBytes.preview(): StoredFile = StoredFile(dataUrl = FileStore.dataUrl(bytes, mime), mime = mime, size = size.toDouble())

/** File extension for a stored name: ".pdf", ".jpg"… */
fun PickedBytes.extension(): String = when {
    mime == "application/pdf" -> ".pdf"
    mime.startsWith("image/") -> ".jpg"
    else -> name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
}
