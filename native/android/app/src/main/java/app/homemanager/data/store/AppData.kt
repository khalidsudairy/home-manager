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
import app.homemanager.logic.StaffData

/** Every collection, typed (mirrors `AllData` in types.ts). */
data class AppData(
    val properties: List<Property> = emptyList(),
    val staff: List<Staff> = emptyList(),
    val payments: List<SalaryPayment> = emptyList(),
    val deductions: List<Deduction> = emptyList(),
    val loans: List<Loan> = emptyList(),
    val benefits: List<Benefit> = emptyList(),
    val documents: List<StaffDocument> = emptyList(),
    val leaves: List<Leave> = emptyList(),
    val clearances: List<Clearance> = emptyList(),
    val tasks: List<StaffTask> = emptyList(),
    val taskCompletions: List<TaskCompletion> = emptyList(),
    val categories: List<Category> = emptyList(),
    val stores: List<Store> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val bills: List<Bill> = emptyList(),
    val billStatements: List<BillStatement> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val cash: List<CashTransaction> = emptyList(),
    val assets: List<Asset> = emptyList(),
    val assetCosts: List<AssetCost> = emptyList(),
    val vehicleEvents: List<VehicleEvent> = emptyList(),
    val jobs: List<MaintenanceJob> = emptyList(),
    val jobLogs: List<MaintenanceLog> = emptyList(),
    val reports: List<ProblemReport> = emptyList(),
    val providers: List<Provider> = emptyList(),
    val projects: List<Project> = emptyList(),
    val inventory: List<InventoryItem> = emptyList(),
    val shopping: List<ShoppingItem> = emptyList(),
    val stockChecks: List<StockCheck> = emptyList(),
) {
    val staffData: StaffData
        get() = StaffData(staff, payments, deductions, loans, benefits, documents)
}
