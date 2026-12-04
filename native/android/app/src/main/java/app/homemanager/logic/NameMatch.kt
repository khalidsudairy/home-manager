package app.homemanager.logic

/**
 * Port of src/lib/match.ts. Offline name matching: "tomatos" → "Tomatoes", "panda supermarkt" → "Panda".
 * The server-side auto-correct fixes spelling; this keeps lists free of near-duplicates even offline.
 */
object NameMatch {
    private val ARABIC_DIACRITICS = Regex("[ً-ٰٟ]")
    private val ALEF = Regex("[إأآا]")
    private val NOT_LETTER = Regex("(?U)[^\\p{L}\\p{N}\\s]")
    private val SPACES = Regex("(?U)\\s+")

    fun normalize(text: String): String = text
        .lowercase()
        .replace(ARABIC_DIACRITICS, "")
        .replace(ALEF, "ا")
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .replace(NOT_LETTER, " ")
        .replace(SPACES, " ")
        .trim()

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /** 0..1, where 1 is identical after normalizing. */
    fun similarity(a: String, b: String): Double {
        val x = normalize(a)
        val y = normalize(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val longest = maxOf(x.length, y.length)
        return 1 - levenshtein(x, y).toDouble() / longest
    }

    data class Match<T>(val item: T, val score: Double)

    /**
     * The closest known name. Also matches when the typed text starts or ends with the known name
     * ("panda supermarket" → "Panda"). Null when nothing is close enough.
     */
    fun <T> bestMatch(text: String, items: List<T>, names: (T) -> List<String>, threshold: Double = 0.75): Match<T>? {
        val typed = normalize(text)
        if (typed.isEmpty()) return null
        var best: Match<T>? = null
        for (item in items) {
            for (name in names(item)) {
                val n = normalize(name)
                if (n.isEmpty()) continue
                var score = similarity(typed, n)
                if (score < threshold && n.length >= 4 && (typed.startsWith("$n ") || typed.endsWith(" $n"))) score = 0.9
                // Plurals and small typos on short words: compare the first word too.
                val words = typed.split(" ")
                if (score < threshold && words.size > 1 && n.split(" ").size == 1) {
                    score = maxOf(score, similarity(words[0], n) * 0.95)
                }
                val current = best
                if (current == null || score > current.score) best = Match(item, score)
            }
        }
        return best?.takeIf { it.score >= threshold }
    }
}
