package ua.helpradar.app.presentation.auth

import ua.helpradar.app.util.UiText

enum class UserRole {
    VOLUNTEER,
    PERSON_IN_NEED
}

data class RegisterFormState(
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val region: String = "",
    val city: String = "",
    val availableCities: List<String> = emptyList(),
    val phoneNumber: String = "",
    val selectedRole: UserRole? = null,
    val agreedToTerms: Boolean = false,
    val isAgeConfirmed: Boolean = false,

    val firstNameError: UiText? = null,
    val lastNameError: UiText? = null,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val confirmPasswordError: UiText? = null,
    val regionError: UiText? = null,
    val cityError: UiText? = null,
    val roleError: UiText? = null,
    val termsError: UiText? = null,

    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
    val generalError: UiText? = null
)
