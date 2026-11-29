package app.homemanager.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

enum class Tab { home, staff, shopping, expenses, assets, more }

/** Navigation actions shared by every screen. */
class AppNav(val controller: NavHostController) {
    /** A staff member to open when the Staff tab shows (set from Home's "Needs attention"). */
    var pendingStaffId by mutableStateOf<String?>(null)

    /** True while a single-pane detail wants the whole screen (hides the bottom bar on phones). */
    var hideNavigation by mutableStateOf(false)

    fun go(route: Any) = controller.navigate(route)

    fun back() {
        controller.popBackStack()
    }

    /** Opens [route] in place of the current screen (the web's router.replace). */
    fun replace(route: Any) {
        controller.popBackStack()
        controller.navigate(route)
    }

    fun switchTab(tab: Tab) {
        val graph: Any = when (tab) {
            Tab.home -> HomeGraph
            Tab.staff -> StaffGraph
            Tab.shopping -> ShoppingGraph
            Tab.expenses -> ExpensesGraph
            Tab.assets -> AssetsGraph
            Tab.more -> MoreGraph
        }
        controller.navigate(graph) {
            popUpTo(controller.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openStaff(staffId: String) {
        pendingStaffId = staffId
        switchTab(Tab.staff)
    }
}

val LocalAppNav = staticCompositionLocalOf<AppNav> { error("AppNav not provided") }
