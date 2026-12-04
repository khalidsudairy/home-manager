import Foundation

/// Every collection in memory, decoded for the UI. Mirrors `AllData` in types.ts.
/// The raw JSON of each record lives in SwiftData (`RecordEntity`), so unknown fields survive.
struct AppData: Sendable, Equatable {
    var properties: [Property] = []
    var staff: [Staff] = []
    var payments: [SalaryPayment] = []
    var deductions: [Deduction] = []
    var loans: [Loan] = []
    var benefits: [Benefit] = []
    var documents: [StaffDocument] = []
    var leaves: [Leave] = []
    var clearances: [Clearance] = []
    var tasks: [StaffTask] = []
    var taskCompletions: [TaskCompletion] = []
    var categories: [ExpenseCategory] = []
    var stores: [Shop] = []
    var expenses: [Expense] = []
    var bills: [Bill] = []
    var billStatements: [BillStatement] = []
    var subscriptions: [SubscriptionItem] = []
    var budgets: [Budget] = []
    var cash: [CashTransaction] = []
    var assets: [Asset] = []
    var assetCosts: [AssetCost] = []
    var vehicleEvents: [VehicleEvent] = []
    var jobs: [MaintenanceJob] = []
    var jobLogs: [MaintenanceLog] = []
    var reports: [ProblemReport] = []
    var providers: [Provider] = []
    var projects: [Project] = []
    var inventory: [InventoryItem] = []
    var shopping: [ShoppingItem] = []
    var stockChecks: [StockCheck] = []

    /// Decodes `object` as the model of `collection` and puts it in place. Throws if it doesn't decode.
    mutating func apply(_ object: JSONObject, collection: CollectionKey) throws {
        try apply(object, as: collection.modelType)
    }

    private mutating func apply<T: RecordModel>(_ object: JSONObject, as type: T.Type) throws {
        let model = try JSONCoding.decode(T.self, from: object)
        self[keyPath: T.keyPath].upsert(model)
    }

    /// Decodes stored JSON bytes straight into the model (used when loading SwiftData rows).
    mutating func apply(json: Data, collection: CollectionKey) throws {
        try apply(json: json, as: collection.modelType)
    }

    private mutating func apply<T: RecordModel>(json: Data, as type: T.Type) throws {
        let model = try JSONDecoder().decode(T.self, from: json)
        self[keyPath: T.keyPath].upsert(model)
    }

    mutating func remove(id: String, collection: CollectionKey) {
        remove(id: id, as: collection.modelType)
    }

    private mutating func remove<T: RecordModel>(id: String, as type: T.Type) {
        self[keyPath: T.keyPath].remove(id: id)
    }

    /// Every record as (collection, id, JSON). Used to write the sample household into storage.
    func allRecords() throws -> [(CollectionKey, String, JSONObject)] {
        var out: [(CollectionKey, String, JSONObject)] = []
        for key in CollectionKey.allCases {
            out += try records(of: key.modelType).map { (key, $0.0, $0.1) }
        }
        return out
    }

    private func records<T: RecordModel>(of type: T.Type) throws -> [(String, JSONObject)] {
        try self[keyPath: T.keyPath].map { ($0.id, try JSONCoding.object(from: $0)) }
    }

    var staffData: StaffData {
        StaffData(staff: staff, payments: payments, deductions: deductions, loans: loans, benefits: benefits, documents: documents)
    }
}

/// The household-staff slice used by payroll logic (`StaffData` in types.ts).
struct StaffData: Sendable, Equatable {
    var staff: [Staff]
    var payments: [SalaryPayment]
    var deductions: [Deduction]
    var loans: [Loan]
    var benefits: [Benefit]
    var documents: [StaffDocument]
}
