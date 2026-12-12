package ua.helpradar.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.api.AnnouncementApiService
import ua.helpradar.app.data.network.dto.*
import ua.helpradar.app.presentation.feed.AnnouncementItem
import ua.helpradar.app.presentation.feed.AnnouncementType
import ua.helpradar.app.presentation.feed.formatIsoDate
import ua.helpradar.app.util.UiText
import java.io.ByteArrayOutputStream

data class PagedAnnouncementsResult(
    val items: List<AnnouncementItem>,
    val page: Int,
    val pageSize: Int,
    val hasMore: Boolean
)

class AnnouncementRepository(
    private val api: AnnouncementApiService = ApiClient.announcementApiService
) {

    private fun AnnouncementApiItem.toDomain(
        defaultAuthorName: String = "",
        defaultRating: Double? = null,
        formatPostedTime: Boolean = false
    ): AnnouncementItem = AnnouncementItem(
        id = id,
        title = title,
        description = description ?: excerpt ?: "",
        categoryName = category.name,
        type = if (type.equals("HelpOffer", ignoreCase = true)) {
            AnnouncementType.OFFER
        } else {
            AnnouncementType.REQUEST
        },
        distanceKm = distanceKm ?: 0.0,
        postedTimeAgo = if (formatPostedTime) {
            formatIsoDate(datePosted).orEmpty()
        } else {
            datePosted.orEmpty()
        },
        authorId = author?.id,
        authorName = author?.name ?: defaultAuthorName,
        authorAvatarUrl = author?.avatarUrl,
        authorRating = author?.rating
            ?: defaultRating
            ?: author?.id?.let { ProfileRepository.getCachedRating(it) }
            ?: 0.0,
        isUrgent = isUrgent,
        createdDateFormatted = formatIsoDate(createdAt ?: datePosted),
        expiryDateFormatted = formatIsoDate(expiresAt),
        status = status ?: "Active",
        latitude = approxLocation?.latitude,
        longitude = approxLocation?.longitude
    )

    private fun extractServerError(response: Response<*>, fallback: UiText): UiText =
        ProfileRepository.parseErrorUiText(response.errorBody()?.string(), fallback)

    suspend fun getCategories(): Resource<List<CategoryDto>> {
        return try {
            val response = api.getCategories()
            if (response.isSuccessful && response.body() != null) {
                Resource.Success(response.body()!!.items)
            } else {
                Resource.Error.fromRes(R.string.error_load_categories, response.code())
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_load_categories_network)
        }
    }

    suspend fun getAnnouncements(
        page: Int = 1,
        sort: String = "newest",
        type: String? = null,
        lat: Double? = null,
        lng: Double? = null,
        radius: Int? = null
    ): Resource<PagedAnnouncementsResult> {
        return try {
            val response = api.getAnnouncements(
                page = page,
                sort = sort,
                type = type,
                lat = lat,
                lng = lng,
                radius = if (lat != null && lng != null) radius else null
            )
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(
                    PagedAnnouncementsResult(
                        items = body.items.map { it.toDomain() },
                        page = body.page,
                        pageSize = body.pageSize,
                        hasMore = body.hasMore
                    )
                )
            } else {
                Resource.Error.fromRes(R.string.error_load_announcements_code, response.code(), response.code())
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_load_announcements_server)
        }
    }

    suspend fun getMyAnnouncements(): Resource<List<AnnouncementItem>> {
        return try {
            val response = api.getMyAnnouncements()
            if (response.isSuccessful && response.body() != null) {
                val items = response.body()!!.items.map {
                    it.toDomain(
                        defaultAuthorName = SessionManager.currentUserName,
                        defaultRating = 5.0,
                        formatPostedTime = true
                    )
                }
                Resource.Success(items)
            } else {
                Resource.Error.fromRes(R.string.error_load_my_announcements, response.code())
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_network)
        }
    }

    suspend fun createAnnouncement(request: CreateAnnouncementRequest): Resource<CreateAnnouncementResponse> {
        return try {
            val response = api.createAnnouncement(request)
            if (response.isSuccessful && response.body() != null) {
                Resource.Success(response.body()!!)
            } else {
                Resource.Error.fromUiText(
                    extractServerError(
                        response,
                        UiText.StringResource(R.string.error_create_announcement_code, response.code())
                    ),
                    response.code()
                )
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_server_connection)
        }
    }

    suspend fun getAnnouncementDetails(id: Int): Resource<AnnouncementDetailsDto> {
        return try {
            val response = api.getAnnouncementDetails(id)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(body.announcement)
            } else {
                Resource.Error.fromRes(R.string.error_load_announcement, response.code())
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_server_connection)
        }
    }

    suspend fun updateAnnouncement(
        id: Int,
        request: CreateAnnouncementRequest
    ): Resource<CreateAnnouncementResponse> {
        return try {
            val response = api.updateAnnouncement(id, request)
            if (response.isSuccessful && response.body() != null) {
                Resource.Success(response.body()!!)
            } else {
                Resource.Error.fromUiText(
                    extractServerError(
                        response,
                        UiText.StringResource(R.string.error_update_announcement_code, response.code())
                    ),
                    response.code()
                )
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_server_connection)
        }
    }

    suspend fun closeAnnouncement(id: Int): Resource<Unit> {
        return try {
            val response = api.closeAnnouncement(id)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error.fromUiText(
                    extractServerError(
                        response,
                        UiText.StringResource(R.string.error_close_announcement_code, response.code())
                    ),
                    response.code()
                )
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_close_announcement_network)
        }
    }

    suspend fun uploadPhoto(context: Context, announcementId: Int, imageUri: Uri): Resource<Unit> {
        return try {
            val contentResolver = context.contentResolver
            val inputStream = contentResolver.openInputStream(imageUri)
                ?: return Resource.Error.fromRes(R.string.error_read_file)

            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            val outputStream = ByteArrayOutputStream()
            originalBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            val compressedBytes = outputStream.toByteArray()

            val requestBody = compressedBytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData(
                "photo",
                "upload_${System.currentTimeMillis()}.jpg",
                requestBody
            )

            val response = api.addPhoto(announcementId, part)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error.fromRes(R.string.error_upload_photo_code, response.code(), response.code())
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_upload_photo)
        }
    }

    suspend fun extendAnnouncement(id: Int, days: Int): Resource<Unit> {
        return try {
            val response = api.extendAnnouncement(id, ExtendAnnouncementRequest(days = days))
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error.fromUiText(
                    extractServerError(
                        response,
                        UiText.StringResource(R.string.error_extend_announcement_code, response.code())
                    ),
                    response.code()
                )
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_extend_announcement_network)
        }
    }

    suspend fun deletePhoto(announcementId: Int, photoId: Int): Resource<Unit> {
        return try {
            val response = api.deletePhoto(announcementId, photoId)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error.fromRes(R.string.error_delete_photo_code, response.code(), response.code())
            }
        } catch (e: Exception) {
            ProfileRepository.exceptionError(e, R.string.error_delete_photo_network)
        }
    }
}
