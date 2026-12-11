package com.tejasjain.noir.domain.model

sealed interface AuthState {
    data object Unconfigured : AuthState
    data object SignedOut : AuthState
    data class SignedIn(
        val userId: String,
        val email: String?,
        val displayName: String?
    ) : AuthState
}
