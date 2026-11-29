import Charts
import SwiftUI

/// Raises: a step chart of salary over the years and the list of salary levels.
struct RaisesTabView: View {
    var person: Staff
    var open: (ProfileSheet) -> Void

    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent

    var body: some View {
        let levels = Payroll.sortedLevels(person)
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("salaryOverYears"))
            SalaryStepChart(person: person, levels: levels)
                .frame(height: 190)

            VStack(spacing: 0) {
                let reversed = Array(levels.reversed())
                ForEach(Array(reversed.enumerated()), id: \.element.id) { index, level in
                    if index > 0 { LineDivider() }
                    let previous = index + 1 < reversed.count ? reversed[index + 1] : nil
                    InfoRow(
                        title: "\(Fmt.money(level.amount)) \(L.t("perMonth"))",
                        subtitle: [Fmt.month(level.effectiveMonth), level.note].compactMap { $0 }.joined(separator: " · ")
                    ) {
                        IconTile(systemImage: previous == nil ? "flag" : "chart.line.uptrend.xyaxis", tone: previous == nil ? .neutral : .accent)
                    } trailing: {
                        if let previous, previous.amount > 0 {
                            StatusBadge(text: Fmt.percent((level.amount - previous.amount) / previous.amount),
                                        tone: level.amount >= previous.amount ? .success : .warning)
                        } else {
                            StatusBadge(text: L.t("startingSalary"))
                        }
                    }
                    .contextMenu {
                        if previous != nil {
                            Button(role: .destructive) {
                                store.removeRaise(staffId: person.id, levelId: level.id)
                            } label: {
                                Label(L.t("delete"), systemImage: "trash")
                            }
                        }
                    }
                }
            }
            .padding(.top, 8)

            if person.status == .active {
                Button { open(.raise) } label: {
                    Label(L.t("addRaise"), systemImage: "plus")
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .primaryActionStyle(accent)
                .padding(.top, 16)
            }
        }
    }
}

/// Monthly salary as a step line (each step is a raise), from the start month to today.
struct SalaryStepChart: View {
    var person: Staff
    var levels: [SalaryLevel]

    @Environment(\.accent) private var accent

    private struct Point: Identifiable {
        var id: String
        var date: Date
        var amount: Double
        var isLevel: Bool
    }

    var body: some View {
        let points = makePoints()
        let amounts = levels.map(\.amount)
        let low = (amounts.min() ?? 0) * 0.85
        let high = (amounts.max() ?? 1) * 1.05
        Chart {
            ForEach(points) { point in
                AreaMark(x: .value(L.t("date"), point.date), yStart: .value(L.t("amount"), low), yEnd: .value(L.t("amount"), point.amount))
                    .interpolationMethod(.stepEnd)
                    .foregroundStyle(LinearGradient(colors: [accent.accent.opacity(0.22), accent.accent.opacity(0.02)], startPoint: .top, endPoint: .bottom))
                LineMark(x: .value(L.t("date"), point.date), y: .value(L.t("amount"), point.amount))
                    .interpolationMethod(.stepEnd)
                    .foregroundStyle(accent.accent)
                    .lineStyle(StrokeStyle(lineWidth: 2.5, lineJoin: .round))
                if point.isLevel {
                    PointMark(x: .value(L.t("date"), point.date), y: .value(L.t("amount"), point.amount))
                        .foregroundStyle(accent.accent)
                        .symbolSize(36)
                }
            }
            if let last = points.last {
                PointMark(x: .value(L.t("date"), last.date), y: .value(L.t("amount"), last.amount))
                    .foregroundStyle(accent.accent)
                    .symbolSize(80)
                    .annotation(position: .top, alignment: .trailing) {
                        Text(Fmt.number(last.amount))
                            .font(.caption.weight(.bold).monospacedDigit())
                            .foregroundStyle(Palette.ink)
                    }
            }
        }
        .chartYScale(domain: low...max(high, low + 1))
        .chartYAxis {
            AxisMarks(position: .leading, values: .automatic(desiredCount: 3)) { value in
                AxisGridLine().foregroundStyle(Palette.line)
                AxisValueLabel {
                    if let amount = value.as(Double.self) {
                        Text(Fmt.number(amount)).font(.caption2).foregroundStyle(Palette.muted)
                    }
                }
            }
        }
        .chartXAxis {
            AxisMarks(values: .stride(by: .year)) { value in
                AxisValueLabel {
                    if let date = value.as(Date.self) {
                        Text(verbatim: String(Dates.gregorian.component(.year, from: date)))
                            .font(.caption2)
                            .foregroundStyle(Palette.muted)
                    }
                }
            }
        }
        .accessibilityLabel(L.t("salaryOverYears"))
        .accessibilityValue(levels.map { "\(Fmt.month($0.effectiveMonth)): \(Fmt.money($0.amount))" }.joined(separator: ", "))
    }

    private func makePoints() -> [Point] {
        let from = Dates.monthKey(of: person.startDate)
        let end = person.status == .left ? (person.endDate.map(Dates.monthKey(of:)) ?? Dates.currentMonthKey()) : Dates.currentMonthKey()
        let to = max(end, from)
        var points: [Point] = levels.map { level in
            let month = max(level.effectiveMonth, from)
            return Point(id: level.id, date: Dates.date(from: "\(month)-01"), amount: level.amount, isLevel: true)
        }
        if let last = levels.last {
            points.append(Point(id: "end", date: Dates.date(from: "\(to)-01"), amount: last.amount, isLevel: false))
        }
        return points.sorted { $0.date < $1.date }
    }
}
