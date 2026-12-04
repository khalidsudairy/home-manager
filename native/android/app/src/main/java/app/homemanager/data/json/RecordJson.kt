package app.homemanager.data.json

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** JSON settings for records: camelCase as declared, missing optionals stay missing, extra fields are ignored on read. */
val AppJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

object RecordJson {
    fun <T> encode(serializer: KSerializer<T>, value: T): JsonObject =
        AppJson.encodeToJsonElement(serializer, value).jsonObject

    /** Decodes a record, or null when it can't be read (for example an enum value from a newer app). */
    fun <T> decodeOrNull(serializer: KSerializer<T>, data: JsonObject): T? =
        try {
            AppJson.decodeFromJsonElement(serializer, data)
        } catch (_: IllegalArgumentException) {
            null
        }

    /**
     * Merges a freshly encoded object over the stored JSON so fields this app doesn't know survive
     * (docs/DATA_MODEL.md: "Unknown fields must be kept").
     *
     * - Keys not declared in [descriptor] are kept from [raw].
     * - Declared keys come from [encoded]; a declared key missing there was cleared and is dropped.
     * - Nested objects merge the same way; lists of objects with an `id` merge item by item.
     */
    fun mergePreservingUnknown(raw: JsonObject?, encoded: JsonObject, descriptor: SerialDescriptor): JsonObject {
        if (raw == null) return encoded
        val known = HashSet<String>()
        for (i in 0 until descriptor.elementsCount) known.add(descriptor.getElementName(i))
        val out = LinkedHashMap<String, JsonElement>()
        for ((key, value) in raw) if (key !in known) out[key] = value
        for (i in 0 until descriptor.elementsCount) {
            val name = descriptor.getElementName(i)
            val newValue = encoded[name] ?: continue
            out[name] = mergeElement(raw[name], newValue, descriptor.getElementDescriptor(i))
        }
        return JsonObject(out)
    }

    private fun mergeElement(old: JsonElement?, new: JsonElement, descriptor: SerialDescriptor): JsonElement {
        if (old == null) return new
        return when {
            old is JsonObject && new is JsonObject && descriptor.kind == StructureKind.CLASS ->
                mergePreservingUnknown(old, new, descriptor)
            old is JsonArray && new is JsonArray && descriptor.kind == StructureKind.LIST ->
                mergeList(old, new, descriptor.getElementDescriptor(0))
            else -> new
        }
    }

    private fun mergeList(old: JsonArray, new: JsonArray, itemDescriptor: SerialDescriptor): JsonArray {
        if (itemDescriptor.kind != StructureKind.CLASS) return new
        val hasId = (0 until itemDescriptor.elementsCount).any { itemDescriptor.getElementName(it) == "id" }
        if (!hasId) return new
        val oldById = old.filterIsInstance<JsonObject>().associateBy { it["id"] }
        return JsonArray(
            new.map { item ->
                val previous = (item as? JsonObject)?.let { oldById[it["id"]] }
                if (item is JsonObject && previous != null) mergePreservingUnknown(previous, item, itemDescriptor) else item
            },
        )
    }
}
