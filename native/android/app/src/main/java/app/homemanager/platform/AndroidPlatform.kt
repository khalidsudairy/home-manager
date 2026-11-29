package app.homemanager.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.homemanager.data.model.IsoDate
import app.homemanager.data.settings.Lang
import app.homemanager.ui.platform.DocumentPicker
import app.homemanager.ui.platform.PickedFile
import app.homemanager.ui.platform.PlatformServices
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

class AndroidPlatform(private val context: Context, private val files: LocalFiles) : PlatformServices {

    override fun hijri(date: IsoDate, lang: Lang): String? = HijriFormatter.format(date, lang)

    override fun setLanguage(lang: Lang) = AppLanguage.set(lang)

    override val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    override fun dynamicColorScheme(dark: Boolean): ColorScheme? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }

    override fun openFile(localPath: String, mimeType: String?): Boolean = files.open(localPath, mimeType)

    override fun findLocalFile(fileName: String?): String? = files.find(fileName)?.absolutePath

    override fun dial(phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' }))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // No phone app (tablet): nothing to do.
        }
    }

    @Composable
    override fun rememberDocumentPicker(onPicked: (PickedFile) -> Unit): DocumentPicker {
        val activity = LocalContext.current.findActivity()
        val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { files.importUri(it, "photo.jpg") }?.let(onPicked)
        }
        val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { files.importUri(it, "document.pdf") }?.let(onPicked)
        }
        val scan = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
            val pdfResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf ?: return@rememberLauncherForActivityResult
            files.importUri(pdfResult.uri, "scan.pdf", pdfResult.pageCount)?.let(onPicked)
        }
        val scanner = remember {
            GmsDocumentScanning.getClient(
                GmsDocumentScannerOptions.Builder()
                    .setGalleryImportAllowed(true)
                    .setPageLimit(10)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                    .build(),
            )
        }
        return remember(activity) {
            object : DocumentPicker {
                override val canScan: Boolean = activity != null

                override fun scan() {
                    val host = activity ?: return
                    scanner.getStartScanIntent(host)
                        .addOnSuccessListener { sender -> scan.launch(IntentSenderRequest.Builder(sender).build()) }
                        .addOnFailureListener { pdf.launch(arrayOf("application/pdf", "image/*")) }
                }

                override fun pickPhoto() = photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

                override fun pickPdf() = pdf.launch(arrayOf("application/pdf", "image/*"))
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
