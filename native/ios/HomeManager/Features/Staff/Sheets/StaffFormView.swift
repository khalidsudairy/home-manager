import PhotosUI
import SwiftUI

/// Add or edit a staff member: basics, work (start date, salary, properties, main property,
/// status) and papers (iqama, passport, contract).
struct StaffFormView: View {
    let existing: Staff?
    var onCreated: ((String) -> Void)?

    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services
    @Environment(\.dismiss) private var dismiss

    @State private var photoPick: PickedFile?
    @State private var pickPreview: StoredFile?
    @State private var photoRemoved = false
    @State private var photoItem: PhotosPickerItem?
    @State private var showCamera = false
    @State private var photoError: String?
    @State private var saving = false
    @State private var name = ""
    @State private var role: StaffRole = .driver
    @State private var nationality = ""
    @State private var phone = ""
    @State private var startDate = Dates.todayISO()
    @State private var salary = ""
    @State private var propertyIds: [String] = []
    @State private var mainPropertyId = ""
    @State private var status: StaffStatus = .active
    @State private var endDate = Dates.todayISO()
    @State private var iqamaNumber = ""
    @State private var iqamaExpiry: ISODate?
    @State private var passportNumber = ""
    @State private var passportExpiry: ISODate?
    @State private var contractStart: ISODate?
    @State private var contractEnd: ISODate?
    @State private var allowance = "30"
    /// "Salary paid up to" once the person picks it (nil inside means "Nothing paid yet"); until
    /// then it follows the start date (StaffForm.tsx `paidPicked`).
    @State private var paidPicked: PaidPick?
    @State private var errors: [String: String] = [:]
    @State private var loaded = false

    init(existing: Staff?, onCreated: ((String) -> Void)? = nil) {
        self.existing = existing
        self.onCreated = onCreated
    }

    var body: some View {
        let levels = existing.map(Payroll.sortedLevels) ?? []
        let hasRaises = levels.count > 1
        NavigationStack {
            Form {
                Section {
                    HStack(spacing: 16) {
                        StaffAvatar(name: name.isEmpty ? "?" : name, hue: existing?.hue ?? 0, photo: previewPhoto, size: 72)
                        VStack(alignment: .leading, spacing: 8) {
                            PhotosPicker(selection: $photoItem, matching: .images) {
                                Label(previewPhoto == nil ? L.t("addPhotos") : L.t("changePhoto"), systemImage: "photo")
                            }
                            if CameraPicker.isAvailable {
                                Button { showCamera = true } label: { Label(L.t("takePhoto"), systemImage: "camera") }
                            }
                            if previewPhoto != nil {
                                Button(L.t("removePhoto"), role: .destructive) {
                                    setPick(nil)
                                    photoRemoved = true
                                }
                            }
                        }
                        .buttonStyle(.borderless)
                    }
                } header: {
                    Text(L.t("profilePhoto"))
                } footer: {
                    if let photoError { Text(photoError).foregroundStyle(Palette.danger) }
                }

                Section(L.t("sectionBasics")) {
                    LabeledTextField(title: L.t("fullName"), text: $name, error: errors["name"], capitalization: .words)
                    Picker(L.t("role"), selection: $role) {
                        ForEach(StaffRole.allCases, id: \.self) { Text(L.t("role_\($0.rawValue)")).tag($0) }
                    }
                    LabeledTextField(title: L.t("nationality"), text: $nationality, error: errors["nationality"], capitalization: .words)
                    TextField(L.t("phone"), text: $phone, prompt: Text(L.t("phone")))
                        .keyboardType(.phonePad)
                        .textContentType(.telephoneNumber)
                }

                Section(L.t("sectionWork")) {
                    ISODatePicker(title: L.t("startDate"), value: $startDate)
                    if hasRaises, let first = levels.first {
                        LabeledContent(L.t("startingSalary"), value: Fmt.money(first.amount))
                        Text(verbatim: "\(L.t("segRaises")): \(levels.count - 1)").font(.footnote).foregroundStyle(Palette.muted)
                    } else {
                        AmountField(title: L.t("startingMonthlySalary"), text: $salary, error: errors["salary"])
                    }
                }

                Section {
                    ForEach(store.data.properties) { property in
                        Toggle(isOn: Binding(
                            get: { propertyIds.contains(property.id) },
                            set: { on in toggle(property.id, on: on) }
                        )) {
                            Label(PropertyName.of(property), systemImage: Symbols.property(property.kind))
                        }
                    }
                    if chosenProperties.count > 1 {
                        Picker(L.t("mainProperty"), selection: $mainPropertyId) {
                            ForEach(chosenProperties) { Text(PropertyName.of($0)).tag($0.id) }
                        }
                    }
                } header: {
                    Text(L.t("worksAtLabel"))
                } footer: {
                    if let error = errors["properties"] {
                        Text(error).foregroundStyle(Palette.danger)
                    } else if chosenProperties.count > 1 {
                        Text(L.t("mainPropertyHint"))
                    }
                }

                if existing != nil {
                    Section(L.t("status")) {
                        Picker(L.t("status"), selection: $status) {
                            Text(L.t("status_active")).tag(StaffStatus.active)
                            Text(L.t("status_left")).tag(StaffStatus.left)
                        }
                        .pickerStyle(.segmented)
                        if status == .left {
                            ISODatePicker(title: L.t("lastDay"), value: $endDate)
                        }
                    }
                }

                Section(L.t("iqama")) {
                    TextField(L.t("iqamaNumber"), text: $iqamaNumber).keyboardType(.numbersAndPunctuation)
                    OptionalDatePicker(title: L.t("iqamaExpiry"), value: $iqamaExpiry, showsHijri: true)
                }
                Section(L.t("passport")) {
                    TextField(L.t("passportNumber"), text: $passportNumber).textInputAutocapitalization(.characters)
                    OptionalDatePicker(title: L.t("passportExpiry"), value: $passportExpiry)
                }
                Section(L.t("contract")) {
                    OptionalDatePicker(title: L.t("contractStart"), value: $contractStart)
                    OptionalDatePicker(title: L.t("contractEnd"), value: $contractEnd)
                }
                Section {
                    AmountFieldPlain(title: L.t("leaveAllowance"), unit: L.t("daysUnit"), text: $allowance)
                } footer: {
                    Text(L.t("leaveAllowanceHint"))
                }
                Section {
                    paidUpToStepper
                } header: {
                    Text(L.t("paidUpTo"))
                } footer: {
                    Text(L.t("paidUpToHint"))
                }
            }
            .navigationTitle(existing == nil ? L.t("newStaffTitle") : L.t("editStaffTitle"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: !saving, onCancel: { dismiss() }) { save(levels: levels) }
            }
            .onAppear(perform: load)
            .onChange(of: photoItem) { _, item in
                guard let item else { return }
                Task {
                    if let picked = await PhotoLoading.load([item]).first {
                        setPick(picked)
                    }
                }
            }
            .cameraSheet(isPresented: $showCamera) { image in
                if let picked = FileService.photo(image, name: "photo") {
                    setPick(picked)
                }
            }
        }
    }

    // MARK: Salary paid up to

    /// The start month, or this month while the start date isn't valid.
    private var startMonth: MonthKey {
        Dates.isValidISODate(startDate) ? Dates.monthKey(of: startDate) : Dates.currentMonthKey()
    }

    /// The picked month, else last month for someone who started before this month.
    private var paidThrough: MonthKey? {
        if let paidPicked { return paidPicked.value }
        let lastMonth = Dates.addMonths(Dates.currentMonthKey(), -1)
        return startMonth <= lastMonth ? lastMonth : nil
    }

    /// Saved only when it's at or after the start month.
    private var paidThroughToSave: MonthKey? {
        guard let paidThrough, paidThrough >= startMonth else { return nil }
        return paidThrough
    }

    private func paidEarlier() {
        guard let paidThrough else { return }
        let previous = Dates.addMonths(paidThrough, -1)
        paidPicked = PaidPick(value: previous < startMonth ? nil : previous)
    }

    private func paidLater() {
        let next = paidThrough.map { Dates.addMonths($0, 1) } ?? startMonth
        if next <= Dates.currentMonthKey() { paidPicked = PaidPick(value: next) }
    }

    /// Earlier month · the month (or "Nothing paid yet") · Later month. The chevrons point backward
    /// and forward, so they swap sides in Arabic like the web's.
    private var paidUpToStepper: some View {
        let shown = paidThroughToSave.map { Fmt.month($0, .long, withYear: true) } ?? L.t("paidUpToNone")
        let canGoLater = (paidThrough.map { Dates.addMonths($0, 1) } ?? startMonth) <= Dates.currentMonthKey()
        return HStack(spacing: 12) {
            Button(action: paidEarlier) {
                Image(systemName: "chevron.backward")
                    .font(.body.weight(.semibold))
                    .frame(width: 36, height: 36)
                    .background(Palette.soft, in: Circle())
            }
            .disabled(paidThrough == nil)
            .accessibilityLabel(L.t("earlierMonth"))
            Text(shown)
                .font(.body.weight(.semibold))
                .frame(maxWidth: .infinity)
                .multilineTextAlignment(.center)
            Button(action: paidLater) {
                Image(systemName: "chevron.forward")
                    .font(.body.weight(.semibold))
                    .frame(width: 36, height: 36)
                    .background(Palette.soft, in: Circle())
            }
            .disabled(!canGoLater)
            .accessibilityLabel(L.t("laterMonth"))
        }
        // Separate taps inside one Form row.
        .buttonStyle(.borderless)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(L.t("paidUpTo"))
        .accessibilityValue(shown)
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment: paidLater()
            case .decrement: paidEarlier()
            @unknown default: break
            }
        }
    }

    private func setPick(_ picked: PickedFile?) {
        photoPick = picked
        pickPreview = picked.map { StoredFile(dataUrl: FileService.dataURL($0.data, mime: $0.mime), mime: $0.mime) }
        if picked != nil {
            photoRemoved = false
            photoError = nil
        }
    }

    /// The photo shown in the form: the new pick, nothing after "Remove photo", or the saved one.
    private var previewPhoto: StoredFile? {
        if photoPick != nil, let pickPreview { return pickPreview }
        return photoRemoved ? nil : existing?.photo
    }

    private var chosenProperties: [Property] {
        store.data.properties.filter { propertyIds.contains($0.id) }
    }

    private func toggle(_ id: String, on: Bool) {
        if on {
            if !propertyIds.contains(id) { propertyIds.append(id) }
        } else {
            propertyIds.removeAll { $0 == id }
        }
        if !propertyIds.contains(mainPropertyId) { mainPropertyId = propertyIds.first ?? "" }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        guard let existing else {
            let active = store.effectivePropertyFilter
            let defaultProperty = active != Preferences.allProperties ? active : store.data.properties.first?.id
            if let defaultProperty {
                propertyIds = [defaultProperty]
                mainPropertyId = defaultProperty
            }
            return
        }
        name = existing.name
        role = existing.role
        nationality = existing.nationality
        phone = existing.phone ?? ""
        startDate = existing.startDate
        salary = Payroll.sortedLevels(existing).first.map { Amounts.editable($0.amount) } ?? ""
        propertyIds = existing.propertyIds
        mainPropertyId = existing.mainPropertyId
        status = existing.status
        endDate = existing.endDate ?? Dates.todayISO()
        iqamaNumber = existing.iqama?.number ?? ""
        iqamaExpiry = existing.iqama?.expiry
        passportNumber = existing.passport?.number ?? ""
        passportExpiry = existing.passport?.expiry
        contractStart = existing.contract?.start
        contractEnd = existing.contract?.end
        allowance = existing.leaveAllowanceDays.map(Amounts.editable) ?? ""
        paidPicked = PaidPick(value: existing.paidThrough)
    }

    private func save(levels: [SalaryLevel]) {
        var e: [String: String] = [:]
        if name.trimmingCharacters(in: .whitespaces).isEmpty { e["name"] = L.t("required") }
        if nationality.trimmingCharacters(in: .whitespaces).isEmpty { e["nationality"] = L.t("required") }
        let hasRaises = levels.count > 1
        let amount = Amounts.positive(salary)
        if !hasRaises && amount == nil { e["salary"] = L.t("invalidAmount") }
        if propertyIds.isEmpty { e["properties"] = L.t("pickAtLeastOne") }
        errors = e
        guard e.isEmpty else { return }

        let iqama = iqamaNumber.trimmingCharacters(in: .whitespaces)
        let passport = passportNumber.trimmingCharacters(in: .whitespaces)
        var contract: (start: ISODate, end: ISODate)?
        if let contractStart, let contractEnd { contract = (contractStart, contractEnd) }
        let input = StaffInput(
            name: name,
            role: role,
            nationality: nationality,
            phone: phone,
            startDate: startDate,
            salary: hasRaises ? (levels.first?.amount ?? 0) : (amount ?? 0),
            propertyIds: propertyIds,
            mainPropertyId: propertyIds.contains(mainPropertyId) ? mainPropertyId : (propertyIds.first ?? ""),
            status: status,
            endDate: status == .left ? endDate : nil,
            iqama: !iqama.isEmpty ? iqamaExpiry.map { NumberedPaper(number: iqama, expiry: $0) } : nil,
            passport: !passport.isEmpty ? passportExpiry.map { NumberedPaper(number: passport, expiry: $0) } : nil,
            contract: contract,
            leaveAllowanceDays: Amounts.positive(allowance),
            paidThrough: paidThroughToSave
        )
        let id: String
        if let existing {
            store.updateStaff(existing.id, input)
            id = existing.id
        } else {
            id = store.addStaff(input)
            onCreated?(id)
        }
        guard photoPick != nil || photoRemoved else {
            dismiss()
            return
        }
        // Profile photo: upload (or keep on the device in sample-data mode), then attach it.
        saving = true
        Task {
            defer { saving = false }
            guard var latest = store.staff(id) else { return }
            if let old = latest.photo { await services.files.delete(old) }
            var photo: StoredFile?
            if let photoPick {
                switch await services.files.save(photoPick, folder: "staff/\(id)", name: "photo-\(Int64(Date.now.timeIntervalSince1970 * 1000)).jpg") {
                case .success(let file): photo = file
                case .failure(let error):
                    photoError = error.localizedDescription
                    return
                }
            }
            latest.photo = photo
            store.save(latest)
            dismiss()
        }
    }
}

/// Admin creates, resets or removes a staff login (username + 6-digit PIN) with the
/// `staff-login` edge function. Only shown when Supabase is configured.
struct StaffLoginSheet: View {
    let person: Staff
    @Environment(AuthService.self) private var auth
    @Environment(\.dismiss) private var dismiss
    @State private var username = ""
    @State private var pin = ""
    @State private var error: String?
    @State private var busy = false
    @State private var done = false

    var body: some View {
        NavigationStack {
            Form {
                if let existingName = person.username {
                    Section {
                        LabeledContent(L.t("username"), value: existingName)
                        SecureField(L.t("newPIN"), text: $pin).keyboardType(.numberPad)
                        Button(L.t("resetPin")) { run { try await auth.resetStaffPIN(for: person, pin: pin) } }
                            .disabled(busy || !AuthService.isValidPIN(pin))
                    }
                    Section {
                        Button(L.t("removeLogin"), role: .destructive) { run { try await auth.removeStaffLogin(for: person) } }
                            .disabled(busy)
                    }
                } else {
                    Section {
                        TextField(L.t("username"), text: $username)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                        SecureField(L.t("pinLabel"), text: $pin).keyboardType(.numberPad)
                    } footer: {
                        Text(L.t("staffLoginNote"))
                    }
                    Section {
                        Button(L.t("createLogin")) {
                            run { try await auth.createStaffLogin(for: person, username: username, pin: pin) }
                        }
                        .disabled(busy || !AuthService.isValidUsername(username) || !AuthService.isValidPIN(pin))
                    }
                }
                if let error {
                    Section { Text(error).foregroundStyle(Palette.danger) }
                }
                if done {
                    Section { Label(L.t("saved"), systemImage: "checkmark.circle").foregroundStyle(Palette.success) }
                }
            }
            .navigationTitle(L.t("staffLogin"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button { dismiss() } label: { Label(L.t("close"), systemImage: "xmark") }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func run(_ action: @escaping @MainActor () async throws -> Void) {
        busy = true
        error = nil
        Task {
            defer { busy = false }
            do {
                try await action()
                done = true
                pin = ""
            } catch {
                self.error = error.localizedDescription
            }
        }
    }
}

/// A "Salary paid up to" choice; `value` nil is "Nothing paid yet".
private struct PaidPick: Equatable {
    var value: MonthKey?
}
