import SwiftUI

enum MoreSection: String, Hashable, CaseIterable, Identifiable {
    case maintenance, providers, projects, inventory, shopping, calendar, tasks, activity, settings
    var id: String { rawValue }

    var title: String {
        switch self {
        case .maintenance: L.t("maintenance")
        case .providers: L.t("providers")
        case .projects: L.t("projects")
        case .inventory: L.t("segStock")
        case .shopping: L.t("segShopping")
        case .calendar: L.t("staffCalendar")
        case .tasks: L.t("staffTasks")
        case .activity: L.t("activityLog")
        case .settings: L.t("profileTitle")
        }
    }

    var symbol: String {
        switch self {
        case .maintenance: "wrench.and.screwdriver"
        case .providers: "person.crop.rectangle.stack"
        case .projects: "hammer"
        case .inventory: "shippingbox"
        case .shopping: "cart"
        case .calendar: "calendar"
        case .tasks: "checklist"
        case .activity: "clock.arrow.circlepath"
        case .settings: "gearshape"
        }
    }

    /// Staff see inventory, shopping and settings only.
    var staffCanSee: Bool { self == .inventory || self == .shopping || self == .settings }
}

/// More: Maintenance, Service providers, Projects, Inventory, Shopping list and Settings.
/// A sidebar list with the section in the detail column on wide screens.
struct MoreSplitView: View {
    @Environment(AuthService.self) private var auth
    @State private var selection: MoreSection?

    var body: some View {
        NavigationSplitView {
            List(selection: $selection) {
                Section {
                    ForEach([MoreSection.maintenance, .providers, .projects].filter { auth.isAdmin || $0.staffCanSee }) { section in
                        NavigationLink(value: section) { Label(section.title, systemImage: section.symbol) }
                    }
                }
                Section {
                    ForEach([MoreSection.inventory, .shopping]) { section in
                        NavigationLink(value: section) { Label(section.title, systemImage: section.symbol) }
                    }
                }
                if auth.isAdmin {
                    Section {
                        ForEach([MoreSection.calendar, .tasks]) { section in
                            NavigationLink(value: section) { Label(section.title, systemImage: section.symbol) }
                        }
                    }
                }
                Section {
                    if auth.isAdmin {
                        NavigationLink(value: MoreSection.activity) {
                            Label(MoreSection.activity.title, systemImage: MoreSection.activity.symbol)
                        }
                    }
                    NavigationLink(value: MoreSection.settings) {
                        Label(MoreSection.settings.title, systemImage: MoreSection.settings.symbol)
                    }
                }
            }
            .navigationTitle(L.t("tabMore"))
        } detail: {
            NavigationStack {
                Group {
                    switch selection {
                    case .maintenance?: MaintenanceListView()
                    case .providers?: ProvidersListView()
                    case .projects?: ProjectsListView()
                    case .inventory?: InventoryView()
                    case .shopping?: ShoppingListView()
                    case .calendar?: StaffCalendarView()
                    case .tasks?: StaffTasksScreen()
                    case .activity?: ActivityView()
                    case .settings?: SettingsView()
                    case nil:
                        ContentUnavailableView(L.t("tabMore"), systemImage: "ellipsis.circle", description: Text(L.t("pickSection")))
                    }
                }
                .appRouteDestinations()
            }
        }
    }
}
