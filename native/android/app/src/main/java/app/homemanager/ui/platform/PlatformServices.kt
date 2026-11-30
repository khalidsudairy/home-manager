package app.homemanager.ui.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import app.homemanager.data.model.IsoDate
import app.homemanager.data.settings.Lang

/** A file the person picked, scanned or photographed, read into memory. Photos are JPEGs of at most 1600 px. */
class PickedBytes(val name: String, val mime: String, val bytes: ByteArray, val pages: Int? = null) {
    val size: Int get() = bytes.size
    val isImage: Boolean get() = mime.startsWith("image/")
}

/** Photo Picker, camera, document picker and (where available) the ML Kit document scanner. */
interface MediaPicker {
    val canScan: Boolean
    fun pickPhotos()
    fun takePhoto()
    /** A photo or a PDF. */
    fun pickFile()
    fun scanDocument()
}

/** Reads a Saudi e-invoice QR: from the camera (Google code scanner) or from a photo (ML Kit). */
interface QrScanner {
    fun scanWithCamera()
    fun scanPhoto()
}

/** What the screens need from Android. Implemented in app.homemanager.platform.AndroidPlatform. */
interface PlatformServices {
    fun hijri(date: IsoDate, lang: Lang): String?
    fun setLanguage(lang: Lang)
    /** A string in a given language, whatever the app's language (the bilingual clearance letter). */
    fun stringIn(lang: Lang, id: Int, vararg args: Any): String
    val supportsDynamicColor: Boolean
    fun dynamicColorScheme(dark: Boolean): ColorScheme?
    fun dial(phone: String)
    fun copyText(text: String)
    /** Shares a text file (CSV export). */
    fun shareText(fileName: String, mime: String, text: String)
    /** Opens a file in another app (PDFs). Returns false when no app can open it. */
    fun openBytes(bytes: ByteArray, mime: String, fileName: String): Boolean
    /** Queues the 9:00 reminder check (notifications). */
    fun scheduleReminders()
    /** Stops the reminders and clears the last one. */
    fun cancelReminders()
    /** The system page for this app's notifications (after the permission was refused). */
    fun openNotificationSettings()
    /** False when notifications for this app are turned off in system settings. */
    fun notificationsAllowed(): Boolean

    @Composable
    fun rememberMediaPicker(multiple: Boolean = false, onPicked: (List<PickedBytes>) -> Unit): MediaPicker

    @Composable
    fun rememberQrScanner(onResult: (String?) -> Unit): QrScanner

    /** The system print dialog for an HTML page (it can also save a PDF). */
    @Composable
    fun rememberPrinter(): (jobName: String, html: String) -> Unit

    /** Asks for the notification permission (Android 13+); below 13 it is granted. */
    @Composable
    fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit
}
