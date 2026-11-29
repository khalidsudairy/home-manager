import Foundation

// Port of src/lib/zatca.ts. Saudi e-invoices (ZATCA) carry a QR code: base64 of TLV fields.
// Tag 1 seller name, 2 VAT number, 3 timestamp, 4 invoice total (with VAT), 5 VAT total.
// Phase 2 invoices add more tags (hash, signature, key), which are ignored.

enum Zatca {
    /// Base64 (standard or URL-safe, padding optional, whitespace ignored) → bytes. Nil if invalid.
    static func bytes(fromBase64 input: String) -> [UInt8]? {
        var clean = input.filter { !$0.isWhitespace }
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        while clean.hasSuffix("=") { clean.removeLast() }
        guard !clean.isEmpty, clean.range(of: #"^[A-Za-z0-9+/]+$"#, options: .regularExpression) != nil else { return nil }
        // Drop a dangling 6-bit group like the web decoder does, then pad.
        if clean.count % 4 == 1 { clean.removeLast() }
        let padded = clean + String(repeating: "=", count: (4 - clean.count % 4) % 4)
        guard let data = Data(base64Encoded: padded) else { return nil }
        return [UInt8](data)
    }

    static func base64(from bytes: [UInt8]) -> String {
        Data(bytes).base64EncodedString()
    }

    /// Decodes a ZATCA QR payload. Returns nil if it isn't one.
    static func decode(_ payload: String) -> ReceiptQR? {
        guard let bytes = bytes(fromBase64: payload), bytes.count >= 6 else { return nil }
        var fields: [Int: String] = [:]
        var i = 0
        while i + 2 <= bytes.count {
            let tag = Int(bytes[i])
            var length = Int(bytes[i + 1])
            var start = i + 2
            // Lengths over 127 use the long form (0x81 nn / 0x82 nn nn) in some generators.
            if length == 0x81, i + 2 < bytes.count {
                length = Int(bytes[i + 2])
                start = i + 3
            } else if length == 0x82, i + 3 < bytes.count {
                length = (Int(bytes[i + 2]) << 8) | Int(bytes[i + 3])
                start = i + 4
            }
            if start + length > bytes.count { break }
            if (1...5).contains(tag) {
                fields[tag] = String(decoding: bytes[start..<(start + length)], as: UTF8.self)
            }
            i = start + length
        }
        guard let seller = fields[1], !seller.isEmpty, let totalText = fields[4], let total = number(totalText) else { return nil }
        return ReceiptQR(
            seller: seller.trimmingCharacters(in: .whitespacesAndNewlines),
            vatNumber: (fields[2] ?? "").trimmingCharacters(in: .whitespacesAndNewlines),
            timestamp: (fields[3] ?? "").trimmingCharacters(in: .whitespacesAndNewlines),
            total: total,
            vat: fields[5].flatMap { number($0) } ?? 0
        )
    }

    /// Like JS `Number(text)` for the values receipts carry ("" → 0).
    private static func number(_ text: String) -> Double? {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return 0 }
        guard let value = Double(trimmed), value.isFinite else { return nil }
        return value
    }

    /// Builds a ZATCA QR payload (tests and the sample receipt).
    static func encode(_ q: ReceiptQR) -> String {
        let parts = [q.seller, q.vatNumber, q.timestamp, String(format: "%.2f", q.total), String(format: "%.2f", q.vat)]
        var bytes: [UInt8] = []
        for (index, value) in parts.enumerated() {
            let encoded = Array(value.utf8)
            bytes.append(UInt8(index + 1))
            bytes.append(UInt8(min(encoded.count, 255)))
            bytes.append(contentsOf: encoded.prefix(255))
        }
        return base64(from: bytes)
    }

    /// The receipt date ('YYYY-MM-DD') from the QR timestamp, if it has one.
    static func date(_ q: ReceiptQR) -> ISODate? {
        let prefix = String(q.timestamp.prefix(10))
        return Dates.isValidISODate(prefix) ? prefix : nil
    }
}
