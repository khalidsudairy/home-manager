import Foundation

// Mirrors src/data/types.ts. Field names are the JSON keys (camelCase). Dates are
// 'YYYY-MM-DD' strings (ISODate), months 'YYYY-MM' (MonthKey), money is SAR as a number.

/* ========== Files ========== */

/// A stored file or photo (`StoredFile` in types.ts). With an account connected the file lives in
/// Supabase storage at `path` (bucket `household-files`); in sample-data mode a small copy is kept
/// on the device as `dataUrl`, which is never pushed to the server.
struct StoredFile: Codable, Sendable, Equatable, Hashable {
    var path: String?
    var dataUrl: String?
    var mime: String?
    var size: Double?

    var hasContent: Bool { (path?.isEmpty == false) || (dataUrl?.isEmpty == false) }
    var isImage: Bool { (mime ?? "").hasPrefix("image/") }
}

/* ========== Properties ========== */

enum PropertyKind: String, LenientStringEnum {
    case home, farm, apartment, restHouse, other
    static let fallback = PropertyKind.other
}

struct Property: RecordModel {
    var id: String
    /// Empty means "show the kind in the current language".
    var name: String
    var kind: PropertyKind

    static let collection = CollectionKey.properties
    static var keyPath: WritableKeyPath<AppData, [Property]> { \.properties }

    /// The property a new household starts with, the same on every app (`emptyData` in
    /// src/data/seed.ts): id `prop-home`, no name, kind home.
    static let startingHome = Property(id: "prop-home", name: "", kind: .home)
}

/* ========== Household staff ========== */

enum StaffRole: String, LenientStringEnum {
    case driver, cook, nanny, housekeeper, gardener, security, farmWorker, other
    static let fallback = StaffRole.other
}

enum StaffStatus: String, LenientStringEnum {
    case active, left
    static let fallback = StaffStatus.active
}

/// One entry per salary level. The first entry is the starting salary; later entries are raises.
struct SalaryLevel: Codable, Sendable, Equatable, Identifiable, Hashable {
    var id: String
    var effectiveMonth: MonthKey
    var amount: Double
    var note: String?
}

struct ContractExtension: Codable, Sendable, Equatable, Identifiable, Hashable {
    var id: String
    var newEnd: ISODate
    var addedOn: ISODate
    var note: String?
}

struct NumberedPaper: Codable, Sendable, Equatable, Hashable {
    var number: String
    var expiry: ISODate
}

struct Contract: Codable, Sendable, Equatable, Hashable {
    var start: ISODate
    var end: ISODate
    var extensions: [ContractExtension]

    init(start: ISODate, end: ISODate, extensions: [ContractExtension] = []) {
        self.start = start
        self.end = end
        self.extensions = extensions
    }

    init(from decoder: any Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        start = try c.decode(ISODate.self, forKey: .start)
        end = try c.decode(ISODate.self, forKey: .end)
        extensions = try c.decodeIfPresent([ContractExtension].self, forKey: .extensions) ?? []
    }
}

struct Staff: RecordModel {
    var id: String
    var name: String
    var role: StaffRole
    var nationality: String
    var phone: String?
    var startDate: ISODate
    var status: StaffStatus
    var endDate: ISODate?
    var propertyIds: [String]
    /// All employment costs count toward this property.
    var mainPropertyId: String
    var salaryLevels: [SalaryLevel]
    var iqama: NumberedPaper?
    var passport: NumberedPaper?
    var contract: Contract?
    /// Paid annual leave days per year.
    var leaveAllowanceDays: Double?
    /// "Salary paid up to": salary was paid outside the app up to and including this month, so
    /// those months count as paid (FEATURES.md › Household staff; DATA_MODEL.md).
    var paidThrough: MonthKey?
    /// Profile photo (replaces the initials).
    var photo: StoredFile?
    /// Staff login, if one was created (Supabase auth user id).
    var userId: String?
    var username: String?
    /// Picks the avatar gradient.
    var hue: Int

    static let collection = CollectionKey.staff
    static var keyPath: WritableKeyPath<AppData, [Staff]> { \.staff }
}

enum PaymentMethod: String, LenientStringEnum {
    case cash, bank
    static let fallback = PaymentMethod.bank
}

struct SalaryPayment: RecordModel {
    var id: String
    var staffId: String
    var month: MonthKey
    var amount: Double
    var paidOn: ISODate
    var method: PaymentMethod

    static let collection = CollectionKey.payments
    static var keyPath: WritableKeyPath<AppData, [SalaryPayment]> { \.payments }
}

struct Deduction: RecordModel {
    var id: String
    var staffId: String
    var month: MonthKey
    var amount: Double
    var reason: String

    static let collection = CollectionKey.deductions
    static var keyPath: WritableKeyPath<AppData, [Deduction]> { \.deductions }
}

struct Loan: RecordModel {
    var id: String
    var staffId: String
    var date: ISODate
    var amount: Double
    var installment: Double
    var startMonth: MonthKey
    var reason: String?

    static let collection = CollectionKey.loans
    static var keyPath: WritableKeyPath<AppData, [Loan]> { \.loans }
}

enum BenefitType: String, LenientStringEnum {
    case ticket, insurance, medical, iqama, visa, other
    static let fallback = BenefitType.other
}

struct Benefit: RecordModel {
    var id: String
    var staffId: String
    var date: ISODate
    var type: BenefitType
    var amount: Double
    var note: String?

    static let collection = CollectionKey.benefits
    static var keyPath: WritableKeyPath<AppData, [Benefit]> { \.benefits }
}

enum LeaveType: String, LenientStringEnum {
    case annual, sick, emergency, unpaid
    static let fallback = LeaveType.annual
}

/// Both dates inclusive.
struct Leave: RecordModel {
    var id: String
    var staffId: String
    var type: LeaveType
    var start: ISODate
    var end: ISODate
    var note: String?

    static let collection = CollectionKey.leaves
    static var keyPath: WritableKeyPath<AppData, [Leave]> { \.leaves }
}

enum ClearanceLineKind: String, LenientStringEnum {
    case owed, deducted
    static let fallback = ClearanceLineKind.owed
}

struct ClearanceLine: Codable, Sendable, Equatable, Identifiable, Hashable {
    var id: String
    var labelEn: String
    var labelAr: String
    var amount: Double
    var kind: ClearanceLineKind
}

/// Final clearance (مخالصة نهائية) signed on screen by both sides. Not built in the iOS app yet;
/// the type is here so sync keeps these records.
struct Clearance: RecordModel {
    var id: String
    var staffId: String
    var createdOn: ISODate
    var lastDay: ISODate
    var lines: [ClearanceLine]
    var notes: String?
    /// SVG path data of each signature, drawn on a 300×120 box.
    var employerSignature: String?
    var workerSignature: String?
    var signedOn: ISODate?

    static let collection = CollectionKey.clearances
    static var keyPath: WritableKeyPath<AppData, [Clearance]> { \.clearances }
}

enum StaffTaskRepeat: String, LenientStringEnum {
    case daily, weekly, once
    static let fallback = StaffTaskRepeat.once
}

enum StaffTaskKind: String, LenientStringEnum {
    case normal, stockCheck
    static let fallback = StaffTaskKind.normal
}

struct StaffTask: RecordModel {
    var id: String
    var staffId: String
    var propertyId: String
    var title: String
    var `repeat`: StaffTaskRepeat
    /// 'stockCheck' tasks open the quick stock count when ticked. Missing means normal.
    var kind: StaffTaskKind?
    /// For weekly tasks: 0 = Sunday … 6 = Saturday.
    var weekdays: [Int]?
    /// For one-off tasks.
    var dueDate: ISODate?
    var active: Bool

    static let collection = CollectionKey.tasks
    static var keyPath: WritableKeyPath<AppData, [StaffTask]> { \.tasks }
}

struct TaskCompletion: RecordModel {
    var id: String
    var taskId: String
    var date: ISODate
    var doneBy: String

    static let collection = CollectionKey.taskCompletions
    static var keyPath: WritableKeyPath<AppData, [TaskCompletion]> { \.taskCompletions }
}

/* ========== Documents ========== */

enum DocumentOwner: String, LenientStringEnum {
    case staff, asset, property, project
    static let fallback = DocumentOwner.staff
}

enum DocumentType: String, LenientStringEnum {
    case passport, iqama, contract, medical, receipt, warranty, manual, registration, insurance, drawing, other
    static let fallback = DocumentType.other

    static let staffTypes: [DocumentType] = [.passport, .iqama, .contract, .medical, .other]
    static let assetTypes: [DocumentType] = [.receipt, .warranty, .manual, .registration, .insurance, .drawing, .contract, .other]
}

/// Staff papers, asset papers, property papers and project files.
struct StaffDocument: RecordModel {
    var id: String
    var ownerType: DocumentOwner
    var ownerId: String
    var name: String
    var type: DocumentType
    var addedOn: ISODate
    var expiry: ISODate?
    var pages: Int?
    var fileName: String?
    /// Path in the Supabase storage bucket `household-files`.
    var path: String?
    /// Sample-data mode only: the file itself, kept on the device.
    var dataUrl: String?
    var mime: String?
    var size: Double?

    /// The attached file, as a `StoredFile`.
    var file: StoredFile {
        get { StoredFile(path: path, dataUrl: dataUrl, mime: mime, size: size) }
        set {
            path = newValue.path
            dataUrl = newValue.dataUrl
            mime = newValue.mime
            size = newValue.size
        }
    }

    static let collection = CollectionKey.documents
    static var keyPath: WritableKeyPath<AppData, [StaffDocument]> { \.documents }

    init(id: String, ownerType: DocumentOwner, ownerId: String, name: String, type: DocumentType, addedOn: ISODate,
         expiry: ISODate? = nil, pages: Int? = nil, fileName: String? = nil, path: String? = nil,
         dataUrl: String? = nil, mime: String? = nil, size: Double? = nil) {
        self.id = id
        self.ownerType = ownerType
        self.ownerId = ownerId
        self.name = name
        self.type = type
        self.addedOn = addedOn
        self.expiry = expiry
        self.pages = pages
        self.fileName = fileName
        self.path = path
        self.dataUrl = dataUrl
        self.mime = mime
        self.size = size
    }

    private enum CodingKeys: String, CodingKey {
        case id, ownerType, ownerId, name, type, addedOn, expiry, pages, fileName, path, dataUrl, mime, size
        /// Older web builds stored staff papers with `staffId` instead of ownerType/ownerId.
        case legacyStaffId = "staffId"
    }

    init(from decoder: any Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        let legacy = try c.decodeIfPresent(String.self, forKey: .legacyStaffId)
        ownerType = try c.decodeIfPresent(DocumentOwner.self, forKey: .ownerType) ?? .staff
        guard let owner = try c.decodeIfPresent(String.self, forKey: .ownerId) ?? legacy else {
            throw DecodingError.keyNotFound(CodingKeys.ownerId, .init(codingPath: c.codingPath, debugDescription: "ownerId missing"))
        }
        ownerId = owner
        name = try c.decode(String.self, forKey: .name)
        type = try c.decode(DocumentType.self, forKey: .type)
        addedOn = try c.decode(ISODate.self, forKey: .addedOn)
        expiry = try c.decodeIfPresent(ISODate.self, forKey: .expiry)
        pages = try c.decodeIfPresent(Int.self, forKey: .pages)
        fileName = try c.decodeIfPresent(String.self, forKey: .fileName)
        path = try c.decodeIfPresent(String.self, forKey: .path)
        dataUrl = try c.decodeIfPresent(String.self, forKey: .dataUrl)
        mime = try c.decodeIfPresent(String.self, forKey: .mime)
        size = try c.decodeIfPresent(Double.self, forKey: .size)
    }

    func encode(to encoder: any Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encode(id, forKey: .id)
        try c.encode(ownerType, forKey: .ownerType)
        try c.encode(ownerId, forKey: .ownerId)
        try c.encode(name, forKey: .name)
        try c.encode(type, forKey: .type)
        try c.encode(addedOn, forKey: .addedOn)
        try c.encodeIfPresent(expiry, forKey: .expiry)
        try c.encodeIfPresent(pages, forKey: .pages)
        try c.encodeIfPresent(fileName, forKey: .fileName)
        try c.encodeIfPresent(path, forKey: .path)
        try c.encodeIfPresent(dataUrl, forKey: .dataUrl)
        try c.encodeIfPresent(mime, forKey: .mime)
        try c.encodeIfPresent(size, forKey: .size)
    }
}
