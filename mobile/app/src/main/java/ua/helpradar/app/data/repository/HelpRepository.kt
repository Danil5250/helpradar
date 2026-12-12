package ua.helpradar.app.data.repository

import androidx.annotation.StringRes
import retrofit2.Response
import ua.helpradar.app.R
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.api.HelpApiService
import ua.helpradar.app.data.network.dto.HelpConnectionDto
import ua.helpradar.app.data.network.dto.HelpOverviewResponse
import ua.helpradar.app.data.network.dto.RequestHelpBody
import ua.helpradar.app.util.UiText

class HelpRepository(
    private val api: HelpApiService = ApiClient.helpService
) {
    suspend fun getAnnouncementHelp(announcementId: Int): Resource<HelpOverviewResponse> {
        return try {
            val response = api.getAnnouncementHelp(announcementId)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                Resource.Error.fromUiText(
                    parseError(response.errorBody()?.string(), R.string.error_load_help_status),
                    response.code()
                )
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    suspend fun respondToRequest(announcementId: Int): Resource<HelpConnectionDto> =
        executeConnectionCall { api.respondToRequest(announcementId) }

    suspend fun receiveOffer(announcementId: Int): Resource<HelpConnectionDto> =
        executeConnectionCall { api.receiveOffer(announcementId) }

    suspend fun requestHelpWithAnnouncement(offerId: Int, requestId: Int): Resource<HelpConnectionDto> =
        executeConnectionCall { api.requestHelpWithAnnouncement(offerId, RequestHelpBody(requestId)) }

    suspend fun performAction(connectionId: Int, action: String): Resource<HelpConnectionDto> =
        executeConnectionCall { api.performAction(connectionId, action) }

    private suspend fun executeConnectionCall(
        call: suspend () -> Response<HelpConnectionDto>
    ): Resource<HelpConnectionDto> {
        return try {
            val response = call()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                val localized = when (response.code()) {
                    403 -> UiText.StringResource(R.string.error_help_forbidden)
                    404 -> UiText.StringResource(R.string.error_help_not_found)
                    409 -> UiText.StringResource(R.string.error_help_conflict)
                    400 -> parseError(response.errorBody()?.string(), R.string.error_bad_request)
                    else -> parseError(response.errorBody()?.string(), R.string.error_action_failed)
                }
                Resource.Error.fromUiText(localized, response.code())
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    private fun parseError(errorJson: String?, @StringRes fallbackResId: Int): UiText =
        ProfileRepository.parseErrorUiText(errorJson, UiText.StringResource(fallbackResId))
}
