import PhotosUI
import SwiftUI

enum MaintenanceSegment: String, CaseIterable, Identifiable {
    case due, repairs, reports, history
    var id: String { rawValue }

    var title: String {
        switch self {
        case .due: L.t("segDue")
        case .repairs: L.t("segRepairs")
        case .reports: L.t("segReports")
        case .history: L.t("segHistory")
        }
    }
}

/// Maintenance (maintenance/index.tsx): recurring jobs due, open repairs, problem reports (turn
/// them into repair jobs or dismiss them), and history.
struct MaintenanceListView: View {
    var initialSegment: MaintenanceSegment = .due

    @Environment(HouseholdStore.self) private var store
    @State private var segment: MaintenanceSegment = .due
    @State private var showAdd = false
    @State private var showReport = false
    @State private var openedJob: String?
    @State private var started = false

    var body: some View {
        let jobs = store.data.jobs.filter { store.isVisible(propertyId: $0.propertyId) }
        let due = jobs.filter { $0.kind == .recurring && $0.status != .done }.sorted { ($0.nextDue ?? "9999") < ($1.nextDue ?? "9999") }
        let repairs = jobs.filter { $0.kind == .repair && $0.status != .done }
        let reports = store.data.reports.filter { store.isVisible(propertyId: $0.propertyId) }.sorted { $0.date > $1.date }
        let jobIds = Set(jobs.map(\.id))
        let history = store.data.jobLogs.filter { jobIds.contains($0.jobId) }.sorted { $0.date > $1.date }
        List {
            Picker(L.t("maintenance"), selection: $segment) {
                ForEach(MaintenanceSegment.allCases) { Text($0.title).tag($0) }
            }
            .pickerStyle(.segmented)
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)

            switch segment {
            case .due:
                jobRows(due)
            case .repairs:
                jobRows(repairs)
            case .reports:
                if reports.isEmpty {
                    Text(L.t("noReports")).foregroundStyle(Palette.muted)
                }
                ForEach(reports) { report in
                    ReportRow(report: report) { job in openedJob = job.id }
                }
            case .history:
                if history.isEmpty {
                    Text(L.t("noHistory")).foregroundStyle(Palette.muted)
                }
                ForEach(history) { log in
                    LabeledContent {
                        Text(log.cost.map(Fmt.money) ?? "").monospacedDigit()
                    } label: {
                        Text(store.job(log.jobId)?.title ?? "")
                        Text([Fmt.date(log.date), store.provider(log.providerId)?.name, log.note].compactMap { $0 }.joined(separator: " · "))
                    }
                }
            }
        }
        .navigationTitle(L.t("maintenance"))
        .toolbar {
            ToolbarItemGroup(placement: .primaryAction) {
                Button { showReport = true } label: { Label(L.t("reportProblem"), systemImage: "exclamationmark.bubble") }
                Button { showAdd = true } label: { Label(L.t("addJob"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) { JobFormView(existing: nil) }
        .sheet(isPresented: $showReport) { ReportProblemSheet(presetAssetId: nil) }
        .navigationDestination(item: $openedJob) { JobDetailView(jobID: $0) }
        .onAppear {
            if !started {
                started = true
                segment = initialSegment
            }
        }
    }

    @ViewBuilder
    private func jobRows(_ jobs: [MaintenanceJob]) -> some View {
        if jobs.isEmpty {
            Text(L.t("noJobs")).foregroundStyle(Palette.muted)
        }
        ForEach(jobs) { job in
            NavigationLink(value: AppRoute.job(job.id)) { JobRow(job: job) }
                .swipeActions(edge: .leading) {
                    Button { store.completeJob(job, cost: nil, providerId: nil, note: nil) } label: {
                        Label(L.t("markJobDone"), systemImage: "checkmark")
                    }
                    .tint(Palette.success)
                }
        }
    }
}

/// A problem report with "Create repair job" and "Dismiss" while it's new.
private struct ReportRow: View {
    var report: ProblemReport
    var onConverted: (MaintenanceJob) -> Void
    @Environment(HouseholdStore.self) private var store
    @State private var showPhoto = false

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .top, spacing: 14) {
                if let photo = report.photo, photo.hasContent {
                    Button { showPhoto = true } label: {
                        StoredImageView(file: photo)
                            .frame(width: 46, height: 46)
                            .clipShape(RoundedRectangle(cornerRadius: Radius.tile, style: .continuous))
                    }
                    .buttonStyle(.borderless)
                    .accessibilityLabel(L.t("photos"))
                } else {
                    IconTile(systemImage: "exclamationmark.bubble", tone: report.status == .new ? .warning : .neutral)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(report.description).font(.body.weight(.semibold))
                    Text([store.asset(report.assetId)?.name, L.t("reportedBy", "name", report.reportedByName), Fmt.date(report.date)]
                        .compactMap { $0 }.joined(separator: " · "))
                        .font(.subheadline).foregroundStyle(Palette.muted)
                    if let original = report.descriptionOriginal, original != report.description {
                        Text(L.t("corrected", "text", original)).font(.footnote).foregroundStyle(Palette.muted)
                    }
                }
            }
            if report.status == .new {
                HStack(spacing: 8) {
                    Button {
                        onConverted(store.convertToJob(report))
                    } label: {
                        Label(L.t("convertToJob"), systemImage: "wrench.and.screwdriver")
                    }
                    .buttonStyle(.glass)
                    Button(L.t("dismiss")) { store.dismiss(report) }
                        .buttonStyle(.glass)
                }
                .controlSize(.small)
            } else {
                StatusBadge(text: L.t("report_\(report.status.rawValue)"), tone: report.status == .converted ? .success : .neutral)
            }
        }
        .padding(.vertical, 4)
        .sheet(isPresented: $showPhoto) {
            StoredPhotoSheet(file: report.photo, title: report.description)
        }
    }
}

/// Report a problem (reports/new.tsx), optionally for one asset, with an optional photo
/// (FEATURES.md › staff problem reports). Staff and Admins can report; Admins turn reports into
/// repair jobs in Maintenance. The description goes through auto-correct.
struct ReportProblemSheet: View {
    let presetAssetId: String?
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(AppServices.self) private var services
    @Environment(\.dismiss) private var dismiss
    @State private var propertyId = ""
    @State private var assetId = ""
    @State private var text = ""
    @State private var error: String?
    @State private var photo: PickedFile?
    @State private var photoItem: PhotosPickerItem?
    @State private var showCamera = false
    @State private var saving = false

    var body: some View {
        let choices = store.data.assets.filter { $0.propertyId == propertyId && ![.wishlist, .sold, .disposed].contains($0.status) }
        NavigationStack {
            Form {
                if properties.count > 1 {
                    Picker(L.t("property"), selection: $propertyId) {
                        ForEach(properties) { Text(PropertyName.of($0)).tag($0.id) }
                    }
                    .onChange(of: propertyId) { _, _ in
                        if presetAssetId == nil { assetId = "" }
                    }
                }
                if !choices.isEmpty {
                    Picker(L.t("whichItem"), selection: $assetId) {
                        Text(L.t("none")).tag("")
                        ForEach(choices) { asset in
                            Label(asset.name, systemImage: Symbols.asset(asset.type)).tag(asset.id)
                        }
                    }
                }
                Section {
                    TextField(L.t("problemDescription"), text: $text, axis: .vertical)
                        .lineLimit(3...8)
                } footer: {
                    Text(L.t("autocorrectNote"))
                }
                Section {
                    if let photo, let image = UIImage(data: photo.data) {
                        HStack(spacing: 12) {
                            Image(uiImage: image)
                                .resizable()
                                .scaledToFill()
                                .frame(width: 72, height: 72)
                                .clipShape(RoundedRectangle(cornerRadius: Radius.tile, style: .continuous))
                                .accessibilityHidden(true)
                            Spacer()
                            Button(L.t("removePhoto"), role: .destructive) { self.photo = nil }
                                .buttonStyle(.borderless)
                        }
                    } else {
                        PhotosPicker(selection: $photoItem, matching: .images) {
                            Label(L.t("choosePhoto"), systemImage: "photo.on.rectangle")
                        }
                        if CameraPicker.isAvailable {
                            Button { showCamera = true } label: { Label(L.t("takePhoto"), systemImage: "camera") }
                        }
                    }
                } header: {
                    Text(L.t("photos"))
                } footer: {
                    Text(L.t("optional"))
                }
                if let error {
                    Section { Text(error).foregroundStyle(Palette.danger) }
                }
            }
            .navigationTitle(L.t("reportProblem"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("sendReport"), canConfirm: !saving, onCancel: { dismiss() }, onConfirm: send)
            }
            .onChange(of: photoItem) { _, item in
                guard let item else { return }
                Task {
                    photo = await PhotoLoading.load([item]).first
                    photoItem = nil
                }
            }
            .cameraSheet(isPresented: $showCamera) { image in
                photo = FileService.photo(image, name: "photo")
            }
            .onAppear {
                if let preset = store.asset(presetAssetId) {
                    propertyId = preset.propertyId
                    assetId = preset.id
                } else if propertyId.isEmpty {
                    let active = store.effectivePropertyFilter
                    propertyId = properties.contains { $0.id == active } ? active : (properties.first?.id ?? "")
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func send() {
        guard !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty, !propertyId.isEmpty else {
            error = L.t("required")
            return
        }
        saving = true
        error = nil
        Task {
            defer { saving = false }
            let id = IDs.new("rep")
            var stored: StoredFile?
            if let photo {
                // Staff may only upload under receipts/<their user id> (storage rules in the migration).
                let folder = "receipts/\(auth.session?.userId ?? "me")"
                switch await services.files.save(photo, folder: folder, name: "report-\(id).jpg") {
                case .success(let file): stored = file
                case .failure(let failure):
                    error = failure.localizedDescription
                    return
                }
            }
            let fixed = await services.autocorrect.correct(text)
            store.addReport(id: id, propertyId: propertyId, assetId: assetId.isEmpty ? nil : assetId, description: fixed.text,
                            original: fixed.original, reportedByName: auth.displayName,
                            staffId: auth.isAdmin ? nil : auth.session?.staffId, photo: stored)
            dismiss()
        }
    }

    /// Staff report at the properties they work at.
    private var properties: [Property] {
        guard !auth.isAdmin, let ids = auth.session?.propertyIds, !ids.isEmpty else { return store.data.properties }
        return store.data.properties.filter { ids.contains($0.id) }
    }
}

struct JobRow: View {
    var job: MaintenanceJob
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let today = Dates.todayISO()
        HStack(spacing: 14) {
            IconTile(systemImage: job.kind == .recurring ? "arrow.triangle.2.circlepath" : "wrench.and.screwdriver",
                     tone: job.status == .done ? .success : .neutral)
            VStack(alignment: .leading, spacing: 3) {
                Text(job.title).font(.body.weight(.semibold))
                Text([store.asset(job.assetId)?.name, PropertyName.of(id: job.propertyId, in: store),
                      job.everyMonths.map { L.plural("everyNMonths", $0) }]
                    .compactMap { $0 }.joined(separator: " · "))
                    .font(.subheadline)
                    .foregroundStyle(Palette.muted)
                if let due = job.nextDue, job.status != .done {
                    let days = Dates.daysBetween(today, due)
                    StatusBadge(text: days <= 14 ? ExpiryText.text(days: days, date: due, kind: .due) : L.t("dueOn", "date", Fmt.date(due)),
                                tone: days <= 14 ? Tone(days: days) : .neutral)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, 2)
        .accessibilityElement(children: .combine)
    }
}

struct JobDetailView: View {
    let jobID: String
    @Environment(HouseholdStore.self) private var store
    @State private var showEdit = false
    @State private var showDone = false

    var body: some View {
        if let job = store.job(jobID) {
            List {
                Section {
                    LabeledContent(L.t("jobKind"), value: L.t("kind_\(job.kind.rawValue)"))
                    LabeledContent(L.t("status"), value: L.t("jobStatus_\(job.status.rawValue)"))
                    LabeledContent(L.t("propertyKind"), value: PropertyName.of(id: job.propertyId, in: store))
                    if let asset = store.asset(job.assetId) {
                        NavigationLink(value: AppRoute.asset(asset.id)) { LabeledContent(L.t("asset"), value: asset.name) }
                    }
                    if let months = job.everyMonths { LabeledContent(L.t("repeatLabel"), value: L.plural("everyNMonths", months)) }
                    if let due = job.nextDue { LabeledContent(L.t("nextDue"), value: Fmt.date(due)) }
                    if let provider = store.provider(job.providerId) {
                        NavigationLink(value: AppRoute.provider(provider.id)) { LabeledContent(L.t("providerLabel"), value: provider.name) }
                    }
                }
                if let notes = job.notes { Section(L.t("note")) { Text(notes) } }
                Section(L.t("historyLabel")) {
                    let logs = store.logs(forJob: job.id)
                    if logs.isEmpty {
                        Text(L.t("noHistory")).foregroundStyle(Palette.muted)
                    }
                    ForEach(logs) { log in
                        LabeledContent {
                            Text(log.cost.map(Fmt.money) ?? "")
                        } label: {
                            Text(Fmt.date(log.date))
                            Text([store.provider(log.providerId)?.name, log.note].compactMap { $0 }.joined(separator: " · "))
                        }
                    }
                }
                if job.status != .done || job.kind == .recurring {
                    Section {
                        Button { showDone = true } label: { Label(L.t("markJobDone"), systemImage: "checkmark.circle") }
                    }
                }
            }
            .navigationTitle(job.title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button { showEdit = true } label: { Label(L.t("edit"), systemImage: "pencil") }
                }
            }
            .sheet(isPresented: $showEdit) { JobFormView(existing: job) }
            .sheet(isPresented: $showDone) { CompleteJobSheet(job: job) }
        } else {
            ContentUnavailableView(L.t("maintenance"), systemImage: "wrench.and.screwdriver")
        }
    }
}

private struct CompleteJobSheet: View {
    let job: MaintenanceJob
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var cost = ""
    @State private var date = Dates.todayISO()
    @State private var providerId = ""
    @State private var note = ""

    var body: some View {
        NavigationStack {
            Form {
                ISODatePicker(title: L.t("date"), value: $date)
                AmountField(title: L.t("cost"), text: $cost)
                Picker(L.t("providerLabel"), selection: $providerId) {
                    Text(L.t("notSet")).tag("")
                    ForEach(store.data.providers) { Text($0.name).tag($0.id) }
                }
                TextField(L.t("note"), text: $note, axis: .vertical)
            }
            .navigationTitle(L.t("markJobDone"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), onCancel: { dismiss() }) {
                    store.completeJob(job, cost: Amounts.positive(cost), providerId: providerId.isEmpty ? nil : providerId, note: note, date: date)
                    dismiss()
                }
            }
            .onAppear { providerId = job.providerId ?? "" }
        }
        .presentationDetents([.medium, .large])
    }
}

struct JobFormView: View {
    let existing: MaintenanceJob?
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var title = ""
    @State private var kind: JobKind = .recurring
    @State private var everyMonths = 6
    @State private var nextDue: ISODate? = Dates.todayISO()
    @State private var propertyId = ""
    @State private var assetId = ""
    @State private var providerId = ""
    @State private var notes = ""
    @State private var loaded = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L.t("jobTitle"), text: $title, prompt: Text(L.t("jobTitleHint")))
                    Picker(L.t("jobKind"), selection: $kind) {
                        Text(L.t("kind_recurring")).tag(JobKind.recurring)
                        Text(L.t("kind_repair")).tag(JobKind.repair)
                    }
                    .pickerStyle(.segmented)
                    if kind == .recurring {
                        Stepper(value: $everyMonths, in: 1...36) {
                            LabeledContent(L.t("repeatLabel"), value: L.plural("everyNMonths", everyMonths))
                        }
                    }
                    OptionalDatePicker(title: L.t("nextDue"), value: $nextDue)
                }
                Section {
                    Picker(L.t("propertyKind"), selection: $propertyId) {
                        ForEach(store.data.properties) { Text(PropertyName.of($0)).tag($0.id) }
                    }
                    Picker(L.t("asset"), selection: $assetId) {
                        Text(L.t("notSet")).tag("")
                        ForEach(store.data.assets.filter { $0.propertyId == propertyId && $0.status != .wishlist }) { Text($0.name).tag($0.id) }
                    }
                    Picker(L.t("providerLabel"), selection: $providerId) {
                        Text(L.t("notSet")).tag("")
                        ForEach(store.data.providers) { Text($0.name).tag($0.id) }
                    }
                }
                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $notes, axis: .vertical)
                }
                if let existing {
                    Section {
                        Button(L.t("delete"), role: .destructive) {
                            store.delete(existing)
                            dismiss()
                        }
                    }
                }
            }
            .navigationTitle(existing == nil ? L.t("addJob") : L.t("editJob"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: !title.trimmingCharacters(in: .whitespaces).isEmpty && !propertyId.isEmpty,
                             onCancel: { dismiss() }, onConfirm: save)
            }
            .onAppear(perform: load)
        }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let job = existing {
            title = job.title
            kind = job.kind
            everyMonths = job.everyMonths ?? 6
            nextDue = job.nextDue
            propertyId = job.propertyId
            assetId = job.assetId ?? ""
            providerId = job.providerId ?? ""
            notes = job.notes ?? ""
        } else {
            let active = store.effectivePropertyFilter
            propertyId = active != Preferences.allProperties ? active : (store.data.properties.first?.id ?? "")
        }
    }

    private func save() {
        var job = existing ?? MaintenanceJob(id: IDs.new("job"), propertyId: propertyId, title: "", kind: kind, status: .open)
        job.title = title.trimmingCharacters(in: .whitespaces)
        job.kind = kind
        job.everyMonths = kind == .recurring ? everyMonths : nil
        job.nextDue = nextDue
        job.propertyId = propertyId
        job.assetId = assetId.isEmpty ? nil : assetId
        job.providerId = providerId.isEmpty ? nil : providerId
        job.notes = HouseholdStore.clean(notes)
        if existing == nil, nextDue != nil { job.status = .scheduled }
        store.save(job)
        dismiss()
    }
}
