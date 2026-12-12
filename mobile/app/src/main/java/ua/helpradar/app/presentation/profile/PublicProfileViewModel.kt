package ua.helpradar.app.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.PublicProfileResponse
import ua.helpradar.app.data.network.dto.UserCommentDto
import ua.helpradar.app.data.repository.AnnouncementRepository
import ua.helpradar.app.data.repository.ProfileRepository
import ua.helpradar.app.presentation.feed.AnnouncementItem
import ua.helpradar.app.presentation.feed.AnnouncementType
import ua.helpradar.app.util.UiText

data class PublicProfileUiState(
    val isLoading: Boolean = true,
    val profile: PublicProfileResponse? = null,
    val comments: List<UserCommentDto> = emptyList(),
    val isLoadingComments: Boolean = false,
    val userRequests: List<AnnouncementItem> = emptyList(),
    val isLoadingUserRequests: Boolean = false,
    val errorMessage: UiText? = null
)

class PublicProfileViewModel(
    private val repository: ProfileRepository = ProfileRepository(),
    private val announcementRepository: AnnouncementRepository = AnnouncementRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PublicProfileUiState())
    val uiState: StateFlow<PublicProfileUiState> = _uiState.asStateFlow()

    private var loadedUserId: Int? = null

    fun load(userId: Int, forceReload: Boolean = false) {
        if (!forceReload && loadedUserId == userId && _uiState.value.profile != null) return
        loadedUserId = userId

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val profileRes = repository.getPublicProfile(userId)) {
                is Resource.Success -> {
                    val profile = profileRes.data
                    val isVolunteer = profile.role?.equals("Volunteer", ignoreCase = true) == true
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            profile = profile,
                            isLoadingComments = isVolunteer,
                            isLoadingUserRequests = !isVolunteer
                        )
                    }
                    if (isVolunteer) {
                        loadComments(userId)
                    } else {
                        loadUserRequests(userId)
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = profileRes.uiText
                        )
                    }
                }
            }
        }
    }

    private suspend fun loadComments(userId: Int) {
        when (val commentsRes = repository.getUserComments(userId)) {
            is Resource.Success -> {
                _uiState.update {
                    it.copy(
                        isLoadingComments = false,
                        comments = commentsRes.data.items
                    )
                }
            }
            is Resource.Error -> {
                _uiState.update {
                    it.copy(isLoadingComments = false)
                }
            }
        }
    }

    private suspend fun loadUserRequests(userId: Int) {
        val collected = mutableListOf<AnnouncementItem>()
        var page = 1
        var hasMore = true

        while (hasMore && page <= 5) {
            when (val res = announcementRepository.getAnnouncements(page = page, type = "helpRequest")) {
                is Resource.Success -> {
                    collected.addAll(
                        res.data.items.filter { it.authorId == userId && it.type == AnnouncementType.REQUEST }
                    )
                    hasMore = res.data.hasMore
                    page++
                }
                is Resource.Error -> {
                    hasMore = false
                }
            }
        }

        _uiState.update {
            it.copy(
                isLoadingUserRequests = false,
                userRequests = collected.distinctBy { item -> item.id }
            )
        }
    }
}