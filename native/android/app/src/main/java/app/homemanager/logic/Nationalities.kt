package app.homemanager.logic

import java.util.Locale

/**
 * Nationalities in English and Arabic (port of src/lib/nationalities.ts), so a nationality typed in
 * either language reads right in both: "of Filipino nationality" / "الجنسية الفلبينية" in the
 * clearance letter, and the country in the app's language on the staff profile. Anything not in the
 * list is shown exactly as typed.
 */
object Nationalities {
    data class Nationality(
        /** English country name, e.g. "Philippines". */
        val country: String,
        /** English adjective for "of … nationality", e.g. "Filipino". */
        val adjective: String,
        /** Arabic country name, e.g. "الفلبين". */
        val countryAr: String,
        /** Arabic adjective agreeing with "الجنسية", e.g. "الفلبينية". */
        val adjectiveAr: String,
        /** Extra English spellings people type. */
        val also: List<String> = emptyList(),
    )

    val ALL: List<Nationality> = listOf(
        Nationality("Philippines", "Filipino", "الفلبين", "الفلبينية", also = listOf("Filipina", "Phillipines", "Pilipinas")),
        Nationality("Indonesia", "Indonesian", "إندونيسيا", "الإندونيسية"),
        Nationality("India", "Indian", "الهند", "الهندية"),
        Nationality("Sri Lanka", "Sri Lankan", "سريلانكا", "السريلانكية", also = listOf("Srilanka", "Srilankan")),
        Nationality("Bangladesh", "Bangladeshi", "بنغلاديش", "البنغلاديشية"),
        Nationality("Pakistan", "Pakistani", "باكستان", "الباكستانية"),
        Nationality("Nepal", "Nepali", "نيبال", "النيبالية", also = listOf("Nepalese")),
        Nationality("Afghanistan", "Afghan", "أفغانستان", "الأفغانية"),
        Nationality("Myanmar", "Myanmar", "ميانمار", "الميانمارية", also = listOf("Burma", "Burmese")),
        Nationality("Thailand", "Thai", "تايلاند", "التايلاندية"),
        Nationality("Vietnam", "Vietnamese", "فيتنام", "الفيتنامية", also = listOf("Viet Nam")),
        Nationality("Malaysia", "Malaysian", "ماليزيا", "الماليزية"),
        Nationality("Kenya", "Kenyan", "كينيا", "الكينية"),
        Nationality("Uganda", "Ugandan", "أوغندا", "الأوغندية"),
        Nationality("Ethiopia", "Ethiopian", "إثيوبيا", "الإثيوبية"),
        Nationality("Eritrea", "Eritrean", "إريتريا", "الإريترية"),
        Nationality("Somalia", "Somali", "الصومال", "الصومالية"),
        Nationality("Tanzania", "Tanzanian", "تنزانيا", "التنزانية"),
        Nationality("Burundi", "Burundian", "بوروندي", "البوروندية"),
        Nationality("Rwanda", "Rwandan", "رواندا", "الرواندية"),
        Nationality("Ghana", "Ghanaian", "غانا", "الغانية"),
        Nationality("Nigeria", "Nigerian", "نيجيريا", "النيجيرية"),
        Nationality("Sierra Leone", "Sierra Leonean", "سيراليون", "السيراليونية"),
        Nationality("Liberia", "Liberian", "ليبيريا", "الليبيرية"),
        Nationality("Cameroon", "Cameroonian", "الكاميرون", "الكاميرونية"),
        Nationality("Chad", "Chadian", "تشاد", "التشادية"),
        Nationality("Djibouti", "Djiboutian", "جيبوتي", "الجيبوتية"),
        Nationality("Egypt", "Egyptian", "مصر", "المصرية"),
        Nationality("Sudan", "Sudanese", "السودان", "السودانية"),
        Nationality("Yemen", "Yemeni", "اليمن", "اليمنية"),
        Nationality("Jordan", "Jordanian", "الأردن", "الأردنية"),
        Nationality("Syria", "Syrian", "سوريا", "السورية"),
        Nationality("Lebanon", "Lebanese", "لبنان", "اللبنانية"),
        Nationality("Palestine", "Palestinian", "فلسطين", "الفلسطينية"),
        Nationality("Iraq", "Iraqi", "العراق", "العراقية"),
        Nationality("Morocco", "Moroccan", "المغرب", "المغربية"),
        Nationality("Tunisia", "Tunisian", "تونس", "التونسية"),
        Nationality("Algeria", "Algerian", "الجزائر", "الجزائرية"),
        Nationality("Saudi Arabia", "Saudi", "المملكة العربية السعودية", "السعودية", also = listOf("KSA")),
        Nationality("United Arab Emirates", "Emirati", "الإمارات", "الإماراتية", also = listOf("UAE")),
        Nationality("Kuwait", "Kuwaiti", "الكويت", "الكويتية"),
        Nationality("Bahrain", "Bahraini", "البحرين", "البحرينية"),
        Nationality("Qatar", "Qatari", "قطر", "القطرية"),
        Nationality("Oman", "Omani", "عمان", "العمانية"),
        Nationality("Turkey", "Turkish", "تركيا", "التركية", also = listOf("Türkiye", "Turkiye")),
        Nationality("Iran", "Iranian", "إيران", "الإيرانية"),
    )

    private val DIACRITICS = Regex("[\u064B-\u0652\u0640]")
    private val ALEF = Regex("[\u0623\u0625\u0622]")
    private val SPACES = Regex("(?U)\\s+")

    /** Lowercase, no extra spaces, one form of alef, no Arabic diacritics or tatweel (web normalizeName). */
    fun normalizeName(s: String): String = s
        .trim()
        .lowercase(Locale.ROOT)
        .replace(DIACRITICS, "")
        .replace(ALEF, "\u0627")
        .replace(SPACES, " ")

    private val INDEX: Map<String, Nationality> = LinkedHashMap<String, Nationality>().apply {
        for (n in ALL) {
            val bare = n.adjectiveAr.removePrefix("\u0627\u0644") // فلبينية
            val masculine = bare.removeSuffix("\u0629") // فلبيني
            for (key in listOf(n.country, n.adjective) + n.also + listOf(n.countryAr, n.adjectiveAr, bare, masculine)) {
                put(normalizeName(key), n)
            }
        }
    }

    fun find(value: String?): Nationality? = if (value.isNullOrEmpty()) null else INDEX[normalizeName(value)]

    /** The word for "of … nationality" in a letter: "Filipino" / "الفلبينية". Unknown values come back as typed. */
    fun adjective(value: String, arabic: Boolean): String {
        val n = find(value) ?: return value
        return if (arabic) n.adjectiveAr else n.adjective
    }

    /** The country to show in the app: "Philippines" / "الفلبين". Unknown values come back as typed. */
    fun label(value: String, arabic: Boolean): String {
        val n = find(value) ?: return value
        return if (arabic) n.countryAr else n.country
    }
}
