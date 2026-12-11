package com.tejasjain.noir.network.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SupabaseClientProvider @Inject constructor() {
    val isConfigured: Boolean
        get() = SupabaseConfig.isConfigured

    val client: SupabaseClient? by lazy {
        if (!SupabaseConfig.isConfigured) {
            null
        } else {
            createSupabaseClient(
                supabaseUrl = SupabaseConfig.url,
                supabaseKey = SupabaseConfig.anonKey
            ) {
                install(Auth)
                install(Postgrest)
            }
        }
    }
}
