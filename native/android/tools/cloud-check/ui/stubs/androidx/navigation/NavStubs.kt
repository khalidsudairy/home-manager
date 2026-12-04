package androidx.navigation

// Check-only stand-ins for Navigation Compose (Google Maven), so AppNavHost.kt is type-checked:
// every route's screen is called with arguments of the right types.
class NavBackStackEntry

class NavGraphBuilder

class NavHostController

inline fun <reified T : Any> NavBackStackEntry.toRoute(): T = throw UnsupportedOperationException("check only")
