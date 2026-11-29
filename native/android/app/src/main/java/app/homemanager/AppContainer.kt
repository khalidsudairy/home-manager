package app.homemanager

import android.content.Context
import app.homemanager.data.actions.HouseActions
import app.homemanager.data.actions.StaffActions
import app.homemanager.data.settings.SettingsStore
import app.homemanager.data.store.HouseholdStore
import app.homemanager.platform.AndroidPlatform
import app.homemanager.platform.AtomicTextFile
import app.homemanager.platform.MediaFiles
import app.homemanager.sync.AuthService
import app.homemanager.sync.Autocorrect
import app.homemanager.sync.FileStore
import app.homemanager.data.actions.ExpenseActions
import app.homemanager.data.store.DataSource
import app.homemanager.sync.FileUploader
import app.homemanager.sync.SessionController
import app.homemanager.sync.SupabaseConfig
import app.homemanager.sync.SupabaseFactory
import app.homemanager.sync.SupabaseRecordsApi
import app.homemanager.sync.SyncService
import app.homemanager.ui.AppEnv
import java.io.File

/** Builds the app's objects once. Supabase parts exist only when keys are set in local.properties. */
class AppContainer(context: Context) {
    private val app = context.applicationContext

    val config = SupabaseConfig(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
    private val client = if (config.isConfigured) SupabaseFactory.create(config) else null

    val settings = SettingsStore(AtomicTextFile(File(app.filesDir, "settings.json")))
    val store = HouseholdStore(AtomicTextFile(File(app.filesDir, "household.json")))
    val sync: SyncService? = client?.let { SyncService(SupabaseRecordsApi(it), store) }
    private val auth: AuthService? = client?.let { AuthService(it) }
    val session = SessionController(settings, store, auth, sync)

    /** Supabase household id while signed in to a real account (null for sample data). */
    private fun cloudHousehold(): String? = store.state.value.let { if (it.source == DataSource.remote) it.householdId else null }

    val env = AppEnv(
        store = store,
        settings = settings,
        staffActions = StaffActions(store),
        houseActions = HouseActions(store),
        expenseActions = ExpenseActions(store),
        session = session,
        sync = sync,
        files = FileStore(client?.let { FileUploader(it) }, ::cloudHousehold),
        autocorrect = Autocorrect(client) { cloudHousehold() != null },
        platform = AndroidPlatform(app, MediaFiles(app)),
    )
}
