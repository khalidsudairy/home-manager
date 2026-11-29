import SwiftUI

/// Profile › Leave: annual allowance left, days taken this year by type, and the list.
struct LeaveTabView: View {
    var person: Staff
    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent
    @State private var adding = false
    @State private var showCalendar = false

    var body: some View {
        let year = Dates.year(of: Dates.todayISO())
        let taken = StaffExtras.daysTakenInYear(store.data.leaves, staffId: person.id, year: year)
        let mine = store.data.leaves.filter { $0.staffId == person.id }.sorted { $0.start > $1.start }
        VStack(alignment: .leading, spacing: 0) {
            if let allowance = person.leaveAllowanceDays, allowance > 0 {
                let annual = Double(taken[.annual] ?? 0)
                SoftCard {
                    Text(L.t("allowanceLeft", ["year": String(year), "n": Fmt.number(max(allowance - annual, 0)), "total": Fmt.number(allowance)]))
                        .font(.body.weight(.semibold))
                    ProgressView(value: min(annual / allowance, 1))
                        .tint(accent.accent)
                }
                .padding(.top, 20)
            }
            SectionHeader(title: L.t("takenThisYear", "year", String(year)))
            FlowBadges(items: LeaveType.allCases.map { type in
                let days = taken[type] ?? 0
                return (text: "\(L.t("leave_\(type.rawValue)")) · \(L.plural("days", days))", tone: days > 0 ? Tone.accent : .neutral)
            })
            SectionHeader(title: L.t("segLeave"))
            if mine.isEmpty {
                Text(L.t("noLeave")).font(.subheadline).foregroundStyle(Palette.muted)
            }
            ForEach(Array(mine.enumerated()), id: \.element.id) { index, leave in
                if index > 0 { LineDivider() }
                InfoRow(title: "\(L.t("leave_\(leave.type.rawValue)")) · \(L.plural("days", StaffExtras.leaveDays(leave)))",
                        subtitle: [LeaveText.range(leave), leave.note].compactMap { $0 }.joined(separator: " · ")) {
                    IconTile(systemImage: "airplane")
                }
                .contextMenu {
                    Button(role: .destructive) { store.delete(leave) } label: { Label(L.t("delete"), systemImage: "trash") }
                }
            }
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 10) { buttons }
                VStack(spacing: 10) { buttons }
            }
            .padding(.top, 16)
        }
        .sheet(isPresented: $adding) { LeaveSheet(presetStaffId: person.id) }
        .sheet(isPresented: $showCalendar) {
            NavigationStack {
                StaffCalendarView()
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button { showCalendar = false } label: { Label(L.t("close"), systemImage: "xmark") }
                        }
                    }
            }
        }
    }

    @ViewBuilder
    private var buttons: some View {
        Button { adding = true } label: {
            Label(L.t("addLeave"), systemImage: "plus").frame(maxWidth: .infinity).padding(.vertical, 6)
        }
        .primaryActionStyle(accent)
        Button { showCalendar = true } label: {
            Label(L.t("staffCalendar"), systemImage: "calendar").frame(maxWidth: .infinity).padding(.vertical, 6)
        }
        .secondaryActionStyle()
    }
}

enum LeaveText {
    /// "12 Dec 2026 – 25 Dec 2026".
    static func range(_ leave: Leave) -> String { range(leave.start, leave.end) }
    static func range(_ start: ISODate, _ end: ISODate) -> String { "\(Fmt.date(start)) – \(Fmt.date(end))" }
}

/// Badges that wrap onto more lines.
struct FlowBadges: View {
    var items: [(text: String, tone: Tone)]

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 8) { badges }
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 140), spacing: 8, alignment: .leading)], alignment: .leading, spacing: 8) { badges }
        }
    }

    @ViewBuilder
    private var badges: some View {
        ForEach(Array(items.enumerated()), id: \.offset) { _, item in
            StatusBadge(text: item.text, tone: item.tone)
        }
    }
}

/// Add leave (staff/leave.tsx), with a warning when it overlaps someone else's leave.
struct LeaveSheet: View {
    let presetStaffId: String?
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var staffId = ""
    @State private var type: LeaveType = .annual
    @State private var start = Dates.addDays(Dates.todayISO(), 7)
    @State private var end = Dates.addDays(Dates.todayISO(), 13)
    @State private var note = ""
    @State private var error: String?

    var body: some View {
        let staff = store.data.staff.filter { $0.status == .active }
        let valid = Dates.isValidISODate(start) && Dates.isValidISODate(end) && start <= end
        let clashes = valid ? store.data.leaves.filter { $0.staffId != staffId && StaffExtras.overlaps($0.start, $0.end, start, end) } : []
        NavigationStack {
            Form {
                Section {
                    if presetStaffId == nil {
                        Picker(L.t("assignTo"), selection: $staffId) {
                            ForEach(staff) { Text($0.name).tag($0.id) }
                        }
                    }
                    Picker(L.t("leaveType"), selection: $type) {
                        ForEach(LeaveType.allCases, id: \.self) { Text(L.t("leave_\($0.rawValue)")).tag($0) }
                    }
                    ISODatePicker(title: L.t("fromLabel"), value: $start)
                    ISODatePicker(title: L.t("toLabel"), value: $end)
                } footer: {
                    if valid {
                        Text(L.plural("days", StaffExtras.leaveDays(start: start, end: end)))
                    } else if let error {
                        Text(error).foregroundStyle(Palette.danger)
                    }
                }
                if !clashes.isEmpty {
                    Section(L.t("overlapTitle")) {
                        ForEach(clashes) { clash in
                            Label {
                                Text(L.t("overlapWarning", [
                                    "a": store.staff(staffId)?.name ?? "",
                                    "b": store.staff(clash.staffId)?.name ?? "",
                                    "start": Fmt.date(max(clash.start, start)),
                                    "end": Fmt.date(min(clash.end, end)),
                                ]))
                            } icon: {
                                Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Palette.warning)
                            }
                        }
                    }
                }
                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $note, axis: .vertical)
                }
            }
            .navigationTitle(L.t("addLeave"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveLeave"), onCancel: { dismiss() }) {
                    guard valid, !staffId.isEmpty else {
                        error = L.t("invalidDate")
                        return
                    }
                    store.addLeave(staffId: staffId, type: type, start: start, end: end, note: note)
                    dismiss()
                }
            }
            .onAppear {
                if staffId.isEmpty { staffId = presetStaffId ?? staff.first?.id ?? "" }
            }
            .onChange(of: start) { _, newStart in
                if end < newStart { end = newStart }
            }
        }
        .presentationDetents([.medium, .large])
    }
}

/// Staff calendar (staff/calendar.tsx): a month grid starting Sunday with a dot per person off,
/// overlaps highlighted, the picked day's details, and upcoming leave.
struct StaffCalendarView: View {
    @Environment(HouseholdStore.self) private var store
    @State private var month = Dates.currentMonthKey()
    @State private var picked = Dates.todayISO()
    @State private var adding = false

    var body: some View {
        let today = Dates.todayISO()
        let staff = store.data.staff.filter { $0.status == .active }
        let leaves = store.data.leaves
        let overlaps = StaffExtras.leaveOverlaps(leaves, today: today)
        let upcoming = leaves.filter { $0.end >= today }.sorted { $0.start < $1.start }
        List {
            if !overlaps.isEmpty {
                Section(L.t("overlapTitle")) {
                    ForEach(overlaps) { overlap in
                        Label {
                            Text(L.t("overlapWarning", [
                                "a": store.staff(overlap.a.staffId)?.name ?? "",
                                "b": store.staff(overlap.b.staffId)?.name ?? "",
                                "start": Fmt.date(overlap.start),
                                "end": Fmt.date(overlap.end),
                            ]))
                        } icon: {
                            Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Palette.warning)
                        }
                    }
                }
            }
            Section {
                MonthGrid(month: $month, picked: $picked, staff: staff, leaves: leaves, today: today)
                    .listRowInsets(EdgeInsets(top: 8, leading: 8, bottom: 8, trailing: 8))
            }
            Section(Fmt.date(picked)) {
                let off = staff.filter { StaffExtras.onLeave(leaves, staffId: $0.id, date: picked) != nil }
                if off.isEmpty {
                    Text(L.t("noLeave")).foregroundStyle(Palette.muted)
                }
                ForEach(off) { person in
                    if let leave = StaffExtras.onLeave(leaves, staffId: person.id, date: picked) {
                        HStack(spacing: 12) {
                            Avatar(name: person.name, hue: person.hue, size: 36)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(person.name).font(.body.weight(.semibold))
                                Text(verbatim: "\(L.t("leave_\(leave.type.rawValue)")) · \(LeaveText.range(leave))")
                                    .font(.subheadline).foregroundStyle(Palette.muted)
                            }
                        }
                    }
                }
            }
            Section(L.t("upcomingLeave")) {
                if upcoming.isEmpty {
                    Text(L.t("noLeave")).foregroundStyle(Palette.muted)
                }
                ForEach(upcoming) { leave in
                    if let person = store.staff(leave.staffId) {
                        let current = leave.start <= today && today <= leave.end
                        HStack(spacing: 12) {
                            Avatar(name: person.name, hue: person.hue, size: 40)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(person.name).font(.body.weight(.semibold))
                                Text(verbatim: "\(L.t("leave_\(leave.type.rawValue)")) · \(LeaveText.range(leave))")
                                    .font(.subheadline).foregroundStyle(Palette.muted)
                            }
                            Spacer(minLength: 8)
                            StatusBadge(text: current ? L.t("onLeaveToday") : L.plural("days", StaffExtras.leaveDays(leave)),
                                        tone: current ? .warning : .neutral)
                        }
                        .swipeActions {
                            Button(role: .destructive) { store.delete(leave) } label: { Label(L.t("delete"), systemImage: "trash") }
                        }
                    }
                }
            }
        }
        .navigationTitle(L.t("staffCalendar"))
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { adding = true } label: { Label(L.t("addLeave"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $adding) { LeaveSheet(presetStaffId: nil) }
    }
}

private struct MonthGrid: View {
    @Binding var month: MonthKey
    @Binding var picked: ISODate
    var staff: [Staff]
    var leaves: [Leave]
    var today: ISODate

    var body: some View {
        let first = "\(month)-01"
        let lead = StaffExtras.weekday(first)
        let count = Dates.dayOfMonth(Dates.lastDayOfMonth(month))
        let cells: [ISODate?] = Array(repeating: nil, count: lead) + (1...count).map { "\(month)-\(Dates.pad($0))" }
        let padded = cells + Array(repeating: nil, count: (7 - cells.count % 7) % 7)
        let names = Fmt.narrowWeekdays
        VStack(spacing: 6) {
            HStack {
                Button { month = Dates.addMonths(month, -1) } label: {
                    Image(systemName: "chevron.backward").frame(width: 34, height: 34)
                }
                .accessibilityLabel(Fmt.month(Dates.addMonths(month, -1)))
                Spacer()
                Text(Fmt.month(month)).font(.headline)
                Spacer()
                Button { month = Dates.addMonths(month, 1) } label: {
                    Image(systemName: "chevron.forward").frame(width: 34, height: 34)
                }
                .accessibilityLabel(Fmt.month(Dates.addMonths(month, 1)))
            }
            .buttonStyle(.borderless)
            Grid(horizontalSpacing: 4, verticalSpacing: 4) {
                GridRow {
                    ForEach(0..<7, id: \.self) { d in
                        Text(d < names.count ? names[d] : "")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(Palette.muted)
                            .frame(maxWidth: .infinity)
                    }
                }
                ForEach(0..<(padded.count / 7), id: \.self) { row in
                    GridRow {
                        ForEach(0..<7, id: \.self) { column in
                            if let day = padded[row * 7 + column] {
                                dayCell(day)
                            } else {
                                Color.clear.frame(height: 50)
                            }
                        }
                    }
                }
            }
        }
    }

    private func dayCell(_ day: ISODate) -> some View {
        let off = staff.filter { StaffExtras.onLeave(leaves, staffId: $0.id, date: day) != nil }
        let clash = off.count > 1
        let isToday = day == today
        let isPicked = day == picked
        return Button { picked = day } label: {
            VStack(spacing: 4) {
                Text(String(Dates.dayOfMonth(day)))
                    .font(.caption.weight(isToday ? .heavy : .medium).monospacedDigit())
                    .foregroundStyle(Palette.ink)
                HStack(spacing: 2) {
                    ForEach(off.prefix(3)) { person in
                        Circle().fill(Color(hex: Palette.photoGradients[((person.hue % 8) + 8) % 8].1)).frame(width: 6, height: 6)
                    }
                }
                .frame(height: 6)
            }
            .frame(maxWidth: .infinity, minHeight: 50, alignment: .top)
            .padding(.top, 5)
            .background(clash ? Palette.warningSoft : isPicked ? Palette.soft : .clear, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay {
                if isToday {
                    RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(Palette.ink, lineWidth: 1.5)
                }
            }
        }
        .buttonStyle(.borderless)
        .accessibilityLabel(Fmt.date(day))
        .accessibilityValue(off.map(\.name).joined(separator: ", "))
        .accessibilityAddTraits(isPicked ? .isSelected : [])
    }
}
