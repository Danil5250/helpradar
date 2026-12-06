package ua.helpradar.app.data.model

enum class GatheringStatus {
    URGENT,
    ACTIVE,
    NEARLY_DONE,
    COMPLETED
}

data class GatheringItem(
    val id: Int,
    val title: String,
    val description: String,
    val category: String,
    val currentAmount: Int,
    val cardCollected: Int = 0,
    val cardPaymentsEnabled: Boolean = false,
    val targetAmount: Int,
    val jarUrl: String,
    val authorId: Int? = null,
    val authorName: String,
    val authorAvatarUrl: String? = null,
    val authorInitials: String,
    val authorRating: Double = 4.9,
    val status: GatheringStatus = GatheringStatus.ACTIVE,
    val isMine: Boolean = false,
    val whoNeedsHelp: String = "",
    val whereSpent: String = "",
    val photos: List<GatheringPhoto> = emptyList(),
    val report: String? = null,
    val reportPhotos: List<GatheringPhoto> = emptyList(),
    val createdAt: String? = null,
    val closedAt: String? = null
) {
    val totalCollected: Int
        get() = currentAmount + cardCollected

    val progressPercentage: Int
        get() = if (targetAmount > 0) {
            ((totalCollected.toDouble() / targetAmount) * 100).coerceAtMost(100.0).toInt()
        } else 0
}

data class GatheringPhoto(
    val id: Int,
    val url: String
)
