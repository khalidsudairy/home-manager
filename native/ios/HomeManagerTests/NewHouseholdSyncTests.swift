import Foundation
import Testing
@testable import HomeManager

/// A pretend Supabase server for URLSession: answers sign-in, membership, `create_household` and
/// the `records` table, and remembers what was pushed.
final class FakeSupabase: URLProtocol {
    struct PushedRecord: Equatable, Sendable {
        var householdId: String
        var collection: String
        var id: String
        var name: String?
    }

    final class State: @unchecked Sendable {
        private let lock = NSLock()
        private var pushed: [PushedRecord] = []
        private var paths: [String] = []

        func reset() {
            lock.withLock {
                pushed = []
                paths = []
            }
        }

        func record(path: String, pushed rows: [PushedRecord]) {
            lock.withLock {
                paths.append(path)
                pushed += rows
            }
        }

        var pushedRecords: [PushedRecord] { lock.withLock { pushed } }
        var requestedPaths: [String] { lock.withLock { paths } }
    }

    static let state = State()
    static let householdId = "hh-new"

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let url = request.url else { return }
        let path = url.path
        let method = request.httpMethod ?? "GET"
        let body = Self.body(of: request)
        var rows: [PushedRecord] = []
        let status: Int
        let answer: String
        switch (method, path) {
        case ("POST", "/auth/v1/token"):
            status = 200
            answer = #"{"access_token":"access","refresh_token":"refresh","expires_in":3600,"user":{"id":"user-1","email":"owner@example.com"}}"#
        case ("GET", "/rest/v1/household_members"):
            status = 200
            answer = "[]" // a login with no household yet
        case ("POST", "/rest/v1/rpc/create_household"):
            status = 200
            answer = "\"\(Self.householdId)\""
        case ("POST", "/rest/v1/records"):
            rows = Self.pushedRows(body)
            status = 201
            answer = ""
        default:
            status = 200
            answer = "[]"
        }
        Self.state.record(path: "\(method) \(path)", pushed: rows)
        guard let response = HTTPURLResponse(url: url, statusCode: status, httpVersion: "HTTP/1.1",
                                             headerFields: ["Content-Type": "application/json"]) else { return }
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: Data(answer.utf8))
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}

    /// URLSession hands the body to URLProtocol as a stream.
    private static func body(of request: URLRequest) -> Data {
        if let body = request.httpBody { return body }
        guard let stream = request.httpBodyStream else { return Data() }
        stream.open()
        defer { stream.close() }
        var data = Data()
        var buffer = [UInt8](repeating: 0, count: 4096)
        while stream.hasBytesAvailable {
            let count = stream.read(&buffer, maxLength: buffer.count)
            if count <= 0 { break }
            data.append(buffer, count: count)
        }
        return data
    }

    private static func pushedRows(_ body: Data) -> [PushedRecord] {
        guard let rows = (try? JSONSerialization.jsonObject(with: body)) as? [[String: Any]] else { return [] }
        return rows.compactMap { row in
            guard let householdId = row["household_id"] as? String, let collection = row["collection"] as? String,
                  let id = row["id"] as? String else { return nil }
            let name = (row["data"] as? [String: Any])?["name"] as? String
            return PushedRecord(householdId: householdId, collection: collection, id: id, name: name)
        }
    }
}

@Suite("A new household reaches the server", .serialized)
@MainActor
struct NewHouseholdSyncTests {
    @Test func createdHouseholdPushesItsStartingProperty() async throws {
        FakeSupabase.state.reset()
        Defaults.remove(key: Defaults.Keys.session)
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [FakeSupabase.self]
        let url = try #require(URL(string: "https://fake-project.supabase.co"))
        let client = SupabaseClient(config: SupabaseConfig(url: url, anonKey: "anon"), session: URLSession(configuration: configuration))
        let store = HouseholdStore(container: LocalDatabase.makeContainer(inMemory: true))
        store.wipeLocalData()
        let sync = SyncService(store: store, client: client)
        let auth = AuthService(client: client, store: store, sync: sync)

        try await auth.signInAdmin(email: "owner@example.com", password: "secret")
        #expect(auth.phase == .needsHousehold(email: "owner@example.com"))

        try await auth.createHousehold(name: "Our Home", adminName: "Owner")

        // The same starting property as the web: id prop-home, no name, kind home.
        #expect(store.data.properties == [Property(id: "prop-home", name: "", kind: .home)])
        // Pushed right away, without waiting for another change.
        let pushed = FakeSupabase.state.pushedRecords
        #expect(pushed.contains(FakeSupabase.PushedRecord(householdId: FakeSupabase.householdId, collection: "properties",
                                                          id: "prop-home", name: "")))
        #expect(pushed.contains { $0.collection == "categories" && $0.id == "cat-groceries" })
        #expect(store.pendingRows().isEmpty)
        #expect(FakeSupabase.state.requestedPaths.contains("POST /rest/v1/rpc/create_household"))

        await client.signOut()
        Defaults.remove(key: Defaults.Keys.session)
    }
}
