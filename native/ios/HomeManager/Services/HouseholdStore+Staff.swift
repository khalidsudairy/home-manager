import Foundation

/// Input of the add/edit staff form (`StaffInput` in the web store).
struct StaffInput: Equatable, Sendable {
    var name: String
    var role: StaffRole
    var nationality: String
    var phone: String?
    var startDate: ISODate
    var salary: Double
    var propertyIds: [String]
    var mainPropertyId: String
    var status: StaffStatus
    var endDate: ISODate?
    var iqama: NumberedPaper?
    var passport: NumberedPaper?
    var contract: (start: ISODate, end: ISODate)?
    /// Paid annual leave days per year (as agreed in the contract).
    var leaveAllowanceDays: Double?
    /// "Salary paid up to" (YYYY-MM), only when at or after the start month.
    var paidThrough: MonthKey?

    static func == (a: StaffInput, b: StaffInput) -> Bool {
        a.name == b.name && a.role == b.role && a.nationality == b.nationality && a.phone == b.phone
            && a.startDate == b.startDate && a.salary == b.salary && a.propertyIds == b.propertyIds
            && a.mainPropertyId == b.mainPropertyId && a.status == b.status && a.endDate == b.endDate
            && a.iqama == b.iqama && a.passport == b.passport
            && a.contract?.start == b.contract?.start && a.contract?.end == b.contract?.end
            && a.leaveAllowanceDays == b.leaveAllowanceDays && a.paidThrough == b.paidThrough
    }
}

extension HouseholdStore {
    static let hueCount = 8

    /// `applyInput` in the web store: the form edits the starting salary; raises stay as they are.
    static func apply(_ input: StaffInput, to base: Staff) -> Staff {
        var levels = Payroll.sortedLevels(base)
        let startMonth = Dates.monthKey(of: input.startDate)
        if levels.isEmpty {
            levels.append(SalaryLevel(id: IDs.new("sl"), effectiveMonth: startMonth, amount: input.salary))
        } else {
            levels[0].effectiveMonth = startMonth
            if levels.count == 1 { levels[0].amount = input.salary }
        }
        var staff = base
        staff.name = input.name.trimmingCharacters(in: .whitespacesAndNewlines)
        staff.role = input.role
        staff.nationality = input.nationality.trimmingCharacters(in: .whitespacesAndNewlines)
        let phone = input.phone?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        staff.phone = phone.isEmpty ? nil : phone
        staff.startDate = input.startDate
        staff.status = input.status
        staff.endDate = input.status == .left ? input.endDate : nil
        staff.propertyIds = input.propertyIds
        staff.mainPropertyId = input.propertyIds.contains(input.mainPropertyId) ? input.mainPropertyId : (input.propertyIds.first ?? input.mainPropertyId)
        staff.salaryLevels = levels
        staff.iqama = input.iqama
        staff.passport = input.passport
        staff.leaveAllowanceDays = input.leaveAllowanceDays
        staff.paidThrough = input.paidThrough
        if let contract = input.contract {
            staff.contract = Contract(start: contract.start, end: contract.end, extensions: base.contract?.extensions ?? [])
        } else {
            staff.contract = nil
        }
        return staff
    }

    @discardableResult
    func addStaff(_ input: StaffInput) -> String {
        let id = IDs.new("staff")
        let base = Staff(id: id, name: "", role: input.role, nationality: "", startDate: input.startDate, status: .active,
                         propertyIds: [], mainPropertyId: input.mainPropertyId, salaryLevels: [],
                         hue: data.staff.count % Self.hueCount)
        save(Self.apply(input, to: base))
        return id
    }

    func updateStaff(_ id: String, _ input: StaffInput) {
        guard let existing = staff(id) else { return }
        save(Self.apply(input, to: existing))
    }

    func markPaid(staffId: String, month: MonthKey, amount: Double, paidOn: ISODate, method: PaymentMethod) {
        batch {
            for old in data.payments where old.staffId == staffId && old.month == month {
                delete(old)
            }
            save(SalaryPayment(id: IDs.new("pay"), staffId: staffId, month: month, amount: amount, paidOn: paidOn, method: method))
        }
    }

    func unmarkPaid(_ payment: SalaryPayment) {
        delete(payment)
    }

    func addRaise(staffId: String, effectiveMonth: MonthKey, amount: Double, note: String?) {
        guard var person = staff(staffId) else { return }
        person.salaryLevels.removeAll { $0.effectiveMonth == effectiveMonth }
        person.salaryLevels.append(SalaryLevel(id: IDs.new("sl"), effectiveMonth: effectiveMonth, amount: amount, note: Self.clean(note)))
        save(person)
    }

    func removeRaise(staffId: String, levelId: String) {
        guard var person = staff(staffId), person.salaryLevels.count > 1 else { return }
        // The starting salary can't be removed.
        guard let first = Payroll.sortedLevels(person).first, first.id != levelId else { return }
        person.salaryLevels.removeAll { $0.id == levelId }
        save(person)
    }

    func addLoan(staffId: String, amount: Double, installment: Double, startMonth: MonthKey, reason: String?) {
        save(Loan(id: IDs.new("loan"), staffId: staffId, date: Dates.todayISO(), amount: amount,
                  installment: min(installment, amount), startMonth: startMonth, reason: Self.clean(reason)))
    }

    func addDeduction(staffId: String, month: MonthKey, amount: Double, reason: String) {
        save(Deduction(id: IDs.new("ded"), staffId: staffId, month: month, amount: amount,
                       reason: reason.trimmingCharacters(in: .whitespacesAndNewlines)))
    }

    func addBenefit(staffId: String, date: ISODate, type: BenefitType, amount: Double, note: String?) {
        save(Benefit(id: IDs.new("ben"), staffId: staffId, date: date, type: type, amount: amount, note: Self.clean(note)))
    }

    /// Adds a document record. The caller saves any file with `FileService` (it needs the id).
    func makeDocument(ownerType: DocumentOwner, ownerId: String, name: String, type: DocumentType,
                      expiry: ISODate?, fileName: String?, pages: Int?) -> StaffDocument {
        StaffDocument(id: IDs.new("doc"), ownerType: ownerType, ownerId: ownerId,
                      name: name.trimmingCharacters(in: .whitespacesAndNewlines), type: type,
                      addedOn: Dates.todayISO(), expiry: expiry, pages: pages, fileName: fileName)
    }

    func extendContract(staffId: String, newEnd: ISODate, note: String?) {
        guard var person = staff(staffId), var contract = person.contract else { return }
        contract.extensions.append(ContractExtension(id: IDs.new("ext"), newEnd: newEnd, addedOn: Dates.todayISO(), note: Self.clean(note)))
        person.contract = contract
        save(person)
    }

    func addProperty(name: String, kind: PropertyKind) {
        save(Property(id: IDs.new("prop"), name: name.trimmingCharacters(in: .whitespacesAndNewlines), kind: kind))
    }

    func documents(ownerType: DocumentOwner, ownerId: String) -> [StaffDocument] {
        data.documents
            .filter { $0.ownerType == ownerType && $0.ownerId == ownerId }
            .sorted { $0.addedOn == $1.addedOn ? $0.id > $1.id : $0.addedOn > $1.addedOn }
    }

    static func clean(_ text: String?) -> String? {
        let trimmed = text?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return trimmed.isEmpty ? nil : trimmed
    }
}
