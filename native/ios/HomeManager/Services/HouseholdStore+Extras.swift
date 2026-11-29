import Foundation

// Actions for staff tasks, leave, clearance letters, bills, subscriptions, budgets, staff cash and
// problem reports. Mirrors the web screens in src/app (staff/task, staff/leave, bills/[id], …).

extension HouseholdStore {
    // MARK: Tasks

    /// Ticks a task off for today, or unticks it.
    func toggleTask(_ task: StaffTask, doneBy: String, date: ISODate = Dates.todayISO()) {
        if let done = StaffExtras.isDone(data.taskCompletions, taskId: task.id, date: date) {
            delete(done)
        } else {
            save(TaskCompletion(id: IDs.new("tc"), taskId: task.id, date: date, doneBy: doneBy))
        }
    }

    /// Records a finished stock-check task (once per day).
    func completeTaskIfNeeded(taskId: String?, doneBy: String, date: ISODate = Dates.todayISO()) {
        guard let taskId, StaffExtras.isDone(data.taskCompletions, taskId: taskId, date: date) == nil else { return }
        save(TaskCompletion(id: IDs.new("tc"), taskId: taskId, date: date, doneBy: doneBy))
    }

    // MARK: Leave

    func addLeave(staffId: String, type: LeaveType, start: ISODate, end: ISODate, note: String?) {
        save(Leave(id: IDs.new("lv"), staffId: staffId, type: type, start: start, end: end, note: Self.clean(note)))
    }

    // MARK: Expenses with staff cash

    /// Saves an expense and keeps the staff cash float in step (expenses.tsx `save`):
    /// an approved staff-cash expense comes out of that worker's balance; anything else removes
    /// the link. Staff purchases come out of their cash only when an Admin approves them.
    func saveExpense(_ expense: Expense, byStaff: Bool) {
        batch {
            save(expense)
            let linked = data.cash.first { $0.expenseId == expense.id }
            if byStaff { return }
            if expense.method == .staffCash, let staffId = expense.paidByStaffId, expense.status == .approved {
                save(CashTransaction(id: linked?.id ?? IDs.new("cash"), staffId: staffId, date: expense.date,
                                     amount: -expense.amount, kind: .expense, expenseId: expense.id))
            } else if let linked {
                delete(linked)
            }
        }
    }

    /// Approving a staff-cash purchase deducts it from the worker's float (once).
    func setStatus(_ expense: Expense, _ status: ExpenseStatus) {
        batch {
            var updated = expense
            updated.status = status
            save(updated)
            if status == .approved, expense.method == .staffCash, let staffId = expense.paidByStaffId,
               !data.cash.contains(where: { $0.expenseId == expense.id }) {
                save(CashTransaction(id: IDs.new("cash"), staffId: staffId, date: expense.date, amount: -expense.amount,
                                     kind: .expense, expenseId: expense.id))
            }
        }
    }

    func deleteExpense(_ expense: Expense) {
        batch {
            for linked in data.cash where linked.expenseId == expense.id { delete(linked) }
            delete(expense)
        }
    }

    func addCash(staffId: String, kind: CashKind, amount: Double, date: ISODate, note: String?) {
        let signed = kind == .topup ? abs(amount) : -abs(amount)
        save(CashTransaction(id: IDs.new("cash"), staffId: staffId, date: date, amount: signed, kind: kind, note: Self.clean(note)))
    }

    // MARK: Bills

    /// Adds a month's bill, replacing an existing one for the same month.
    func addStatement(bill: Bill, month: MonthKey, amount: Double, dueDate: ISODate) {
        let existing = data.billStatements.first { $0.billId == bill.id && $0.month == month }
        var statement = existing ?? BillStatement(id: IDs.new("bs"), billId: bill.id, month: month, amount: amount, dueDate: dueDate)
        statement.amount = amount
        statement.dueDate = dueDate
        save(statement)
    }

    /// Paying a bill creates an expense (Utilities) linked back to the statement.
    func pay(_ statement: BillStatement, bill: Bill, paidByName: String, date: ISODate = Dates.todayISO()) {
        batch {
            let expenseId = IDs.new("exp")
            save(Expense(id: expenseId, date: date, amount: statement.amount, categoryId: "cat-utilities", propertyId: bill.propertyId,
                         method: .bank, paidByName: paidByName, note: bill.name, status: .approved, source: .bill,
                         links: ExpenseLinks(billStatementId: statement.id)))
            var paid = statement
            paid.paidOn = date
            paid.expenseId = expenseId
            save(paid)
        }
    }

    // MARK: Subscriptions

    /// "Renewed": logs the payment as an expense and moves the renewal date on.
    func renew(_ sub: SubscriptionItem, propertyId: String, paidByName: String, date: ISODate = Dates.todayISO()) {
        batch {
            save(Expense(id: IDs.new("exp"), date: date, amount: sub.amount, categoryId: sub.categoryId, propertyId: propertyId,
                         method: sub.method, paidByName: paidByName, note: sub.name, status: .approved, source: .subscription,
                         links: ExpenseLinks(subscriptionId: sub.id)))
            var next = sub
            next.nextRenewal = ExpenseMath.nextRenewal(sub)
            save(next)
        }
    }

    // MARK: Budgets

    /// Sets monthly limits by category; an empty or zero limit removes the budget.
    func setBudgets(_ limits: [String: Double?]) {
        batch {
            for (categoryId, limit) in limits {
                let existing = data.budgets.first { $0.categoryId == categoryId }
                if let limit, limit > 0 {
                    save(Budget(id: existing?.id ?? IDs.new("bud"), categoryId: categoryId, monthlyLimit: limit))
                } else if let existing {
                    delete(existing)
                }
            }
        }
    }

    // MARK: Problem reports

    func addReport(id: String = IDs.new("rep"), propertyId: String, assetId: String?, description: String, original: String? = nil,
                   reportedByName: String, staffId: String?, photo: StoredFile? = nil) {
        save(ProblemReport(id: id, propertyId: propertyId, assetId: assetId,
                           description: description.trimmingCharacters(in: .whitespacesAndNewlines), descriptionOriginal: original,
                           reportedByName: reportedByName, reportedByStaffId: staffId, date: Dates.todayISO(), status: .new,
                           photo: photo))
    }

    /// "Create repair job": a repair job from the report; a working asset becomes "needs repair".
    @discardableResult
    func convertToJob(_ report: ProblemReport) -> MaintenanceJob {
        let job = MaintenanceJob(id: IDs.new("job"), propertyId: report.propertyId, assetId: report.assetId, title: report.description,
                                 kind: .repair, status: .open, reportId: report.id)
        batch {
            save(job)
            var converted = report
            converted.status = .converted
            converted.jobId = job.id
            save(converted)
            if var asset = self.asset(report.assetId), asset.status == .working {
                asset.status = .needsRepair
                save(asset)
            }
        }
        return job
    }

    func dismiss(_ report: ProblemReport) {
        var dismissed = report
        dismissed.status = .dismissed
        save(dismissed)
    }
}
