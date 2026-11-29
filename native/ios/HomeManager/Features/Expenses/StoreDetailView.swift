import Charts
import SwiftUI

/// A store's page: its tile, what was spent there (total, this month, average per visit, the last
/// six months), its VAT number and other spellings, recent expenses, Edit and Delete.
/// Totals count approved expenses only, like the rest of Expenses.
struct StoreDetailView: View {
    let shopID: String

    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent
    @Environment(\.dismiss) private var dismiss
    @State private var showEdit = false
    @State private var confirmDelete = false

    var body: some View {
        if let shop = store.shop(shopID) {
            let month = Dates.currentMonthKey()
            let expenses = ExpenseMath.counted(store.data.expenses)
                .filter { $0.storeId == shop.id && store.isVisible(propertyId: $0.propertyId) }
                .sorted { $0.date > $1.date }
            let total = ExpenseMath.sum(expenses)
            let average = expenses.isEmpty ? 0 : ExpenseMath.round2(total / Double(expenses.count))
            let trend = ExpenseMath.monthlyTotals(expenses, end: month, count: 6)
            List {
                Section {
                    VStack(spacing: 10) {
                        ShopTile(shop: shop, size: 72)
                        Text(shop.name).font(.title2.weight(.heavy)).multilineTextAlignment(.center)
                        if let categoryId = shop.defaultCategoryId {
                            Text(CategoryName.of(store.category(categoryId))).font(.subheadline).foregroundStyle(Palette.muted)
                        }
                        if !expenses.isEmpty {
                            Text(L.t("storeStats", ["amount": Fmt.money(total), "count": String(expenses.count)]))
                                .font(.subheadline).foregroundStyle(Palette.muted)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .listRowBackground(Color.clear)
                }
                Section {
                    StatStrip(items: [
                        .init(label: L.t("totalSpent"), value: Fmt.money(total)),
                        .init(label: L.t("thisMonth"), value: Fmt.money(ExpenseMath.sum(ExpenseMath.inMonth(expenses, month)))),
                        .init(label: L.t("average"), value: Fmt.money(average)),
                    ])
                    .padding(.vertical, 6)
                }
                if !expenses.isEmpty {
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
                }
                if shop.vatNumber != nil || !(shop.aliases ?? []).isEmpty {
                    Section(L.t("details")) {
                        if let vat = shop.vatNumber { LabeledContent(L.t("vatNumber"), value: vat) }
                        if let aliases = shop.aliases, !aliases.isEmpty {
                            LabeledContent(L.t("otherNames"), value: aliases.joined(separator: ", "))
                        }
                    }
                }
                Section(L.t("recent")) {
                    if expenses.isEmpty {
                        Text(L.t("noExpensesTitle")).foregroundStyle(Palette.muted)
                    }
                    ForEach(Array(expenses.prefix(20))) { expense in
                        NavigationLink(value: AppRoute.expense(expense.id)) { ExpenseRow(expense: expense) }
                    }
                }
                Section {
                    Button(L.t("delete"), role: .destructive) { confirmDelete = true }
                }
            }
            .navigationTitle(shop.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button(L.t("edit")) { showEdit = true }
                }
            }
            .sheet(isPresented: $showEdit) { StoreFormView(existing: shop) }
            .confirmationDialog(L.t("confirmDelete"), isPresented: $confirmDelete, titleVisibility: .visible) {
                Button(L.t("deleteConfirm"), role: .destructive) {
                    store.delete(shop)
                    dismiss()
                }
            }
        } else {
            ContentUnavailableView(L.t("store"), systemImage: "storefront")
        }
    }
}
