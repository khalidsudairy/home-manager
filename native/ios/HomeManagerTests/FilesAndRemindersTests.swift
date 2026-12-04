import Foundation
import Testing
@testable import HomeManager

@Suite("Photos and files (DATA_MODEL.md › Files)")
struct FilesTests {
    private func object(_ json: String) throws -> JSONObject {
        try JSONCoding.object(fromJSON: Data(json.utf8))
    }

    @Test func dataUrlNeverReachesTheServer() throws {
        let raw = JSONValue.object(try object("""
        {"id":"a1","name":"Fridge","photos":[{"id":"ph1","addedOn":"2026-11-29","dataUrl":"data:image/jpeg;base64,AAAA","mime":"image/jpeg","size":3},
         {"id":"ph2","addedOn":"2026-11-29","path":"h/assets/a1/ph2.jpg"}],"dataUrl":"data:x"}
        """))
        let stripped = DeviceOnlyFields.stripped(raw)
        let json = String(decoding: try JSONCoding.encoder().encode(stripped), as: UTF8.self)
        #expect(!json.contains("dataUrl"))
        #expect(json.contains("h/assets/a1/ph2.jpg"))
        #expect(json.contains("\"mime\":\"image/jpeg\""))
    }

    @Test func photosAndDocumentFilesDecodeFromWebJSON() throws {
        let staff = try JSONCoding.decode(Staff.self, from: try object("""
        {"id":"s1","name":"Lakshmi","role":"cook","nationality":"India","startDate":"2023-01-01","status":"active",
         "propertyIds":["p"],"mainPropertyId":"p","salaryLevels":[],"hue":2,
         "photo":{"path":"h/staff/s1/photo-1.jpg","mime":"image/jpeg","size":120000}}
        """))
        #expect(staff.photo?.path == "h/staff/s1/photo-1.jpg")
        #expect(staff.photo?.hasContent == true)
        #expect(staff.photo?.isImage == true)

        let asset = try JSONCoding.decode(Asset.self, from: try object("""
        {"id":"a1","propertyId":"p","type":"appliance","name":"Fridge","status":"working","hue":1,
         "photos":[{"id":"ph1","addedOn":"2026-11-01","path":"h/assets/a1/ph1.jpg"},{"id":"ph2","addedOn":"2026-11-02","path":"h/assets/a1/ph2.jpg"}]}
        """))
        #expect(asset.photos?.count == 2)
        #expect(asset.cover?.id == "ph1")

        let doc = try JSONCoding.decode(StaffDocument.self, from: try object("""
        {"id":"d1","ownerType":"staff","ownerId":"s1","name":"Passport","type":"passport","addedOn":"2026-11-01",
         "fileName":"passport.pdf","path":"h/staff/s1/d1-passport.pdf","mime":"application/pdf","size":2048,"pages":2}
        """))
        #expect(doc.file.path == "h/staff/s1/d1-passport.pdf")
        #expect(doc.file.isImage == false)
        #expect(doc.size == 2048)
        let back = try JSONCoding.object(from: doc)
        #expect(back["mime"] == .string("application/pdf"))
        #expect(back["dataUrl"] == nil)
    }

    @Test func reportPhotoRoundTrips() throws {
        let report = ProblemReport(id: "r1", propertyId: "p", description: "Leak", reportedByName: "Rahim", date: "2026-11-29",
                                   status: .new, photo: StoredFile(path: "h/receipts/u1/report-r1.jpg", mime: "image/jpeg", size: 10))
        let raw = try JSONCoding.object(from: report)
        let decoded = try JSONCoding.decode(ProblemReport.self, from: raw)
        #expect(decoded.photo?.path == "h/receipts/u1/report-r1.jpg")
    }

    @Test @MainActor func namesAndFoldersMatchTheWeb() {
        #expect(FileService.safeName("Iqama scan (front).pdf") == "Iqama_scan_front_.pdf")
        #expect(FileService.safeName("إقامة.pdf") == "_.pdf")
        #expect(FileService.safeName(String(repeating: "a", count: 100) + ".jpg").count == 80)
        #expect(FileService.documentFolder(ownerType: .staff, ownerId: "s1") == "staff/s1")
        #expect(FileService.documentFolder(ownerType: .asset, ownerId: "a1") == "assets/a1")
        #expect(FileService.documentFolder(ownerType: .project, ownerId: "pr1") == "projects/pr1")
    }

    @Test @MainActor func dataURLsRoundTrip() {
        let data = Data([0xFF, 0xD8, 0xFF, 0x00, 0x10])
        let url = FileService.dataURL(data, mime: "image/jpeg")
        #expect(url.hasPrefix("data:image/jpeg;base64,"))
        #expect(FileService.data(fromDataURL: url) == data)
        #expect(FileService.data(fromDataURL: "https://example.com") == nil)
    }
}

@Suite("Reminder notifications (FEATURES.md › Reminders and notifications)")
struct ReminderPlannerTests {
    /// A Sunday.
    let today: ISODate = "2026-11-29"

    private func data() -> AppData {
        var data = AppData()
        data.staff = [Staff(id: "s1", name: "Test Person", role: .cook, nationality: "Test", startDate: "2026-10-01", status: .active,
                            propertyIds: ["p"], mainPropertyId: "p",
                            salaryLevels: [SalaryLevel(id: "l1", effectiveMonth: "2026-10", amount: 2000)],
                            iqama: NumberedPaper(number: "1", expiry: "2027-01-28"),
                            passport: NumberedPaper(number: "2", expiry: "2026-12-15"),
                            contract: Contract(start: "2025-11-15", end: "2026-11-15"), hue: 0)]
        data.jobs = [MaintenanceJob(id: "j1", propertyId: "p", title: "AC service", kind: .recurring, everyMonths: 6,
                                    nextDue: "2026-12-10", status: .scheduled),
                     MaintenanceJob(id: "j2", propertyId: "p", title: "Fix the gate", kind: .repair, nextDue: "2026-11-20", status: .open)]
        data.assets = [Asset(id: "car", propertyId: "p", type: .vehicle, name: "Land Cruiser", warrantyEnd: "2026-11-01", status: .working,
                             vehicle: VehicleInfo(istimaraExpiry: "2026-11-22", insuranceExpiry: "2026-12-29"), hue: 0)]
        return data
    }

    private func byID(_ data: AppData) -> [String: PlannedReminder] {
        Dictionary(ReminderPlanner.plan(data, today: today).map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
    }

    @Test func remindsOnTheScheduleDays() {
        let plan = byID(data())
        // Iqama in 60 days: 60 (today), 30 and 7 days before.
        #expect(plan["iqama-s1-60"]?.day == today)
        #expect(plan["iqama-s1-30"]?.day == "2026-12-29")
        #expect(plan["iqama-s1-7"]?.day == "2027-01-21")
        #expect(plan["iqama-s1-0"] == nil)
        // Passport in 16 days: its 90, 60 and 30-day reminders have passed; nothing on the day.
        #expect(!plan.keys.contains { $0.hasPrefix("passport-") })
        // Insurance in 30 days: 30 and 7 days before, and on the day.
        #expect(plan["asset-car-insurance-30"]?.day == today)
        #expect(plan["asset-car-insurance-7"]?.day == "2026-12-22")
        #expect(plan["asset-car-insurance-0"]?.day == "2026-12-29")
        // Maintenance: the 14-day reminder has passed, the due day is left.
        #expect(plan["job-j1-0"]?.day == "2026-12-10")
        #expect(plan["job-j1-14"] == nil)
        #expect(plan.values.allSatisfy { $0.day >= today })
    }

    @Test func unpaidSalaryOnThe25thThenThe1st() {
        let plan = byID(data())
        #expect(plan["salary-2026-11-25"] == nil) // passed
        #expect(plan["salary-2026-11-1"]?.day == "2026-12-01")
        #expect(plan["salary-2026-12-25"]?.day == "2026-12-25")
        #expect(plan["salary-2026-12-1"]?.day == "2027-01-01")
        #expect(plan["salary-2026-11-1"]?.weekly == false)
    }

    @Test func overdueItemsGetAWeeklyReminder() {
        let plan = byID(data())
        // Contract ended 14 days ago: weekly on its weekday, so today.
        #expect(plan["contract-s1-weekly"]?.day == today)
        #expect(plan["contract-s1-weekly"]?.weekly == true)
        // Istimara expired 7 days ago: the first weekly one is today.
        #expect(plan["asset-car-istimara-weekly"]?.day == today)
        // Repair due 9 days ago (a Friday): next Friday.
        #expect(plan["job-j2-weekly"]?.day == "2026-12-04")
        // October's salary has been overdue since 1 November: weekly from 8 November, so today.
        #expect(plan["salary-2026-10-weekly"]?.day == today)
        #expect(plan["salary-2026-10-weekly"]?.weekly == true)
        // An ended warranty is history, not something to handle.
        #expect(!plan.keys.contains { $0.hasPrefix("asset-car-warranty") })
        // Nothing that isn't overdue repeats.
        #expect(plan.values.filter(\.weekly).count == 4)
    }

    @Test func weeklyRemindersFallOnTheSameWeekday() {
        #expect(ReminderPlanner.nextWeekly(after: "2026-11-28", today: today) == "2026-12-05") // 1 day overdue
        #expect(ReminderPlanner.nextWeekly(after: "2026-11-22", today: today) == today)        // 7 days
        #expect(ReminderPlanner.nextWeekly(after: "2026-11-21", today: today) == "2026-12-05") // 8 days
        #expect(ReminderPlanner.nextWeekly(after: "2026-11-15", today: today) == today)        // 14 days
    }

    @Test func handledItemsStopReminding() {
        var data = self.data()
        data.payments = [SalaryPayment(id: "pay", staffId: "s1", month: "2026-10", amount: 2000, paidOn: "2026-11-29", method: .bank)]
        data.jobs[1].status = .done
        data.staff[0].contract = Contract(start: "2025-11-15", end: "2026-11-15",
                                          extensions: [ContractExtension(id: "x", newEnd: "2027-11-15", addedOn: "2026-11-29")])
        let plan = byID(data)
        #expect(plan["salary-2026-10-weekly"] == nil)
        #expect(plan["job-j2-weekly"] == nil)
        #expect(plan["contract-s1-weekly"] == nil)
        data.staff[0].status = .left
        let afterLeaving = byID(data)
        #expect(!afterLeaving.keys.contains { $0.hasPrefix("iqama-") || $0.hasPrefix("salary-") })
    }

    @Test func keepsTheNearestWithinTheLimit() {
        let plan = ReminderPlanner.plan(data(), today: today, limit: 3)
        #expect(plan.count == 3)
        #expect(plan.allSatisfy { $0.day == today })
        #expect(ReminderPlanner.limit < 64)
    }

    @Test func sampleDataPlansWithoutDuplicates() {
        let plan = ReminderPlanner.plan(Seed.build(today: today), today: today)
        #expect(plan.count <= ReminderPlanner.limit)
        #expect(Set(plan.map(\.id)).count == plan.count)
        #expect(plan.map(\.day) == plan.map(\.day).sorted())
        #expect(plan.filter(\.weekly).allSatisfy { Dates.daysBetween(today, $0.day) < 7 })
    }
}

@Suite("Auto-correct and shopping (autocorrect.ts, shopping.tsx, inventory.ts)")
@MainActor
struct AutocorrectAndShoppingTests {
    private func makeStore() -> HouseholdStore {
        let store = HouseholdStore(container: LocalDatabase.makeContainer(inMemory: true))
        store.wipeLocalData()
        store.useHousehold("test-shopping", seedSample: false)
        return store
    }

    private func person(_ id: String, role: StaffRole, properties: [String] = ["p"]) -> Staff {
        Staff(id: id, name: id.capitalized, role: role, nationality: "Test", startDate: "2024-01-01", status: .active,
              propertyIds: properties, mainPropertyId: properties.first ?? "p", salaryLevels: [], hue: 0)
    }

    @Test func matchesKnownNamesOnTheDevice() {
        #expect(AutocorrectService.localMatch("tomatos", known: ["Tomatoes", "Milk"]) == Corrected(text: "Tomatoes", original: "tomatos", matchedName: "Tomatoes"))
        #expect(AutocorrectService.localMatch(" Milk ", known: ["Milk"]) == Corrected(text: "Milk"))
        #expect(AutocorrectService.localMatch("dish soap", known: ["Tomatoes"]) == nil)
        #expect(AutocorrectService.localMatch("  ", known: []) == Corrected(text: ""))
    }

    @Test func readsTheServerAnswerLikeTheWeb() {
        #expect(AutocorrectService.result(typed: "tomatos", text: "tomatoes", matched: nil) == Corrected(text: "tomatoes", original: "tomatos"))
        #expect(AutocorrectService.result(typed: "tomatos", text: "tomatoes", matched: "Tomatoes")
            == Corrected(text: "Tomatoes", original: "tomatos", matchedName: "Tomatoes"))
        #expect(AutocorrectService.result(typed: "milk", text: "milk", matched: nil) == Corrected(text: "milk"))
        #expect(AutocorrectService.result(typed: "milk", text: "", matched: "") == Corrected(text: "milk"))
    }

    @Test func addsToTheListOnceAndLinksStock() {
        let store = makeStore()
        store.save(InventoryItem(id: "inv1", propertyId: "p", name: "Tomatoes", quantity: 0, lowAt: 1))
        guard case .added(let item) = store.addShoppingItem(name: "Tomatoes", original: "tomatos", quantity: " 2 kg ", propertyId: "p", addedBy: "Admin") else {
            Issue.record("expected an added item")
            return
        }
        #expect(item.inventoryItemId == "inv1")
        #expect(item.quantity == "2 kg")
        #expect(item.nameOriginal == "tomatos")
        #expect(store.addShoppingItem(name: "tomatoes", original: nil, quantity: nil, propertyId: "p", addedBy: "Admin") == .alreadyListed(item))
        #expect(store.knownShoppingNames(propertyId: "p") == ["Tomatoes", "Tomatoes"])
    }

    @Test func goingShoppingAsksTheStockChecker() {
        let store = makeStore()
        store.save(person("driver", role: .driver))
        store.save(person("cook", role: .cook))
        store.save(person("nanny", role: .nanny))
        // Nobody has a stock-check task: the cook is asked.
        #expect(store.requestStockCheck(propertyId: "p", title: "Check", today: "2026-11-29")?.id == "cook")
        #expect(store.data.tasks.count == 1)
        #expect(store.data.tasks.first?.kind == .stockCheck)
        #expect(store.data.tasks.first?.dueDate == "2026-11-29")
        // Asking again the same day doesn't add a second task.
        store.requestStockCheck(propertyId: "p", title: "Check", today: "2026-11-29")
        #expect(store.data.tasks.count == 1)
        // Someone with a stock-check task at the property comes first. (The cook's one-off task
        // from above would count too, as on the web, so it's removed first.)
        for task in store.data.tasks { store.delete(task) }
        store.save(StaffTask(id: "t-n", staffId: "nanny", propertyId: "p", title: "Pantry", repeat: .daily, kind: .stockCheck, active: true))
        #expect(store.requestStockCheck(propertyId: "p", title: "Check", today: "2026-11-30")?.id == "nanny")
        // Nobody works at the farm.
        #expect(store.requestStockCheck(propertyId: "farm", title: "Check") == nil)
    }
}

@Suite("Nationalities (port of src/lib/nationalities.ts)")
struct NationalitiesTests {
    // Same cases as the `nationalities` tests in src/lib/__tests__/features.test.ts.
    @Test func readsANationalityTypedInEnglishOrArabic() {
        #expect(Nationalities.adjective("Philippines", lang: .en) == "Filipino")
        #expect(Nationalities.adjective("Philippines", lang: .ar) == "الفلبينية")
        #expect(Nationalities.adjective(" filipina ", lang: .ar) == "الفلبينية")
        #expect(Nationalities.adjective("فلبينية", lang: .en) == "Filipino")
        #expect(Nationalities.adjective("اندونيسيا", lang: .en) == "Indonesian")
        #expect(Nationalities.label("Sri Lankan", lang: .ar) == "سريلانكا")
        #expect(Nationalities.label("الهند", lang: .en) == "India")
    }

    @Test func keepsAnythingItDoesNotKnowAsTyped() {
        #expect(Nationalities.adjective("Atlantis", lang: .ar) == "Atlantis")
        #expect(Nationalities.label("", lang: .ar) == "")
    }

    @Test func normalizesArabicSpellings() {
        #expect(Nationalities.normalize("  إندونيسيّة  ") == "اندونيسية")
        #expect(Nationalities.normalize("Sri   Lanka") == "sri lanka")
        #expect(Nationalities.adjective("فلبيني", lang: .en) == "Filipino")
        #expect(Nationalities.label("KSA", lang: .ar) == "المملكة العربية السعودية")
    }
}

@Suite("Household name in English and Arabic")
@MainActor
struct HouseholdNameTests {
    @Test func showsTheArabicNameInArabic() {
        #expect(HouseholdName.display(name: "Al Noor Home", nameAr: "بيت النور", lang: .ar) == "بيت النور")
        #expect(HouseholdName.display(name: "Al Noor Home", nameAr: "بيت النور", lang: .en) == "Al Noor Home")
        #expect(HouseholdName.display(name: "Al Noor Home", nameAr: "", lang: .ar) == "Al Noor Home")
        #expect(HouseholdName.display(name: "", nameAr: "", lang: .ar) == "منزلنا")
        #expect(HouseholdName.display(name: "", nameAr: "", lang: .en) == "Our Home")
    }

    @Test func letterFallsBackToTheNameThenOurHome() {
        #expect(HouseholdName.letter(name: "Al Noor Home", nameAr: "بيت النور") == HouseholdName.Letter(en: "Al Noor Home", ar: "بيت النور"))
        #expect(HouseholdName.letter(name: "Al Noor Home", nameAr: "") == HouseholdName.Letter(en: "Al Noor Home", ar: "Al Noor Home"))
        #expect(HouseholdName.letter(name: "", nameAr: "") == HouseholdName.Letter(en: "Our Home", ar: "منزلنا"))
    }

    @Test func clearanceLetterUsesNationalityAdjectivesAndBothNames() {
        let person = Staff(id: "s1", name: "Maria Santos", role: .nanny, nationality: "Philippines", startDate: "2023-01-01", status: .active,
                           propertyIds: ["p"], mainPropertyId: "p", salaryLevels: [], hue: 0)
        let text = ClearanceLetter.text(person, household: HouseholdName.Letter(en: "Al Noor Home", ar: "بيت النور"), lastDay: "2026-11-29")
        #expect(text.en.contains("of Filipino nationality"))
        #expect(text.en.contains("worked for Al Noor Home as a"))
        #expect(text.ar.contains("الجنسية الفلبينية،"))
        #expect(text.ar.contains("لدى بيت النور بمهنة"))

        var other = person
        other.nationality = "Atlantis"
        #expect(ClearanceLetter.text(other, household: HouseholdName.letter(name: "", nameAr: ""), lastDay: "2026-11-29").ar.contains("الجنسية Atlantis،"))
    }
}
