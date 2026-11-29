package app.homemanager.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.window.core.layout.WindowWidthSizeClass
import app.homemanager.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.homemanager.data.settings.LocalSession
import app.homemanager.data.settings.SessionKind
import app.homemanager.ui.LocalAppEnv
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState
import app.homemanager.ui.theme.HomeTheme
import kotlin.reflect.KClass

private data class TabSpec(val tab: Tab, val graph: KClass<*>, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val HOME = TabSpec(Tab.home, HomeGraph::class, R.string.tabHome, Icons.Outlined.Home, Icons.Filled.Home)
private val STAFF = TabSpec(Tab.staff, StaffGraph::class, R.string.tabStaff, Icons.Outlined.Groups, Icons.Filled.Groups)
private val SHOPPING = TabSpec(Tab.shopping, ShoppingGraph::class, R.string.tabShopping, Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart)
private val EXPENSES = TabSpec(Tab.expenses, ExpensesGraph::class, R.string.tabExpenses, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong)
private val ASSETS = TabSpec(Tab.assets, AssetsGraph::class, R.string.tabAssets, Icons.Outlined.Inventory2, Icons.Filled.Inventory2)
private val MORE = TabSpec(Tab.more, MoreGraph::class, R.string.tabMore, Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz)

/**
 * The signed-in app: a bottom bar on phones, a navigation rail on medium widths and a permanent
 * drawer on expanded widths (window size classes via currentWindowAdaptiveInfo()).
 * Staff logins get Shopping instead of Staff (they never see salaries).
 */
@Composable
fun AppShell(session: LocalSession) {
    val controller = rememberNavController()
    val nav = remember(controller) { AppNav(controller) }
    val tabs = if (session.isAdmin) listOf(HOME, STAFF, EXPENSES, ASSETS, MORE) else listOf(HOME, SHOPPING, EXPENSES, ASSETS, MORE)

    val entry by controller.currentBackStackEntryAsState()
    var lastTab by remember { mutableStateOf(Tab.home) }
    // Screens outside the visible tabs (e.g. Shopping opened from More) keep the last tab selected.
    val current = tabs.firstOrNull { spec -> entry?.destination?.hierarchy?.any { it.hasRoute(spec.graph) } == true }?.tab ?: lastTab
    SideEffect { lastTab = current }

    val adaptiveInfo = currentWindowAdaptiveInfo()
    val layoutType = when {
        nav.hideNavigation -> NavigationSuiteType.None
        adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.EXPANDED -> NavigationSuiteType.NavigationDrawer
        else -> NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
    }
    val bg = HomeTheme.colors.bg

    val env = LocalAppEnv.current
    val state = rememberStoreState()
    // Who the activity log names: the staff member's own name, else the Admin's name or email.
    val actor = if (session.kind == SessionKind.staff) {
        state.data.staff.firstOrNull { it.id == session.staffId }?.name ?: stringResource(R.string.staffBadge)
    } else {
        session.displayName.ifBlank { session.email }.ifBlank { stringResource(R.string.you) }
    }
    SideEffect { env.store.actor = actor }

    // A scanned QR sticker opens its asset.
    val link by env.deepLinks.collectAsStateWithLifecycle()
    LaunchedEffect(link) {
        val id = link ?: return@LaunchedEffect
        env.deepLinks.value = null
        if (state.data.assets.any { it.id == id }) nav.go(AssetDetailRoute(id))
    }

    // Reminders: ask once for the notification permission, then check every day.
    val settings = rememberSettings()
    val askNotifications = env.platform.rememberNotificationPermission { granted ->
        env.settings.update { it.copy(askedNotifications = true) }
        if (granted) env.platform.scheduleReminders()
    }
    LaunchedEffect(Unit) {
        if (settings.askedNotifications) env.platform.scheduleReminders() else askNotifications()
    }

    CompositionLocalProvider(LocalAppNav provides nav) {
        NavigationSuiteScaffold(
            navigationSuiteItems = {
                for (spec in tabs) {
                    val selected = spec.tab == current
                    item(
                        selected = selected,
                        onClick = { if (!selected) nav.switchTab(spec.tab) },
                        icon = { Icon(if (selected) spec.selectedIcon else spec.icon, contentDescription = null) },
                        label = { Text(stringResource(spec.label)) },
                    )
                }
            },
            layoutType = layoutType,
            navigationSuiteColors = NavigationSuiteDefaults.colors(
                navigationBarContainerColor = bg,
                navigationRailContainerColor = bg,
                navigationDrawerContainerColor = bg,
            ),
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    AppNavHost(nav)
                }
                // "Previewing as Lakshmi · Exit staff preview" (web TabBar banner).
                val previewing = session.previewStaffId?.let { id -> state.data.staff.firstOrNull { it.id == id } }
                if (previewing != null) {
                    Surface(
                        color = HomeTheme.colors.ink,
                        contentColor = HomeTheme.colors.bg,
                        modifier = Modifier.fillMaxWidth().clickable {
                            env.session.previewAsStaff(null)
                            nav.switchTab(Tab.home)
                        },
                    ) {
                        Text(
                            "${stringResource(R.string.staffPreviewBanner, previewing.name)} · ${stringResource(R.string.exitStaffPreview)}",
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}
