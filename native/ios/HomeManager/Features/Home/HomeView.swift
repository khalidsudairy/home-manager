import SwiftUI

/// Values pushed on navigation stacks. One enum so every stack can show every detail screen.
enum AppRoute: Hashable {
    case staff(String)
    case asset(String)
    case job(String)
    case provider(String)
    case project(String)
    case expense(String)
    case bill(String)
    case subscription(String)
    case cash(String)
    case calendar
    case maintenance
    case shopping
    case tasks
    case document(String)
    case store(String)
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
            case .bill(let id): BillDetailView(billID: id)
            case .subscription(let id): SubscriptionDetailView(subscriptionID: id)
            case .cash(let id): CashView(staffID: id)
            case .calendar: StaffCalendarView()
            case .maintenance: MaintenanceListView(initialSegment: .reports)
            case .shopping: ShoppingListView()
            case .tasks: StaffTasksScreen()
            case .document(let id): DocumentDetailView(documentID: id)
            case .store(let id): StoreDetailView(shopID: id)
            }
        }
    }
}

/// Sheets opened from Home's quick actions.
enum QuickAction: String, Identifiable {
    case addExpense, scanReceipt, reportProblem
    var id: String { rawValue }
}

/// Home: greeting, "Needs attention" cards, this month's summary and quick actions. Staff logins
/// get their tasks, their cash and their quick actions instead.
struct HomeView: View {
    @Binding var selection: AppTab

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(SyncService.self) private var sync
    @State private var showSettings = false
    @State private var action: QuickAction?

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
                        QuickActions(action: $action, selection: $selection, isAdmin: true)
                            .padding(.horizontal, Space.screen)
                    } else {
                        StaffHomeSection(action: $action, selection: $selection)
                            .padding(.horizontal, Space.screen)
                    }
                }
                .padding(.bottom, 32)
                .frame(maxWidth: 1000, alignment: .leading)
                .frame(maxWidth: .infinity)
            }
            .background(Palette.bg)
            .navigationTitle(title)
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
            .sheet(item: $action) { action in
                switch action {
                case .addExpense: ExpenseFormView(existing: nil)
                case .scanReceipt: ReceiptScanView()
                case .reportProblem: ReportProblemSheet(presetAssetId: nil)
                }
            }
            .appRouteDestinations()
        }
    }

    private var title: String {
        if !auth.isAdmin, let me = store.staff(auth.session?.staffId) {
            return L.t("staffHello", "name", String(me.name.split(separator: " ").first ?? ""))
        }
        return HouseholdName.display(store.preferences)
    }

    private var greeting: String {
        let hour = Calendar.current.component(.hour, from: .now)
        if hour < 12 { return L.t("greetMorning") }
        if hour < 17 { return L.t("greetAfternoon") }
        return L.t("greetEvening")
    }
}

/// One "Needs attention" card.
private struct AttentionItem: Identifiable {
    var id: String
    var title: String
    var line: String
    var badge: String
    var tone: Tone
    var symbol: String
    var hue: Int
    var route: AppRoute
    var sort: Int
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

    /// Same cards and order as the web Home (`(tabs)/index.tsx`).
    private var attentionItems: [AttentionItem] {
        let today = Dates.todayISO()
        let thisMonth = Dates.monthKey(of: today)
        let data = store.data
        func tier(_ level: Int, _ days: Int) -> Int { level * 2000 + min(max(days, -999), 999) }
        var items: [AttentionItem] = []

        // Staff: unpaid salaries (one card per person, however many months), iqama, passport, contract.
        let staffAlerts = Payroll.buildAlerts(data.staffData, today: today, staffFilter: { store.isVisible($0) })
        for group in Payroll.groupSalaryAlerts(staffAlerts) {
            guard let person = store.staff(group.staffId), let first = group.months.first else { continue }
            let showYear = Dates.year(of: first) != Dates.year(of: thisMonth)
            let what = group.months.count == 1
                ? L.t("alertSalary", "month", Fmt.month(first, .long, withYear: showYear))
                : L.plural("monthsUnpaid", group.months.count)
            items.append(AttentionItem(
                id: "sal-\(person.id)", title: person.name, line: "\(what) · \(Fmt.money(group.amount))",
                badge: L.t("unpaid"), tone: .danger, symbol: Symbols.alert(.salary), hue: 3, route: .staff(person.id),
                sort: first < thisMonth ? -999 : -500))
        }
        for alert in staffAlerts where alert.kind != .salary {
            guard let person = store.staff(alert.staffId) else { continue }
            let days = alert.days ?? 0
            let label = alert.kind == .iqama ? L.t("alertIqama") : alert.kind == .passport ? L.t("alertPassport") : L.t("alertContract")
            let tone = Tone(days: days)
            items.append(AttentionItem(
                id: alert.id, title: person.name, line: label,
                badge: ExpiryText.text(days: days, date: alert.date ?? today, kind: alert.kind == .contract ? .contract : .document),
                tone: tone == .success ? .neutral : tone, symbol: Symbols.alert(alert.kind), hue: 0, route: .staff(person.id),
                sort: tier(0, days)))
        }
        // Maintenance due within two weeks or overdue.
        for job in data.jobs where job.status != .done && store.isVisible(propertyId: job.propertyId) {
            guard let due = job.nextDue else { continue }
            let days = Dates.daysBetween(today, due)
            guard days <= 14 else { continue }
            items.append(AttentionItem(
                id: "job-\(job.id)", title: job.title, line: L.t("alertMaintenance"),
                badge: ExpiryText.text(days: days, date: due, kind: .due), tone: days < 0 ? .danger : .warning,
                symbol: "wrench.and.screwdriver", hue: 6, route: .job(job.id), sort: tier(1, days)))
        }
        // Bills due within a week.
        let bills = data.bills.filter { store.isVisible(propertyId: $0.propertyId) }
        let billIds = Set(bills.map(\.id))
        for statement in ExpenseMath.unpaidStatements(data.billStatements.filter { billIds.contains($0.billId) }) {
            let days = Dates.daysBetween(today, statement.dueDate)
            guard days <= 7, let bill = bills.first(where: { $0.id == statement.billId }) else { continue }
            items.append(AttentionItem(
                id: "bill-\(statement.id)", title: L.t("alertBill", "name", bill.name),
                line: "\(Fmt.money(statement.amount)) · \(L.t("dueOn", "date", Fmt.date(statement.dueDate)))",
                badge: days < 0 ? L.plural("overdueDays", -days) : L.plural("dueInDays", max(days, 1)),
                tone: days < 0 ? .danger : .warning, symbol: "bolt", hue: 5, route: .bill(bill.id), sort: tier(1, days)))
        }
        // Subscriptions renewing within 3 days.
        for sub in data.subscriptions where sub.active {
            let days = Dates.daysBetween(today, sub.nextRenewal)
            guard days <= 3 else { continue }
            items.append(AttentionItem(
                id: "sub-\(sub.id)", title: sub.name, line: "\(L.t("alertSubscription")) · \(Fmt.money(sub.amount))",
                badge: L.t("renewsOn", "date", Fmt.date(sub.nextRenewal)), tone: .neutral, symbol: "repeat", hue: 4,
                route: .subscription(sub.id), sort: tier(2, days)))
        }
        // Car papers, oil and warranties within 30 days.
        for asset in data.assets where store.isVisible(propertyId: asset.propertyId) && ![.wishlist, .sold, .disposed].contains(asset.status) {
            for (kind, date) in Reminders.datedItems(for: asset) {
                let days = Dates.daysBetween(today, date)
                if days > Reminders.windowDays || (kind == .warranty && days < 0) { continue }
                let tone = Tone(days: days)
                items.append(AttentionItem(
                    id: "as-\(asset.id)-\(kind.rawValue)", title: asset.name, line: AssetAlertText.label(kind),
                    badge: ExpiryText.text(days: days, date: date), tone: tone == .success ? .neutral : tone,
                    symbol: Symbols.assetAlert(kind), hue: 1, route: .asset(asset.id), sort: tier(kind == .warranty ? 2 : 1, days)))
            }
        }
        let pending = data.expenses.filter { $0.status == .pending && store.isVisible(propertyId: $0.propertyId) }
        if let first = pending.first {
            items.append(AttentionItem(
                id: "pending", title: L.t("tabExpenses"), line: first.paidByName, badge: L.plural("pendingApprovals", pending.count),
                tone: .warning, symbol: "receipt", hue: 7, route: .expense(first.id), sort: tier(1, 0)))
        }
        let reports = data.reports.filter { $0.status == .new && store.isVisible(propertyId: $0.propertyId) }
        if let first = reports.first {
            items.append(AttentionItem(
                id: "reports", title: first.description, line: L.t("reportedBy", "name", first.reportedByName),
                badge: L.plural("reportsWaiting", reports.count), tone: .warning, symbol: "exclamationmark.bubble", hue: 2,
                route: .maintenance, sort: tier(0, 0)))
        }
        let low = data.inventory.filter { store.isVisible(propertyId: $0.propertyId) && Inventory.isLow($0) }
        if !low.isEmpty {
            items.append(AttentionItem(
                id: "low", title: L.t("shoppingAndStock"), line: low.prefix(3).map(\.name).joined(separator: ", "),
                badge: L.plural("alertLowStock", low.count), tone: .neutral, symbol: "cart", hue: 6, route: .shopping, sort: tier(2, 0)))
        }
        for overlap in StaffExtras.leaveOverlaps(data.leaves, today: today).prefix(2) {
            items.append(AttentionItem(
                id: "ov-\(overlap.id)",
                title: "\(store.staff(overlap.a.staffId)?.name ?? "") · \(store.staff(overlap.b.staffId)?.name ?? "")",
                line: LeaveText.range(overlap.start, overlap.end), badge: L.t("alertOverlap"), tone: .warning,
                symbol: "calendar.badge.exclamationmark", hue: 4, route: .calendar, sort: tier(1, Dates.daysBetween(today, overlap.start))))
        }
        return items.enumerated().sorted { ($0.element.sort, $0.offset) < ($1.element.sort, $1.offset) }.map(\.element)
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
        let today = Dates.todayISO()
        let thisMonth = Dates.monthKey(of: today)
        let visible = store.data.staff.filter { $0.status == .active && store.isVisible($0) }
        let payroll = visible.reduce(0) { $0 + Payroll.salaryForMonth($1, thisMonth) }
        let paidCount = visible.filter { Payroll.isMonthPaid($0, payments: store.data.payments, month: thisMonth) }.count
        let loans = visible.reduce(0) { $0 + Payroll.totalLoanBalance(store.data.loans, payments: store.data.payments, staffId: $1.id) }
        let expenses = store.data.expenses.filter { store.isVisible(propertyId: $0.propertyId) }
        let spent = ExpenseMath.total(expenses, month: thisMonth)
        let atRisk = ExpenseMath.budgetStatus(store.data.budgets, expenses: expenses, month: thisMonth).filter { $0.level != .ok }
        let offToday = visible.filter { StaffExtras.onLeave(store.data.leaves, staffId: $0.id, date: today) != nil }
        let riskParts: [String] = atRisk.map { risk in
            let name: String = CategoryName.of(store.category(risk.budget.categoryId))
            let percent: Int = Int((risk.fraction * 100).rounded())
            return "\(name) \(percent)%"
        }
        let spendingSubtitle: String = atRisk.isEmpty ? Fmt.month(thisMonth) : riskParts.joined(separator: " · ")

        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("thisMonth"))
            Button { selection = .expenses } label: {
                InfoRow(title: L.t("spendingThisMonth"), subtitle: spendingSubtitle) {
                    IconTile(systemImage: "creditcard", tone: atRisk.contains { $0.level == .over } ? .danger : atRisk.isEmpty ? .neutral : .warning)
                } trailing: {
                    AmountLabel(amount: Fmt.money(spent))
                }
            }
            LineDivider()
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
            if !offToday.isEmpty {
                LineDivider()
                NavigationLink(value: AppRoute.calendar) {
                    InfoRow(title: L.t("onLeaveToday"), subtitle: offToday.map(\.name).joined(separator: ", ")) {
                        IconTile(systemImage: "airplane")
                    } trailing: {
                        Image(systemName: Symbols.chevronForward).foregroundStyle(Palette.muted)
                    }
                }
            }
        }
        .buttonStyle(.plain)
    }
}

/// Add expense, Scan receipt, Report a problem, Shopping.
private struct QuickActions: View {
    @Binding var action: QuickAction?
    @Binding var selection: AppTab
    var isAdmin: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("quickActions"))
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 88), spacing: 12)], spacing: 12) {
                tile(L.t(isAdmin ? "addExpense" : "logPurchase"), "plus") { action = .addExpense }
                tile(L.t("scanReceipt"), "qrcode.viewfinder") { action = .scanReceipt }
                tile(L.t("reportProblem"), "exclamationmark.bubble") { action = .reportProblem }
                tile(L.t("segShopping"), "cart") { selection = .more }
            }
        }
    }

    private func tile(_ title: String, _ symbol: String, _ run: @escaping () -> Void) -> some View {
        Button(action: run) {
            VStack(spacing: 8) {
                IconTile(systemImage: symbol, size: 52)
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(Palette.ink)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(.plain)
    }
}

/// What a staff login sees on Home (StaffHome in the web): today's tasks, cash, quick actions.
private struct StaffHomeSection: View {
    @Binding var action: QuickAction?
    @Binding var selection: AppTab
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth

    var body: some View {
        let today = Dates.todayISO()
        let staffId = auth.session?.staffId
        let mine = staffId.map { StaffExtras.tasksForDay(store.data.tasks, date: today, staffId: $0) } ?? []
        let toBuy = store.data.shopping.filter { !$0.done && store.isVisible(propertyId: $0.propertyId) }.count
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("myTasks"))
            TaskChecklist(tasks: mine)
            SoftCard {
                Text(L.t("myCash")).font(.caption.weight(.medium)).foregroundStyle(Palette.muted)
                Text(Fmt.money(staffId.map { ExpenseMath.cashBalance(store.data.cash, staffId: $0) } ?? 0))
                    .font(.title2.weight(.heavy).monospacedDigit())
            }
            .padding(.top, 20)
            .accessibilityElement(children: .combine)
            QuickActions(action: $action, selection: $selection, isAdmin: false)
            Button { selection = .more } label: {
                InfoRow(title: L.t("segShopping"), subtitle: L.plural("itemsToBuy", toBuy)) {
                    IconTile(systemImage: "cart")
                }
            }
            .buttonStyle(.plain)
            .padding(.top, 8)
        }
    }
}
