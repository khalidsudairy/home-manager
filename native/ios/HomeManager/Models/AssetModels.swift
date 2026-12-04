import Foundation

/* ========== Assets (types.ts) ========== */

enum AssetType: String, LenientStringEnum {
    case vehicle, system, appliance, electronics, smartDevice, valuable, property, other
    static let fallback = AssetType.other
}

enum AssetStatus: String, LenientStringEnum {
    case working, needsRepair, broken, sold, disposed, wishlist
    static let fallback = AssetStatus.working
}

struct SparePart: Codable, Sendable, Equatable, Identifiable, Hashable {
    var id: String
    var name: String
    var spec: String?
}

struct MileageEntry: Codable, Sendable, Equatable, Hashable {
    var date: ISODate
    var km: Double
}

struct VehicleInfo: Codable, Sendable, Equatable, Hashable {
    var plate: String?
    var vin: String?
    var istimaraExpiry: ISODate?
    var insuranceCompany: String?
    var insuranceExpiry: ISODate?
    var fahasExpiry: ISODate?
    var mileage: [MileageEntry]
    var oilEveryKm: Double?
    var oilEveryMonths: Int?
    var lastOil: MileageEntry?
    var driverStaffId: String?

    init(plate: String? = nil, vin: String? = nil, istimaraExpiry: ISODate? = nil, insuranceCompany: String? = nil,
         insuranceExpiry: ISODate? = nil, fahasExpiry: ISODate? = nil, mileage: [MileageEntry] = [],
         oilEveryKm: Double? = nil, oilEveryMonths: Int? = nil, lastOil: MileageEntry? = nil, driverStaffId: String? = nil) {
        self.plate = plate
        self.vin = vin
        self.istimaraExpiry = istimaraExpiry
        self.insuranceCompany = insuranceCompany
        self.insuranceExpiry = insuranceExpiry
        self.fahasExpiry = fahasExpiry
        self.mileage = mileage
        self.oilEveryKm = oilEveryKm
        self.oilEveryMonths = oilEveryMonths
        self.lastOil = lastOil
        self.driverStaffId = driverStaffId
    }

    init(from decoder: any Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        plate = try c.decodeIfPresent(String.self, forKey: .plate)
        vin = try c.decodeIfPresent(String.self, forKey: .vin)
        istimaraExpiry = try c.decodeIfPresent(ISODate.self, forKey: .istimaraExpiry)
        insuranceCompany = try c.decodeIfPresent(String.self, forKey: .insuranceCompany)
        insuranceExpiry = try c.decodeIfPresent(ISODate.self, forKey: .insuranceExpiry)
        fahasExpiry = try c.decodeIfPresent(ISODate.self, forKey: .fahasExpiry)
        mileage = try c.decodeIfPresent([MileageEntry].self, forKey: .mileage) ?? []
        oilEveryKm = try c.decodeIfPresent(Double.self, forKey: .oilEveryKm)
        oilEveryMonths = try c.decodeIfPresent(Int.self, forKey: .oilEveryMonths)
        lastOil = try c.decodeIfPresent(MileageEntry.self, forKey: .lastOil)
        driverStaffId = try c.decodeIfPresent(String.self, forKey: .driverStaffId)
    }
}

struct SmartInfo: Codable, Sendable, Equatable, Hashable {
    var app: String?
    var hub: String?
}

struct WishlistInfo: Codable, Sendable, Equatable, Hashable {
    var link: String?
    var expectedPrice: Double?
}

/// A photo of an asset (`AssetPhoto` in types.ts: a StoredFile plus id and addedOn).
/// The first one in `Asset.photos` is the cover.
struct AssetPhoto: Codable, Sendable, Equatable, Identifiable, Hashable {
    var id: String
    var addedOn: ISODate
    var path: String?
    var dataUrl: String?
    var mime: String?
    var size: Double?

    init(id: String, addedOn: ISODate, file: StoredFile) {
        self.id = id
        self.addedOn = addedOn
        path = file.path
        dataUrl = file.dataUrl
        mime = file.mime
        size = file.size
    }

    var file: StoredFile { StoredFile(path: path, dataUrl: dataUrl, mime: mime, size: size) }
}

struct Asset: RecordModel {
    var id: String
    var propertyId: String
    var type: AssetType
    var name: String
    var location: String?
    var brand: String?
    var model: String?
    var serial: String?
    var purchaseDate: ISODate?
    var storeId: String?
    var warrantyEnd: ISODate?
    var status: AssetStatus
    var specs: String?
    var notes: String?
    var vehicle: VehicleInfo?
    var smart: SmartInfo?
    var spareParts: [SparePart]?
    var wishlist: WishlistInfo?
    /// Years over which the estimated value falls to zero.
    var lifeYears: Double?
    var photos: [AssetPhoto]?
    var hue: Int

    var cover: AssetPhoto? { photos?.first }

    static let collection = CollectionKey.assets
    static var keyPath: WritableKeyPath<AppData, [Asset]> { \.assets }
}

/// Money about an asset, kept apart so staff (who can see assets) never see prices. Admins only.
struct AssetCost: RecordModel {
    var id: String
    var assetId: String
    var purchasePrice: Double?
    var valueOverride: Double?

    static let collection = CollectionKey.assetCosts
    static var keyPath: WritableKeyPath<AppData, [AssetCost]> { \.assetCosts }
}

enum VehicleEventKind: String, LenientStringEnum {
    case fine, accident
    static let fallback = VehicleEventKind.fine
}

struct VehicleEvent: RecordModel {
    var id: String
    var assetId: String
    var kind: VehicleEventKind
    var date: ISODate
    var amount: Double?
    var note: String?

    static let collection = CollectionKey.vehicleEvents
    static var keyPath: WritableKeyPath<AppData, [VehicleEvent]> { \.vehicleEvents }
}

/* ========== Maintenance, providers, projects ========== */

enum JobKind: String, LenientStringEnum {
    case recurring, repair
    static let fallback = JobKind.repair
}

enum JobStatus: String, LenientStringEnum {
    case open, scheduled, done
    static let fallback = JobStatus.open
}

struct MaintenanceJob: RecordModel {
    var id: String
    var propertyId: String
    var assetId: String?
    var title: String
    var kind: JobKind
    var everyMonths: Int?
    var nextDue: ISODate?
    var status: JobStatus
    var providerId: String?
    var notes: String?
    var reportId: String?

    static let collection = CollectionKey.jobs
    static var keyPath: WritableKeyPath<AppData, [MaintenanceJob]> { \.jobs }
}

struct MaintenanceLog: RecordModel {
    var id: String
    var jobId: String
    var date: ISODate
    var cost: Double?
    var providerId: String?
    var note: String?
    var expenseId: String?

    static let collection = CollectionKey.jobLogs
    static var keyPath: WritableKeyPath<AppData, [MaintenanceLog]> { \.jobLogs }
}

enum ReportStatus: String, LenientStringEnum {
    case new, converted, dismissed
    static let fallback = ReportStatus.new
}

struct ProblemReport: RecordModel {
    var id: String
    var propertyId: String
    var assetId: String?
    var description: String
    var descriptionOriginal: String?
    var reportedByName: String
    var reportedByStaffId: String?
    var date: ISODate
    var status: ReportStatus
    var jobId: String?
    /// iOS addition, not yet in types.ts: a photo of the problem (FEATURES.md › Assets › staff
    /// problem reports). Other apps keep it as an unknown field.
    var photo: StoredFile?

    static let collection = CollectionKey.reports
    static var keyPath: WritableKeyPath<AppData, [ProblemReport]> { \.reports }
}

enum ProviderTrade: String, LenientStringEnum {
    case plumber, electrician, ac, pest, cleaning, carpenter, painter, mechanic, landscaping, contractor, other
    static let fallback = ProviderTrade.other
}

struct Provider: RecordModel {
    var id: String
    var name: String
    var company: String?
    var trade: ProviderTrade
    var phone: String?
    var rating: Double?
    var notes: String?

    static let collection = CollectionKey.providers
    static var keyPath: WritableKeyPath<AppData, [Provider]> { \.providers }
}

enum ProjectKind: String, LenientStringEnum {
    case landscape, facelift, roof, interior, renovation, other
    static let fallback = ProjectKind.other
}

enum ProjectStatus: String, LenientStringEnum {
    case idea, planning, inProgress, done
    static let fallback = ProjectStatus.idea
}

struct Quote: Codable, Sendable, Equatable, Identifiable, Hashable {
    var id: String
    var providerId: String?
    var amount: Double
    var note: String?
    var accepted: Bool?
}

struct Project: RecordModel {
    var id: String
    var propertyId: String
    var name: String
    var kind: ProjectKind
    var status: ProjectStatus
    var budget: Double?
    var start: ISODate?
    var end: ISODate?
    var quotes: [Quote]
    var notes: String?

    static let collection = CollectionKey.projects
    static var keyPath: WritableKeyPath<AppData, [Project]> { \.projects }

    init(id: String, propertyId: String, name: String, kind: ProjectKind, status: ProjectStatus, budget: Double? = nil,
         start: ISODate? = nil, end: ISODate? = nil, quotes: [Quote] = [], notes: String? = nil) {
        self.id = id
        self.propertyId = propertyId
        self.name = name
        self.kind = kind
        self.status = status
        self.budget = budget
        self.start = start
        self.end = end
        self.quotes = quotes
        self.notes = notes
    }

    init(from decoder: any Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        propertyId = try c.decode(String.self, forKey: .propertyId)
        name = try c.decode(String.self, forKey: .name)
        kind = try c.decode(ProjectKind.self, forKey: .kind)
        status = try c.decode(ProjectStatus.self, forKey: .status)
        budget = try c.decodeIfPresent(Double.self, forKey: .budget)
        start = try c.decodeIfPresent(ISODate.self, forKey: .start)
        end = try c.decodeIfPresent(ISODate.self, forKey: .end)
        quotes = try c.decodeIfPresent([Quote].self, forKey: .quotes) ?? []
        notes = try c.decodeIfPresent(String.self, forKey: .notes)
    }
}

/* ========== Inventory and shopping ========== */

struct InventoryItem: RecordModel {
    var id: String
    var propertyId: String
    var name: String
    var nameOriginal: String?
    var unit: String?
    var quantity: Double
    var lowAt: Double
    var assetId: String?

    static let collection = CollectionKey.inventory
    static var keyPath: WritableKeyPath<AppData, [InventoryItem]> { \.inventory }
}

struct ShoppingItem: RecordModel {
    var id: String
    var propertyId: String
    var name: String
    var nameOriginal: String?
    var quantity: String?
    var addedByName: String
    var done: Bool
    var inventoryItemId: String?

    static let collection = CollectionKey.shopping
    static var keyPath: WritableKeyPath<AppData, [ShoppingItem]> { \.shopping }
}

/// A finished stock count at a property (shown as "Stock checked 2 hours ago by Lakshmi").
struct StockCheck: RecordModel {
    var id: String
    var propertyId: String
    /// ISO 8601 date-time.
    var at: String
    var byName: String
    var staffId: String?

    static let collection = CollectionKey.stockChecks
    static var keyPath: WritableKeyPath<AppData, [StockCheck]> { \.stockChecks }
}
