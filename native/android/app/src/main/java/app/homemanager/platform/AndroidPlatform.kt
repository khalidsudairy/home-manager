package app.homemanager.platform

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.print.PrintAttributes
import android.provider.Settings
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import app.homemanager.data.model.IsoDate
import app.homemanager.data.settings.Lang
import app.homemanager.ui.platform.MediaPicker
import app.homemanager.ui.platform.PickedBytes
import app.homemanager.ui.platform.PlatformServices
import app.homemanager.ui.platform.QrScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AndroidPlatform(private val context: Context, private val media: MediaFiles) : PlatformServices {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun hijri(date: IsoDate, lang: Lang): String? = HijriFormatter.format(date, lang)

    override fun setLanguage(lang: Lang) = AppLanguage.set(lang)

    override fun stringIn(lang: Lang, id: Int, vararg args: Any): String =
        ReminderWorker.localized(context, lang).getString(id, *args)

    override val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    override fun dynamicColorScheme(dark: Boolean): ColorScheme? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }

    override fun dial(phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' }))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // No phone app (tablet): nothing to do.
        }
    }

    override fun copyText(text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("text", text))
    }

    override fun shareText(fileName: String, mime: String, text: String) = media.share(text.toByteArray(Charsets.UTF_8), mime, fileName)

    override fun openBytes(bytes: ByteArray, mime: String, fileName: String): Boolean = media.open(bytes, mime, fileName)

    override fun scheduleReminders() = ReminderWorker.schedule(context)

    override fun cancelReminders() = ReminderWorker.cancel(context)

    override fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            // No settings screen to open.
        }
    }

    override fun notificationsAllowed(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    @Composable
    override fun rememberMediaPicker(multiple: Boolean, onPicked: (List<PickedBytes>) -> Unit): MediaPicker {
        val activity = LocalContext.current.findActivity()
        val deliver by rememberUpdatedState(onPicked)
        fun readAll(uris: List<Pair<Uri, String>>, pages: Int? = null) {
            if (uris.isEmpty()) return
            io.launch {
                val picked = uris.mapNotNull { (uri, name) -> media.read(uri, name, pages) }
                withContext(Dispatchers.Main) { if (picked.isNotEmpty()) deliver(picked) }
            }
        }
        val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { readAll(listOf(it to "photo.jpg")) }
        }
        val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
            readAll(uris.map { it to "photo.jpg" })
        }
        var cameraUri by remember { mutableStateOf<Uri?>(null) }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val uri = cameraUri
            if (ok && uri != null) readAll(listOf(uri to "photo.jpg"))
        }
        val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { readAll(listOf(it to "document.pdf")) }
        }
        val scan = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
            val pdf = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf ?: return@rememberLauncherForActivityResult
            readAll(listOf(pdf.uri to "scan.pdf"), pdf.pageCount)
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
        return remember(activity, multiple) {
            object : MediaPicker {
                override val canScan: Boolean = activity != null

                override fun pickPhotos() {
                    val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    if (multiple) many.launch(request) else one.launch(request)
                }

                override fun takePhoto() {
                    val uri = media.newCameraUri()
                    cameraUri = uri
                    try {
                        camera.launch(uri)
                    } catch (_: Exception) {
                        one.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }

                override fun pickFile() = file.launch(arrayOf("image/*", "application/pdf"))

                override fun scanDocument() {
                    val host = activity ?: return pickFile()
                    scanner.getStartScanIntent(host)
                        .addOnSuccessListener { sender -> scan.launch(IntentSenderRequest.Builder(sender).build()) }
                        .addOnFailureListener { pickFile() }
                }
            }
        }
    }

    @Composable
    override fun rememberQrScanner(onResult: (String?) -> Unit): QrScanner {
        val ctx = LocalContext.current
        val deliver by rememberUpdatedState(onResult)
        val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val image = try {
                InputImage.fromFilePath(ctx, uri)
            } catch (_: Exception) {
                null
            }
            if (image == null) {
                deliver(null)
                return@rememberLauncherForActivityResult
            }
            val reader = BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())
            reader.process(image)
                .addOnSuccessListener { codes -> deliver(codes.firstNotNullOfOrNull { it.rawValue }) }
                .addOnFailureListener { deliver(null) }
                .addOnCompleteListener { reader.close() }
        }
        return remember(ctx) {
            object : QrScanner {
                override fun scanWithCamera() {
                    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
                    GmsBarcodeScanning.getClient(ctx, options).startScan()
                        .addOnSuccessListener { code -> deliver(code.rawValue) }
                        .addOnFailureListener { deliver(null) }
                    // Cancelled: no callback, nothing to do.
                }

                override fun scanPhoto() = photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
    }

    @Composable
    override fun rememberPrinter(): (jobName: String, html: String) -> Unit {
        val ctx = LocalContext.current
        // The WebView must live until the print dialog has its pages.
        val holder = remember { arrayOfNulls<WebView>(1) }
        return remember(ctx) {
            { jobName: String, html: String ->
                val web = WebView(ctx)
                holder[0] = web
                web.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        val printer = ctx.getSystemService(PrintManager::class.java) ?: return
                        printer.print(jobName, view.createPrintDocumentAdapter(jobName), PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
                    }
                }
                web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        }
    }

    @Composable
    override fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit {
        val deliver by rememberUpdatedState(onResult)
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> deliver(granted) }
        return remember {
            {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else deliver(true)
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
