import Foundation
import SwiftData

/// One row of Supabase `records`, stored on the device with SwiftData.
///
/// The JSON is kept exactly as received (plus local edits), so fields this app version doesn't
/// know about are never lost. The UI works with the decoded Codable structs in `AppData`.
@Model
final class RecordEntity {
    /// "<collection>/<id>": unique per household on this device.
    @Attribute(.unique) var key: String
    var collection: String
    var recordID: String
    /// The record's `data` as JSON.
    var json: Data
    /// Server `updated_at` of the last pulled version (nil for records only made here).
    var serverUpdatedAt: String?
    /// Changed on this device and not pushed yet.
    var dirty: Bool
    /// Deleted (kept so the delete can be pushed as `deleted: true`).
    var deleted: Bool
    /// Increases on every local change; a push only clears `dirty` if it hasn't moved since.
    var changeSeq: Int
    var localUpdatedAt: Date

    init(collection: String, recordID: String, json: Data, serverUpdatedAt: String? = nil,
         dirty: Bool, deleted: Bool = false, changeSeq: Int = 0) {
        self.key = RecordEntity.makeKey(collection: collection, id: recordID)
        self.collection = collection
        self.recordID = recordID
        self.json = json
        self.serverUpdatedAt = serverUpdatedAt
        self.dirty = dirty
        self.deleted = deleted
        self.changeSeq = changeSeq
        self.localUpdatedAt = .now
    }

    static func makeKey(collection: String, id: String) -> String { "\(collection)/\(id)" }
}

enum LocalDatabase {
    /// Plain on-device store: no iCloud / CloudKit sync.
    static func makeContainer(inMemory: Bool = false) -> ModelContainer {
        let configuration = ModelConfiguration(
            "HomeManager",
            isStoredInMemoryOnly: inMemory,
            cloudKitDatabase: .none
        )
        do {
            return try ModelContainer(for: RecordEntity.self, configurations: configuration)
        } catch {
            // A store that can't open (for example after a bad migration) must not stop the app:
            // fall back to memory and let sync or the sample data fill it again.
            let fallback = ModelConfiguration("HomeManagerFallback", isStoredInMemoryOnly: true, cloudKitDatabase: .none)
            do {
                return try ModelContainer(for: RecordEntity.self, configurations: fallback)
            } catch {
                fatalError("SwiftData could not create even an in-memory store: \(error)")
            }
        }
    }
}
