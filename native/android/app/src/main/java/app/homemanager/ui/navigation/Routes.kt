package app.homemanager.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe Navigation Compose routes. Each tab is a nested graph so its back stack is saved and
// restored when switching tabs; screens reachable from several tabs live at the root.

@Serializable object HomeGraph
@Serializable object HomeRoute

@Serializable object StaffGraph
@Serializable object StaffRoute
@Serializable data class StaffFormRoute(val staffId: String? = null)

@Serializable object ShoppingGraph
@Serializable object ShoppingRoute

@Serializable object ExpensesGraph
@Serializable object ExpensesRoute

@Serializable object AssetsGraph
@Serializable object AssetsRoute
@Serializable data class AssetFormRoute(val assetId: String? = null)

@Serializable object MoreGraph
@Serializable object MoreRoute
@Serializable data class MaintenanceRoute(val tab: String? = null)
@Serializable data class JobFormRoute(val jobId: String? = null, val assetId: String? = null)
@Serializable object ProvidersRoute
@Serializable data class ProviderDetailRoute(val providerId: String)
@Serializable data class ProviderFormRoute(val providerId: String? = null)
@Serializable object ProjectsRoute
@Serializable data class ProjectDetailRoute(val projectId: String)
@Serializable data class ProjectFormRoute(val projectId: String? = null)
@Serializable object AppearanceRoute
@Serializable object LanguageRoute
@Serializable object PropertiesRoute
@Serializable object AccountRoute
@Serializable object ActivityRoute
@Serializable object PreviewRoute

// ---- Shared screens (root level) ----
@Serializable data class AssetDetailRoute(val assetId: String)
@Serializable data class StickerRoute(val assetId: String)
@Serializable data class JobDetailRoute(val jobId: String)
@Serializable data class ReportRoute(val assetId: String? = null)
@Serializable data class StockCheckRoute(val propertyId: String, val taskId: String? = null)
@Serializable data class DocumentRoute(val documentId: String)
@Serializable data class DocumentNewRoute(val ownerType: String, val ownerId: String)
@Serializable data class ExpenseFormRoute(val expenseId: String? = null, val qr: String? = null)
@Serializable data class ExpenseDetailRoute(val expenseId: String)
@Serializable object ScanRoute
@Serializable object BudgetsRoute
@Serializable data class BillRoute(val billId: String)
@Serializable object BillNewRoute
@Serializable data class SubscriptionRoute(val subscriptionId: String? = null)
@Serializable data class CashRoute(val staffId: String)
@Serializable data class StoreRoute(val storeId: String? = null)
@Serializable data class LeaveRoute(val staffId: String? = null)
@Serializable object CalendarRoute
@Serializable object TasksRoute
@Serializable data class TaskRoute(val taskId: String? = null, val staffId: String? = null)
@Serializable data class ClearanceRoute(val staffId: String)
@Serializable data class StaffLoginRoute(val staffId: String)
