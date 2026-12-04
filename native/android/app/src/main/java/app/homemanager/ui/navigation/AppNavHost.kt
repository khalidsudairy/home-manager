package app.homemanager.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import app.homemanager.ui.assets.AssetDetailScreen
import app.homemanager.ui.assets.AssetFormScreen
import app.homemanager.ui.assets.AssetsScreen
import app.homemanager.ui.assets.StickerScreen
import app.homemanager.ui.documents.DocumentNewScreen
import app.homemanager.ui.documents.DocumentScreen
import app.homemanager.ui.expenses.BillNewScreen
import app.homemanager.ui.expenses.BillScreen
import app.homemanager.ui.expenses.BudgetsScreen
import app.homemanager.ui.expenses.CashScreen
import app.homemanager.ui.expenses.ExpenseDetailScreen
import app.homemanager.ui.expenses.ExpenseFormScreen
import app.homemanager.ui.expenses.ExpensesScreen
import app.homemanager.ui.expenses.ScanScreen
import app.homemanager.ui.expenses.StoreFormScreen
import app.homemanager.ui.expenses.SubscriptionScreen
import app.homemanager.ui.home.HomeScreen
import app.homemanager.ui.more.JobDetailScreen
import app.homemanager.ui.more.JobFormScreen
import app.homemanager.ui.more.MaintenanceScreen
import app.homemanager.ui.more.MaintenanceSegment
import app.homemanager.ui.more.MoreScreen
import app.homemanager.ui.more.ProjectDetailScreen
import app.homemanager.ui.more.ProjectFormScreen
import app.homemanager.ui.more.ProjectsScreen
import app.homemanager.ui.more.ProviderDetailScreen
import app.homemanager.ui.more.ProviderFormScreen
import app.homemanager.ui.more.ProvidersScreen
import app.homemanager.ui.more.ReportScreen
import app.homemanager.ui.settings.AccountScreen
import app.homemanager.ui.settings.ActivityScreen
import app.homemanager.ui.settings.AppearanceScreen
import app.homemanager.ui.settings.LanguageScreen
import app.homemanager.ui.settings.PreviewScreen
import app.homemanager.ui.settings.PropertiesScreen
import app.homemanager.ui.shopping.ShoppingScreen
import app.homemanager.ui.shopping.StockCheckScreen
import app.homemanager.ui.staff.CalendarScreen
import app.homemanager.ui.staff.ClearanceScreen
import app.homemanager.ui.staff.LeaveScreen
import app.homemanager.ui.staff.StaffFormScreen
import app.homemanager.ui.staff.StaffListDetail
import app.homemanager.ui.staff.StaffLoginScreen
import app.homemanager.ui.staff.TaskFormScreen
import app.homemanager.ui.staff.TasksScreen

@Composable
fun AppNavHost(nav: AppNav) {
    NavHost(navController = nav.controller, startDestination = HomeGraph) {
        navigation<HomeGraph>(startDestination = HomeRoute) {
            composable<HomeRoute> { HomeScreen() }
        }
        navigation<StaffGraph>(startDestination = StaffRoute) {
            composable<StaffRoute> { StaffListDetail() }
            composable<StaffFormRoute> { StaffFormScreen(it.toRoute<StaffFormRoute>().staffId) }
        }
        navigation<ShoppingGraph>(startDestination = ShoppingRoute) {
            composable<ShoppingRoute> { ShoppingScreen() }
        }
        navigation<ExpensesGraph>(startDestination = ExpensesRoute) {
            composable<ExpensesRoute> { ExpensesScreen() }
        }
        navigation<AssetsGraph>(startDestination = AssetsRoute) {
            composable<AssetsRoute> { AssetsScreen() }
            composable<AssetFormRoute> { AssetFormScreen(it.toRoute<AssetFormRoute>().assetId) }
        }
        navigation<MoreGraph>(startDestination = MoreRoute) {
            composable<MoreRoute> { MoreScreen() }
            composable<MaintenanceRoute> { MaintenanceScreen(it.toRoute<MaintenanceRoute>().tab?.let { t -> MaintenanceSegment.entries.firstOrNull { s -> s.name == t } } ?: MaintenanceSegment.due) }
            composable<JobFormRoute> { it.toRoute<JobFormRoute>().let { r -> JobFormScreen(r.jobId, r.assetId) } }
            composable<ProvidersRoute> { ProvidersScreen() }
            composable<ProviderDetailRoute> { ProviderDetailScreen(it.toRoute<ProviderDetailRoute>().providerId) }
            composable<ProviderFormRoute> { ProviderFormScreen(it.toRoute<ProviderFormRoute>().providerId) }
            composable<ProjectsRoute> { ProjectsScreen() }
            composable<ProjectDetailRoute> { ProjectDetailScreen(it.toRoute<ProjectDetailRoute>().projectId) }
            composable<ProjectFormRoute> { ProjectFormScreen(it.toRoute<ProjectFormRoute>().projectId) }
            composable<AppearanceRoute> { AppearanceScreen() }
            composable<LanguageRoute> { LanguageScreen() }
            composable<PropertiesRoute> { PropertiesScreen() }
            composable<AccountRoute> { AccountScreen() }
            composable<ActivityRoute> { ActivityScreen() }
            composable<PreviewRoute> { PreviewScreen() }
        }
        // Screens opened from several tabs.
        composable<AssetDetailRoute> { AssetDetailScreen(it.toRoute<AssetDetailRoute>().assetId) }
        composable<StickerRoute> { StickerScreen(it.toRoute<StickerRoute>().assetId) }
        composable<JobDetailRoute> { JobDetailScreen(it.toRoute<JobDetailRoute>().jobId) }
        composable<ReportRoute> { ReportScreen(it.toRoute<ReportRoute>().assetId) }
        composable<StockCheckRoute> { it.toRoute<StockCheckRoute>().let { r -> StockCheckScreen(r.propertyId, r.taskId) } }
        composable<DocumentRoute> { DocumentScreen(it.toRoute<DocumentRoute>().documentId) }
        composable<DocumentNewRoute> { it.toRoute<DocumentNewRoute>().let { r -> DocumentNewScreen(r.ownerType, r.ownerId) } }
        composable<ExpenseFormRoute> { it.toRoute<ExpenseFormRoute>().let { r -> ExpenseFormScreen(r.expenseId, r.qr) } }
        composable<ExpenseDetailRoute> { ExpenseDetailScreen(it.toRoute<ExpenseDetailRoute>().expenseId) }
        composable<ScanRoute> { ScanScreen() }
        composable<BudgetsRoute> { BudgetsScreen() }
        composable<BillRoute> { BillScreen(it.toRoute<BillRoute>().billId) }
        composable<BillNewRoute> { BillNewScreen() }
        composable<SubscriptionRoute> { SubscriptionScreen(it.toRoute<SubscriptionRoute>().subscriptionId) }
        composable<CashRoute> { CashScreen(it.toRoute<CashRoute>().staffId) }
        composable<StoreRoute> { StoreFormScreen(it.toRoute<StoreRoute>().storeId) }
        composable<LeaveRoute> { LeaveScreen(it.toRoute<LeaveRoute>().staffId) }
        composable<CalendarRoute> { CalendarScreen() }
        composable<TasksRoute> { TasksScreen() }
        composable<TaskRoute> { it.toRoute<TaskRoute>().let { r -> TaskFormScreen(r.taskId, r.staffId) } }
        composable<ClearanceRoute> { ClearanceScreen(it.toRoute<ClearanceRoute>().staffId) }
        composable<StaffLoginRoute> { StaffLoginScreen(it.toRoute<StaffLoginRoute>().staffId) }
    }
}
