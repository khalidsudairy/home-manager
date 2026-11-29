import Foundation

/// Who is signed in on this device. Saved in UserDefaults (no secrets; tokens live in the Keychain).
struct AccountSession: Codable, Sendable, Equatable {
    enum Role: String, Codable, Sendable {
        case admin, staff
    }

    var email: String
    var userId: String?
    var role: Role
    var displayName: String
    var householdId: String
    /// For staff logins: their `staff` record and the properties they work at.
    var staffId: String?
    var propertyIds: [String]
    /// True when Supabase isn't configured and the app runs on sample data.
    var isPreview: Bool

    var isAdmin: Bool { role == .admin }

    static let previewHouseholdId = "preview"
}

/// Small per-device preferences. Appearance is also saved to Supabase `user_settings` when signed in.
struct Preferences: Codable, Sendable, Equatable {
    var accent: AccentKey = .coral
    var mode: AppearanceMode = .system
    var activeProperty: String = Preferences.allProperties
    var householdName: String = ""
    /// The household's name in Arabic (`households.name_ar`): used in Arabic text such as the
    /// clearance letter, and wherever the name shows when the app is in Arabic.
    var householdNameAr: String = ""
    /// Local notifications for the things Home flags (Settings › Reminders).
    var remindersEnabled = false

    static let allProperties = "all"

    init() {}

    /// Missing keys keep their defaults, so adding a preference never resets the others.
    init(from decoder: any Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        accent = (try? c.decodeIfPresent(AccentKey.self, forKey: .accent)) ?? .coral
        mode = (try? c.decodeIfPresent(AppearanceMode.self, forKey: .mode)) ?? .system
        activeProperty = (try? c.decodeIfPresent(String.self, forKey: .activeProperty)) ?? Preferences.allProperties
        householdName = (try? c.decodeIfPresent(String.self, forKey: .householdName)) ?? ""
        householdNameAr = (try? c.decodeIfPresent(String.self, forKey: .householdNameAr)) ?? ""
        remindersEnabled = (try? c.decodeIfPresent(Bool.self, forKey: .remindersEnabled)) ?? false
    }
}

enum AppearanceMode: String, Codable, Sendable, CaseIterable, Identifiable {
    case system, light, dark
    var id: String { rawValue }
}

/// Reads and writes small values in UserDefaults as JSON.
enum Defaults {
    private static var defaults: UserDefaults { .standard }

    static func load<T: Decodable>(_ type: T.Type, key: String) -> T? {
        guard let data = defaults.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(type, from: data)
    }

    static func save(_ value: some Encodable, key: String) {
        if let data = try? JSONEncoder().encode(value) {
            defaults.set(data, forKey: key)
        }
    }

    static func remove(key: String) {
        defaults.removeObject(forKey: key)
    }

    static func string(_ key: String) -> String? { defaults.string(forKey: key) }

    static func set(_ value: String?, key: String) {
        if let value { defaults.set(value, forKey: key) } else { defaults.removeObject(forKey: key) }
    }

    enum Keys {
        static let session = "session.v1"
        static let preferences = "preferences.v1"
        static let storeHousehold = "store.householdId"
        static func syncCursor(_ householdId: String) -> String { "sync.cursor.\(householdId)" }
        static func lastSynced(_ householdId: String) -> String { "sync.last.\(householdId)" }
    }
}
