import SwiftUI

/// Add or edit an expense (expenses/new.tsx): by hand or from a scanned receipt QR. Warns when it
/// looks like a receipt already saved. Typing a store that doesn't exist adds it; names, aliases
/// and VAT numbers are matched to existing stores first.
struct ExpenseFormView: View {
    let existing: Expense?
    var qr: ReceiptQR?

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(\.dismiss) private var dismiss

    @State private var amount = ""
    @State private var vat = ""
    @State private var date = Dates.todayISO()
    @State private var storeId: String?
    @State private var newStoreName = ""
    @State private var categoryId = ""
    @State private var propertyId = ""
    @State private var method: ExpenseMethod = .mada
    @State private var paidBy = "me"
    @State private var note = ""
    @State private var assetId = ""
    @State private var projectId = ""
    @State private var error: String?
    @State private var duplicateOf: Expense?
    @State private var loaded = false

    private static let newStoreTag = "__new__"

    init(existing: Expense?, qr: ReceiptQR? = nil) {
        self.existing = existing
        self.qr = qr
    }

    var body: some View {
        let isStaff = !auth.isAdmin
        let workers = store.data.staff.filter { $0.status == .active && (propertyId.isEmpty || $0.propertyIds.contains(propertyId)) }
        let assets = store.data.assets.filter { $0.propertyId == propertyId && $0.status != .wishlist }
        let projects = store.data.projects.filter { $0.propertyId == propertyId && $0.status != .done }
        NavigationStack {
            Form {
                if let qr {
                    Section {
                        Label(L.t("fromReceipt") + ": " + qr.seller + (qr.vatNumber.isEmpty ? "" : " · \(L.t("vatNumber")) \(qr.vatNumber)"),
                              systemImage: "qrcode")
                            .font(.footnote)
                    }
                }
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
                        TextField(L.t("storeName"), text: $newStoreName, prompt: Text(L.t("storeSearch")))
                            .textInputAutocapitalization(.words)
                        if let match = Match.shop(named: newStoreName, vatNumber: nil, in: store.data.stores) {
                            Button {
                                selectStore(match.id)
                            } label: {
                                Label(L.t("storeMatched", "store", match.name), systemImage: "link")
                            }
                        } else if !newStoreName.trimmingCharacters(in: .whitespaces).isEmpty {
                            Text(L.t("addAsNewStore", "name", newStoreName.trimmingCharacters(in: .whitespaces)))
                                .font(.footnote).foregroundStyle(Palette.muted)
                        }
                    }
                }
                Section {
                    Picker(L.t("category"), selection: $categoryId) {
                        ForEach(store.data.categories) { category in
                            Label(CategoryName.of(category), systemImage: Symbols.symbol(forIconName: category.icon)).tag(category.id)
                        }
                    }
                    if allowedProperties.count > 1 {
                        Picker(L.t("property"), selection: $propertyId) {
                            ForEach(allowedProperties) { property in
                                Label(PropertyName.of(property), systemImage: Symbols.property(property.kind)).tag(property.id)
                            }
                        }
                    }
                    Picker(L.t("method"), selection: $method) {
                        ForEach(ExpenseMethod.ordered, id: \.self) { m in
                            Text(L.t("em_\(m.rawValue)")).tag(m)
                        }
                    }
                    if !isStaff {
                        Picker(L.t("paidBy"), selection: $paidBy) {
                            Text(L.t("you")).tag("me")
                            ForEach(workers) { Text($0.name).tag($0.id) }
                        }
                    }
                    AmountField(title: L.t("vat"), text: $vat)
                }
                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $note, axis: .vertical)
                    if let original = existing?.noteOriginal, original != existing?.note {
                        Text(L.t("corrected", "text", original)).font(.footnote).foregroundStyle(Palette.muted)
                    }
                }
                if !isStaff && (!assets.isEmpty || !projects.isEmpty) {
                    Section(L.t("linkTo")) {
                        if !assets.isEmpty {
                            Picker(L.t("asset"), selection: $assetId) {
                                Text(L.t("none")).tag("")
                                ForEach(assets) { Text($0.name).tag($0.id) }
                            }
                        }
                        if !projects.isEmpty {
                            Picker(L.t("project"), selection: $projectId) {
                                Text(L.t("none")).tag("")
                                ForEach(projects) { Text($0.name).tag($0.id) }
                            }
                        }
                    }
                }
                if isStaff {
                    Section { NoteText(text: L.t("staffExpenseApproval")) }
                }
                if let duplicateOf {
                    Section {
                        Label {
                            Text(L.t("duplicateWarning", [
                                "store": store.shop(duplicateOf.storeId)?.name ?? "—",
                                "amount": Fmt.money(duplicateOf.amount),
                                "date": Fmt.date(duplicateOf.date),
                            ]))
                        } icon: {
                            Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Palette.warning)
                        }
                        Button(L.t("saveAnyway")) { save(force: true) }
                    }
                }
            }
            .navigationTitle(existing == nil ? L.t("newExpense") : L.t("editExpense"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), onCancel: { dismiss() }) { save(force: false) }
            }
            .onAppear(perform: load)
            .onChange(of: amount) { duplicateOf = nil }
            .onChange(of: date) { duplicateOf = nil }
            .onChange(of: storeId) { duplicateOf = nil }
        }
    }

    /// Staff can only add expenses at the properties they work at.
    private var allowedProperties: [Property] {
        guard !auth.isAdmin, let ids = auth.session?.propertyIds, !ids.isEmpty else { return store.data.properties }
        return store.data.properties.filter { ids.contains($0.id) }
    }

    private func selectStore(_ id: String) {
        storeId = id.isEmpty ? nil : id
        if let shop = store.shop(id) {
            newStoreName = ""
            if let category = shop.defaultCategoryId, store.category(category) != nil { categoryId = category }
        }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let existing {
            amount = Amounts.editable(existing.amount)
            vat = existing.vat.map(Amounts.editable) ?? ""
            date = existing.date
            storeId = existing.storeId
            categoryId = existing.categoryId
            propertyId = existing.propertyId
            method = existing.method
            paidBy = existing.paidByStaffId ?? "me"
            note = existing.note ?? ""
            assetId = existing.links?.assetId ?? ""
            projectId = existing.links?.projectId ?? ""
            return
        }
        categoryId = store.data.categories.first { $0.id == "cat-groceries" }?.id ?? store.data.categories.first?.id ?? ""
        let active = store.effectivePropertyFilter
        propertyId = allowedProperties.contains { $0.id == active } ? active : (allowedProperties.first?.id ?? "")
        if !auth.isAdmin {
            method = .staffCash
            paidBy = auth.session?.staffId ?? "me"
        }
        if let qr {
            amount = Amounts.editable(qr.total)
            vat = qr.vat > 0 ? Amounts.editable(qr.vat) : ""
            if let receiptDate = Zatca.date(qr) { date = receiptDate }
            if let match = Match.shop(named: qr.seller, vatNumber: qr.vatNumber, in: store.data.stores) {
                selectStore(match.id)
            } else {
                storeId = Self.newStoreTag
                newStoreName = qr.seller
            }
        }
    }

    private func save(force: Bool) {
        guard let value = Amounts.positive(amount) else {
            error = L.t("invalidAmount")
            return
        }
        guard !categoryId.isEmpty, !propertyId.isEmpty else {
            error = L.t("required")
            return
        }
        let isStaff = !auth.isAdmin
        var finalStoreId = storeId == Self.newStoreTag ? nil : storeId
        let typed = newStoreName.trimmingCharacters(in: .whitespaces)
        if !force, let duplicate = ExpenseMath.findDuplicate(store.data.expenses, id: existing?.id, date: date, amount: value,
                                                            storeId: finalStoreId ?? (typed.isEmpty ? nil : store.matchingShop(named: typed)?.id),
                                                            qr: qr ?? existing?.receipt?.qr) {
            duplicateOf = duplicate
            return
        }
        if storeId == Self.newStoreTag, !typed.isEmpty {
            if let match = Match.shop(named: typed, vatNumber: qr?.vatNumber, in: store.data.stores) {
                finalStoreId = match.id
            } else {
                var shop = store.shopForTypedName(typed, defaultCategoryId: categoryId)
                if let qr, typed == qr.seller, !qr.vatNumber.isEmpty, shop.vatNumber == nil {
                    shop.vatNumber = qr.vatNumber
                    store.save(shop)
                }
                finalStoreId = shop.id
            }
        }
        let payer = paidBy != "me" ? store.staff(paidBy) : nil
        var expense = existing ?? Expense(
            id: IDs.new("exp"), date: date, amount: value, categoryId: categoryId, propertyId: propertyId,
            method: method, paidByName: auth.displayName, status: isStaff ? .pending : .approved, source: qr == nil ? .manual : .qr
        )
        expense.date = date
        expense.amount = value
        expense.vat = Amounts.positive(vat)
        expense.storeId = finalStoreId
        expense.categoryId = categoryId
        expense.propertyId = propertyId
        expense.method = method
        expense.note = HouseholdStore.clean(note)
        if isStaff {
            if existing == nil {
                expense.paidByStaffId = auth.session?.staffId
                expense.paidByName = auth.displayName
            }
        } else {
            expense.paidByStaffId = payer?.id
            expense.paidByName = payer?.name ?? (existing?.paidByStaffId == nil ? (existing?.paidByName ?? auth.displayName) : auth.displayName)
            var links = expense.links ?? ExpenseLinks()
            links.assetId = assetId.isEmpty ? nil : assetId
            links.projectId = projectId.isEmpty ? nil : projectId
            let empty = links == ExpenseLinks()
            expense.links = empty ? nil : links
        }
        if let qr {
            var receipt = expense.receipt ?? ExpenseReceipt()
            receipt.qr = qr
            expense.receipt = receipt
        }
        if existing == nil { expense.createdBy = auth.session?.userId }
        store.saveExpense(expense, byStaff: isStaff)
        dismiss()
    }
}

struct ExpenseDetailView: View {
    let expenseID: String
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(\.dismiss) private var dismiss
    @State private var showEdit = false
    @State private var confirmDelete = false

    var body: some View {
        if let expense = store.data.expenses.first(where: { $0.id == expenseID }) {
            let shop = store.shop(expense.storeId)
            let canEdit = auth.isAdmin || (expense.paidByStaffId != nil && expense.paidByStaffId == auth.session?.staffId && expense.status == .pending)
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
                    LabeledContent(L.t("property"), value: PropertyName.of(id: expense.propertyId, in: store))
                    LabeledContent(L.t("method"), value: L.t("em_\(expense.method.rawValue)"))
                    LabeledContent(L.t("paidBy"), value: expense.paidByName)
                    if let vat = expense.vat { LabeledContent(L.t("vat"), value: Fmt.money(vat)) }
                    LabeledContent(L.t("status")) {
                        StatusBadge(text: L.t("status_\(expense.status.rawValue)"),
                                    tone: expense.status == .approved ? .success : expense.status == .pending ? .warning : .danger)
                    }
                }
                if let qr = expense.receipt?.qr {
                    Section(L.t("fromReceipt")) {
                        LabeledContent(L.t("seller"), value: qr.seller)
                        if !qr.vatNumber.isEmpty { LabeledContent(L.t("vatNumber"), value: qr.vatNumber) }
                        LabeledContent(L.t("total"), value: Fmt.money(qr.total))
                    }
                }
                if let note = expense.note {
                    Section(L.t("note")) {
                        Text(note)
                        if let original = expense.noteOriginal, original != note {
                            Text(L.t("corrected", "text", original)).font(.footnote).foregroundStyle(Palette.muted)
                        }
                    }
                }
                let asset = store.asset(expense.links?.assetId)
                let project = store.project(expense.links?.projectId)
                if asset != nil || project != nil {
                    Section(L.t("linkTo")) {
                        if let asset {
                            NavigationLink(value: AppRoute.asset(asset.id)) { LabeledContent(L.t("asset"), value: asset.name) }
                        }
                        if let project {
                            NavigationLink(value: AppRoute.project(project.id)) { LabeledContent(L.t("project"), value: project.name) }
                        }
                    }
                }
                if auth.isAdmin && expense.status == .pending {
                    Section {
                        Button { store.setStatus(expense, .approved) } label: { Label(L.t("approve"), systemImage: "checkmark.circle") }
                        Button(role: .destructive) { store.setStatus(expense, .rejected) } label: { Label(L.t("reject"), systemImage: "xmark.circle") }
                    }
                }
                if canEdit {
                    Section {
                        Button(L.t("delete"), role: .destructive) { confirmDelete = true }
                    }
                }
            }
            .navigationTitle(shop?.name ?? L.t("expense"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if canEdit {
                    ToolbarItem(placement: .primaryAction) {
                        Button { showEdit = true } label: { Label(L.t("edit"), systemImage: "pencil") }
                    }
                }
            }
            .sheet(isPresented: $showEdit) { ExpenseFormView(existing: expense) }
            .confirmationDialog(L.t("confirmDelete"), isPresented: $confirmDelete, titleVisibility: .visible) {
                Button(L.t("deleteConfirm"), role: .destructive) {
                    store.deleteExpense(expense)
                    dismiss()
                }
            }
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
        .navigationTitle(L.t("segStores"))
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button { dismiss() } label: { Label(L.t("close"), systemImage: "xmark") }
            }
            ToolbarItem(placement: .primaryAction) {
                Button { showAdd = true } label: { Label(L.t("newStore"), systemImage: "plus") }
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
                Section(L.t("iconLabel")) {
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
            .navigationTitle(existing == nil ? L.t("newStore") : L.t("editStore"))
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
