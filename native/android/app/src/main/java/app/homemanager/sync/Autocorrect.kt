package app.homemanager.sync

import app.homemanager.data.json.AppJson
import app.homemanager.logic.NameMatch
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Spelling fix and matching to known names (port of src/sync/autocorrect.ts).
 * 1. Offline: match to an existing name ("tomatos" → "Tomatoes") so lists don't fill with near-duplicates.
 * 2. Online (account connected and an API key set on the server): the `autocorrect` function fixes spelling.
 * The original is always returned too, so screens can show "Corrected from: …".
 */
class Autocorrect(private val client: SupabaseClient?, private val isCloud: () -> Boolean) {
    data class Corrected(val text: String, val original: String? = null, val matchedName: String? = null)

    suspend fun correct(text: String, known: List<String> = emptyList()): Corrected {
        val typed = text.trim()
        if (typed.isEmpty()) return Corrected(typed)
        val local = NameMatch.bestMatch(typed, known, { listOf(it) })
        if (local != null && local.item != typed) return Corrected(local.item, typed, local.item)
        if (local != null) return Corrected(typed)
        val db = client
        if (db == null || !isCloud()) return Corrected(typed)
        return try {
            val response = db.functions.invoke(
                "autocorrect",
                body = buildJsonObject {
                    put("text", typed)
                    putJsonArray("known") { known.take(200).forEach { add(JsonPrimitive(it)) } }
                },
            )
            val json = AppJson.parseToJsonElement(response.bodyAsText()).jsonObject
            val matched = (json["matched"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val out = matched ?: json["text"]?.jsonPrimitive?.content ?: typed
            if (out != typed) Corrected(out, typed, matched) else Corrected(typed)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Corrected(typed)
        }
    }
}
