package app.homemanager.sync

import app.homemanager.logic.StaffLogin
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import app.homemanager.data.json.AppJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.putJsonArray
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A row of `household_members` for the signed-in login. */
@Serializable
data class Membership(
    @SerialName("household_id") val householdId: String,
    val role: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("staff_id") val staffId: String? = null,
    @SerialName("property_ids") val propertyIds: List<String> = emptyList(),
) {
    val isAdmin: Boolean get() = role == "admin"
}

@Serializable
private data class HouseholdRow(val id: String, val name: String = "", @SerialName("name_ar") val nameAr: String = "")

/** The household's name and its optional Arabic name. */
data class HouseholdNames(val name: String, val nameAr: String)

@Serializable
private data class InviteRow(val code: String)

/** `user_settings` row: appearance and language per login. */
@Serializable
data class UserSettingsRow(
    @SerialName("user_id") val userId: String? = null,
    val accent: String = "coral",
    val mode: String = "system",
    val lang: String = "en",
)

/** Why a sign-in step failed, in words the UI can map to a message. */
sealed class AuthFailure(message: String) : Exception(message) {
    class InvalidCredentials : AuthFailure("Invalid login credentials")
    class Network(cause: Throwable) : AuthFailure(cause.message ?: "Network error")
    class Server(message: String) : AuthFailure(message)
}

/**
 * Admin email + password and Staff username + 6-digit PIN (docs/DATA_MODEL.md "Sign-in").
 * Every call throws [AuthFailure] on failure.
 */
class AuthService(private val client: SupabaseClient) {

    /** Waits until a saved session has been loaded, then returns the user id, if signed in. */
    suspend fun restoredUserId(): String? {
        client.auth.sessionStatus.first { it !is SessionStatus.Initializing }
        return client.auth.currentUserOrNull()?.id
    }

    val currentEmail: String? get() = client.auth.currentUserOrNull()?.email

    val currentUserId: String? get() = client.auth.currentUserOrNull()?.id

    suspend fun signInAdmin(email: String, password: String) = call {
        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    /** Creates an Admin login. Returns false when the project requires email confirmation first. */
    suspend fun signUpAdmin(email: String, password: String): Boolean = call {
        client.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        client.auth.currentSessionOrNull() != null
    }

    suspend fun signInStaff(username: String, pin: String) = call {
        client.auth.signInWith(Email) {
            this.email = StaffLogin.emailFor(username)
            this.password = pin
        }
    }

    suspend fun resetPassword(email: String) = call { client.auth.resetPasswordForEmail(email.trim()) }

    suspend fun signOut() {
        try {
            client.auth.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Signed out locally even if the server call failed.
        }
    }

    /** The household this login belongs to, or null if it has none yet. */
    suspend fun membership(): Membership? = call {
        val userId = client.auth.currentUserOrNull()?.id ?: return@call null
        client.from("household_members").select {
            filter { eq("user_id", userId) }
        }.decodeSingleOrNull<Membership>()
    }

    /** `households.name` and `name_ar`, loaded at sign-in (web signInWithEmail). */
    suspend fun householdNames(householdId: String): HouseholdNames = call {
        val row = client.from("households").select {
            filter { eq("id", householdId) }
        }.decodeSingleOrNull<HouseholdRow>()
        HouseholdNames(row?.name.orEmpty(), row?.nameAr.orEmpty())
    }

    /** `rpc('create_household', {household_name, admin_name})` → new household id. */
    suspend fun createHousehold(householdName: String, adminName: String): String = call {
        client.postgrest.rpc(
            "create_household",
            buildJsonObject {
                put("household_name", householdName.trim())
                put("admin_name", adminName.trim())
            },
        ).decodeAs<String>()
    }

    /** `rpc('accept_invite', {invite_code, member_name})` → household id. */
    suspend fun acceptInvite(code: String, memberName: String): String = call {
        client.postgrest.rpc(
            "accept_invite",
            buildJsonObject {
                put("invite_code", code.trim())
                put("member_name", memberName.trim())
            },
        ).decodeAs<String>()
    }

    suspend fun loadUserSettings(): UserSettingsRow? = call {
        val userId = client.auth.currentUserOrNull()?.id ?: return@call null
        client.from("user_settings").select { filter { eq("user_id", userId) } }.decodeSingleOrNull<UserSettingsRow>()
    }

    suspend fun saveUserSettings(accent: String?, mode: String, lang: String) = call {
        val userId = client.auth.currentUserOrNull()?.id ?: return@call
        val previous = client.from("user_settings").select { filter { eq("user_id", userId) } }.decodeSingleOrNull<UserSettingsRow>()
        client.from("user_settings").upsert(
            UserSettingsRow(userId, accent ?: previous?.accent ?: "coral", mode, lang),
        ) { onConflict = "user_id" }
    }

    // ---------- Admins and staff logins ----------

    /** A one-time invite code for another Admin (`household_invites`, 14 days). */
    suspend fun createInvite(householdId: String): String = call {
        client.from("household_invites").insert(buildJsonObject { put("household_id", householdId) }) {
            select(Columns.list("code"))
        }.decodeSingle<InviteRow>().code
    }

    /** Both household names (web saveHouseholdNames). RLS lets only Admins update `households`. */
    suspend fun saveHouseholdNames(householdId: String, name: String, nameAr: String) = call {
        client.from("households").update(
            buildJsonObject {
                put("name", name.trim())
                put("name_ar", nameAr.trim())
            },
        ) {
            filter { eq("id", householdId) }
        }
        Unit
    }

    /**
     * Create, reset or remove a staff login through the `staff-login` function (port of staffLogin in
     * src/sync/auth.ts). Returns the response JSON; throws [AuthFailure.Server] with its `error`.
     */
    suspend fun staffLogin(
        action: String,
        staffId: String,
        username: String? = null,
        pin: String? = null,
        propertyIds: List<String> = emptyList(),
        displayName: String? = null,
    ): JsonObject = call {
        val text = client.functions.invoke(
            "staff-login",
            body = buildJsonObject {
                put("action", action)
                put("staffId", staffId)
                if (username != null) put("username", StaffLogin.normalizeUsername(username))
                if (pin != null) put("pin", pin)
                putJsonArray("propertyIds") { propertyIds.forEach { add(JsonPrimitive(it)) } }
                if (displayName != null) put("displayName", displayName)
            },
        ).bodyAsText()
        val json = try {
            AppJson.parseToJsonElement(text).jsonObject
        } catch (_: Exception) {
            JsonObject(emptyMap())
        }
        (json["error"] as? JsonPrimitive)?.content?.let { throw AuthFailure.Server(it) }
        json
    }

    private suspend fun <T> call(block: suspend () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpRequestException) {
            throw AuthFailure.Network(e)
        } catch (e: RestException) {
            val text = listOfNotNull(e.error, e.description).joinToString(": ")
            if (text.contains("invalid", ignoreCase = true) && text.contains("credential", ignoreCase = true)) {
                throw AuthFailure.InvalidCredentials()
            }
            throw AuthFailure.Server(text.ifEmpty { e.message ?: "Server error" })
        }
}
