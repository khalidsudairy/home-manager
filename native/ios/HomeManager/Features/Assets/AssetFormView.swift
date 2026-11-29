import SwiftUI

/// Add or edit an asset. Vehicles also get plate, istimara, insurance, Fahas, oil change and driver.
/// The price is saved in `asset_costs`, apart from the asset, so staff never see it.
struct AssetFormView: View {
    let existing: Asset?

    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    @State private var name = ""
    @State private var type: AssetType = .appliance
    @State private var status: AssetStatus = .working
    @State private var propertyId = ""
    @State private var location = ""
    @State private var brand = ""
    @State private var model = ""
    @State private var serial = ""
    @State private var specs = ""
    @State private var notes = ""
    @State private var purchaseDate: ISODate?
    @State private var warrantyEnd: ISODate?
    @State private var price = ""
    @State private var lifeYears = ""
    @State private var storeId = ""
    // Vehicle
    @State private var plate = ""
    @State private var vin = ""
    @State private var istimara: ISODate?
    @State private var insuranceCompany = ""
    @State private var insuranceExpiry: ISODate?
    @State private var fahas: ISODate?
    @State private var oilEveryKm = ""
    @State private var oilEveryMonths = 6
    @State private var driverId = ""
    @State private var expectedPrice = ""
    @State private var loaded = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L.t("assetName"), text: $name).textInputAutocapitalization(.words)
                    Picker(L.t("assetTypeLabel"), selection: $type) {
                        ForEach(AssetType.allCases, id: \.self) { type in
                            Label(L.t("assetType_\(type.rawValue)"), systemImage: Symbols.asset(type)).tag(type)
                        }
                    }
                    Picker(L.t("status"), selection: $status) {
                        ForEach(AssetStatus.allCases, id: \.self) { Text(L.t("assetStatus_\($0.rawValue)")).tag($0) }
                    }
                    Picker(L.t("propertyKind"), selection: $propertyId) {
                        ForEach(store.data.properties) { Text(PropertyName.of($0)).tag($0.id) }
                    }
                    TextField(L.t("location"), text: $location, prompt: Text(L.t("locationHint")))
                }

                Section(L.t("details")) {
                    TextField(L.t("brand"), text: $brand)
                    TextField(L.t("model"), text: $model)
                    TextField(L.t("serial"), text: $serial).textInputAutocapitalization(.characters)
                    TextField(L.t("specs"), text: $specs, prompt: Text(L.t("specsHint")))
                    Picker(L.t("store"), selection: $storeId) {
                        Text(L.t("noStore")).tag("")
                        ForEach(store.data.stores) { Text($0.name).tag($0.id) }
                    }
                    OptionalDatePicker(title: L.t("purchaseDate"), value: $purchaseDate)
                    OptionalDatePicker(title: L.t("warrantyEnd"), value: $warrantyEnd)
                }

                if type == .vehicle {
                    Section(L.t("vehicle")) {
                        TextField(L.t("plate"), text: $plate).textInputAutocapitalization(.characters)
                        TextField(L.t("vin"), text: $vin).textInputAutocapitalization(.characters)
                        OptionalDatePicker(title: L.t("alert_istimara"), value: $istimara)
                        TextField(L.t("insuranceCompany"), text: $insuranceCompany)
                        OptionalDatePicker(title: L.t("alert_insurance"), value: $insuranceExpiry)
                        OptionalDatePicker(title: L.t("alert_fahas"), value: $fahas)
                        AmountFieldPlain(title: L.t("oilEveryKm"), unit: L.t("km"), text: $oilEveryKm)
                        Stepper(value: $oilEveryMonths, in: 1...24) {
                            LabeledContent(L.t("oilEveryMonths"), value: L.plural("months", oilEveryMonths))
                        }
                        Picker(L.t("driver"), selection: $driverId) {
                            Text(L.t("notSet")).tag("")
                            ForEach(store.data.staff.filter { $0.status == .active }) { Text($0.name).tag($0.id) }
                        }
                    }
                }

                Section(L.t("money")) {
                    if status == .wishlist {
                        AmountField(title: L.t("expectedPrice"), text: $expectedPrice)
                    } else {
                        AmountField(title: L.t("purchasePrice"), text: $price)
                        AmountFieldPlain(title: L.t("lifeYears"), unit: L.t("yearsUnit"), text: $lifeYears)
                    }
                }

                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $notes, axis: .vertical)
                }

                if let existing {
                    Section {
                        Button(L.t("deleteAsset"), role: .destructive) {
                            store.batch {
                                if let cost = store.cost(forAsset: existing.id) { store.delete(cost) }
                                store.delete(existing)
                            }
                            dismiss()
                        }
                    }
                }
            }
            .navigationTitle(existing == nil ? L.t("addAsset") : L.t("editAsset"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: !name.trimmingCharacters(in: .whitespaces).isEmpty && !propertyId.isEmpty,
                             onCancel: { dismiss() }, onConfirm: save)
            }
            .onAppear(perform: load)
        }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        guard let a = existing else {
            let active = store.effectivePropertyFilter
            propertyId = active != Preferences.allProperties ? active : (store.data.properties.first?.id ?? "")
            return
        }
        name = a.name
        type = a.type
        status = a.status
        propertyId = a.propertyId
        location = a.location ?? ""
        brand = a.brand ?? ""
        model = a.model ?? ""
        serial = a.serial ?? ""
        specs = a.specs ?? ""
        notes = a.notes ?? ""
        purchaseDate = a.purchaseDate
        warrantyEnd = a.warrantyEnd
        storeId = a.storeId ?? ""
        lifeYears = a.lifeYears.map(Amounts.editable) ?? ""
        expectedPrice = a.wishlist?.expectedPrice.map(Amounts.editable) ?? ""
        if let cost = store.cost(forAsset: a.id), let p = cost.purchasePrice { price = Amounts.editable(p) }
        if let v = a.vehicle {
            plate = v.plate ?? ""
            vin = v.vin ?? ""
            istimara = v.istimaraExpiry
            insuranceCompany = v.insuranceCompany ?? ""
            insuranceExpiry = v.insuranceExpiry
            fahas = v.fahasExpiry
            oilEveryKm = v.oilEveryKm.map(Amounts.editable) ?? ""
            oilEveryMonths = v.oilEveryMonths ?? 6
            driverId = v.driverStaffId ?? ""
        }
    }

    private func save() {
        let clean = HouseholdStore.clean
        var asset = existing ?? Asset(id: IDs.new("asset"), propertyId: propertyId, type: type, name: name, status: status,
                                      hue: store.data.assets.count % HouseholdStore.hueCount)
        asset.name = name.trimmingCharacters(in: .whitespaces)
        asset.type = type
        asset.status = status
        asset.propertyId = propertyId
        asset.location = clean(location)
        asset.brand = clean(brand)
        asset.model = clean(model)
        asset.serial = clean(serial)
        asset.specs = clean(specs)
        asset.notes = clean(notes)
        asset.purchaseDate = purchaseDate
        asset.warrantyEnd = warrantyEnd
        asset.storeId = storeId.isEmpty ? nil : storeId
        asset.lifeYears = Amounts.positive(lifeYears)
        if status == .wishlist {
            var wish = asset.wishlist ?? WishlistInfo()
            wish.expectedPrice = Amounts.positive(expectedPrice)
            asset.wishlist = wish
        }
        if type == .vehicle {
            var v = asset.vehicle ?? VehicleInfo()
            v.plate = clean(plate)
            v.vin = clean(vin)
            v.istimaraExpiry = istimara
            v.insuranceCompany = clean(insuranceCompany)
            v.insuranceExpiry = insuranceExpiry
            v.fahasExpiry = fahas
            v.oilEveryKm = Amounts.positive(oilEveryKm)
            v.oilEveryMonths = oilEveryMonths
            v.driverStaffId = driverId.isEmpty ? nil : driverId
            asset.vehicle = v
        }
        let priceValue = Amounts.positive(price)
        store.batch {
            store.save(asset)
            if var cost = store.cost(forAsset: asset.id) {
                if cost.purchasePrice != priceValue {
                    cost.purchasePrice = priceValue
                    store.save(cost)
                }
            } else if let priceValue {
                store.save(AssetCost(id: IDs.new("cost"), assetId: asset.id, purchasePrice: priceValue))
            }
        }
        dismiss()
    }
}
