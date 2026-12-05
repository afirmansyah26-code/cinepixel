package com.idlix.tv.data.repository

import com.idlix.tv.data.api.ApiClient
import com.idlix.tv.data.api.AuthApiService
import com.idlix.tv.data.local.AuthCookieJar
import com.idlix.tv.data.model.ApiErrorResponse
import com.idlix.tv.data.model.AuthLoginResult
import com.idlix.tv.data.model.IdlixUser
import com.idlix.tv.data.model.LoginRequest
import com.idlix.tv.data.model.LogoutRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class AuthRepository(
    private val authApiProvider: () -> AuthApiService = { ApiClient.authApi },
    private val cookieJar: AuthCookieJar = ApiClient.cookieJar,
    private val baseUrlProvider: () -> String = { ApiClient.getBaseUrl() },
    private val baseUrlUpdater: (String) -> Unit = { ApiClient.setBaseUrl(it) },
    private val onSessionCleared: () -> Unit = { IdlixRepository.clearPlaybackCache() }
) {
    val currentUser: StateFlow<IdlixUser?> = cookieJar.currentUser

    private fun updateMirrorIfRedirected(finalUrl: HttpUrl): Boolean {
        val currentParsed = baseUrlProvider().toHttpUrlOrNull() ?: return false
        if (!currentParsed.host.contains("idlix", ignoreCase = true)) return false
        if (!finalUrl.host.contains("idlix", ignoreCase = true)) return false
        if (currentParsed.host.equals(finalUrl.host, ignoreCase = true)) return false
        val newBase = "${ApiClient.originOf(finalUrl)}/"
        baseUrlUpdater(newBase)
        return true
    }

    private fun parseError(rawBody: String?): ApiErrorResponse? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            ApiClient.json.decodeFromString<ApiErrorResponse>(rawBody)
        }.getOrNull()
    }

    suspend fun login(
        identifier: String,
        password: String,
        replaceExistingSessions: Boolean = false
    ): AuthLoginResult = withContext(Dispatchers.IO) {
        val trimmedId = identifier.trim()
        if (trimmedId.isBlank() || password.isBlank()) {
            return@withContext AuthLoginResult.Error("Email/username dan kata sandi wajib diisi.")
        }

        val request = LoginRequest(
            identifier = trimmedId,
            password = password,
            replaceExistingSessions = if (replaceExistingSessions) true else null
        )

        try {
            var response = authApiProvider().login(request)

            // Handle mirror redirect returning 404/405 after POST redirect
            if ((response.code() == 404 || response.code() == 405) &&
                updateMirrorIfRedirected(response.raw().request.url)
            ) {
                response = authApiProvider().login(request)
            }

            if (response.isSuccessful) {
                val user = response.body()?.user
                if (user != null) {
                    cookieJar.setCachedUser(user)
                    IdlixRepository.clearPlaybackCache()
                    return@withContext AuthLoginResult.Success(user)
                }
                // Fallback to /api/auth/me if login set session cookie without returning user payload
                val meResult = refreshMe()
                val meUser = meResult.getOrNull()
                if (meUser != null) {
                    IdlixRepository.clearPlaybackCache()
                    return@withContext AuthLoginResult.Success(meUser)
                }
                return@withContext AuthLoginResult.Error("Login berhasil tetapi data akun tidak ditemukan.")
            }

            val errText = runCatching { response.errorBody()?.string() }.getOrNull()
            val err = parseError(errText)

            if (err?.code == "AUTH_DEVICE_LIMIT_REACHED") {
                return@withContext AuthLoginResult.DeviceLimitReached(
                    limit = err.limit ?: 1,
                    currentCount = err.currentCount ?: (err.limit ?: 1)
                )
            }

            if (response.code() == 429) {
                return@withContext AuthLoginResult.Error(
                    message = err?.error?.takeIf { it.isNotBlank() }
                        ?: "Terlalu banyak percobaan login. Silakan coba lagi nanti.",
                    code = err?.code
                )
            }

            val fallbackMessage = err?.error?.takeIf { it.isNotBlank() }
                ?: "Gagal masuk (HTTP ${response.code()})"
            AuthLoginResult.Error(fallbackMessage, err?.code)
        } catch (e: Exception) {
            AuthLoginResult.Error(e.localizedMessage ?: "Gagal terhubung ke server login.")
        }
    }

    suspend fun refreshMe(): Result<IdlixUser> = withContext(Dispatchers.IO) {
        try {
            var response = authApiProvider().getMe()
            if (response.code() == 404 && updateMirrorIfRedirected(response.raw().request.url)) {
                response = authApiProvider().getMe()
            }

            if (response.isSuccessful) {
                val user = response.body()?.user
                if (user != null) {
                    cookieJar.setCachedUser(user)
                    return@withContext Result.success(user)
                }
                return@withContext Result.failure(Exception("Data akun kosong"))
            }

            if (response.code() == 401) {
                cookieJar.clearAuthSession()
                onSessionCleared()
                return@withContext Result.failure(Exception("Sesi akun telah berakhir"))
            }

            val errText = runCatching { response.errorBody()?.string() }.getOrNull()
            val err = parseError(errText)
            Result.failure(Exception(err?.error?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logout(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            var response = authApiProvider().logout(LogoutRequest())
            if ((response.code() == 404 || response.code() == 405) &&
                updateMirrorIfRedirected(response.raw().request.url)
            ) {
                authApiProvider().logout(LogoutRequest())
            }
        } catch (_: Exception) {
            // Always clear local session even if server call fails
        } finally {
            cookieJar.clearAuthSession()
            onSessionCleared()
        }
        Result.success(Unit)
    }
}
