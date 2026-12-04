package app.homemanager.platform

import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import app.homemanager.data.model.IsoDate
import app.homemanager.data.settings.Lang
import app.homemanager.logic.Dates
import java.time.ZoneOffset
import java.time.chrono.HijrahDate
import java.util.Date

/**
 * Hijri (Umm al-Qura) date under the iqama expiry, with Latin digits in both languages.
 * Uses ICU (Android 7+); falls back to java.time's Hijrah calendar with our own month names.
 */
object HijriFormatter {
    private val MONTHS_EN = listOf(
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
        "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah",
    )
    private val MONTHS_AR = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )

    fun format(iso: IsoDate, lang: Lang): String? {
        val date = Dates.parseIsoDate(iso)
        // Noon UTC keeps the day stable in every time zone.
        val millis = date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        return try {
            val locale = ULocale(if (lang == Lang.ar) "ar_SA@calendar=islamic-umalqura;numbers=latn" else "en@calendar=islamic-umalqura")
            val fmt = SimpleDateFormat("d MMMM y", locale)
            fmt.timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
            val text = fmt.format(Date(millis))
            if (lang == Lang.ar) text else "$text AH"
        } catch (_: Exception) {
            fallback(date, lang)
        }
    }

    private fun fallback(date: java.time.LocalDate, lang: Lang): String? = try {
        val h = HijrahDate.from(date)
        val day = h.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
        val month = h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
        val year = h.get(java.time.temporal.ChronoField.YEAR)
        val names = if (lang == Lang.ar) MONTHS_AR else MONTHS_EN
        if (lang == Lang.ar) "$day ${names[month - 1]} $year هـ" else "$day ${names[month - 1]} $year AH"
    } catch (_: Exception) {
        null
    }
}
