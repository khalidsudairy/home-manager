import SwiftUI

/// Mark a month paid, with the breakdown: base salary − deductions − loan installment.
struct PaySheet: View {
    let staffID: String
    let month: MonthKey

    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var paidOn = Dates.todayISO()
    @State private var method: PaymentMethod = .bank
    @State private var error: String?
    @State private var loaded = false
    @State private var confirmUnpay = false

    var body: some View {
        NavigationStack {
            if let person = store.staff(staffID) {
                form(person)
            } else {
                ContentUnavailableView(L.t("staffNotFound"), systemImage: "person.slash")
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func form(_ person: Staff) -> some View {
        let b = Payroll.monthBreakdown(person, month, data: store.data.staffData)
        let existing = Payroll.paymentFor(store.data.payments, staffId: person.id, month: month)
        return Form {
            Section {
                LabeledContent(person.name, value: L.t("salaryFor", "month", Fmt.month(month)))
            }
            Section {
                LabeledContent(L.t("baseSalary"), value: Fmt.money(b.gross))
                if b.deductions > 0 {
                    LabeledContent(L.t("deductionsLabel"), value: Fmt.minusMoney(b.deductions))
                }
                if b.loanInstallments > 0 {
                    LabeledContent(L.t("loanInstallment"), value: Fmt.minusMoney(b.loanInstallments))
                }
                LabeledContent {
                    Text(Fmt.money(b.net)).font(.headline.monospacedDigit())
                } label: {
                    Text(L.t("amountToPay")).font(.headline)
                }
            }
            .monospacedDigit()

            if let existing {
                Section {
                    Text(L.t("alreadyPaid", [
                        "amount": Fmt.money(existing.amount),
                        "date": Fmt.date(existing.paidOn),
                        "method": L.t("method_\(existing.method.rawValue)"),
                    ]))
                    Button(L.t("markUnpaid"), role: .destructive) { confirmUnpay = true }
                }
            } else {
                Section {
                    AmountField(title: L.t("amount"), text: $amount, error: error)
                    ISODatePicker(title: L.t("paidOnDate"), value: $paidOn)
                    Picker(L.t("method"), selection: $method) {
                        Text(L.t("method_bank")).tag(PaymentMethod.bank)
                        Text(L.t("method_cash")).tag(PaymentMethod.cash)
                    }
                    .pickerStyle(.segmented)
                }
            }
        }
        .navigationTitle(L.t("payTitle", "month", Fmt.month(month)))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if existing == nil {
                SheetToolbar(confirmTitle: L.t("confirmPaid"), onCancel: { dismiss() }, onConfirm: { confirm(person) })
            } else {
                ToolbarItem(placement: .cancellationAction) {
                    Button { dismiss() } label: { Label(L.t("close"), systemImage: "xmark") }
                }
            }
        }
        .confirmationDialog(L.t("markUnpaid"), isPresented: $confirmUnpay, titleVisibility: .visible) {
            Button(L.t("markUnpaid"), role: .destructive) {
                if let existing { store.unmarkPaid(existing) }
                dismiss()
            }
        }
        .onAppear {
            guard !loaded else { return }
            loaded = true
            amount = Amounts.editable(b.net)
            method = person.role == .farmWorker ? .cash : .bank
        }
        .sensoryFeedback(.success, trigger: existing != nil)
    }

    private func confirm(_ person: Staff) {
        guard let value = Amounts.positive(amount) else {
            error = L.t("invalidAmount")
            return
        }
        store.markPaid(staffId: person.id, month: month, amount: value, paidOn: paidOn, method: method)
        dismiss()
    }
}
