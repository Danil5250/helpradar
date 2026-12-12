package ua.helpradar.app.presentation.auth

import ua.helpradar.app.util.UiText

data class LoginFormState(
    val email: String = "",
    val password: String = "",
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val generalError: UiText? = null,
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false
)
