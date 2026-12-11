package com.tejasjain.noir.data.repository

import com.tejasjain.noir.domain.model.AuthState
import com.tejasjain.noir.domain.repository.AuthRepository
import com.tejasjain.noir.network.supabase.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val supabaseProvider: SupabaseClientProvider
) : AuthRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _authState = MutableStateFlow<AuthState>(
        if (supabaseProvider.isConfigured) AuthState.SignedOut else AuthState.Unconfigured
    )
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    override val isConfigured: Boolean
        get() = supabaseProvider.isConfigured

    init {
        val client = supabaseProvider.client
        if (client != null) {
            scope.launch {
                client.auth.sessionStatus.collect { status ->
                    _authState.value = when (status) {
                        is SessionStatus.Authenticated -> {
                            val user = status.session.user
                            AuthState.SignedIn(
                                userId = user?.id ?: "",
                                email = user?.email,
                                displayName = user?.userMetadata
                                    ?.get("display_name")
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                            )
                        }
                        else -> AuthState.SignedOut
                    }
                }
            }
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<Unit> = runCatching {
        val client = supabaseProvider.client ?: error("Supabase credentials are not configured.")
        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<Unit> = runCatching {
        val client = supabaseProvider.client ?: error("Supabase credentials are not configured.")
        client.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject {
                put("display_name", displayName.trim())
            }
        }
    }

    override suspend fun signOut(): Result<Unit> = runCatching {
        val client = supabaseProvider.client ?: return@runCatching
        client.auth.signOut()
    }
}
