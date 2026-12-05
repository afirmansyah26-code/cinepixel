package com.idlix.tv.ui.screens.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.idlix.tv.IdlixTvApp
import com.idlix.tv.R
import com.idlix.tv.data.model.AuthLoginResult
import com.idlix.tv.data.model.IdlixUser
import com.idlix.tv.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DeviceLimitPromptState(
    val limit: Int,
    val currentCount: Int,
    val identifier: String,
    val password: String
)

data class AccountUiState(
    val user: IdlixUser? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val statusMessage: String? = null,
    val deviceLimitPrompt: DeviceLimitPromptState? = null
)

class AccountViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState(user = authRepository.currentUser.value))
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _uiState.value = _uiState.value.copy(user = user)
            }
        }
    }

    fun login(
        identifier: String,
        password: String,
        replaceExistingSessions: Boolean = false
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null,
                statusMessage = null,
                deviceLimitPrompt = null
            )
            when (val result = authRepository.login(identifier, password, replaceExistingSessions)) {
                is AuthLoginResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        user = result.user,
                        isLoading = false,
                        error = null,
                        statusMessage = IdlixTvApp.str(
                            R.string.status_signed_in_as,
                            "Signed in as ${result.user.effectiveName}",
                            result.user.effectiveName
                        )
                    )
                }
                is AuthLoginResult.DeviceLimitReached -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        deviceLimitPrompt = DeviceLimitPromptState(
                            limit = result.limit,
                            currentCount = result.currentCount,
                            identifier = identifier,
                            password = password
                        )
                    )
                }
                is AuthLoginResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = result.message
                    )
                }
            }
        }
    }

    fun confirmReplaceExistingSessions() {
        val prompt = _uiState.value.deviceLimitPrompt ?: return
        login(
            identifier = prompt.identifier,
            password = prompt.password,
            replaceExistingSessions = true
        )
    }

    fun dismissDeviceLimitPrompt() {
        _uiState.value = _uiState.value.copy(deviceLimitPrompt = null)
    }

    fun refreshSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, statusMessage = null)
            val result = authRepository.refreshMe()
            result.onSuccess { user ->
                _uiState.value = _uiState.value.copy(
                    user = user,
                    isLoading = false,
                    statusMessage = IdlixTvApp.str(
                        R.string.status_session_active_as,
                        "Session active (${user.effectiveName})",
                        user.effectiveName
                    )
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = err.localizedMessage ?: IdlixTvApp.str(
                        R.string.error_refresh_session,
                        "Failed to refresh session."
                    )
                )
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, statusMessage = null)
            authRepository.logout()
            _uiState.value = _uiState.value.copy(
                user = null,
                isLoading = false,
                statusMessage = IdlixTvApp.str(
                    R.string.status_signed_out,
                    "Signed out successfully."
                )
            )
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(error = null, statusMessage = null)
    }
}
