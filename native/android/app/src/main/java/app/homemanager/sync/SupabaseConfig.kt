package app.homemanager.sync

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

/** Supabase project settings, from local.properties via BuildConfig. Empty means "sample data only". */
data class SupabaseConfig(val url: String, val anonKey: String) {
    val isConfigured: Boolean get() = url.isNotBlank() && anonKey.isNotBlank()
}

object SupabaseFactory {
    const val BUCKET = "household-files"

    fun create(config: SupabaseConfig): SupabaseClient =
        createSupabaseClient(supabaseUrl = config.url, supabaseKey = config.anonKey) {
            install(Auth)
            install(Postgrest)
            install(Storage)
            install(Functions)
        }
}
