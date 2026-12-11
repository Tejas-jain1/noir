package com.tejasjain.noir.domain.repository

import com.tejasjain.noir.domain.model.AuthState
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>
    val isConfigured: Boolean
    suspend fun signInWithEmail(email: String, password: String): Result<Unit>
    suspend fun signUpWithEmail(email: String, password: String, displayName: String): Result<Unit>
    suspend fun signOut(): Result<Unit>
}
