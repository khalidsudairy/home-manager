package app.homemanager.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs

// Shared aliases. The JSON contract (docs/DATA_MODEL.md) keeps dates as plain strings:
// 'YYYY-MM-DD' for dates and 'YYYY-MM' for months. Money is SAR as a JSON number.

typealias Id = String
typealias IsoDate = String
typealias MonthKey = String

/**
 * A JSON number. Whole values are written without ".0" (2500, not 2500.0) so the JSON
 * matches what the web app writes.
 */
object CleanNumberSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("app.homemanager.CleanNumber", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: Double) {
        if (encoder is JsonEncoder && value % 1.0 == 0.0 && abs(value) < 1e15) {
            encoder.encodeJsonElement(JsonPrimitive(value.toLong()))
        } else {
            encoder.encodeDouble(value)
        }
    }

    override fun deserialize(decoder: Decoder): Double = decoder.decodeDouble()
}

/** Money in SAR. */
typealias Sar = @Serializable(with = CleanNumberSerializer::class) Double

/** Any other number that may have decimals (km, quantities, ratings). */
typealias Num = @Serializable(with = CleanNumberSerializer::class) Double

/**
 * A stored file or photo. With an account the file is in Supabase storage at [path] (bucket
 * `household-files`); [dataUrl] is the web app's sample-mode copy and is never synced or written here.
 */
@Serializable
data class StoredFile(
    val path: String? = null,
    val dataUrl: String? = null,
    val mime: String? = null,
    val size: Num? = null,
)
