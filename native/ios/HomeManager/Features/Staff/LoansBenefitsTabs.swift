import SwiftUI

/// Loans and advances with repayment progress, and one-off deductions.
struct LoansTabView: View {
    var person: Staff
    var open: (ProfileSheet) -> Void

    @Environment(HouseholdStore.self) private var store

    var body: some View {
        let loans = store.data.loans.filter { $0.staffId == person.id }.sorted { $0.date > $1.date }
        let deductions = Payroll.deductionsFor(store.data.deductions, staffId: person.id)

        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("loansTitle"))
            if loans.isEmpty {
                Text(L.t("noLoans")).font(.subheadline).foregroundStyle(Palette.muted)
            } else {
                VStack(spacing: 12) {
                    ForEach(loans) { loan in
                        LoanCard(loan: loan)
                            .contextMenu {
                                Button(role: .destructive) { store.delete(loan) } label: {
                                    Label(L.t("delete"), systemImage: "trash")
                                }
                            }
                    }
                }
            }

            SectionHeader(title: L.t("deductionsTitle"))
            if deductions.isEmpty {
                Text(L.t("noDeductions")).font(.subheadline).foregroundStyle(Palette.muted)
            } else {
                ForEach(Array(deductions.enumerated()), id: \.element.id) { index, deduction in
                    if index > 0 { LineDivider() }
                    InfoRow(title: deduction.reason, subtitle: L.t("salaryFor", "month", Fmt.month(deduction.month))) {
                        IconTile(systemImage: "minus")
                    } trailing: {
                        AmountLabel(amount: Fmt.minusMoney(deduction.amount))
                    }
                    .contextMenu {
                        Button(role: .destructive) { store.delete(deduction) } label: {
                            Label(L.t("delete"), systemImage: "trash")
                        }
                    }
                }
            }

            if person.status == .active {
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 10) { buttons }
                    VStack(spacing: 10) { buttons }
                }
                .padding(.top, 18)
            }
        }
    }

    @ViewBuilder
    private var buttons: some View {
        Button { open(.loan) } label: {
            Label(L.t("newLoan"), systemImage: "plus").frame(maxWidth: .infinity).padding(.vertical, 6)
        }
        .secondaryActionStyle()
        Button { open(.deduction) } label: {
            Label(L.t("newDeduction"), systemImage: "minus").frame(maxWidth: .infinity).padding(.vertical, 6)
        }
        .secondaryActionStyle()
    }
}

private struct LoanCard: View {
    var loan: Loan
    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent

    var body: some View {
        let repaid = Payroll.loanRepaid(loan, payments: store.data.payments)
        let left = Payroll.loanBalance(loan, payments: store.data.payments)
        let plan = L.t("installmentPlan", ["amount": Fmt.money(loan.installment), "month": Fmt.month(loan.startMonth)])
        Card {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(L.t("loanOf", "amount", Fmt.money(loan.amount))).font(.body.weight(.semibold))
                        Text([loan.reason, plan].compactMap { $0 }.joined(separator: " · "))
                            .font(.subheadline)
                            .foregroundStyle(Palette.muted)
                    }
                    Spacer(minLength: 8)
                    if left == 0 {
                        StatusBadge(text: L.t("fullyRepaid"), tone: .success, systemImage: "checkmark")
                    } else {
                        StatusBadge(text: L.t("amountLeft", "amount", Fmt.money(left)), tone: .warning)
                    }
                }
                ProgressView(value: loan.amount > 0 ? min(repaid / loan.amount, 1) : 0)
                    .tint(accent.accent)
                    .accessibilityLabel(L.t("paidBackOf", ["paid": Fmt.money(repaid), "total": Fmt.money(loan.amount)]))
                Text(verbatim: "\(L.t("paidBackOf", ["paid": Fmt.money(repaid), "total": Fmt.money(loan.amount)])) · \(L.t("loanPlanPreview", ["month": Fmt.month(Payroll.loanLastMonth(loan)), "n": String(Payroll.installmentCount(loan))]))")
                    .font(.caption)
                    .foregroundStyle(Palette.muted)
            }
        }
    }
}

/// Extra benefits: plane tickets, insurance, medical bills, iqama fees and similar.
struct BenefitsTabView: View {
    var person: Staff
    var open: (ProfileSheet) -> Void

    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent

    var body: some View {
        let items = store.data.benefits.filter { $0.staffId == person.id }.sorted { $0.date > $1.date }
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 2) {
                Text(L.t("benefitsTotal")).font(.caption).foregroundStyle(Palette.muted)
                Text(Fmt.money(Payroll.benefitsTotal(store.data.benefits, staffId: person.id)))
                    .font(.title2.weight(.heavy).monospacedDigit())
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.soft, in: RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
            .padding(.top, 20)
            .accessibilityElement(children: .combine)

            if items.isEmpty {
                ContentUnavailableView(L.t("noBenefits"), systemImage: "gift")
            } else {
                VStack(spacing: 0) {
                    ForEach(Array(items.enumerated()), id: \.element.id) { index, benefit in
                        if index > 0 { LineDivider() }
                        InfoRow(title: L.t("benefit_\(benefit.type.rawValue)"),
                                subtitle: [Fmt.date(benefit.date), benefit.note].compactMap { $0 }.joined(separator: " · ")) {
                            IconTile(systemImage: Symbols.benefit(benefit.type))
                        } trailing: {
                            AmountLabel(amount: Fmt.money(benefit.amount))
                        }
                        .contextMenu {
                            Button(role: .destructive) { store.delete(benefit) } label: {
                                Label(L.t("delete"), systemImage: "trash")
                            }
                        }
                    }
                }
                .padding(.top, 8)
            }

            Button { open(.benefit) } label: {
                Label(L.t("addBenefit"), systemImage: "plus").frame(maxWidth: .infinity).padding(.vertical, 6)
            }
            .primaryActionStyle(accent)
            .padding(.top, 16)
        }
    }
}
