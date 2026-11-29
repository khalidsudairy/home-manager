import SwiftUI

// MARK: - Service providers

struct ProvidersListView: View {
    @Environment(HouseholdStore.self) private var store
    @State private var showAdd = false
    @State private var search = ""

    var body: some View {
        let providers = store.data.providers
            .filter { search.isEmpty || [$0.name, $0.company ?? "", L.t("trade_\($0.trade.rawValue)")].joined(separator: " ").localizedStandardContains(search) }
            .sorted { $0.name.localizedCompare($1.name) == .orderedAscending }
        List {
            ForEach(providers) { provider in
                NavigationLink(value: AppRoute.provider(provider.id)) {
                    HStack(spacing: 14) {
                        IconTile(systemImage: Symbols.trade(provider.trade))
                        VStack(alignment: .leading, spacing: 2) {
                            Text(provider.name).font(.body.weight(.semibold))
                            Text([L.t("trade_\(provider.trade.rawValue)"), provider.company].compactMap { $0 }.joined(separator: " · "))
                                .font(.subheadline).foregroundStyle(Palette.muted)
                        }
                        Spacer()
                        if let rating = provider.rating { RatingView(rating: rating) }
                    }
                }
                .swipeActions {
                    Button(role: .destructive) { store.delete(provider) } label: { Label(L.t("delete"), systemImage: "trash") }
                }
            }
        }
        .overlay {
            if store.data.providers.isEmpty {
                ContentUnavailableView(L.t("noProviders"), systemImage: "person.crop.rectangle.stack", description: Text(L.t("noProvidersBody")))
            }
        }
        .searchable(text: $search)
        .navigationTitle(L.t("providersTitle"))
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { showAdd = true } label: { Label(L.t("addProvider"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) { ProviderFormView(existing: nil) }
    }
}

struct RatingView: View {
    var rating: Double

    var body: some View {
        HStack(spacing: 1) {
            ForEach(1...5, id: \.self) { i in
                Image(systemName: Double(i) <= rating ? "star.fill" : (Double(i) - 0.5 <= rating ? "star.leadinghalf.filled" : "star"))
            }
        }
        .font(.caption2)
        .foregroundStyle(Palette.warning)
        .accessibilityElement()
        .accessibilityLabel(L.t("ratingOf", "n", Fmt.number(rating)))
    }
}

struct ProviderDetailView: View {
    let providerID: String
    @Environment(HouseholdStore.self) private var store
    @State private var showEdit = false

    var body: some View {
        if let provider = store.provider(providerID) {
            let jobs = store.data.jobs.filter { job in job.providerId == provider.id || store.data.jobLogs.contains { $0.jobId == job.id && $0.providerId == provider.id } }
            List {
                Section {
                    LabeledContent(L.t("trade"), value: L.t("trade_\(provider.trade.rawValue)"))
                    if let company = provider.company { LabeledContent(L.t("company"), value: company) }
                    if let rating = provider.rating {
                        LabeledContent(L.t("rating")) { RatingView(rating: rating) }
                    }
                    if let phone = provider.phone, let url = URL(string: "tel:\(phone.filter { $0.isNumber || $0 == "+" })") {
                        Link(destination: url) { Label(phone, systemImage: "phone") }
                    }
                    LabeledContent(L.t("totalSpent"), value: Fmt.money(store.spent(withProvider: provider.id)))
                }
                if !jobs.isEmpty {
                    Section(L.t("maintenanceTitle")) {
                        ForEach(jobs) { job in
                            NavigationLink(value: AppRoute.job(job.id)) { JobRow(job: job) }
                        }
                    }
                }
                if let notes = provider.notes { Section(L.t("note")) { Text(notes) } }
            }
            .navigationTitle(provider.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button { showEdit = true } label: { Label(L.t("edit"), systemImage: "pencil") }
                }
            }
            .sheet(isPresented: $showEdit) { ProviderFormView(existing: provider) }
        } else {
            ContentUnavailableView(L.t("providersTitle"), systemImage: "person.crop.rectangle.stack")
        }
    }
}

struct ProviderFormView: View {
    let existing: Provider?
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var company = ""
    @State private var trade: ProviderTrade = .plumber
    @State private var phone = ""
    @State private var rating = 0
    @State private var notes = ""
    @State private var loaded = false

    var body: some View {
        NavigationStack {
            Form {
                TextField(L.t("fullName"), text: $name).textInputAutocapitalization(.words)
                TextField(L.t("company"), text: $company)
                Picker(L.t("trade"), selection: $trade) {
                    ForEach(ProviderTrade.allCases, id: \.self) { trade in
                        Label(L.t("trade_\(trade.rawValue)"), systemImage: Symbols.trade(trade)).tag(trade)
                    }
                }
                TextField(L.t("phone"), text: $phone).keyboardType(.phonePad)
                Stepper(value: $rating, in: 0...5) {
                    LabeledContent(L.t("rating")) {
                        if rating > 0 { RatingView(rating: Double(rating)) } else { Text(L.t("notSet")) }
                    }
                }
                TextField(L.t("note"), text: $notes, axis: .vertical)
            }
            .navigationTitle(existing == nil ? L.t("addProvider") : L.t("editProvider"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: !name.trimmingCharacters(in: .whitespaces).isEmpty, onCancel: { dismiss() }) {
                    var provider = existing ?? Provider(id: IDs.new("prov"), name: "", trade: trade)
                    provider.name = name.trimmingCharacters(in: .whitespaces)
                    provider.company = HouseholdStore.clean(company)
                    provider.trade = trade
                    provider.phone = HouseholdStore.clean(phone)
                    provider.rating = rating > 0 ? Double(rating) : nil
                    provider.notes = HouseholdStore.clean(notes)
                    store.save(provider)
                    dismiss()
                }
            }
            .onAppear {
                guard !loaded, let p = existing else { return }
                loaded = true
                name = p.name
                company = p.company ?? ""
                trade = p.trade
                phone = p.phone ?? ""
                rating = Int((p.rating ?? 0).rounded())
                notes = p.notes ?? ""
            }
        }
    }
}

// MARK: - Projects

struct ProjectsListView: View {
    @Environment(HouseholdStore.self) private var store
    @State private var showAdd = false

    var body: some View {
        let projects = store.data.projects.filter { store.isVisible(propertyId: $0.propertyId) }
        List {
            ForEach(ProjectStatus.allCases, id: \.self) { status in
                let items = projects.filter { $0.status == status }
                if !items.isEmpty {
                    Section(L.t("projectStatus_\(status.rawValue)")) {
                        ForEach(items) { project in
                            NavigationLink(value: AppRoute.project(project.id)) { ProjectRow(project: project) }
                        }
                    }
                }
            }
        }
        .overlay {
            if projects.isEmpty {
                ContentUnavailableView(L.t("noProjects"), systemImage: "hammer", description: Text(L.t("noProjectsBody")))
            }
        }
        .navigationTitle(L.t("projectsTitle"))
        .toolbar {
            ToolbarItem(placement: .topBarLeading) { PropertyMenu() }
            ToolbarItem(placement: .primaryAction) {
                Button { showAdd = true } label: { Label(L.t("addProject"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) { ProjectFormView(existing: nil) }
    }
}

private struct ProjectRow: View {
    var project: Project
    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent

    var body: some View {
        let spent = ExpenseMath.projectSpent(store.data.expenses, projectId: project.id)
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 14) {
                IconTile(systemImage: Symbols.project(project.kind))
                VStack(alignment: .leading, spacing: 2) {
                    Text(project.name).font(.body.weight(.semibold))
                    Text([L.t("projectKind_\(project.kind.rawValue)"), PropertyName.of(id: project.propertyId, in: store)].joined(separator: " · "))
                        .font(.subheadline).foregroundStyle(Palette.muted)
                }
            }
            if let budget = project.budget, budget > 0 {
                ProgressView(value: min(spent / budget, 1)) {
                    Text(L.t("spentOfBudget", ["spent": Fmt.money(spent), "budget": Fmt.money(budget)]))
                        .font(.caption).foregroundStyle(Palette.muted)
                }
                .tint(spent > budget ? Palette.danger : accent.accent)
            }
        }
        .padding(.vertical, 2)
    }
}

struct ProjectDetailView: View {
    let projectID: String
    @Environment(HouseholdStore.self) private var store
    @State private var showEdit = false
    @State private var showQuote = false

    var body: some View {
        if let project = store.project(projectID) {
            let spent = ExpenseMath.projectSpent(store.data.expenses, projectId: project.id)
            let expenses = store.data.expenses.filter { $0.links?.projectId == project.id }.sorted { $0.date > $1.date }
            List {
                Section {
                    LabeledContent(L.t("status"), value: L.t("projectStatus_\(project.status.rawValue)"))
                    LabeledContent(L.t("projectKindLabel"), value: L.t("projectKind_\(project.kind.rawValue)"))
                    LabeledContent(L.t("propertyKind"), value: PropertyName.of(id: project.propertyId, in: store))
                    if let start = project.start { LabeledContent(L.t("startDate"), value: Fmt.date(start)) }
                    if let end = project.end { LabeledContent(L.t("endDate"), value: Fmt.date(end)) }
                }
                Section(L.t("budget")) {
                    if let budget = project.budget { LabeledContent(L.t("budget"), value: Fmt.money(budget)) }
                    LabeledContent(L.t("spent"), value: Fmt.money(spent))
                    if let budget = project.budget {
                        LabeledContent(L.t("remaining"), value: Fmt.money(budget - spent))
                    }
                }
                Section(L.t("quotes")) {
                    ForEach(project.quotes) { quote in
                        LabeledContent {
                            HStack(spacing: 6) {
                                Text(Fmt.money(quote.amount)).monospacedDigit()
                                if quote.accepted == true { StatusBadge(text: L.t("accepted"), tone: .success) }
                            }
                        } label: {
                            Text(store.provider(quote.providerId)?.name ?? L.t("quote"))
                            if let note = quote.note { Text(note) }
                        }
                        .swipeActions(edge: .leading) {
                            Button { accept(quote, in: project) } label: { Label(L.t("accept"), systemImage: "checkmark") }
                                .tint(Palette.success)
                        }
                        .swipeActions {
                            Button(role: .destructive) {
                                var updated = project
                                updated.quotes.removeAll { $0.id == quote.id }
                                store.save(updated)
                            } label: { Label(L.t("delete"), systemImage: "trash") }
                        }
                    }
                    Button { showQuote = true } label: { Label(L.t("addQuote"), systemImage: "plus") }
                }
                if !expenses.isEmpty {
                    Section(L.t("tabExpenses")) {
                        ForEach(expenses) { expense in
                            NavigationLink(value: AppRoute.expense(expense.id)) { ExpenseRow(expense: expense) }
                        }
                    }
                }
                if let notes = project.notes { Section(L.t("note")) { Text(notes) } }
            }
            .navigationTitle(project.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button { showEdit = true } label: { Label(L.t("edit"), systemImage: "pencil") }
                }
            }
            .sheet(isPresented: $showEdit) { ProjectFormView(existing: project) }
            .sheet(isPresented: $showQuote) { QuoteSheet(project: project) }
        } else {
            ContentUnavailableView(L.t("projectsTitle"), systemImage: "hammer")
        }
    }

    private func accept(_ quote: Quote, in project: Project) {
        var updated = project
        updated.quotes = project.quotes.map { q in
            var copy = q
            copy.accepted = q.id == quote.id ? true : nil
            return copy
        }
        store.save(updated)
    }
}

private struct QuoteSheet: View {
    let project: Project
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var providerId = ""
    @State private var note = ""

    var body: some View {
        NavigationStack {
            Form {
                AmountField(title: L.t("amount"), text: $amount)
                Picker(L.t("provider"), selection: $providerId) {
                    Text(L.t("notSet")).tag("")
                    ForEach(store.data.providers) { Text($0.name).tag($0.id) }
                }
                TextField(L.t("note"), text: $note)
            }
            .navigationTitle(L.t("addQuote"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: Amounts.positive(amount) != nil, onCancel: { dismiss() }) {
                    guard let value = Amounts.positive(amount) else { return }
                    var updated = project
                    updated.quotes.append(Quote(id: IDs.new("q"), providerId: providerId.isEmpty ? nil : providerId, amount: value, note: HouseholdStore.clean(note)))
                    store.save(updated)
                    dismiss()
                }
            }
        }
        .presentationDetents([.medium])
    }
}

struct ProjectFormView: View {
    let existing: Project?
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var kind: ProjectKind = .landscape
    @State private var status: ProjectStatus = .idea
    @State private var propertyId = ""
    @State private var budget = ""
    @State private var start: ISODate?
    @State private var end: ISODate?
    @State private var notes = ""
    @State private var loaded = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L.t("projectName"), text: $name)
                    Picker(L.t("projectKindLabel"), selection: $kind) {
                        ForEach(ProjectKind.allCases, id: \.self) { Label(L.t("projectKind_\($0.rawValue)"), systemImage: Symbols.project($0)).tag($0) }
                    }
                    Picker(L.t("status"), selection: $status) {
                        ForEach(ProjectStatus.allCases, id: \.self) { Text(L.t("projectStatus_\($0.rawValue)")).tag($0) }
                    }
                    Picker(L.t("propertyKind"), selection: $propertyId) {
                        ForEach(store.data.properties) { Text(PropertyName.of($0)).tag($0.id) }
                    }
                }
                Section {
                    AmountField(title: L.t("budget"), text: $budget)
                    OptionalDatePicker(title: L.t("startDate"), value: $start)
                    OptionalDatePicker(title: L.t("endDate"), value: $end)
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
            .navigationTitle(existing == nil ? L.t("addProject") : L.t("editProject"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("save"), canConfirm: !name.trimmingCharacters(in: .whitespaces).isEmpty && !propertyId.isEmpty,
                             onCancel: { dismiss() }) {
                    var project = existing ?? Project(id: IDs.new("proj"), propertyId: propertyId, name: "", kind: kind, status: status)
                    project.name = name.trimmingCharacters(in: .whitespaces)
                    project.kind = kind
                    project.status = status
                    project.propertyId = propertyId
                    project.budget = Amounts.positive(budget)
                    project.start = start
                    project.end = end
                    project.notes = HouseholdStore.clean(notes)
                    store.save(project)
                    dismiss()
                }
            }
            .onAppear {
                guard !loaded else { return }
                loaded = true
                if let p = existing {
                    name = p.name
                    kind = p.kind
                    status = p.status
                    propertyId = p.propertyId
                    budget = p.budget.map(Amounts.editable) ?? ""
                    start = p.start
                    end = p.end
                    notes = p.notes ?? ""
                } else {
                    let active = store.effectivePropertyFilter
                    propertyId = active != Preferences.allProperties ? active : (store.data.properties.first?.id ?? "")
                }
            }
        }
    }
}
