package ua.helpradar.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringPhoto
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.api.GatheringApiService
import ua.helpradar.app.data.network.dto.CategoryDto
import ua.helpradar.app.data.network.dto.CreateGatheringRequest
import ua.helpradar.app.data.network.dto.CreatePaymentRequest
import ua.helpradar.app.data.network.dto.CreatePaymentResponse
import ua.helpradar.app.data.network.dto.GatheringApiItem
import ua.helpradar.app.data.network.dto.GatheringReportRequest
import ua.helpradar.app.data.network.dto.PaymentStatusResponse
import ua.helpradar.app.data.network.dto.UpdateGatheringRequest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.Locale

data class PagedGatheringsResult(
    val items: List<GatheringItem>,
    val page: Int,
    val hasMore: Boolean,
    val activeCount: Int
)

class GatheringRepository(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val api: GatheringApiService = ApiClient.gatheringService
) {
    suspend fun getCategories(): Resource<List<CategoryDto>> = withContext(ioDispatcher) {
        try {
            val response = api.getCategories()
            if (response.isSuccessful && response.body() != null) {
                Resource.Success(response.body()!!.items)
            } else {
                Resource.Error("Не вдалося завантажити категорії", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося завантажити категорії")
        }
    }

    suspend fun createPayment(gatheringId: Int, amount: Int): Resource<CreatePaymentResponse> =
        withContext(ioDispatcher) {
            try {
                val response = api.createPayment(CreatePaymentRequest(gatheringId, amount))
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Resource.Success(body)
                } else {
                    Resource.Error(
                        serverError(response.errorBody()?.string(), "Не вдалося створити платіж"),
                        response.code()
                    )
                }
            } catch (e: Exception) {
                Resource.Error(e.localizedMessage ?: "Не вдалося створити платіж")
            }
        }

    suspend fun getPaymentStatus(invoiceId: String): Resource<PaymentStatusResponse> =
        withContext(ioDispatcher) {
            try {
                val response = api.getPaymentStatus(invoiceId)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Resource.Success(body)
                } else {
                    Resource.Error(
                        serverError(response.errorBody()?.string(), "Не вдалося перевірити платіж"),
                        response.code()
                    )
                }
            } catch (e: Exception) {
                Resource.Error(e.localizedMessage ?: "Не вдалося перевірити платіж")
            }
        }

    suspend fun getGatherings(page: Int = 1, sort: String = "newest"): Resource<PagedGatheringsResult> =
        withContext(ioDispatcher) {
            try {
                val response = api.getGatherings(page, sort)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Resource.Success(
                        PagedGatheringsResult(
                            items = body.items.map(::fromDto),
                            page = body.page,
                            hasMore = body.hasMore,
                            activeCount = body.activeCount
                        )
                    )
                } else {
                    Resource.Error("Не вдалося завантажити збори", response.code())
                }
            } catch (e: Exception) {
                Resource.Error(e.localizedMessage ?: "Не вдалося завантажити збори")
            }
        }

    suspend fun getMyGatherings(): Resource<List<GatheringItem>> = withContext(ioDispatcher) {
        try {
            val response = api.getMine()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(body.items.map { fromDto(it).copy(isMine = true) })
            } else {
                Resource.Error("Не вдалося завантажити мої збори", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося завантажити мої збори")
        }
    }

    suspend fun getGathering(id: Int): Resource<GatheringItem> = withContext(ioDispatcher) {
        try {
            val response = api.getGathering(id)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(fromDto(body.gathering))
            } else {
                Resource.Error("Не вдалося завантажити збір", response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося завантажити збір")
        }
    }

    suspend fun createGathering(
        title: String,
        description: String,
        targetAmount: Int,
        jarUrl: String,
        categoryId: Int,
        whoNeedsHelp: String,
        whereSpent: String,
        collected: Int = 0,
        isUrgent: Boolean = false
    ): Resource<GatheringItem> = withContext(ioDispatcher) {
        try {
            val request = CreateGatheringRequest(
                title = title,
                description = description,
                whoNeedsHelp = whoNeedsHelp,
                whereSpent = whereSpent,
                categoryId = categoryId,
                goal = targetAmount,
                collected = collected,
                jarUrl = normalizeJarUrl(jarUrl),
                isUrgent = isUrgent
            )
            val response = api.create(request)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(fromDto(body.gathering))
            } else {
                Resource.Error(serverError(response.errorBody()?.string(), "Не вдалося створити збір"), response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося створити збір")
        }
    }

    suspend fun updateGathering(id: Int, request: UpdateGatheringRequest): Resource<GatheringItem> =
        withContext(ioDispatcher) {
            try {
                val response = api.update(id, request)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Resource.Success(fromDto(body.gathering))
                } else {
                    Resource.Error(serverError(response.errorBody()?.string(), "Не вдалося оновити збір"), response.code())
                }
            } catch (e: Exception) {
                Resource.Error(e.localizedMessage ?: "Не вдалося оновити збір")
            }
        }

    suspend fun closeGathering(id: Int): Resource<GatheringItem> = withContext(ioDispatcher) {
        try {
            val response = api.close(id)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(fromDto(body.gathering))
            } else {
                Resource.Error(serverError(response.errorBody()?.string(), "Не вдалося закрити збір"), response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося закрити збір")
        }
    }

    suspend fun saveReport(id: Int, text: String): Resource<GatheringItem> = withContext(ioDispatcher) {
        try {
            val response = api.saveReport(id, GatheringReportRequest(text))
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Resource.Success(fromDto(body.gathering))
            } else {
                Resource.Error(serverError(response.errorBody()?.string(), "Не вдалося зберегти звіт"), response.code())
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося зберегти звіт")
        }
    }

    suspend fun deleteGathering(id: Int): Resource<Unit> = withContext(ioDispatcher) {
        try {
            val response = api.delete(id)
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error("Не вдалося видалити збір", response.code())
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося видалити збір")
        }
    }

    suspend fun addPhoto(context: Context, id: Int, uri: Uri, report: Boolean = false): Resource<GatheringItem> =
        withContext(ioDispatcher) {
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@withContext Resource.Error("Неможливо прочитати фото")
                val bitmap = input.use { BitmapFactory.decodeStream(it) }
                    ?: return@withContext Resource.Error("Непідтримуваний формат фото")
                val bytes = ByteArrayOutputStream().use { output ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)
                    output.toByteArray()
                }
                val part = MultipartBody.Part.createFormData(
                    "photo",
                    "gathering_${System.currentTimeMillis()}.jpg",
                    bytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
                )
                val response = if (report) api.addReportPhoto(id, part) else api.addPhoto(id, part)
                val body = response.body()
                if (response.isSuccessful && body != null) getGathering(id)
                else Resource.Error("Не вдалося завантажити фото", response.code())
            } catch (e: Exception) {
                Resource.Error(e.localizedMessage ?: "Не вдалося завантажити фото")
            }
        }

    suspend fun removePhoto(id: Int, photoId: Int): Resource<Unit> = withContext(ioDispatcher) {
        try {
            val response = api.removePhoto(id, photoId)
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error("Не вдалося видалити фото", response.code())
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Не вдалося видалити фото")
        }
    }

    private fun fromDto(dto: GatheringApiItem): GatheringItem {
        val status = when {
            dto.status.equals("Closed", ignoreCase = true) -> GatheringStatus.COMPLETED
            dto.isUrgent -> GatheringStatus.URGENT
            dto.goal > 0 && (dto.collected + dto.cardCollected).toDouble() / dto.goal >= 0.9 -> GatheringStatus.NEARLY_DONE
            else -> GatheringStatus.ACTIVE
        }
        val authorName = dto.author.name.ifBlank { "Користувач" }
        return GatheringItem(
            id = dto.id,
            title = dto.title,
            description = dto.description,
            category = dto.category.name,
            currentAmount = dto.collected,
            cardCollected = dto.cardCollected,
            cardPaymentsEnabled = dto.cardPaymentsEnabled,
            targetAmount = dto.goal,
            jarUrl = dto.jarUrl,
            authorId = dto.author.id,
            authorName = authorName,
            authorAvatarUrl = dto.author.avatarUrl,
            authorInitials = initials(authorName),
            authorRating = dto.author.rating ?: 0.0,
            status = status,
            isMine = dto.isOwner,
            whoNeedsHelp = dto.whoNeedsHelp,
            whereSpent = dto.whereSpent,
            photos = dto.photos.map { GatheringPhoto(it.id, normalizeImageUrl(it.url)) },
            report = dto.report,
            reportPhotos = dto.reportPhotos.map { GatheringPhoto(it.id, normalizeImageUrl(it.url)) },
            createdAt = dto.createdAt,
            closedAt = dto.closedAt
        )
    }

    private fun initials(name: String): String {
        val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> "Я"
        }
    }

    private fun normalizeJarUrl(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
        else "https://$trimmed"
    }

    private fun normalizeImageUrl(url: String): String =
        if (url.startsWith("http")) url else "http://10.0.2.2:3000$url"

    private fun serverError(body: String?, fallback: String): String {
        if (body.isNullOrBlank()) return fallback
        return try {
            val json = org.json.JSONObject(body)
            json.optString("message").ifBlank { fallback }
        } catch (_: Exception) {
            fallback
        }
    }
}
