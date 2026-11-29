package app.homemanager.ui.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import app.homemanager.data.model.IsoDate
import app.homemanager.data.settings.Lang

/** A file copied into the app's private storage. */
data class PickedFile(val localPath: String, val fileName: String, val mimeType: String?, val pages: Int?)

/** Photo Picker, document picker and (where available) the ML Kit document scanner. */
interface DocumentPicker {
    val canScan: Boolean
    fun scan()
    fun pickPhoto()
    fun pickPdf()
}

/** What the screens need from Android. Implemented in app.homemanager.platform.AndroidPlatform. */
interface PlatformServices {
    fun hijri(date: IsoDate, lang: Lang): String?
    fun setLanguage(lang: Lang)
    val supportsDynamicColor: Boolean
    fun dynamicColorScheme(dark: Boolean): ColorScheme?
    fun openFile(localPath: String, mimeType: String?): Boolean
    /** Local copy of a saved document, if this phone has it. */
    fun findLocalFile(fileName: String?): String?
    fun dial(phone: String)

    @Composable
    fun rememberDocumentPicker(onPicked: (PickedFile) -> Unit): DocumentPicker
}
