package ua.helpradar.app.data.network.dto

data class ChatSessionResponse(
    val apiKey: String,
    val baseUrl: String?,
    val userId: String,
    val token: String
)

data class OpenChatRequest(
    val announcementId: Int? = null,
    val gatheringId: Int? = null,
    val userId: Int
)

data class OpenChatResponse(
    val channelId: String
)

data class ExactCoordinatesDto(
    val latitude: Double,
    val longitude: Double
)

data class ChatContextResponse(
    val type: String, // "announcement" | "gathering"
    val id: Int,
    val title: String,
    val available: Boolean,
    val isOwner: Boolean,
    val blockedByMe: Boolean,
    val blockedByPartner: Boolean,
    val exactLocation: ExactCoordinatesDto?
)

data class ChatListResponse(
    val ids: List<String>,
    val hasMore: Boolean
)

data class ChatBlockResponse(
    val blockedByMe: Boolean,
    val blockedByPartner: Boolean
)