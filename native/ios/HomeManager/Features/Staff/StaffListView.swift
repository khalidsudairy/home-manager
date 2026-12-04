import SwiftUI

/// List–detail on regular width (iPad, wide windows); a stack on iPhone.
struct StaffSplitView: View {
    @State private var selectedID: String?
    @State private var columnVisibility: NavigationSplitViewVisibility = .all

    var body: some View {
        NavigationSplitView(columnVisibility: $columnVisibility) {
            StaffListView(selection: $selectedID)
        } detail: {
            NavigationStack {
                Group {
                    if let selectedID {
                        StaffProfileView(staffID: selectedID)
                            .id(selectedID)
                    } else {
                        ContentUnavailableView(L.t("staffTitle"), systemImage: "person.2", description: Text(L.t("pickStaff")))
                    }
                }
                .appRouteDestinations()
            }
        }
        .navigationSplitViewStyle(.balanced)
    }
}

struct StaffListView: View {
    @Binding var selection: String?

    @Environment(HouseholdStore.self) private var store
    @Environment(SyncService.self) private var sync
    @Environment(\.accent) private var accent
    @State private var search = ""
    @State private var showAdd = false
    @State private var payTarget: PayTarget?

    struct PayTarget: Identifiable {
        var staffId: String
        var month: MonthKey
        var id: String { "\(staffId)-\(month)" }
    }

    var body: some View {
        let today = Dates.todayISO()
        let thisMonth = Dates.monthKey(of: today)
        let inView = store.data.staff.filter { store.isVisible($0) && matches($0) }
        let working = inView.filter { $0.status == .active }.sorted { $0.name.localizedCompare($1.name) == .orderedAscending }
        let former = inView.filter { $0.status == .left }.sorted { $0.name.localizedCompare($1.name) == .orderedAscending }
        let alerts = Payroll.buildAlerts(store.data.staffData, today: today) { store.isVisible($0) }
        let payroll = working.reduce(0) { $0 + Payroll.salaryForMonth($1, thisMonth) }
        let unpaid = working.filter { !Payroll.isMonthPaid($0, payments: store.data.payments, month: thisMonth) }.count

        List(selection: $selection) {
            if !working.isEmpty && search.isEmpty {
                StatStrip(items: [
                    .init(label: L.t("monthlyPayroll"), value: Fmt.money(payroll)),
                    .init(label: L.t("staffCount"), value: "\(working.count)"),
                    .init(label: "\(L.t("unpaidThisMonth")) · \(Fmt.month(thisMonth, .short, withYear: false))",
                          value: "\(unpaid)", tone: unpaid > 0 ? .danger : .success),
                ])
                .listRowSeparator(.hidden)
                .listRowInsets(EdgeInsets(top: 8, leading: Space.screen, bottom: 8, trailing: Space.screen))
                .selectionDisabled()
            }

            ForEach(working) { person in
                row(person, alerts: alerts, thisMonth: thisMonth)
            }

            if !former.isEmpty {
                Section(L.t("formerStaff")) {
                    ForEach(former) { person in
                        row(person, alerts: [], thisMonth: thisMonth)
                    }
                }
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .background(Palette.bg)
        .overlay {
            if store.data.staff.isEmpty {
                ContentUnavailableView {
                    Label(L.t("noStaffTitle"), systemImage: "person.2")
                } description: {
                    Text(L.t("noStaffBody"))
                } actions: {
                    Button(L.t("addStaff")) { showAdd = true }
                        .primaryActionStyle(accent)
                }
            } else if inView.isEmpty && !search.isEmpty {
                ContentUnavailableView.search(text: search)
            }
        }
        .navigationTitle(L.t("staffTitle"))
        .locationToolbar()
        .searchable(text: $search, prompt: L.t("searchStaff"))
        .refreshable { await sync.syncNow() }
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { showAdd = true } label: { Label(L.t("addStaff"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) {
            StaffFormView(existing: nil) { newID in selection = newID }
        }
        .sheet(item: $payTarget) { target in
            PaySheet(staffID: target.staffId, month: target.month)
        }
    }

    private func matches(_ person: Staff) -> Bool {
        let query = search.trimmingCharacters(in: .whitespaces)
        guard !query.isEmpty else { return true }
        let haystack = [person.name, person.nationality, L.t("role_\(person.role.rawValue)"), person.phone ?? ""].joined(separator: " ")
        return haystack.localizedStandardContains(query)
    }

    private func row(_ person: Staff, alerts: [StaffAlert], thisMonth: MonthKey) -> some View {
        let firstUnpaid = Payroll.unpaidMonths(person, payments: store.data.payments).first
        return NavigationLink(value: person.id) {
            StaffRow(person: person, alerts: alerts.filter { $0.staffId == person.id }, thisMonth: thisMonth)
        }
        .listRowBackground(Color.clear)
        .swipeActions(edge: .leading, allowsFullSwipe: true) {
            if let firstUnpaid {
                Button { payTarget = PayTarget(staffId: person.id, month: firstUnpaid) } label: {
                    Label(L.t("markPaid"), systemImage: "checkmark.circle")
                }
                .tint(Palette.success)
            }
        }
        .contextMenu {
            if let firstUnpaid {
                Button { payTarget = PayTarget(staffId: person.id, month: firstUnpaid) } label: {
                    Label(L.t("salaryFor", "month", Fmt.month(firstUnpaid)), systemImage: "checkmark.circle")
                }
            }
            if let phone = person.phone, let url = URL(string: "tel:\(phone.filter { $0.isNumber || $0 == "+" })") {
                Link(destination: url) { Label(L.t("call"), systemImage: "phone") }
            }
        }
    }
}

/// Avatar, name, job and properties, alert badges, and the monthly salary.
struct StaffRow: View {
    var person: Staff
    var alerts: [StaffAlert]
    var thisMonth: MonthKey
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        HStack(alignment: .center, spacing: 14) {
            StaffAvatar(staff: person, size: 52)
            VStack(alignment: .leading, spacing: 3) {
                Text(person.name)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(Palette.ink)
                Text(verbatim: "\(L.t("role_\(person.role.rawValue)")) · \(places)")
                    .font(.subheadline)
                    .foregroundStyle(Palette.muted)
                    .lineLimit(2)
                if person.status == .active && !alerts.isEmpty {
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 6) { badges }
                        VStack(alignment: .leading, spacing: 4) { badges }
                    }
                    .padding(.top, 3)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            AmountLabel(amount: Fmt.money(Payroll.salaryForMonth(person, thisMonth)), caption: L.t("perMonth"))
        }
        .padding(.vertical, 6)
        .accessibilityElement(children: .combine)
    }

    private var places: String {
        person.propertyIds.map { PropertyName.of(id: $0, in: store) }.joined(separator: AppLanguage.current == .ar ? "، " : ", ")
    }

    /// Unpaid months collapse into one badge ("3 months unpaid" or "Nov · Unpaid"); then the nearest
    /// paper dates, two badges at most (staff.tsx `badgesFor`).
    @ViewBuilder
    private var badges: some View {
        let salary = Payroll.groupSalaryAlerts(alerts).first
        let firstSalary = alerts.first { $0.kind == .salary }
        let shown: [StaffAlert] = (salary == nil ? [] : [firstSalary].compactMap { $0 }) + alerts.filter { $0.kind != .salary }
        ForEach(Array(shown.prefix(2))) { alert in
            StaffAlertBadge(alert: alert, unpaidMonths: alert.kind == .salary ? (salary?.months.count ?? 1) : 1)
        }
    }
}

/// Short badge for a staff alert: "Nov · Unpaid" or "3 months unpaid", "Iqama · Expires in 21 days".
struct StaffAlertBadge: View {
    var alert: StaffAlert
    /// For salary: how many months this person has unpaid.
    var unpaidMonths = 1

    var body: some View {
        switch alert.kind {
        case .salary:
            StatusBadge(text: unpaidMonths > 1
                            ? L.plural("monthsUnpaid", unpaidMonths)
                            : "\(Fmt.month(alert.month ?? "", .short, withYear: false)) · \(L.t("unpaid"))",
                        tone: .danger)
        case .iqama, .passport, .contract:
            let label = alert.kind == .iqama ? L.t("alertIqama") : alert.kind == .passport ? L.t("alertPassport") : L.t("alertContract")
            let text = ExpiryText.text(days: alert.days ?? 0, date: alert.date ?? "", kind: alert.kind == .contract ? .contract : .document)
            StatusBadge(text: "\(label) · \(text)", tone: Tone(days: alert.days ?? 0))
        }
    }
}
