package app.homemanager.data.actions

import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetCost
import app.homemanager.data.model.Expense
import app.homemanager.data.model.Id
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.model.IsoDate
import app.homemanager.data.model.JobKind
import app.homemanager.data.model.JobStatus
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.MaintenanceLog
import app.homemanager.data.model.Project
import app.homemanager.data.model.Provider
import app.homemanager.data.model.Quote
import app.homemanager.data.model.ShoppingItem
import app.homemanager.data.model.StockCheck
import app.homemanager.data.model.Store
import app.homemanager.data.seed.BuiltIns
import app.homemanager.data.store.Collections
import app.homemanager.data.store.HouseholdStore
import app.homemanager.logic.Ids
import app.homemanager.logic.InventoryLogic
import app.homemanager.logic.MaintenanceLogic
import java.time.Instant

/** Changes for Expenses, Assets, Maintenance, Providers, Projects, Inventory and Shopping. */
class HouseActions(
    private val store: HouseholdStore,
    private val now: () -> Instant = { Instant.now() },
) {

    // ---------- Expenses ----------

    fun saveExpense(expense: Expense) = store.upsert(Collections.expenses, expense)

    fun deleteExpense(id: Id) = store.delete(Collections.expenses, id)

    /** Finds a store by name or alias (case-insensitive), or adds a new one. */
    fun storeFor(name: String, defaultCategoryId: Id?): Id? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val existing = store.data.stores.firstOrNull { s ->
            s.name.equals(trimmed, ignoreCase = true) || s.aliases.orEmpty().any { it.equals(trimmed, ignoreCase = true) }
        }
        if (existing != null) return existing.id
        val id = Ids.newId("store")
        store.upsert(Collections.stores, Store(id, trimmed, "store", STORE_COLORS[store.data.stores.size % STORE_COLORS.size], defaultCategoryId))
        return id
    }

    fun saveStore(s: Store) = store.upsert(Collections.stores, s)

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
                upsert(
                    Collections.assetCosts,
                    (existing ?: AssetCost(Ids.newId("cost"), asset.id)).copy(purchasePrice = purchasePrice),
                )
            }
        }
    }

    // ---------- Maintenance ----------

    fun saveJob(job: MaintenanceJob) = store.upsert(Collections.jobs, job)

    /** Logs a job as done. Recurring jobs move to their next due date; repairs close. */
    fun completeJob(jobId: Id, doneOn: IsoDate, cost: Double?, note: String?) {
        val job = store.data.jobs.firstOrNull { it.id == jobId } ?: return
        store.edit {
            upsert(
                Collections.jobLogs,
                MaintenanceLog(Ids.newId("log"), jobId, doneOn, cost, job.providerId, note?.trim()?.ifEmpty { null }),
            )
            val updated = if (job.kind == JobKind.recurring) {
                job.copy(nextDue = MaintenanceLogic.nextDueAfter(job, doneOn) ?: job.nextDue, status = JobStatus.scheduled)
            } else {
                job.copy(status = JobStatus.done)
            }
            upsert(Collections.jobs, updated)
        }
    }

    // ---------- Providers and projects ----------

    fun saveProvider(provider: Provider) = store.upsert(Collections.providers, provider)

    fun saveProject(project: Project) = store.upsert(Collections.projects, project)

    fun addQuote(projectId: Id, providerId: Id?, amount: Double, note: String?) =
        store.modify(Collections.projects, projectId) { p ->
            p.copy(quotes = p.quotes + Quote(Ids.newId("quote"), providerId, amount, note?.trim()?.ifEmpty { null }))
        }

    fun acceptQuote(projectId: Id, quoteId: Id) =
        store.modify(Collections.projects, projectId) { p ->
            p.copy(quotes = p.quotes.map { it.copy(accepted = if (it.id == quoteId) true else null) })
        }

    // ---------- Inventory and shopping ----------

    /** Saves an item; if it is at or below its low level it goes on the shopping list. */
    fun saveInventory(item: InventoryItem, addedBy: String) {
        store.edit {
            upsert(Collections.inventory, item)
            autoShop(this, item, addedBy)
        }
    }

    fun changeQuantity(itemId: Id, delta: Double, addedBy: String) {
        val item = store.data.inventory.firstOrNull { it.id == itemId } ?: return
        saveInventory(item.copy(quantity = maxOf(0.0, item.quantity + delta)), addedBy)
    }

    /**
     * Finishes a stock count at a property: saves the counted quantities, puts items that are now
     * low on the shopping list, and records a [StockCheck] ("Stock checked 2 hours ago by …").
     */
    fun finishStockCheck(propertyId: Id, counts: Map<Id, Double>, byName: String, staffId: Id? = null) {
        store.edit {
            for (item in store.data.inventory.filter { it.propertyId == propertyId }) {
                val counted = counts[item.id] ?: continue
                val updated = item.copy(quantity = maxOf(0.0, counted))
                if (updated != item) upsert(Collections.inventory, updated)
                autoShop(this, updated, byName)
            }
            upsert(Collections.stockChecks, StockCheck(Ids.newId("chk"), propertyId, now().toString(), byName, staffId))
        }
    }

    fun lastStockCheck(propertyId: Id?): StockCheck? =
        store.data.stockChecks.filter { propertyId == null || it.propertyId == propertyId }.maxByOrNull { it.at }

    fun addShopping(propertyId: Id, name: String, quantity: String?, addedBy: String, inventoryItemId: Id? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (InventoryLogic.isOnList(store.data.shopping, propertyId, trimmed, inventoryItemId)) return
        store.upsert(
            Collections.shopping,
            ShoppingItem(Ids.newId("shop"), propertyId, trimmed, quantity = quantity?.trim()?.ifEmpty { null }, addedByName = addedBy, inventoryItemId = inventoryItemId),
        )
    }

    fun toggleShopping(id: Id) = store.modify(Collections.shopping, id) { it.copy(done = !it.done) }

    fun deleteShopping(id: Id) = store.delete(Collections.shopping, id)

    /** Puts every low inventory item (at one property, or all) on the shopping list. Returns how many were added. */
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
        tx.upsert(Collections.shopping, ShoppingItem(Ids.newId("shop"), item.propertyId, item.name, addedByName = addedBy, inventoryItemId = item.id))
        return true
    }

    companion object {
        val STORE_COLORS = listOf("#E0312B", "#00804A", "#0057A8", "#F2A900", "#7B2FA6", "#0F9585", "#6A6A6A")
    }
}
