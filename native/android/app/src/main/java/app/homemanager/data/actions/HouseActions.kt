package app.homemanager.data.actions

import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetCost
import app.homemanager.data.model.AssetPhoto
import app.homemanager.data.model.AssetStatus
import app.homemanager.data.model.Expense
import app.homemanager.data.model.ExpenseLinks
import app.homemanager.data.model.ExpenseMethod
import app.homemanager.data.model.ExpenseSource
import app.homemanager.data.model.ExpenseStatus
import app.homemanager.data.model.Id
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.MaintenanceLog
import app.homemanager.data.model.MileageEntry
import app.homemanager.data.model.ProblemReport
import app.homemanager.data.model.Project
import app.homemanager.data.model.Provider
import app.homemanager.data.model.Quote
import app.homemanager.data.model.ReportStatus
import app.homemanager.data.model.ShoppingItem
import app.homemanager.data.model.SparePart
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StaffTaskKind
import app.homemanager.data.model.StaffTaskRepeat
import app.homemanager.data.model.StockCheck
import app.homemanager.data.model.StoredFile
import app.homemanager.data.model.TaskCompletion
import app.homemanager.data.model.VehicleEvent
import app.homemanager.data.model.VehicleEventKind
import app.homemanager.data.seed.BuiltIns
import app.homemanager.data.store.Collections
import app.homemanager.data.store.HouseholdStore
import app.homemanager.logic.AssetMath
import app.homemanager.logic.Dates
import app.homemanager.logic.Ids
import app.homemanager.logic.InventoryLogic
import app.homemanager.logic.Iso
import app.homemanager.logic.StaffExtras
import app.homemanager.logic.StockRules
import java.time.Instant
import java.time.LocalDate

/** Assets, maintenance, reports, providers, projects, stock and shopping (the web screens' store calls). */
class HouseActions(
    private val store: HouseholdStore,
    private val now: () -> Instant = { Instant.now() },
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    private fun todayIso() = Dates.toIsoDate(today())

    /** Adds the built-in categories if the household has none (first sign-in to a new household). */
    fun ensureBuiltInCategories() {
        if (store.data.categories.isNotEmpty()) return
        store.edit { upsertAll(Collections.categories, BuiltIns.categories) }
    }

    // ---------- Assets ----------

    fun saveAsset(asset: Asset, purchasePrice: Double?) {
        store.edit {
            upsert(Collections.assets, asset)
            val existing = store.data.assetCosts.firstOrNull { it.assetId == asset.id }
            if (purchasePrice != null || existing != null) {
                upsert(Collections.assetCosts, (existing ?: AssetCost(Ids.newId("cost"), asset.id)).copy(purchasePrice = purchasePrice))
            }
        }
    }

    fun deleteAsset(id: Id) = store.delete(Collections.assets, id)

    fun addPart(assetId: Id, name: String, spec: String?) = store.modify(Collections.assets, assetId) { a ->
        a.copy(spareParts = a.spareParts.orEmpty() + SparePart(Ids.newId("sp"), name.trim(), spec?.trim()?.ifEmpty { null }))
    }

    /** A spare part on the shopping list (once, like the web: by name among open items). */
    fun partToShopping(asset: Asset, name: String, byName: String) {
        if (store.data.shopping.any { !it.done && it.name.equals(name, ignoreCase = true) }) return
        store.upsert(Collections.shopping, ShoppingItem(Ids.newId("sh"), asset.propertyId, name, addedByName = byName))
    }

    /** "Oil changed today" at the latest odometer reading. */
    fun oilDone(assetId: Id) = store.modify(Collections.assets, assetId) { a ->
        val v = a.vehicle ?: return@modify a
        a.copy(vehicle = v.copy(lastOil = MileageEntry(todayIso(), AssetMath.latestKm(a) ?: 0.0)))
    }

    fun addReading(assetId: Id, date: IsoDate, km: Double) = store.modify(Collections.assets, assetId) { a ->
        val v = a.vehicle ?: return@modify a
        a.copy(vehicle = v.copy(mileage = v.mileage + MileageEntry(date, Math.round(km).toDouble())))
    }

    fun addVehicleEvent(assetId: Id, kind: VehicleEventKind, date: IsoDate, amount: Double?, note: String?) =
        store.upsert(Collections.vehicleEvents, VehicleEvent(Ids.newId("ve"), assetId, kind, date, amount, note?.trim()?.ifEmpty { null }))

    fun addPhotos(assetId: Id, photos: List<AssetPhoto>) = store.modify(Collections.assets, assetId) { a ->
        a.copy(photos = a.photos.orEmpty() + photos)
    }

    fun makeCover(assetId: Id, photoId: Id) = store.modify(Collections.assets, assetId) { a ->
        val photos = a.photos.orEmpty()
        val p = photos.firstOrNull { it.id == photoId } ?: return@modify a
        a.copy(photos = listOf(p) + photos.filter { it.id != photoId })
    }

    fun removePhoto(assetId: Id, photoId: Id) = store.modify(Collections.assets, assetId) { a ->
        a.copy(photos = a.photos.orEmpty().filter { it.id != photoId })
    }

    fun newPhoto(file: StoredFile, id: Id = Ids.newId("ph")) =
        AssetPhoto(id, todayIso(), file.path, file.dataUrl, file.mime, file.size)

    // ---------- Problem reports and maintenance ----------

    fun sendReport(propertyId: Id, assetId: Id?, description: String, original: String?, byName: String, staffId: Id?, photo: StoredFile?, id: Id = Ids.newId("rep")) =
        store.upsert(
            Collections.reports,
            ProblemReport(
                id = id,
                propertyId = propertyId,
                assetId = assetId,
                description = description,
                descriptionOriginal = original,
                reportedByName = byName,
                reportedByStaffId = staffId,
                date = todayIso(),
                status = ReportStatus.new,
                photo = photo,
            ),
        )

    /** Turns a report into a repair job; a working asset is marked "needs repair". Returns the job id. */
    fun convertReport(r: ProblemReport): Id {
        val job = MaintenanceJob(Ids.newId("job"), r.propertyId, r.assetId, r.description, JobKind.repair, status = JobStatus.open, reportId = r.id)
        store.edit {
            upsert(Collections.jobs, job)
            upsert(Collections.reports, r.copy(status = ReportStatus.converted, jobId = job.id))
            r.assetId?.let { id ->
                modify(Collections.assets, id) { a -> if (a.status == AssetStatus.working) a.copy(status = AssetStatus.needsRepair) else a }
            }
        }
        return job.id
    }

    fun dismissReport(r: ProblemReport) = store.upsert(Collections.reports, r.copy(status = ReportStatus.dismissed))

    fun saveJob(job: MaintenanceJob) = store.upsert(Collections.jobs, job)

    fun deleteJob(id: Id) = store.delete(Collections.jobs, id)

    /**
     * Job done (port of maintenance/[id].tsx): optional expense (maintenance, bank), a log entry,
     * the next due date for recurring jobs (else done), and a repaired asset back to "working".
     */
    fun completeJob(jobId: Id, day: IsoDate, cost: Double?, note: String?, asExpense: Boolean) {
        val job = store.data.jobs.firstOrNull { it.id == jobId } ?: return
        store.edit {
            var expenseId: Id? = null
            if (cost != null && cost > 0 && asExpense) {
                expenseId = Ids.newId("exp")
                upsert(
                    Collections.expenses,
                    Expense(
                        id = expenseId,
                        date = day,
                        amount = cost,
                        categoryId = "cat-maintenance",
                        propertyId = job.propertyId,
                        method = ExpenseMethod.bank,
                        paidByName = ExpenseActions.YOU,
                        status = ExpenseStatus.approved,
                        source = ExpenseSource.manual,
                        note = job.title,
                        links = ExpenseLinks(assetId = job.assetId, jobId = job.id),
                    ),
                )
            }
            upsert(Collections.jobLogs, MaintenanceLog(Ids.newId("jl"), job.id, day, cost?.takeIf { it > 0 }, job.providerId, note?.trim()?.ifEmpty { null }, expenseId))
            val next = AssetMath.nextDueAfter(job, day)
            upsert(Collections.jobs, if (next != null) job.copy(nextDue = next, status = JobStatus.open) else job.copy(status = JobStatus.done))
            val assetId = job.assetId
            if (job.kind == JobKind.repair && assetId != null) {
                modify(Collections.assets, assetId) { a -> if (a.status != AssetStatus.working) a.copy(status = AssetStatus.working) else a }
            }
        }
    }

    // ---------- Providers and projects ----------

    fun saveProvider(provider: Provider) = store.upsert(Collections.providers, provider)

    fun deleteProvider(id: Id) = store.delete(Collections.providers, id)

    fun saveProject(project: Project) = store.upsert(Collections.projects, project)

    fun deleteProject(id: Id) = store.delete(Collections.projects, id)

    fun addQuote(projectId: Id, providerId: Id?, amount: Double, note: String?) =
        store.modify(Collections.projects, projectId) { p ->
            p.copy(quotes = p.quotes + Quote(Ids.newId("q"), providerId, amount, note?.trim()?.ifEmpty { null }))
        }

    fun acceptQuote(projectId: Id, quoteId: Id) =
        store.modify(Collections.projects, projectId) { p -> p.copy(quotes = p.quotes.map { it.copy(accepted = it.id == quoteId) }) }

    // ---------- Stock and shopping (port of src/data/inventory.ts) ----------

    /** Saves an item; if it is at or below its low level it goes on the shopping list (once). */
    fun saveInventory(item: InventoryItem, addedBy: String) {
        store.edit {
            upsert(Collections.inventory, item)
            autoShop(this, item, addedBy)
        }
    }

    fun deleteInventory(id: Id) = store.delete(Collections.inventory, id)

    /** Set a stock count (never below 0). Falling to the low level puts it on the list. */
    fun setStockQuantity(item: InventoryItem, quantity: Double, byName: String) =
        saveInventory(item.copy(quantity = maxOf(0.0, quantity)), byName)

    fun changeQuantity(itemId: Id, delta: Double, addedBy: String) {
        val item = store.data.inventory.firstOrNull { it.id == itemId } ?: return
        setStockQuantity(item, item.quantity + delta, addedBy)
    }

    /**
     * Finishes a stock count: saves changed (or low) items, records a stock check, and ticks the
     * stock-check task it came from.
     */
    fun finishStockCheck(propertyId: Id, counts: Map<Id, Double>, byName: String, staffId: Id? = null, taskId: Id? = null) {
        store.edit {
            for (item in store.data.inventory.filter { it.propertyId == propertyId }) {
                val q = counts[item.id] ?: item.quantity
                if (q != item.quantity || q <= item.lowAt) {
                    val updated = item.copy(quantity = maxOf(0.0, q))
                    upsert(Collections.inventory, updated)
                    autoShop(this, updated, byName)
                }
            }
            upsert(Collections.stockChecks, StockCheck(Ids.newId("chk"), propertyId, Iso.instant(now()), byName, staffId))
            val day = todayIso()
            if (taskId != null && StaffExtras.isDone(current(Collections.taskCompletions), taskId, day) == null) {
                upsert(Collections.taskCompletions, TaskCompletion(Ids.newId("tc"), taskId, day, byName))
            }
        }
    }

    fun lastStockCheck(propertyId: Id?): StockCheck? = StockRules.lastCheck(store.data.stockChecks, propertyId)

    /** "I'm going shopping": asks the right person to check the stock today. Returns who, or null. */
    fun requestStockCheck(propertyId: Id, title: String): Staff? {
        val checker = StockRules.pickChecker(store.data.staff, store.data.tasks, propertyId) ?: return null
        val day = todayIso()
        val already = store.data.tasks.any { it.kind == StaffTaskKind.stockCheck && it.repeat == StaffTaskRepeat.once && it.dueDate == day && it.staffId == checker.id && it.active }
        if (!already) {
            store.upsert(Collections.tasks, StaffTask(Ids.newId("task"), checker.id, propertyId, title, StaffTaskRepeat.once, dueDate = day, active = true, kind = StaffTaskKind.stockCheck))
        }
        return checker
    }

    fun addShopping(propertyId: Id, name: String, quantity: String?, addedBy: String, inventoryItemId: Id? = null, original: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (InventoryLogic.isOnList(store.data.shopping, propertyId, trimmed, inventoryItemId)) return
        store.upsert(
            Collections.shopping,
            ShoppingItem(Ids.newId("sh"), propertyId, trimmed, original, quantity?.trim()?.ifEmpty { null }, addedBy, false, inventoryItemId),
        )
    }

    fun setBought(id: Id, done: Boolean) = store.modify(Collections.shopping, id) { it.copy(done = done) }

    fun toggleShopping(id: Id) = store.modify(Collections.shopping, id) { it.copy(done = !it.done) }

    fun deleteShopping(id: Id) = store.delete(Collections.shopping, id)

    /** Puts every low item (at one property, or all) on the list. Returns how many were added. */
    fun addLowItemsToShopping(propertyId: Id?, addedBy: String): Int {
        var added = 0
        store.edit {
            for (item in store.data.inventory.filter { propertyId == null || it.propertyId == propertyId }) {
                if (autoShop(this, item, addedBy)) added++
            }
        }
        return added
    }

    /** The auto-shopping rule: an item at or below `lowAt` goes on the list unless it is already there. */
    private fun autoShop(tx: HouseholdStore.Transaction, item: InventoryItem, addedBy: String): Boolean {
        if (!InventoryLogic.isLow(item)) return false
        if (InventoryLogic.isOnList(tx.current(Collections.shopping), item.propertyId, item.name, item.id)) return false
        tx.upsert(Collections.shopping, ShoppingItem(Ids.newId("sh"), item.propertyId, item.name, addedByName = addedBy, inventoryItemId = item.id))
        return true
    }
}
