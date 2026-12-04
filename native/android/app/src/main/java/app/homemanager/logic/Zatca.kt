package app.homemanager.logic

import app.homemanager.data.model.ReceiptQR

/**
 * Port of src/lib/zatca.ts. Saudi e-invoices (ZATCA) carry a QR code: base64 of TLV fields.
 * Tag 1 seller name, 2 VAT number, 3 timestamp, 4 invoice total (with VAT), 5 VAT total.
 * Phase 2 invoices add more tags (hash, signature, key), which are ignored.
 */
object Zatca {
    private const val B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val NOT_B64 = Regex("[^A-Za-z0-9+/]")

    fun base64ToBytes(input: String): ByteArray? {
        val clean = input.trim().replace(Regex("\\s+"), "").replace('-', '+').replace('_', '/').trimEnd('=')
        if (clean.isEmpty() || NOT_B64.containsMatchIn(clean)) return null
        val out = ArrayList<Byte>()
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            buffer = (buffer shl 6) or B64.indexOf(ch)
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.add(((buffer shr bits) and 0xff).toByte())
            }
        }
        return out.toByteArray()
    }

    fun utf8Decode(bytes: ByteArray): String {
        fun at(i: Int) = if (i < bytes.size) bytes[i].toInt() and 0xff else 0
        val out = StringBuilder()
        var i = 0
        while (i < bytes.size) {
            val b = at(i++)
            when {
                b < 0x80 -> out.append(b.toChar())
                b in 0xc0 until 0xe0 -> out.append((((b and 0x1f) shl 6) or (at(i++) and 0x3f)).toChar())
                b in 0xe0 until 0xf0 -> {
                    val c = ((b and 0x0f) shl 12) or ((at(i++) and 0x3f) shl 6) or (at(i++) and 0x3f)
                    out.append(c.toChar())
                }
                else -> {
                    val cp = ((b and 0x07) shl 18) or ((at(i++) and 0x3f) shl 12) or ((at(i++) and 0x3f) shl 6) or (at(i++) and 0x3f)
                    out.appendCodePoint(cp)
                }
            }
        }
        return out.toString()
    }

    fun utf8Encode(text: String): List<Int> {
        val out = ArrayList<Int>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            when {
                cp < 0x80 -> out.add(cp)
                cp < 0x800 -> out.addAll(listOf(0xc0 or (cp shr 6), 0x80 or (cp and 0x3f)))
                cp < 0x10000 -> out.addAll(listOf(0xe0 or (cp shr 12), 0x80 or ((cp shr 6) and 0x3f), 0x80 or (cp and 0x3f)))
                else -> out.addAll(listOf(0xf0 or (cp shr 18), 0x80 or ((cp shr 12) and 0x3f), 0x80 or ((cp shr 6) and 0x3f), 0x80 or (cp and 0x3f)))
            }
        }
        return out
    }

    fun bytesToBase64(bytes: List<Int>): String {
        val out = StringBuilder()
        var i = 0
        while (i < bytes.size) {
            val a = bytes[i]
            val b = bytes.getOrElse(i + 1) { 0 }
            val c = bytes.getOrElse(i + 2) { 0 }
            val n = (a shl 16) or (b shl 8) or c
            out.append(B64[(n shr 18) and 63]).append(B64[(n shr 12) and 63])
            out.append(if (i + 1 < bytes.size) B64[(n shr 6) and 63] else '=')
            out.append(if (i + 2 < bytes.size) B64[n and 63] else '=')
            i += 3
        }
        return out.toString()
    }

    /** JavaScript `Number(s)` for the strings a QR can hold. */
    internal fun jsNumber(s: String?): Double {
        if (s == null) return Double.NaN
        val t = s.trim()
        if (t.isEmpty()) return 0.0
        if (Regex("^[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?$").matches(t)) return t.toDouble()
        if (Regex("^0[xX][0-9a-fA-F]+$").matches(t)) return t.substring(2).toLong(16).toDouble()
        if (t == "Infinity" || t == "+Infinity") return Double.POSITIVE_INFINITY
        if (t == "-Infinity") return Double.NEGATIVE_INFINITY
        return Double.NaN
    }

    /** Decodes a ZATCA QR payload. Returns null if it isn't one. */
    fun decode(payload: String): ReceiptQR? {
        val bytes = base64ToBytes(payload) ?: return null
        if (bytes.size < 6) return null
        fun at(i: Int) = if (i < bytes.size) bytes[i].toInt() and 0xff else 0
        val fields = HashMap<Int, String>()
        var i = 0
        while (i + 2 <= bytes.size) {
            val tag = at(i)
            var len = at(i + 1)
            var start = i + 2
            // Lengths over 127 use the long form (0x81 nn / 0x82 nn nn) in some generators.
            if (len == 0x81) {
                len = at(i + 2)
                start = i + 3
            } else if (len == 0x82) {
                len = (at(i + 2) shl 8) or at(i + 3)
                start = i + 4
            }
            if (start + len > bytes.size) break
            if (tag in 1..5) fields[tag] = utf8Decode(bytes.copyOfRange(start, start + len))
            i = start + len
        }
        val total = jsNumber(fields[4])
        val vat = jsNumber(fields[5])
        val seller = fields[1]
        if (seller.isNullOrEmpty() || !total.isFinite()) return null
        return ReceiptQR(
            seller = seller.trim(),
            vatNumber = (fields[2] ?: "").trim(),
            timestamp = (fields[3] ?: "").trim(),
            total = total,
            vat = if (vat.isFinite()) vat else 0.0,
        )
    }

    /** Builds a ZATCA QR payload (tests and the sample receipt). */
    fun encode(q: ReceiptQR): String {
        val parts = listOf(q.seller, q.vatNumber, q.timestamp, Spending.toFixed2(q.total), Spending.toFixed2(q.vat))
        val bytes = ArrayList<Int>()
        parts.forEachIndexed { index, value ->
            val enc = utf8Encode(value)
            bytes.add(index + 1)
            bytes.add(enc.size)
            bytes.addAll(enc)
        }
        return bytesToBase64(bytes)
    }

    /** The receipt date ('YYYY-MM-DD') from the QR timestamp, if it has one. */
    fun qrDate(q: ReceiptQR): IsoDateString? = Regex("^(\\d{4}-\\d{2}-\\d{2})").find(q.timestamp)?.groupValues?.get(1)
}

typealias IsoDateString = String
