import SwiftUI

/// Maintenance jobs: due and overdue first, then scheduled, then done.
struct MaintenanceListView: View {
    @Environment(HouseholdStore.self) private var store
    @State private var showAdd = false

    var body: some View {
        let jobs = store.data.jobs.filter { store.isVisible(propertyId: $0.propertyId) }
        let open = jobs.filter { $0.status != .done }.sorted { ($0.nextDue ?? "9999") < ($1.nextDue ?? "9999") }
        let done = jobs.filter { $0.status == .done }.sorted { $0.title < $1.title }
        List {
            if !open.isEmpty {
                Section(L.t("jobsOpen")) {
                    ForEach(open) { job in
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
            if !done.isEmpty {
                Section(L.t("jobsDone")) {
                    ForEach(done) { job in
                        NavigationLink(value: AppRoute.job(job.id)) { JobRow(job: job) }
                    }
                }
            }
        }
        .overlay {
            if jobs.isEmpty {
                ContentUnavailableView(L.t("noJobs"), systemImage: "wrench.and.screwdriver", description: Text(L.t("noJobsBody")))
            }
        }
        .navigationTitle(L.t("maintenance"))
        .toolbar {
            ToolbarItem(placement: .topBarLeading) { PropertyMenu() }
            ToolbarItem(placement: .primaryAction) {
                Button { showAdd = true } label: { Label(L.t("addJob"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) { JobFormView(existing: nil) }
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
                      job.everyMonths.map { L.t("everyMonths", "n", String($0)) }]
                    .compactMap { $0 }.joined(separator: " · "))
                    .font(.subheadline)
                    .foregroundStyle(Palette.muted)
                if let due = job.nextDue, job.status != .done {
                    let days = Dates.daysBetween(today, due)
                    StatusBadge(text: days < 0 ? L.plural("overdueDays", -days) : L.t("dueOn", "date", Fmt.date(due)),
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
                    if let months = job.everyMonths { LabeledContent(L.t("repeatLabel"), value: L.t("everyMonths", "n", String(months))) }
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
                            LabeledContent(L.t("repeatLabel"), value: L.t("everyMonths", "n", String(everyMonths)))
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
