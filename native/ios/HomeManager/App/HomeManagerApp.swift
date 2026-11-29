import SwiftData
import SwiftUI

@main
struct HomeManagerApp: App {
    @State private var services = AppServices()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(services)
                .environment(services.store)
                .environment(services.auth)
                .environment(services.sync)
        }
    }
}

/// Creates and wires the app's services once per process. All windows (iPad multitasking,
/// Stage Manager) share them, so every window shows the same data.
@Observable
@MainActor
final class AppServices {
    let container: ModelContainer
    let config: SupabaseConfig?
    let client: SupabaseClient?
    let store: HouseholdStore
    let sync: SyncService
    let auth: AuthService
    let files: FileService

    init(inMemory: Bool = false, config: SupabaseConfig? = SupabaseConfig.fromBundle()) {
        container = LocalDatabase.makeContainer(inMemory: inMemory)
        self.config = config
        let client = config.map { SupabaseClient(config: $0) }
        self.client = client
        let store = HouseholdStore(container: container)
        let sync = SyncService(store: store, client: client)
        self.store = store
        self.sync = sync
        auth = AuthService(client: client, store: store, sync: sync)
        files = FileService(client: client)
        store.onLocalChange = { [weak sync] in sync?.scheduleSync() }
        sync.onSignedOut = { [weak auth] in auth?.handle(SupabaseError.notSignedIn) }
    }

    var isPreview: Bool { client == nil }
}
