package app.homemanager.data.store

import app.homemanager.data.model.Asset
import app.homemanager.data.model.AssetCost
import app.homemanager.data.model.Benefit
import app.homemanager.data.model.Bill
import app.homemanager.data.model.BillStatement
import app.homemanager.data.model.Budget
import app.homemanager.data.model.CashTransaction
import app.homemanager.data.model.Category
import app.homemanager.data.model.Clearance
import app.homemanager.data.model.Deduction
import app.homemanager.data.model.Expense
import app.homemanager.data.model.Id
import app.homemanager.data.model.InventoryItem
import app.homemanager.data.model.Leave
import app.homemanager.data.model.Loan
import app.homemanager.data.model.MaintenanceJob
import app.homemanager.data.model.MaintenanceLog
import app.homemanager.data.model.ProblemReport
import app.homemanager.data.model.Project
import app.homemanager.data.model.Property
import app.homemanager.data.model.Provider
import app.homemanager.data.model.SalaryPayment
import app.homemanager.data.model.ShoppingItem
import app.homemanager.data.model.Staff
import app.homemanager.data.model.StaffDocument
import app.homemanager.data.model.StaffTask
import app.homemanager.data.model.StockCheck
import app.homemanager.data.model.Store
import app.homemanager.data.model.Subscription
import app.homemanager.data.model.TaskCompletion
import app.homemanager.data.model.VehicleEvent
import kotlinx.serialization.KSerializer

/**
 * One synced collection: its state key (as in the web app), its `collection` value in Supabase
 * `records` (COLLECTIONS in types.ts), and how to read/write it in [AppData].
 */
class Coll<T : Any>(
    val key: String,
    val remote: String,
    val serializer: KSerializer<T>,
    val idOf: (T) -> Id,
    val get: (AppData) -> List<T>,
    val put: (AppData, List<T>) -> AppData,
)

object Collections {
    val properties = Coll("properties", "properties", Property.serializer(), { it.id }, { it.properties }, { d, l -> d.copy(properties = l) })
    val staff = Coll("staff", "staff", Staff.serializer(), { it.id }, { it.staff }, { d, l -> d.copy(staff = l) })
    val payments = Coll("payments", "salary_payments", SalaryPayment.serializer(), { it.id }, { it.payments }, { d, l -> d.copy(payments = l) })
    val deductions = Coll("deductions", "deductions", Deduction.serializer(), { it.id }, { it.deductions }, { d, l -> d.copy(deductions = l) })
    val loans = Coll("loans", "loans", Loan.serializer(), { it.id }, { it.loans }, { d, l -> d.copy(loans = l) })
    val benefits = Coll("benefits", "benefits", Benefit.serializer(), { it.id }, { it.benefits }, { d, l -> d.copy(benefits = l) })
    val documents = Coll("documents", "documents", StaffDocument.serializer(), { it.id }, { it.documents }, { d, l -> d.copy(documents = l) })
    val leaves = Coll("leaves", "leaves", Leave.serializer(), { it.id }, { it.leaves }, { d, l -> d.copy(leaves = l) })
    val clearances = Coll("clearances", "clearances", Clearance.serializer(), { it.id }, { it.clearances }, { d, l -> d.copy(clearances = l) })
    val tasks = Coll("tasks", "staff_tasks", StaffTask.serializer(), { it.id }, { it.tasks }, { d, l -> d.copy(tasks = l) })
    val taskCompletions = Coll("taskCompletions", "task_completions", TaskCompletion.serializer(), { it.id }, { it.taskCompletions }, { d, l -> d.copy(taskCompletions = l) })
    val categories = Coll("categories", "categories", Category.serializer(), { it.id }, { it.categories }, { d, l -> d.copy(categories = l) })
    val stores = Coll("stores", "stores", Store.serializer(), { it.id }, { it.stores }, { d, l -> d.copy(stores = l) })
    val expenses = Coll("expenses", "expenses", Expense.serializer(), { it.id }, { it.expenses }, { d, l -> d.copy(expenses = l) })
    val bills = Coll("bills", "bills", Bill.serializer(), { it.id }, { it.bills }, { d, l -> d.copy(bills = l) })
    val billStatements = Coll("billStatements", "bill_statements", BillStatement.serializer(), { it.id }, { it.billStatements }, { d, l -> d.copy(billStatements = l) })
    val subscriptions = Coll("subscriptions", "subscriptions", Subscription.serializer(), { it.id }, { it.subscriptions }, { d, l -> d.copy(subscriptions = l) })
    val budgets = Coll("budgets", "budgets", Budget.serializer(), { it.id }, { it.budgets }, { d, l -> d.copy(budgets = l) })
    val cash = Coll("cash", "cash_transactions", CashTransaction.serializer(), { it.id }, { it.cash }, { d, l -> d.copy(cash = l) })
    val assets = Coll("assets", "assets", Asset.serializer(), { it.id }, { it.assets }, { d, l -> d.copy(assets = l) })
    val assetCosts = Coll("assetCosts", "asset_costs", AssetCost.serializer(), { it.id }, { it.assetCosts }, { d, l -> d.copy(assetCosts = l) })
    val vehicleEvents = Coll("vehicleEvents", "vehicle_events", VehicleEvent.serializer(), { it.id }, { it.vehicleEvents }, { d, l -> d.copy(vehicleEvents = l) })
    val jobs = Coll("jobs", "maintenance_jobs", MaintenanceJob.serializer(), { it.id }, { it.jobs }, { d, l -> d.copy(jobs = l) })
    val jobLogs = Coll("jobLogs", "maintenance_logs", MaintenanceLog.serializer(), { it.id }, { it.jobLogs }, { d, l -> d.copy(jobLogs = l) })
    val reports = Coll("reports", "problem_reports", ProblemReport.serializer(), { it.id }, { it.reports }, { d, l -> d.copy(reports = l) })
    val providers = Coll("providers", "providers", Provider.serializer(), { it.id }, { it.providers }, { d, l -> d.copy(providers = l) })
    val projects = Coll("projects", "projects", Project.serializer(), { it.id }, { it.projects }, { d, l -> d.copy(projects = l) })
    val inventory = Coll("inventory", "inventory_items", InventoryItem.serializer(), { it.id }, { it.inventory }, { d, l -> d.copy(inventory = l) })
    val shopping = Coll("shopping", "shopping_items", ShoppingItem.serializer(), { it.id }, { it.shopping }, { d, l -> d.copy(shopping = l) })
    val stockChecks = Coll("stockChecks", "stock_checks", StockCheck.serializer(), { it.id }, { it.stockChecks }, { d, l -> d.copy(stockChecks = l) })

    val all: List<Coll<*>> = listOf(
        properties, staff, payments, deductions, loans, benefits, documents, leaves, clearances, tasks,
        taskCompletions, categories, stores, expenses, bills, billStatements, subscriptions, budgets, cash,
        assets, assetCosts, vehicleEvents, jobs, jobLogs, reports, providers, projects, inventory, shopping,
        stockChecks,
    )

    private val byRemote: Map<String, Coll<*>> = all.associateBy { it.remote }

    fun byRemote(remote: String): Coll<*>? = byRemote[remote]
}
