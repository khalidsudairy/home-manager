import Foundation
import Observation

/// Sign-in for Admins (email + password) and Staff (username + 6-digit PIN), household setup,
/// and the Admin-only staff-login function. Without Supabase keys it runs in preview mode:
/// any email and password work and the app shows the sample household.
@Observable
@MainActor
final class AuthService {
    enum Phase: Equatable {
        case signedOut
        /// Signed in to Supabase, but this login doesn't belong to a household yet.
        case needsHousehold(email: String)
        case signedIn
    }

    private(set) var phase: Phase = .signedOut
    private(set) var session: AccountSession?

    let client: SupabaseClient?
    private let store: HouseholdStore
    private let sync: SyncService

    static let staffEmailDomain = "staff.home-manager.invalid"

    init(client: SupabaseClient?, store: HouseholdStore, sync: SyncService) {
        self.client = client
        self.store = store
        self.sync = sync
        if let saved = Defaults.load(AccountSession.self, key: Defaults.Keys.session), saved.isPreview == (client == nil) {
            session = saved
            phase = .signedIn
            store.useHousehold(saved.householdId, seedSample: saved.isPreview)
            sync.activate(householdId: saved.isPreview ? nil : saved.householdId)
        }
    }

    var isPreview: Bool { client == nil }
    var isAdmin: Bool { session?.isAdmin ?? false }

    /// The name written on records this person creates ("Paid by", "Added by").
    var displayName: String {
        guard let session else { return "" }
        if !session.displayName.isEmpty { return session.displayName }
        return session.email.split(separator: "@").first.map { String($0) } ?? session.email
    }

    /// `<username>@staff.home-manager.invalid` (docs/DATA_MODEL.md › Sign-in).
    static func staffEmail(username: String) -> String {
        "\(normalizedUsername(username))@\(staffEmailDomain)"
    }

    static func normalizedUsername(_ username: String) -> String {
        username.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
    }

    static func isValidPIN(_ pin: String) -> Bool {
        pin.count == 6 && pin.allSatisfy { $0.isASCII && $0.isNumber }
    }

    static func isValidUsername(_ username: String) -> Bool {
        let name = normalizedUsername(username)
        return name.count >= 3 && name.range(of: #"^[a-z0-9._-]+$"#, options: .regularExpression) != nil
    }

    // MARK: - Sign in

    func signInAdmin(email: String, password: String) async throws {
        let email = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !email.isEmpty, !password.isEmpty else { throw AuthError.missingFields }
        guard let client else {
            finish(AccountSession(email: email, role: .admin, displayName: "", householdId: AccountSession.previewHouseholdId,
                                  propertyIds: [], isPreview: true))
            return
        }
        let tokens = try await client.signIn(email: email, password: password)
        try await loadMembership(tokens: tokens, email: email)
    }

    func signInStaff(username: String, pin: String) async throws {
        guard Self.isValidUsername(username) else { throw AuthError.badUsername }
        guard Self.isValidPIN(pin) else { throw AuthError.badPIN }
        guard let client else {
            // Preview: sign in as the sample cook, or the staff member with that username.
            let name = Self.normalizedUsername(username)
            let person = store.data.staff.first { $0.username == name } ?? store.data.staff.first { $0.role == .cook } ?? store.data.staff.first
            finish(AccountSession(email: Self.staffEmail(username: username), role: .staff, displayName: person?.name ?? name,
                                  householdId: AccountSession.previewHouseholdId, staffId: person?.id,
                                  propertyIds: person?.propertyIds ?? [], isPreview: true))
            return
        }
        let tokens = try await client.signIn(email: Self.staffEmail(username: username), password: pin)
        try await loadMembership(tokens: tokens, email: Self.staffEmail(username: username))
    }

    func sendPasswordReset(email: String) async throws {
        let email = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !email.isEmpty else { throw AuthError.missingFields }
        guard let client else { return }
        try await client.recoverPassword(email: email)
    }

    private func loadMembership(tokens: AuthTokens, email: String) async throws {
        guard let client else { return }
        let rows: [MemberRow] = try await client.select("household_members", query: [
            .init(name: "select", value: "household_id,role,display_name,staff_id,property_ids"),
            .init(name: "user_id", value: "eq.\(tokens.userId)"),
            .init(name: "limit", value: "1"),
        ])
        guard let member = rows.first else {
            phase = .needsHousehold(email: email)
            session = nil
            return
        }
        let households: [HouseholdRow] = (try? await client.select("households", query: [
            .init(name: "select", value: "name,name_ar"),
            .init(name: "id", value: "eq.\(member.householdId)"),
        ])) ?? []
        if let household = households.first {
            store.preferences.householdName = household.name
            store.preferences.householdNameAr = household.nameAr ?? ""
        }
        finish(AccountSession(
            email: tokens.email ?? email,
            userId: tokens.userId,
            role: member.role == "admin" ? .admin : .staff,
            displayName: member.displayName,
            householdId: member.householdId,
            staffId: member.staffId,
            propertyIds: member.propertyIds ?? [],
            isPreview: false
        ))
        await loadUserSettings()
    }

    private func finish(_ newSession: AccountSession) {
        session = newSession
        Defaults.save(newSession, key: Defaults.Keys.session)
        store.useHousehold(newSession.householdId, seedSample: newSession.isPreview)
        phase = .signedIn
        sync.activate(householdId: newSession.isPreview ? nil : newSession.householdId)
        Task { await sync.syncNow() }
    }

    // MARK: - Household names

    /// `saveHouseholdNames` in sync/auth.ts: connected Admins update `households` (name and
    /// name_ar), then the names are kept on this device. In sample-data mode only the device copy.
    func saveHouseholdNames(name: String, nameAr: String) async throws {
        let name = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let nameAr = nameAr.trimmingCharacters(in: .whitespacesAndNewlines)
        if let client, let session, !session.isPreview {
            let body = try JSONEncoder().encode(HouseholdNamesPatch(name: name, nameAr: nameAr))
            try await client.update("households", body: body, filters: [.init(name: "id", value: "eq.\(session.householdId)")])
        }
        store.preferences.householdName = name
        store.preferences.householdNameAr = nameAr
    }

    // MARK: - Household setup (first Admin sign-in)

    /// `rpc('create_household', {household_name, admin_name})`, then adds the starting property
    /// (`prop-home`, as on the web) and the built-in expense categories and pushes them right away.
    func createHousehold(name: String, adminName: String) async throws {
        guard let client, case .needsHousehold(let email) = phase, let tokens = await client.currentTokens else {
            throw SupabaseError.notSignedIn
        }
        let params = try JSONEncoder().encode(["household_name": name, "admin_name": adminName])
        let householdId: String = try await client.rpc("create_household", params: params)
        store.preferences.householdName = name
        store.preferences.householdNameAr = ""
        finish(AccountSession(email: tokens.email ?? email, userId: tokens.userId, role: .admin, displayName: adminName,
                              householdId: householdId, propertyIds: [], isPreview: false))
        // Saved (not just shown) so the first sync pushes them: staff point at the starting property
        // as their main property, so other Admins and the other apps need it on the server.
        store.batch {
            store.save(Property.startingHome)
            for category in BuiltInCategories.all() { store.save(category) }
        }
        await sync.syncNow()
    }

    /// `rpc('accept_invite', {invite_code, member_name})` to join a household as an Admin.
    func acceptInvite(code: String, memberName: String) async throws {
        guard let client, case .needsHousehold(let email) = phase, let tokens = await client.currentTokens else {
            throw SupabaseError.notSignedIn
        }
        let params = try JSONEncoder().encode(["invite_code": code.trimmingCharacters(in: .whitespaces), "member_name": memberName])
        let _: String = try await client.rpc("accept_invite", params: params)
        try await loadMembership(tokens: tokens, email: email)
    }

    // MARK: - Sign out

    func signOut() async {
        if let session, !session.isPreview {
            // Push what we can, then remove this household's data from the device.
            await sync.syncNow()
            await client?.signOut()
            store.wipeLocalData()
        }
        sync.activate(householdId: nil)
        session = nil
        Defaults.remove(key: Defaults.Keys.session)
        phase = .signedOut
    }

    /// Back to the sign-in screen from household setup.
    func cancelHouseholdSetup() async {
        await client?.signOut()
        phase = .signedOut
    }

    /// Called when a request finds the tokens are no longer valid.
    func handle(_ error: any Error) {
        if case SupabaseError.notSignedIn = error, session?.isPreview == false {
            session = nil
            Defaults.remove(key: Defaults.Keys.session)
            phase = .signedOut
        }
    }

    // MARK: - Appearance in user_settings

    private func loadUserSettings() async {
        guard let client, let userId = session?.userId else { return }
        let rows: [UserSettingsRow] = (try? await client.select("user_settings", query: [
            .init(name: "select", value: "accent,mode,lang"),
            .init(name: "user_id", value: "eq.\(userId)"),
        ])) ?? []
        if let row = rows.first {
            if let accent = AccentKey(rawValue: row.accent) { store.preferences.accent = accent }
            if let mode = AppearanceMode(rawValue: row.mode) { store.preferences.mode = mode }
        }
    }

    /// Saves the appearance to the account so it follows the person to every device.
    func saveUserSettings() {
        guard let client, let userId = session?.userId, session?.isPreview == false else { return }
        let row = UserSettingsRow(userId: userId, accent: store.preferences.accent.rawValue,
                                  mode: store.preferences.mode.rawValue, lang: AppLanguage.current.rawValue)
        Task {
            do {
                let body = try JSONEncoder().encode([row])
                try await client.upsert("user_settings", body: body, onConflict: "user_id")
            } catch {
                AppLog.auth.error("Saving appearance failed: \(error.localizedDescription)")
            }
        }
    }

    // MARK: - Invites and the activity log

    /// Creates an invite code for another Admin (`household_invites`; the server fills in the code).
    func createInvite() async throws -> String {
        guard let client, let householdId = session?.householdId, session?.isPreview == false else { throw SupabaseError.notConfigured }
        let body = try JSONEncoder().encode([["household_id": householdId]])
        let rows: [InviteRow] = try await client.insert("household_invites", body: body, select: "code")
        guard let code = rows.first?.code else { throw SupabaseError.decoding("No invite code returned") }
        return code
    }

    struct ActivityItem: Identifiable, Sendable {
        var id: Int
        var who: String
        var collection: String
        var recordId: String
        var action: String
        var at: Date?
    }

    /// The server's activity log (Admins only), newest first, with member names.
    func loadActivity(limit: Int = 200) async throws -> [ActivityItem] {
        guard let client, let householdId = session?.householdId, session?.isPreview == false else { return [] }
        let rows: [ActivityRow] = try await client.select("activity", query: [
            .init(name: "select", value: "id,user_id,collection,record_id,action,at"),
            .init(name: "household_id", value: "eq.\(householdId)"),
            .init(name: "order", value: "at.desc"),
            .init(name: "limit", value: String(limit)),
        ])
        let members: [MemberNameRow] = (try? await client.select("household_members", query: [
            .init(name: "select", value: "user_id,display_name"),
            .init(name: "household_id", value: "eq.\(householdId)"),
        ])) ?? []
        let names = Dictionary(members.map { ($0.userId, $0.displayName) }, uniquingKeysWith: { a, _ in a })
        return rows.map { row in
            let name = row.userId.flatMap { names[$0] }.flatMap { $0.isEmpty ? nil : $0 } ?? "—"
            return ActivityItem(id: row.id, who: name, collection: row.collection, recordId: row.recordId, action: row.action,
                                at: Fmt.timestamp(row.at))
        }
    }

    // MARK: - Staff logins (Admin only, `staff-login` edge function)

    func createStaffLogin(for staff: Staff, username: String, pin: String) async throws {
        guard let client else { throw SupabaseError.notConfigured }
        guard Self.isValidUsername(username) else { throw AuthError.badUsername }
        guard Self.isValidPIN(pin) else { throw AuthError.badPIN }
        let body = try JSONEncoder().encode(StaffLoginRequest(action: "create", staffId: staff.id, username: Self.normalizedUsername(username),
                                                              pin: pin, propertyIds: staff.propertyIds, displayName: staff.name))
        let result: StaffLoginResult = try await client.invokeFunction("staff-login", body: body)
        var updated = staff
        updated.userId = result.userId
        updated.username = result.username ?? Self.normalizedUsername(username)
        store.save(updated)
    }

    func resetStaffPIN(for staff: Staff, pin: String) async throws {
        guard let client else { throw SupabaseError.notConfigured }
        guard Self.isValidPIN(pin) else { throw AuthError.badPIN }
        let body = try JSONEncoder().encode(StaffLoginRequest(action: "reset_pin", staffId: staff.id, pin: pin))
        let _: StaffLoginResult = try await client.invokeFunction("staff-login", body: body)
    }

    func removeStaffLogin(for staff: Staff) async throws {
        guard let client else { throw SupabaseError.notConfigured }
        let body = try JSONEncoder().encode(StaffLoginRequest(action: "remove", staffId: staff.id))
        let _: StaffLoginResult = try await client.invokeFunction("staff-login", body: body)
        var updated = staff
        updated.userId = nil
        updated.username = nil
        store.save(updated)
    }
}

enum AuthError: Error, LocalizedError {
    case missingFields, badUsername, badPIN

    var errorDescription: String? {
        switch self {
        case .missingFields: L.t("signInError")
        case .badUsername: L.t("usernameInvalid")
        case .badPIN: L.t("pinInvalid")
        }
    }
}

// MARK: - Wire formats

private struct MemberRow: Decodable, Sendable {
    var householdId: String
    var role: String
    var displayName: String
    var staffId: String?
    var propertyIds: [String]?

    enum CodingKeys: String, CodingKey {
        case householdId = "household_id"
        case role
        case displayName = "display_name"
        case staffId = "staff_id"
        case propertyIds = "property_ids"
    }
}

private struct HouseholdRow: Decodable, Sendable {
    var name: String
    var nameAr: String?

    enum CodingKeys: String, CodingKey {
        case name
        case nameAr = "name_ar"
    }
}

private struct HouseholdNamesPatch: Encodable, Sendable {
    var name: String
    var nameAr: String

    enum CodingKeys: String, CodingKey {
        case name
        case nameAr = "name_ar"
    }
}

private struct UserSettingsRow: Codable, Sendable {
    var userId: String?
    var accent: String
    var mode: String
    var lang: String

    enum CodingKeys: String, CodingKey {
        case userId = "user_id"
        case accent, mode, lang
    }
}

private struct StaffLoginResult: Decodable, Sendable {
    var userId: String?
    var username: String?
    var ok: Bool?
}

private struct StaffLoginRequest: Encodable, Sendable {
    var action: String
    var staffId: String
    var username: String?
    var pin: String?
    var propertyIds: [String]?
    var displayName: String?
}

private struct InviteRow: Decodable, Sendable {
    var code: String
}

private struct ActivityRow: Decodable, Sendable {
    var id: Int
    var userId: String?
    var collection: String
    var recordId: String
    var action: String
    var at: String

    enum CodingKeys: String, CodingKey {
        case id, collection, action, at
        case userId = "user_id"
        case recordId = "record_id"
    }
}

private struct MemberNameRow: Decodable, Sendable {
    var userId: String
    var displayName: String

    enum CodingKeys: String, CodingKey {
        case userId = "user_id"
        case displayName = "display_name"
    }
}
