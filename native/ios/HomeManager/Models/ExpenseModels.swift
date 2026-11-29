import Foundation

/* ========== Expenses (types.ts) ========== */

/// `Category` in types.ts (renamed in Swift to avoid clashing with ObjectiveC's `Category`).
struct ExpenseCategory: RecordModel {
    var id: String
    var name: String
    var nameAr: String?
    /// Icon name from the shared icon set (see `AppIcon.symbol(for:)`).
    var icon: String
    var builtIn: Bool?

    static let collection = CollectionKey.categories
    static var keyPath: WritableKeyPath<AppData, [ExpenseCategory]> { \.categories }
}

/// `Store` in types.ts: a shop or supplier (renamed to avoid confusion with the app's data store).
struct Shop: RecordModel {
    var id: String
    var name: String
    /// Icon name from the shared icon set, used when there is no logo.
    var icon: String
    /// Hex color for the store tile, e.g. "#2C9A5A".
    var color: String
    var defaultCategoryId: String?
    var vatNumber: String?
    /// Other spellings that should match this store (from receipts or typing).
    var aliases: [String]?

    static let collection = CollectionKey.stores
    static var keyPath: WritableKeyPath<AppData, [Shop]> { \.stores }
}

enum ExpenseMethod: String, LenientStringEnum {
    case cash, mada, credit, applePay, bank, staffCash
    static let fallback = ExpenseMethod.cash
    /// The order the web app shows them in.
    static let ordered: [ExpenseMethod] = [.mada, .credit, .applePay, .cash, .bank, .staffCash]
}

enum ExpenseStatus: String, LenientStringEnum {
    case approved, pending, rejected
    static let fallback = ExpenseStatus.pending
}

enum ExpenseSource: String, LenientStringEnum {
    case manual, qr, photo, bill, subscription
    static let fallback = ExpenseSource.manual
}

struct ReceiptQR: Codable, Sendable, Equatable, Hashable {
    var seller: String
    var vatNumber: String
    var timestamp: String
    var total: Double
    var vat: Double
}

struct ExpenseReceipt: Codable, Sendable, Equatable, Hashable {
    var fileName: String?
    var path: String?
    var qr: ReceiptQR?
}

struct ExpenseLinks: Codable, Sendable, Equatable, Hashable {
    var assetId: String?
    var staffId: String?
    var room: String?
    var projectId: String?
    var billStatementId: String?
    var subscriptionId: String?
    var jobId: String?
}

struct Expense: RecordModel {
    var id: String
    var date: ISODate
    var amount: Double
    var vat: Double?
    var storeId: String?
    var categoryId: String
    var propertyId: String
    var method: ExpenseMethod
    /// Who paid: a household member's name, or the staff member when paidByStaffId is set.
    var paidByName: String
    var paidByStaffId: String?
    var note: String?
    /// Text as typed before auto-correct.
    var noteOriginal: String?
    var status: ExpenseStatus
    var source: ExpenseSource
    var receipt: ExpenseReceipt?
    var links: ExpenseLinks?
    var createdBy: String?

    static let collection = CollectionKey.expenses
    static var keyPath: WritableKeyPath<AppData, [Expense]> { \.expenses }
}

enum BillKind: String, LenientStringEnum {
    case electricity, water, internet, mobile, gas, rent, other
    static let fallback = BillKind.other
}

/// A recurring bill account, such as the electricity account of a property.
struct Bill: RecordModel {
    var id: String
    var kind: BillKind
    var name: String
    var propertyId: String
    var provider: String?
    var accountNumber: String?
    var dueDay: Int?

    static let collection = CollectionKey.bills
    static var keyPath: WritableKeyPath<AppData, [Bill]> { \.bills }
}

/// One month's bill. Paying it creates an Expense linked back to it.
struct BillStatement: RecordModel {
    var id: String
    var billId: String
    var month: MonthKey
    var amount: Double
    var dueDate: ISODate
    var paidOn: ISODate?
    var expenseId: String?

    static let collection = CollectionKey.billStatements
    static var keyPath: WritableKeyPath<AppData, [BillStatement]> { \.billStatements }
}

enum SubscriptionCycle: String, LenientStringEnum {
    case monthly, yearly
    static let fallback = SubscriptionCycle.monthly
}

/// `Subscription` in types.ts (renamed to avoid clashing with Combine's `Subscription`).
struct SubscriptionItem: RecordModel {
    var id: String
    var name: String
    var amount: Double
    var cycle: SubscriptionCycle
    var nextRenewal: ISODate
    var categoryId: String
    var method: ExpenseMethod
    var active: Bool
    var storeId: String?

    static let collection = CollectionKey.subscriptions
    static var keyPath: WritableKeyPath<AppData, [SubscriptionItem]> { \.subscriptions }
}

struct Budget: RecordModel {
    var id: String
    var categoryId: String
    var monthlyLimit: Double

    static let collection = CollectionKey.budgets
    static var keyPath: WritableKeyPath<AppData, [Budget]> { \.budgets }
}

enum CashKind: String, LenientStringEnum {
    case topup, expense, `return`
    static let fallback = CashKind.expense
}

/// Cash given to a staff member and spent by them. Top-ups are positive, spending negative.
struct CashTransaction: RecordModel {
    var id: String
    var staffId: String
    var date: ISODate
    var amount: Double
    var kind: CashKind
    var expenseId: String?
    var note: String?

    static let collection = CollectionKey.cash
    static var keyPath: WritableKeyPath<AppData, [CashTransaction]> { \.cash }
}
