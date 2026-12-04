import Charts
import SwiftUI

/// List–detail: the selected expense, bill, subscription or staff cash float shows in the detail
/// column on wide screens and is pushed on iPhone.
struct ExpensesSplitView: View {
    @State private var selection: AppRoute?

    var body: some View {
        NavigationSplitView {
            ExpensesListView(selection: $selection)
        } detail: {
            NavigationStack {
                Group {
                    switch selection {
                    case .expense(let id)?: ExpenseDetailView(expenseID: id).id(id)
                    case .bill(let id)?: BillDetailView(billID: id).id(id)
                    case .subscription(let id)?: SubscriptionDetailView(subscriptionID: id).id(id)
                    case .cash(let id)?: CashView(staffID: id).id(id)
                    case .store(let id)?: StoreDetailView(shopID: id).id(id)
                    default:
                        ContentUnavailableView(L.t("tabExpenses"), systemImage: "creditcard", description: Text(L.t("pickExpense")))
                    }
                }
                .appRouteDestinations()
            }
        }
    }
}

enum ExpenseSegment: String, CaseIterable, Identifiable {
    case overview, bills, subscriptions, cash, stores
    var id: String { rawValue }

    var title: String {
        switch self {
        case .overview: L.t("segOverview")
        case .bills: L.t("segBills")
        case .subscriptions: L.t("segSubscriptions")
        case .cash: L.t("segCash")
        case .stores: L.t("segStores")
        }
    }

    var symbol: String {
        switch self {
        case .overview: "chart.pie"
        case .bills: "bolt"
        case .subscriptions: "repeat"
        case .cash: "banknote"
        case .stores: "storefront"
        }
    }
}

/// Expenses (src/app/(tabs)/expenses.tsx): Overview, Bills, Subscriptions, Staff cash and Stores
/// for Admins; "My expenses" with their cash for staff.
struct ExpensesListView: View {
    @Binding var selection: AppRoute?

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(SyncService.self) private var sync
    @State private var segment: ExpenseSegment = .overview
    @State private var month = Dates.currentMonthKey()
    @State private var search = ""
    @State private var sheet: ExpenseSheet?

    enum ExpenseSheet: String, Identifiable {
        case add, scan, budgets, addBill, addSubscription, addStore
        var id: String { rawValue }
    }

    var body: some View {
        List(selection: $selection) {
            if auth.isAdmin {
                SegmentBar(items: ExpenseSegment.allCases.map { SegmentBar<ExpenseSegment>.Item(value: $0, title: $0.title, systemImage: $0.symbol) },
                           selection: $segment)
                    .listRowInsets(EdgeInsets())
                    .listRowSeparator(.hidden)
                    .listRowBackground(Color.clear)
                    .selectionDisabled()
                if !search.isEmpty {
                    SearchResults(search: search)
                } else {
                    switch segment {
                    case .overview: ExpensesOverview(month: $month, sheet: $sheet)
                    case .bills: BillsSegment(sheet: $sheet)
                    case .subscriptions: SubscriptionsSegment(sheet: $sheet)
                    case .cash: CashSegment()
                    case .stores: StoresSegment(sheet: $sheet)
                    }
                }
            } else {
                MyExpenses(sheet: $sheet, search: search)
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .background(Palette.bg)
        .navigationTitle(auth.isAdmin ? L.t("tabExpenses") : L.t("myExpenses"))
        .locationToolbar()
        .searchable(text: $search, prompt: L.t("searchExpenses"))
        .refreshable { await sync.syncNow() }
        .toolbar {
            ToolbarItemGroup(placement: .primaryAction) {
                Button { sheet = .scan } label: { Label(L.t("scanReceipt"), systemImage: "qrcode.viewfinder") }
                Button { sheet = .add } label: { Label(L.t("addExpense"), systemImage: "plus") }
            }
        }
        .sheet(item: $sheet) { item in
            switch item {
            case .add: ExpenseFormView(existing: nil)
            case .scan: ReceiptScanView()
            case .budgets: BudgetsSheet()
            case .addBill: BillFormSheet(existing: nil)
            case .addSubscription: NavigationStack { SubscriptionDetailView(subscriptionID: nil) }
            case .addStore: StoreFormView(existing: nil)
            }
        }
    }
}

/// Expenses matching the search, newest first, across all months.
private struct SearchResults: View {
    var search: String
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let query = search.trimmingCharacters(in: .whitespaces)
        let matches = store.data.expenses.filter { e in
            guard store.isVisible(propertyId: e.propertyId) else { return false }
            let text = [store.shop(e.storeId)?.name, e.note, CategoryName.of(store.category(e.categoryId)), e.paidByName]
                .compactMap { $0 }.joined(separator: " ")
            return text.localizedStandardContains(query)
        }
        .sorted { $0.date > $1.date }
        if matches.isEmpty {
            ContentUnavailableView.search(text: search).listRowSeparator(.hidden)
        }
        ForEach(matches) { expense in
            NavigationLink(value: AppRoute.expense(expense.id)) { ExpenseRow(expense: expense) }
                .listRowBackground(Color.clear)
        }
    }
}

// MARK: - Overview

private struct ExpensesOverview: View {
    @Binding var month: MonthKey
    @Binding var sheet: ExpensesListView.ExpenseSheet?

    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent
    @State private var withSalaries = false

    var body: some View {
        let data = store.data
        let thisMonth = Dates.currentMonthKey()
        let scoped = data.expenses.filter { store.isVisible(propertyId: $0.propertyId) }
        let approved = ExpenseMath.counted(scoped)
        let monthExpenses = ExpenseMath.inMonth(approved, month)
        let pending = scoped.filter { $0.status == .pending }
        let filter = store.effectivePropertyFilter
        let salaries = data.payments.filter { payment in
            guard payment.month == month, let person = store.staff(payment.staffId) else { return false }
            return filter == Preferences.allProperties || person.mainPropertyId == filter
        }
        .reduce(0) { $0 + $1.amount }
        let spent = ExpenseMath.sum(monthExpenses) + (withSalaries ? salaries : 0)
        let lastSpent = ExpenseMath.sum(ExpenseMath.inMonth(approved, Dates.addMonths(month, -1)))
        let change = lastSpent > 0 ? (spent - (withSalaries ? salaries : 0) - lastSpent) / lastSpent : 0
        let slices = makeSlices(monthExpenses, salaries: withSalaries ? salaries : 0)
        let budgets = ExpenseMath.budgetStatus(data.budgets, expenses: scoped, month: month)
        let byStore = Array(ExpenseMath.groupBy(monthExpenses.filter { $0.storeId != nil }) { $0.storeId }.prefix(8))
        let byPerson = ExpenseMath.groupBy(monthExpenses) { $0.paidByName }
        let byProperty = ExpenseMath.groupBy(monthExpenses) { $0.propertyId }
        let trend = ExpenseMath.monthlyTotals(approved, end: month, count: 6)
        let recent = (monthExpenses + pending.filter { $0.date.hasPrefix(month) }).sorted { $0.date > $1.date }.prefix(25)

        Section {
            HStack {
                Button { month = Dates.addMonths(month, -1) } label: { Image(systemName: "chevron.backward").frame(width: 34, height: 34) }
                    .accessibilityLabel(Fmt.month(Dates.addMonths(month, -1)))
                Spacer()
                Text(Fmt.month(month)).font(.headline)
                Spacer()
                Button { if month < thisMonth { month = Dates.addMonths(month, 1) } } label: {
                    Image(systemName: "chevron.forward").frame(width: 34, height: 34)
                }
                .disabled(month >= thisMonth)
                .accessibilityLabel(Fmt.month(Dates.addMonths(month, 1)))
            }
            .buttonStyle(.borderless)
            VStack(spacing: 6) {
                Text(L.t("spentIn", "month", Fmt.month(month, .long, withYear: false))).font(.subheadline).foregroundStyle(Palette.muted)
                Text(Fmt.money(spent)).font(.largeTitle.weight(.heavy).monospacedDigit()).minimumScaleFactor(0.6).lineLimit(1)
                if lastSpent > 0 {
                    StatusBadge(text: L.t("vsLastMonth", "pct", Fmt.percent(change)), tone: change > 0.1 ? .warning : .success)
                }
            }
            .frame(maxWidth: .infinity)
            .accessibilityElement(children: .combine)
            if let first = pending.first {
                NavigationLink(value: AppRoute.expense(first.id)) {
                    InfoRow(title: L.plural("pendingApprovals", pending.count), subtitle: "\(first.paidByName) · \(Fmt.money(first.amount))") {
                        IconTile(systemImage: "clock", tone: .warning)
                    }
                }
            }
        }
        .listRowSeparator(.hidden)
        .listRowBackground(Color.clear)
        .selectionDisabled()

        Section(L.t("byCategory")) {
            Toggle(isOn: $withSalaries) { Label(L.t("includeSalaries"), systemImage: "person.2") }
            if slices.isEmpty {
                Text(L.t("noExpenses")).foregroundStyle(Palette.muted)
            } else {
                Chart(slices) { slice in
                    SectorMark(angle: .value(L.t("amount"), slice.amount), innerRadius: .ratio(0.62), angularInset: 1.5)
                        .foregroundStyle(by: .value(L.t("category"), slice.label))
                        .cornerRadius(3)
                }
                .chartLegend(.hidden)
                .chartBackground { _ in
                    VStack(spacing: 2) {
                        Text(Fmt.money(spent)).font(.headline.monospacedDigit())
                        Text(Fmt.month(month, .short, withYear: false)).font(.caption).foregroundStyle(Palette.muted)
                    }
                }
                .frame(height: 190)
                .accessibilityLabel(L.t("byCategory"))
                ForEach(slices) { slice in
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text(slice.label).font(.subheadline.weight(.semibold)).lineLimit(1)
                            Spacer()
                            Text(verbatim: "\(Fmt.money(slice.amount)) · \(Int((slice.amount / max(spent, 1) * 100).rounded()))%")
                                .font(.subheadline.weight(.semibold).monospacedDigit())
                        }
                        ProgressView(value: min(slice.amount / max(slices.first?.amount ?? 1, 1), 1)).tint(accent.accent)
                    }
                }
            }
        }
        .selectionDisabled()

        Section {
            ForEach(budgets) { status in
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text(CategoryName.of(store.category(status.budget.categoryId))).font(.subheadline.weight(.semibold))
                        Spacer()
                        Text(status.level == .over
                             ? L.t("budgetOver", "amount", Fmt.money(status.spent - status.budget.monthlyLimit))
                             : L.t("budgetLeft", "amount", Fmt.money(status.budget.monthlyLimit - status.spent)))
                            .font(.subheadline.monospacedDigit())
                            .foregroundStyle(status.level == .over ? Palette.danger : status.level == .warning ? Palette.warning : Palette.muted)
                    }
                    ProgressView(value: min(status.fraction, 1))
                        .tint(status.level == .over ? Palette.danger : status.level == .warning ? Palette.warning : Palette.success)
                    Text(L.t("ofBudget", ["spent": Fmt.money(status.spent), "budget": Fmt.money(status.budget.monthlyLimit)]))
                        .font(.caption.monospacedDigit()).foregroundStyle(Palette.muted)
                }
                .accessibilityElement(children: .combine)
            }
            Button { sheet = .budgets } label: { Label(L.t("editBudgets"), systemImage: "slider.horizontal.3") }
        } header: {
            Text(L.t("budgets"))
        }
        .selectionDisabled()

        if !byStore.isEmpty {
            Section(L.t("topStores")) {
                ScrollView(.horizontal) {
                    HStack(spacing: 12) {
                        ForEach(byStore) { slice in
                            if let shop = store.shop(slice.key) {
                                VStack(spacing: 6) {
                                    ShopTile(shop: shop, size: 56)
                                    Text(shop.name).font(.caption.weight(.semibold)).lineLimit(1)
                                    Text(Fmt.money(slice.amount)).font(.caption.monospacedDigit()).foregroundStyle(Palette.muted)
                                }
                                .frame(width: 96)
                                .accessibilityElement(children: .combine)
                            }
                        }
                    }
                }
                .scrollIndicators(.hidden)
            }
            .selectionDisabled()
        }

        if byPerson.count > 1 {
            Section(L.t("byPerson")) {
                ForEach(byPerson) { slice in
                    LabeledContent {
                        Text(Fmt.money(slice.amount)).monospacedDigit()
                    } label: {
                        Text(slice.key)
                        Text(verbatim: "\(slice.count)×")
                    }
                }
            }
            .selectionDisabled()
        }

        if store.effectivePropertyFilter == Preferences.allProperties && byProperty.count > 1 {
            Section(L.t("byProperty")) {
                ForEach(byProperty) { slice in
                    LabeledContent(PropertyName.of(id: slice.key, in: store), value: Fmt.money(slice.amount))
                }
            }
            .selectionDisabled()
        }

        Section(L.t("last6Months")) {
            Chart(trend) { point in
                BarMark(x: .value(L.t("date"), Fmt.month(point.month, .short, withYear: false)), y: .value(L.t("amount"), point.amount))
                    .foregroundStyle(point.month == month ? accent.accent : accent.accent.opacity(0.35))
                    .cornerRadius(4)
            }
            .chartYAxis(.hidden)
            .frame(height: 150)
            .accessibilityLabel(L.t("last6Months"))
        }
        .selectionDisabled()

        Section {
            if recent.isEmpty {
                Text(L.t("noExpenses")).foregroundStyle(Palette.muted)
            }
            ForEach(Array(recent)) { expense in
                NavigationLink(value: AppRoute.expense(expense.id)) { ExpenseRow(expense: expense) }
                    .swipeActions(edge: .leading) {
                        if expense.status == .pending {
                            Button { store.approve(expense) } label: { Label(L.t("approve"), systemImage: "checkmark") }
                                .tint(Palette.success)
                        }
                    }
                    .swipeActions {
                        Button(role: .destructive) { store.deleteExpense(expense) } label: { Label(L.t("delete"), systemImage: "trash") }
                    }
            }
            if let url = csvFile(scoped) {
                ShareLink(item: url) { Label(L.t("exportCSV"), systemImage: "square.and.arrow.up") }
            }
        } header: {
            Text(L.t("recent"))
        } footer: {
            Text(L.t("exportNote"))
        }
    }

    private func makeSlices(_ expenses: [Expense], salaries: Double) -> [Slice] {
        var slices = ExpenseMath.groupBy(expenses) { $0.categoryId }
            .map { Slice(key: $0.key, label: CategoryName.of(store.category($0.key)), amount: $0.amount) }
        if salaries > 0 { slices.append(Slice(key: "salaries", label: L.t("salariesLabel"), amount: salaries)) }
        return slices.sorted { $0.amount > $1.amount }
    }

    struct Slice: Identifiable {
        var key: String
        var label: String
        var amount: Double
        var id: String { key }
    }

    private func csvFile(_ scoped: [Expense]) -> URL? {
        let csv = ExpenseMath.csv(ExpenseMath.inMonth(scoped, month),
                                  storeName: { store.shop($0)?.name },
                                  category: { CategoryName.of(store.category($0)) },
                                  property: { PropertyName.of(id: $0, in: store) })
        let url = FileManager.default.temporaryDirectory.appending(path: "expenses-\(month).csv")
        do {
            try Data(csv.utf8).write(to: url, options: .atomic)
            return url
        } catch {
            return nil
        }
    }
}

// MARK: - Bills

enum BillSymbols {
    static func of(_ kind: BillKind) -> String {
        switch kind {
        case .electricity: "bolt"
        case .water: "drop"
        case .internet: "wifi"
        case .mobile: "iphone"
        case .gas: "flame"
        case .rent: "house"
        case .other: "receipt"
        }
    }
}

private struct BillsSegment: View {
    @Binding var sheet: ExpensesListView.ExpenseSheet?
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let today = Dates.todayISO()
        let bills = store.data.bills.filter { store.isVisible(propertyId: $0.propertyId) }
        let ids = Set(bills.map(\.id))
        let due = ExpenseMath.unpaidStatements(store.data.billStatements.filter { ids.contains($0.billId) })
        Section(L.t("billsDue")) {
            if due.isEmpty {
                Text(L.t("allClearBody")).foregroundStyle(Palette.muted)
            }
            ForEach(due) { statement in
                if let bill = bills.first(where: { $0.id == statement.billId }) {
                    let days = Dates.daysBetween(today, statement.dueDate)
                    NavigationLink(value: AppRoute.bill(bill.id)) {
                        InfoRow(title: "\(bill.name) · \(PropertyName.of(id: bill.propertyId, in: store))",
                                subtitle: "\(Fmt.month(statement.month)) · \(L.t("dueOn", "date", Fmt.date(statement.dueDate)))") {
                            IconTile(systemImage: BillSymbols.of(bill.kind), tone: days < 0 ? .danger : days <= 7 ? .warning : .neutral)
                        } trailing: {
                            AmountLabel(amount: Fmt.money(statement.amount))
                        }
                    }
                }
            }
        }
        Section(L.t("allBills")) {
            ForEach(bills) { bill in
                let history = ExpenseMath.statementsFor(store.data.billStatements, billId: bill.id)
                NavigationLink(value: AppRoute.bill(bill.id)) {
                    InfoRow(title: bill.name, subtitle: [PropertyName.of(id: bill.propertyId, in: store), bill.provider].compactMap { $0 }.joined(separator: " · ")) {
                        IconTile(systemImage: BillSymbols.of(bill.kind))
                    } trailing: {
                        if let last = history.last {
                            VStack(alignment: .trailing, spacing: 4) {
                                Text(Fmt.money(last.amount)).font(.body.weight(.semibold).monospacedDigit())
                                if ExpenseMath.isUnusual(last, history: history) {
                                    StatusBadge(text: "!", tone: .danger, systemImage: "exclamationmark.triangle")
                                        .accessibilityLabel(L.t("unusualBill"))
                                }
                            }
                        }
                    }
                }
            }
            Button { sheet = .addBill } label: { Label(L.t("addBill"), systemImage: "plus") }
        }
    }
}

// MARK: - Subscriptions

private struct SubscriptionsSegment: View {
    @Binding var sheet: ExpensesListView.ExpenseSheet?
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let today = Dates.todayISO()
        let subs = store.data.subscriptions
        let active = subs.filter(\.active).sorted { $0.nextRenewal < $1.nextRenewal }
        let monthly = active.reduce(0) { $0 + ExpenseMath.monthlyCost($1) }
        Section {
            SoftCard {
                Text(L.t("segSubscriptions")).font(.caption.weight(.medium)).foregroundStyle(Palette.muted)
                Text(L.t("perMonthTotal", "amount", Fmt.money(monthly))).font(.title3.weight(.heavy).monospacedDigit())
            }
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
            .selectionDisabled()
            ForEach(active + subs.filter { !$0.active }) { sub in
                let days = Dates.daysBetween(today, sub.nextRenewal)
                NavigationLink(value: AppRoute.subscription(sub.id)) {
                    InfoRow(title: sub.name,
                            subtitle: "\(Fmt.money(sub.amount)) · \(L.t(sub.cycle == .monthly ? "monthly" : "yearly"))\(sub.active ? "" : " · \(L.t("pausedLabel"))")") {
                        IconTile(systemImage: "repeat", tone: sub.active && days <= 3 ? .warning : .neutral)
                    } trailing: {
                        if sub.active {
                            StatusBadge(text: L.t("renewsOn", "date", Fmt.date(sub.nextRenewal)), tone: days <= 3 ? .warning : .neutral)
                        }
                    }
                }
            }
            Button { sheet = .addSubscription } label: { Label(L.t("addSubscription"), systemImage: "plus") }
        }
    }
}

// MARK: - Staff cash

private struct CashSegment: View {
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        Section {
            ForEach(store.data.staff.filter { $0.status == .active }) { person in
                let balance = ExpenseMath.cashBalance(store.data.cash, staffId: person.id)
                let last = store.data.cash.filter { $0.staffId == person.id }.max { $0.date < $1.date }
                let low = last != nil && balance < 150
                NavigationLink(value: AppRoute.cash(person.id)) {
                    InfoRow(title: person.name,
                            subtitle: last.map { "\(L.t("cash_\($0.kind.rawValue)")) · \(Fmt.date($0.date))" } ?? L.t("cashNone")) {
                        StaffAvatar(staff: person)
                    } trailing: {
                        VStack(alignment: .trailing, spacing: 4) {
                            Text(Fmt.money(balance)).font(.body.weight(.semibold).monospacedDigit())
                            if low { StatusBadge(text: L.t("cashLow"), tone: .warning) }
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Stores

private struct StoresSegment: View {
    @Binding var sheet: ExpensesListView.ExpenseSheet?
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let stats = Dictionary(ExpenseMath.groupBy(ExpenseMath.counted(store.data.expenses)) { $0.storeId }.map { ($0.key, $0) },
                               uniquingKeysWith: { a, _ in a })
        let sorted = store.data.stores.sorted { (stats[$0.id]?.amount ?? 0) > (stats[$1.id]?.amount ?? 0) }
        Section {
            ForEach(sorted) { shop in
                // Built in steps: one long expression risks "unable to type-check in reasonable time".
                let categoryName: String? = shop.defaultCategoryId.map { CategoryName.of(store.category($0)) }
                let visits: String? = stats[shop.id].map { L.t("storeStats", ["amount": Fmt.money($0.amount), "count": "\($0.count)"]) }
                let parts: [String?] = [categoryName, visits]
                let subtitle: String = parts.compactMap { $0 }.joined(separator: " · ")
                NavigationLink(value: AppRoute.store(shop.id)) {
                    InfoRow(title: shop.name, subtitle: subtitle) {
                        ShopTile(shop: shop)
                    }
                }
                .swipeActions {
                    Button(role: .destructive) { store.delete(shop) } label: { Label(L.t("delete"), systemImage: "trash") }
                }
            }
            Button { sheet = .addStore } label: { Label(L.t("newStore"), systemImage: "plus") }
                .selectionDisabled()
        }
    }
}

// MARK: - Staff: my expenses

private struct MyExpenses: View {
    @Binding var sheet: ExpensesListView.ExpenseSheet?
    var search: String
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(\.accent) private var accent

    var body: some View {
        let staffId = auth.session?.staffId
        let mine = store.data.expenses.filter { e in
            let byMe = staffId != nil && e.paidByStaffId == staffId
            let createdByMe = e.createdBy != nil && e.createdBy == auth.session?.userId
            guard byMe || createdByMe else { return false }
            return search.isEmpty || [store.shop(e.storeId)?.name, e.note].compactMap { $0 }.joined(separator: " ").localizedStandardContains(search)
        }
        .sorted { $0.date > $1.date }
        Section {
            SoftCard {
                Text(L.t("myCash")).font(.caption.weight(.medium)).foregroundStyle(Palette.muted)
                Text(Fmt.money(staffId.map { ExpenseMath.cashBalance(store.data.cash, staffId: $0) } ?? 0))
                    .font(.title2.weight(.heavy).monospacedDigit())
            }
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
            HStack(spacing: 10) {
                Button { sheet = .add } label: {
                    Label(L.t("logPurchase"), systemImage: "plus").frame(maxWidth: .infinity).padding(.vertical, 6)
                }
                .primaryActionStyle(accent)
                Button { sheet = .scan } label: {
                    Label(L.t("scanReceipt"), systemImage: "qrcode.viewfinder").frame(maxWidth: .infinity).padding(.vertical, 6)
                }
                .secondaryActionStyle()
            }
            .buttonStyle(.borderless)
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
        }
        .selectionDisabled()
        Section(L.t("recent")) {
            if mine.isEmpty {
                Text(L.t("noExpenses")).foregroundStyle(Palette.muted)
            }
            ForEach(mine) { expense in
                NavigationLink(value: AppRoute.expense(expense.id)) { ExpenseRow(expense: expense) }
            }
        }
    }
}

enum CategoryName {
    static func of(_ category: ExpenseCategory?) -> String {
        guard let category else { return L.t("cat_unknown") }
        if AppLanguage.current == .ar, let ar = category.nameAr, !ar.isEmpty { return ar }
        return category.name
    }
}

struct ExpenseRow: View {
    var expense: Expense
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let shop = store.shop(expense.storeId)
        let category = store.category(expense.categoryId)
        HStack(spacing: 14) {
            ShopTile(shop: shop, fallbackIcon: category?.icon ?? "tag")
            VStack(alignment: .leading, spacing: 2) {
                Text(shop?.name ?? expense.note ?? CategoryName.of(category))
                    .font(.body.weight(.semibold))
                    .lineLimit(1)
                Text(verbatim: "\(CategoryName.of(category)) · \(Fmt.dayMonth(expense.date))\(expense.paidByStaffId != nil ? " · \(expense.paidByName)" : "")")
                    .font(.subheadline)
                    .foregroundStyle(Palette.muted)
                    .lineLimit(1)
                if expense.status != .approved {
                    StatusBadge(text: L.t("status_\(expense.status.rawValue)"), tone: expense.status == .pending ? .warning : .danger)
                        .padding(.top, 2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            AmountLabel(amount: Fmt.money(expense.amount), muted: expense.status == .rejected)
        }
        .padding(.vertical, 4)
        .accessibilityElement(children: .combine)
    }
}
