import Foundation

/// Tokens from Supabase Auth (GoTrue). Stored in the Keychain.
struct AuthTokens: Codable, Sendable, Equatable {
    var accessToken: String
    var refreshToken: String
    var expiresAt: Date
    var userId: String
    var email: String?
}

enum SupabaseError: Error, LocalizedError, Sendable, Equatable {
    case notConfigured
    case notSignedIn
    case invalidCredentials
    case http(status: Int, code: String?, message: String)
    case decoding(String)
    case network(String)

    var errorDescription: String? {
        switch self {
        case .notConfigured: L.t("errorNotConfigured")
        case .notSignedIn: L.t("errorSignedOut")
        case .invalidCredentials: L.t("errorInvalidCredentials")
        case .http(_, _, let message): message
        case .decoding(let message): message
        case .network(let message): message
        }
    }
}

/// A minimal Supabase client on URLSession: Auth (GoTrue), PostgREST, RPC, Edge Functions and
/// Storage. No third-party packages. Every request gets the `apikey` header; authorized requests
/// also get `Authorization: Bearer <access token>`, refreshed before expiry and retried once on 401.
actor SupabaseClient {
    struct QueryItem: Sendable, Equatable {
        var name: String
        var value: String
    }

    struct Request: Sendable {
        var method: String
        var path: String
        var query: [QueryItem] = []
        var headers: [String: String] = [:]
        var body: Data?
        var authorized = true
    }

    let config: SupabaseConfig
    private let session: URLSession
    private var tokens: AuthTokens?
    private var refreshTask: Task<AuthTokens, any Error>?
    private static let keychainAccount = "supabase-session"

    init(config: SupabaseConfig, session: URLSession = .shared) {
        self.config = config
        self.session = session
        self.tokens = Self.loadTokens()
    }

    var currentTokens: AuthTokens? { tokens }

    // MARK: - Auth

    private struct TokenResponse: Decodable {
        struct User: Decodable {
            var id: String
            var email: String?
        }

        var accessToken: String
        var refreshToken: String
        var expiresIn: Double?
        var expiresAt: Double?
        var user: User

        enum CodingKeys: String, CodingKey {
            case accessToken = "access_token"
            case refreshToken = "refresh_token"
            case expiresIn = "expires_in"
            case expiresAt = "expires_at"
            case user
        }

        var tokens: AuthTokens {
            let expiry: Date
            if let expiresAt {
                expiry = Date(timeIntervalSince1970: expiresAt)
            } else {
                expiry = Date.now.addingTimeInterval(expiresIn ?? 3600)
            }
            return AuthTokens(accessToken: accessToken, refreshToken: refreshToken, expiresAt: expiry, userId: user.id, email: user.email)
        }
    }

    /// `POST /auth/v1/token?grant_type=password`.
    func signIn(email: String, password: String) async throws -> AuthTokens {
        let body = try JSONEncoder().encode(["email": email, "password": password])
        let request = Request(method: "POST", path: "/auth/v1/token", query: [QueryItem(name: "grant_type", value: "password")], body: body, authorized: false)
        do {
            let response: TokenResponse = try await send(request)
            let newTokens = response.tokens
            store(newTokens)
            return newTokens
        } catch SupabaseError.http(let status, _, _) where status == 400 || status == 401 {
            throw SupabaseError.invalidCredentials
        }
    }

    /// `POST /auth/v1/recover`: emails a password-reset link.
    func recoverPassword(email: String) async throws {
        let body = try JSONEncoder().encode(["email": email])
        try await sendIgnoringBody(Request(method: "POST", path: "/auth/v1/recover", body: body, authorized: false))
    }

    /// `POST /auth/v1/logout`, then forgets the tokens whatever the server says.
    func signOut() async {
        if tokens != nil {
            try? await sendIgnoringBody(Request(method: "POST", path: "/auth/v1/logout"))
        }
        store(nil)
    }

    /// A valid access token, refreshing it when it expires within a minute.
    func validAccessToken() async throws -> String {
        guard let current = tokens else { throw SupabaseError.notSignedIn }
        if current.expiresAt.timeIntervalSinceNow > 60 { return current.accessToken }
        return try await refreshTokens().accessToken
    }

    /// `POST /auth/v1/token?grant_type=refresh_token`. Concurrent callers share one refresh.
    @discardableResult
    func refreshTokens() async throws -> AuthTokens {
        if let refreshTask { return try await refreshTask.value }
        guard let refreshToken = tokens?.refreshToken else { throw SupabaseError.notSignedIn }
        let task = Task { try await self.performRefresh(refreshToken: refreshToken) }
        refreshTask = task
        defer { refreshTask = nil }
        do {
            let newTokens = try await task.value
            store(newTokens)
            return newTokens
        } catch SupabaseError.http(let status, _, _) where (400...403).contains(status) {
            // The refresh token is no longer valid: the person must sign in again.
            store(nil)
            throw SupabaseError.notSignedIn
        }
    }

    private func performRefresh(refreshToken: String) async throws -> AuthTokens {
        let body = try JSONEncoder().encode(["refresh_token": refreshToken])
        let request = Request(method: "POST", path: "/auth/v1/token", query: [QueryItem(name: "grant_type", value: "refresh_token")], body: body, authorized: false)
        let response: TokenResponse = try await send(request)
        return response.tokens
    }

    private func store(_ newTokens: AuthTokens?) {
        tokens = newTokens
        if let newTokens, let data = try? JSONEncoder().encode(newTokens) {
            Keychain.set(data, account: Self.keychainAccount)
        } else {
            Keychain.delete(account: Self.keychainAccount)
        }
    }

    private static func loadTokens() -> AuthTokens? {
        guard let data = Keychain.get(account: keychainAccount) else { return nil }
        return try? JSONDecoder().decode(AuthTokens.self, from: data)
    }

    // MARK: - PostgREST, RPC, functions, storage

    /// `GET /rest/v1/<table>?<query>`.
    func select<T: Decodable & Sendable>(_ table: String, query: [QueryItem]) async throws -> [T] {
        try await send(Request(method: "GET", path: "/rest/v1/\(table)", query: query))
    }

    /// `POST /rest/v1/<table>?on_conflict=…` with `Prefer: resolution=merge-duplicates,return=minimal`.
    func upsert(_ table: String, body: Data, onConflict: String) async throws {
        try await sendIgnoringBody(Request(
            method: "POST",
            path: "/rest/v1/\(table)",
            query: [QueryItem(name: "on_conflict", value: onConflict)],
            headers: ["Prefer": "resolution=merge-duplicates,return=minimal"],
            body: body
        ))
    }

    /// `POST /rest/v1/<table>?select=…` with `Prefer: return=representation`: inserts and returns rows.
    func insert<T: Decodable & Sendable>(_ table: String, body: Data, select: String) async throws -> [T] {
        try await send(Request(
            method: "POST",
            path: "/rest/v1/\(table)",
            query: [QueryItem(name: "select", value: select)],
            headers: ["Prefer": "return=representation"],
            body: body
        ))
    }

    /// `PATCH /rest/v1/<table>?<filters>` with `Prefer: return=minimal` (row-level security decides
    /// which rows change).
    func update(_ table: String, body: Data, filters: [QueryItem]) async throws {
        try await sendIgnoringBody(Request(
            method: "PATCH",
            path: "/rest/v1/\(table)",
            query: filters,
            headers: ["Prefer": "return=minimal"],
            body: body
        ))
    }

    /// `POST /rest/v1/rpc/<name>`.
    func rpc<T: Decodable & Sendable>(_ name: String, params: Data) async throws -> T {
        try await send(Request(method: "POST", path: "/rest/v1/rpc/\(name)", body: params))
    }

    /// `POST /functions/v1/<name>`.
    func invokeFunction<T: Decodable & Sendable>(_ name: String, body: Data) async throws -> T {
        try await send(Request(method: "POST", path: "/functions/v1/\(name)", body: body))
    }

    /// `POST /storage/v1/object/<bucket>/<path>` (overwrites an existing file).
    func upload(bucket: String, path: String, data: Data, contentType: String) async throws {
        try await sendIgnoringBody(Request(
            method: "POST",
            path: "/storage/v1/object/\(bucket)/\(path)",
            headers: ["Content-Type": contentType, "x-upsert": "true"],
            body: data
        ))
    }

    /// `DELETE /storage/v1/object/<bucket>` with `{"prefixes": [paths]}`.
    func removeObjects(bucket: String, paths: [String]) async throws {
        let body = try JSONEncoder().encode(["prefixes": paths])
        try await sendIgnoringBody(Request(method: "DELETE", path: "/storage/v1/object/\(bucket)", body: body))
    }

    /// `POST /storage/v1/object/sign/<bucket>/<path>` → a URL that works without the token for `expiresIn` seconds.
    func signedURL(bucket: String, path: String, expiresIn: Int) async throws -> URL {
        struct Signed: Decodable, Sendable {
            var signedURL: String?
            var signedUrl: String?
        }
        let body = try JSONEncoder().encode(["expiresIn": expiresIn])
        let response: Signed = try await send(Request(method: "POST", path: "/storage/v1/object/sign/\(bucket)/\(path)", body: body))
        guard let relative = response.signedURL ?? response.signedUrl else { throw SupabaseError.decoding("No signed URL") }
        // The API answers with a path like "/object/sign/<bucket>/<path>?token=…" under /storage/v1.
        let full = relative.hasPrefix("http") ? relative : config.url.absoluteString + "/storage/v1" + (relative.hasPrefix("/") ? "" : "/") + relative
        guard let url = URL(string: full) else { throw SupabaseError.decoding("Bad signed URL") }
        return url
    }

    /// `GET /storage/v1/object/authenticated/<bucket>/<path>`.
    func download(bucket: String, path: String) async throws -> Data {
        try await sendRaw(Request(method: "GET", path: "/storage/v1/object/authenticated/\(bucket)/\(path)"))
    }

    // MARK: - Transport

    func send<T: Decodable & Sendable>(_ request: Request) async throws -> T {
        let data = try await sendRaw(request)
        do {
            return try JSONDecoder().decode(T.self, from: data.isEmpty ? Data("null".utf8) : data)
        } catch {
            throw SupabaseError.decoding("Unexpected response from Supabase: \(error.localizedDescription)")
        }
    }

    func sendIgnoringBody(_ request: Request) async throws {
        _ = try await sendRaw(request)
    }

    private func sendRaw(_ request: Request, isRetry: Bool = false) async throws -> Data {
        var urlRequest = URLRequest(url: try makeURL(request))
        urlRequest.httpMethod = request.method
        urlRequest.httpBody = request.body
        urlRequest.timeoutInterval = 30
        urlRequest.setValue(config.anonKey, forHTTPHeaderField: "apikey")
        urlRequest.setValue("application/json", forHTTPHeaderField: "Accept")
        if request.body != nil {
            urlRequest.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }
        for (name, value) in request.headers {
            urlRequest.setValue(value, forHTTPHeaderField: name)
        }
        if request.authorized {
            let token = try await validAccessToken()
            urlRequest.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: urlRequest)
        } catch {
            throw SupabaseError.network(error.localizedDescription)
        }
        guard let http = response as? HTTPURLResponse else {
            throw SupabaseError.network("No HTTP response")
        }
        if (200..<300).contains(http.statusCode) { return data }

        if http.statusCode == 401, request.authorized, !isRetry {
            try await refreshTokens()
            return try await sendRaw(request, isRetry: true)
        }
        throw Self.httpError(status: http.statusCode, data: data)
    }

    private func makeURL(_ request: Request) throws -> URL {
        let base = config.url.absoluteString
        guard var components = URLComponents(string: base + request.path) else {
            throw SupabaseError.network("Bad URL: \(request.path)")
        }
        if !request.query.isEmpty {
            components.percentEncodedQuery = request.query
                .map { "\(Self.encode($0.name))=\(Self.encode($0.value))" }
                .joined(separator: "&")
        }
        guard let url = components.url else { throw SupabaseError.network("Bad URL: \(request.path)") }
        return url
    }

    /// Percent-encodes a query value. `+` must be encoded, or PostgREST reads it as a space
    /// (timestamps like `2026-11-29T10:00:00+00:00`).
    private static func encode(_ value: String) -> String {
        var allowed = CharacterSet.urlQueryAllowed
        allowed.remove(charactersIn: "+&=#?/")
        return value.addingPercentEncoding(withAllowedCharacters: allowed) ?? value
    }

    private static func httpError(status: Int, data: Data) -> SupabaseError {
        struct Body: Decodable {
            var message: String?
            var msg: String?
            var error: String?
            var errorDescription: String?
            var code: String?
            var errorCode: String?

            enum CodingKeys: String, CodingKey {
                case message, msg, error, code
                case errorDescription = "error_description"
                case errorCode = "error_code"
            }

            init(from decoder: any Decoder) throws {
                let c = try decoder.container(keyedBy: CodingKeys.self)
                message = try? c.decodeIfPresent(String.self, forKey: .message)
                msg = try? c.decodeIfPresent(String.self, forKey: .msg)
                error = try? c.decodeIfPresent(String.self, forKey: .error)
                errorDescription = try? c.decodeIfPresent(String.self, forKey: .errorDescription)
                // GoTrue sends `code` as a number, PostgREST as a string.
                code = (try? c.decodeIfPresent(String.self, forKey: .code)) ?? nil
                errorCode = try? c.decodeIfPresent(String.self, forKey: .errorCode)
            }
        }
        let body = try? JSONDecoder().decode(Body.self, from: data)
        let message = body?.message ?? body?.msg ?? body?.errorDescription ?? body?.error
            ?? HTTPURLResponse.localizedString(forStatusCode: status)
        return .http(status: status, code: body?.errorCode ?? body?.code, message: message)
    }
}
