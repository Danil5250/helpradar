package ua.helpradar.app.presentation.gatherings

import android.net.Uri
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringPhoto
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.dto.CategoryDto

data class GatheringsUiState(
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val onlyMine: Boolean = false,
    val selectedStatusFilter: GatheringStatus? = null,
    val gatherings: List<GatheringItem> = emptyList(),
    val myGatherings: List<GatheringItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val totalCollectedAmount: Int = 0,
    val activeCampaignsCount: Int = 0,
    val categories: List<CategoryDto> = emptyList(),
    val isCategoriesLoading: Boolean = false,
    val createTitle: String = "",
    val createDescription: String = "",
    val createWhoNeedsHelp: String = "",
    val createWhereSpent: String = "",
    val createTargetAmount: String = "",
    val createCollectedAmount: String = "",
    val createJarUrl: String = "",
    val createCategory: String = "",
    val createCategoryId: Int? = null,
    val createExistingPhotos: List<GatheringPhoto> = emptyList(),
    val createDeletedPhotoIds: List<Int> = emptyList(),
    val createSelectedPhotos: List<Uri> = emptyList(),
    val createPhotoError: String? = null,
    val createIsUrgent: Boolean = false,
    val createTitleError: String? = null,
    val createTargetAmountError: String? = null,
    val createJarUrlError: String? = null,
    val isCreating: Boolean = false,
    val createSuccess: Boolean = false,
    val editingGatheringId: Int? = null,
    val generalError: String? = null,
    val userAvatarUrl: String? = SessionManager.currentUserAvatarUrl,
    val userName: String = SessionManager.currentUserName
)
