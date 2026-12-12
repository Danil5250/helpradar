package ua.helpradar.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.StringRes
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.api.ProfileApiService
import ua.helpradar.app.data.network.dto.*
import ua.helpradar.app.util.UiText
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

class ProfileRepository(
    private val api: ProfileApiService = ApiClient.profileService
) {
    suspend fun getProfile(): Resource<ProfileResponse> {
        return try {
            val response = api.getProfile()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                SessionManager.currentUserName = "${body.firstName} ${body.lastName}".trim()
                SessionManager.currentUserRole = body.role
                SessionManager.currentUserId = body.id
                SessionManager.currentUserAvatarUrl = body.avatarUrl
                Resource.Success(body)
            } else {
                Resource.Error.fromRes(R.string.error_load_profile, response.code())
            }
        } catch (e: Exception) {
            exceptionError(e, R.string.error_network)
        }
    }

    suspend fun updateProfile(request: UpdateProfileRequest): Resource<ProfileResponse> {
        return try {
            val response = api.updateProfile(request)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val updated = body.profile
                SessionManager.currentUserName = "${updated.firstName} ${updated.lastName}".trim()
                SessionManager.currentUserAvatarUrl = updated.avatarUrl
                Resource.Success(updated)
            } else {
                Resource.Error.fromRes(R.string.error_save_profile, response.code())
            }
        } catch (e: Exception) {
            exceptionError(e, R.string.error_network)
        }
    }

    suspend fun uploadAvatar(context: Context, imageUri: Uri): Resource<String> {
        return try {
            val inputStream = context.contentResolver.openInputStream(imageUri)
                ?: return Resource.Error.fromRes(R.string.error_read_image)

            val originalBitmap = inputStream.use { BitmapFactory.decodeStream(it) }
                ?: return Resource.Error.fromRes(R.string.error_unsupported_image)

            val outputStream = ByteArrayOutputStream()
            originalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
            val bytes = outputStream.toByteArray()

            val requestBody = bytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData(
                "avatar",
                "avatar_${System.currentTimeMillis()}.jpg",
                requestBody
            )

            val response = api.uploadAvatar(part)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                SessionManager.currentUserAvatarUrl = body.avatarUrl
                Resource.Success(body.avatarUrl)
            } else {
                Resource.Error.fromUiText(
                    parseErrorUiText(
                        response.errorBody()?.string(),
                        UiText.StringResource(R.string.error_update_avatar_code, response.code())
                    ),
                    response.code()
                )
            }
        } catch (e: Exception) {
            exceptionError(e, R.string.error_upload_avatar)
        }
    }

    companion object {
        private val userRatingCache = ConcurrentHashMap<Int, Double>()

        fun getCachedRating(userId: Int): Double? = userRatingCache[userId]

        fun cacheRating(userId: Int, rating: Double?) {
            if (rating != null) {
                userRatingCache[userId] = rating
            }
        }

        fun parseErrorUiText(errorJson: String?, fallback: UiText): UiText {
            if (errorJson.isNullOrBlank()) return fallback
            return try {
                val obj = JSONObject(errorJson)
                val rawMessage = obj.optString("message").trim()
                localizeBackendMessage(rawMessage, fallback)
            } catch (_: Exception) {
                fallback
            }
        }

        fun localizeBackendMessage(rawMessage: String, fallback: UiText): UiText = when {
            rawMessage.isEmpty() -> fallback
            rawMessage.equals("The requested resource was not found.", ignoreCase = true) ->
                UiText.StringResource(R.string.error_not_found)
            rawMessage.equals("Please correct the highlighted fields.", ignoreCase = true) ->
                UiText.StringResource(R.string.error_validation_fields)
            rawMessage.equals("Unauthorized", ignoreCase = true) ->
                UiText.StringResource(R.string.error_unauthorized)
            rawMessage.equals("Forbidden", ignoreCase = true) ->
                UiText.StringResource(R.string.error_forbidden)
            else -> UiText.DynamicString(rawMessage)
        }

        fun exceptionError(e: Exception, @StringRes fallbackResId: Int): Resource.Error {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
            return if (detail != null) {
                Resource.Error(detail)
            } else {
                Resource.Error.fromRes(fallbackResId)
            }
        }
    }

    suspend fun getPublicProfile(userId: Int): Resource<PublicProfileResponse> {
        return try {
            val response = api.getPublicProfile(userId)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                cacheRating(userId, body.rating)
                Resource.Success(body)
            } else {
                Resource.Error.fromUiText(
                    parseErrorUiText(
                        response.errorBody()?.string(),
                        UiText.StringResource(R.string.error_load_user_profile)
                    ),
                    response.code()
                )
            }
        } catch (e: Exception) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
            Resource.Error.fromRes(
                R.string.error_server_connection_detail,
                args = arrayOf(detail ?: UiText.StringResource(R.string.error_unknown))
            )
        }
    }

    suspend fun getUserComments(userId: Int, page: Int = 1): Resource<CommentsPageResponse> {
        return try {
            val response = api.getUserComments(userId, page)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                Resource.Error.fromUiText(
                    parseErrorUiText(
                        response.errorBody()?.string(),
                        UiText.StringResource(R.string.error_load_reviews)
                    ),
                    response.code()
                )
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    suspend fun createAnnouncementComment(
        announcementId: Int,
        volunteerUserId: Int?,
        rating: Int,
        description: String
    ): Resource<CommentSavedResponse> {
        return try {
            val response = api.createAnnouncementComment(
                announcementId,
                CreateCommentRequest(rating = rating, description = description.trim())
            )
            val body = response.body()
            if (response.isSuccessful && body != null) {
                if (volunteerUserId != null) {
                    try {
                        val profileResp = api.getPublicProfile(volunteerUserId)
                        val newRating = profileResp.body()?.rating
                        if (profileResp.isSuccessful && newRating != null) {
                            cacheRating(volunteerUserId, newRating)
                        }
                    } catch (_: Exception) {
                    }
                }
                Resource.Success(body)
            } else {
                val localizedError = when (response.code()) {
                    403 -> UiText.StringResource(R.string.error_review_forbidden)
                    409 -> UiText.StringResource(R.string.error_review_duplicate)
                    400 -> parseErrorUiText(
                        response.errorBody()?.string(),
                        UiText.StringResource(R.string.error_review_invalid)
                    )
                    404 -> UiText.StringResource(R.string.error_announcement_unavailable)
                    else -> parseErrorUiText(
                        response.errorBody()?.string(),
                        UiText.StringResource(R.string.error_publish_review)
                    )
                }
                Resource.Error.fromUiText(localizedError, response.code())
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }
}
