import Foundation

/// Text after auto-correct: `original` is what was typed when it changed.
struct Corrected: Equatable, Sendable {
    var text: String
    var original: String?
    var matchedName: String?
}

/// Spelling fix and matching to known names, port of src/sync/autocorrect.ts.
/// 1. On the device: match to an existing name ("tomatos" → "Tomatoes") so lists don't fill with
///    near-duplicates.
/// 2. With an account connected (and the API key set on the server): the `autocorrect` server
///    function fixes spelling. Any failure keeps the text as typed; saving is never blocked.
@MainActor
final class AutocorrectService {
    private let client: SupabaseClient?
    /// True when signed in to a real household (not sample data). Set by AppServices.
    var isConnected: () -> Bool = { false }

    init(client: SupabaseClient?) {
        self.client = client
    }

    /// The device-only step: nil when no known name is close enough (then the server may help).
    nonisolated static func localMatch(_ text: String, known: [String]) -> Corrected? {
        let typed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if typed.isEmpty { return Corrected(text: typed) }
        guard let local = Match.best(typed, in: known, names: { [$0] }) else { return nil }
        if local.item != typed { return Corrected(text: local.item, original: typed, matchedName: local.item) }
        return Corrected(text: typed)
    }

    /// The server's answer turned into a result (`matched` wins over `text`; empty means unchanged).
    nonisolated static func result(typed: String, text: String?, matched: String?) -> Corrected {
        let out = matched?.nonEmpty ?? text?.trimmingCharacters(in: .whitespacesAndNewlines).nonEmpty ?? typed
        return out != typed ? Corrected(text: out, original: typed, matchedName: matched?.nonEmpty) : Corrected(text: typed)
    }

    func correct(_ text: String, known: [String] = []) async -> Corrected {
        let typed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if let local = Self.localMatch(typed, known: known) { return local }
        guard let client, isConnected() else { return Corrected(text: typed) }
        guard let body = try? JSONEncoder().encode(Request(text: typed, known: Array(known.prefix(200)))) else {
            return Corrected(text: typed)
        }
        do {
            let response: Response = try await client.invokeFunction("autocorrect", body: body)
            return Self.result(typed: typed, text: response.text, matched: response.matched)
        } catch {
            AppLog.sync.info("autocorrect skipped: \(error.localizedDescription, privacy: .public)")
            return Corrected(text: typed)
        }
    }

    private struct Request: Encodable {
        var text: String
        var known: [String]
    }

    private struct Response: Decodable, Sendable {
        var text: String?
        var matched: String?
    }
}
