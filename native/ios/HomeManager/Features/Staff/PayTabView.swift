import SwiftUI

/// Pay: months of the chosen year, paid or unpaid, and the totals.
struct PayTabView: View {
    var person: Staff
    var open: (ProfileSheet) -> Void

    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent
    @State private var year: Int?

    var body: some View {
        let months = Payroll.employedMonths(person)
        let years = Array(Set(months.map { Dates.year(of: $0) })).sorted(by: >)
        let selectedYear = year ?? years.first ?? Dates.year(of: Dates.currentMonthKey())
        let shown = months.filter { Dates.year(of: $0) == selectedYear }.reversed()
        let payments = store.data.payments

        VStack(alignment: .leading, spacing: 0) {
            ScrollView(.horizontal) {
                HStack(spacing: 8) {
                    ForEach(years, id: \.self) { y in
                        Button { year = y } label: {
                            Text(verbatim: String(y))
                                .font(.subheadline.weight(.semibold).monospacedDigit())
                                .padding(.horizontal, 14)
                                .padding(.vertical, 7)
                                .foregroundStyle(y == selectedYear ? accent.onAccent : Palette.ink)
                                .background(y == selectedYear ? AnyShapeStyle(accent.accent) : AnyShapeStyle(Palette.soft), in: Capsule())
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(y == selectedYear ? .isSelected : [])
                    }
                }
            }
            .scrollIndicators(.hidden)
            .padding(.top, 16)

            VStack(spacing: 0) {
                ForEach(Array(shown.enumerated()), id: \.element) { index, month in
                    if index > 0 { LineDivider() }
                    monthRow(month, payments: payments)
                }
            }
            .padding(.top, 8)

            SectionHeader(title: L.t("totalCost"))
            InfoRow(title: L.t("paidInYear", "year", String(selectedYear))) {
                IconTile(systemImage: "calendar")
            } trailing: {
                AmountLabel(amount: Fmt.money(Payroll.paidInYear(payments, staffId: person.id, year: selectedYear)))
            }
            LineDivider()
            InfoRow(title: L.t("paidSince", "date", Fmt.date(person.startDate))) {
                IconTile(systemImage: "banknote")
            } trailing: {
                AmountLabel(amount: Fmt.money(Payroll.paidAllTime(payments, staffId: person.id)))
            }
            LineDivider()
            InfoRow(title: L.t("totalCost")) {
                IconTile(systemImage: "gift")
            } trailing: {
                AmountLabel(amount: Fmt.money(Payroll.paidAllTime(payments, staffId: person.id) + Payroll.benefitsTotal(store.data.benefits, staffId: person.id)))
            }
        }
    }

    private func monthRow(_ month: MonthKey, payments: [SalaryPayment]) -> some View {
        let payment = Payroll.paymentFor(payments, staffId: person.id, month: month)
        let before = payment == nil && Payroll.paidBeforeApp(person, month)
        let paid = payment != nil || before
        let b = Payroll.monthBreakdown(person, month, data: store.data.staffData)
        let minus = b.deductions + b.loanInstallments
        let subtitle: String
        if let payment {
            subtitle = "\(L.t("paidOn", "date", Fmt.date(payment.paidOn))) · \(L.t("method_\(payment.method.rawValue)"))"
        } else if before {
            subtitle = L.t("paidBeforeApp")
        } else if minus > 0 {
            subtitle = L.t("netBreakdown", ["gross": Fmt.money(b.gross), "minus": Fmt.money(minus)])
        } else {
            subtitle = L.t("unpaid")
        }
        return Button { open(.pay(month)) } label: {
            InfoRow(title: Fmt.month(month, .long, withYear: false), subtitle: subtitle) {
                EmptyView()
            } trailing: {
                VStack(alignment: .trailing, spacing: 4) {
                    Text(Fmt.money(payment?.amount ?? b.net))
                        .font(.body.weight(.semibold).monospacedDigit())
                    // Paid before the app: a neutral "Paid" with a check (no payment record).
                    StatusBadge(text: paid ? L.t("paid") : L.t("unpaid"),
                                tone: payment != nil ? .success : before ? .neutral : .danger,
                                systemImage: paid ? "checkmark" : nil)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityHint(L.t(payment == nil ? "markPaid" : "markUnpaid"))
    }
}
