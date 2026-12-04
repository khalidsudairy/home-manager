package app.homemanager.data.settings

import app.homemanager.data.json.AppJson
import app.homemanager.data.store.TextFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

/** The 8 accents from docs/DESIGN.md, plus Android 12+ dynamic color (kept on this device only). */
@Serializable
enum class Accent {
    coral, tangerine, green, teal, ocean, indigo, plum, graphite, dynamic;

    /** Value for Supabase `user_settings.accent`; dynamic color is Android-only and isn't synced. */
    val syncValue: String? get() = if (this == dynamic) null else name

    companion object {
        val DESIGN = listOf(coral, tangerine, green, teal, ocean, indigo, plum, graphite)
        fun fromSync(value: String?): Accent? = DESIGN.firstOrNull { it.name == value }
    }
}

@Serializable
enum class ModePref { system, light, dark }

@Serializable
enum class Lang { en, ar }

@Serializable
enum class SessionKind { sample, admin, staff }

/** Who is signed in on this device. */
@Serializable
data class LocalSession(
    val kind: SessionKind,
    val email: String = "",
    val displayName: String = "",
    val householdId: String? = null,
    val householdName: String = "",
    /** Optional Arabic name (`households.name_ar`), used in Arabic text such as the clearance letter. */
    val householdNameAr: String = "",
    /** For staff logins: their `staff` record and the properties they work at. */
    val staffId: String? = null,
    val propertyIds: List<String> = emptyList(),
    /** Sample-data mode only: an Admin looking at the app as this staff member sees it. */
    val previewStaffId: String? = null,
    /** Supabase auth user id (for receipt paths). */
    val userId: String? = null,
) {
    val isAdmin: Boolean get() = kind != SessionKind.staff && previewStaffId == null

    /** The staff record this session acts as, if any. */
    val actingStaffId: String? get() = previewStaffId ?: staffId
}

@Serializable
data class AppSettings(
    /** The 9:00 phone reminders (More › Reminders), off by default; Admins only. Same setting as iOS. */
    val remindersEnabled: Boolean = false,
    val accent: Accent = Accent.coral,
    val mode: ModePref = ModePref.system,
    /** Mirrors the per-app language (AppCompat keeps the real value). */
    val lang: Lang = Lang.en,
    /** Property switcher: a property id or [ALL]. */
    val activeProperty: String = ALL,
    val session: LocalSession? = null,
) {
    companion object {
        const val ALL = "all"
    }
}

class SettingsStore(private val file: TextFile) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val value: AppSettings get() = _settings.value

    fun update(change: (AppSettings) -> AppSettings) {
        _settings.update(change)
        try {
            file.write(AppJson.encodeToString(AppSettings.serializer(), _settings.value))
        } catch (_: Exception) {
            // Not saved; the app keeps working with the value in memory.
        }
    }

    private fun load(): AppSettings {
        val text = try {
            file.read()
        } catch (_: Exception) {
            null
        } ?: return AppSettings()
        return try {
            AppJson.decodeFromString(AppSettings.serializer(), text)
        } catch (_: IllegalArgumentException) {
            AppSettings()
        }
    }
}
