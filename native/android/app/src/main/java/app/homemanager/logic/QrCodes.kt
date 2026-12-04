package app.homemanager.logic

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** QR codes for asset stickers (ZXing), drawn on screen and printed as SVG like the web sticker. */
object QrCodes {
    /** Module matrix, true = dark. Error correction M, no quiet zone (callers add it). */
    fun matrix(text: String): List<BooleanArray> {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val bits = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
        return (0 until bits.height).map { r -> BooleanArray(bits.width) { c -> bits.get(c, r) } }
    }

    /** The same QR as an SVG string with a 4-module white border (port of qrSvgString). */
    fun svg(text: String, size: Int = 220): String {
        val m = matrix(text)
        val n = m.size
        val path = StringBuilder()
        m.forEachIndexed { r, row -> row.forEachIndexed { c, dark -> if (dark) path.append("M$c ${r}h1v1h-1z") } }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$size\" height=\"$size\" viewBox=\"-4 -4 ${n + 8} ${n + 8}\">" +
            "<rect x=\"-4\" y=\"-4\" width=\"${n + 8}\" height=\"${n + 8}\" fill=\"#fff\"/><path d=\"$path\" fill=\"#000\"/></svg>"
    }
}
