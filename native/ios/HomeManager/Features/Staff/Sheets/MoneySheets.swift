import SwiftUI

/// New raise: starts from a month, new monthly salary, change from the current salary.
struct RaiseSheet: View {
    let person: Staff
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var month = Dates.addMonths(Dates.currentMonthKey(), 1)
    @State private var amount = ""
    @State private var note = ""
    @State private var error: String?

    var body: some View {
        let now = Payroll.currentSalary(person)
        let value = Amounts.positive(amount)
        NavigationStack {
            Form {
                Section {
                    MonthPicker(title: L.t("effectiveFrom"), value: $month)
                    AmountField(title: L.t("newMonthlySalary"), text: $amount, error: error)
                    if let value, now > 0, value != now {
                        StatusBadge(text: L.t("changeFrom", ["pct": Fmt.percent((value - now) / now), "amount": Fmt.money(now)]),
                                    tone: value > now ? .success : .warning)
                    }
                }
                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $note, axis: .vertical)
                }
            }
            .navigationTitle(L.t("raiseTitle"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveRaise"), onCancel: { dismiss() }, onConfirm: save)
            }
            .onAppear { if amount.isEmpty { amount = Amounts.editable(now) } }
        }
        .presentationDetents([.medium, .large])
    }

    private func save() {
        guard let value = Amounts.positive(amount) else {
            error = L.t("invalidAmount")
            return
        }
        store.addRaise(staffId: person.id, effectiveMonth: month, amount: value, note: note)
        dismiss()
    }
}

/// New loan or advance: amount, monthly installment, first deduction month, with a payback preview.
struct LoanSheet: View {
    let person: Staff
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var installment = ""
    @State private var startMonth = Dates.addMonths(Dates.currentMonthKey(), 1)
    @State private var reason = ""
    @State private var errors: [String: String] = [:]

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    AmountField(title: L.t("loanAmount"), text: $amount, error: errors["amount"])
                    AmountField(title: L.t("monthlyInstallment"), text: $installment, error: errors["installment"])
                    MonthPicker(title: L.t("firstDeduction"), value: $startMonth, monthsBack: 6)
                } footer: {
                    if let preview { Text(preview) }
                }
                Section(L.t("reason")) {
                    TextField(L.t("optional"), text: $reason, axis: .vertical)
                }
            }
            .navigationTitle(L.t("newLoan"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveLoan"), onCancel: { dismiss() }, onConfirm: save)
            }
        }
        .presentationDetents([.medium, .large])
    }

    private var preview: String? {
        guard let a = Amounts.positive(amount), let i = Amounts.positive(installment) else { return nil }
        let draft = Loan(id: "draft", staffId: person.id, date: Dates.todayISO(), amount: a, installment: min(i, a), startMonth: startMonth)
        return L.t("loanPlanPreview", ["month": Fmt.month(Payroll.loanLastMonth(draft)), "n": String(Payroll.installmentCount(draft))])
    }

    private func save() {
        var e: [String: String] = [:]
        let a = Amounts.positive(amount)
        let i = Amounts.positive(installment)
        if a == nil { e["amount"] = L.t("invalidAmount") }
        if i == nil { e["installment"] = L.t("invalidAmount") }
        errors = e
        guard let a, let i else { return }
        store.addLoan(staffId: person.id, amount: a, installment: i, startMonth: startMonth, reason: reason)
        dismiss()
    }
}

/// One-off deduction from a month's salary, with a reason.
struct DeductionSheet: View {
    let person: Staff
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var month = Dates.currentMonthKey()
    @State private var reason = ""
    @State private var errors: [String: String] = [:]

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    AmountField(title: L.t("amount"), text: $amount, error: errors["amount"])
                    MonthPicker(title: L.t("takenFrom"), value: $month, monthsBack: 12, monthsAhead: 6)
                }
                Section(L.t("reason")) {
                    LabeledTextField(title: L.t("reason"), text: $reason, error: errors["reason"])
                }
            }
            .navigationTitle(L.t("newDeduction"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveDeduction"), onCancel: { dismiss() }, onConfirm: save)
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func save() {
        var e: [String: String] = [:]
        let a = Amounts.positive(amount)
        if a == nil { e["amount"] = L.t("invalidAmount") }
        if reason.trimmingCharacters(in: .whitespaces).isEmpty { e["reason"] = L.t("required") }
        errors = e
        guard let a, e.isEmpty else { return }
        store.addDeduction(staffId: person.id, month: month, amount: a, reason: reason)
        dismiss()
    }
}

/// Extra benefit: plane ticket, insurance, medical bill, iqama renewal, exit/re-entry visa, other.
struct BenefitSheet: View {
    let person: Staff
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var type: BenefitType = .ticket
    @State private var amount = ""
    @State private var date = Dates.todayISO()
    @State private var note = ""
    @State private var error: String?

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(L.t("benefitType"), selection: $type) {
                        ForEach(BenefitType.allCases, id: \.self) { type in
                            Label(L.t("benefit_\(type.rawValue)"), systemImage: Symbols.benefit(type)).tag(type)
                        }
                    }
                    AmountField(title: L.t("amount"), text: $amount, error: error)
                    ISODatePicker(title: L.t("date"), value: $date)
                }
                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $note, axis: .vertical)
                }
            }
            .navigationTitle(L.t("addBenefit"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveBenefit"), onCancel: { dismiss() }, onConfirm: save)
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func save() {
        guard let value = Amounts.positive(amount) else {
            error = L.t("invalidAmount")
            return
        }
        store.addBenefit(staffId: person.id, date: date, type: type, amount: value, note: note)
        dismiss()
    }
}

/// Extend a contract to a new end date (after the current end).
struct ExtendContractSheet: View {
    let person: Staff
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var newEnd = ""
    @State private var note = ""
    @State private var error: String?

    var body: some View {
        let currentEnd = Payroll.contractEnd(person) ?? Dates.todayISO()
        NavigationStack {
            Form {
                Section {
                    if let contract = person.contract {
                        Text(L.t("contractPeriod", ["start": Fmt.date(contract.start), "end": Fmt.date(currentEnd)]))
                            .foregroundStyle(Palette.muted)
                    }
                    ISODatePicker(title: L.t("newEndDate"), value: $newEnd)
                } footer: {
                    if let error { Text(error).foregroundStyle(Palette.danger) }
                }
                Section(L.t("note")) {
                    TextField(L.t("optional"), text: $note, axis: .vertical)
                }
            }
            .navigationTitle(L.t("extendContract"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveExtension"), onCancel: { dismiss() }) {
                    guard Dates.isValidISODate(newEnd), newEnd > currentEnd else {
                        error = L.t("invalidDate")
                        return
                    }
                    store.extendContract(staffId: person.id, newEnd: newEnd, note: note)
                    dismiss()
                }
            }
            .onAppear { if newEnd.isEmpty { newEnd = Dates.addDays(currentEnd, 365) } }
        }
        .presentationDetents([.medium, .large])
    }
}
