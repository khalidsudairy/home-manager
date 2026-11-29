import SwiftUI

/// An asset: details, warranty, vehicle papers (istimara, insurance, Fahas), oil change,
/// price and value (Admins only), maintenance jobs and documents.
struct AssetDetailView: View {
    let assetID: String

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var showEdit = false
    @State private var showDocument = false
    @State private var showMileage = false
    @State private var showReport = false
    @State private var showSticker = false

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
        return List {
            Section {
                VStack(spacing: 10) {
                    RoundedRectangle(cornerRadius: Radius.photo, style: .continuous)
                        .fill(Palette.photoGradient(asset.hue))
                        .frame(height: 180)
                        .overlay {
                            Image(systemName: Symbols.asset(asset.type))
                                .font(.system(size: 56, weight: .light))
                                .foregroundStyle(.white.opacity(0.92))
                        }
                    Text(asset.name).font(.title2.weight(.heavy))
                    Text([L.t("type_\(asset.type.rawValue)"), asset.location, PropertyName.of(id: asset.propertyId, in: store)]
                        .compactMap { $0 }.joined(separator: " · "))
                        .font(.subheadline)
                        .foregroundStyle(Palette.muted)
                    StatusBadge(text: L.t("astatus_\(asset.status.rawValue)"),
                                tone: asset.status == .working ? .success : asset.status == .needsRepair || asset.status == .broken ? .danger : .neutral)
                }
                .frame(maxWidth: .infinity)
                .listRowBackground(Color.clear)
                .accessibilityElement(children: .combine)
            }

            Section {
                Button { showReport = true } label: { Label(L.t("reportProblem"), systemImage: "exclamationmark.bubble") }
                if auth.isAdmin {
                    Button { showSticker = true } label: {
                        LabeledContent {
                            EmptyView()
                        } label: {
                            Label(L.t("qrSticker"), systemImage: "qrcode")
                            Text(L.t("qrStickerBody"))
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
                if let end = asset.warrantyEnd {
                    datedRow(L.t("warrantyEnd"), end, today: today)
                }
            }

            if let vehicle = asset.vehicle {
                Section(L.t("vehicleSection")) {
                    optionalRow(L.t("plate"), vehicle.plate)
                    optionalRow(L.t("vin"), vehicle.vin)
                    if let date = vehicle.istimaraExpiry { datedRow(L.t("date_istimara"), date, today: today) }
                    optionalRow(L.t("insuranceCompany"), vehicle.insuranceCompany)
                    if let date = vehicle.insuranceExpiry { datedRow(L.t("date_insurance"), date, today: today) }
                    if let date = vehicle.fahasExpiry { datedRow(L.t("date_fahas"), date, today: today) }
                    if let latest = vehicle.mileage.max(by: { $0.date < $1.date }) {
                        LabeledContent(L.t("mileage"), value: "\(L.t("kmValue", "n", Fmt.number(latest.km))) · \(Fmt.date(latest.date))")
                    }
                    if let due = Reminders.oilChangeDue(vehicle) { datedRow(L.t("date_oil"), due, today: today) }
                    if let km = Reminders.oilChangeKm(vehicle) {
                        LabeledContent(L.t("oilDueAtKm"), value: L.t("kmValue", "n", Fmt.number(km.dueAt)))
                    }
                    if let driver = store.staff(vehicle.driverStaffId) {
                        LabeledContent(L.t("driver"), value: driver.name)
                    }
                    if auth.isAdmin {
                        Button { showMileage = true } label: { Label(L.t("addReading"), systemImage: "gauge.with.dots.needle.33percent") }
                    }
                }
            }

            if let parts = asset.spareParts, !parts.isEmpty {
                Section(L.t("spareParts")) {
                    ForEach(parts) { part in
                        LabeledContent(part.name, value: part.spec ?? "")
                    }
                }
            }

            if auth.isAdmin {
                Section(L.t("money")) {
                    if let price = cost?.purchasePrice { LabeledContent(L.t("purchasePrice"), value: Fmt.money(price)) }
                    if let value = AssetMath.estimatedValue(asset, cost: cost, today: today) {
                        LabeledContent(L.t("valueNow"), value: Fmt.money(value))
                    }
                    if let expected = asset.wishlist?.expectedPrice {
                        LabeledContent(L.t("expectedPrice"), value: Fmt.money(expected))
                    }
                    LabeledContent(L.t("costOfOwnership"),
                                   value: Fmt.money(AssetMath.totalCost(asset, cost: cost, expenses: store.data.expenses, jobs: store.data.jobs, logs: store.data.jobLogs)))
                }
                let events = store.data.vehicleEvents.filter { $0.assetId == asset.id }.sorted { $0.date > $1.date }
                if !events.isEmpty {
                    Section(L.t("finesAccidents")) {
                        ForEach(events) { event in
                            LabeledContent {
                                Text(event.amount.map(Fmt.money) ?? "")
                            } label: {
                                Text(L.t("ve_\(event.kind.rawValue)"))
                                Text([Fmt.date(event.date), event.note].compactMap { $0 }.joined(separator: " · "))
                            }
                        }
                    }
                }
            }

            if !jobs.isEmpty {
                Section(L.t("maintenance")) {
                    ForEach(jobs) { job in
                        NavigationLink(value: AppRoute.job(job.id)) {
                            JobRow(job: job)
                        }
                    }
                }
            }

            if auth.isAdmin {
                Section(L.t("documents")) {
                    DocumentList(ownerType: .asset, ownerId: asset.id)
                    Button { showDocument = true } label: { Label(L.t("addDocument"), systemImage: "doc.badge.plus") }
                }
            }

            if let notes = asset.notes {
                Section(L.t("note")) { Text(notes) }
            }
        }
        .navigationTitle(asset.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if auth.isAdmin {
                ToolbarItem(placement: .primaryAction) {
                    Button { showEdit = true } label: { Label(L.t("edit"), systemImage: "pencil") }
                }
            }
        }
        .sheet(isPresented: $showEdit) { AssetFormView(existing: asset) }
        .sheet(isPresented: $showDocument) {
            DocumentSheet(ownerType: .asset, ownerId: asset.id, types: DocumentType.assetTypes)
        }
        .sheet(isPresented: $showMileage) { MileageSheet(asset: asset) }
        .sheet(isPresented: $showReport) { ReportProblemSheet(presetAssetId: asset.id) }
        .sheet(isPresented: $showSticker) { AssetStickerView(asset: asset) }
    }

    @ViewBuilder
    private func optionalRow(_ title: String, _ value: String?) -> some View {
        if let value, !value.isEmpty { LabeledContent(title, value: value) }
    }

    private func datedRow(_ title: String, _ date: ISODate, today: ISODate) -> some View {
        let days = Dates.daysBetween(today, date)
        return LabeledContent {
            VStack(alignment: .trailing, spacing: 4) {
                Text(Fmt.date(date))
                StatusBadge(text: ExpiryText.text(days: days, date: date), tone: Tone(days: days))
            }
        } label: {
            Text(title)
        }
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
