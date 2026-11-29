package app.homemanager.logic

/** Typed-amount parsing shared by every form (port of `parseAmount` in components/status.ts). */
object Amounts {
    private val NUMBER = Regex("""^\d+(\.\d+)?$""")
    private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"
    private const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

    /** "2,500" → 2500.0; Arabic-Indic digits are accepted. Returns null for anything else. */
    fun parse(value: String): Double? {
        val cleaned = buildString {
            for (ch in value) {
                when {
                    ch == ',' || ch == '٬' || ch.isWhitespace() -> Unit
                    ch == '٫' -> append('.')
                    ARABIC_DIGITS.indexOf(ch) >= 0 -> append(ARABIC_DIGITS.indexOf(ch))
                    PERSIAN_DIGITS.indexOf(ch) >= 0 -> append(PERSIAN_DIGITS.indexOf(ch))
                    else -> append(ch)
                }
            }
        }
        if (!NUMBER.matches(cleaned)) return null
        return cleaned.toDoubleOrNull()
    }

    /** Parsed amount above zero, or null. */
    fun parsePositive(value: String): Double? = parse(value)?.takeIf { it > 0 }
}
