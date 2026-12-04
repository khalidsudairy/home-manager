import Foundation

// Port of src/lib/match.ts. Offline name matching: "tomatos" → "Tomatoes",
// "panda supermarkt" → "Panda". Keeps lists free of near-duplicates even without the server.

enum Match {
    static func normalize(_ text: String) -> String {
        var out = ""
        for scalar in text.lowercased().unicodeScalars {
            switch scalar.value {
            case 0x064B...0x0670: continue                       // Arabic diacritics
            case 0x0625, 0x0623, 0x0622, 0x0627: out.append("ا")   // إ أ آ ا → ا
            case 0x0649: out.append("ي")                          // ى → ي
            case 0x0629: out.append("ه")                          // ة → ه
            default:
                let isLetterOrNumber = scalar.properties.isAlphabetic || scalar.properties.numericType != nil
                out.unicodeScalars.append(isLetterOrNumber ? scalar : " ")
            }
        }
        return out.split(separator: " ", omittingEmptySubsequences: true).joined(separator: " ")
    }

    static func levenshtein(_ a: String, _ b: String) -> Int {
        let x = Array(a)
        let y = Array(b)
        if x == y { return 0 }
        if x.isEmpty { return y.count }
        if y.isEmpty { return x.count }
        var previous = Array(0...y.count)
        for i in 1...x.count {
            var current = [i] + Array(repeating: 0, count: y.count)
            for j in 1...y.count {
                current[j] = min(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + (x[i - 1] == y[j - 1] ? 0 : 1))
            }
            previous = current
        }
        return previous[y.count]
    }

    /// 0…1, where 1 is identical after normalizing.
    static func similarity(_ a: String, _ b: String) -> Double {
        let x = normalize(a)
        let y = normalize(b)
        if x.isEmpty || y.isEmpty { return 0 }
        if x == y { return 1 }
        let longest = max(x.count, y.count)
        return 1 - Double(levenshtein(x, y)) / Double(longest)
    }

    /// The closest known name, also when the typed text starts or ends with it
    /// ("panda supermarket" → "Panda"). Nil when nothing is close enough.
    static func best<T>(_ text: String, in items: [T], names: (T) -> [String], threshold: Double = 0.75) -> (item: T, score: Double)? {
        let typed = normalize(text)
        guard !typed.isEmpty else { return nil }
        let typedWords = typed.split(separator: " ")
        var best: (item: T, score: Double)?
        for item in items {
            for name in names(item) {
                let n = normalize(name)
                guard !n.isEmpty else { continue }
                var score = similarity(typed, n)
                if score < threshold && n.count >= 4 && (typed.hasPrefix(n + " ") || typed.hasSuffix(" " + n)) { score = 0.9 }
                // Plurals and small typos on short words: compare the first word too.
                if score < threshold, typedWords.count > 1, !n.contains(" "), let first = typedWords.first {
                    score = max(score, similarity(String(first), n) * 0.95)
                }
                if best == nil || score > (best?.score ?? 0) { best = (item, score) }
            }
        }
        // A new name: `guard let best` would redeclare the local `best` in the same scope.
        guard let found = best, found.score >= threshold else { return nil }
        return found
    }

    /// The store a receipt or typed name belongs to: same VAT number first, then the closest name or alias.
    static func shop(named name: String, vatNumber: String?, in shops: [Shop]) -> Shop? {
        if let vat = vatNumber?.trimmingCharacters(in: .whitespaces), !vat.isEmpty,
           let byVat = shops.first(where: { $0.vatNumber == vat }) {
            return byVat
        }
        return best(name, in: shops) { [$0.name] + ($0.aliases ?? []) }?.item
    }
}
