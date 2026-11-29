package app.homemanager.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import app.homemanager.ui.assets.AssetDetailScreen
import app.homemanager.ui.assets.AssetFormScreen
import app.homemanager.ui.assets.AssetsScreen
import app.homemanager.ui.expenses.ExpenseFormScreen
import app.homemanager.ui.expenses.ExpensesScreen
import app.homemanager.ui.expenses.StoresScreen
import app.homemanager.ui.home.HomeScreen
import app.homemanager.ui.more.JobDetailScreen
import app.homemanager.ui.more.JobFormScreen
import app.homemanager.ui.more.MaintenanceScreen
import app.homemanager.ui.more.MoreScreen
import app.homemanager.ui.more.ProjectDetailScreen
import app.homemanager.ui.more.ProjectFormScreen
import app.homemanager.ui.more.ProjectsScreen
import app.homemanager.ui.more.ProviderDetailScreen
import app.homemanager.ui.more.ProviderFormScreen
import app.homemanager.ui.more.ProvidersScreen
import app.homemanager.ui.settings.AppearanceScreen
import app.homemanager.ui.settings.LanguageScreen
import app.homemanager.ui.settings.PropertiesScreen
import app.homemanager.ui.shopping.ShoppingScreen
import app.homemanager.ui.shopping.StockCheckScreen
import app.homemanager.ui.staff.StaffFormScreen
import app.homemanager.ui.staff.StaffListDetail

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
            composable<StockCheckRoute> { StockCheckScreen(it.toRoute<StockCheckRoute>().propertyId) }
        }
        navigation<ExpensesGraph>(startDestination = ExpensesRoute) {
            composable<ExpensesRoute> { ExpensesScreen() }
            composable<ExpenseFormRoute> { ExpenseFormScreen(it.toRoute<ExpenseFormRoute>().expenseId) }
            composable<StoresRoute> { StoresScreen() }
        }
        navigation<AssetsGraph>(startDestination = AssetsRoute) {
            composable<AssetsRoute> { AssetsScreen() }
            composable<AssetDetailRoute> { AssetDetailScreen(it.toRoute<AssetDetailRoute>().assetId) }
            composable<AssetFormRoute> { AssetFormScreen(it.toRoute<AssetFormRoute>().assetId) }
        }
        navigation<MoreGraph>(startDestination = MoreRoute) {
            composable<MoreRoute> { MoreScreen() }
            composable<MaintenanceRoute> { MaintenanceScreen() }
            composable<JobDetailRoute> { JobDetailScreen(it.toRoute<JobDetailRoute>().jobId) }
            composable<JobFormRoute> { JobFormScreen(it.toRoute<JobFormRoute>().jobId) }
            composable<ProvidersRoute> { ProvidersScreen() }
            composable<ProviderDetailRoute> { ProviderDetailScreen(it.toRoute<ProviderDetailRoute>().providerId) }
            composable<ProviderFormRoute> { ProviderFormScreen(it.toRoute<ProviderFormRoute>().providerId) }
            composable<ProjectsRoute> { ProjectsScreen() }
            composable<ProjectDetailRoute> { ProjectDetailScreen(it.toRoute<ProjectDetailRoute>().projectId) }
            composable<ProjectFormRoute> { ProjectFormScreen(it.toRoute<ProjectFormRoute>().projectId) }
            composable<AppearanceRoute> { AppearanceScreen() }
            composable<LanguageRoute> { LanguageScreen() }
            composable<PropertiesRoute> { PropertiesScreen() }
        }
    }
}
