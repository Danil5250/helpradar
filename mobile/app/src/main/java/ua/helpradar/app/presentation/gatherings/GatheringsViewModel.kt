package ua.helpradar.app.presentation.gatherings

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.helpradar.app.R
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringPhoto
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.CategoryDto
import ua.helpradar.app.data.network.dto.UpdateGatheringRequest
import ua.helpradar.app.data.repository.GatheringRepository
import ua.helpradar.app.data.repository.ProfileRepository
import ua.helpradar.app.util.CategoryLocalization
import ua.helpradar.app.util.UiText

enum class GatheringSortOption(val apiValue: String, @StringRes val labelResId: Int) {
    NEWEST("newest", R.string.sort_newest),
    URGENT("urgent", R.string.sort_urgent)
}

class GatheringsViewModel(
    private val repository: GatheringRepository = GatheringRepository(),
    private val profileRepository: ProfileRepository = ProfileRepository()
) : ViewModel() {
    companion object {
        var itemToEdit: GatheringItem? = null
    }

    private val _uiState = MutableStateFlow(GatheringsUiState())
    val uiState: StateFlow<GatheringsUiState> = _uiState.asStateFlow()

    private var rawGatherings: List<GatheringItem> = emptyList()
    private var currentSortOption: GatheringSortOption = GatheringSortOption.NEWEST

    init {
        loadGatherings()
        loadCategories()
        syncUserProfile()
        itemToEdit?.let { setEditGathering(it) }
    }

    fun getSelectedSort(): GatheringSortOption = currentSortOption

    fun loadCategories() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCategoriesLoading = true) }
            when (val res = repository.getCategories()) {
                is Resource.Success -> {
                    _uiState.update { state ->
                        val selected = state.createCategoryId?.let { id ->
                            res.data.firstOrNull { category -> category.id == id }
                        } ?: res.data.firstOrNull {
                            it.name.equals(state.createCategory, ignoreCase = true)
                        }
                        state.copy(
                            categories = res.data,
                            isCategoriesLoading = false,
                            createCategory = selected?.name ?: state.createCategory,
                            createCategoryId = selected?.id
                        )
                    }
                }
                is Resource.Error -> _uiState.update { it.copy(isCategoriesLoading = false) }
            }
        }
    }

    private fun syncUserProfile() {
        viewModelScope.launch {
            when (val res = profileRepository.getProfile()) {
                is Resource.Success -> {
                    res.data?.let { profile ->
                        _uiState.update {
                            it.copy(
                                userAvatarUrl = profile.avatarUrl,
                                userName = "${profile.firstName} ${profile.lastName}".trim()
                            )
                        }
                    }
                }
                else -> {}
            }
        }
    }

    fun loadGatherings(reset: Boolean = true) {
        viewModelScope.launch {
            if (_uiState.value.onlyMine) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                when (val result = repository.getMyGatherings()) {
                    is Resource.Success -> {
                        rawGatherings = result.data
                        updateOwnedSummary(result.data)
                        applyFilters()
                        _uiState.update { it.copy(isLoading = false) }
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.uiText)
                    }
                }
                return@launch
            }

            val targetPage = if (reset) 1 else _uiState.value.currentPage + 1
            if (reset) _uiState.update { it.copy(isLoading = true, errorMessage = null, currentPage = 1) }
            else {
                if (_uiState.value.isLoadingMore || !_uiState.value.hasMore) return@launch
                _uiState.update { it.copy(isLoadingMore = true) }
            }

            val sort = if (_uiState.value.selectedStatusFilter == GatheringStatus.URGENT ||
                currentSortOption == GatheringSortOption.URGENT
            ) {
                "urgent"
            } else {
                "newest"
            }

            when (val result = repository.getGatherings(targetPage, sort)) {
                is Resource.Success -> {
                    rawGatherings = if (reset) result.data.items
                    else (rawGatherings + result.data.items).distinctBy { it.id }
                    applyFilters()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            currentPage = result.data.page,
                            hasMore = result.data.hasMore
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = if (reset) result.uiText else it.errorMessage
                    )
                }
            }
        }
    }

    fun loadMoreGatherings() {
        if (!_uiState.value.onlyMine && _uiState.value.hasMore && !_uiState.value.isLoadingMore) {
            loadGatherings(reset = false)
        }
    }

    private fun updateOwnedSummary(items: List<GatheringItem>) {
        _uiState.update {
            it.copy(
                myGatherings = items,
                totalCollectedAmount = items.sumOf { item -> item.totalCollected },
                activeCampaignsCount = items.count { item -> item.status != GatheringStatus.COMPLETED }
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        applyFilters()
    }

    fun onCategorySelect(category: String?) {
        _uiState.update {
            val next = if (it.selectedCategory == category) null else category
            it.copy(selectedCategory = next)
        }
        applyFilters()
    }

    fun onToggleOnlyMine(onlyMine: Boolean) {
        _uiState.update {
            it.copy(
                onlyMine = onlyMine,
                selectedStatusFilter = if (onlyMine) null else it.selectedStatusFilter
            )
        }
        loadGatherings(reset = true)
    }

    fun onStatusFilterSelect(status: GatheringStatus?) {
        val next = if (_uiState.value.selectedStatusFilter == status) null else status
        _uiState.update {
            it.copy(selectedStatusFilter = next)
        }
        if (next == GatheringStatus.URGENT || status == GatheringStatus.URGENT) {
            loadGatherings(reset = true)
        } else {
            applyFilters()
        }
    }

    fun selectTab(onlyMine: Boolean, statusFilter: GatheringStatus?) {
        _uiState.update {
            it.copy(
                onlyMine = onlyMine,
                selectedStatusFilter = statusFilter
            )
        }
        loadGatherings(reset = true)
    }

    fun onSortSelect(option: GatheringSortOption) {
        if (currentSortOption == option) return
        currentSortOption = option
        if (_uiState.value.onlyMine) {
            applyFilters()
        } else {
            loadGatherings(reset = true)
        }
    }

    fun applyDrawerFilters(category: String?, onlyMine: Boolean) {
        val wasOnlyMine = _uiState.value.onlyMine
        _uiState.update {
            it.copy(
                selectedCategory = category,
                onlyMine = onlyMine
            )
        }
        if (wasOnlyMine != onlyMine) {
            loadGatherings(reset = true)
        } else {
            applyFilters()
        }
    }

    fun resetDrawerFilters() {
        val wasOnlyMine = _uiState.value.onlyMine
        _uiState.update {
            it.copy(
                selectedCategory = null,
                onlyMine = false
            )
        }
        if (wasOnlyMine) {
            loadGatherings(reset = true)
        } else {
            applyFilters()
        }
    }

    private fun applyFilters() {
        val query = _uiState.value.searchQuery.trim().lowercase()
        val category = _uiState.value.selectedCategory
        val onlyMine = _uiState.value.onlyMine
        val statusFilter = _uiState.value.selectedStatusFilter
        val sourceList = if (onlyMine) {
            _uiState.value.myGatherings
        } else {
            rawGatherings.filterNot { it.isMine }
        }

        var filtered = sourceList.filter { item ->
            val matchesQuery = query.isEmpty() ||
                    item.title.lowercase().contains(query) ||
                    item.description.lowercase().contains(query) ||
                    item.authorName.lowercase().contains(query) ||
                    CategoryLocalization.matchesQuery(item.category, query)

            val matchesCategory = category == null ||
                    item.category.equals(category, ignoreCase = true)

            val matchesStatus = if (statusFilter == null) {
                item.status != GatheringStatus.COMPLETED
            } else {
                item.status == statusFilter
            }

            matchesQuery && matchesCategory && matchesStatus
        }

        if (currentSortOption == GatheringSortOption.URGENT) {
            filtered = filtered.sortedWith(
                compareByDescending<GatheringItem> { it.status == GatheringStatus.URGENT }
                    .thenByDescending { it.id }
            )
        } else if (onlyMine) {
            filtered = filtered.sortedByDescending { it.id }
        }

        _uiState.update { it.copy(gatherings = filtered) }
    }

    fun closeGathering(id: Int) {
        viewModelScope.launch {
            when (val res = repository.closeGathering(id)) {
                is Resource.Success -> loadGatherings()
                is Resource.Error -> _uiState.update { it.copy(generalError = res.uiText) }
            }
        }
    }

    fun onCreateTitleChange(value: String) {
        _uiState.update { it.copy(createTitle = value, createTitleError = null, generalError = null) }
    }

    fun onCreateDescriptionChange(value: String) {
        _uiState.update { it.copy(createDescription = value, generalError = null) }
    }

    fun onCreateWhoNeedsHelpChange(value: String) {
        _uiState.update { it.copy(createWhoNeedsHelp = value) }
    }

    fun onCreateWhereSpentChange(value: String) {
        _uiState.update { it.copy(createWhereSpent = value) }
    }

    fun onCreateTargetAmountChange(value: String) {
        _uiState.update { it.copy(createTargetAmount = value, createTargetAmountError = null) }
    }

    fun onCreateJarUrlChange(value: String) {
        _uiState.update { it.copy(createJarUrl = value, createJarUrlError = null) }
    }

    fun onCreateCategorySelect(category: CategoryDto) {
        _uiState.update {
            val isCategoryRequiredError = it.generalError == UiText.StringResource(R.string.gathering_error_category_required)
            it.copy(
                createCategory = category.name,
                createCategoryId = category.id,
                generalError = if (isCategoryRequiredError) null else it.generalError
            )
        }
    }

    fun onCreatePhotosSelected(uris: List<Uri>) {
        _uiState.update { state ->
            val alreadySelected = state.createSelectedPhotos.toSet()
            val candidates = uris.distinct().filterNot { it in alreadySelected }
            val remainingSlots =
                (5 - state.createExistingPhotos.size - state.createSelectedPhotos.size).coerceAtLeast(0)
            state.copy(
                createSelectedPhotos = state.createSelectedPhotos + candidates.take(remainingSlots),
                createPhotoError = if (candidates.size > remainingSlots) {
                    UiText.StringResource(R.string.gathering_error_max_photos)
                } else {
                    null
                }
            )
        }
    }

    fun onRemoveCreatePhoto(uri: Uri) {
        _uiState.update {
            it.copy(
                createSelectedPhotos = it.createSelectedPhotos.filterNot { selected -> selected == uri },
                createPhotoError = null
            )
        }
    }

    fun onRemoveExistingCreatePhoto(photoId: Int) {
        _uiState.update {
            it.copy(
                createExistingPhotos = it.createExistingPhotos.filterNot { photo -> photo.id == photoId },
                createDeletedPhotoIds = (it.createDeletedPhotoIds + photoId).distinct(),
                createPhotoError = null
            )
        }
    }

    fun onCreateCollectedAmountChange(value: String) {
        _uiState.update { it.copy(createCollectedAmount = value) }
    }

    fun onCreateIsUrgentChange(value: Boolean) {
        _uiState.update { it.copy(createIsUrgent = value) }
    }

    fun setEditGathering(item: GatheringItem) {
        _uiState.update {
            it.copy(
                editingGatheringId = item.id,
                createTitle = item.title,
                createDescription = item.description,
                createWhoNeedsHelp = item.whoNeedsHelp,
                createWhereSpent = item.whereSpent,
                createTargetAmount = item.targetAmount.toString(),
                createCollectedAmount = item.currentAmount.toString(),
                createJarUrl = item.jarUrl,
                createCategory = item.category,
                createIsUrgent = item.status == GatheringStatus.URGENT,
                createExistingPhotos = item.photos,
                createDeletedPhotoIds = emptyList(),
                createSelectedPhotos = emptyList(),
                createPhotoError = null,
                createSuccess = false,
                generalError = null
            )
        }
        itemToEdit = null
    }

    fun beginCreateGathering() {
        _uiState.update {
            it.copy(
                createTitle = "",
                createDescription = "",
                createWhoNeedsHelp = "",
                createWhereSpent = "",
                createTargetAmount = "",
                createCollectedAmount = "",
                createJarUrl = "",
                createCategoryId = null,
                createCategory = "",
                createExistingPhotos = emptyList(),
                createDeletedPhotoIds = emptyList(),
                createSelectedPhotos = emptyList(),
                createPhotoError = null,
                createIsUrgent = false,
                createTitleError = null,
                createTargetAmountError = null,
                createJarUrlError = null,
                isCreating = false,
                createSuccess = false,
                editingGatheringId = null,
                generalError = null
            )
        }
    }

    fun consumeCreateSuccess() {
        _uiState.update { it.copy(createSuccess = false) }
    }

    private fun normalizeCreateJarUrl(url: String): String =
        if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"

    fun submitCreateGathering(context: Context? = null) {
        val title = _uiState.value.createTitle.trim()
        val targetAmountStr = _uiState.value.createTargetAmount.trim()
        val jarUrl = _uiState.value.createJarUrl.trim()
        val description = _uiState.value.createDescription.trim()
        val whoNeedsHelp = _uiState.value.createWhoNeedsHelp.trim()
        val whereSpent = _uiState.value.createWhereSpent.trim()
        val collectedAmountStr = _uiState.value.createCollectedAmount.trim()
        val isUrgent = _uiState.value.createIsUrgent
        val categoryId = _uiState.value.createCategoryId

        var isValid = true

        if (title.isEmpty()) {
            _uiState.update { it.copy(createTitleError = UiText.StringResource(R.string.gathering_error_title_empty)) }
            isValid = false
        } else if (title.length < 5 || title.length > 100) {
            _uiState.update { it.copy(createTitleError = UiText.StringResource(R.string.gathering_error_title_length)) }
            isValid = false
        }

        val targetAmount = targetAmountStr.toIntOrNull()
        if (targetAmount == null || targetAmount <= 0 || targetAmount > 100_000_000) {
            _uiState.update { it.copy(createTargetAmountError = UiText.StringResource(R.string.gathering_error_goal_invalid)) }
            isValid = false
        }

        if (jarUrl.isEmpty()) {
            _uiState.update { it.copy(createJarUrlError = UiText.StringResource(R.string.gathering_error_jar_empty)) }
            isValid = false
        } else if (!jarUrl.contains("monobank.ua", ignoreCase = true)) {
            _uiState.update { it.copy(createJarUrlError = UiText.StringResource(R.string.gathering_error_jar_invalid)) }
            isValid = false
        }
        if (categoryId == null) {
            _uiState.update { it.copy(generalError = UiText.StringResource(R.string.gathering_error_category_required)) }
            isValid = false
        }

        val collectedAmount = collectedAmountStr.toIntOrNull() ?: 0
        if (collectedAmountStr.isNotBlank() &&
            (collectedAmount < 0 || collectedAmount > 100_000_000 || collectedAmountStr.toIntOrNull() == null)
        ) {
            _uiState.update { it.copy(generalError = UiText.StringResource(R.string.gathering_error_collected_invalid)) }
            isValid = false
        }
        if (targetAmount != null && collectedAmount > targetAmount) {
            _uiState.update { it.copy(generalError = UiText.StringResource(R.string.gathering_error_collected_exceeds_goal)) }
            isValid = false
        }
        if (description.length < 10 || description.length > 2000) {
            _uiState.update { it.copy(generalError = UiText.StringResource(R.string.gathering_error_description_length)) }
            isValid = false
        }
        if (whoNeedsHelp.length < 2 || whoNeedsHelp.length > 225) {
            _uiState.update { it.copy(generalError = UiText.StringResource(R.string.gathering_error_who_length)) }
            isValid = false
        }
        if (whereSpent.length < 2 || whereSpent.length > 225) {
            _uiState.update { it.copy(generalError = UiText.StringResource(R.string.gathering_error_where_length)) }
            isValid = false
        }

        if (!isValid) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCreating = true, generalError = null, createPhotoError = null) }
            val editingId = _uiState.value.editingGatheringId
            val res = if (editingId != null) {
                repository.updateGathering(
                    editingId,
                    UpdateGatheringRequest(
                        title = title,
                        description = description,
                        whoNeedsHelp = whoNeedsHelp,
                        whereSpent = whereSpent,
                        categoryId = categoryId,
                        goal = targetAmount,
                        collected = collectedAmount,
                        jarUrl = normalizeCreateJarUrl(jarUrl),
                        isUrgent = isUrgent
                    )
                )
            } else {
                repository.createGathering(
                    title = title,
                    description = description,
                    targetAmount = targetAmount ?: 0,
                    jarUrl = jarUrl,
                    categoryId = categoryId ?: 0,
                    whoNeedsHelp = whoNeedsHelp,
                    whereSpent = whereSpent,
                    collected = collectedAmount,
                    isUrgent = isUrgent
                )
            }
            when (res) {
                is Resource.Success -> {
                    var remainingPhotos = _uiState.value.createSelectedPhotos
                    var uploadedPhotos: List<GatheringPhoto> = res.data.photos
                    var remainingDeletedPhotoIds = _uiState.value.createDeletedPhotoIds
                    for (photoId in remainingDeletedPhotoIds) {
                        when (val removeResult = repository.removePhoto(res.data.id, photoId)) {
                            is Resource.Success -> {
                                uploadedPhotos = uploadedPhotos.filterNot { it.id == photoId }
                                remainingDeletedPhotoIds = remainingDeletedPhotoIds.filterNot { it == photoId }
                                _uiState.update {
                                    it.copy(
                                        createExistingPhotos = uploadedPhotos,
                                        createDeletedPhotoIds = remainingDeletedPhotoIds
                                    )
                                }
                            }
                            is Resource.Error -> {
                                _uiState.update {
                                    it.copy(
                                        isCreating = false,
                                        editingGatheringId = res.data.id,
                                        generalError = UiText.StringResource(
                                            R.string.gathering_error_saved_photo_delete_failed,
                                            removeResult.uiText
                                        )
                                    )
                                }
                                loadGatherings()
                                return@launch
                            }
                        }
                    }
                    val photoContext = context
                    if (remainingPhotos.isNotEmpty() && photoContext == null) {
                        _uiState.update {
                            it.copy(
                                isCreating = false,
                                editingGatheringId = res.data.id,
                                createExistingPhotos = uploadedPhotos,
                                generalError = UiText.StringResource(R.string.gathering_error_saved_photos_not_uploaded)
                            )
                        }
                        loadGatherings()
                        return@launch
                    }

                    if (photoContext != null) {
                        for (uri in remainingPhotos) {
                            when (val photoResult = repository.addPhoto(photoContext, res.data.id, uri, report = false)) {
                                is Resource.Success -> {
                                    uploadedPhotos = photoResult.data.photos
                                    remainingPhotos = remainingPhotos.filterNot { it == uri }
                                    _uiState.update {
                                        it.copy(
                                            createExistingPhotos = uploadedPhotos,
                                            createSelectedPhotos = remainingPhotos
                                        )
                                    }
                                }
                                is Resource.Error -> {
                                    _uiState.update {
                                        it.copy(
                                            isCreating = false,
                                            editingGatheringId = res.data.id,
                                            createExistingPhotos = uploadedPhotos,
                                            createSelectedPhotos = remainingPhotos,
                                            generalError = UiText.StringResource(
                                                R.string.gathering_error_saved_photo_upload_failed,
                                                photoResult.uiText
                                            )
                                        )
                                    }
                                    loadGatherings()
                                    return@launch
                                }
                            }
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isCreating = false,
                            createSuccess = true,
                            searchQuery = "",
                            selectedCategory = null,
                            selectedStatusFilter = null,
                            createDeletedPhotoIds = emptyList(),
                            createPhotoError = null
                        )
                    }
                    loadGatherings()
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isCreating = false,
                            generalError = res.uiText
                        )
                    }
                }
            }
        }
    }
}