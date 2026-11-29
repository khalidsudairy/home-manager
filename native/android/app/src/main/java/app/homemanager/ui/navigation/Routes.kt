package app.homemanager.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe Navigation Compose routes. Each tab is a nested graph so its back stack is saved
// and restored when switching tabs.

@Serializable object HomeGraph
@Serializable object HomeRoute

@Serializable object StaffGraph
@Serializable object StaffRoute
@Serializable data class StaffFormRoute(val staffId: String? = null)

@Serializable object ShoppingGraph
@Serializable object ShoppingRoute
@Serializable data class StockCheckRoute(val propertyId: String)

@Serializable object ExpensesGraph
@Serializable object ExpensesRoute
@Serializable data class ExpenseFormRoute(val expenseId: String? = null)
@Serializable object StoresRoute

@Serializable object AssetsGraph
@Serializable object AssetsRoute
@Serializable data class AssetDetailRoute(val assetId: String)
@Serializable data class AssetFormRoute(val assetId: String? = null)

@Serializable object MoreGraph
@Serializable object MoreRoute
@Serializable object MaintenanceRoute
@Serializable data class JobDetailRoute(val jobId: String)
@Serializable data class JobFormRoute(val jobId: String? = null)
@Serializable object ProvidersRoute
@Serializable data class ProviderDetailRoute(val providerId: String)
@Serializable data class ProviderFormRoute(val providerId: String? = null)
@Serializable object ProjectsRoute
@Serializable data class ProjectDetailRoute(val projectId: String)
@Serializable data class ProjectFormRoute(val projectId: String? = null)
@Serializable object AppearanceRoute
@Serializable object LanguageRoute
@Serializable object PropertiesRoute
