package app.homemanager.ui.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.homemanager.R
import app.homemanager.data.model.DocumentOwner
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.StaffDocument
import app.homemanager.data.model.StoredFile
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.components.AttachFile
import app.homemanager.ui.components.Choice
import app.homemanager.ui.components.ChoiceChips
import app.homemanager.ui.components.DateInput
import app.homemanager.ui.components.DeleteButton
import app.homemanager.ui.components.FormScreen
import app.homemanager.ui.components.RemovedScreen
import app.homemanager.ui.components.GradientButton
import app.homemanager.ui.components.KeyValue
import app.homemanager.ui.components.Note
import app.homemanager.ui.components.StoredImage
import app.homemanager.ui.components.TextInput
import app.homemanager.ui.components.Tone
import app.homemanager.ui.components.rememberFileSaver
import app.homemanager.ui.format.LocalFmt
import app.homemanager.ui.format.docLabel
import app.homemanager.ui.navigation.LocalAppNav
import app.homemanager.ui.platform.PickedBytes
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import app.homemanager.ui.theme.Radius
import kotlinx.coroutines.launch

/** The stored file of a document record (path or on-device data URL). */
fun StaffDocument.file(): StoredFile? =
    if (path != null || dataUrl != null) StoredFile(path = path, dataUrl = dataUrl, mime = mime, size = size) else null

/** Look at a document: details, the photo itself, or open the PDF in a viewer (web documents/[id].tsx). */
@Composable
fun DocumentScreen(documentId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val fmt = LocalFmt.current
    val scope = rememberCoroutineScope()
    val doc = rememberStoreState().data.documents.firstOrNull { it.id == documentId }
    if (doc == null) {
        RemovedScreen(nav::back)
        return
    }
    var failed by remember { mutableStateOf(false) }
    val file = doc.file()
    val isImage = doc.mime.orEmpty().startsWith("image/")
    FormScreen(
        title = doc.name,
        onBack = nav::back,
        footer = if (file != null) {
            {
                GradientButton(stringResource(R.string.openFile), onClick = {
                    scope.launch {
                        val bytes = env.files.bytes(file)
                        val name = doc.fileName ?: "${doc.name}${if (isImage) ".jpg" else ".pdf"}"
                        failed = bytes == null || !env.platform.openBytes(bytes, doc.mime ?: "application/pdf", name)
                    }
                }, icon = Icons.Outlined.Visibility, modifier = Modifier.fillMaxWidth())
            }
        } else {
            null
        },
    ) {
        Column {
            KeyValue(stringResource(R.string.documentType), stringResource(docLabel(doc.type)))
            KeyValue(stringResource(R.string.date), fmt.date(doc.addedOn))
            doc.expiry?.let { KeyValue(stringResource(R.string.expiry), fmt.date(it)) }
            doc.fileName?.let { KeyValue(stringResource(R.string.file), it) }
            doc.pages?.let { KeyValue(stringResource(R.string.pagesCount, fmt.number(it)), "") }
        }
        if (file != null && isImage) {
            StoredImage(
                file,
                Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .clip(RoundedCornerShape(Radius.card))
                    .border(1.dp, HomeTheme.colors.line, RoundedCornerShape(Radius.card))
                    .background(HomeTheme.colors.soft),
                contentScale = ContentScale.Fit,
            )
        }
        if (file == null) Text(stringResource(R.string.noFileAttached), color = HomeTheme.colors.muted)
        if (failed) Note(stringResource(R.string.uploadFailed, ""), tone = Tone.warning)
        DeleteButton(onDelete = {
            scope.launch {
                env.files.delete(file)
                env.staffActions.deleteDocument(doc.id)
                nav.back()
            }
        })
    }
}

/**
 * Add a document with an optional photo or PDF (web documents/new.tsx and staff/[id]/document.tsx).
 * Files go to `staff/<id>`, `assets/<id>`, `propertys/<id>` or `projects/<id>`, as on the web.
 */
@Composable
fun DocumentNewScreen(ownerType: String, ownerId: String) {
    val env = LocalAppEnv.current
    val nav = LocalAppNav.current
    val scope = rememberCoroutineScope()
    val owner = DocumentOwner.entries.firstOrNull { it.name == ownerType } ?: DocumentOwner.asset
    val types = if (owner == DocumentOwner.staff) DocumentType.STAFF else DocumentType.ASSET
    var type by rememberSaveable { mutableStateOf(if (owner == DocumentOwner.staff) DocumentType.passport else DocumentType.warranty) }
    var name by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<PickedBytes?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val saver = rememberFileSaver()
    val picker = env.platform.rememberMediaPicker(multiple = false) { files -> files.firstOrNull()?.let { picked = it } }
    val typeName = stringResource(docLabel(type))
    val invalid = stringResource(R.string.invalidDate)

    fun save() {
        val e = expiry
        if (e != null && !Dates.isValidIsoDate(e)) {
            error = invalid
            return
        }
        val docId = Ids.newId("doc")
        busy = true
        scope.launch {
            val file = picked
            var stored: StoredFile? = null
            if (file != null) {
                val folder = when (owner) {
                    DocumentOwner.staff -> "staff/$ownerId"
                    DocumentOwner.asset -> "assets/$ownerId"
                    else -> "${owner.name}s/$ownerId"
                }
                val out = saver.save(file, folder, "$docId-${file.name}")
                if (out.error != null) {
                    error = out.error
                    busy = false
                    return@launch
                }
                stored = out.file
            }
            env.staffActions.addDocumentFile(owner, ownerId, docId, name.trim().ifEmpty { typeName }, type, e, stored, file?.name, file?.pages)
            busy = false
            nav.back()
        }
    }

    FormScreen(
        title = stringResource(R.string.addDocument),
        onBack = nav::back,
        footer = { GradientButton(stringResource(R.string.saveDocument), onClick = ::save, enabled = !busy, modifier = Modifier.fillMaxWidth()) },
    ) {
        ChoiceChips(stringResource(R.string.documentType), types.map { Choice(it, stringResource(docLabel(it))) }, type) { type = it }
        TextInput(stringResource(R.string.documentName), name, { name = it }, hint = "${stringResource(R.string.optional)} · $typeName")
        DateInput(stringResource(R.string.expiry), expiry, { expiry = it }, optional = true)
        AttachFile(picked, picker) { picked = null }
        error?.let { Note(it, tone = Tone.warning) }
        Note(stringResource(R.string.fileNote))
    }
}
