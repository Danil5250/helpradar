package ua.helpradar.app.data.network.dto

import com.google.gson.annotations.SerializedName

data class GatheringCategoryDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String
)

data class GatheringAuthorDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("rating") val rating: Double? = null
)

data class GatheringPhotoDto(
    @SerializedName("id") val id: Int,
    @SerializedName("url") val url: String
)

data class GatheringApiItem(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String,
    @SerializedName("whoNeedsHelp") val whoNeedsHelp: String,
    @SerializedName("whereSpent") val whereSpent: String,
    @SerializedName("goal") val goal: Int,
    @SerializedName("collected") val collected: Int,
    @SerializedName("cardCollected") val cardCollected: Int = 0,
    @SerializedName("cardPaymentsEnabled") val cardPaymentsEnabled: Boolean = false,
    @SerializedName("jarUrl") val jarUrl: String,
    @SerializedName("isUrgent") val isUrgent: Boolean = false,
    @SerializedName("status") val status: String,
    @SerializedName("category") val category: GatheringCategoryDto,
    @SerializedName("author") val author: GatheringAuthorDto,
    @SerializedName("photos") val photos: List<GatheringPhotoDto> = emptyList(),
    @SerializedName("report") val report: String? = null,
    @SerializedName("reportPhotos") val reportPhotos: List<GatheringPhotoDto> = emptyList(),
    @SerializedName("createdAt") val createdAt: String? = null,
    @SerializedName("closedAt") val closedAt: String? = null,
    @SerializedName("isOwner") val isOwner: Boolean = false
)

data class GatheringListResponse(
    @SerializedName("items") val items: List<GatheringApiItem>,
    @SerializedName("page") val page: Int,
    @SerializedName("pageSize") val pageSize: Int,
    @SerializedName("hasMore") val hasMore: Boolean,
    @SerializedName("activeCount") val activeCount: Int
)

data class GatheringMineResponse(
    @SerializedName("items") val items: List<GatheringApiItem>
)

data class GatheringActionResponse(
    @SerializedName("code") val code: String,
    @SerializedName("gathering") val gathering: GatheringApiItem
)

data class GatheringResponse(
    @SerializedName("gathering") val gathering: GatheringApiItem
)

data class CreateGatheringRequest(
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String,
    @SerializedName("whoNeedsHelp") val whoNeedsHelp: String,
    @SerializedName("whereSpent") val whereSpent: String,
    @SerializedName("categoryId") val categoryId: Int,
    @SerializedName("goal") val goal: Int,
    @SerializedName("collected") val collected: Int = 0,
    @SerializedName("jarUrl") val jarUrl: String,
    @SerializedName("isUrgent") val isUrgent: Boolean = false
)

data class UpdateGatheringRequest(
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("whoNeedsHelp") val whoNeedsHelp: String? = null,
    @SerializedName("whereSpent") val whereSpent: String? = null,
    @SerializedName("categoryId") val categoryId: Int? = null,
    @SerializedName("goal") val goal: Int? = null,
    @SerializedName("collected") val collected: Int? = null,
    @SerializedName("jarUrl") val jarUrl: String? = null,
    @SerializedName("isUrgent") val isUrgent: Boolean? = null
)

data class GatheringReportRequest(
    @SerializedName("text") val text: String
)

data class CreatePaymentRequest(
    @SerializedName("gatheringId") val gatheringId: Int,
    @SerializedName("amount") val amount: Int
)

data class CreatePaymentResponse(
    @SerializedName("invoiceId") val invoiceId: String,
    @SerializedName("pageUrl") val pageUrl: String
)

data class PaymentStatusResponse(
    @SerializedName("invoiceId") val invoiceId: String,
    @SerializedName("status") val status: String
)
