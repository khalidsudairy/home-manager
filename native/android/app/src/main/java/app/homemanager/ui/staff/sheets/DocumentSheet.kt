package app.homemanager.ui.staff.sheets

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.Staff
import app.homemanager.data.store.Collections
import app.homemanager.data.store.DataSource
import app.homemanager.logic.Ids
import app.homemanager.sync.FileUploader
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.*
import app.homemanager.ui.format.docLabel
import app.homemanager.ui.platform.PickedFile
import app.homemanager.ui.theme.Space
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Uploads outlive the sheet, so they run in their own scope. */
private val uploadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * Add a staff paper: name, type, optional expiry, and a file from the ML Kit document scanner,
 * the Photo Picker or the system file picker. The file is copied into the app; with Supabase it is
 * also uploaded to `household-files/<household>/staff/<staffId>/…` and the path saved on the record.
 */
@Composable
fun DocumentSheet(staff: Staff, onDismiss: () -> Unit) {
    val env = LocalAppEnv.current
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(DocumentType.passport) }
    var expiry by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<PickedFile?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val required = stringResource(R.string.required)
    val typeLabel = stringResource(docLabel(type))
    val picker = env.platform.rememberDocumentPicker { picked -> file = picked }

    FormSheet(
        title = stringResource(R.string.addDocument),
        onDismiss = onDismiss,
        footer = {
            GradientButton(stringResource(R.string.saveDocument), modifier = Modifier.fillMaxWidth(), onClick = {
                val finalName = name.ifBlank { typeLabel }
                if (finalName.isBlank()) {
                    error = required
                    return@GradientButton
                }
                val picked = file
                val docId = Ids.newId("doc")
                env.staffActions.addDocument(
                    staff.id,
                    finalName,
                    type,
                    expiry,
                    picked?.fileName,
                    picked?.pages,
                    id = docId,
                    mime = picked?.mimeType,
                    size = picked?.let { File(it.localPath).length() },
                )
                val state = env.store.state.value
                val householdId = state.householdId
                val uploader = env.uploader
                if (picked != null && uploader != null && state.source == DataSource.remote && householdId != null) {
                    val path = FileUploader.staffPath(householdId, staff.id, docId, picked.fileName)
                    uploadScope.launch {
                        try {
                            uploader.upload(path, File(picked.localPath).readBytes(), picked.mimeType)
                            env.store.modify(Collections.documents, docId) { it.copy(path = path) }
                        } catch (_: Exception) {
                            // Kept on the phone; the record has no path yet, so it can be retried later.
                        }
                    }
                }
                close()
            })
        },
    ) {
        TextInput(stringResource(R.string.documentName), name, { name = it }, error = error, hint = typeLabel)
        ChoiceChips(stringResource(R.string.documentType), DocumentType.STAFF.map { Choice(it, stringResource(docLabel(it))) }, type) { type = it }
        DateInput(stringResource(R.string.expiry), expiry, { expiry = it }, optional = true)
        Text(stringResource(R.string.file), style = MaterialTheme.typography.labelLarge)
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            if (picker.canScan) SecondaryButton(stringResource(R.string.scanDocument), onClick = { picker.scan() }, icon = Icons.Outlined.DocumentScanner, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.choosePhoto), onClick = { picker.pickPhoto() }, icon = Icons.Outlined.Image, modifier = Modifier.fillMaxWidth())
            SecondaryButton(stringResource(R.string.choosePdf), onClick = { picker.pickPdf() }, icon = Icons.Outlined.PictureAsPdf, modifier = Modifier.fillMaxWidth())
        }
        file?.let { Text(stringResource(R.string.fileChosen, it.fileName)) }
        Note(stringResource(R.string.fileNoteAndroid))
    }
}
