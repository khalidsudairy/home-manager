package app.homemanager.data.seed

import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetCost
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.AssetType
import app.homemanager.data.model.Bill
import app.homemanager.data.model.BillKind
import app.homemanager.data.model.BillStatement
import app.homemanager.data.model.Budget
import app.homemanager.data.model.CashKind
import app.homemanager.data.model.CashTransaction
import app.homemanager.data.model.DocumentOwner
import app.homemanager.data.model.DocumentType
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseLinks
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseSource
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.MaintenanceLog
import app.homemanager.data.model.MileageEntry
import app.homemanager.data.model.ProblemReport
import app.homemanager.data.model.Project
import app.homemanager.data.model.ProjectKind
import app.homemanager.data.model.ProjectStatus
import app.homemanager.data.model.Provider
import app.homemanager.data.model.ProviderTrade
import app.homemanager.data.model.Quote
import app.homemanager.data.model.ReportStatus
import app.homemanager.data.model.ShoppingItem
import app.homemanager.data.model.SmartInfo
import app.homemanager.data.model.SparePart
import app.homemanager.data.model.StaffDocument
import app.homemanager.data.model.StockCheck
import app.homemanager.data.model.Store
import app.homemanager.data.model.Subscription
import app.homemanager.data.model.SubscriptionCycle
import app.homemanager.data.model.VehicleEvent
import app.homemanager.data.model.VehicleEventKind
import app.homemanager.data.model.VehicleInfo
import app.homemanager.data.model.WishlistInfo
import app.homemanager.data.seed.Seed.FARM
import app.homemanager.data.seed.Seed.HOME
import app.homemanager.data.store.AppData
import app.homemanager.logic.Dates
import app.homemanager.logic.Iso
import java.time.Duration

/** The non-staff part of buildSeed() in src/data/seed.ts. */
internal object SeedHousehold {
    private const val YOU = "You"

    fun addTo(base: AppData, ctx: SeedContext): AppData {
        val today = ctx.today
        fun d(n: Int) = ctx.days(n)

        val stores = listOf(
            Store("st-panda", "Panda", "cart", "#2F8F5B", "cat-groceries", vatNumber = "300000000000003"),
            Store("st-danube", "Danube", "cart", "#B4472E", "cat-groceries"),
            Store("st-tamimi", "Tamimi Markets", "cart", "#C0392B", "cat-groceries", aliases = listOf("Tamimi")),
            Store("st-nahdi", "Nahdi Pharmacy", "pulse", "#1F7A8C", "cat-health", aliases = listOf("Nahdi")),
            Store("st-saco", "SACO", "wrench", "#D9822B", "cat-maintenance"),
            Store("st-ikea", "IKEA", "box", "#2C5AA0", "cat-household"),
            Store("st-aldrees", "Aldrees", "fuel", "#5B6770", "cat-fuel"),
            Store("st-jarir", "Jarir Bookstore", "box", "#C41E3A", "cat-kids", aliases = listOf("Jarir")),
            Store("st-albaik", "Albaik", "utensils", "#D62828", "cat-dining"),
            Store("st-nursery", "Green Valley Nursery", "leaf", "#4F7A47", "cat-garden"),
        )

        val expenses = ArrayList<Expense>()
        var n = 0
        fun add(
            date: String,
            amount: Double,
            categoryId: String,
            propertyId: String,
            method: ExpenseMethod,
            storeId: String? = null,
            vat: Double? = null,
            paidByName: String = YOU,
            paidByStaffId: String? = null,
            note: String? = null,
            status: ExpenseStatus = ExpenseStatus.approved,
            links: ExpenseLinks? = null,
        ) {
            n += 1
            expenses.add(
                Expense(
                    id = "exp-$n",
                    date = date,
                    amount = amount,
                    vat = vat,
                    storeId = storeId,
                    categoryId = categoryId,
                    propertyId = propertyId,
                    method = method,
                    paidByName = paidByName,
                    paidByStaffId = paidByStaffId,
                    note = note,
                    status = status,
                    source = ExpenseSource.manual,
                    links = links,
                ),
            )
        }
        for (m in 0 until 6) {
            fun day(dd: Int) = ctx.clampToday(ctx.ago(m, dd))
            add(day(3), 842.0 + m * 31, "cat-groceries", HOME, ExpenseMethod.mada, "st-panda", vat = 109.8)
            add(day(11), 615.0 - m * 12, "cat-groceries", HOME, ExpenseMethod.credit, "st-danube")
            add(day(19), 488.0 + (m % 2) * 70, "cat-groceries", HOME, ExpenseMethod.applePay, "st-tamimi")
            add(day(7), 260.0, "cat-fuel", HOME, ExpenseMethod.staffCash, "st-aldrees", paidByName = "Rahim Uddin", paidByStaffId = "staff-driver", links = ExpenseLinks(assetId = "as-car1"))
            add(day(22), 180.0, "cat-fuel", FARM, ExpenseMethod.staffCash, "st-aldrees", paidByName = "Rahim Uddin", paidByStaffId = "staff-driver", links = ExpenseLinks(assetId = "as-car2"))
            add(day(14), 145.0 + m * 9, "cat-dining", HOME, ExpenseMethod.applePay, "st-albaik")
            if (m % 2 == 0) add(day(25), 230.0, "cat-health", HOME, ExpenseMethod.mada, "st-nahdi")
            if (m % 3 == 1) add(day(9), 390.0, "cat-garden", FARM, ExpenseMethod.cash, "st-nursery", note = "Fertilizer and seedlings")
        }
        add(ctx.ago(1, 16), 1290.0, "cat-household", HOME, ExpenseMethod.credit, "st-ikea", note = "Shelves for the storage room")
        add(ctx.ago(2, 5), 340.0, "cat-kids", HOME, ExpenseMethod.mada, "st-jarir", note = "School supplies")
        add(ctx.clampToday(ctx.ago(0, 2)), 175.0, "cat-maintenance", HOME, ExpenseMethod.mada, "st-saco", note = "AC filters 20×25", links = ExpenseLinks(assetId = "as-ac1"))
        add(today, 96.5, "cat-groceries", HOME, ExpenseMethod.staffCash, "st-panda", paidByName = "Lakshmi Perera", paidByStaffId = "staff-cook", note = "Vegetables and milk", status = ExpenseStatus.pending)
        add(ctx.ago(1, 21), 4800.0, "cat-projects", FARM, ExpenseMethod.bank, note = "Landscaping deposit", links = ExpenseLinks(projectId = "prj-garden"))

        // ---------- Bills ----------
        val bills = listOf(
            Bill("bill-elec-home", BillKind.electricity, "Electricity", HOME, "Saudi Electricity", "30 0123 4567", 20),
            Bill("bill-elec-farm", BillKind.electricity, "Electricity", FARM, "Saudi Electricity", "30 0987 6543", 20),
            Bill("bill-water-home", BillKind.water, "Water", HOME, "National Water Company", dueDay = 15),
            Bill("bill-net-home", BillKind.internet, "Home fiber", HOME, "Fiber provider", dueDay = 1),
        )
        // Electricity peaks in summer (June–September).
        val factors = doubleArrayOf(0.0, 0.7, 0.7, 0.8, 1.1, 1.6, 2.4, 2.9, 3.0, 2.5, 1.5, 0.9, 0.75)
        fun elecByMonth(month: String, base: Double): Double {
            val index = month.substring(5, 7).toIntOrNull() ?: 1
            return Math.round(base * factors[index]).toDouble()
        }
        val billStatements = ArrayList<BillStatement>()
        for (m in 11 downTo 0) {
            val key = Dates.addMonths(ctx.thisMonth, -m)
            fun mk(bill: Bill, amount: Double) {
                val due = "$key-${(bill.dueDay ?: 20).toString().padStart(2, '0')}"
                val paid = m > 0 || due < today
                val id = "bs-${bill.id}-$key"
                if (paid) {
                    val paidOn = if (due > today) today else due
                    val expenseId = "exp-bill-${bill.id}-$key"
                    billStatements.add(BillStatement(id, bill.id, key, amount, due, paidOn, expenseId))
                    expenses.add(
                        Expense(
                            id = expenseId,
                            date = paidOn,
                            amount = amount,
                            categoryId = "cat-utilities",
                            propertyId = bill.propertyId,
                            method = ExpenseMethod.bank,
                            paidByName = YOU,
                            status = ExpenseStatus.approved,
                            source = ExpenseSource.bill,
                            note = bill.name,
                            links = ExpenseLinks(billStatementId = id),
                        ),
                    )
                } else {
                    billStatements.add(BillStatement(id, bill.id, key, amount, due))
                }
            }
            mk(bills[0], elecByMonth(key, 520.0))
            mk(bills[1], elecByMonth(key, 310.0))
            mk(bills[2], 140.0 + (m % 3) * 12)
            mk(bills[3], 299.0)
        }

        val subscriptions = listOf(
            Subscription("sub-1", "Streaming service", 49.0, SubscriptionCycle.monthly, d(6), "cat-subscriptions", ExpenseMethod.credit),
            Subscription("sub-2", "Cloud storage 2 TB", 39.99, SubscriptionCycle.monthly, d(17), "cat-subscriptions", ExpenseMethod.credit),
            Subscription("sub-3", "Family gym", 3600.0, SubscriptionCycle.yearly, d(54), "cat-health", ExpenseMethod.bank),
            Subscription("sub-4", "Car wash membership", 120.0, SubscriptionCycle.monthly, d(2), "cat-fuel", ExpenseMethod.mada),
        )
        val budgets = listOf(
            Budget("bud-1", "cat-groceries", 2200.0),
            Budget("bud-2", "cat-dining", 600.0),
            Budget("bud-3", "cat-fuel", 900.0),
            Budget("bud-4", "cat-utilities", 1500.0),
        )

        // Cash given to the driver and the cook; their purchases come out of it.
        val cash = arrayListOf(
            CashTransaction("cash-d1", "staff-driver", ctx.ago(1, 1), 1000.0, CashKind.topup),
            CashTransaction("cash-d2", "staff-driver", ctx.clampToday(ctx.ago(0, 1)), 1000.0, CashKind.topup),
            CashTransaction("cash-c1", "staff-cook", ctx.clampToday(ctx.ago(0, 1)), 500.0, CashKind.topup),
        )
        for (e in expenses) {
            val staffId = e.paidByStaffId
            if (e.method == ExpenseMethod.staffCash && staffId != null && e.status == ExpenseStatus.approved && e.date >= ctx.ago(1, 1)) {
                cash.add(CashTransaction("cash-${e.id}", staffId, e.date, -e.amount, CashKind.expense, expenseId = e.id))
            }
        }

        val assets = assets(ctx)
        val assetCosts = listOf(
            AssetCost("ac-car1", "as-car1", 315000.0),
            AssetCost("ac-car2", "as-car2", 98000.0),
            AssetCost("ac-pump", "as-pump", 2800.0),
            AssetCost("ac-heater", "as-heater", 1150.0),
            AssetCost("ac-ac1", "as-ac1", 3400.0),
            AssetCost("ac-fridge", "as-fridge", 7900.0),
            AssetCost("ac-washer", "as-washer", 2300.0),
            AssetCost("ac-gen", "as-gen", 26000.0),
            AssetCost("ac-cctv", "as-cctv", 3900.0),
        )
        val vehicleEvents = listOf(VehicleEvent("ve-1", "as-car1", VehicleEventKind.fine, ctx.ago(2, 13), 300.0, "Speed camera"))
        fun assetDoc(id: String, owner: String, name: String, type: DocumentType, addedOn: String, expiry: String? = null, pages: Int? = null, fileName: String? = null) =
            StaffDocument(id, DocumentOwner.asset, owner, name, type, addedOn, expiry, pages, fileName)
        val assetDocuments = listOf(
            assetDoc("doc-car1-reg", "as-car1", "Istimara", DocumentType.registration, ctx.ago(9, 2), d(38), 1),
            assetDoc("doc-car1-ins", "as-car1", "Insurance policy", DocumentType.insurance, ctx.ago(7, 15), d(160), 4),
            assetDoc("doc-ac1-war", "as-ac1", "Warranty card", DocumentType.warranty, ctx.ago(31, 20), pages = 1),
            assetDoc("doc-ac1-man", "as-ac1", "User manual", DocumentType.manual, ctx.ago(31, 20), pages = 24),
            assetDoc("doc-house-deed", "as-house", "Title deed", DocumentType.contract, ctx.ago(40, 1), pages = 2),
            assetDoc("doc-house-dwg", "as-house", "Original drawings (AutoCAD)", DocumentType.drawing, ctx.ago(40, 1), fileName = "villa-plans.dwg"),
        )

        // ---------- Maintenance, providers, projects ----------
        val providers = listOf(
            Provider("pv-ac", "Cool Air Co.", trade = ProviderTrade.ac, phone = "011 400 1122", rating = 5.0, notes = "Ask for Imran"),
            Provider("pv-pest", "Shield Pest Control", trade = ProviderTrade.pest, phone = "011 455 9031", rating = 4.0),
            Provider("pv-plumb", "Quick Plumbing", trade = ProviderTrade.plumber, phone = "055 210 7788", rating = 4.0),
            Provider("pv-gen", "Farm Power Services", trade = ProviderTrade.mechanic, phone = "050 880 1234", rating = 3.0, notes = "Generator and pumps"),
            Provider("pv-land", "Green Oasis Landscaping", trade = ProviderTrade.landscaping, phone = "056 777 2020", rating = 5.0),
        )
        val jobs = listOf(
            MaintenanceJob("job-ac", HOME, "as-ac1", "AC service and filter change", JobKind.recurring, 6, d(3), JobStatus.scheduled, "pv-ac"),
            MaintenanceJob("job-tank", HOME, "as-tank", "Water tank cleaning", JobKind.recurring, 6, d(-2), JobStatus.open, "pv-plumb"),
            MaintenanceJob("job-pest", HOME, null, "Pest control", JobKind.recurring, 12, d(13), JobStatus.open, "pv-pest"),
            MaintenanceJob("job-gen", FARM, "as-gen", "Generator service", JobKind.recurring, 6, d(41), JobStatus.open, "pv-gen"),
            MaintenanceJob("job-pump", HOME, "as-pump", "Pump is noisy", JobKind.repair, status = JobStatus.open, providerId = "pv-plumb", reportId = "rep-1"),
        )
        val jobLogs = listOf(
            MaintenanceLog("jl-1", "job-ac", ctx.ago(6, 4), 350.0, "pv-ac", "All units serviced"),
            MaintenanceLog("jl-2", "job-tank", ctx.ago(6, 8), 400.0, "pv-plumb"),
            MaintenanceLog("jl-3", "job-pest", ctx.ago(12, 1), 650.0, "pv-pest"),
            MaintenanceLog("jl-4", "job-gen", ctx.ago(5, 3), 900.0, "pv-gen", "Oil and filters"),
        )
        val reports = listOf(
            ProblemReport("rep-1", HOME, "as-pump", "Water pump is making a loud noise at night", reportedByName = "Rahim Uddin", reportedByStaffId = "staff-driver", date = d(-2), status = ReportStatus.converted, jobId = "job-pump"),
            ProblemReport("rep-2", HOME, "as-fridge", "Fridge water dispenser is leaking", reportedByName = "Lakshmi Perera", reportedByStaffId = "staff-cook", date = today, status = ReportStatus.new),
        )
        val projects = listOf(
            Project(
                id = "prj-garden",
                propertyId = FARM,
                name = "Farm garden landscaping",
                kind = ProjectKind.landscape,
                status = ProjectStatus.inProgress,
                budget = 45000.0,
                start = ctx.ago(1, 20),
                end = d(60),
                quotes = listOf(
                    Quote("q-1", "pv-land", 42000.0, "Includes irrigation", accepted = true),
                    Quote("q-2", null, 51000.0, "Second company"),
                ),
            ),
            Project("prj-facelift", HOME, "House facelift", ProjectKind.facelift, ProjectStatus.planning, 120000.0, notes = "New stone cladding and entrance lighting"),
            Project("prj-roof", HOME, "Roof insulation", ProjectKind.roof, ProjectStatus.idea),
        )

        // ---------- Inventory and shopping ----------
        val inventory = listOf(
            InventoryItem("inv-1", HOME, "Dish soap", unit = "bottles", quantity = 1.0, lowAt = 2.0),
            InventoryItem("inv-2", HOME, "AC filter 20×25", unit = "pcs", quantity = 1.0, lowAt = 2.0, assetId = "as-ac1"),
            InventoryItem("inv-3", HOME, "E27 bulbs 9W", unit = "pcs", quantity = 6.0, lowAt = 4.0),
            InventoryItem("inv-4", HOME, "Basmati rice 10 kg", unit = "bags", quantity = 1.0, lowAt = 1.0),
            InventoryItem("inv-5", HOME, "Drinking water", unit = "cartons", quantity = 5.0, lowAt = 2.0),
            InventoryItem("inv-6", HOME, "Laundry detergent", unit = "bags", quantity = 3.0, lowAt = 1.0),
            InventoryItem("inv-7", FARM, "Palm fertilizer", unit = "bags", quantity = 1.0, lowAt = 2.0),
            InventoryItem("inv-8", FARM, "Diesel", unit = "jerry cans", quantity = 3.0, lowAt = 2.0),
        )
        val shopping = listOf(
            ShoppingItem("sh-1", HOME, "Dish soap", quantity = "2", addedByName = "Lakshmi Perera", inventoryItemId = "inv-1"),
            ShoppingItem("sh-2", HOME, "Tomatoes", quantity = "2 kg", addedByName = "Lakshmi Perera"),
            ShoppingItem("sh-3", HOME, "Fresh milk", quantity = "4", addedByName = YOU),
            ShoppingItem("sh-4", HOME, "AC filter 20×25", quantity = "4", addedByName = YOU, inventoryItemId = "inv-2"),
            ShoppingItem("sh-5", FARM, "Palm fertilizer", quantity = "3 bags", addedByName = "Abdul Kareem", inventoryItemId = "inv-7"),
            ShoppingItem("sh-6", HOME, "Bread", addedByName = YOU, done = true),
        )
        val stockChecks = listOf(
            StockCheck("chk-1", HOME, Iso.instant(ctx.instant.minus(Duration.ofHours(26))), "Lakshmi Perera", "staff-cook"),
        )

        return base.copy(
            documents = base.documents + assetDocuments,
            categories = BuiltIns.categories,
            stores = stores,
            expenses = expenses,
            bills = bills,
            billStatements = billStatements,
            subscriptions = subscriptions,
            budgets = budgets,
            cash = cash,
            assets = assets,
            assetCosts = assetCosts,
            vehicleEvents = vehicleEvents,
            jobs = jobs,
            jobLogs = jobLogs,
            reports = reports,
            providers = providers,
            projects = projects,
            inventory = inventory,
            shopping = shopping,
            stockChecks = stockChecks,
        )
    }

    private fun assets(ctx: SeedContext): List<Asset> {
        fun d(n: Int) = ctx.days(n)
        return listOf(
            Asset(
                id = "as-car1",
                propertyId = HOME,
                type = AssetType.vehicle,
                name = "Family SUV",
                brand = "Toyota",
                model = "Land Cruiser 2022",
                purchaseDate = ctx.yearsAgo(3, 4, 12),
                warrantyEnd = d(95),
                status = AssetStatus.working,
                vehicle = VehicleInfo(
                    plate = "ر س ط 4821",
                    vin = "JTMHV05J804123456",
                    istimaraExpiry = d(38),
                    insuranceCompany = "Motor insurer",
                    insuranceExpiry = d(160),
                    fahasExpiry = d(12),
                    mileage = listOf(
                        MileageEntry(ctx.ago(6, 1), 58200.0),
                        MileageEntry(ctx.ago(3, 1), 61900.0),
                        MileageEntry(ctx.clampToday(ctx.ago(0, 1)), 65400.0),
                    ),
                    oilEveryKm = 5000.0,
                    oilEveryMonths = 6,
                    lastOil = MileageEntry(ctx.ago(4, 10), 60800.0),
                    driverStaffId = "staff-driver",
                ),
                lifeYears = 10.0,
                hue = 0,
            ),
            Asset(
                id = "as-car2",
                propertyId = FARM,
                type = AssetType.vehicle,
                name = "Farm pickup",
                brand = "Toyota",
                model = "Hilux 2019",
                purchaseDate = ctx.yearsAgo(6, 2, 3),
                status = AssetStatus.working,
                vehicle = VehicleInfo(
                    plate = "ح ق ن 1190",
                    istimaraExpiry = d(210),
                    insuranceExpiry = d(25),
                    fahasExpiry = d(140),
                    mileage = listOf(MileageEntry(ctx.ago(1, 5), 148300.0)),
                    oilEveryKm = 5000.0,
                    oilEveryMonths = 6,
                    lastOil = MileageEntry(ctx.ago(2, 18), 146900.0),
                    driverStaffId = "staff-driver",
                ),
                lifeYears = 10.0,
                hue = 5,
            ),
            Asset("as-pump", HOME, AssetType.system, "Water pump", location = "Roof", brand = "Grundfos", model = "CMB 5-46", specs = "1.5 HP booster pump", purchaseDate = ctx.yearsAgo(2, 6, 8), warrantyEnd = d(-40), status = AssetStatus.needsRepair, lifeYears = 8.0, hue = 0),
            Asset("as-tank", HOME, AssetType.system, "Water tank", location = "Roof", specs = "5,000 liters", status = AssetStatus.working, hue = 6),
            Asset("as-heater", HOME, AssetType.system, "Water heater", location = "Upstairs bathroom", brand = "Ariston", specs = "80 liters", purchaseDate = ctx.yearsAgo(1, 9, 2), warrantyEnd = d(400), status = AssetStatus.working, lifeYears = 10.0, hue = 7),
            Asset(
                id = "as-ac1",
                propertyId = HOME,
                type = AssetType.appliance,
                name = "Living room AC",
                location = "Living room",
                brand = "Gree",
                model = "Split unit",
                specs = "18,000 BTU",
                purchaseDate = ctx.yearsAgo(2, 8, 20),
                warrantyEnd = d(480),
                status = AssetStatus.working,
                spareParts = listOf(SparePart("sp-1", "Filter", "20×25×1 in")),
                lifeYears = 12.0,
                hue = 4,
            ),
            Asset("as-fridge", HOME, AssetType.appliance, "Fridge", location = "Kitchen", brand = "Samsung", model = "French door", purchaseDate = ctx.yearsAgo(1, 2, 14), warrantyEnd = d(730), status = AssetStatus.working, lifeYears = 12.0, hue = 1),
            Asset("as-washer", HOME, AssetType.appliance, "Washing machine", location = "Laundry", brand = "LG", specs = "9 kg", purchaseDate = ctx.yearsAgo(4, 1, 9), status = AssetStatus.working, lifeYears = 10.0, hue = 7),
            Asset("as-gen", FARM, AssetType.system, "Generator", location = "Pump house", brand = "Perkins", specs = "20 kVA diesel", purchaseDate = ctx.yearsAgo(5, 0, 1), status = AssetStatus.working, lifeYears = 15.0, hue = 2),
            Asset("as-cctv", HOME, AssetType.electronics, "CCTV recorder", location = "Majlis cabinet", brand = "Hikvision", specs = "8 cameras", purchaseDate = ctx.yearsAgo(1, 0, 3), warrantyEnd = d(360), status = AssetStatus.working, lifeYears = 6.0, hue = 6),
            Asset("as-aqara", HOME, AssetType.smartDevice, "Smart home hub", brand = "Aqara", model = "Hub M3", smart = SmartInfo("Aqara Home", "Matter bridge"), status = AssetStatus.working, hue = 4),
            Asset("as-ha", HOME, AssetType.smartDevice, "Home Assistant", brand = "Home Assistant", model = "Green", smart = SmartInfo("Home Assistant"), status = AssetStatus.working, hue = 6),
            Asset("as-echo", HOME, AssetType.smartDevice, "Kitchen speaker", location = "Kitchen", brand = "Amazon", model = "Echo", smart = SmartInfo("Alexa"), status = AssetStatus.working, hue = 3),
            Asset("as-house", HOME, AssetType.property, "The house", specs = "Villa, 2 floors", notes = "Deed and original drawings in Documents", status = AssetStatus.working, hue = 1),
            Asset("as-wish1", HOME, AssetType.appliance, "Robot vacuum", brand = "Roborock", status = AssetStatus.wishlist, wishlist = WishlistInfo(expectedPrice = 2400.0), hue = 7),
        )
    }
}
