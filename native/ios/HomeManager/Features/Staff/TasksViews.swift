import SwiftUI

/// Today's tasks with tick boxes (TaskList.tsx). A stock-check task opens the quick count instead
/// of ticking directly; finishing the count ticks it.
struct TaskChecklist: View {
    var tasks: [StaffTask]
    var showWho = false
    /// Tapping the row edits the task (Admins); the circle always ticks.
    var editable = false

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var counting: CountTarget?
    @State private var editing: StaffTask?

    struct CountTarget: Identifiable {
        var propertyId: String
        var taskId: String
        var id: String { taskId }
    }

    var body: some View {
        let today = Dates.todayISO()
        VStack(alignment: .leading, spacing: 0) {
            if tasks.isEmpty {
                Text(L.t("noTasksToday")).font(.subheadline).foregroundStyle(Palette.muted)
            }
            ForEach(Array(tasks.enumerated()), id: \.element.id) { index, task in
                if index > 0 { LineDivider() }
                let done = StaffExtras.isDone(store.data.taskCompletions, taskId: task.id, date: today)
                let who = showWho ? store.staff(task.staffId)?.name : nil
                let status = done.map { L.t("doneBy", "name", $0.doneBy) } ?? L.t("notDoneYet")
                HStack(spacing: 14) {
                    Button { toggle(task, done: done != nil) } label: {
                        CheckCircle(checked: done != nil, systemImage: task.kind == .stockCheck ? "checklist" : nil)
                    }
                    .buttonStyle(.borderless)
                    .accessibilityLabel(task.title)
                    .accessibilityValue(status)
                    .accessibilityAddTraits(done != nil ? .isSelected : [])

                    Button {
                        if editable { editing = task } else { toggle(task, done: done != nil) }
                    } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(task.title)
                                .font(.body.weight(.semibold))
                                .foregroundStyle(Palette.ink)
                                .strikethrough(done != nil, color: Palette.muted)
                            Text([who, status].compactMap { $0 }.joined(separator: " · "))
                                .font(.subheadline)
                                .foregroundStyle(Palette.muted)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.borderless)
                    .accessibilityHidden(!editable)
                }
                .padding(.vertical, 10)
            }
        }
        .sensoryFeedback(.success, trigger: store.data.taskCompletions.count)
        .sheet(item: $counting) { target in
            StockCheckView(propertyId: target.propertyId, taskId: target.taskId)
        }
        .sheet(item: $editing) { task in
            TaskFormSheet(existing: task, presetStaffId: nil)
        }
    }

    private func toggle(_ task: StaffTask, done: Bool) {
        if !done && task.kind == .stockCheck {
            counting = CountTarget(propertyId: task.propertyId, taskId: task.id)
        } else {
            store.toggleTask(task, doneBy: auth.displayName)
        }
    }
}

/// Add or edit a task: assign to, title, daily / on certain days / once, and stock check.
struct TaskFormSheet: View {
    let existing: StaffTask?
    let presetStaffId: String?

    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var staffId = ""
    @State private var title = ""
    @State private var repeatMode: StaffTaskRepeat = .daily
    @State private var days: Set<Int> = [0, 1, 2, 3, 4]
    @State private var due = Dates.todayISO()
    @State private var stockCheck = false
    @State private var error: String?
    @State private var loaded = false

    var body: some View {
        let staff = store.data.staff.filter { $0.status == .active }
        NavigationStack {
            Form {
                Section {
                    Picker(L.t("assignTo"), selection: $staffId) {
                        ForEach(staff) { Text($0.name).tag($0.id) }
                    }
                    LabeledTextField(title: L.t("taskTitle"), text: $title, error: error)
                }
                Section(L.t("repeatLabel")) {
                    Picker(L.t("repeatLabel"), selection: $repeatMode) {
                        Text(L.t("repeat_daily")).tag(StaffTaskRepeat.daily)
                        Text(L.t("repeat_weekly")).tag(StaffTaskRepeat.weekly)
                        Text(L.t("repeat_once")).tag(StaffTaskRepeat.once)
                    }
                    .pickerStyle(.segmented)
                    if repeatMode == .weekly {
                        WeekdayPicker(selection: $days)
                    }
                    if repeatMode == .once {
                        ISODatePicker(title: L.t("date"), value: $due)
                    }
                }
                Section {
                    Toggle(isOn: $stockCheck) {
                        Label(L.t("countTitle"), systemImage: "checklist")
                    }
                } footer: {
                    Text(L.t("countHint"))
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
            .navigationTitle(existing == nil ? L.t("addTask") : existing?.title ?? "")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveTask"), onCancel: { dismiss() }, onConfirm: save)
            }
            .onAppear(perform: load)
        }
        .presentationDetents([.medium, .large])
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let task = existing {
            staffId = task.staffId
            title = task.title
            repeatMode = task.repeat
            days = Set(task.weekdays ?? [0, 1, 2, 3, 4])
            due = task.dueDate ?? Dates.todayISO()
            stockCheck = task.kind == .stockCheck
        } else {
            staffId = presetStaffId ?? store.data.staff.first { $0.status == .active }?.id ?? ""
        }
    }

    private func save() {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, let person = store.staff(staffId) else {
            error = L.t("required")
            return
        }
        if repeatMode == .weekly && days.isEmpty {
            error = L.t("required")
            return
        }
        var task = existing ?? StaffTask(id: IDs.new("task"), staffId: staffId, propertyId: person.mainPropertyId, title: trimmed,
                                         repeat: repeatMode, active: true)
        task.staffId = staffId
        task.title = trimmed
        task.repeat = repeatMode
        task.weekdays = repeatMode == .weekly ? days.sorted() : nil
        task.dueDate = repeatMode == .once ? due : nil
        task.active = true
        task.kind = stockCheck ? .stockCheck : .normal
        if existing == nil || !person.propertyIds.contains(task.propertyId) { task.propertyId = person.mainPropertyId }
        store.save(task)
        dismiss()
    }
}

/// Seven toggle buttons, Sunday first (as in Saudi Arabia).
struct WeekdayPicker: View {
    @Binding var selection: Set<Int>

    var body: some View {
        let names = Fmt.shortWeekdays
        HStack(spacing: 6) {
            ForEach(0..<7, id: \.self) { day in
                let on = selection.contains(day)
                Button {
                    if on { selection.remove(day) } else { selection.insert(day) }
                } label: {
                    Text(day < names.count ? names[day] : "\(day)")
                        .font(.caption.weight(.semibold))
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                        .frame(maxWidth: .infinity, minHeight: 36)
                        .background(on ? Palette.ink : Palette.soft, in: Capsule())
                        .foregroundStyle(on ? Palette.bg : Palette.ink)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(day < Fmt.weekdays.count ? Fmt.weekdays[day] : "\(day)")
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
    }
}

/// Profile › Tasks: today's tasks (tap to edit), the other tasks, and Add task.
struct TasksTabView: View {
    var person: Staff
    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent
    @State private var adding = false
    @State private var editing: StaffTask?

    var body: some View {
        let today = Dates.todayISO()
        let todays = StaffExtras.tasksForDay(store.data.tasks, date: today, staffId: person.id)
        let others = store.data.tasks.filter { task in task.staffId == person.id && task.active && !todays.contains { $0.id == task.id } }
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("todayLabel"))
            TaskChecklist(tasks: todays, editable: true)
            if !others.isEmpty {
                SectionHeader(title: L.t("segTasks"))
                ForEach(Array(others.enumerated()), id: \.element.id) { index, task in
                    if index > 0 { LineDivider() }
                    Button { editing = task } label: {
                        InfoRow(title: task.title, subtitle: TaskText.schedule(task)) {
                            IconTile(systemImage: task.kind == .stockCheck ? "checklist" : "checkmark")
                        } trailing: {
                            Image(systemName: Symbols.chevronForward).foregroundStyle(Palette.muted)
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            Button { adding = true } label: {
                Label(L.t("addTask"), systemImage: "plus").frame(maxWidth: .infinity).padding(.vertical, 6)
            }
            .primaryActionStyle(accent)
            .padding(.top, 16)
        }
        .sheet(isPresented: $adding) { TaskFormSheet(existing: nil, presetStaffId: person.id) }
        .sheet(item: $editing) { TaskFormSheet(existing: $0, presetStaffId: nil) }
    }
}

enum TaskText {
    /// "Every day", "Sun, Mon, Tue" or "Once · 3 Dec 2026".
    static func schedule(_ task: StaffTask) -> String {
        switch task.repeat {
        case .daily: return L.t("repeat_daily")
        case .weekly:
            let names = Fmt.shortWeekdays
            let days = (task.weekdays ?? []).sorted().compactMap { $0 < names.count && $0 >= 0 ? names[$0] : nil }
            return days.isEmpty ? L.t("repeat_weekly") : days.joined(separator: AppLanguage.current == .ar ? "، " : ", ")
        case .once:
            return [L.t("repeat_once"), task.dueDate.map(Fmt.date)].compactMap { $0 }.joined(separator: " · ")
        }
    }
}

/// More › Staff tasks: each worker's tasks for today and their other tasks (staff/tasks.tsx).
struct StaffTasksScreen: View {
    @Environment(HouseholdStore.self) private var store
    @State private var adding = false
    @State private var editing: StaffTask?

    var body: some View {
        let today = Dates.todayISO()
        let staff = store.data.staff.filter { $0.status == .active && store.isVisible($0) }
        List {
            ForEach(staff) { person in
                let todays = StaffExtras.tasksForDay(store.data.tasks, date: today, staffId: person.id)
                let all = store.data.tasks.filter { $0.staffId == person.id && $0.active }
                if !all.isEmpty {
                    Section {
                        TaskChecklist(tasks: todays, editable: true)
                        ForEach(all.filter { task in !todays.contains { $0.id == task.id } }) { task in
                            Button { editing = task } label: {
                                LabeledContent(task.title, value: TaskText.schedule(task))
                            }
                            .foregroundStyle(Palette.ink)
                        }
                    } header: {
                        HStack(spacing: 10) {
                            Avatar(name: person.name, hue: person.hue, size: 28)
                            Text(person.name)
                            Spacer()
                            let done = todays.filter { StaffExtras.isDone(store.data.taskCompletions, taskId: $0.id, date: today) != nil }.count
                            Text(todays.isEmpty ? L.t("noTasksToday") : L.t("tasksDone", ["done": "\(done)", "total": "\(todays.count)"]))
                                .font(.caption)
                        }
                    }
                }
            }
        }
        .overlay {
            if store.data.tasks.filter(\.active).isEmpty {
                ContentUnavailableView(L.t("staffTasks"), systemImage: "checklist", description: Text(L.t("noTasksToday")))
            }
        }
        .navigationTitle(L.t("staffTasks"))
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { adding = true } label: { Label(L.t("addTask"), systemImage: "plus") }
            }
        }
        .sheet(isPresented: $adding) { TaskFormSheet(existing: nil, presetStaffId: nil) }
        .sheet(item: $editing) { TaskFormSheet(existing: $0, presetStaffId: nil) }
    }
}
