import Foundation

// More sample data, shaped like src/data/seed.ts: staff tasks and leave, bills with 12 months of
// statements, subscriptions, budgets, staff cash and problem reports. Invented records.

extension Seed {
    static func addMoreSamples(to data: inout AppData, today: ISODate) {
        let add: (ISODate, Int) -> ISODate = { Dates.addDays($0, $1) }
        let thisMonth = Dates.monthKey(of: today)
        /// Day `day` of the month `months` ago, never after today.
        func ago(_ months: Int, _ day: Int) -> ISODate {
            let date = "\(Dates.addMonths(thisMonth, -months))-\(Dates.pad(day))"
            return min(date, today)
        }

        // Leave: the cook and the driver overlap next month, so the calendar shows a warning.
        data.leaves = [
            Leave(id: "lv-c1", staffId: "staff-cook", type: .annual, start: add(today, 20), end: add(today, 33), note: "Visiting family"),
            Leave(id: "lv-d1", staffId: "staff-driver", type: .annual, start: add(today, 28), end: add(today, 37)),
            Leave(id: "lv-n1", staffId: "staff-nanny", type: .sick, start: add(today, -40), end: add(today, -39)),
            Leave(id: "lv-n2", staffId: "staff-nanny", type: .unpaid, start: ago(1, 10), end: ago(1, 11), note: "Personal"),
            Leave(id: "lv-f1", staffId: "staff-farm", type: .annual, start: add(today, -120), end: add(today, -101)),
        ]
        for index in data.staff.indices { data.staff[index].leaveAllowanceDays = 30 }

        data.tasks = [
            StaffTask(id: "task-c1", staffId: "staff-cook", propertyId: "prop-home", title: "Prepare lunch and dinner menu", repeat: .daily, active: true),
            StaffTask(id: "task-c2", staffId: "staff-cook", propertyId: "prop-home", title: "Fridge and pantry check", repeat: .daily, kind: .stockCheck, active: true),
            StaffTask(id: "task-d1", staffId: "staff-driver", propertyId: "prop-home", title: "School run at 6:45", repeat: .weekly, weekdays: [0, 1, 2, 3, 4], active: true),
            StaffTask(id: "task-d2", staffId: "staff-driver", propertyId: "prop-home", title: "Wash both cars", repeat: .weekly, weekdays: [5], active: true),
            StaffTask(id: "task-n1", staffId: "staff-nanny", propertyId: "prop-home", title: "Kids' homework and reading", repeat: .daily, active: true),
            StaffTask(id: "task-f1", staffId: "staff-farm", propertyId: "prop-farm", title: "Water the palm trees", repeat: .daily, active: true),
            StaffTask(id: "task-f2", staffId: "staff-farm", propertyId: "prop-farm", title: "Check generator fuel level", repeat: .weekly, weekdays: [6], active: true),
        ]
        data.taskCompletions = [
            TaskCompletion(id: "tc-1", taskId: "task-c1", date: today, doneBy: "Lakshmi Perera"),
            TaskCompletion(id: "tc-2", taskId: "task-f1", date: today, doneBy: "Abdul Kareem"),
        ]

        // Purchases the driver paid from his cash float.
        for (index, day) in [3, 17].enumerated() {
            data.expenses.append(Expense(
                id: "exp-cash-\(index + 1)", date: add(today, -day), amount: index == 0 ? 260 : 180, storeId: "store-aldrees",
                categoryId: "cat-fuel", propertyId: index == 0 ? "prop-home" : "prop-farm", method: .staffCash,
                paidByName: "Rahim Uddin", paidByStaffId: "staff-driver", status: .approved, source: .manual,
                links: ExpenseLinks(assetId: index == 0 ? "asset-car" : "asset-pickup")
            ))
        }

        data.bills = [
            Bill(id: "bill-elec-home", kind: .electricity, name: "Electricity", propertyId: "prop-home", provider: "Electricity company", accountNumber: "30 0123 4567", dueDay: 20),
            Bill(id: "bill-elec-farm", kind: .electricity, name: "Electricity", propertyId: "prop-farm", provider: "Electricity company", accountNumber: "30 0987 6543", dueDay: 20),
            Bill(id: "bill-water-home", kind: .water, name: "Water", propertyId: "prop-home", provider: "Water company", dueDay: 15),
            Bill(id: "bill-net-home", kind: .internet, name: "Home fiber", propertyId: "prop-home", provider: "Fiber provider", dueDay: 1),
        ]
        // Electricity peaks in summer (June–September).
        let factor: [Double] = [0, 0.7, 0.7, 0.8, 1.1, 1.6, 2.4, 2.9, 3.0, 2.5, 1.5, 0.9, 0.75]
        func electricity(_ month: MonthKey, _ base: Double) -> Double {
            let m = Int(month.suffix(2)) ?? 1
            return (base * factor[min(max(m, 1), 12)]).rounded()
        }
        for m in stride(from: 11, through: 0, by: -1) {
            let key = Dates.addMonths(thisMonth, -m)
            let amounts: [Double] = [electricity(key, 520), electricity(key, 310), Double(140 + (m % 3) * 12), 299]
            for (bill, amount) in zip(data.bills, amounts) {
                let due = "\(key)-\(Dates.pad(bill.dueDay ?? 20))"
                var statement = BillStatement(id: "bs-\(bill.id)-\(key)", billId: bill.id, month: key, amount: amount, dueDate: due)
                if m > 0 || due < today {
                    let expenseId = "exp-bill-\(bill.id)-\(key)"
                    let paidOn = min(due, today)
                    statement.paidOn = paidOn
                    statement.expenseId = expenseId
                    data.expenses.append(Expense(
                        id: expenseId, date: paidOn, amount: amount, categoryId: "cat-utilities", propertyId: bill.propertyId,
                        method: .bank, paidByName: "Admin", note: bill.name, status: .approved, source: .bill,
                        links: ExpenseLinks(billStatementId: statement.id)
                    ))
                }
                data.billStatements.append(statement)
            }
        }
        // The hand-entered electricity rows in the basic sample would double up with the bills.
        data.expenses.removeAll { $0.source == .manual && $0.note == "Electricity" }

        data.subscriptions = [
            SubscriptionItem(id: "sub-1", name: "Streaming service", amount: 49, cycle: .monthly, nextRenewal: add(today, 6), categoryId: "cat-subscriptions", method: .credit, active: true),
            SubscriptionItem(id: "sub-2", name: "Cloud storage 2 TB", amount: 39.99, cycle: .monthly, nextRenewal: add(today, 17), categoryId: "cat-subscriptions", method: .credit, active: true),
            SubscriptionItem(id: "sub-3", name: "Family gym", amount: 3600, cycle: .yearly, nextRenewal: add(today, 54), categoryId: "cat-health", method: .bank, active: true),
            SubscriptionItem(id: "sub-4", name: "Car wash membership", amount: 120, cycle: .monthly, nextRenewal: add(today, 2), categoryId: "cat-fuel", method: .mada, active: true),
        ]

        data.budgets = [
            Budget(id: "bud-1", categoryId: "cat-groceries", monthlyLimit: 2200),
            Budget(id: "bud-2", categoryId: "cat-dining", monthlyLimit: 600),
            Budget(id: "bud-3", categoryId: "cat-fuel", monthlyLimit: 900),
            Budget(id: "bud-4", categoryId: "cat-utilities", monthlyLimit: 1500),
        ]

        // Cash given to the driver and the cook; their approved purchases come out of it.
        data.cash = [
            CashTransaction(id: "cash-d1", staffId: "staff-driver", date: ago(1, 1), amount: 1000, kind: .topup),
            CashTransaction(id: "cash-d2", staffId: "staff-driver", date: ago(0, 1), amount: 1000, kind: .topup),
            CashTransaction(id: "cash-c1", staffId: "staff-cook", date: ago(0, 1), amount: 500, kind: .topup),
        ]
        for e in data.expenses where e.method == .staffCash && e.status == .approved && e.date >= ago(1, 1) {
            if let staffId = e.paidByStaffId {
                data.cash.append(CashTransaction(id: "cash-\(e.id)", staffId: staffId, date: e.date, amount: -e.amount, kind: .expense, expenseId: e.id))
            }
        }

        data.jobs.append(MaintenanceJob(id: "job-pump", propertyId: "prop-home", assetId: "asset-pump", title: "Water pump is making a loud noise at night",
                                        kind: .repair, status: .open, providerId: "prov-plumber", reportId: "rep-1"))
        data.reports = [
            ProblemReport(id: "rep-1", propertyId: "prop-home", assetId: "asset-pump", description: "Water pump is making a loud noise at night",
                          reportedByName: "Rahim Uddin", reportedByStaffId: "staff-driver", date: add(today, -2), status: .converted, jobId: "job-pump"),
            ProblemReport(id: "rep-2", propertyId: "prop-home", assetId: "asset-heater", description: "Water heater is dripping from the bottom",
                          reportedByName: "Lakshmi Perera", reportedByStaffId: "staff-cook", date: today, status: .new),
        ]
    }
}
