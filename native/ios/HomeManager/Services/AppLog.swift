import Foundation
import os

enum AppLog {
    static let storage = Logger(subsystem: "app.homemanager.ios", category: "storage")
    static let sync = Logger(subsystem: "app.homemanager.ios", category: "sync")
    static let auth = Logger(subsystem: "app.homemanager.ios", category: "auth")
    static let files = Logger(subsystem: "app.homemanager.ios", category: "files")
}

/// Supabase settings from Info.plist (filled from Config.xcconfig). Empty means preview mode.
struct SupabaseConfig: Sendable, Equatable {
    var url: URL
    var anonKey: String

    static func fromBundle(_ bundle: Bundle = .main) -> SupabaseConfig? {
        let rawURL = (bundle.object(forInfoDictionaryKey: "SUPABASE_URL") as? String ?? "").trimmingCharacters(in: .whitespaces)
        let key = (bundle.object(forInfoDictionaryKey: "SUPABASE_ANON_KEY") as? String ?? "").trimmingCharacters(in: .whitespaces)
        guard !rawURL.isEmpty, !key.isEmpty, !rawURL.hasPrefix("$(") else { return nil }
        let withScheme = rawURL.contains("://") ? rawURL : "https://\(rawURL)"
        guard let url = URL(string: withScheme.hasSuffix("/") ? String(withScheme.dropLast()) : withScheme) else { return nil }
        return SupabaseConfig(url: url, anonKey: key)
    }
}
