package app.homemanager.platform

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import app.homemanager.data.settings.Lang

/**
 * Per-app language through AppCompat: on Android 13+ this is the system per-app language
 * (also changeable in system Settings), on older versions AppCompat stores it itself
 * (AppLocalesMetadataHolderService in the manifest). The activity is recreated, which also flips
 * the layout direction for Arabic.
 */
object AppLanguage {
    fun current(): Lang {
        val locales = AppCompatDelegate.getApplicationLocales()
        val tag = if (locales.isEmpty) java.util.Locale.getDefault().language else locales[0]?.language
        return if (tag == "ar") Lang.ar else Lang.en
    }

    fun set(lang: Lang) {
        if (current() == lang && !AppCompatDelegate.getApplicationLocales().isEmpty) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang.name))
    }
}
