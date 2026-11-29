package app.homemanager.sync

import app.homemanager.data.seed.BuiltIns
import app.homemanager.data.settings.Accent
import app.homemanager.data.settings.Lang
import app.homemanager.data.settings.LocalSession
import app.homemanager.data.settings.ModePref
import app.homemanager.data.settings.SessionKind
import app.homemanager.data.settings.SettingsStore
import app.homemanager.data.store.Collections
import app.homemanager.data.store.DataSource
import app.homemanager.data.store.HouseholdStore
import app.homemanager.logic.StaffLogin
import kotlinx.coroutines.CancellationException

/** What the sign-in screen does next. */
sealed interface SignInOutcome {
    data object SignedIn : SignInOutcome
    /** Signed in, but the login has no household yet: create one or join with an invite code. */
    data object NeedsHousehold : SignInOutcome
    /** Sign-up worked; the person must confirm their email before signing in. */
    data object ConfirmEmail : SignInOutcome
}

/**
 * Ties sign-in, the local store and sync together.
 * Without Supabase keys ([auth] is null) every sign-in opens the sample household.
 */
class SessionController(
    private val settings: SettingsStore,
    private val store: HouseholdStore,
    private val auth: AuthService?,
    private val sync: SyncService?,
) {
    val isServerConfigured: Boolean get() = auth != null

    /** Preview: open the sample household (any email works, as in the web preview). */
    fun startSample(email: String = "") {
        if (store.state.value.source != DataSource.sample) store.resetToSample()
        settings.update { it.copy(session = LocalSession(SessionKind.sample, email = email.trim()), activeProperty = "all") }
    }

    suspend fun signInAdmin(email: String, password: String): SignInOutcome {
        val service = auth ?: return SignInOutcome.SignedIn.also { startSample(email) }
        service.signInAdmin(email, password)
        return afterAuth(email)
    }

    suspend fun signUpAdmin(email: String, password: String): SignInOutcome {
        val service = auth ?: return SignInOutcome.SignedIn.also { startSample(email) }
        if (!service.signUpAdmin(email, password)) return SignInOutcome.ConfirmEmail
        return afterAuth(email)
    }

    suspend fun signInStaff(username: String, pin: String): SignInOutcome {
        val service = auth ?: throw AuthFailure.Server("Staff sign-in needs the household server")
        service.signInStaff(username, pin)
        return afterAuth(StaffLogin.emailFor(username))
    }

    suspend fun resetPassword(email: String) {
        auth?.resetPassword(email)
    }

    /** First Admin of a new household: creates it, then adds a Home property and the built-in categories. */
    suspend fun createHousehold(householdName: String, yourName: String) {
        val service = auth ?: return
        val householdId = service.createHousehold(householdName, yourName)
        openRemote(householdId, service.currentEmail.orEmpty(), yourName, householdName, isAdmin = true, staffId = null, propertyIds = emptyList())
        val empty = BuiltIns.emptyData()
        store.edit {
            upsertAll(Collections.properties, empty.properties)
            upsertAll(Collections.categories, empty.categories)
        }
        sync?.syncQuietly()
    }

    suspend fun joinWithInvite(code: String, yourName: String) {
        val service = auth ?: return
        val householdId = service.acceptInvite(code, yourName)
        openRemote(householdId, service.currentEmail.orEmpty(), yourName, service.householdName(householdId), isAdmin = true, staffId = null, propertyIds = emptyList())
        sync?.syncQuietly()
    }

    /** On app start: if Supabase kept a session, make sure the local session matches it. */
    suspend fun restore() {
        val service = auth ?: return
        val current = settings.value.session ?: return
        if (current.kind == SessionKind.sample) return
        try {
            if (service.restoredUserId() == null) {
                settings.update { it.copy(session = null) }
                return
            }
            sync?.syncQuietly()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: keep working with the data on the device.
        }
    }

    suspend fun signOut() {
        auth?.signOut()
        settings.update { it.copy(session = null, activeProperty = "all") }
    }

    /** Saves appearance and language to `user_settings` so they follow the person to other devices. */
    suspend fun pushAppearance(accent: Accent, mode: ModePref, lang: Lang) {
        val service = auth ?: return
        if (settings.value.session?.kind == SessionKind.sample) return
        try {
            service.saveUserSettings(accent.syncValue, mode.name, lang.name)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Tried again the next time the person changes a setting.
        }
    }

    private suspend fun afterAuth(email: String): SignInOutcome {
        val service = auth ?: return SignInOutcome.SignedIn
        val member = service.membership() ?: return SignInOutcome.NeedsHousehold
        openRemote(
            householdId = member.householdId,
            email = email,
            displayName = member.displayName,
            householdName = service.householdName(member.householdId),
            isAdmin = member.isAdmin,
            staffId = member.staffId,
            propertyIds = member.propertyIds,
        )
        applyRemoteSettings(service)
        sync?.syncQuietly()
        return SignInOutcome.SignedIn
    }

    private fun openRemote(
        householdId: String,
        email: String,
        displayName: String,
        householdName: String,
        isAdmin: Boolean,
        staffId: String?,
        propertyIds: List<String>,
    ) {
        store.switchToRemote(householdId)
        settings.update {
            it.copy(
                session = LocalSession(
                    kind = if (isAdmin) SessionKind.admin else SessionKind.staff,
                    email = email.trim(),
                    displayName = displayName,
                    householdId = householdId,
                    householdName = householdName,
                    staffId = staffId,
                    propertyIds = propertyIds,
                ),
                activeProperty = "all",
            )
        }
    }

    private suspend fun applyRemoteSettings(service: AuthService) {
        val row = try {
            service.loadUserSettings()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return
        settings.update { s ->
            s.copy(
                // Keep dynamic color if this device chose it.
                accent = if (s.accent == Accent.dynamic) s.accent else Accent.fromSync(row.accent) ?: s.accent,
                mode = ModePref.entries.firstOrNull { it.name == row.mode } ?: s.mode,
            )
        }
    }
}
