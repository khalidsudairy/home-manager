import SwiftUI

enum AppTab: String, Hashable, CaseIterable {
    case home, staff, expenses, assets, more
}

/// iOS 26 tab bar (Liquid Glass) that becomes a sidebar on iPad and in wide windows.
/// Staff logins never see the Staff tab (salaries, loans and papers are Admin-only).
struct MainTabView: View {
    @Environment(AuthService.self) private var auth
    @Environment(AppServices.self) private var services
    @SceneStorage("selectedTab") private var selection: AppTab = .home
    @State private var openAsset: String?

    var body: some View {
        TabView(selection: $selection) {
            Tab(L.t("tabHome"), systemImage: "house", value: AppTab.home) {
                HomeView(selection: $selection)
            }
            if auth.isAdmin {
                Tab(L.t("tabStaff"), systemImage: "person.2", value: AppTab.staff) {
                    StaffSplitView()
                }
            }
            Tab(L.t("tabExpenses"), systemImage: "creditcard", value: AppTab.expenses) {
                ExpensesSplitView()
            }
            Tab(L.t("tabAssets"), systemImage: "shippingbox", value: AppTab.assets) {
                AssetsSplitView(selectedID: $openAsset)
            }
            Tab(L.t("tabMore"), systemImage: "ellipsis.circle", value: AppTab.more) {
                MoreSplitView()
            }
        }
        .tabViewStyle(.sidebarAdaptable)
        .tabBarMinimizeBehavior(.onScrollDown)
        .onAppear {
            if !auth.isAdmin && selection == .staff { selection = .home }
        }
        .onOpenURL { openLink($0) }
        .onChange(of: services.notifications.openedLink, initial: true) { _, link in
            guard let link else { return }
            services.notifications.openedLink = nil
            openLink(link)
        }
    }

    /// Asset links (QR stickers, reminders) open the asset; other reminders open Home.
    private func openLink(_ url: URL) {
        if let id = DeepLink.assetID(from: url) {
            selection = .assets
            openAsset = id
        } else if url.scheme == "homemanager" && url.host() == "home" {
            selection = .home
        }
    }
}

/// "Switch location": one toolbar menu listing All properties and each property, with a checkmark
/// on the current one, and "Add property" for Admins. A system `Menu` in the toolbar, so it gets
/// Liquid Glass. The choice is global (`Preferences.activeProperty`). Hidden with one property —
/// use `.locationToolbar()` or check `PropertyMenu.isNeeded`.
struct PropertyMenu: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var showAddProperty = false

    @MainActor
    static func isNeeded(_ store: HouseholdStore) -> Bool { store.data.properties.count > 1 }

    var body: some View {
        @Bindable var store = store
        Menu {
            Picker(L.t("propertiesTitle"), selection: $store.activeProperty) {
                Label(L.t("allProperties"), systemImage: "square.grid.2x2").tag(Preferences.allProperties)
                ForEach(store.data.properties) { property in
                    Label(PropertyName.of(property), systemImage: Symbols.property(property.kind)).tag(property.id)
                }
            }
            .pickerStyle(.inline)
            if auth.isAdmin {
                Divider()
                Button { showAddProperty = true } label: {
                    Label(L.t("addProperty"), systemImage: "plus")
                }
            }
        } label: {
            HStack(spacing: 5) {
                Image(systemName: currentIcon)
                Text(currentTitle)
                    .lineLimit(1)
                Image(systemName: "chevron.down")
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(.secondary)
            }
        }
        .accessibilityLabel(L.t("switchLocation"))
        .accessibilityValue(currentTitle)
        .sheet(isPresented: $showAddProperty) { AddPropertySheet() }
    }

    private var currentTitle: String {
        store.property(store.effectivePropertyFilter).map(PropertyName.of) ?? L.t("allProperties")
    }

    private var currentIcon: String {
        store.property(store.effectivePropertyFilter).map { Symbols.property($0.kind) } ?? "square.grid.2x2"
    }
}

private struct LocationToolbar: ViewModifier {
    @Environment(HouseholdStore.self) private var store

    func body(content: Content) -> some View {
        content.toolbar {
            if PropertyMenu.isNeeded(store) {
                ToolbarItem(placement: .topBarTrailing) { PropertyMenu() }
            }
        }
    }
}

extension View {
    /// Adds the "switch location" menu to the trailing side of the navigation bar.
    func locationToolbar() -> some View {
        modifier(LocationToolbar())
    }
}

enum PropertyName {
    /// What the person typed, or the kind in the current language ("Farm" / "المزرعة").
    static func of(_ property: Property) -> String {
        property.name.isEmpty ? L.t("kind_\(property.kind.rawValue)") : property.name
    }

    @MainActor
    static func of(id: String, in store: HouseholdStore) -> String {
        store.property(id).map(of) ?? "—"
    }
}
