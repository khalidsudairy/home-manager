import Foundation

// Port of src/lib/nationalities.ts: nationalities in English and Arabic, so a nationality typed in
// either language reads right in both. Used by the clearance letter ("of Filipino nationality" /
// "الجنسية الفلبينية") and to show the country in Arabic. Anything not in the list is shown as typed.

struct Nationality: Equatable, Sendable {
    /// English country name, e.g. "Philippines".
    var country: String
    /// English adjective for "of … nationality", e.g. "Filipino".
    var adjective: String
    /// Arabic country name, e.g. "الفلبين".
    var countryAr: String
    /// Arabic adjective agreeing with "الجنسية", e.g. "الفلبينية".
    var adjectiveAr: String
    /// Extra English spellings people type.
    var also: [String] = []
}

enum Nationalities {
    /// Same list and order as the web.
    static let all: [Nationality] = [
        Nationality(country: "Philippines", adjective: "Filipino", countryAr: "الفلبين", adjectiveAr: "الفلبينية", also: ["Filipina", "Phillipines", "Pilipinas"]),
        Nationality(country: "Indonesia", adjective: "Indonesian", countryAr: "إندونيسيا", adjectiveAr: "الإندونيسية"),
        Nationality(country: "India", adjective: "Indian", countryAr: "الهند", adjectiveAr: "الهندية"),
        Nationality(country: "Sri Lanka", adjective: "Sri Lankan", countryAr: "سريلانكا", adjectiveAr: "السريلانكية", also: ["Srilanka", "Srilankan"]),
        Nationality(country: "Bangladesh", adjective: "Bangladeshi", countryAr: "بنغلاديش", adjectiveAr: "البنغلاديشية"),
        Nationality(country: "Pakistan", adjective: "Pakistani", countryAr: "باكستان", adjectiveAr: "الباكستانية"),
        Nationality(country: "Nepal", adjective: "Nepali", countryAr: "نيبال", adjectiveAr: "النيبالية", also: ["Nepalese"]),
        Nationality(country: "Afghanistan", adjective: "Afghan", countryAr: "أفغانستان", adjectiveAr: "الأفغانية"),
        Nationality(country: "Myanmar", adjective: "Myanmar", countryAr: "ميانمار", adjectiveAr: "الميانمارية", also: ["Burma", "Burmese"]),
        Nationality(country: "Thailand", adjective: "Thai", countryAr: "تايلاند", adjectiveAr: "التايلاندية"),
        Nationality(country: "Vietnam", adjective: "Vietnamese", countryAr: "فيتنام", adjectiveAr: "الفيتنامية", also: ["Viet Nam"]),
        Nationality(country: "Malaysia", adjective: "Malaysian", countryAr: "ماليزيا", adjectiveAr: "الماليزية"),
        Nationality(country: "Kenya", adjective: "Kenyan", countryAr: "كينيا", adjectiveAr: "الكينية"),
        Nationality(country: "Uganda", adjective: "Ugandan", countryAr: "أوغندا", adjectiveAr: "الأوغندية"),
        Nationality(country: "Ethiopia", adjective: "Ethiopian", countryAr: "إثيوبيا", adjectiveAr: "الإثيوبية"),
        Nationality(country: "Eritrea", adjective: "Eritrean", countryAr: "إريتريا", adjectiveAr: "الإريترية"),
        Nationality(country: "Somalia", adjective: "Somali", countryAr: "الصومال", adjectiveAr: "الصومالية"),
        Nationality(country: "Tanzania", adjective: "Tanzanian", countryAr: "تنزانيا", adjectiveAr: "التنزانية"),
        Nationality(country: "Burundi", adjective: "Burundian", countryAr: "بوروندي", adjectiveAr: "البوروندية"),
        Nationality(country: "Rwanda", adjective: "Rwandan", countryAr: "رواندا", adjectiveAr: "الرواندية"),
        Nationality(country: "Ghana", adjective: "Ghanaian", countryAr: "غانا", adjectiveAr: "الغانية"),
        Nationality(country: "Nigeria", adjective: "Nigerian", countryAr: "نيجيريا", adjectiveAr: "النيجيرية"),
        Nationality(country: "Sierra Leone", adjective: "Sierra Leonean", countryAr: "سيراليون", adjectiveAr: "السيراليونية"),
        Nationality(country: "Liberia", adjective: "Liberian", countryAr: "ليبيريا", adjectiveAr: "الليبيرية"),
        Nationality(country: "Cameroon", adjective: "Cameroonian", countryAr: "الكاميرون", adjectiveAr: "الكاميرونية"),
        Nationality(country: "Chad", adjective: "Chadian", countryAr: "تشاد", adjectiveAr: "التشادية"),
        Nationality(country: "Djibouti", adjective: "Djiboutian", countryAr: "جيبوتي", adjectiveAr: "الجيبوتية"),
        Nationality(country: "Egypt", adjective: "Egyptian", countryAr: "مصر", adjectiveAr: "المصرية"),
        Nationality(country: "Sudan", adjective: "Sudanese", countryAr: "السودان", adjectiveAr: "السودانية"),
        Nationality(country: "Yemen", adjective: "Yemeni", countryAr: "اليمن", adjectiveAr: "اليمنية"),
        Nationality(country: "Jordan", adjective: "Jordanian", countryAr: "الأردن", adjectiveAr: "الأردنية"),
        Nationality(country: "Syria", adjective: "Syrian", countryAr: "سوريا", adjectiveAr: "السورية"),
        Nationality(country: "Lebanon", adjective: "Lebanese", countryAr: "لبنان", adjectiveAr: "اللبنانية"),
        Nationality(country: "Palestine", adjective: "Palestinian", countryAr: "فلسطين", adjectiveAr: "الفلسطينية"),
        Nationality(country: "Iraq", adjective: "Iraqi", countryAr: "العراق", adjectiveAr: "العراقية"),
        Nationality(country: "Morocco", adjective: "Moroccan", countryAr: "المغرب", adjectiveAr: "المغربية"),
        Nationality(country: "Tunisia", adjective: "Tunisian", countryAr: "تونس", adjectiveAr: "التونسية"),
        Nationality(country: "Algeria", adjective: "Algerian", countryAr: "الجزائر", adjectiveAr: "الجزائرية"),
        Nationality(country: "Saudi Arabia", adjective: "Saudi", countryAr: "المملكة العربية السعودية", adjectiveAr: "السعودية", also: ["KSA"]),
        Nationality(country: "United Arab Emirates", adjective: "Emirati", countryAr: "الإمارات", adjectiveAr: "الإماراتية", also: ["UAE"]),
        Nationality(country: "Kuwait", adjective: "Kuwaiti", countryAr: "الكويت", adjectiveAr: "الكويتية"),
        Nationality(country: "Bahrain", adjective: "Bahraini", countryAr: "البحرين", adjectiveAr: "البحرينية"),
        Nationality(country: "Qatar", adjective: "Qatari", countryAr: "قطر", adjectiveAr: "القطرية"),
        Nationality(country: "Oman", adjective: "Omani", countryAr: "عمان", adjectiveAr: "العمانية"),
        Nationality(country: "Turkey", adjective: "Turkish", countryAr: "تركيا", adjectiveAr: "التركية", also: ["Türkiye", "Turkiye"]),
        Nationality(country: "Iran", adjective: "Iranian", countryAr: "إيران", adjectiveAr: "الإيرانية"),
    ]

    /// `normalizeName`: lowercase, no extra spaces, one form of alef, no Arabic diacritics
    /// (U+064B–U+0652) or tatweel (U+0640).
    static func normalize(_ text: String) -> String {
        var out = String.UnicodeScalarView()
        for scalar in text.trimmingCharacters(in: .whitespacesAndNewlines).lowercased().unicodeScalars {
            switch scalar.value {
            case 0x064B...0x0652, 0x0640: continue
            case 0x0623, 0x0625, 0x0622: out.append("\u{0627}")
            default: out.append(scalar)
            }
        }
        // Runs of whitespace become one space (after trimming, as the web does).
        var collapsed = ""
        var lastWasSpace = false
        for character in String(out) {
            if character.isWhitespace {
                if !lastWasSpace { collapsed.append(" ") }
                lastWasSpace = true
            } else {
                collapsed.append(character)
                lastWasSpace = false
            }
        }
        return collapsed
    }

    /// Every spelling → its nationality. Built in list order; a later entry wins, like the web's Map.
    private static let index: [String: Nationality] = {
        var map: [String: Nationality] = [:]
        for n in all {
            let bare = n.adjectiveAr.hasPrefix("ال") ? String(n.adjectiveAr.dropFirst(2)) : n.adjectiveAr // فلبينية
            let masculine = bare.hasSuffix("ة") ? String(bare.dropLast()) : bare // فلبيني
            for key in [n.country, n.adjective] + n.also + [n.countryAr, n.adjectiveAr, bare, masculine] {
                map[normalize(key)] = n
            }
        }
        return map
    }()

    static func find(_ value: String?) -> Nationality? {
        guard let value, !value.isEmpty else { return nil }
        return index[normalize(value)]
    }

    /// The word for "of … nationality" in a letter: "Filipino" / "الفلبينية". Unknown values come back as typed.
    static func adjective(_ value: String, lang: AppLanguage) -> String {
        guard let n = find(value) else { return value }
        return lang == .ar ? n.adjectiveAr : n.adjective
    }

    /// The country to show in the app: "Philippines" / "الفلبين". Unknown values come back as typed.
    static func label(_ value: String, lang: AppLanguage) -> String {
        guard let n = find(value) else { return value }
        return lang == .ar ? n.countryAr : n.country
    }
}
