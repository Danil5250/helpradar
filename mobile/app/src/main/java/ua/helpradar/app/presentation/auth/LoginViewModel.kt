package ua.helpradar.app.presentation.auth

import androidx.core.util.PatternsCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.helpradar.app.R
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.AuthRepository
import ua.helpradar.app.util.UiText

class LoginViewModel(private val authRepository: AuthRepository = AuthRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginFormState())
    val uiState: StateFlow<LoginFormState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, generalError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, generalError = null) }
    }

    fun submitLogin() {
        val state = _uiState.value

        val emailTrimmed = state.email.trim()
        val isEmailEmpty = emailTrimmed.isEmpty()
        val isPasswordEmpty = state.password.isEmpty()

        if (isEmailEmpty || isPasswordEmpty) {
            _uiState.update {
                it.copy(
                    emailError = if (isEmailEmpty) UiText.StringResource(R.string.auth_error_email_empty) else null,
                    passwordError = if (isPasswordEmpty) UiText.StringResource(R.string.auth_error_password_empty) else null
                )
            }
            return
        }

        val isEmailFormatValid = PatternsCompat.EMAIL_ADDRESS.matcher(emailTrimmed).matches()
        if (!isEmailFormatValid) {
            _uiState.update { it.copy(emailError = UiText.StringResource(R.string.auth_error_email_invalid)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null) }

            when (val result = authRepository.login(emailTrimmed, state.password)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, generalError = result.uiText) }
                }
            }
        }
    }
}
