// Nationalities in English and Arabic, so a nationality typed in either language reads right in both.
// Used by the clearance letter ("of Filipino nationality" / "الجنسية الفلبينية") and to show the country in Arabic.
// Anything not in the list is shown exactly as typed.

type Nationality = {
  /** English country name, e.g. "Philippines". */
  country: string;
  /** English adjective for "of … nationality", e.g. "Filipino". */
  adjective: string;
  /** Arabic country name, e.g. "الفلبين". */
  countryAr: string;
  /** Arabic adjective agreeing with "الجنسية", e.g. "الفلبينية". */
  adjectiveAr: string;
  /** Extra English spellings people type. */
  also?: string[];
};

export const NATIONALITIES: Nationality[] = [
  { country: 'Philippines', adjective: 'Filipino', countryAr: 'الفلبين', adjectiveAr: 'الفلبينية', also: ['Filipina', 'Phillipines', 'Pilipinas'] },
  { country: 'Indonesia', adjective: 'Indonesian', countryAr: 'إندونيسيا', adjectiveAr: 'الإندونيسية' },
  { country: 'India', adjective: 'Indian', countryAr: 'الهند', adjectiveAr: 'الهندية' },
  { country: 'Sri Lanka', adjective: 'Sri Lankan', countryAr: 'سريلانكا', adjectiveAr: 'السريلانكية', also: ['Srilanka', 'Srilankan'] },
  { country: 'Bangladesh', adjective: 'Bangladeshi', countryAr: 'بنغلاديش', adjectiveAr: 'البنغلاديشية' },
  { country: 'Pakistan', adjective: 'Pakistani', countryAr: 'باكستان', adjectiveAr: 'الباكستانية' },
  { country: 'Nepal', adjective: 'Nepali', countryAr: 'نيبال', adjectiveAr: 'النيبالية', also: ['Nepalese'] },
  { country: 'Afghanistan', adjective: 'Afghan', countryAr: 'أفغانستان', adjectiveAr: 'الأفغانية' },
  { country: 'Myanmar', adjective: 'Myanmar', countryAr: 'ميانمار', adjectiveAr: 'الميانمارية', also: ['Burma', 'Burmese'] },
  { country: 'Thailand', adjective: 'Thai', countryAr: 'تايلاند', adjectiveAr: 'التايلاندية' },
  { country: 'Vietnam', adjective: 'Vietnamese', countryAr: 'فيتنام', adjectiveAr: 'الفيتنامية', also: ['Viet Nam'] },
  { country: 'Malaysia', adjective: 'Malaysian', countryAr: 'ماليزيا', adjectiveAr: 'الماليزية' },
  { country: 'Kenya', adjective: 'Kenyan', countryAr: 'كينيا', adjectiveAr: 'الكينية' },
  { country: 'Uganda', adjective: 'Ugandan', countryAr: 'أوغندا', adjectiveAr: 'الأوغندية' },
  { country: 'Ethiopia', adjective: 'Ethiopian', countryAr: 'إثيوبيا', adjectiveAr: 'الإثيوبية' },
  { country: 'Eritrea', adjective: 'Eritrean', countryAr: 'إريتريا', adjectiveAr: 'الإريترية' },
  { country: 'Somalia', adjective: 'Somali', countryAr: 'الصومال', adjectiveAr: 'الصومالية' },
  { country: 'Tanzania', adjective: 'Tanzanian', countryAr: 'تنزانيا', adjectiveAr: 'التنزانية' },
  { country: 'Burundi', adjective: 'Burundian', countryAr: 'بوروندي', adjectiveAr: 'البوروندية' },
  { country: 'Rwanda', adjective: 'Rwandan', countryAr: 'رواندا', adjectiveAr: 'الرواندية' },
  { country: 'Ghana', adjective: 'Ghanaian', countryAr: 'غانا', adjectiveAr: 'الغانية' },
  { country: 'Nigeria', adjective: 'Nigerian', countryAr: 'نيجيريا', adjectiveAr: 'النيجيرية' },
  { country: 'Sierra Leone', adjective: 'Sierra Leonean', countryAr: 'سيراليون', adjectiveAr: 'السيراليونية' },
  { country: 'Liberia', adjective: 'Liberian', countryAr: 'ليبيريا', adjectiveAr: 'الليبيرية' },
  { country: 'Cameroon', adjective: 'Cameroonian', countryAr: 'الكاميرون', adjectiveAr: 'الكاميرونية' },
  { country: 'Chad', adjective: 'Chadian', countryAr: 'تشاد', adjectiveAr: 'التشادية' },
  { country: 'Djibouti', adjective: 'Djiboutian', countryAr: 'جيبوتي', adjectiveAr: 'الجيبوتية' },
  { country: 'Egypt', adjective: 'Egyptian', countryAr: 'مصر', adjectiveAr: 'المصرية' },
  { country: 'Sudan', adjective: 'Sudanese', countryAr: 'السودان', adjectiveAr: 'السودانية' },
  { country: 'Yemen', adjective: 'Yemeni', countryAr: 'اليمن', adjectiveAr: 'اليمنية' },
  { country: 'Jordan', adjective: 'Jordanian', countryAr: 'الأردن', adjectiveAr: 'الأردنية' },
  { country: 'Syria', adjective: 'Syrian', countryAr: 'سوريا', adjectiveAr: 'السورية' },
  { country: 'Lebanon', adjective: 'Lebanese', countryAr: 'لبنان', adjectiveAr: 'اللبنانية' },
  { country: 'Palestine', adjective: 'Palestinian', countryAr: 'فلسطين', adjectiveAr: 'الفلسطينية' },
  { country: 'Iraq', adjective: 'Iraqi', countryAr: 'العراق', adjectiveAr: 'العراقية' },
  { country: 'Morocco', adjective: 'Moroccan', countryAr: 'المغرب', adjectiveAr: 'المغربية' },
  { country: 'Tunisia', adjective: 'Tunisian', countryAr: 'تونس', adjectiveAr: 'التونسية' },
  { country: 'Algeria', adjective: 'Algerian', countryAr: 'الجزائر', adjectiveAr: 'الجزائرية' },
  { country: 'Saudi Arabia', adjective: 'Saudi', countryAr: 'المملكة العربية السعودية', adjectiveAr: 'السعودية', also: ['KSA'] },
  { country: 'United Arab Emirates', adjective: 'Emirati', countryAr: 'الإمارات', adjectiveAr: 'الإماراتية', also: ['UAE'] },
  { country: 'Kuwait', adjective: 'Kuwaiti', countryAr: 'الكويت', adjectiveAr: 'الكويتية' },
  { country: 'Bahrain', adjective: 'Bahraini', countryAr: 'البحرين', adjectiveAr: 'البحرينية' },
  { country: 'Qatar', adjective: 'Qatari', countryAr: 'قطر', adjectiveAr: 'القطرية' },
  { country: 'Oman', adjective: 'Omani', countryAr: 'عمان', adjectiveAr: 'العمانية' },
  { country: 'Turkey', adjective: 'Turkish', countryAr: 'تركيا', adjectiveAr: 'التركية', also: ['Türkiye', 'Turkiye'] },
  { country: 'Iran', adjective: 'Iranian', countryAr: 'إيران', adjectiveAr: 'الإيرانية' },
];

/** Lowercase, no extra spaces, one form of alef, no Arabic diacritics or tatweel. */
export function normalizeName(s: string): string {
  return s
    .trim()
    .toLowerCase()
    .replace(/[ً-ْـ]/g, '')
    .replace(/[أإآ]/g, 'ا')
    .replace(/\s+/g, ' ');
}

const INDEX = new Map<string, Nationality>();
for (const n of NATIONALITIES) {
  const bare = n.adjectiveAr.replace(/^ال/, ''); // فلبينية
  const masculine = bare.replace(/ة$/, ''); // فلبيني
  for (const key of [n.country, n.adjective, ...(n.also ?? []), n.countryAr, n.adjectiveAr, bare, masculine]) {
    INDEX.set(normalizeName(key), n);
  }
}

export function findNationality(value: string | undefined): Nationality | undefined {
  return value ? INDEX.get(normalizeName(value)) : undefined;
}

/** The word for "of … nationality" in a letter: "Filipino" / "الفلبينية". Unknown values come back as typed. */
export function nationalityAdjective(value: string, lang: 'en' | 'ar'): string {
  const n = findNationality(value);
  if (!n) return value;
  return lang === 'ar' ? n.adjectiveAr : n.adjective;
}

/** The country to show in the app: "Philippines" / "الفلبين". Unknown values come back as typed. */
export function nationalityLabel(value: string, lang: 'en' | 'ar'): string {
  const n = findNationality(value);
  if (!n) return value;
  return lang === 'ar' ? n.countryAr : n.country;
}
