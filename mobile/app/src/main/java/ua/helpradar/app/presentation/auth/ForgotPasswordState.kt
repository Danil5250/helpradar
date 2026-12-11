package ua.helpradar.app.presentation.auth

import ua.helpradar.app.util.UiText

data class ForgotPasswordState(
    val email: String = "",
    val emailError: UiText? = null,
    val isLoading: Boolean = false,
    val isSubmitted: Boolean = false,
    val successMessage: UiText? = null,
    val generalError: UiText? = null
)
