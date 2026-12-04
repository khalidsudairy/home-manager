import Foundation

/// Every object stored in Supabase `records`. One collection per type (docs/DATA_MODEL.md).
protocol RecordModel: Codable, Sendable, Identifiable, Equatable where ID == String {
    static var collection: CollectionKey { get }
    /// Where the objects of this type live in `AppData`.
    static var keyPath: WritableKeyPath<AppData, [Self]> { get }
}

/// The `collection` column of `records`. Raw values are exactly the names in types.ts `COLLECTIONS`.
enum CollectionKey: String, CaseIterable, Codable, Sendable {
    case properties
    case staff
    case payments = "salary_payments"
    case deductions
    case loans
    case benefits
    case documents
    case leaves
    case clearances
    case tasks = "staff_tasks"
    case taskCompletions = "task_completions"
    case categories
    case stores
    case expenses
    case bills
    case billStatements = "bill_statements"
    case subscriptions
    case budgets
    case cash = "cash_transactions"
    case assets
    case assetCosts = "asset_costs"
    case vehicleEvents = "vehicle_events"
    case jobs = "maintenance_jobs"
    case jobLogs = "maintenance_logs"
    case reports = "problem_reports"
    case providers
    case projects
    case inventory = "inventory_items"
    case shopping = "shopping_items"
    case stockChecks = "stock_checks"

    var modelType: any RecordModel.Type {
        switch self {
        case .properties: Property.self
        case .staff: Staff.self
        case .payments: SalaryPayment.self
        case .deductions: Deduction.self
        case .loans: Loan.self
        case .benefits: Benefit.self
        case .documents: StaffDocument.self
        case .leaves: Leave.self
        case .clearances: Clearance.self
        case .tasks: StaffTask.self
        case .taskCompletions: TaskCompletion.self
        case .categories: ExpenseCategory.self
        case .stores: Shop.self
        case .expenses: Expense.self
        case .bills: Bill.self
        case .billStatements: BillStatement.self
        case .subscriptions: SubscriptionItem.self
        case .budgets: Budget.self
        case .cash: CashTransaction.self
        case .assets: Asset.self
        case .assetCosts: AssetCost.self
        case .vehicleEvents: VehicleEvent.self
        case .jobs: MaintenanceJob.self
        case .jobLogs: MaintenanceLog.self
        case .reports: ProblemReport.self
        case .providers: Provider.self
        case .projects: Project.self
        case .inventory: InventoryItem.self
        case .shopping: ShoppingItem.self
        case .stockChecks: StockCheck.self
        }
    }
}

/// String enums that decode an unknown value (written by a newer app) as a fallback case
/// instead of failing the whole record.
protocol LenientStringEnum: RawRepresentable, Codable, CaseIterable, Sendable, Hashable where RawValue == String {
    static var fallback: Self { get }
}

extension LenientStringEnum {
    init(from decoder: any Decoder) throws {
        let container = try decoder.singleValueContainer()
        let raw = try container.decode(String.self)
        self = Self(rawValue: raw) ?? Self.fallback
    }

    func encode(to encoder: any Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(rawValue)
    }
}

extension Array where Element: Identifiable {
    /// Replaces the element with the same id, or appends it.
    mutating func upsert(_ element: Element) {
        if let index = firstIndex(where: { $0.id == element.id }) {
            self[index] = element
        } else {
            append(element)
        }
    }

    mutating func remove(id: Element.ID) {
        removeAll { $0.id == id }
    }
}
