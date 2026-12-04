package app.homemanager.ui.staff

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.ui.components.EmptyState
import app.homemanager.ui.navigation.LocalAppNav
import kotlinx.coroutines.launch

/**
 * Staff list → profile with ListDetailPaneScaffold: one pane on phones (with predictive back from
 * the profile to the list), list and profile side by side on tablets and unfolded foldables.
 */
@Composable
fun StaffListDetail() {
    val nav = LocalAppNav.current
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()
    val selected = navigator.currentDestination?.contentKey
    val singlePane = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Hidden

    // Opened from Home's "Needs attention".
    val pending = nav.pendingStaffId
    LaunchedEffect(pending) {
        if (pending != null) {
            nav.pendingStaffId = null
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, pending)
        }
    }

    // On phones the profile takes the whole screen (no bottom bar), like the web app.
    val hide = singlePane && selected != null
    LaunchedEffect(hide) { nav.hideNavigation = hide }
    DisposableEffect(Unit) { onDispose { nav.hideNavigation = false } }

    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = {
            AnimatedPane {
                StaffListScreen(selectedId = selected) { id ->
                    scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, id) }
                }
            }
        },
        detailPane = {
            AnimatedPane {
                if (selected != null) {
                    StaffProfileScreen(
                        staffId = selected,
                        showBack = singlePane,
                        onBack = { scope.launch { navigator.navigateBack() } },
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyState(Icons.Outlined.Groups, stringResource(R.string.selectStaffMember))
                    }
                }
            }
        },
    )
}
