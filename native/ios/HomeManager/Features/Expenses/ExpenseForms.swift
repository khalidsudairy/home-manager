import SwiftUI

/// Add or edit an expense by hand: amount, date, store, category, property, method, note.
/// Typing a store that doesn't exist adds it (and matches existing stores and their aliases).
struct ExpenseFormView: View {
    let existing: Expense?

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(\.dismiss) private var dismiss

    @State private var amount = ""
    @State private var date = Dates.todayISO()
    @State private var storeId: String?
    @State private var newStoreName = ""
    @State private var categoryId = ""
    @State private var propertyId = ""
    @State private var method: ExpenseMethod = .mada
    @State private var note = ""
    @State private var error: String?
    @State private var loaded = false

    private static let newStoreTag = "__new__"

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    AmountField(title: L.t("amount"), text: $amount, error: error)
                    ISODatePicker(title: L.t("date"), value: $date, range: Dates.date(from: "2000-01-01")...Date.now.addingTimeInterval(86_400))
                }
                Section(L.t("store")) {
                    Picker(L.t("store"), selection: Binding(
                        get: { storeId ?? "" },
                        set: { selectStore($0) }
                    )) {
                        Text(L.t("noStore")).tag("")
                        ForEach(store.data.stores.sorted { $0.name.localizedCompare($1.name) == .orderedAscending }) { shop in
                            Text(shop.name).tag(shop.id)
                        }
                        Text(L.t("newStore")).tag(Self.newStoreTag)
                    }
                    if storeId == Self.newStoreTag {
                        TextField(L.t("storeName"), text: $newStoreName)
                            .textInputAutocapitalization(.words)
                        if let match = store.matchingShop(named: newStoreName) {
                            Text(L.t("storeMatches", "name", match.name)).font(.footnote).foregroundStyle(Palette.muted)
                        }
                    }
                }
                Section {
                    Picker(L.t("category"), selection: $categoryId) {
                        ForEach(store.data.categories) { category in
                            Label(CategoryName.of(category), systemImage: Symbols.symbol(forIconName: category.icon)).tag(category.id)
                        }
                    }
                    Picker(L.t("propertyKind"), selection: $propertyId) {
                        ForEach(allowedProperties) { property in
                            Label(PropertyName.of(property), systemImage: Symbols.property(property.kind)).tag(property.id)
                        }
                    }
                    Picker(L.t("method"), selection: $method) {
                        ForEach(ExpenseMethod.ordered, id: \.self) { m in
                            Text(L.t("expenseMethod_\(m.rawValue)")).tag(m)
                        }
                    }
                }
                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $note, axis: .vertical)
                }
                if !auth.isAdmin {
                    Section { NoteText(text: L.t("staffExpenseApproval")) }
                }
            }
            .navigationTitle(existing == nil ? L.t("addExpense") : L.t("editExpense"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), onCancel: { dismiss() }, onConfirm: save)
            }
            .onAppear(perform: load)
        }
    }

    /// Staff can only add expenses at the properties they work at.
    private var allowedProperties: [Property] {
        guard !auth.isAdmin, let ids = auth.session?.propertyIds, !ids.isEmpty else { return store.data.properties }
        return store.data.properties.filter { ids.contains($0.id) }
    }

    private func selectStore(_ id: String) {
        storeId = id.isEmpty ? nil : id
        if let shop = store.shop(id), let category = shop.defaultCategoryId, store.category(category) != nil {
            categoryId = category
        }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let existing {
            amount = Amounts.editable(existing.amount)
            date = existing.date
            storeId = existing.storeId
            categoryId = existing.categoryId
            propertyId = existing.propertyId
            method = existing.method
            note = existing.note ?? ""
        } else {
            categoryId = store.data.categories.first?.id ?? ""
            let active = store.effectivePropertyFilter
            propertyId = allowedProperties.contains { $0.id == active } ? active : (allowedProperties.first?.id ?? "")
            if !auth.isAdmin { method = .staffCash }
        }
    }

    private func save() {
        guard let value = Amounts.positive(amount) else {
            error = L.t("invalidAmount")
            return
        }
        guard !categoryId.isEmpty, !propertyId.isEmpty else {
            error = L.t("required")
            return
        }
        var finalStoreId = storeId
        if storeId == Self.newStoreTag {
            let typed = newStoreName.trimmingCharacters(in: .whitespaces)
            finalStoreId = typed.isEmpty ? nil : store.shopForTypedName(typed, defaultCategoryId: categoryId).id
        }
        let isStaff = !auth.isAdmin
        var expense = existing ?? Expense(
            id: IDs.new("exp"), date: date, amount: value, categoryId: categoryId, propertyId: propertyId,
            method: method, paidByName: auth.displayName, status: isStaff ? .pending : .approved, source: .manual
        )
        expense.date = date
        expense.amount = value
        expense.storeId = finalStoreId
        expense.categoryId = categoryId
        expense.propertyId = propertyId
        expense.method = method
        expense.note = HouseholdStore.clean(note)
        if existing == nil {
            expense.createdBy = auth.session?.userId
            if isStaff { expense.paidByStaffId = auth.session?.staffId }
        }
        store.save(expense)
        dismiss()
    }
}

struct ExpenseDetailView: View {
    let expenseID: String
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var showEdit = false

    var body: some View {
        if let expense = store.data.expenses.first(where: { $0.id == expenseID }) {
            let shop = store.shop(expense.storeId)
            Form {
                Section {
                    HStack(spacing: 14) {
                        ShopTile(shop: shop, fallbackIcon: store.category(expense.categoryId)?.icon ?? "tag", size: 56)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(Fmt.money(expense.amount)).font(.title2.weight(.heavy).monospacedDigit())
                            Text(shop?.name ?? CategoryName.of(store.category(expense.categoryId))).foregroundStyle(Palette.muted)
                        }
                    }
                    .accessibilityElement(children: .combine)
                }
                Section {
                    LabeledContent(L.t("date"), value: Fmt.date(expense.date))
                    LabeledContent(L.t("category"), value: CategoryName.of(store.category(expense.categoryId)))
                    LabeledContent(L.t("propertyKind"), value: PropertyName.of(id: expense.propertyId, in: store))
                    LabeledContent(L.t("method"), value: L.t("expenseMethod_\(expense.method.rawValue)"))
                    LabeledContent(L.t("paidBy"), value: expense.paidByName)
                    if let vat = expense.vat { LabeledContent(L.t("vat"), value: Fmt.money(vat)) }
                    LabeledContent(L.t("status")) {
                        StatusBadge(text: L.t("status_\(expense.status.rawValue)"),
                                    tone: expense.status == .approved ? .success : expense.status == .pending ? .warning : .danger)
                    }
                }
                if let note = expense.note {
                    Section(L.t("note")) {
                        Text(note)
                        if let original = expense.noteOriginal, original != note {
                            Text(L.t("correctedFrom", "text", original)).font(.footnote).foregroundStyle(Palette.muted)
                        }
                    }
                }
                if let projectId = expense.links?.projectId, let project = store.project(projectId) {
                    Section { LabeledContent(L.t("projectsTitle"), value: project.name) }
                }
                if auth.isAdmin && expense.status == .pending {
                    Section {
                        Button { store.approve(expense) } label: { Label(L.t("approve"), systemImage: "checkmark.circle") }
                        Button(role: .destructive) { store.reject(expense) } label: { Label(L.t("reject"), systemImage: "xmark.circle") }
                    }
                }
            }
            .navigationTitle(shop?.name ?? L.t("expense"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if auth.isAdmin || expense.createdBy == auth.session?.userId {
                    ToolbarItem(placement: .primaryAction) {
                        Button { showEdit = true } label: { Label(L.t("edit"), systemImage: "pencil") }
                    }
                }
            }
            .sheet(isPresented: $showEdit) { ExpenseFormView(existing: expense) }
        } else {
            ContentUnavailableView(L.t("expense"), systemImage: "creditcard")
        }
    }
}

/// Stores with their tile, default category and VAT number.
struct StoresView: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var editing: Shop?
    @State private var showAdd = false

    var body: some View {
        List {
            ForEach(store.data.stores.sorted { $0.name.localizedCompare($1.name) == .orderedAscending }) { shop in
                Button { editing = shop } label: {
                    HStack(spacing: 14) {
                        ShopTile(shop: shop)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(shop.name).font(.body.weight(.semibold)).foregroundStyle(Palette.ink)
                            Text(CategoryName.of(store.category(shop.defaultCategoryId)))
                                .font(.subheadline).foregroundStyle(Palette.muted)
                        }
                        Spacer()
                        let count = store.data.expenses.filter { $0.storeId == shop.id }.count
                        Text(L.plural("expensesCount", count)).font(.caption).foregroundStyle(Palette.muted)
                    }
                }
                .swipeActions {
                    Button(role: .destructive) { store.delete(shop) } label: { Label(L.t("delete"), systemImage: "trash") }
                }
            }
        }
        .navigationTitle(L.t("storesTitle"))
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button { dismiss() } label: { Label(L.t("close"), systemImage: "xmark") }
            }
            ToolbarItem(placement: .primaryAction) {
                Button { showAdd = true } label: { Label(L.t("addStore"), systemImage: "plus") }
            }
        }
        .sheet(item: $editing) { StoreFormView(existing: $0) }
        .sheet(isPresented: $showAdd) { StoreFormView(existing: nil) }
    }
}

struct StoreFormView: View {
    let existing: Shop?
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var icon = "cart"
    @State private var color = "#2C9A5A"
    @State private var categoryId = ""
    @State private var vatNumber = ""
    @State private var loaded = false

    private static let colors = ["#2C9A5A", "#1F62D1", "#C62F2F", "#EE6C1F", "#0F9585", "#A14FCF", "#DC2F62", "#3D3D3D"]

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    HStack {
                        Spacer()
                        ShopTile(shop: Shop(id: "preview", name: name, icon: icon, color: color), size: 72)
                        Spacer()
                    }
                    .listRowBackground(Color.clear)
                }
                Section {
                    TextField(L.t("storeName"), text: $name).textInputAutocapitalization(.words)
                    Picker(L.t("defaultCategory"), selection: $categoryId) {
                        Text(L.t("notSet")).tag("")
                        ForEach(store.data.categories) { Text(CategoryName.of($0)).tag($0.id) }
                    }
                    TextField(L.t("vatNumber"), text: $vatNumber).keyboardType(.numberPad)
                }
                Section(L.t("icon")) {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 6), spacing: 12) {
                        ForEach(Symbols.storeIconNames, id: \.self) { name in
                            Button { icon = name } label: {
                                Image(systemName: Symbols.symbol(forIconName: name))
                                    .frame(width: 40, height: 40)
                                    .background(icon == name ? Palette.lineStrong : Palette.soft, in: Circle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(name)
                            .accessibilityAddTraits(icon == name ? .isSelected : [])
                        }
                    }
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 8), spacing: 12) {
                        ForEach(Self.colors, id: \.self) { hex in
                            Button { color = hex } label: {
                                Circle().fill(Color(hexString: hex)).frame(width: 30, height: 30)
                                    .overlay(Circle().strokeBorder(Palette.ink, lineWidth: color == hex ? 2 : 0).padding(-3))
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(hex)
                            .accessibilityAddTraits(color == hex ? .isSelected : [])
                        }
                    }
                }
            }
            .navigationTitle(existing == nil ? L.t("addStore") : L.t("editStore"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: !name.trimmingCharacters(in: .whitespaces).isEmpty,
                             onCancel: { dismiss() }, onConfirm: save)
            }
            .onAppear {
                guard !loaded else { return }
                loaded = true
                if let existing {
                    name = existing.name
                    icon = existing.icon
                    color = existing.color
                    categoryId = existing.defaultCategoryId ?? ""
                    vatNumber = existing.vatNumber ?? ""
                }
            }
        }
    }

    private func save() {
        var shop = existing ?? Shop(id: IDs.new("store"), name: "", icon: icon, color: color)
        shop.name = name.trimmingCharacters(in: .whitespaces)
        shop.icon = icon
        shop.color = color
        shop.defaultCategoryId = categoryId.isEmpty ? nil : categoryId
        shop.vatNumber = HouseholdStore.clean(vatNumber)
        store.save(shop)
        dismiss()
    }
}
