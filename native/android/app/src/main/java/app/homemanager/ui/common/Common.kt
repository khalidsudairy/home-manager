package app.homemanager.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.homemanager.R
import app.homemanager.data.model.Staff
import app.homemanager.data.settings.AppSettings
import app.homemanager.data.settings.LocalSession
import app.homemanager.ui.rememberSettings
import app.homemanager.ui.rememberStoreState

/** True for a property id under the property switcher ("all" matches everything). */
fun inProperty(propertyId: String, active: String): Boolean = active == AppSettings.ALL || propertyId == active

/** Staff visible under the property switcher (port of `inProperty` in store.ts). */
fun staffInProperty(s: Staff, active: String): Boolean = active == AppSettings.ALL || active in s.propertyIds

@Composable
fun rememberIsAdmin(): Boolean = rememberSettings().session?.isAdmin != false

/** The name written into "added by" / "paid by" fields (a staff login: the worker's own name, web useMyName). */
@Composable
fun currentPersonName(): String {
    val session: LocalSession? = rememberSettings().session
    val fallback = stringResource(R.string.you)
    val acting = session?.actingStaffId
    if (acting != null) {
        rememberStoreState().data.staff.firstOrNull { it.id == acting }?.name?.let { return it }
    }
    return session?.displayName?.takeIf { it.isNotBlank() }
        ?: session?.email?.substringBefore('@')?.takeIf { it.isNotBlank() && !it.contains("staff.home-manager") }
        ?: fallback
}

/** The household's name, or "Our Home". */
@Composable
fun householdName(): String = rememberSettings().session?.householdName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.ourHome)

/** The staff member a staff login (or "preview as staff") acts as, else null. */
@Composable
fun actingStaff(): Staff? {
    val id = rememberSettings().session?.actingStaffId ?: return null
    return rememberStoreState().data.staff.firstOrNull { it.id == id }
}
