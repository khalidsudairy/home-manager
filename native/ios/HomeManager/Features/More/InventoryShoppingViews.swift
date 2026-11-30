import SwiftUI

// MARK: - Inventory

/// Stock levels per property. Items at or below their low level go on the shopping list.
struct InventoryView: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var showAdd = false
    @State private var stockCheckProperty: StockCheckTarget?

    struct StockCheckTarget: Identifiable {
        var propertyId: String
        var id: String { propertyId }
    }

    var body: some View {
        List {
            ForEach(visibleProperties) { property in
                let items = store.data.inventory.filter { $0.propertyId == property.id }.sorted { $0.name.localizedCompare($1.name) == .orderedAscending }
                Section {
                    if items.isEmpty {
                        Text(L.t("listEmpty")).foregroundStyle(Palette.muted)
                    }
                    ForEach(items) { item in
                        InventoryRow(item: item)
                            .swipeActions {
                                Button(role: .destructive) { store.delete(item) } label: { Label(L.t("delete"), systemImage: "trash") }
                            }
                    }
                    Button { stockCheckProperty = StockCheckTarget(propertyId: property.id) } label: {
                        Label(L.t("countStock"), systemImage: "checklist")
                    }
                } header: {
                    Text(PropertyName.of(property))
                } footer: {
                    Text(StockCheckText.line(store.latestStockCheck(propertyId: property.id)).text)
                }
            }
        }
        .navigationTitle(L.t("segStock"))
        .locationToolbar()
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { showAdd = true } label: { Label(L.t("addStockItem"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) { InventoryItemForm(properties: visibleProperties) }
        .sheet(item: $stockCheckProperty) { target in
            StockCheckView(propertyId: target.propertyId)
        }
    }

    /// Properties under the switcher, limited to a staff login's own properties.
    private var visibleProperties: [Property] {
        store.data.properties.filter { property in
            guard store.isVisible(propertyId: property.id) else { return false }
            guard !auth.isAdmin, let ids = auth.session?.propertyIds, !ids.isEmpty else { return true }
            return ids.contains(property.id)
        }
    }
}

private struct InventoryRow: View {
    var item: InventoryItem
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                Text(item.name).font(.body.weight(.semibold))
                if Inventory.isLow(item) {
                    StatusBadge(text: item.quantity <= 0 ? L.t("usedUp") : L.t("lowStock"), tone: item.quantity <= 0 ? .danger : .warning)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Stepper(value: Binding(
                get: { item.quantity },
                set: { store.setQuantity(item, to: $0, addedBy: auth.displayName) }
            ), in: 0...9999, step: 1) {
                Text(verbatim: "\(Fmt.number(item.quantity))\(item.unit.map { " \($0)" } ?? "")")
                    .font(.body.monospacedDigit())
                    .frame(minWidth: 60, alignment: .trailing)
            }
            .fixedSize()
            .accessibilityLabel(item.name)
            .accessibilityValue(Text(verbatim: "\(Fmt.number(item.quantity)) \(item.unit ?? "")"))
        }
    }
}

/// Quick −/+ count for every item at a property. "Done" saves the counts and a stock check.
struct StockCheckView: View {
    let propertyId: String
    /// The stock-check task this count was opened from; it's ticked off when the count is done.
    var taskId: String?
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(\.dismiss) private var dismiss
    @State private var counts: [String: Double] = [:]

    var body: some View {
        let items = store.data.inventory.filter { $0.propertyId == propertyId }.sorted { $0.name.localizedCompare($1.name) == .orderedAscending }
        NavigationStack {
            List {
                Section {
                    ForEach(items) { item in
                        Stepper(value: Binding(
                            get: { counts[item.id] ?? item.quantity },
                            set: { counts[item.id] = max($0, 0) }
                        ), in: 0...9999) {
                            HStack {
                                Text(item.name)
                                Spacer()
                                Text(verbatim: "\(Fmt.number(counts[item.id] ?? item.quantity))\(item.unit.map { " \($0)" } ?? "")")
                                    .font(.body.monospacedDigit())
                                    .foregroundStyle((counts[item.id] ?? item.quantity) <= item.lowAt ? Palette.warning : Palette.ink)
                            }
                        }
                    }
                } footer: {
                    Text(L.t("countHint"))
                }
            }
            .navigationTitle(L.t("countTitle"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("finishCount"), onCancel: { dismiss() }) {
                    store.finishStockCheck(propertyId: propertyId, counts: counts, byName: auth.displayName, staffId: auth.session?.staffId, taskId: taskId)
                    dismiss()
                }
            }
        }
    }
}

private struct InventoryItemForm: View {
    let properties: [Property]
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var unit = ""
    @State private var quantity = 1.0
    @State private var lowAt = 1.0
    @State private var propertyId = ""

    var body: some View {
        NavigationStack {
            Form {
                TextField(L.t("itemName"), text: $name)
                TextField(L.t("unit"), text: $unit, prompt: Text(L.t("unitHint")))
                Picker(L.t("propertyKind"), selection: $propertyId) {
                    ForEach(properties) { Text(PropertyName.of($0)).tag($0.id) }
                }
                Stepper(value: $quantity, in: 0...9999) {
                    LabeledContent(L.t("quantity"), value: Fmt.number(quantity))
                }
                Stepper(value: $lowAt, in: 0...9999) {
                    LabeledContent(L.t("lowAt"), value: Fmt.number(lowAt))
                }
            }
            .navigationTitle(L.t("addStockItem"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: !name.trimmingCharacters(in: .whitespaces).isEmpty && !propertyId.isEmpty,
                             onCancel: { dismiss() }) {
                    let item = InventoryItem(id: IDs.new("inv"), propertyId: propertyId, name: name.trimmingCharacters(in: .whitespaces),
                                             unit: HouseholdStore.clean(unit), quantity: quantity, lowAt: lowAt)
                    store.setQuantity(item, to: quantity, addedBy: "")
                    dismiss()
                }
            }
            .onAppear { if propertyId.isEmpty { propertyId = properties.first?.id ?? "" } }
        }
        .presentationDetents([.medium, .large])
    }
}

// MARK: - Shopping list

struct ShoppingListView: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(AppServices.self) private var services
    @State private var newItem = ""
    @State private var newQuantity = ""
    @State private var message: String?
    @State private var adding = false
    @State private var countTarget: StockCountTarget?
    @FocusState private var focused: Bool

    struct StockCountTarget: Identifiable {
        var propertyId: String
        var id: String { propertyId }
    }

    var body: some View {
        let items = store.data.shopping.filter { store.isVisible(propertyId: $0.propertyId) && allowed($0.propertyId) }
        let open = items.filter { !$0.done }
        let done = items.filter(\.done)
        let filter = store.effectivePropertyFilter
        let line = StockCheckText.line(store.latestStockCheck(propertyId: filter == Preferences.allProperties ? nil : filter))
        List {
            Section {
                Label {
                    Text(line.text).font(.subheadline.weight(.semibold))
                } icon: {
                    Image(systemName: "checklist").foregroundStyle(line.stale ? Palette.warning : Palette.success)
                }
                if auth.isAdmin {
                    Button(action: goingShopping) { Label(L.t("imGoingShopping"), systemImage: "cart") }
                }
                if let propertyId = singleProperty {
                    Button { countTarget = StockCountTarget(propertyId: propertyId) } label: {
                        Label(L.t("countStock"), systemImage: "list.clipboard")
                    }
                }
                if let message {
                    Text(message).font(.footnote).foregroundStyle(Palette.muted)
                }
            }
            Section {
                HStack {
                    TextField(L.t("addItemPlaceholder"), text: $newItem)
                        .focused($focused)
                        .submitLabel(.done)
                        .onSubmit(add)
                    TextField(L.t("quantityPlaceholder"), text: $newQuantity)
                        .frame(maxWidth: 90)
                        .multilineTextAlignment(.trailing)
                        .onSubmit(add)
                    if adding {
                        ProgressView()
                    } else {
                        Button(action: add) { Image(systemName: "plus.circle.fill").imageScale(.large) }
                            .buttonStyle(.borderless)
                            .disabled(newItem.trimmingCharacters(in: .whitespaces).isEmpty)
                            .accessibilityLabel(L.t("add"))
                    }
                }
            } footer: {
                Text(L.t("autocorrectNote"))
            }
            Section(L.plural("itemsToBuy", open.count)) {
                if open.isEmpty {
                    Text(L.t("listEmpty")).foregroundStyle(Palette.muted)
                }
                ForEach(open) { item in row(item) }
            }
            if !done.isEmpty {
                Section {
                    ForEach(done) { item in row(item) }
                } header: {
                    HStack {
                        Text(L.t("bought"))
                        Spacer()
                        Button(L.t("clearBought")) { store.clearDoneShopping { store.isVisible(propertyId: $0) && allowed($0) } }
                            .font(.footnote.weight(.semibold))
                    }
                }
            }
        }
        .navigationTitle(L.t("segShopping"))
        .locationToolbar()
        .sensoryFeedback(.success, trigger: done.count)
        .sheet(item: $countTarget) { target in
            StockCheckView(propertyId: target.propertyId)
        }
    }

    private func row(_ item: ShoppingItem) -> some View {
        Button { store.toggle(item) } label: {
            HStack(spacing: 12) {
                Image(systemName: item.done ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(item.done ? Palette.success : Palette.muted)
                VStack(alignment: .leading, spacing: 2) {
                    Text(item.name)
                        .strikethrough(item.done)
                        .foregroundStyle(item.done ? Palette.muted : Palette.ink)
                    Text(subtitle(item))
                        .font(.footnote)
                        .foregroundStyle(Palette.muted)
                    if let original = item.nameOriginal, original != item.name {
                        Text(L.t("corrected", "text", original)).font(.footnote).foregroundStyle(Palette.muted)
                    }
                }
                Spacer()
            }
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(item.done ? .isSelected : [])
        .swipeActions {
            Button(role: .destructive) { store.delete(item) } label: { Label(L.t("delete"), systemImage: "trash") }
        }
    }

    /// The property new items go to: the switcher's, else the person's first.
    private var singleProperty: String? {
        let filter = store.effectivePropertyFilter
        if filter != Preferences.allProperties { return filter }
        if !auth.isAdmin, let first = auth.session?.propertyIds.first { return first }
        return store.data.properties.first?.id
    }

    /// "2 kg · Added by Maria · Farm": built in steps, since one long expression risks
    /// "unable to type-check in reasonable time".
    private func subtitle(_ item: ShoppingItem) -> String {
        var parts: [String] = []
        if let quantity = item.quantity { parts.append(quantity) }
        if !item.addedByName.isEmpty { parts.append(L.t("addedBy", "name", item.addedByName)) }
        if store.data.properties.count > 1 { parts.append(PropertyName.of(id: item.propertyId, in: store)) }
        return parts.joined(separator: " · ")
    }

    private func allowed(_ propertyId: String) -> Bool {
        guard !auth.isAdmin, let ids = auth.session?.propertyIds, !ids.isEmpty else { return true }
        return ids.contains(propertyId)
    }

    private func add() {
        let typed = newItem.trimmingCharacters(in: .whitespaces)
        guard !typed.isEmpty, !adding, let propertyId = singleProperty else { return }
        adding = true
        Task {
            defer { adding = false }
            let fixed = await services.autocorrect.correct(typed, known: store.knownShoppingNames(propertyId: propertyId))
            switch store.addShoppingItem(name: fixed.text, original: fixed.original, quantity: newQuantity,
                                         propertyId: propertyId, addedBy: auth.displayName) {
            case .alreadyListed(let existing):
                message = L.t("alreadyOnList", "name", existing.name)
            case .added:
                message = fixed.original == nil ? nil : L.t("matchedExisting", ["typed": typed, "name": fixed.text])
            }
            newItem = ""
            newQuantity = ""
            focused = true
        }
    }

    /// "I'm going shopping": asks the person who checks stock at this property to count now.
    private func goingShopping() {
        guard let propertyId = singleProperty else { return }
        let asked = store.requestStockCheck(propertyId: propertyId, title: L.t("stockCheckTask"))
        message = asked.map { L.t("stockCheckRequested", "name", $0.name) } ?? L.t("noStockChecker")
    }
}
