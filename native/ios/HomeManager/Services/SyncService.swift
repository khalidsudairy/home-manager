import Foundation
import Observation

/// Implements the sync contract in docs/DATA_MODEL.md against the Supabase `records` table:
/// push local changes (upsert on `household_id,collection,id`), then pull rows with
/// `updated_at > since` in pages of 1000. The last write wins; the server stamps `updated_at`.
/// Only active when Supabase keys are configured and someone is signed in.
@Observable
@MainActor
final class SyncService {
    enum Status: Equatable {
        case idle
        case syncing
        case failed(String)
    }

    private(set) var status: Status = .idle
    private(set) var lastSyncedAt: Date?

    @ObservationIgnored private let store: HouseholdStore
    @ObservationIgnored private let client: SupabaseClient?
    @ObservationIgnored private var householdId: String?
    @ObservationIgnored private var scheduled: Task<Void, Never>?
    @ObservationIgnored private var running: Task<Void, Never>?
    @ObservationIgnored private var again = false
    /// Called when the session can't be refreshed any more (the person must sign in again).
    @ObservationIgnored var onSignedOut: (() -> Void)?

    static let pageSize = 1000
    static let pushBatch = 500

    init(store: HouseholdStore, client: SupabaseClient?) {
        self.store = store
        self.client = client
    }

    var isEnabled: Bool { client != nil && householdId != nil }

    /// Starts syncing for a household (nil stops).
    func activate(householdId: String?) {
        self.householdId = householdId
        if let householdId {
            let stamp = Defaults.string(Defaults.Keys.lastSynced(householdId)).flatMap(Double.init)
            lastSyncedAt = stamp.map { Date(timeIntervalSince1970: $0) }
        } else {
            lastSyncedAt = nil
            status = .idle
        }
    }

    /// A push soon after local changes, coalescing bursts of edits.
    func scheduleSync(after seconds: Double = 2) {
        guard isEnabled else { return }
        scheduled?.cancel()
        scheduled = Task { [weak self] in
            try? await Task.sleep(for: .seconds(seconds))
            guard !Task.isCancelled else { return }
            await self?.syncNow()
        }
    }

    /// Push then pull. Safe to call often; overlapping calls run one more pass at the end.
    func syncNow() async {
        guard isEnabled else { return }
        if let running {
            again = true
            await running.value
            return
        }
        let task = Task { [weak self] in
            guard let self else { return }
            repeat {
                self.again = false
                await self.runOnce()
            } while self.again
        }
        running = task
        await task.value
        running = nil
    }

    private func runOnce() async {
        guard let client, let householdId else { return }
        status = .syncing
        do {
            try await push(client: client, householdId: householdId)
            try await pull(client: client, householdId: householdId)
            let now = Date.now
            lastSyncedAt = now
            Defaults.set(String(now.timeIntervalSince1970), key: Defaults.Keys.lastSynced(householdId))
            status = .idle
        } catch {
            AppLog.sync.error("Sync failed: \(error.localizedDescription)")
            status = .failed(error.localizedDescription)
            if case SupabaseError.notSignedIn = error { onSignedOut?() }
        }
    }

    // MARK: - Push

    private struct UpsertRow: Encodable, Sendable {
        var householdId: String
        var collection: String
        var id: String
        var data: JSONValue
        var deleted: Bool

        enum CodingKeys: String, CodingKey {
            case householdId = "household_id"
            case collection, id, data, deleted
        }
    }

    private func push(client: SupabaseClient, householdId: String) async throws {
        let rows = store.pendingRows()
        guard !rows.isEmpty else { return }
        for start in stride(from: 0, to: rows.count, by: Self.pushBatch) {
            let chunk = Array(rows[start..<min(start + Self.pushBatch, rows.count)])
            let payload = try chunk.map { row in
                UpsertRow(householdId: householdId, collection: row.collection, id: row.id,
                          data: .object(try JSONCoding.object(from: row.json)), deleted: row.deleted)
            }
            let body = try JSONCoding.encoder().encode(payload)
            try await client.upsert("records", body: body, onConflict: "household_id,collection,id")
            store.markPushed(chunk)
        }
    }

    // MARK: - Pull

    private struct PulledRow: Decodable, Sendable {
        var collection: String
        var id: String
        var data: JSONValue
        var deleted: Bool
        var updatedAt: String

        enum CodingKeys: String, CodingKey {
            case collection, id, data, deleted
            case updatedAt = "updated_at"
        }
    }

    private func pull(client: SupabaseClient, householdId: String) async throws {
        let cursorKey = Defaults.Keys.syncCursor(householdId)
        var since = Defaults.string(cursorKey)
        while true {
            var query: [SupabaseClient.QueryItem] = [
                .init(name: "select", value: "collection,id,data,deleted,updated_at"),
                .init(name: "household_id", value: "eq.\(householdId)"),
                .init(name: "order", value: "updated_at.asc"),
                .init(name: "limit", value: String(Self.pageSize)),
            ]
            if let since {
                query.insert(.init(name: "updated_at", value: "gt.\(since)"), at: 2)
            }
            let rows: [PulledRow] = try await client.select("records", query: query)
            for row in rows {
                store.applyRemote(collection: row.collection, id: row.id, object: row.data.objectValue ?? [:],
                                  deleted: row.deleted, updatedAt: row.updatedAt)
            }
            store.finishRemoteBatch()
            if let last = rows.last {
                since = last.updatedAt
                Defaults.set(last.updatedAt, key: cursorKey)
            }
            if rows.count < Self.pageSize { break }
        }
    }
}
