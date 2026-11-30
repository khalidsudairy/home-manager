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
import app.homemanager.data.store.RemoteRecord
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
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

    /**
     * First Admin of a new household: creates it, then adds the default Home property and the
     * built-in categories as local changes and syncs, so they reach the server right away (web
     * createHousehold: staff point at `prop-home` as their main property, so every device needs it).
     */
    suspend fun createHousehold(householdName: String, yourName: String) {
        val service = auth ?: return
        val householdId = service.createHousehold(householdName, yourName)
        openRemote(householdId, service.currentEmail.orEmpty(), yourName, HouseholdNames(householdName.trim(), ""), isAdmin = true, staffId = null, propertyIds = emptyList())
        seedNewHousehold(store)
        sync?.syncQuietly()
    }

    suspend fun joinWithInvite(code: String, yourName: String) {
        val service = auth ?: return
        val householdId = service.acceptInvite(code, yourName)
        openRemote(householdId, service.currentEmail.orEmpty(), yourName, service.householdNames(householdId), isAdmin = true, staffId = null, propertyIds = emptyList())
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

    companion object {
        /**
         * The default `prop-home` property (name "", kind home, like the web) and the built-in
         * categories, saved as pending changes so the next sync pushes them.
         */
        fun seedNewHousehold(store: HouseholdStore) {
            val empty = BuiltIns.emptyData()
            store.edit {
                upsertAll(Collections.properties, empty.properties)
                upsertAll(Collections.categories, empty.categories)
            }
        }
    }

    /** Sample-data mode: look at the app as a staff member (null goes back to the Admin view). */
    fun previewAsStaff(staffId: String?) {
        settings.update { s -> s.copy(session = s.session?.copy(previewStaffId = staffId), activeProperty = "all") }
    }

    /**
     * Saves the household's names (web saveHouseholdNames): on the server for a connected Admin, then
     * on this device. Throws [AuthFailure] if the server refuses; nothing is changed then.
     */
    suspend fun saveHouseholdNames(name: String, nameAr: String) {
        val session = settings.value.session ?: return
        val householdId = session.householdId
        if (auth != null && householdId != null && session.kind != SessionKind.sample) auth.saveHouseholdNames(householdId, name, nameAr)
        settings.update { it.copy(session = it.session?.copy(householdName = name.trim(), householdNameAr = nameAr.trim())) }
    }

    /** A one-time invite code for another Admin. */
    suspend fun createInvite(): String {
        val service = auth ?: throw AuthFailure.Server("Not connected")
        val householdId = settings.value.session?.householdId ?: throw AuthFailure.Server("Not connected")
        return service.createInvite(householdId)
    }

    /** Create, reset or remove a staff login (the `staff-login` server function). */
    suspend fun staffLogin(action: String, staffId: String, username: String?, pin: String?, propertyIds: List<String>, displayName: String?) =
        (auth ?: throw AuthFailure.Server("Not connected")).staffLogin(action, staffId, username, pin, propertyIds, displayName)

    val isConnected: Boolean
        get() = auth != null && settings.value.session.let { it != null && it.kind != SessionKind.sample }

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
            names = service.householdNames(member.householdId),
            isAdmin = member.isAdmin,
            staffId = member.staffId,
            propertyIds = member.propertyIds,
        )
        if (!member.isAdmin && member.staffId != null) {
            // Staff can't read staff records (they hold salaries), so keep a minimal one from the membership.
            val props = member.propertyIds
            val minimal = buildJsonObject {
                put("id", member.staffId)
                put("name", member.displayName.ifBlank { email })
                put("role", "other")
                put("nationality", "")
                put("startDate", "")
                put("status", "active")
                putJsonArray("propertyIds") { props.forEach { add(JsonPrimitive(it)) } }
                put("mainPropertyId", props.firstOrNull().orEmpty())
                putJsonArray("salaryLevels") {}
                put("hue", 0)
            }
            store.applyRemote(listOf(RemoteRecord("staff", member.staffId, minimal)), null)
        }
        applyRemoteSettings(service)
        sync?.syncQuietly()
        return SignInOutcome.SignedIn
    }

    private fun openRemote(
        householdId: String,
        email: String,
        displayName: String,
        names: HouseholdNames,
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
                    householdName = names.name,
                    householdNameAr = names.nameAr,
                    staffId = staffId,
                    propertyIds = propertyIds,
                    userId = auth?.currentUserId,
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
