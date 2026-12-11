package ua.helpradar.app.data.repository

import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.api.AuthApiService
import ua.helpradar.app.data.network.dto.ForgotPasswordRequest
import ua.helpradar.app.data.network.dto.LoginRequest
import ua.helpradar.app.data.network.dto.RegisterRequest
import ua.helpradar.app.util.UiText

class AuthRepository(
    private val api: AuthApiService = ApiClient.authService
) {
    suspend fun login(email: String, password: String): Resource<String> {
        return try {
            ChatRepository.disconnect()
            val response = api.login(LoginRequest(email, password))
            val body = response.body()
            if (response.isSuccessful && body != null) {
                body.user?.let { user ->
                    SessionManager.currentUserRole = user.role
                    SessionManager.currentUserName = "${user.firstName} ${user.lastName}".trim()
                    SessionManager.currentUserId = user.id
                }
                val token = body.token.orEmpty()
                Resource.Success(token)
            } else {
                val errorText = when (response.code()) {
                    401 -> UiText.StringResource(R.string.auth_error_invalid_credentials)
                    403 -> UiText.StringResource(R.string.auth_error_account_not_activated)
                    429 -> UiText.StringResource(R.string.auth_error_too_many_attempts)
                    else -> UiText.StringResource(R.string.auth_error_server_code, response.code())
                }
                Resource.Error.fromUiText(errorText, response.code())
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.auth_error_no_connection)
        }
    }

    suspend fun register(request: RegisterRequest): Resource<String> {
        return try {
            val response = api.register(request)
            if (response.isSuccessful && response.body() != null) {
                Resource.Success(response.body()?.message.orEmpty())
            } else {
                val errorText = when (response.code()) {
                    409 -> UiText.StringResource(R.string.auth_error_email_exists)
                    400 -> UiText.StringResource(R.string.auth_error_check_data)
                    401 -> UiText.StringResource(R.string.auth_error_invalid_credentials)
                    403 -> UiText.StringResource(R.string.auth_error_account_not_activated)
                    429 -> UiText.StringResource(R.string.auth_error_too_many_attempts)
                    else -> UiText.StringResource(R.string.auth_error_registration_code, response.code())
                }
                Resource.Error.fromUiText(errorText, response.code())
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.auth_error_no_connection)
        }
    }

    suspend fun forgotPassword(email: String): Resource<UiText> {
        return try {
            val response = api.forgotPassword(ForgotPasswordRequest(email = email))
            if (response.isSuccessful) {
                Resource.Success(UiText.StringResource(R.string.auth_forgot_sent_message))
            } else {
                val errorText = when (response.code()) {
                    400 -> UiText.StringResource(R.string.auth_error_email_invalid)
                    429 -> UiText.StringResource(R.string.auth_error_too_many_recovery)
                    503 -> UiText.StringResource(R.string.auth_error_mail_unavailable)
                    else -> UiText.StringResource(R.string.auth_error_request_failed_code, response.code())
                }
                Resource.Error.fromUiText(errorText, response.code())
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.auth_error_no_internet)
        }
    }

    fun logout() {
        ChatRepository.disconnect()
        SessionManager.clear()
        ApiClient.clearCookies()
    }
}
