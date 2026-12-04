import Charts
import SwiftUI

// MARK: - Bills (src/app/bills/[id].tsx)

/// A bill account: provider, average, the last 12 months as bars (unusual months flagged),
/// statements with "Mark paid" (which logs the expense), adding a month's bill.
struct BillDetailView: View {
    let billID: String
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accent) private var accent
    @State private var month = Dates.currentMonthKey()
    @State private var amount = ""
    @State private var due = ""
    @State private var error: String?
    @State private var editing = false
    @State private var confirmDelete = false

    var body: some View {
        if let bill = store.data.bills.first(where: { $0.id == billID }) {
            content(bill)
        } else {
            ContentUnavailableView(L.t("segBills"), systemImage: "bolt")
        }
    }

    private func content(_ bill: Bill) -> some View {
        let history = ExpenseMath.statementsFor(store.data.billStatements, billId: bill.id)
        let last12 = Array(history.suffix(12))
        let average = last12.isEmpty ? 0 : last12.reduce(0) { $0 + $1.amount } / Double(last12.count)
        let unusual = Set(last12.filter { ExpenseMath.isUnusual($0, history: history) }.map(\.id))
        return List {
            Section {
                if let provider = bill.provider { LabeledContent(L.t("providerLabel"), value: provider) }
                if let account = bill.accountNumber { LabeledContent(L.t("accountNumber"), value: account) }
                LabeledContent(L.t("average"), value: Fmt.money(average.rounded()))
            }
            Section(L.t("billHistory")) {
                Chart(last12) { statement in
                    BarMark(x: .value(L.t("statementMonth"), Fmt.month(statement.month, .short, withYear: false)),
                            y: .value(L.t("amount"), statement.amount))
                        .foregroundStyle(unusual.contains(statement.id) ? Palette.danger : accent.accent)
                        .cornerRadius(4)
                }
                .frame(height: 170)
                .accessibilityLabel(L.t("billHistory"))
                if !unusual.isEmpty {
                    Label {
                        Text(L.t("unusualBill"))
                    } icon: {
                        Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Palette.warning)
                    }
                    .font(.footnote)
                }
            }
            Section {
                ForEach(history.reversed()) { statement in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(Fmt.month(statement.month)).font(.body.weight(.semibold))
                            Text(statement.paidOn.map { L.t("paidOn", "date", Fmt.date($0)) } ?? L.t("dueOn", "date", Fmt.date(statement.dueDate)))
                                .font(.subheadline).foregroundStyle(Palette.muted)
                        }
                        Spacer()
                        VStack(alignment: .trailing, spacing: 4) {
                            Text(Fmt.money(statement.amount)).font(.body.weight(.semibold).monospacedDigit())
                            if statement.paidOn != nil {
                                StatusBadge(text: L.t("paid"), tone: .success, systemImage: "checkmark")
                            } else {
                                Button(L.t("markPaid")) { store.pay(statement, bill: bill, paidByName: auth.displayName) }
                                    .buttonStyle(.glass)
                                    .controlSize(.small)
                            }
                        }
                    }
                    .swipeActions {
                        if statement.paidOn == nil {
                            Button(role: .destructive) { store.delete(statement) } label: { Label(L.t("delete"), systemImage: "trash") }
                        }
                    }
                }
            }
            Section(L.t("addStatement")) {
                MonthPicker(title: L.t("statementMonth"), value: $month, monthsBack: 12, monthsAhead: 2)
                AmountField(title: L.t("amount"), text: $amount, error: error)
                ISODatePicker(title: L.t("dueDate"), value: $due)
                Button(L.t("save")) {
                    guard let value = Amounts.positive(amount), Dates.isValidMonthKey(month), Dates.isValidISODate(due) else {
                        error = L.t("invalidAmount")
                        return
                    }
                    store.addStatement(bill: bill, month: month, amount: value, dueDate: due)
                    amount = ""
                    error = nil
                }
            }
            Section {
                Button(L.t("delete"), role: .destructive) { confirmDelete = true }
            }
        }
        .navigationTitle(Text(verbatim: "\(bill.name) · \(PropertyName.of(id: bill.propertyId, in: store))"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { editing = true } label: { Label(L.t("edit"), systemImage: "pencil") }
            }
        }
        .sheet(isPresented: $editing) { BillFormSheet(existing: bill) }
        .confirmationDialog(L.t("confirmDelete"), isPresented: $confirmDelete, titleVisibility: .visible) {
            Button(L.t("deleteConfirm"), role: .destructive) {
                store.delete(bill)
                dismiss()
            }
        }
        .onAppear {
            if due.isEmpty { due = "\(month)-\(Dates.pad(bill.dueDay ?? 20))" }
        }
        .onChange(of: month) { _, newMonth in due = "\(newMonth)-\(Dates.pad(bill.dueDay ?? 20))" }
    }
}

/// Add or edit a bill account.
struct BillFormSheet: View {
    let existing: Bill?
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var kind: BillKind = .electricity
    @State private var name = ""
    @State private var propertyId = ""
    @State private var provider = ""
    @State private var account = ""
    @State private var dueDay = 20
    @State private var loaded = false

    var body: some View {
        NavigationStack {
            Form {
                Picker(L.t("assetType"), selection: $kind) {
                    ForEach(BillKind.allCases, id: \.self) { kind in
                        Label(L.t("bill_\(kind.rawValue)"), systemImage: BillSymbols.of(kind)).tag(kind)
                    }
                }
                TextField(L.t("assetName"), text: $name, prompt: Text(L.t("bill_\(kind.rawValue)")))
                Picker(L.t("property"), selection: $propertyId) {
                    ForEach(store.data.properties) { Text(PropertyName.of($0)).tag($0.id) }
                }
                TextField(L.t("providerLabel"), text: $provider)
                TextField(L.t("accountNumber"), text: $account)
                Stepper(value: $dueDay, in: 1...28) {
                    LabeledContent(L.t("dueDay"), value: "\(dueDay)")
                }
            }
            .navigationTitle(existing == nil ? L.t("addBill") : existing?.name ?? "")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveBill"), canConfirm: !propertyId.isEmpty, onCancel: { dismiss() }) {
                    let trimmed = name.trimmingCharacters(in: .whitespaces)
                    var bill = existing ?? Bill(id: IDs.new("bill"), kind: kind, name: "", propertyId: propertyId)
                    bill.kind = kind
                    bill.name = trimmed.isEmpty ? L.t("bill_\(kind.rawValue)") : trimmed
                    bill.propertyId = propertyId
                    bill.provider = HouseholdStore.clean(provider)
                    bill.accountNumber = HouseholdStore.clean(account)
                    bill.dueDay = dueDay
                    store.save(bill)
                    dismiss()
                }
            }
            .onAppear {
                guard !loaded else { return }
                loaded = true
                if let bill = existing {
                    kind = bill.kind
                    name = bill.name
                    propertyId = bill.propertyId
                    provider = bill.provider ?? ""
                    account = bill.accountNumber ?? ""
                    dueDay = bill.dueDay ?? 20
                } else {
                    let active = store.effectivePropertyFilter
                    propertyId = active != Preferences.allProperties ? active : (store.data.properties.first?.id ?? "")
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

// MARK: - Subscriptions (src/app/subscriptions/[id].tsx)

/// Add (`subscriptionID == nil`) or edit a subscription. "Renewed" logs the payment and moves the date on.
struct SubscriptionDetailView: View {
    let subscriptionID: String?
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var amount = ""
    @State private var cycle: SubscriptionCycle = .monthly
    @State private var next = Dates.addDays(Dates.todayISO(), 30)
    @State private var categoryId = "cat-subscriptions"
    @State private var method: ExpenseMethod = .credit
    @State private var active = true
    @State private var error: String?
    @State private var loaded = false

    private var existing: SubscriptionItem? { store.data.subscriptions.first { $0.id == subscriptionID } }

    var body: some View {
        Form {
            Section {
                LabeledTextField(title: L.t("assetName"), text: $name, error: error)
                AmountField(title: L.t("amount"), text: $amount)
                Picker(L.t("cycle"), selection: $cycle) {
                    Text(L.t("monthly")).tag(SubscriptionCycle.monthly)
                    Text(L.t("yearly")).tag(SubscriptionCycle.yearly)
                }
                .pickerStyle(.segmented)
                ISODatePicker(title: L.t("nextRenewalLabel"), value: $next)
            }
            Section {
                Picker(L.t("category"), selection: $categoryId) {
                    ForEach(store.data.categories) { category in
                        Label(CategoryName.of(category), systemImage: Symbols.symbol(forIconName: category.icon)).tag(category.id)
                    }
                }
                Picker(L.t("method"), selection: $method) {
                    ForEach(ExpenseMethod.ordered.filter { $0 != .staffCash }, id: \.self) { Text(L.t("em_\($0.rawValue)")).tag($0) }
                }
                Toggle(L.t("activeLabel"), isOn: $active)
            }
            if let existing {
                Section {
                    if active {
                        Button { renewed() } label: { Label(L.t("markRenewed"), systemImage: "repeat") }
                    }
                    Button(L.t("delete"), role: .destructive) {
                        store.delete(existing)
                        dismiss()
                    }
                }
            }
        }
        .navigationTitle(existing?.name ?? L.t("addSubscription"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if subscriptionID == nil {
                ToolbarItem(placement: .cancellationAction) {
                    Button { dismiss() } label: { Label(L.t("cancel"), systemImage: "xmark") }
                }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button {
                    if let sub = build() {
                        store.save(sub)
                        dismiss()
                    }
                } label: {
                    Label(L.t("saveSubscription"), systemImage: "checkmark")
                }
            }
        }
        .onAppear(perform: load)
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        guard let sub = existing else { return }
        name = sub.name
        amount = Amounts.editable(sub.amount)
        cycle = sub.cycle
        next = sub.nextRenewal
        categoryId = sub.categoryId
        method = sub.method
        active = sub.active
    }

    private func build() -> SubscriptionItem? {
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty, let value = Amounts.positive(amount), Dates.isValidISODate(next) else {
            error = L.t("invalidAmount")
            return nil
        }
        var sub = existing ?? SubscriptionItem(id: IDs.new("sub"), name: trimmed, amount: value, cycle: cycle, nextRenewal: next,
                                               categoryId: categoryId, method: method, active: active)
        sub.name = trimmed
        sub.amount = value
        sub.cycle = cycle
        sub.nextRenewal = next
        sub.categoryId = categoryId
        sub.method = method
        sub.active = active
        return sub
    }

    private func renewed() {
        guard let sub = build() else { return }
        let propertyId = store.effectivePropertyFilter != Preferences.allProperties ? store.effectivePropertyFilter : (store.data.properties.first?.id ?? "")
        store.renew(sub, propertyId: propertyId, paidByName: auth.displayName)
        dismiss()
    }
}

// MARK: - Budgets (src/app/expenses/budgets.tsx)

struct BudgetsSheet: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var values: [String: String] = [:]
    @State private var loaded = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    ForEach(store.data.categories) { category in
                        AmountField(title: CategoryName.of(category), text: Binding(
                            get: { values[category.id] ?? "" },
                            set: { values[category.id] = $0 }
                        ))
                    }
                } footer: {
                    Text(L.t("budgetHint"))
                }
            }
            .navigationTitle(L.t("budgetsTitle"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveBudgets"), onCancel: { dismiss() }) {
                    var limits: [String: Double?] = [:]
                    for category in store.data.categories {
                        limits[category.id] = Amounts.positive(values[category.id] ?? "")
                    }
                    store.setBudgets(limits)
                    dismiss()
                }
            }
            .onAppear {
                guard !loaded else { return }
                loaded = true
                for budget in store.data.budgets { values[budget.categoryId] = Amounts.editable(budget.monthlyLimit) }
            }
        }
    }
}

// MARK: - Staff cash (src/app/cash/[staffId].tsx)

/// A worker's cash float: balance, give cash or record returned cash, and the history.
struct CashView: View {
    let staffID: String
    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent
    @State private var kind: CashKind = .topup
    @State private var amount = ""
    @State private var date = Dates.todayISO()
    @State private var note = ""
    @State private var error: String?

    var body: some View {
        if let person = store.staff(staffID) {
            let items = store.data.cash.filter { $0.staffId == person.id }.sorted { $0.date > $1.date }
            List {
                Section {
                    SoftCard {
                        Text(L.t("cashBalance")).font(.caption.weight(.medium)).foregroundStyle(Palette.muted)
                        Text(Fmt.money(ExpenseMath.cashBalance(store.data.cash, staffId: person.id)))
                            .font(.largeTitle.weight(.heavy).monospacedDigit())
                    }
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                }
                Section {
                    Picker(L.t("giveCash"), selection: $kind) {
                        Text(L.t("giveCash")).tag(CashKind.topup)
                        Text(L.t("returnCash")).tag(CashKind.return)
                    }
                    .pickerStyle(.segmented)
                    AmountField(title: L.t("amount"), text: $amount, error: error)
                    ISODatePicker(title: L.t("date"), value: $date)
                    TextField(L.t("note"), text: $note, prompt: Text(L.t("optional")))
                    Button(L.t("saveCash")) {
                        guard let value = Amounts.positive(amount), Dates.isValidISODate(date) else {
                            error = L.t("invalidAmount")
                            return
                        }
                        store.addCash(staffId: person.id, kind: kind, amount: value, date: date, note: note)
                        amount = ""
                        note = ""
                        error = nil
                    }
                }
                Section(L.t("historyLabel")) {
                    if items.isEmpty {
                        Text(L.t("cashNone")).foregroundStyle(Palette.muted)
                    }
                    ForEach(items) { item in
                        let expense: Expense? = item.expenseId.flatMap { id in store.data.expenses.first { $0.id == id } }
                        // Built in steps: one long expression risks "unable to type-check in reasonable time".
                        let spentOn: String? = expense?.note ?? expense.flatMap { store.shop($0.storeId)?.name }
                        let parts: [String?] = [Fmt.date(item.date), spentOn, item.note]
                        let subtitle: String = parts.compactMap { $0 }.joined(separator: " · ")
                        InfoRow(title: L.t("cash_\(item.kind.rawValue)"), subtitle: subtitle) {
                            IconTile(systemImage: item.kind == .topup ? "plus" : item.kind == .return ? "arrow.uturn.backward" : "cart",
                                     tone: item.kind == .topup ? .success : .neutral)
                        } trailing: {
                            Text(verbatim: "\(item.amount > 0 ? "+" : "−")\(Fmt.money(abs(item.amount)))")
                                .font(.body.weight(.semibold).monospacedDigit())
                                .foregroundStyle(item.amount > 0 ? Palette.success : Palette.ink)
                        }
                        .swipeActions {
                            if item.expenseId == nil {
                                Button(role: .destructive) { store.delete(item) } label: { Label(L.t("delete"), systemImage: "trash") }
                            }
                        }
                    }
                }
            }
            .navigationTitle(Text(verbatim: "\(L.t("segCash")) · \(person.name)"))
            .navigationBarTitleDisplayMode(.inline)
        } else {
            ContentUnavailableView(L.t("segCash"), systemImage: "banknote")
        }
    }
}
