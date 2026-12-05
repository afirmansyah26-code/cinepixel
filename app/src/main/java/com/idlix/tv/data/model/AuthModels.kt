package com.idlix.tv.data.model

import kotlinx.serialization.Serializable

@Serializable
data class IdlixUser(
    val id: String = "",
    val username: String = "",
    val email: String = "",
    val displayName: String? = null,
    val avatar: String? = null,
    val role: String? = null,
    val emailVerified: Boolean = false,
    val isPremium: Boolean? = null,
    val tier: String? = null,
    val planId: String? = null,
    val planExpiresAt: String? = null
) {
    val effectiveName: String
        get() = displayName?.takeIf { it.isNotBlank() }
            ?: username.takeIf { it.isNotBlank() }
            ?: email.takeIf { it.isNotBlank() }
            ?: "Idlix User"
}

@Serializable
data class LoginRequest(
    val identifier: String,
    val password: String,
    val replaceExistingSessions: Boolean? = null
)

@Serializable
data class LogoutRequest(
    val scope: String = "current"
)

@Serializable
data class AuthMeResponse(
    val user: IdlixUser? = null
)

@Serializable
data class ApiErrorResponse(
    val error: String? = null,
    val code: String? = null,
    val retryAfter: Long? = null,
    val siteKey: String? = null,
    val limit: Int? = null,
    val currentCount: Int? = null
)

sealed interface AuthLoginResult {
    data class Success(val user: IdlixUser) : AuthLoginResult
    data class DeviceLimitReached(val limit: Int, val currentCount: Int) : AuthLoginResult
    data class Error(val message: String, val code: String? = null) : AuthLoginResult
}
