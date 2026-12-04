import SwiftUI

/// An asset (assets/[id]/index.tsx): photo hero, details, key dates, vehicle papers, mileage and
/// oil change, fines and accidents, spare parts (add to the shopping list), price and value
/// (Admins only), maintenance, linked expenses, documents, QR sticker.
struct AssetDetailView: View {
    let assetID: String

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var showEdit = false
    @State private var showDocument = false
    @State private var showMileage = false
    @State private var showReport = false
    @State private var showSticker = false
    @State private var showEvent = false
    @State private var photoAdder = AssetPhotoAdder()
    @State private var partName = ""
    @State private var partSpec = ""
    @State private var addedPart: String?

    var body: some View {
        if let asset = store.asset(assetID) {
            content(asset)
        } else {
            ContentUnavailableView(L.t("tabAssets"), systemImage: "shippingbox")
        }
    }

    private func content(_ asset: Asset) -> some View {
        let today = Dates.todayISO()
        let cost = store.cost(forAsset: asset.id)
        let jobs = store.data.jobs.filter { $0.assetId == asset.id }
        let linked = store.data.expenses.filter { $0.links?.assetId == asset.id }.sorted { $0.date > $1.date }.prefix(10)
        let dates = Reminders.datedItems(for: asset).map { DateItem(kind: $0.0, date: $0.1, days: Dates.daysBetween(today, $0.1)) }
            .sorted { $0.days < $1.days }
        return List {
            Section {
                VStack(spacing: 10) {
                    AssetHeroView(asset: asset)
                        .frame(height: 230)
                    Text(asset.name).font(.title2.weight(.heavy)).multilineTextAlignment(.center)
                    Text([asset.brand, asset.model, asset.specs].compactMap { $0 }.joined(separator: " · ").nonEmpty ?? L.t("type_\(asset.type.rawValue)"))
                        .font(.subheadline).foregroundStyle(Palette.muted).multilineTextAlignment(.center)
                    Text([asset.location, PropertyName.of(id: asset.propertyId, in: store)].compactMap { $0 }.joined(separator: " · "))
                        .font(.subheadline).foregroundStyle(Palette.muted)
                    StatusBadge(text: L.t("astatus_\(asset.status.rawValue)"),
                                tone: asset.status == .working ? .success : asset.status == .wishlist ? .neutral : .danger)
                }
                .frame(maxWidth: .infinity)
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets(top: 0, leading: 0, bottom: 8, trailing: 0))
                .accessibilityElement(children: .combine)
            }

            if auth.isAdmin && asset.status != .wishlist {
                Section {
                    StatStrip(items: [
                        .init(label: L.t("valueNow"), value: AssetMath.estimatedValue(asset, cost: cost, today: today).map(Fmt.money) ?? "—"),
                        .init(label: L.t("costOfOwnership"),
                              value: Fmt.money(AssetMath.totalCost(asset, cost: cost, expenses: store.data.expenses, jobs: store.data.jobs, logs: store.data.jobLogs))),
                        .init(label: L.t("warranty"), value: asset.warrantyEnd.map(Fmt.date) ?? L.t("noWarranty"),
                              tone: (asset.warrantyEnd ?? "9999") < today ? .danger : nil),
                    ])
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                }
            }

            Section {
                Button { showReport = true } label: { Label(L.t("reportProblem"), systemImage: "exclamationmark.bubble") }
            }

            AssetPhotosSection(asset: asset, canEdit: auth.isAdmin, adder: photoAdder)

            if !dates.isEmpty {
                Section(L.t("keyDates")) {
                    ForEach(dates) { item in
                        LabeledContent {
                            StatusBadge(text: ExpiryText.text(days: item.days, date: item.date), tone: Tone(days: item.days))
                        } label: {
                            Label {
                                Text(AssetAlertText.label(item.kind))
                                Text(Fmt.date(item.date))
                            } icon: {
                                Image(systemName: Symbols.assetAlert(item.kind))
                            }
                        }
                    }
                }
            }

            Section(L.t("details")) {
                optionalRow(L.t("brand"), asset.brand)
                optionalRow(L.t("model"), asset.model)
                optionalRow(L.t("serial"), asset.serial)
                optionalRow(L.t("specs"), asset.specs)
                if let date = asset.purchaseDate { LabeledContent(L.t("purchaseDate"), value: Fmt.date(date)) }
                if let shop = store.shop(asset.storeId) { LabeledContent(L.t("store"), value: shop.name) }
                if let wish = asset.wishlist {
                    if let price = wish.expectedPrice { LabeledContent(L.t("expectedPrice"), value: Fmt.money(price)) }
                    if let link = wish.link, let url = URL(string: link) {
                        Link(destination: url) { Label(L.t("productLink"), systemImage: "link") }
                    }
                }
            }

            if let vehicle = asset.vehicle {
                Section(L.t("vehicleSection")) {
                    optionalRow(L.t("plate"), vehicle.plate)
                    optionalRow(L.t("vin"), vehicle.vin)
                    if let driver = store.staff(vehicle.driverStaffId) { LabeledContent(L.t("driver"), value: driver.name) }
                    optionalRow(L.t("insuranceCompany"), vehicle.insuranceCompany)
                    let latest = vehicle.mileage.max(by: { $0.date < $1.date })
                    LabeledContent(L.t("mileage"), value: latest.map { L.t("kmValue", "n", Fmt.number($0.km)) } ?? "—")
                    if let last = vehicle.lastOil {
                        LabeledContent(L.t("lastOilChange"), value: "\(Fmt.date(last.date)) · \(L.t("kmValue", "n", Fmt.number(last.km)))")
                    }
                    if let km = Reminders.oilChangeKm(vehicle) {
                        LabeledContent(L.t("oilDueAtKm"), value: L.t("kmValue", "n", Fmt.number(km.dueAt)))
                    }
                    if auth.isAdmin {
                        Button { showMileage = true } label: { Label(L.t("addReading"), systemImage: "gauge.with.dots.needle.33percent") }
                        Button { oilChangedToday(asset) } label: { Label(L.t("oilDone"), systemImage: "drop.halffull") }
                    }
                }
                Section {
                    let events = store.data.vehicleEvents.filter { $0.assetId == asset.id }.sorted { $0.date > $1.date }
                    if events.isEmpty {
                        Text(L.t("noHistory")).foregroundStyle(Palette.muted)
                    }
                    ForEach(events) { event in
                        LabeledContent {
                            Text(event.amount.map(Fmt.money) ?? "").monospacedDigit()
                        } label: {
                            Label {
                                Text(L.t("ve_\(event.kind.rawValue)"))
                                Text([Fmt.date(event.date), event.note].compactMap { $0 }.joined(separator: " · "))
                            } icon: {
                                Image(systemName: event.kind == .fine ? "receipt" : "car.side.rear.and.collision.and.car.side.front")
                            }
                        }
                        .swipeActions {
                            if auth.isAdmin {
                                Button(role: .destructive) { store.delete(event) } label: { Label(L.t("delete"), systemImage: "trash") }
                            }
                        }
                    }
                    if auth.isAdmin {
                        Button { showEvent = true } label: { Label(L.t("addFine"), systemImage: "plus") }
                    }
                } header: {
                    Text(L.t("finesAccidents"))
                }
            }

            if let smart = asset.smart, smart.app != nil || smart.hub != nil {
                Section(L.t("smartSection")) {
                    optionalRow(L.t("smartApp"), smart.app)
                    optionalRow(L.t("smartHub"), smart.hub)
                }
            }

            if asset.type != .vehicle && asset.status != .wishlist {
                Section {
                    ForEach(asset.spareParts ?? []) { part in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(part.name)
                                if let spec = part.spec { Text(spec).font(.footnote).foregroundStyle(Palette.muted) }
                            }
                            Spacer()
                            Button { partToShopping(asset, [part.name, part.spec].compactMap { $0 }.joined(separator: " ")) } label: {
                                Label(L.t("addToShopping"), systemImage: "cart.badge.plus").labelStyle(.iconOnly)
                            }
                            .buttonStyle(.borderless)
                            .accessibilityLabel(L.t("addToShopping"))
                        }
                        .swipeActions {
                            if auth.isAdmin {
                                Button(role: .destructive) {
                                    var updated = asset
                                    updated.spareParts?.removeAll { $0.id == part.id }
                                    store.save(updated)
                                } label: { Label(L.t("delete"), systemImage: "trash") }
                            }
                        }
                    }
                    if auth.isAdmin {
                        TextField(L.t("partName"), text: $partName)
                        TextField(L.t("partSpec"), text: $partSpec)
                        Button { addPart(asset) } label: { Label(L.t("addPart"), systemImage: "plus") }
                            .disabled(partName.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                } header: {
                    Text(L.t("spareParts"))
                } footer: {
                    if let addedPart {
                        Text(verbatim: "\(L.t("addedToShopping")): \(addedPart)").foregroundStyle(Palette.success)
                    }
                }
            }

            if auth.isAdmin {
                Section(L.t("money")) {
                    if let price = cost?.purchasePrice { LabeledContent(L.t("purchasePrice"), value: Fmt.money(price)) }
                    if let life = asset.lifeYears { LabeledContent(L.t("lifeYears"), value: Fmt.number(life)) }
                }
            }

            if auth.isAdmin && (!jobs.isEmpty || !linked.isEmpty) {
                if !jobs.isEmpty {
                    Section(L.t("maintenance")) {
                        ForEach(jobs) { job in
                            NavigationLink(value: AppRoute.job(job.id)) { JobRow(job: job) }
                        }
                    }
                }
                if !linked.isEmpty {
                    Section(L.t("linkedExpenses")) {
                        ForEach(Array(linked)) { expense in
                            NavigationLink(value: AppRoute.expense(expense.id)) { ExpenseRow(expense: expense) }
                        }
                    }
                }
            }

            if auth.isAdmin {
                Section(L.t("documents")) {
                    DocumentList(ownerType: .asset, ownerId: asset.id, asListRows: true)
                    Button { showDocument = true } label: { Label(L.t("addDocument"), systemImage: "doc.badge.plus") }
                }
                Section {
                    Button { showSticker = true } label: {
                        Label {
                            Text(L.t("qrSticker"))
                            Text(L.t("qrStickerBody"))
                        } icon: {
                            Image(systemName: "qrcode")
                        }
                    }
                }
            }

            if let notes = asset.notes {
                Section(L.t("notes")) { Text(notes) }
            }
        }
        .navigationTitle(asset.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if auth.isAdmin {
                ToolbarItemGroup(placement: .primaryAction) {
                    Menu {
                        Button { photoAdder.showLibrary = true } label: { Label(L.t("addPhotos"), systemImage: "photo.on.rectangle") }
                        if CameraPicker.isAvailable {
                            Button { photoAdder.showCamera = true } label: { Label(L.t("takePhoto"), systemImage: "camera") }
                        }
                    } label: {
                        Label(L.t("addPhotos"), systemImage: "camera")
                    }
                    Button { showEdit = true } label: { Label(L.t("editAsset"), systemImage: "pencil") }
                }
            }
        }
        .assetPhotoPickers(asset: asset, adder: photoAdder)
        .sheet(isPresented: $showEdit) { AssetFormView(existing: asset) }
        .sheet(isPresented: $showDocument) {
            DocumentSheet(ownerType: .asset, ownerId: asset.id, types: DocumentType.assetTypes)
        }
        .sheet(isPresented: $showMileage) { MileageSheet(asset: asset) }
        .sheet(isPresented: $showReport) { ReportProblemSheet(presetAssetId: asset.id) }
        .sheet(isPresented: $showSticker) { AssetStickerView(asset: asset) }
        .sheet(isPresented: $showEvent) { VehicleEventSheet(asset: asset) }
    }

    private struct DateItem: Identifiable {
        var kind: AssetAlert.Kind
        var date: ISODate
        var days: Int
        var id: String { kind.rawValue }
    }

    @ViewBuilder
    private func optionalRow(_ title: String, _ value: String?) -> some View {
        if let value, !value.isEmpty { LabeledContent(title, value: value) }
    }

    private func addPart(_ asset: Asset) {
        let name = partName.trimmingCharacters(in: .whitespaces)
        guard !name.isEmpty else { return }
        var updated = asset
        updated.spareParts = (asset.spareParts ?? []) + [SparePart(id: IDs.new("sp"), name: name, spec: HouseholdStore.clean(partSpec))]
        store.save(updated)
        partName = ""
        partSpec = ""
    }

    /// "Add to shopping list" for a spare part (once while it's still on the list).
    private func partToShopping(_ asset: Asset, _ name: String) {
        let open = store.data.shopping.contains { !$0.done && $0.name.lowercased() == name.lowercased() }
        if !open {
            store.save(ShoppingItem(id: IDs.new("sh"), propertyId: asset.propertyId, name: name, addedByName: auth.displayName, done: false))
        }
        addedPart = name
    }

    private func oilChangedToday(_ asset: Asset) {
        guard var vehicle = asset.vehicle else { return }
        let km = vehicle.mileage.max(by: { $0.date < $1.date })?.km ?? 0
        vehicle.lastOil = MileageEntry(date: Dates.todayISO(), km: km)
        var updated = asset
        updated.vehicle = vehicle
        store.save(updated)
    }
}

/// Add a fine or an accident to a vehicle (assets/[id]/event.tsx).
struct VehicleEventSheet: View {
    let asset: Asset
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var kind: VehicleEventKind = .fine
    @State private var date = Dates.todayISO()
    @State private var amount = ""
    @State private var note = ""

    var body: some View {
        NavigationStack {
            Form {
                Picker(L.t("assetType"), selection: $kind) {
                    Text(L.t("ve_fine")).tag(VehicleEventKind.fine)
                    Text(L.t("ve_accident")).tag(VehicleEventKind.accident)
                }
                .pickerStyle(.segmented)
                ISODatePicker(title: L.t("date"), value: $date)
                AmountField(title: L.t("amount"), text: $amount)
                TextField(L.t("note"), text: $note, prompt: Text(L.t("optional")), axis: .vertical)
            }
            .navigationTitle(L.t("addFine"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), onCancel: { dismiss() }) {
                    store.save(VehicleEvent(id: IDs.new("ve"), assetId: asset.id, kind: kind, date: date,
                                            amount: Amounts.positive(amount), note: HouseholdStore.clean(note)))
                    dismiss()
                }
            }
        }
        .presentationDetents([.medium])
    }
}

/// Log an odometer reading; optionally mark it as an oil change.
private struct MileageSheet: View {
    let asset: Asset
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var km = ""
    @State private var date = Dates.todayISO()
    @State private var oilChange = false

    var body: some View {
        NavigationStack {
            Form {
                AmountFieldPlain(title: L.t("mileage"), unit: L.t("kmUnit"), text: $km)
                ISODatePicker(title: L.t("date"), value: $date)
                Toggle(L.t("oilDone"), isOn: $oilChange)
            }
            .navigationTitle(L.t("addReading"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: Amounts.positive(km) != nil, onCancel: { dismiss() }) {
                    guard let value = Amounts.positive(km) else { return }
                    var updated = asset
                    var vehicle = updated.vehicle ?? VehicleInfo()
                    vehicle.mileage.append(MileageEntry(date: date, km: value))
                    if oilChange { vehicle.lastOil = MileageEntry(date: date, km: value) }
                    updated.vehicle = vehicle
                    store.save(updated)
                    dismiss()
                }
            }
        }
        .presentationDetents([.medium])
    }
}

/// A number field with a unit (km), parsed like amounts.
struct AmountFieldPlain: View {
    var title: String
    var unit: String
    @Binding var text: String

    var body: some View {
        HStack {
            Text(title)
            Spacer(minLength: 12)
            TextField(title, text: $text, prompt: Text(verbatim: "0"))
                .keyboardType(.decimalPad)
                .multilineTextAlignment(.trailing)
                .font(.body.monospacedDigit())
                .frame(maxWidth: 160)
            Text(unit).foregroundStyle(Palette.muted)
        }
    }
}
