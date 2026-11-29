import Foundation

// Sample data for the features the web preview hasn't built yet (expenses, assets, maintenance,
// providers, projects, inventory and shopping). Invented records, relative to today.

enum BuiltInCategories {
    /// Built-in expense categories: the same ids, names and icons as `BUILT_IN_CATEGORIES` in
    /// src/data/seed.ts, so every device and the web agree. Added to a new household on its first sign-in.
    static func all() -> [ExpenseCategory] {
        [
            ExpenseCategory(id: "cat-groceries", name: "Groceries", nameAr: "بقالة", icon: "cart", builtIn: true),
            ExpenseCategory(id: "cat-utilities", name: "Utilities", nameAr: "فواتير", icon: "bolt", builtIn: true),
            ExpenseCategory(id: "cat-maintenance", name: "Maintenance", nameAr: "صيانة", icon: "wrench", builtIn: true),
            ExpenseCategory(id: "cat-fuel", name: "Fuel", nameAr: "وقود", icon: "fuel", builtIn: true),
            ExpenseCategory(id: "cat-household", name: "Household supplies", nameAr: "مستلزمات المنزل", icon: "box", builtIn: true),
            ExpenseCategory(id: "cat-dining", name: "Dining", nameAr: "مطاعم", icon: "utensils", builtIn: true),
            ExpenseCategory(id: "cat-health", name: "Health", nameAr: "صحة", icon: "pulse", builtIn: true),
            ExpenseCategory(id: "cat-kids", name: "Kids", nameAr: "الأطفال", icon: "smile", builtIn: true),
            ExpenseCategory(id: "cat-subscriptions", name: "Subscriptions", nameAr: "اشتراكات", icon: "repeat", builtIn: true),
            ExpenseCategory(id: "cat-garden", name: "Garden and farm", nameAr: "الحديقة والمزرعة", icon: "leaf", builtIn: true),
            ExpenseCategory(id: "cat-projects", name: "Home projects", nameAr: "مشاريع المنزل", icon: "hammer", builtIn: true),
            ExpenseCategory(id: "cat-other", name: "Other", nameAr: "أخرى", icon: "tag", builtIn: true),
        ]
    }
}

extension Seed {
    static func addOtherFeatures(to data: inout AppData, today: ISODate) {
        let add: (ISODate, Int) -> ISODate = { Dates.addDays($0, $1) }

        data.categories = BuiltInCategories.all()

        data.stores = [
            Shop(id: "store-panda", name: "Panda", icon: "cart", color: "#2C9A5A", defaultCategoryId: "cat-groceries", vatNumber: "300000000000003", aliases: ["panda supermarket"]),
            Shop(id: "store-danube", name: "Danube", icon: "cart", color: "#1F62D1", defaultCategoryId: "cat-groceries"),
            Shop(id: "store-tamimi", name: "Tamimi Markets", icon: "cart", color: "#C62F2F", defaultCategoryId: "cat-groceries"),
            Shop(id: "store-aldrees", name: "Aldrees", icon: "fuel", color: "#EE6C1F", defaultCategoryId: "cat-fuel"),
            Shop(id: "store-nahdi", name: "Nahdi Pharmacy", icon: "pulse", color: "#0F9585", defaultCategoryId: "cat-health", aliases: ["Nahdi"]),
            Shop(id: "store-saco", name: "SACO", icon: "wrench", color: "#A14FCF", defaultCategoryId: "cat-maintenance"),
            Shop(id: "store-albaik", name: "Al Baik", icon: "utensils", color: "#DC2F62", defaultCategoryId: "cat-dining"),
        ]

        // (days ago, amount, store, category, property, method, note)
        let rows: [(Int, Double, String?, String, String, ExpenseMethod, String?)] = [
            (1, 412.75, "store-panda", "cat-groceries", "prop-home", .mada, "Weekly shopping"),
            (2, 180, "store-aldrees", "cat-fuel", "prop-home", .applePay, nil),
            (4, 96.5, "store-albaik", "cat-dining", "prop-home", .applePay, nil),
            (6, 233.4, "store-danube", "cat-groceries", "prop-home", .credit, nil),
            (8, 145, "store-saco", "cat-maintenance", "prop-farm", .mada, "Hose and fittings"),
            (11, 610, nil, "cat-utilities", "prop-home", .bank, "Electricity"),
            (13, 88.25, "store-nahdi", "cat-health", "prop-home", .mada, nil),
            (17, 160, "store-aldrees", "cat-fuel", "prop-farm", .cash, nil),
            (22, 385.9, "store-tamimi", "cat-groceries", "prop-home", .credit, nil),
            (29, 520, "store-panda", "cat-groceries", "prop-home", .mada, nil),
            (33, 175, "store-aldrees", "cat-fuel", "prop-home", .applePay, nil),
            (36, 1250, "store-saco", "cat-garden", "prop-home", .credit, "Garden plants"),
            (41, 940, nil, "cat-utilities", "prop-home", .bank, "Electricity"),
            (47, 142, "store-albaik", "cat-dining", "prop-farm", .cash, nil),
            (55, 466.3, "store-danube", "cat-groceries", "prop-home", .mada, nil),
            (63, 198, "store-aldrees", "cat-fuel", "prop-home", .applePay, nil),
            (71, 1320, nil, "cat-utilities", "prop-home", .bank, "Electricity"),
        ]
        data.expenses = rows.enumerated().map { index, row in
            Expense(
                id: "exp-\(index + 1)", date: add(today, -row.0), amount: row.1, storeId: row.2, categoryId: row.3,
                propertyId: row.4, method: row.5, paidByName: "Admin", note: row.6, status: .approved, source: .manual,
                links: row.6 == "Garden plants" ? ExpenseLinks(projectId: "proj-garden") : nil
            )
        }
        // One expense a staff member logged, waiting for approval.
        data.expenses.append(Expense(
            id: "exp-staff-1", date: add(today, -1), amount: 64, storeId: "store-tamimi", categoryId: "cat-groceries",
            propertyId: "prop-home", method: .staffCash, paidByName: "Lakshmi Perera", paidByStaffId: "staff-cook",
            note: "Vegetables", status: .pending, source: .manual
        ))

        data.assets = [
            Asset(id: "asset-car", propertyId: "prop-home", type: .vehicle, name: "Family car", location: "Garage",
                  brand: "Toyota", model: "Land Cruiser", purchaseDate: add(today, -900), status: .working,
                  vehicle: VehicleInfo(
                      plate: "ABC 1234", istimaraExpiry: add(today, 38), insuranceCompany: "Sample Insurance Co.",
                      insuranceExpiry: add(today, 120), fahasExpiry: add(today, 12),
                      mileage: [MileageEntry(date: add(today, -60), km: 61200), MileageEntry(date: add(today, -5), km: 64850)],
                      oilEveryKm: 10000, oilEveryMonths: 6, lastOil: MileageEntry(date: add(today, -150), km: 58000),
                      driverStaffId: "staff-driver"
                  ),
                  lifeYears: 10, hue: 4),
            Asset(id: "asset-pickup", propertyId: "prop-farm", type: .vehicle, name: "Farm pickup", location: "Farm shed",
                  brand: "Toyota", model: "Hilux", purchaseDate: add(today, -1600), status: .working,
                  vehicle: VehicleInfo(plate: "XYZ 5678", istimaraExpiry: add(today, 210), fahasExpiry: add(today, -10),
                                       mileage: [MileageEntry(date: add(today, -20), km: 142300)]),
                  lifeYears: 12, hue: 2),
            Asset(id: "asset-pump", propertyId: "prop-home", type: .system, name: "Water pump", location: "Roof",
                  brand: "Grundfos", purchaseDate: add(today, -340), warrantyEnd: add(today, 25), status: .working,
                  specs: "1.5 hp", spareParts: [SparePart(id: "sp-pump-1", name: "Pressure switch")], lifeYears: 8, hue: 6),
            Asset(id: "asset-heater", propertyId: "prop-home", type: .system, name: "Water heater", location: "Kitchen",
                  brand: "Ariston", purchaseDate: add(today, -930), warrantyEnd: add(today, -200), status: .working,
                  specs: "80 liters", lifeYears: 10, hue: 1),
            Asset(id: "asset-ac-living", propertyId: "prop-home", type: .appliance, name: "Living room AC", location: "Living room",
                  brand: "Gree", purchaseDate: add(today, -330), warrantyEnd: add(today, 400), status: .working,
                  specs: "24,000 BTU", spareParts: [SparePart(id: "sp-ac-1", name: "Air filter", spec: "20×25×1 in")],
                  lifeYears: 10, hue: 0),
            Asset(id: "asset-generator", propertyId: "prop-farm", type: .system, name: "Generator", location: "Pump house",
                  brand: "Perkins", purchaseDate: add(today, -2100), status: .needsRepair, specs: "20 kVA", lifeYears: 15, hue: 5),
            Asset(id: "asset-mower", propertyId: "prop-home", type: .other, name: "Robot lawn mower", status: .wishlist,
                  wishlist: WishlistInfo(expectedPrice: 4500), hue: 2),
        ]

        data.assetCosts = [
            AssetCost(id: "cost-car", assetId: "asset-car", purchasePrice: 285_000),
            AssetCost(id: "cost-pickup", assetId: "asset-pickup", purchasePrice: 95_000),
            AssetCost(id: "cost-pump", assetId: "asset-pump", purchasePrice: 2400),
            AssetCost(id: "cost-heater", assetId: "asset-heater", purchasePrice: 1100),
            AssetCost(id: "cost-ac-living", assetId: "asset-ac-living", purchasePrice: 3200),
            AssetCost(id: "cost-generator", assetId: "asset-generator", purchasePrice: 18_000),
        ]

        data.vehicleEvents = [
            VehicleEvent(id: "ve-1", assetId: "asset-car", kind: .fine, date: add(today, -40), amount: 300, note: "Speeding"),
        ]

        data.providers = [
            Provider(id: "prov-ac", name: "Cool Air Services", company: "Cool Air Co.", trade: .ac, phone: "011 400 1122", rating: 4),
            Provider(id: "prov-plumber", name: "Abu Fahad", company: "Abu Fahad Plumbing", trade: .plumber, phone: "050 777 3344", rating: 5),
            Provider(id: "prov-pest", name: "Safe Home", company: "Safe Home Pest Control", trade: .pest, phone: "920 000 111", rating: 4),
            Provider(id: "prov-garden", name: "Green Oasis", company: "Green Oasis Landscaping", trade: .landscaping, phone: "055 210 9988"),
        ]

        data.jobs = [
            MaintenanceJob(id: "job-ac", propertyId: "prop-home", assetId: "asset-ac-living", title: "AC service", kind: .recurring,
                           everyMonths: 6, nextDue: add(today, 9), status: .scheduled, providerId: "prov-ac"),
            MaintenanceJob(id: "job-tank", propertyId: "prop-home", title: "Water tank cleaning", kind: .recurring,
                           everyMonths: 6, nextDue: add(today, 40), status: .open),
            MaintenanceJob(id: "job-pest", propertyId: "prop-home", title: "Pest control", kind: .recurring,
                           everyMonths: 3, nextDue: add(today, -2), status: .open, providerId: "prov-pest"),
            MaintenanceJob(id: "job-generator", propertyId: "prop-farm", assetId: "asset-generator", title: "Generator won't start",
                           kind: .repair, status: .open, notes: "Clicks but doesn't turn over."),
        ]

        data.jobLogs = [
            MaintenanceLog(id: "log-ac-1", jobId: "job-ac", date: add(today, -175), cost: 350, providerId: "prov-ac", note: "Cleaned filters, refilled gas"),
            MaintenanceLog(id: "log-pest-1", jobId: "job-pest", date: add(today, -95), cost: 250, providerId: "prov-pest"),
        ]

        data.projects = [
            Project(id: "proj-garden", propertyId: "prop-home", name: "Front garden", kind: .landscape, status: .planning,
                    budget: 40_000, start: add(today, 30),
                    quotes: [Quote(id: "q-1", providerId: "prov-garden", amount: 36_500), Quote(id: "q-2", amount: 42_000, note: "Second quote")],
                    notes: "Lawn, palms and drip irrigation."),
            Project(id: "proj-roof", propertyId: "prop-farm", name: "Roof waterproofing", kind: .roof, status: .idea, budget: 15_000),
        ]

        data.inventory = [
            InventoryItem(id: "inv-rice", propertyId: "prop-home", name: "Rice", unit: "kg", quantity: 4, lowAt: 5),
            InventoryItem(id: "inv-oil", propertyId: "prop-home", name: "Cooking oil", unit: "L", quantity: 3, lowAt: 2),
            InventoryItem(id: "inv-soap", propertyId: "prop-home", name: "Dish soap", quantity: 1, lowAt: 2),
            InventoryItem(id: "inv-water", propertyId: "prop-home", name: "Water bottles", unit: "cartons", quantity: 6, lowAt: 3),
            InventoryItem(id: "inv-filter", propertyId: "prop-home", name: "AC filter 20×25×1", quantity: 0, lowAt: 1, assetId: "asset-ac-living"),
            InventoryItem(id: "inv-feed", propertyId: "prop-farm", name: "Animal feed", unit: "bags", quantity: 8, lowAt: 5),
        ]

        let twoHoursAgo = ISO8601DateFormatter().string(from: Date.now.addingTimeInterval(-2 * 3600))
        data.stockChecks = [
            StockCheck(id: "sc-1", propertyId: "prop-home", at: twoHoursAgo, byName: "Lakshmi Perera", staffId: "staff-cook"),
        ]

        data.shopping = [
            ShoppingItem(id: "shop-1", propertyId: "prop-home", name: "Tomatoes", quantity: "2 kg", addedByName: "Lakshmi Perera", done: false),
            ShoppingItem(id: "shop-2", propertyId: "prop-home", name: "Dish soap", addedByName: "Admin", done: false, inventoryItemId: "inv-soap"),
            ShoppingItem(id: "shop-3", propertyId: "prop-home", name: "Milk", quantity: "4", addedByName: "Maria Santos", done: false),
            ShoppingItem(id: "shop-4", propertyId: "prop-home", name: "Bread", addedByName: "Admin", done: true),
        ]
    }
}
