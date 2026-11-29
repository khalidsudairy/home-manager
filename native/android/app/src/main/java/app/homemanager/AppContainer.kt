package app.homemanager

import android.content.Context
import app.homemanager.data.actions.HouseActions
import app.homemanager.data.actions.StaffActions
import app.homemanager.data.settings.SettingsStore
import app.homemanager.data.store.HouseholdStore
import app.homemanager.platform.AndroidPlatform
import app.homemanager.platform.AtomicTextFile
import app.homemanager.platform.LocalFiles
import app.homemanager.sync.AuthService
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

    val env = AppEnv(
        store = store,
        settings = settings,
        staffActions = StaffActions(store),
        houseActions = HouseActions(store),
        session = session,
        sync = sync,
        uploader = client?.let { FileUploader(it) },
        platform = AndroidPlatform(app, LocalFiles(app)),
    )
}
