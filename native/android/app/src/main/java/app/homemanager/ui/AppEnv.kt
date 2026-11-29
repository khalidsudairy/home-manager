package app.homemanager.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.homemanager.data.actions.HouseActions
import app.homemanager.data.actions.StaffActions
import app.homemanager.data.settings.AppSettings
import app.homemanager.data.settings.SettingsStore
import app.homemanager.data.store.HouseholdStore
import app.homemanager.data.store.StoreState
import app.homemanager.logic.Dates
import app.homemanager.sync.Autocorrect
import app.homemanager.sync.FileStore
import app.homemanager.data.actions.ExpenseActions
import kotlinx.coroutines.flow.MutableStateFlow
import app.homemanager.sync.SessionController
import app.homemanager.sync.SyncService
import app.homemanager.ui.platform.PlatformServices

/** Everything the screens use, provided once at the root (see MainActivity). */
class AppEnv(
    val store: HouseholdStore,
    val settings: SettingsStore,
    val staffActions: StaffActions,
    val houseActions: HouseActions,
    val expenseActions: ExpenseActions,
    val session: SessionController,
    val sync: SyncService?,
    val files: FileStore,
    val autocorrect: Autocorrect,
    val platform: PlatformServices,
    /** Asset ids from scanned QR stickers (homemanager://assets/<id>), opened by the shell. */
    val deepLinks: MutableStateFlow<String?> = MutableStateFlow(null),
)

val LocalAppEnv = staticCompositionLocalOf<AppEnv> { error("AppEnv not provided") }

@Composable
fun rememberStoreState(): StoreState {
    val state by LocalAppEnv.current.store.state.collectAsStateWithLifecycle()
    return state
}

@Composable
fun rememberSettings(): AppSettings {
    val settings by LocalAppEnv.current.settings.settings.collectAsStateWithLifecycle()
    return settings
}

/** Today's date, fixed for the life of the screen. */
@Composable
fun rememberToday(): String = remember { Dates.todayIso() }
