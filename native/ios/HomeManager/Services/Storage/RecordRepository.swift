import Foundation
import SwiftData

/// Reads and writes `RecordEntity` rows. Main-actor only, like the `ModelContext` it wraps.
@MainActor
final class RecordRepository {
    let context: ModelContext
    /// Kept so the container lives as long as its context: a context doesn't keep its container
    /// alive, and using one after the container is freed crashes (e.g. a store made in a test).
    private let container: ModelContainer

    init(container: ModelContainer) {
        self.container = container
        context = container.mainContext
        context.autosaveEnabled = false
    }

    func all() -> [RecordEntity] {
        (try? context.fetch(FetchDescriptor<RecordEntity>())) ?? []
    }

    func entity(collection: CollectionKey, id: String) -> RecordEntity? {
        entity(key: RecordEntity.makeKey(collection: collection.rawValue, id: id))
    }

    func entity(key: String) -> RecordEntity? {
        var descriptor = FetchDescriptor<RecordEntity>(predicate: #Predicate { $0.key == key })
        descriptor.fetchLimit = 1
        return try? context.fetch(descriptor).first
    }

    func dirty() -> [RecordEntity] {
        let descriptor = FetchDescriptor<RecordEntity>(
            predicate: #Predicate { $0.dirty == true },
            sortBy: [SortDescriptor(\.changeSeq)]
        )
        return (try? context.fetch(descriptor)) ?? []
    }

    func dirtyCount() -> Int {
        (try? context.fetchCount(FetchDescriptor<RecordEntity>(predicate: #Predicate { $0.dirty == true }))) ?? 0
    }

    /// Raw JSON of a record, if it's stored and not deleted.
    func rawJSON(collection: CollectionKey, id: String) -> JSONObject? {
        guard let entity = entity(collection: collection, id: id), !entity.deleted else { return nil }
        return try? JSONCoding.object(fromJSON: entity.json)
    }

    /// A change made on this device.
    func writeLocal(collection: CollectionKey, id: String, json: Data, deleted: Bool, seq: Int) {
        if let entity = entity(collection: collection, id: id) {
            entity.json = json
            entity.deleted = deleted
            entity.dirty = true
            entity.changeSeq = seq
            entity.localUpdatedAt = .now
        } else {
            context.insert(RecordEntity(collection: collection.rawValue, recordID: id, json: json, dirty: true, deleted: deleted, changeSeq: seq))
        }
    }

    /// A version from the server. Never overwrites a local change that hasn't been pushed.
    @discardableResult
    func writeRemote(collection: String, id: String, json: Data, deleted: Bool, updatedAt: String) -> Bool {
        if let entity = entity(key: RecordEntity.makeKey(collection: collection, id: id)) {
            if entity.dirty { return false }
            entity.json = json
            entity.deleted = deleted
            entity.serverUpdatedAt = updatedAt
            entity.localUpdatedAt = .now
            return true
        }
        let entity = RecordEntity(collection: collection, recordID: id, json: json, serverUpdatedAt: updatedAt, dirty: false, deleted: deleted)
        context.insert(entity)
        return true
    }

    func markPushed(_ entities: [RecordEntity], seqs: [String: Int]) {
        for entity in entities where seqs[entity.key] == entity.changeSeq {
            entity.dirty = false
        }
    }

    func deleteAll() {
        for entity in all() {
            context.delete(entity)
        }
    }

    func save() {
        do {
            try context.save()
        } catch {
            AppLog.storage.error("SwiftData save failed: \(error.localizedDescription)")
        }
    }

    func maxChangeSeq() -> Int {
        var descriptor = FetchDescriptor<RecordEntity>(sortBy: [SortDescriptor(\.changeSeq, order: .reverse)])
        descriptor.fetchLimit = 1
        return (try? context.fetch(descriptor).first?.changeSeq) ?? 0
    }
}
