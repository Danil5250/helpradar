package ua.helpradar.app.presentation.feed

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.CategoryDto
import ua.helpradar.app.data.repository.AnnouncementRepository
import ua.helpradar.app.data.repository.ProfileRepository
import ua.helpradar.app.util.LocaleManager
import ua.helpradar.app.util.UiText

enum class AnnouncementSortOption(val apiValue: String, @StringRes val labelResId: Int) {
    NEWEST("newest", R.string.sort_newest),
    URGENT("urgent", R.string.sort_urgent),
    NEAREST("nearest", R.string.sort_nearest)
}

val FEED_SEARCH_RADII_KM = listOf<Int?>(null, 1, 3, 5, 10, 25, 50)

data class FeedUiState(
    val searchQuery: String = "",
    val categories: List<CategoryDto> = emptyList(),
    val isCategoriesLoading: Boolean = false,
    val selectedCategory: String? = null,
    val selectedType: AnnouncementType? = null,
    val selectedSort: AnnouncementSortOption = AnnouncementSortOption.NEWEST,
    val selectedRadiusKm: Int? = null,
    val userLat: Double? = null,
    val userLng: Double? = null,
    val locationStatusNote: UiText? = null,
    val onlyMyAnnouncements: Boolean = false,
    val announcements: List<AnnouncementItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
    val errorMessage: UiText? = null,
    val userAvatarUrl: String? = SessionManager.currentUserAvatarUrl,
    val userName: String = SessionManager.currentUserName
) {
    val activeFiltersCount: Int
        get() = listOfNotNull(
            selectedCategory,
            selectedRadiusKm,
            if (onlyMyAnnouncements) true else null
        ).size
}

class FeedViewModel(
    private val repository: AnnouncementRepository = AnnouncementRepository(),
    private val profileRepository: ProfileRepository = ProfileRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private var rawBackendAnnouncements: List<AnnouncementItem> = emptyList()
    private var loadFeedJob: Job? = null
    private var profileCityName: String? = null

    init {
        loadFeed(reset = true)
        loadCategories()
        syncUserProfile()
    }

    private fun syncUserProfile() {
        viewModelScope.launch {
            when (val res = profileRepository.getProfile()) {
                is Resource.Success -> {
                    res.data?.let { profile ->
                        profileCityName = profile.city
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

    private fun apiTypeFilter(): String? = when (_uiState.value.selectedType) {
        AnnouncementType.OFFER -> "helpOffer"
        AnnouncementType.REQUEST -> "helpRequest"
        null -> null
    }

    fun loadFeed(reset: Boolean = true) {
        if (!reset && (_uiState.value.isLoadingMore || !_uiState.value.hasMore)) return

        loadFeedJob?.cancel()
        loadFeedJob = viewModelScope.launch {
            if (_uiState.value.onlyMyAnnouncements) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null, hasMore = false, currentPage = 1) }
                when (val result = repository.getMyAnnouncements()) {
                    is Resource.Success -> {
                        rawBackendAnnouncements = result.data
                        applyLocalFiltersAndSort()
                        _uiState.update { it.copy(isLoading = false) }
                    }
                    is Resource.Error -> {
                        rawBackendAnnouncements = emptyList()
                        _uiState.update {
                            it.copy(announcements = emptyList(), isLoading = false, errorMessage = result.uiText)
                        }
                    }
                }
                return@launch
            }

            val targetPage = if (reset) 1 else _uiState.value.currentPage + 1
            if (reset) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null, currentPage = 1) }
            } else {
                _uiState.update { it.copy(isLoadingMore = true) }
            }

            val current = _uiState.value
            val effectiveSort = if (current.selectedType == AnnouncementType.OFFER && current.selectedSort == AnnouncementSortOption.URGENT) {
                AnnouncementSortOption.NEWEST
            } else {
                current.selectedSort
            }

            when (
                val result = repository.getAnnouncements(
                    page = targetPage,
                    sort = effectiveSort.apiValue,
                    type = apiTypeFilter(),
                    lat = current.userLat,
                    lng = current.userLng,
                    radius = current.selectedRadiusKm
                )
            ) {
                is Resource.Success -> {
                    val pageData = result.data
                    rawBackendAnnouncements = if (reset) {
                        pageData.items
                    } else {
                        (rawBackendAnnouncements + pageData.items).distinctBy { it.id }
                    }
                    applyLocalFiltersAndSort()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            currentPage = pageData.page,
                            hasMore = pageData.hasMore
                        )
                    }
                }
                is Resource.Error -> {
                    if (reset) {
                        rawBackendAnnouncements = emptyList()
                        _uiState.update {
                            it.copy(
                                announcements = emptyList(),
                                isLoading = false,
                                isLoadingMore = false,
                                hasMore = false,
                                errorMessage = result.uiText
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isLoadingMore = false) }
                    }
                }
            }
        }
    }

    fun loadMoreAnnouncements() {
        if (!_uiState.value.onlyMyAnnouncements && _uiState.value.hasMore && !_uiState.value.isLoadingMore) {
            loadFeed(reset = false)
        }
    }

    fun loadCategories() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCategoriesLoading = true) }
            when (val result = repository.getCategories()) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            categories = result.data,
                            isCategoriesLoading = false
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isCategoriesLoading = false) }
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        applyLocalFiltersAndSort()
    }

    fun onTypeSelect(type: AnnouncementType?) {
        val currentState = _uiState.value
        if (currentState.selectedType == type) return

        val nextSort = if (type == AnnouncementType.OFFER && currentState.selectedSort == AnnouncementSortOption.URGENT) {
            AnnouncementSortOption.NEWEST
        } else {
            currentState.selectedSort
        }

        _uiState.update {
            it.copy(
                selectedType = type,
                selectedSort = nextSort
            )
        }
        loadFeed(reset = true)
    }

    fun onSortSelect(context: Context, sortOption: AnnouncementSortOption) {
        if (_uiState.value.selectedSort == sortOption) return
        viewModelScope.launch {
            var lat = _uiState.value.userLat
            var lng = _uiState.value.userLng
            var note: UiText? = null

            if (sortOption == AnnouncementSortOption.NEAREST && (lat == null || lng == null)) {
                val resolved = resolveCoordinates(context)
                if (resolved != null) {
                    lat = resolved.first
                    lng = resolved.second
                } else {
                    note = UiText.StringResource(R.string.feed_note_nearest_location)
                }
            }

            _uiState.update {
                it.copy(
                    selectedSort = sortOption,
                    userLat = lat,
                    userLng = lng,
                    locationStatusNote = note
                )
            }
            loadFeed(reset = true)
        }
    }

    fun applyDrawerFilters(
        context: Context,
        category: String?,
        radiusKm: Int?,
        onlyMy: Boolean
    ) {
        viewModelScope.launch {
            var lat = _uiState.value.userLat
            var lng = _uiState.value.userLng
            var note: UiText? = null
            var nextSort = _uiState.value.selectedSort

            if (radiusKm != null && !onlyMy) {
                if (lat == null || lng == null) {
                    val resolved = resolveCoordinates(context)
                    if (resolved != null) {
                        lat = resolved.first
                        lng = resolved.second
                    } else {
                        note = UiText.StringResource(R.string.feed_note_radius_location)
                    }
                }
                if (lat != null && lng != null) {
                    nextSort = AnnouncementSortOption.NEAREST
                }
            }

            _uiState.update {
                it.copy(
                    selectedCategory = category,
                    selectedRadiusKm = radiusKm,
                    onlyMyAnnouncements = onlyMy,
                    selectedSort = nextSort,
                    userLat = lat,
                    userLng = lng,
                    locationStatusNote = note
                )
            }
            loadFeed(reset = true)
        }
    }

    fun resetDrawerFilters() {
        _uiState.update {
            it.copy(
                selectedCategory = null,
                selectedRadiusKm = null,
                onlyMyAnnouncements = false,
                locationStatusNote = null
            )
        }
        loadFeed(reset = true)
    }

    fun dismissLocationNote() {
        _uiState.update { it.copy(locationStatusNote = null) }
    }

    private fun applyLocalFiltersAndSort() {
        val state = _uiState.value
        val query = state.searchQuery.trim().lowercase()
        val category = state.selectedCategory
        val type = state.selectedType

        var list = rawBackendAnnouncements.filter { item ->
            val matchesQuery = query.isEmpty() ||
                    item.title.lowercase().contains(query) ||
                    item.description.lowercase().contains(query)
            val matchesCategory = category == null || item.categoryName.equals(category, ignoreCase = true)
            val matchesType = type == null || item.type == type
            matchesQuery && matchesCategory && matchesType
        }

        // Якщо увімкнено "Мої оголошення", бекенд повертає список без серверного сортування/радіуса — застосовуємо локально
        if (state.onlyMyAnnouncements) {
            val lat = state.userLat
            val lng = state.userLng
            val radius = state.selectedRadiusKm
            if (lat != null && lng != null && radius != null) {
                list = list.filter { item ->
                    val iLat = item.latitude
                    val iLng = item.longitude
                    if (iLat != null && iLng != null && (iLat != 0.0 || iLng != 0.0)) {
                        val dist = FloatArray(1)
                        Location.distanceBetween(lat, lng, iLat, iLng, dist)
                        dist[0] <= radius * 1000
                    } else false
                }
            }
            list = when (state.selectedSort) {
                AnnouncementSortOption.NEWEST -> list.sortedByDescending { it.id }
                AnnouncementSortOption.URGENT -> list.sortedWith(
                    compareByDescending<AnnouncementItem> { it.isUrgent }.thenByDescending { it.id }
                )
                AnnouncementSortOption.NEAREST -> if (lat != null && lng != null) {
                    list.sortedBy { item ->
                        val iLat = item.latitude
                        val iLng = item.longitude
                        if (iLat != null && iLng != null && (iLat != 0.0 || iLng != 0.0)) {
                            val dist = FloatArray(1)
                            Location.distanceBetween(lat, lng, iLat, iLng, dist)
                            dist[0].toDouble()
                        } else Double.MAX_VALUE
                    }
                } else list
            }
        }

        _uiState.update { it.copy(announcements = list) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveCoordinates(context: Context): Pair<Double, Double>? {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val providers = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                )
                var bestLoc: Location? = null
                for (provider in providers) {
                    val loc = try {
                        lm?.getLastKnownLocation(provider)
                    } catch (_: Exception) {
                        null
                    }
                    if (loc != null && (bestLoc == null || loc.time > bestLoc.time)) {
                        bestLoc = loc
                    }
                }
                if (bestLoc != null) {
                    return Pair(bestLoc.latitude, bestLoc.longitude)
                }
            } catch (_: Exception) {
            }
        }

        val city = profileCityName?.trim()
        if (!city.isNullOrEmpty()) {
            return withContext(Dispatchers.IO) {
                try {
                    val geocoder = Geocoder(context, LocaleManager.currentLocale())
                    @Suppress("DEPRECATION")
                    val results = geocoder.getFromLocationName(city, 1)
                    if (!results.isNullOrEmpty()) {
                        Pair(results[0].latitude, results[0].longitude)
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
        }

        return null
    }

    fun onCloseAnnouncement(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = repository.closeAnnouncement(id)) {
                is Resource.Success -> {
                    loadFeed(reset = true)
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.uiText) }
                }
            }
        }
    }
}