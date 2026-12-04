import Foundation

// Port of src/data/seed.ts: the example household used when Supabase isn't configured.
// Dates are relative to "today" so reminders always look realistic.
// These are invented people and numbers, not real records.

enum Seed {
    static func build(today: ISODate = Dates.todayISO()) -> AppData {
        var data = AppData()
        let thisMonth = Dates.monthKey(of: today)
        func yearsAgo(_ y: Int, _ monthsExtra: Int = 0, _ day: Int = 1) -> ISODate {
            let key = Dates.addMonths(thisMonth, -(y * 12 + monthsExtra))
            return "\(key)-\(Dates.pad(day))"
        }
        let add: (ISODate, Int) -> ISODate = { Dates.addDays($0, $1) }
        let addM: (MonthKey, Int) -> MonthKey = { Dates.addMonths($0, $1) }
        let mk: (ISODate) -> MonthKey = { Dates.monthKey(of: $0) }

        data.properties = [
            Property(id: "prop-home", name: "", kind: .home),
            Property(id: "prop-farm", name: "", kind: .farm),
        ]

        let driverStart = yearsAgo(4, 7, 10)
        let nannyStart = yearsAgo(3, 2, 1)
        let cookStart = yearsAgo(5, 9, 15)
        let farmStart = yearsAgo(2, 0, 20)

        data.staff = [
            Staff(
                id: "staff-driver", name: "Rahim Uddin", role: .driver, nationality: "Bangladesh", phone: "050 123 4567",
                startDate: driverStart, status: .active, propertyIds: ["prop-home", "prop-farm"], mainPropertyId: "prop-home",
                salaryLevels: [
                    SalaryLevel(id: "sl-d1", effectiveMonth: mk(driverStart), amount: 1800),
                    SalaryLevel(id: "sl-d2", effectiveMonth: addM(mk(driverStart), 14), amount: 2000, note: "After first year"),
                    SalaryLevel(id: "sl-d3", effectiveMonth: addM(mk(driverStart), 33), amount: 2300, note: "Took on farm trips"),
                ],
                iqama: NumberedPaper(number: "2451 8890 12", expiry: add(today, 21)),
                passport: NumberedPaper(number: "BX0912734", expiry: add(today, 410)),
                contract: Contract(
                    start: add(driverStart, 730), end: add(driverStart, 1459),
                    extensions: [ContractExtension(id: "ext-d1", newEnd: add(today, 132), addedOn: add(today, -230), note: "Extended one year")]
                ),
                hue: 0
            ),
            Staff(
                id: "staff-nanny", name: "Maria Santos", role: .nanny, nationality: "Philippines", phone: "055 987 6543",
                startDate: nannyStart, status: .active, propertyIds: ["prop-home"], mainPropertyId: "prop-home",
                salaryLevels: [
                    SalaryLevel(id: "sl-n1", effectiveMonth: mk(nannyStart), amount: 2000),
                    SalaryLevel(id: "sl-n2", effectiveMonth: addM(mk(nannyStart), 12), amount: 2200),
                    SalaryLevel(id: "sl-n3", effectiveMonth: addM(mk(nannyStart), 24), amount: 2500, note: "Second child"),
                ],
                iqama: NumberedPaper(number: "2398 1102 77", expiry: add(today, 140)),
                passport: NumberedPaper(number: "P4471209B", expiry: add(today, 74)),
                contract: Contract(
                    start: nannyStart, end: add(nannyStart, 729),
                    extensions: [ContractExtension(id: "ext-n1", newEnd: add(today, 640), addedOn: add(today, -95))]
                ),
                hue: 3
            ),
            Staff(
                id: "staff-cook", name: "Lakshmi Perera", role: .cook, nationality: "Sri Lanka", phone: "053 444 2210",
                startDate: cookStart, status: .active, propertyIds: ["prop-home"], mainPropertyId: "prop-home",
                salaryLevels: [
                    SalaryLevel(id: "sl-c1", effectiveMonth: mk(cookStart), amount: 1700),
                    SalaryLevel(id: "sl-c2", effectiveMonth: addM(mk(cookStart), 13), amount: 1900),
                    SalaryLevel(id: "sl-c3", effectiveMonth: addM(mk(cookStart), 25), amount: 2100),
                    SalaryLevel(id: "sl-c4", effectiveMonth: addM(mk(cookStart), 37), amount: 2300),
                    SalaryLevel(id: "sl-c5", effectiveMonth: addM(mk(cookStart), 49), amount: 2500),
                    SalaryLevel(id: "sl-c6", effectiveMonth: addM(mk(cookStart), 61), amount: 2700, note: "Yearly raise"),
                ],
                iqama: NumberedPaper(number: "2310 5567 40", expiry: add(today, -3)),
                passport: NumberedPaper(number: "N8834521", expiry: add(today, 820)),
                contract: Contract(start: add(today, -685), end: add(today, 45), extensions: []),
                hue: 1
            ),
            Staff(
                id: "staff-farm", name: "Abdul Kareem", role: .farmWorker, nationality: "Pakistan", phone: "058 300 7781",
                startDate: farmStart, status: .active, propertyIds: ["prop-farm"], mainPropertyId: "prop-farm",
                salaryLevels: [
                    SalaryLevel(id: "sl-f1", effectiveMonth: mk(farmStart), amount: 1500),
                    SalaryLevel(id: "sl-f2", effectiveMonth: addM(mk(farmStart), 13), amount: 1650),
                ],
                iqama: NumberedPaper(number: "2477 0031 85", expiry: add(today, 300)),
                passport: NumberedPaper(number: "AK5510293", expiry: add(today, 900)),
                contract: Contract(
                    start: farmStart, end: add(farmStart, 729),
                    extensions: [ContractExtension(id: "ext-f1", newEnd: add(farmStart, 1459), addedOn: add(today, -40))]
                ),
                hue: 2
            ),
        ]

        data.loans = [
            Loan(id: "loan-d1", staffId: "staff-driver", date: "\(addM(thisMonth, -5))-15", amount: 3000, installment: 500,
                 startMonth: addM(thisMonth, -4), reason: "Family emergency at home"),
        ]

        data.deductions = [
            Deduction(id: "ded-n1", staffId: "staff-nanny", month: addM(thisMonth, -1), amount: 160, reason: "2 days unpaid leave"),
        ]

        data.benefits = [
            Benefit(id: "ben-d1", staffId: "staff-driver", date: "\(addM(thisMonth, -16))-03", type: .ticket, amount: 2450, note: "Dhaka return ticket"),
            Benefit(id: "ben-d2", staffId: "staff-driver", date: "\(addM(thisMonth, -10))-12", type: .insurance, amount: 1200),
            Benefit(id: "ben-d3", staffId: "staff-driver", date: "\(addM(thisMonth, -8))-21", type: .medical, amount: 380, note: "Dental"),
            Benefit(id: "ben-d4", staffId: "staff-driver", date: "\(addM(thisMonth, -11))-02", type: .iqama, amount: 650),
            Benefit(id: "ben-n1", staffId: "staff-nanny", date: "\(addM(thisMonth, -11))-18", type: .ticket, amount: 2900, note: "Manila return ticket"),
            Benefit(id: "ben-n2", staffId: "staff-nanny", date: "\(addM(thisMonth, -9))-05", type: .insurance, amount: 1200),
            Benefit(id: "ben-c1", staffId: "staff-cook", date: "\(addM(thisMonth, -6))-09", type: .visa, amount: 200, note: "Vacation to Colombo"),
            Benefit(id: "ben-c2", staffId: "staff-cook", date: "\(addM(thisMonth, -6))-09", type: .ticket, amount: 2100),
            Benefit(id: "ben-f1", staffId: "staff-farm", date: "\(addM(thisMonth, -3))-27", type: .medical, amount: 540, note: "Clinic visit"),
        ]

        data.documents = data.staff.enumerated().flatMap { (i, s) -> [StaffDocument] in
            [
                StaffDocument(id: "doc-\(s.id)-p", ownerType: .staff, ownerId: s.id, name: "Passport", type: .passport,
                              addedOn: s.startDate, expiry: s.passport?.expiry, pages: 2),
                StaffDocument(id: "doc-\(s.id)-i", ownerType: .staff, ownerId: s.id, name: "Iqama", type: .iqama,
                              addedOn: add(today, -120 - i * 30), expiry: s.iqama?.expiry, pages: 2),
                StaffDocument(id: "doc-\(s.id)-c", ownerType: .staff, ownerId: s.id, name: "Employment contract", type: .contract,
                              addedOn: s.contract?.start ?? s.startDate, pages: 3),
            ]
        }

        // Salary payments: every month up to last month is paid. This month is paid only for the nanny.
        for s in data.staff {
            for m in Dates.monthRange(mk(s.startDate), thisMonth) {
                if m == thisMonth && s.id != "staff-nanny" { continue }
                let b = Payroll.monthBreakdown(s, m, deductions: data.deductions, loans: data.loans)
                let paidOn = m == thisMonth ? add(today, -1) : add(Dates.lastDayOfMonth(m), -1)
                data.payments.append(SalaryPayment(
                    id: "pay-\(s.id)-\(m)", staffId: s.id, month: m, amount: b.net, paidOn: paidOn,
                    method: s.role == .farmWorker ? .cash : .bank
                ))
            }
        }

        addOtherFeatures(to: &data, today: today)
        addMoreSamples(to: &data, today: today)
        return data
    }
}
