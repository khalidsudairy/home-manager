import SwiftUI

enum ProfileSegment: String, CaseIterable, Identifiable {
    case pay, raises, loans, benefits, leave, tasks, papers
    var id: String { rawValue }

    var title: String {
        switch self {
        case .pay: L.t("segPay")
        case .raises: L.t("segRaises")
        case .loans: L.t("segLoans")
        case .benefits: L.t("segBenefits")
        case .leave: L.t("segLeave")
        case .tasks: L.t("segTasks")
        case .papers: L.t("segPapers")
        }
    }

    var symbol: String {
        switch self {
        case .pay: "banknote"
        case .raises: "chart.line.uptrend.xyaxis"
        case .loans: "dollarsign.circle"
        case .benefits: "gift"
        case .leave: "airplane"
        case .tasks: "checklist"
        case .papers: "doc.text"
        }
    }
}

/// Sheets opened from a staff profile.
enum ProfileSheet: Identifiable {
    case pay(MonthKey)
    case raise, loan, deduction, benefit, document, extend, edit, login, leave, task, clearance

    var id: String {
        switch self {
        case .pay(let month): "pay-\(month)"
        case .raise: "raise"
        case .loan: "loan"
        case .deduction: "deduction"
        case .benefit: "benefit"
        case .document: "document"
        case .extend: "extend"
        case .edit: "edit"
        case .login: "login"
        case .leave: "leave"
        case .task: "task"
        case .clearance: "clearance"
        }
    }
}

/// Staff profile: hero, stat strip, segments (Pay / Raises / Loans / Benefits / Papers) and a
/// floating "Mark paid" bar.
struct StaffProfileView: View {
    let staffID: String

    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services
    @State private var segment: ProfileSegment = .pay
    @State private var sheet: ProfileSheet?
    @State private var heroScrolledAway = false

    var body: some View {
        if let person = store.staff(staffID) {
            profile(person)
        } else {
            ContentUnavailableView(L.t("staffNotFound"), systemImage: "person.slash")
        }
    }

    private func profile(_ person: Staff) -> some View {
        ScrollView {
            VStack(spacing: 0) {
                StaffHero(person: person)
                VStack(alignment: .leading, spacing: 0) {
                    StaffHeader(person: person)
                    StatStrip(items: stats(person))
                        .padding(.top, 18)
                    SegmentBar(items: ProfileSegment.allCases.map { SegmentBar<ProfileSegment>.Item(value: $0, title: $0.title, systemImage: $0.symbol) },
                               selection: $segment)
                        .padding(.horizontal, -Space.screen)
                        .padding(.top, 18)
                    segmentContent(person)
                }
                .padding(.horizontal, Space.screen)
                .padding(.top, 22)
                .padding(.bottom, 32)
                .background(Palette.bg, in: UnevenRoundedRectangle(topLeadingRadius: Radius.sheet, topTrailingRadius: Radius.sheet, style: .continuous))
                .padding(.top, -22)
                .readableWidth()
            }
        }
        .background(Palette.bg)
        .ignoresSafeArea(edges: .top)
        .onScrollGeometryChange(for: Bool.self) { geometry in
            geometry.contentOffset.y + geometry.contentInsets.top > 200
        } action: { _, isAway in
            withAnimation(.easeInOut(duration: 0.2)) { heroScrolledAway = isAway }
        }
        .navigationTitle(person.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackgroundVisibility(.hidden, for: .navigationBar)
        .toolbar {
            ToolbarItem(placement: .principal) {
                Text(person.name)
                    .font(.headline)
                    .opacity(heroScrolledAway ? 1 : 0)
                    .accessibilityHidden(!heroScrolledAway)
            }
            ToolbarItemGroup(placement: .primaryAction) {
                actionsMenu(person)
                Button { sheet = .edit } label: {
                    Label(L.t("editProfile"), systemImage: "pencil")
                }
            }
        }
        .safeAreaInset(edge: .bottom) {
            PayBar(person: person) { month in sheet = .pay(month) } onEdit: { sheet = .edit }
        }
        .sheet(item: $sheet) { item in
            sheetView(item, person: person)
        }
    }

    private func stats(_ person: Staff) -> [StatStrip.Item] {
        let thisMonth = Dates.currentMonthKey()
        let year = Dates.year(of: thisMonth)
        let balance = Payroll.totalLoanBalance(store.data.loans, payments: store.data.payments, staffId: person.id)
        return [
            .init(label: L.t("monthlySalary"), value: Fmt.money(Payroll.salaryForMonth(person, thisMonth))),
            .init(label: L.t("paidInYear", "year", String(year)), value: Fmt.money(Payroll.paidInYear(store.data.payments, staffId: person.id, year: year))),
            .init(label: L.t("loanBalance"), value: Fmt.money(balance), tone: balance > 0 ? .danger : nil),
        ]
    }

    @ViewBuilder
    private func segmentContent(_ person: Staff) -> some View {
        let open: (ProfileSheet) -> Void = { sheet = $0 }
        switch segment {
        case .pay: PayTabView(person: person, open: open)
        case .raises: RaisesTabView(person: person, open: open)
        case .loans: LoansTabView(person: person, open: open)
        case .benefits: BenefitsTabView(person: person, open: open)
        case .leave: LeaveTabView(person: person)
        case .tasks: TasksTabView(person: person)
        case .papers: PapersTabView(person: person, open: open)
        }
    }

    private func actionsMenu(_ person: Staff) -> some View {
        Menu {
            if person.status == .active {
                Button { sheet = .raise } label: { Label(L.t("addRaise"), systemImage: "chart.line.uptrend.xyaxis") }
                Button { sheet = .loan } label: { Label(L.t("newLoan"), systemImage: "dollarsign.circle") }
                Button { sheet = .deduction } label: { Label(L.t("newDeduction"), systemImage: "minus.circle") }
            }
            Button { sheet = .benefit } label: { Label(L.t("addBenefit"), systemImage: "gift") }
            Button { sheet = .leave } label: { Label(L.t("addLeave"), systemImage: "airplane") }
            Button { sheet = .task } label: { Label(L.t("addTask"), systemImage: "checklist") }
            Button { sheet = .document } label: { Label(L.t("addDocument"), systemImage: "doc.badge.plus") }
            if person.contract != nil && person.status == .active {
                Button { sheet = .extend } label: { Label(L.t("extendContract"), systemImage: "calendar.badge.plus") }
            }
            Divider()
            Button { sheet = .clearance } label: { Label(L.t("clearanceTitle"), systemImage: "signature") }
            if !services.isPreview {
                Button { sheet = .login } label: { Label(L.t("staffLogin"), systemImage: "key") }
            }
            if let phone = person.phone, let url = URL(string: "tel:\(phone.filter { $0.isNumber || $0 == "+" })") {
                Divider()
                Link(destination: url) { Label(L.t("call"), systemImage: "phone") }
            }
        } label: {
            Label(L.t("actions"), systemImage: "plus")
        }
    }

    @ViewBuilder
    private func sheetView(_ item: ProfileSheet, person: Staff) -> some View {
        switch item {
        case .pay(let month): PaySheet(staffID: person.id, month: month)
        case .raise: RaiseSheet(person: person)
        case .loan: LoanSheet(person: person)
        case .deduction: DeductionSheet(person: person)
        case .benefit: BenefitSheet(person: person)
        case .document: DocumentSheet(ownerType: .staff, ownerId: person.id, types: DocumentType.staffTypes)
        case .extend: ExtendContractSheet(person: person)
        case .edit: StaffFormView(existing: person)
        case .login: StaffLoginSheet(person: person)
        case .leave: LeaveSheet(presetStaffId: person.id)
        case .task: TaskFormSheet(existing: nil, presetStaffId: person.id)
        case .clearance: ClearanceView(person: person)
        }
    }
}

/// Full-bleed gradient with the avatar (there are no photos yet), under the navigation bar.
private struct StaffHero: View {
    var person: Staff

    var body: some View {
        Palette.photoGradient(person.hue)
            .frame(height: 290)
            .overlay {
                StaffAvatar(staff: person, size: 104)
                    .overlay(Circle().strokeBorder(.white.opacity(0.75), lineWidth: 3))
                    .shadow(color: .black.opacity(0.18), radius: 12, y: 4)
                    .padding(.top, 40)
            }
            .accessibilityHidden(true)
    }
}

private struct StaffHeader: View {
    var person: Staff
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        VStack(spacing: 4) {
            Text(person.name)
                .font(.title2.weight(.heavy))
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            Text(verbatim: "\(L.t("role_\(person.role.rawValue)")) · \(Nationalities.label(person.nationality, lang: .current))")
                .font(.subheadline)
                .foregroundStyle(Palette.muted)
            Text(L.t("worksAt", "places", places))
                .font(.subheadline)
                .foregroundStyle(Palette.muted)
                .multilineTextAlignment(.center)
            StatusBadge(text: serviceText, tone: .neutral, systemImage: "clock")
                .padding(.top, 6)
        }
        .frame(maxWidth: .infinity)
    }

    private var places: String {
        person.propertyIds.map { id in
            let name = PropertyName.of(id: id, in: store)
            return id == person.mainPropertyId && person.propertyIds.count > 1 ? "\(name) (\(L.t("mainTag")))" : name
        }
        .joined(separator: " · ")
    }

    private var serviceText: String {
        if person.status == .active {
            let length = Dates.lengthOfService(start: person.startDate, end: Dates.todayISO())
            return L.t("serviceLength", "duration", Fmt.duration(years: length.years, months: length.months))
        }
        return "\(L.t("status_left")) · \(person.endDate.map(Fmt.date) ?? "")"
    }
}

/// Floating bar at the bottom: the next unpaid salary and "Mark paid" (Liquid Glass, since it
/// floats over content).
private struct PayBar: View {
    var person: Staff
    var onPay: (MonthKey) -> Void
    var onEdit: () -> Void

    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent

    var body: some View {
        let firstUnpaid = Payroll.unpaidMonths(person, payments: store.data.payments).first
        GlassEffectContainer(spacing: 12) {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 1) {
                    if let firstUnpaid {
                        Text(Fmt.money(Payroll.monthBreakdown(person, firstUnpaid, data: store.data.staffData).net))
                            .font(.headline.monospacedDigit())
                        Text(L.t("salaryFor", "month", Fmt.month(firstUnpaid)))
                            .font(.subheadline)
                            .underline()
                            .foregroundStyle(Palette.muted)
                            .lineLimit(1)
                    } else {
                        Text(person.status == .active ? L.t("allPaid") : L.t("status_left"))
                            .font(.headline)
                        if person.status == .active {
                            Text(L.t("nextSalary", "month", Fmt.month(Dates.addMonths(Dates.currentMonthKey(), 1))))
                                .font(.subheadline)
                                .foregroundStyle(Palette.muted)
                                .lineLimit(1)
                        }
                    }
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .glassEffect(.regular, in: .rect(cornerRadius: 22))
                .accessibilityElement(children: .combine)

                if let firstUnpaid {
                    Button { onPay(firstUnpaid) } label: {
                        Text(L.t("markPaid"))
                            .font(.headline)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 8)
                    }
                    .primaryActionStyle(accent)
                } else {
                    Button(action: onEdit) {
                        Label(L.t("editProfile"), systemImage: "pencil")
                            .font(.headline)
                            .padding(.vertical, 8)
                    }
                    .secondaryActionStyle()
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
        .readableWidth()
    }
}
