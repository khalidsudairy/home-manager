import Foundation
import Observation
import SwiftData

/// The app's data, observable by SwiftUI.
///
/// - Records are stored as raw JSON in SwiftData (`RecordEntity`), one row per Supabase record.
/// - `data` holds the decoded Codable structs the UI reads.
/// - Every local change marks its row `dirty`; `SyncService` pushes dirty rows and pulls new ones.
/// - Saving a model merges it over the stored JSON, so fields from newer app versions are kept.
@Observable
@MainActor
final class HouseholdStore {
    private(set) var data = AppData()
    /// Which household the stored records belong to (`AccountSession.previewHouseholdId` for sample data).
    private(set) var householdId: String?
    /// Local changes not pushed yet.
    private(set) var pendingCount = 0

    var preferences: Preferences {
        didSet { Defaults.save(preferences, key: Defaults.Keys.preferences) }
    }

    /// Called after every local change (SyncService schedules a push).
    @ObservationIgnored var onLocalChange: (() -> Void)?

    @ObservationIgnored private let repo: RecordRepository
    @ObservationIgnored private var seq = 0
    @ObservationIgnored private var batchDepth = 0
    @ObservationIgnored private var batchChanged = false

    init(container: ModelContainer) {
        repo = RecordRepository(container: container)
        preferences = Defaults.load(Preferences.self, key: Defaults.Keys.preferences) ?? Preferences()
        householdId = Defaults.string(Defaults.Keys.storeHousehold)
        seq = repo.maxChangeSeq()
        reloadFromStorage()
    }

    // MARK: - Loading

    /// Rebuilds `data` from the SwiftData rows.
    func reloadFromStorage() {
        var fresh = AppData()
        for entity in repo.all() where !entity.deleted {
            guard let key = CollectionKey(rawValue: entity.collection) else { continue }
            do {
                try fresh.apply(json: entity.json, collection: key)
            } catch {
                // Kept in storage untouched (and still synced); just not shown.
                AppLog.storage.error("Skipped \(entity.key): \(error.localizedDescription)")
            }
        }
        data = fresh
        pendingCount = repo.dirtyCount()
    }

    /// Makes the local store belong to `id`. Records of another household are wiped first.
    /// With `seedSample`, an empty store gets the sample household.
    func useHousehold(_ id: String, seedSample: Bool) {
        if householdId != id {
            repo.deleteAll()
            repo.save()
            if let old = householdId {
                Defaults.remove(key: Defaults.Keys.syncCursor(old))
                Defaults.remove(key: Defaults.Keys.lastSynced(old))
            }
            householdId = id
            Defaults.set(id, key: Defaults.Keys.storeHousehold)
            preferences.activeProperty = Preferences.allProperties
            data = AppData()
            pendingCount = 0
        }
        if seedSample && repo.all().isEmpty {
            writeSample()
        }
    }

    /// Removes every local record (used on sign-out from a real household).
    func wipeLocalData() {
        if let old = householdId {
            Defaults.remove(key: Defaults.Keys.syncCursor(old))
            Defaults.remove(key: Defaults.Keys.lastSynced(old))
        }
        repo.deleteAll()
        repo.save()
        householdId = nil
        Defaults.set(nil, key: Defaults.Keys.storeHousehold)
        data = AppData()
        pendingCount = 0
    }

    /// Puts back the sample household (preview mode only).
    func resetSampleData() {
        repo.deleteAll()
        repo.save()
        writeSample()
        preferences.activeProperty = Preferences.allProperties
    }

    private func writeSample() {
        let sample = Seed.build()
        do {
            for (collection, id, object) in try sample.allRecords() {
                let json = try JSONCoding.data(from: object)
                repo.writeRemote(collection: collection.rawValue, id: id, json: json, deleted: false, updatedAt: "")
            }
        } catch {
            AppLog.storage.error("Writing sample data failed: \(error.localizedDescription)")
        }
        repo.save()
        data = sample
        pendingCount = repo.dirtyCount()
    }

    // MARK: - Local changes

    /// Adds or replaces a record and marks it for sync.
    func save<T: RecordModel>(_ item: T) {
        data[keyPath: T.keyPath].upsert(item)
        do {
            let previous = repo.rawJSON(collection: T.collection, id: item.id)
            let merged = try UnknownFields.encode(item, over: previous)
            seq += 1
            repo.writeLocal(collection: T.collection, id: item.id, json: try JSONCoding.data(from: merged), deleted: false, seq: seq)
        } catch {
            AppLog.storage.error("Could not encode \(T.collection.rawValue)/\(item.id): \(error.localizedDescription)")
        }
        didChange()
    }

    /// Deletes a record. It's pushed as `deleted: true` with its last known data.
    func delete<T: RecordModel>(_ item: T) {
        data[keyPath: T.keyPath].remove(id: item.id)
        let previous = repo.rawJSON(collection: T.collection, id: item.id)
        let object = previous ?? (try? JSONCoding.object(from: item)) ?? [:]
        seq += 1
        if let json = try? JSONCoding.data(from: object) {
            repo.writeLocal(collection: T.collection, id: item.id, json: json, deleted: true, seq: seq)
        }
        didChange()
    }

    /// Groups several changes into one storage save and one sync request.
    func batch(_ changes: () -> Void) {
        batchDepth += 1
        changes()
        batchDepth -= 1
        if batchDepth == 0 && batchChanged {
            batchChanged = false
            commit()
        }
    }

    private func didChange() {
        if batchDepth > 0 {
            batchChanged = true
        } else {
            commit()
        }
    }

    private func commit() {
        repo.save()
        pendingCount = repo.dirtyCount()
        onLocalChange?()
    }

    // MARK: - Sync support

    struct PendingRow: Sendable {
        var key: String
        var collection: String
        var id: String
        var json: Data
        var deleted: Bool
        var seq: Int
    }

    func pendingRows() -> [PendingRow] {
        repo.dirty().map {
            PendingRow(key: $0.key, collection: $0.collection, id: $0.recordID, json: $0.json, deleted: $0.deleted, seq: $0.changeSeq)
        }
    }

    /// Clears `dirty` on rows that haven't changed again since they were read for the push.
    func markPushed(_ rows: [PendingRow]) {
        let seqs = Dictionary(rows.map { ($0.key, $0.seq) }, uniquingKeysWith: { a, _ in a })
        repo.markPushed(repo.dirty(), seqs: seqs)
        repo.save()
        pendingCount = repo.dirtyCount()
    }

    /// Applies one pulled row. A row with unpushed local changes keeps the local version
    /// (it's pushed next and the last write wins on the server).
    func applyRemote(collection: String, id: String, object: JSONObject, deleted: Bool, updatedAt: String) {
        guard let json = try? JSONCoding.data(from: object) else { return }
        let written = repo.writeRemote(collection: collection, id: id, json: json, deleted: deleted, updatedAt: updatedAt)
        guard written, let key = CollectionKey(rawValue: collection) else { return }
        if deleted {
            data.remove(id: id, collection: key)
        } else {
            do {
                try data.apply(json: json, collection: key)
            } catch {
                AppLog.sync.error("Pulled \(collection)/\(id) doesn't decode: \(error.localizedDescription)")
            }
        }
    }

    func finishRemoteBatch() {
        repo.save()
    }

    // MARK: - Lookups

    var activeProperty: String {
        get { preferences.activeProperty }
        set { preferences.activeProperty = newValue }
    }

    /// The property filter in effect, falling back to "all" if the chosen property is gone.
    var effectivePropertyFilter: String {
        let active = preferences.activeProperty
        if active == Preferences.allProperties || data.properties.contains(where: { $0.id == active }) { return active }
        return Preferences.allProperties
    }

    func isVisible(propertyId: String) -> Bool {
        let filter = effectivePropertyFilter
        return filter == Preferences.allProperties || filter == propertyId
    }

    func isVisible(_ staff: Staff) -> Bool {
        let filter = effectivePropertyFilter
        return filter == Preferences.allProperties || staff.propertyIds.contains(filter)
    }

    func staff(_ id: String?) -> Staff? { data.staff.first { $0.id == id } }
    func property(_ id: String?) -> Property? { data.properties.first { $0.id == id } }
    func category(_ id: String?) -> ExpenseCategory? { data.categories.first { $0.id == id } }
    func shop(_ id: String?) -> Shop? { data.stores.first { $0.id == id } }
    func asset(_ id: String?) -> Asset? { data.assets.first { $0.id == id } }
    func provider(_ id: String?) -> Provider? { data.providers.first { $0.id == id } }
    func job(_ id: String?) -> MaintenanceJob? { data.jobs.first { $0.id == id } }
    func project(_ id: String?) -> Project? { data.projects.first { $0.id == id } }
    func cost(forAsset id: String) -> AssetCost? { data.assetCosts.first { $0.assetId == id } }
}
