import Foundation
import Testing
@testable import HomeManager

@Suite("JSON contract (types.ts / DATA_MODEL.md)")
struct CodableTests {
    private func object(_ json: String) throws -> JSONObject {
        try JSONCoding.object(fromJSON: Data(json.utf8))
    }

    @Test func staffDecodesFromWebJSON() throws {
        let raw = try object("""
        {"id":"staff-driver","name":"Rahim Uddin","role":"driver","nationality":"Bangladesh","phone":"050 123 4567",
         "startDate":"2022-04-10","status":"active","propertyIds":["prop-home","prop-farm"],"mainPropertyId":"prop-home",
         "salaryLevels":[{"id":"sl-d1","effectiveMonth":"2022-04","amount":1800},{"id":"sl-d2","effectiveMonth":"2023-06","amount":2000,"note":"After first year"}],
         "iqama":{"number":"2451 8890 12","expiry":"2026-12-20"},
         "contract":{"start":"2024-04-09","end":"2026-04-08","extensions":[{"id":"ext-d1","newEnd":"2027-04-10","addedOn":"2026-04-13"}]},
         "hue":0}
        """)
        let staff = try JSONCoding.decode(Staff.self, from: raw)
        #expect(staff.role == .driver)
        #expect(staff.salaryLevels.count == 2)
        #expect(staff.salaryLevels[1].note == "After first year")
        #expect(staff.passport == nil)
        #expect(staff.contract?.extensions.first?.newEnd == "2027-04-10")
        #expect(Payroll.contractEnd(staff) == "2027-04-10")
    }

    @Test func encodingUsesCamelCaseAndOmitsMissingOptionals() throws {
        let payment = SalaryPayment(id: "pay-1", staffId: "s1", month: "2026-11", amount: 2300, paidOn: "2026-11-28", method: .bank)
        let json = String(decoding: try JSONCoding.encoder().encode(JSONValue.object(try JSONCoding.object(from: payment))), as: UTF8.self)
        #expect(json == #"{"amount":2300,"id":"pay-1","method":"bank","month":"2026-11","paidOn":"2026-11-28","staffId":"s1"}"#)

        let loan = Loan(id: "L", staffId: "s1", date: "2026-11-01", amount: 3000, installment: 500, startMonth: "2026-12")
        let loanJSON = try JSONCoding.object(from: loan)
        #expect(loanJSON["reason"] == nil)
    }

    @Test func fractionalAmountsStayFractional() throws {
        let value = JSONValue.number(412.75)
        let text = String(decoding: try JSONEncoder().encode(value), as: UTF8.self)
        #expect(text == "412.75")
        #expect(String(decoding: try JSONEncoder().encode(JSONValue.number(2300)), as: UTF8.self) == "2300")
    }

    @Test func unknownFieldsSurviveAnEdit() throws {
        let raw = try object("""
        {"id":"exp-1","date":"2026-11-20","amount":100,"categoryId":"cat-groceries","propertyId":"prop-home","method":"mada",
         "paidByName":"Admin","status":"approved","source":"manual","futureField":{"a":1},"links":{"assetId":"asset-car","futureLink":"x"}}
        """)
        var expense = try JSONCoding.decode(Expense.self, from: raw)
        expense.amount = 120
        let saved = try UnknownFields.encode(expense, over: raw)
        #expect(saved["amount"] == .number(120))
        #expect(saved["futureField"] == .object(["a": .number(1)]))
        #expect(saved["links"]?.objectValue?["futureLink"] == .string("x"))
        #expect(saved["links"]?.objectValue?["assetId"] == .string("asset-car"))
    }

    @Test func clearedOptionalObjectStaysCleared() throws {
        let raw = try object("""
        {"id":"s1","name":"A","role":"cook","nationality":"X","startDate":"2026-01-01","status":"active","propertyIds":["p"],
         "mainPropertyId":"p","salaryLevels":[],"hue":1,"iqama":{"number":"1","expiry":"2027-01-01","issuedBy":"newer app"}}
        """)
        var staff = try JSONCoding.decode(Staff.self, from: raw)
        staff.iqama = nil
        let saved = try UnknownFields.encode(staff, over: raw)
        #expect(saved["iqama"] == nil)
        // And it still decodes.
        #expect(try JSONCoding.decode(Staff.self, from: saved).iqama == nil)
    }

    @Test func unknownEnumValuesFallBack() throws {
        let raw = try object("""
        {"id":"a1","propertyId":"p","type":"drone","name":"Drone","status":"lost","hue":2}
        """)
        let asset = try JSONCoding.decode(Asset.self, from: raw)
        #expect(asset.type == .other)
        #expect(asset.status == .working)
    }

    @Test func unknownEnumValueSurvivesAnUnrelatedEdit() throws {
        let raw = try object("""
        {"id":"a1","propertyId":"p","type":"drone","name":"Drone","status":"working","hue":2}
        """)
        var asset = try JSONCoding.decode(Asset.self, from: raw)
        asset.name = "Big drone"
        let saved = try UnknownFields.encode(asset, over: raw)
        #expect(saved["name"] == .string("Big drone"))
        #expect(saved["type"] == .string("drone"))
    }

    @Test func legacyStaffDocumentsUseStaffId() throws {
        let raw = try object("""
        {"id":"doc-1","staffId":"staff-cook","name":"Passport","type":"passport","addedOn":"2021-02-15","pages":2}
        """)
        let doc = try JSONCoding.decode(StaffDocument.self, from: raw)
        #expect(doc.ownerType == .staff)
        #expect(doc.ownerId == "staff-cook")
        let saved = try UnknownFields.encode(doc, over: raw)
        #expect(saved["ownerId"] == .string("staff-cook"))
        #expect(saved["staffId"] == .string("staff-cook"))
    }

    @Test func staffTaskKindIsOptional() throws {
        let plain = try JSONCoding.decode(StaffTask.self, from: try object("""
        {"id":"t1","staffId":"s1","propertyId":"p","title":"Water plants","repeat":"daily","active":true}
        """))
        #expect(plain.kind == nil)
        #expect(plain.repeat == .daily)
        let check = try JSONCoding.decode(StaffTask.self, from: try object("""
        {"id":"t2","staffId":"s1","propertyId":"p","title":"Stock check","repeat":"weekly","weekdays":[4],"active":true,"kind":"stockCheck"}
        """))
        #expect(check.kind == .stockCheck)
        #expect(check.weekdays == [4])
    }

    @Test func everyCollectionNameMatchesTheContract() {
        let expected: Set<String> = [
            "properties", "staff", "salary_payments", "deductions", "loans", "benefits", "documents", "leaves", "clearances",
            "staff_tasks", "task_completions", "categories", "stores", "expenses", "bills", "bill_statements", "subscriptions",
            "budgets", "cash_transactions", "assets", "asset_costs", "vehicle_events", "maintenance_jobs", "maintenance_logs",
            "problem_reports", "providers", "projects", "inventory_items", "shopping_items", "stock_checks",
        ]
        #expect(Set(CollectionKey.allCases.map(\.rawValue)) == expected)
    }

    @Test func sampleDataRoundTripsThroughJSON() throws {
        let sample = Seed.build(today: "2026-11-29")
        var decoded = AppData()
        for (collection, _, object) in try sample.allRecords() {
            try decoded.apply(object, collection: collection)
        }
        #expect(decoded == sample)
    }
}

@Suite("Amounts and text")
struct AmountTests {
    @Test func parsesTypedAmounts() {
        #expect(Amounts.parse("2,500") == 2500)
        #expect(Amounts.parse(" 87.25 ") == 87.25)
        #expect(Amounts.parse("٢٥٠٠") == 2500)
        #expect(Amounts.parse("١٢٫٥") == 12.5)
        #expect(Amounts.parse("abc") == nil)
        #expect(Amounts.parse("") == nil)
        #expect(Amounts.parse("1.2.3") == nil)
        #expect(Amounts.positive("0") == nil)
        #expect(Amounts.editable(2300) == "2300")
        #expect(Amounts.editable(87.5) == "87.5")
    }

    @Test func arabicPluralCategories() {
        #expect(L.pluralCategory(.ar, 1) == "one")
        #expect(L.pluralCategory(.ar, 2) == "two")
        #expect(L.pluralCategory(.ar, 3) == "few")
        #expect(L.pluralCategory(.ar, 10) == "few")
        #expect(L.pluralCategory(.ar, 11) == "many")
        #expect(L.pluralCategory(.ar, 99) == "many")
        #expect(L.pluralCategory(.ar, 100) == "other")
        #expect(L.pluralCategory(.ar, 0) == "other")
        #expect(L.pluralCategory(.en, 1) == "one")
        #expect(L.pluralCategory(.en, 2) == "other")
    }

    @Test func fillsPlaceholders() {
        #expect(L.fill("{paid} of {total}", ["paid": "3", "total": "4"]) == "3 of 4")
        #expect(L.fill("No vars", [:]) == "No vars")
    }

    @Test func idsHaveTheContractShape() {
        let id = IDs.new("pay")
        let parts = id.split(separator: "-")
        #expect(parts.count == 3)
        #expect(parts[0] == "pay")
        #expect(parts[2].count == 6)
    }
}
