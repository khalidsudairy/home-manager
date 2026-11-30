import SwiftUI

/// Activity log (settings/activity.tsx): who added, changed or deleted what, from the server's
/// `activity` table (Admins only). Without a connected account there's nothing to show.
struct ActivityView: View {
    @Environment(AuthService.self) private var auth
    @Environment(HouseholdStore.self) private var store
    @State private var items: [AuthService.ActivityItem] = []
    @State private var loading = false
    @State private var error: String?

    var body: some View {
        List {
            if let error {
                Text(error).foregroundStyle(Palette.danger)
            }
            if items.isEmpty && !loading {
                Text(L.t("activityEmpty")).foregroundStyle(Palette.muted)
            }
            ForEach(items) { item in
                // Built in steps: one long expression risks "unable to type-check in reasonable time".
                let title: String = "\(item.who) \(L.t("act_\(item.action)")) · \(collectionLabel(item.collection))"
                let when: String? = item.at.map { "\(Fmt.date(Dates.toISODate($0))) · \(Fmt.time($0))" }
                let parts: [String?] = [recordLabel(item), when]
                let subtitle: String = parts.compactMap { $0 }.joined(separator: " · ")
                InfoRow(title: title, subtitle: subtitle) {
                    IconTile(systemImage: item.action == "delete" ? "trash" : item.action == "add" ? "plus" : "pencil",
                             tone: item.action == "delete" ? .danger : .neutral)
                }
            }
        }
        .overlay { if loading && items.isEmpty { ProgressView() } }
        .navigationTitle(L.t("activityLog"))
        .refreshable { await load() }
        .task { await load() }
    }

    private func load() async {
        guard !auth.isPreview else { return }
        loading = true
        defer { loading = false }
        do {
            items = try await auth.loadActivity()
            error = nil
        } catch {
            self.error = error.localizedDescription
        }
    }

    /// "Salaries", "Assets"… (web keys `coll_<state key>`; Swift case names match those keys).
    private func collectionLabel(_ name: String) -> String {
        guard let key = CollectionKey(rawValue: name) else { return name }
        return L.t("coll_\(String(describing: key))")
    }

    /// A readable name for the record when this device has it.
    private func recordLabel(_ item: AuthService.ActivityItem) -> String? {
        guard let key = CollectionKey(rawValue: item.collection) else { return nil }
        let data = store.data
        switch key {
        case .staff: return data.staff.first { $0.id == item.recordId }?.name
        case .assets: return data.assets.first { $0.id == item.recordId }?.name
        case .stores: return data.stores.first { $0.id == item.recordId }?.name
        case .providers: return data.providers.first { $0.id == item.recordId }?.name
        case .projects: return data.projects.first { $0.id == item.recordId }?.name
        case .jobs: return data.jobs.first { $0.id == item.recordId }?.title
        case .inventory: return data.inventory.first { $0.id == item.recordId }?.name
        case .shopping: return data.shopping.first { $0.id == item.recordId }?.name
        case .tasks: return data.tasks.first { $0.id == item.recordId }?.title
        case .properties: return data.properties.first { $0.id == item.recordId }.map(PropertyName.of)
        case .payments:
            guard let payment = data.payments.first(where: { $0.id == item.recordId }) else { return nil }
            return [store.staff(payment.staffId)?.name, Fmt.month(payment.month)].compactMap { $0 }.joined(separator: " · ")
        case .expenses:
            guard let expense = data.expenses.first(where: { $0.id == item.recordId }) else { return nil }
            return "\(store.shop(expense.storeId)?.name ?? CategoryName.of(store.category(expense.categoryId))) · \(Fmt.money(expense.amount))"
        default: return nil
        }
    }
}

/// Invite another Admin (a spouse, say): creates a one-time code that expires in 14 days.
struct InviteSection: View {
    @Environment(AuthService.self) private var auth
    @State private var code: String?
    @State private var busy = false
    @State private var error: String?

    var body: some View {
        Section {
            Button {
                busy = true
                Task {
                    defer { busy = false }
                    do {
                        code = try await auth.createInvite()
                        error = nil
                    } catch {
                        self.error = error.localizedDescription
                    }
                }
            } label: {
                HStack {
                    Label(L.t("inviteAdmin"), systemImage: "person.badge.plus")
                    if busy { Spacer(); ProgressView() }
                }
            }
            .disabled(busy)
            if let code {
                LabeledContent(L.t("inviteCode", "code", ""), value: code)
                    .textSelection(.enabled)
                ShareLink(item: code) { Label(L.t("inviteAdmin"), systemImage: "square.and.arrow.up") }
            }
            if let error { Text(error).foregroundStyle(Palette.danger) }
        } footer: {
            Text(L.t("inviteBody"))
        }
    }
}
