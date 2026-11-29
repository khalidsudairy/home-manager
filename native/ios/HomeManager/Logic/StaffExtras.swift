import Foundation

// Port of src/lib/staffExtras.ts: leave, the staff calendar, daily tasks and the clearance letter.

enum StaffExtras {
    /// Days in a leave, both ends included.
    static func leaveDays(start: ISODate, end: ISODate) -> Int {
        max(Dates.daysBetween(start, end) + 1, 0)
    }

    static func leaveDays(_ leave: Leave) -> Int { leaveDays(start: leave.start, end: leave.end) }

    /// Days of each leave type taken within a calendar year (leaves crossing the year are split).
    static func daysTakenInYear(_ leaves: [Leave], staffId: String, year: Int) -> [LeaveType: Int] {
        var out: [LeaveType: Int] = [.annual: 0, .sick: 0, .emergency: 0, .unpaid: 0]
        let yearStart = "\(year)-01-01"
        let yearEnd = "\(year)-12-31"
        for leave in leaves where leave.staffId == staffId {
            let s = max(leave.start, yearStart)
            let e = min(leave.end, yearEnd)
            if s <= e { out[leave.type, default: 0] += leaveDays(start: s, end: e) }
        }
        return out
    }

    static func overlaps(_ aStart: ISODate, _ aEnd: ISODate, _ bStart: ISODate, _ bEnd: ISODate) -> Bool {
        aStart <= bEnd && bStart <= aEnd
    }

    struct Overlap: Identifiable, Equatable, Sendable {
        var a: Leave
        var b: Leave
        var start: ISODate
        var end: ISODate
        var id: String { "\(a.id)-\(b.id)" }
    }

    /// Pairs of leaves by different people that share at least one day, upcoming or current only.
    static func leaveOverlaps(_ leaves: [Leave], today: ISODate) -> [Overlap] {
        let live = leaves.filter { $0.end >= today }.enumerated()
            .sorted { ($0.element.start, $0.offset) < ($1.element.start, $1.offset) }
            .map(\.element)
        var out: [Overlap] = []
        for i in live.indices {
            for j in live.indices where j > i {
                let a = live[i]
                let b = live[j]
                if a.staffId != b.staffId && overlaps(a.start, a.end, b.start, b.end) {
                    out.append(Overlap(a: a, b: b, start: max(a.start, b.start), end: min(a.end, b.end)))
                }
            }
        }
        return out
    }

    static func onLeave(_ leaves: [Leave], staffId: String, date: ISODate) -> Leave? {
        leaves.first { $0.staffId == staffId && $0.start <= date && date <= $0.end }
    }

    /// 0 = Sunday … 6 = Saturday (the `weekdays` convention in types.ts). 1970-01-01 was a Thursday.
    static func weekday(_ iso: ISODate) -> Int {
        let n = Dates.dayNumber(Dates.parse(iso))
        return ((n + 4) % 7 + 7) % 7
    }

    /// Tasks a staff member should do on a date.
    static func tasksForDay(_ tasks: [StaffTask], date: ISODate, staffId: String? = nil) -> [StaffTask] {
        let day = weekday(date)
        return tasks.filter { task in
            guard task.active else { return false }
            if let staffId, task.staffId != staffId { return false }
            switch task.repeat {
            case .daily: return true
            case .weekly: return (task.weekdays ?? []).contains(day)
            case .once: return task.dueDate == date
            }
        }
    }

    static func isDone(_ completions: [TaskCompletion], taskId: String, date: ISODate) -> TaskCompletion? {
        completions.first { $0.taskId == taskId && $0.date == date }
    }

    /// Starting lines for a clearance letter, from the records. Amounts the law decides
    /// (end-of-service award, leave pay) are left for the Admin to fill in, because the rules must
    /// be checked, not guessed.
    static func defaultClearanceLines(_ staff: Staff, data: StaffData, lastDay: ISODate, newId: () -> String) -> [ClearanceLine] {
        var lines: [ClearanceLine] = []
        var leaving = staff
        leaving.status = .left
        leaving.endDate = lastDay
        let unpaid = Payroll.employedMonths(leaving).filter { Payroll.paymentFor(data.payments, staffId: staff.id, month: $0) == nil }
        for month in unpaid {
            let b = Payroll.monthBreakdown(staff, month, data: data)
            lines.append(ClearanceLine(id: newId(), labelEn: "Salary for \(month)", labelAr: "راتب \(month)", amount: b.gross, kind: .owed))
        }
        lines.append(ClearanceLine(id: newId(), labelEn: "End-of-service award", labelAr: "مكافأة نهاية الخدمة", amount: 0, kind: .owed))
        lines.append(ClearanceLine(id: newId(), labelEn: "Unused annual leave", labelAr: "رصيد الإجازة السنوية", amount: 0, kind: .owed))
        lines.append(ClearanceLine(id: newId(), labelEn: "Return ticket", labelAr: "تذكرة العودة", amount: 0, kind: .owed))
        // Installments for the unpaid months are part of those months' gross; deduct what is left on loans.
        let loansLeft = data.loans.filter { $0.staffId == staff.id }.reduce(0) { $0 + Payroll.loanBalance($1, payments: data.payments) }
        if loansLeft > 0 {
            lines.append(ClearanceLine(id: newId(), labelEn: "Outstanding loan balance", labelAr: "المتبقي من السلف", amount: loansLeft, kind: .deducted))
        }
        return lines
    }

    static func clearanceTotal(_ lines: [ClearanceLine]) -> Double {
        lines.reduce(0) { $0 + ($1.kind == .owed ? $1.amount : -$1.amount) }
    }

    /// Salary for the day rate used to suggest leave pay (monthly ÷ 30).
    static func dailyRate(_ staff: Staff, date: ISODate) -> Double {
        ((Payroll.salaryForMonth(staff, Dates.monthKey(of: date)) / 30) * 100).rounded() / 100
    }
}
