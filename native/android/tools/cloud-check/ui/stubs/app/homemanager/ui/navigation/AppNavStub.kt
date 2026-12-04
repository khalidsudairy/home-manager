package app.homemanager.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import app.homemanager.data.settings.LocalSession

// Check-only replacement for AppNav.kt / AppShell.kt / AppNavHost.kt (same public surface).
enum class Tab { home, staff, shopping, expenses, assets, more }

class AppNav {
    val controller = androidx.navigation.NavHostController()
    var pendingStaffId by mutableStateOf<String?>(null)
    var hideNavigation by mutableStateOf(false)
    fun go(route: Any) {}
    fun back() {}
    fun replace(route: Any) {}
    fun switchTab(tab: Tab) {}
    fun openStaff(staffId: String) {}
}

val LocalAppNav = staticCompositionLocalOf<AppNav> { error("AppNav not provided") }

@Composable
fun AppShell(session: LocalSession) {}
