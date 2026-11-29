import Charts
import SwiftUI

struct ExpensesSplitView: View {
    @State private var selectedID: String?

    var body: some View {
        NavigationSplitView {
            ExpensesListView(selection: $selectedID)
        } detail: {
            NavigationStack {
                Group {
                    if let selectedID {
                        ExpenseDetailView(expenseID: selectedID).id(selectedID)
                    } else {
                        ContentUnavailableView(L.t("tabExpenses"), systemImage: "creditcard", description: Text(L.t("pickExpense")))
                    }
                }
                .appRouteDestinations()
            }
        }
    }
}

/// Expenses grouped by month, with a category chart for the current month.
struct ExpensesListView: View {
    @Binding var selection: String?

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(SyncService.self) private var sync
    @State private var search = ""
    @State private var showAdd = false
    @State private var showStores = false

    var body: some View {
        let visible = visibleExpenses
        let groups = ExpenseMath.groupedByMonth(visible)
        let thisMonth = Dates.currentMonthKey()

        List(selection: $selection) {
            if search.isEmpty {
                CategorySummary(expenses: visible, month: thisMonth)
                    .listRowSeparator(.hidden)
                    .listRowInsets(EdgeInsets(top: 8, leading: Space.screen, bottom: 8, trailing: Space.screen))
                    .selectionDisabled()
            }
            ForEach(groups) { group in
                Section {
                    ForEach(group.items) { expense in
                        NavigationLink(value: expense.id) {
                            ExpenseRow(expense: expense)
                        }
                        .listRowBackground(Color.clear)
                        .swipeActions {
                            if auth.isAdmin || expense.createdBy == auth.session?.userId {
                                Button(role: .destructive) { store.delete(expense) } label: {
                                    Label(L.t("delete"), systemImage: "trash")
                                }
                            }
                        }
                        .swipeActions(edge: .leading) {
                            if auth.isAdmin && expense.status == .pending {
                                Button { store.approve(expense) } label: {
                                    Label(L.t("approve"), systemImage: "checkmark")
                                }
                                .tint(Palette.success)
                            }
                        }
                    }
                } header: {
                    HStack {
                        Text(Fmt.month(group.month))
                        Spacer()
                        Text(Fmt.money(ExpenseMath.total(group.items, month: group.month)))
                            .monospacedDigit()
                    }
                }
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .background(Palette.bg)
        .overlay {
            if visible.isEmpty {
                if search.isEmpty {
                    ContentUnavailableView {
                        Label(L.t("noExpensesTitle"), systemImage: "creditcard")
                    } description: {
                        Text(L.t("expensesBody"))
                    } actions: {
                        Button(L.t("addExpense")) { showAdd = true }
                    }
                } else {
                    ContentUnavailableView.search(text: search)
                }
            }
        }
        .navigationTitle(L.t("tabExpenses"))
        .searchable(text: $search, prompt: L.t("searchExpenses"))
        .refreshable { await sync.syncNow() }
        .toolbar {
            ToolbarItem(placement: .topBarLeading) { PropertyMenu() }
            ToolbarItemGroup(placement: .primaryAction) {
                if auth.isAdmin {
                    Button { showStores = true } label: { Label(L.t("storesTitle"), systemImage: "storefront") }
                }
                Button { showAdd = true } label: { Label(L.t("addExpense"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) { ExpenseFormView(existing: nil) }
        .sheet(isPresented: $showStores) {
            NavigationStack { StoresView() }
        }
    }

    /// Staff see only what they added (FEATURES.md §2).
    private var visibleExpenses: [Expense] {
        store.data.expenses.filter { expense in
            guard store.isVisible(propertyId: expense.propertyId) else { return false }
            if !auth.isAdmin {
                let mine = expense.createdBy != nil && expense.createdBy == auth.session?.userId
                let byMe = auth.session?.staffId != nil && expense.paidByStaffId == auth.session?.staffId
                if !(mine || byMe) { return false }
            }
            let query = search.trimmingCharacters(in: .whitespaces)
            guard !query.isEmpty else { return true }
            let text = [store.shop(expense.storeId)?.name, expense.note, CategoryName.of(store.category(expense.categoryId)), expense.paidByName]
                .compactMap { $0 }.joined(separator: " ")
            return text.localizedStandardContains(query)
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
                Text("\(CategoryName.of(category)) · \(Fmt.dayMonth(expense.date))")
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

/// This month's total and a bar per category (Swift Charts).
private struct CategorySummary: View {
    var expenses: [Expense]
    var month: MonthKey
    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent

    var body: some View {
        let totals = ExpenseMath.byCategory(expenses, month: month)
        let total = totals.reduce(0) { $0 + $1.total }
        VStack(alignment: .leading, spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(L.t("spentIn", "month", Fmt.month(month))).font(.subheadline).foregroundStyle(Palette.muted)
                Text(Fmt.money(total)).font(.title.weight(.heavy).monospacedDigit())
            }
            .accessibilityElement(children: .combine)
            if !totals.isEmpty {
                Chart(totals) { row in
                    BarMark(x: .value(L.t("amount"), row.total), y: .value(L.t("category"), CategoryName.of(store.category(row.categoryId))))
                        .foregroundStyle(accent.accent.gradient)
                        .cornerRadius(4)
                        .annotation(position: .trailing) {
                            Text(Fmt.number(row.total)).font(.caption2.monospacedDigit()).foregroundStyle(Palette.muted)
                        }
                }
                .chartXAxis(.hidden)
                .chartYAxis {
                    AxisMarks { _ in AxisValueLabel().font(.caption) }
                }
                .frame(height: CGFloat(max(totals.count, 1)) * 30 + 10)
            }
        }
        .padding(.vertical, 4)
    }
}
