import SwiftUI

enum AppTab: String, Hashable, CaseIterable {
    case home, staff, expenses, assets, more
}

/// iOS 26 tab bar (Liquid Glass) that becomes a sidebar on iPad and in wide windows.
/// Staff logins never see the Staff tab (salaries, loans and papers are Admin-only).
struct MainTabView: View {
    @Environment(AuthService.self) private var auth
    @SceneStorage("selectedTab") private var selection: AppTab = .home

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
                AssetsSplitView()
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
    }
}

/// The property switcher (All / Home / Farm …) as a toolbar menu. It scales to any number of
/// properties, and the toolbar gives it Liquid Glass.
struct PropertyMenu: View {
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        @Bindable var store = store
        Menu {
            Picker(L.t("propertiesTitle"), selection: $store.activeProperty) {
                Label(L.t("allProperties"), systemImage: "square.grid.2x2").tag(Preferences.allProperties)
                ForEach(store.data.properties) { property in
                    Label(PropertyName.of(property), systemImage: Symbols.property(property.kind)).tag(property.id)
                }
            }
        } label: {
            Label(currentTitle, systemImage: currentIcon)
                .labelStyle(.titleAndIcon)
        }
        .accessibilityLabel(L.t("propertiesTitle"))
        .accessibilityValue(currentTitle)
    }

    private var currentTitle: String {
        store.property(store.effectivePropertyFilter).map(PropertyName.of) ?? L.t("allProperties")
    }

    private var currentIcon: String {
        store.property(store.effectivePropertyFilter).map { Symbols.property($0.kind) } ?? "square.grid.2x2"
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
