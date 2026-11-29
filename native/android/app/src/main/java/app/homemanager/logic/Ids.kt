package app.homemanager.logic

import kotlin.random.Random

/** Client-generated ids, `<prefix>-<time36>-<random6>` as in docs/DATA_MODEL.md. */
object Ids {
    private const val ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz"

    fun newId(prefix: String, nowMillis: Long = System.currentTimeMillis(), random: Random = Random.Default): String {
        val rand = buildString { repeat(6) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }
        return "$prefix-${nowMillis.toString(36)}-$rand"
    }
}
