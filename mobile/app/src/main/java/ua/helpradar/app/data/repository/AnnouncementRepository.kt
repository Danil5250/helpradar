package ua.helpradar.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.api.AnnouncementApiService
import ua.helpradar.app.data.network.dto.*
import ua.helpradar.app.presentation.feed.AnnouncementItem
import ua.helpradar.app.presentation.feed.AnnouncementType
import ua.helpradar.app.presentation.feed.formatIsoDate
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
        defaultAuthorName: String = "Користувач",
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
            formatIsoDate(datePosted) ?: "нещодавно"
        } else {
            datePosted ?: "нещодавно"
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
        status = status ?: "Активно",
        latitude = approxLocation?.latitude,
        longitude = approxLocation?.longitude
    )

    private fun extractServerError(response: Response<*>, fallback: String): String {
        val serverMessage = try {
            val errorJson = response.errorBody()?.string()
            if (!errorJson.isNullOrBlank()) {
                org.json.JSONObject(errorJson).optString("message").ifEmpty { null }
            } else null
        } catch (_: Exception) {
            null
        }
        return serverMessage ?: fallback
    }

    suspend fun getCategories(): Resource<List<CategoryDto>> {
        return try {
            val response = api.getCategories()
            if (response.isSuccessful && response.body() != null) {
                Resource.Success(response.body()!!.items)
            } else {
                Resource.Error("Не вдалося завантажити категорії", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка мережі при завантаженні категорій")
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
                Resource.Error("Помилка завантаження оголошень: ${response.code()}", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося отримати оголошення з сервера")
        }
    }

    suspend fun getMyAnnouncements(): Resource<List<AnnouncementItem>> {
        return try {
            val response = api.getMyAnnouncements()
            if (response.isSuccessful && response.body() != null) {
                val items = response.body()!!.items.map {
                    it.toDomain(defaultAuthorName = "Я", defaultRating = 5.0, formatPostedTime = true)
                }
                Resource.Success(items)
            } else {
                Resource.Error("Не вдалося завантажити власні оголошення", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка мережі")
        }
    }

    suspend fun createAnnouncement(request: CreateAnnouncementRequest): Resource<CreateAnnouncementResponse> {
        return try {
            val response = api.createAnnouncement(request)
            if (response.isSuccessful && response.body() != null) {
                Resource.Success(response.body()!!)
            } else {
                Resource.Error(
                    extractServerError(response, "Помилка створення оголошення: ${response.code()}"),
                    response.code()
                )
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка зв'язку із сервером")
        }
    }

    suspend fun getAnnouncementDetails(id: Int): Resource<AnnouncementDetailsDto> {
        return try {
            val response = api.getAnnouncementDetails(id)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(body.announcement)
            } else {
                Resource.Error("Не вдалося завантажити оголошення", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка зв'язку з сервером")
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
                Resource.Error(
                    extractServerError(response, "Помилка редагування оголошення: ${response.code()}"),
                    response.code()
                )
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка зв'язку із сервером")
        }
    }

    suspend fun closeAnnouncement(id: Int): Resource<Unit> {
        return try {
            val response = api.closeAnnouncement(id)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error(
                    extractServerError(response, "Не вдалося закрити оголошення (${response.code()})"),
                    response.code()
                )
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка зв'язку із сервером при закритті оголошення")
        }
    }

    suspend fun uploadPhoto(context: Context, announcementId: Int, imageUri: Uri): Resource<Unit> {
        return try {
            val contentResolver = context.contentResolver
            val inputStream = contentResolver.openInputStream(imageUri)
                ?: return Resource.Error("Неможливо прочитати файл")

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
                Resource.Error("Не вдалося завантажити фото: ${response.code()}", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка при завантаженні фото")
        }
    }

    suspend fun extendAnnouncement(id: Int, days: Int): Resource<Unit> {
        return try {
            val response = api.extendAnnouncement(id, ExtendAnnouncementRequest(days = days))
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error(
                    extractServerError(response, "Не вдалося подовжити термін дії (${response.code()})"),
                    response.code()
                )
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка мережі при подовженні оголошення")
        }
    }

    suspend fun deletePhoto(announcementId: Int, photoId: Int): Resource<Unit> {
        return try {
            val response = api.deletePhoto(announcementId, photoId)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error("Не вдалося видалити фото: ${response.code()}", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Помилка мережі при видаленні фото")
        }
    }
}