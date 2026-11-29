import SwiftUI

/// Values pushed on navigation stacks. One enum so every stack can show every detail screen.
enum AppRoute: Hashable {
    case staff(String)
    case asset(String)
    case job(String)
    case provider(String)
    case project(String)
    case expense(String)
}

extension View {
    /// Registers the detail screens for `AppRoute` on a navigation stack.
    func appRouteDestinations() -> some View {
        navigationDestination(for: AppRoute.self) { route in
            switch route {
            case .staff(let id): StaffProfileView(staffID: id)
            case .asset(let id): AssetDetailView(assetID: id)
            case .job(let id): JobDetailView(jobID: id)
            case .provider(let id): ProviderDetailView(providerID: id)
            case .project(let id): ProjectDetailView(projectID: id)
            case .expense(let id): ExpenseDetailView(expenseID: id)
            }
        }
    }
}

/// Home: greeting, "Needs attention" cards and this month's summary.
struct HomeView: View {
    @Binding var selection: AppTab

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(SyncService.self) private var sync
    @State private var showSettings = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Text(greeting)
                        .font(.subheadline)
                        .foregroundStyle(Palette.muted)
                        .padding(.horizontal, Space.screen)
                    if auth.isAdmin {
                        AttentionSection()
                        ThisMonthSection(selection: $selection)
                            .padding(.horizontal, Space.screen)
                    } else {
                        StaffHomeSection(selection: $selection)
                            .padding(.horizontal, Space.screen)
                    }
                }
                .padding(.bottom, 32)
                .frame(maxWidth: 1000, alignment: .leading)
                .frame(maxWidth: .infinity)
            }
            .background(Palette.bg)
            .navigationTitle(householdName)
            .toolbar {
                if PropertyMenu.isNeeded(store) {
                    ToolbarItem(placement: .topBarTrailing) { PropertyMenu() }
                    ToolbarSpacer(.fixed, placement: .topBarTrailing)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showSettings = true } label: {
                        Label(L.t("profileTitle"), systemImage: "person.crop.circle")
                    }
                }
            }
            .refreshable { await sync.syncNow() }
            .sheet(isPresented: $showSettings) {
                NavigationStack {
                    SettingsView()
                        .toolbar {
                            ToolbarItem(placement: .confirmationAction) {
                                Button { showSettings = false } label: {
                                    Label(L.t("close"), systemImage: "xmark")
                                }
                            }
                        }
                }
            }
            .appRouteDestinations()
        }
    }

    private var householdName: String {
        store.preferences.householdName.isEmpty ? L.t("ourHome") : store.preferences.householdName
    }

    private var greeting: String {
        let hour = Calendar.current.component(.hour, from: .now)
        if hour < 12 { return L.t("greetMorning") }
        if hour < 17 { return L.t("greetAfternoon") }
        return L.t("greetEvening")
    }
}

/// One "Needs attention" card: a staff or an asset reminder.
private struct AttentionItem: Identifiable {
    var id: String
    var title: String
    var line: String
    var badge: String
    var tone: Tone
    var symbol: String
    var hue: Int
    var route: AppRoute
}

private struct AttentionSection: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        let items = attentionItems
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("needsAttention"))
                .padding(.horizontal, Space.screen)
            if items.isEmpty {
                Card {
                    InfoRow(title: L.t("allClearTitle"), subtitle: L.t("allClearBody")) {
                        IconTile(systemImage: "checkmark", tone: .success)
                    }
                }
                .padding(.horizontal, Space.screen)
            } else if sizeClass == .regular {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 220), spacing: 16)], spacing: 16) {
                    ForEach(items) { AttentionCard(item: $0) }
                }
                .padding(.horizontal, Space.screen)
            } else {
                ScrollView(.horizontal) {
                    LazyHStack(spacing: 14) {
                        ForEach(items) { AttentionCard(item: $0).frame(width: 230) }
                    }
                    .scrollTargetLayout()
                }
                .scrollIndicators(.hidden)
                .scrollTargetBehavior(.viewAligned)
                .contentMargins(.horizontal, Space.screen, for: .scrollContent)
            }
        }
    }

    private var attentionItems: [AttentionItem] {
        let today = Dates.todayISO()
        let thisMonth = Dates.monthKey(of: today)
        let staffAlerts = Payroll.buildAlerts(store.data.staffData, today: today) { store.isVisible($0) }
        var items: [AttentionItem] = staffAlerts.compactMap { alert in
            guard let person = store.staff(alert.staffId) else { return nil }
            switch alert.kind {
            case .salary:
                let month = alert.month ?? thisMonth
                let showYear = Dates.year(of: month) != Dates.year(of: thisMonth)
                let line = "\(L.t("alertSalary", "month", Fmt.month(month, .long, withYear: showYear))) · \(Fmt.money(alert.amount ?? 0))"
                return AttentionItem(id: alert.id, title: person.name, line: line, badge: L.t("unpaid"), tone: .danger,
                                     symbol: Symbols.alert(.salary), hue: 3, route: .staff(person.id))
            case .iqama, .passport, .contract:
                let days = alert.days ?? 0
                let label = alert.kind == .iqama ? L.t("alertIqama") : alert.kind == .passport ? L.t("alertPassport") : L.t("alertContract")
                let badge = ExpiryText.text(days: days, date: alert.date ?? today, kind: alert.kind == .contract ? .contract : .document)
                let hue = alert.kind == .iqama ? 0 : alert.kind == .passport ? 4 : 1
                return AttentionItem(id: alert.id, title: person.name, line: label, badge: badge, tone: Tone(days: days),
                                     symbol: Symbols.alert(alert.kind), hue: hue, route: .staff(person.id))
            }
        }
        let assetAlerts = Reminders.assetAlerts(assets: store.data.assets, jobs: store.data.jobs, today: today) { store.isVisible(propertyId: $0) }
        items += assetAlerts.compactMap { alert in
            let asset = store.asset(alert.assetId)
            let job = store.job(alert.jobId)
            let title = job?.title ?? asset?.name ?? ""
            guard !title.isEmpty else { return nil }
            let route: AppRoute = job.map { AppRoute.job($0.id) } ?? .asset(asset?.id ?? "")
            let line = job != nil ? (asset?.name ?? L.t("alertMaintenance")) : AssetAlertText.label(alert.kind)
            return AttentionItem(id: alert.id, title: title, line: line,
                                 badge: ExpiryText.text(days: alert.days, date: alert.date, kind: alert.kind == .maintenance ? .due : .document),
                                 tone: Tone(days: alert.days), symbol: Symbols.assetAlert(alert.kind), hue: asset?.hue ?? 6, route: route)
        }
        return items
    }
}

private struct AttentionCard: View {
    var item: AttentionItem

    var body: some View {
        NavigationLink(value: item.route) {
            VStack(alignment: .leading, spacing: 8) {
                RoundedRectangle(cornerRadius: Radius.photo, style: .continuous)
                    .fill(Palette.photoGradient(item.hue))
                    .frame(height: 150)
                    .overlay {
                        Image(systemName: item.symbol)
                            .font(.system(size: 48, weight: .light))
                            .foregroundStyle(.white.opacity(0.92))
                    }
                    .overlay(alignment: .topLeading) {
                        Text(item.badge)
                            .font(.caption.weight(.bold))
                            .foregroundStyle(item.tone == .danger ? Color(hex: 0xC62F2F) : item.tone == .warning ? Color(hex: 0x9A5800) : Color(hex: 0x222222))
                            .lineLimit(1)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 4)
                            .background(.white, in: Capsule())
                            .shadow(color: Palette.shadow, radius: 4, y: 1)
                            .padding(10)
                    }
                VStack(alignment: .leading, spacing: 1) {
                    Text(item.title)
                        .font(.body.weight(.semibold))
                        .foregroundStyle(Palette.ink)
                        .lineLimit(1)
                    Text(item.line)
                        .font(.subheadline)
                        .foregroundStyle(Palette.muted)
                        .lineLimit(2)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityLabel(Text(verbatim: "\(item.title), \(item.line), \(item.badge)"))
    }
}

private struct ThisMonthSection: View {
    @Binding var selection: AppTab
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let thisMonth = Dates.currentMonthKey()
        let visible = store.data.staff.filter { $0.status == .active && store.isVisible($0) }
        let payroll = visible.reduce(0) { $0 + Payroll.salaryForMonth($1, thisMonth) }
        let paidCount = visible.filter { Payroll.paymentFor(store.data.payments, staffId: $0.id, month: thisMonth) != nil }.count
        let loans = visible.reduce(0) { $0 + Payroll.totalLoanBalance(store.data.loans, payments: store.data.payments, staffId: $1.id) }
        let expenses = store.data.expenses.filter { store.isVisible(propertyId: $0.propertyId) }
        let spent = ExpenseMath.total(expenses, month: thisMonth)

        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("thisMonth"), actionTitle: L.t("seeAll")) { selection = .staff }
            Button { selection = .staff } label: {
                InfoRow(title: L.t("payrollThisMonth"), subtitle: Fmt.month(thisMonth)) {
                    IconTile(systemImage: "banknote")
                } trailing: {
                    AmountLabel(amount: Fmt.money(payroll))
                }
            }
            LineDivider()
            Button { selection = .staff } label: {
                InfoRow(title: L.t("salariesPaid")) {
                    IconTile(systemImage: "checkmark.circle")
                } trailing: {
                    StatusBadge(text: L.t("paidOfTotal", ["paid": "\(paidCount)", "total": "\(visible.count)"]),
                                tone: paidCount == visible.count ? .success : .warning)
                }
            }
            LineDivider()
            Button { selection = .staff } label: {
                InfoRow(title: L.t("loansOutstanding")) {
                    IconTile(systemImage: "dollarsign.circle")
                } trailing: {
                    AmountLabel(amount: Fmt.money(loans))
                }
            }
            LineDivider()
            Button { selection = .expenses } label: {
                InfoRow(title: L.t("spendingThisMonth"), subtitle: L.t("tabExpenses")) {
                    IconTile(systemImage: "creditcard")
                } trailing: {
                    AmountLabel(amount: Fmt.money(spent))
                }
            }
        }
        .buttonStyle(.plain)
    }
}

/// What a staff login sees on Home: their shopping list and stock levels.
private struct StaffHomeSection: View {
    @Binding var selection: AppTab
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let toBuy = store.data.shopping.filter { !$0.done && store.isVisible(propertyId: $0.propertyId) }.count
        let low = store.data.inventory.filter { Inventory.isLow($0) && store.isVisible(propertyId: $0.propertyId) }.count
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("thisMonth"))
            Button { selection = .more } label: {
                InfoRow(title: L.t("segShopping"), subtitle: L.plural("itemsToBuy", toBuy)) {
                    IconTile(systemImage: "cart")
                }
            }
            LineDivider()
            Button { selection = .more } label: {
                InfoRow(title: L.t("segStock"), subtitle: L.plural("alertLowStock", low)) {
                    IconTile(systemImage: "shippingbox", tone: low > 0 ? .warning : .neutral)
                }
            }
            LineDivider()
            Button { selection = .expenses } label: {
                InfoRow(title: L.t("tabExpenses"), subtitle: L.t("staffExpensesHint")) {
                    IconTile(systemImage: "creditcard")
                }
            }
        }
        .buttonStyle(.plain)
    }
}
