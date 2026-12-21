package ua.helpradar.app.presentation.feed

import android.Manifest
import android.location.Geocoder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.data.repository.ProfileRepository
import ua.helpradar.app.presentation.common.AppNavigationDrawer
import ua.helpradar.app.presentation.common.FeedSearchField
import ua.helpradar.app.presentation.common.FilterAndSortBar
import ua.helpradar.app.presentation.common.FilterPillChip
import ua.helpradar.app.presentation.common.RightFilterDrawer
import ua.helpradar.app.presentation.common.ScreenTopBar
import ua.helpradar.app.presentation.common.SegmentedTabsRow
import ua.helpradar.app.presentation.common.UserAvatarBadge
import ua.helpradar.app.presentation.common.resolveFullAvatarUrl
import ua.helpradar.app.presentation.gatherings.userInitials
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import ua.helpradar.app.util.LocaleManager
import ua.helpradar.app.util.ShareUtils.shareAnnouncement
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val SegmentedTrackBg = Color(0xFFEDF1EB)
private val RequestCardBorder = Color(0xFFCDDBBD)
private val DateStripBg = Color(0xFFF3F2EC)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FeedScreen(
    onCreateRequestClick: () -> Unit,
    onProfileClick: () -> Unit,
    onMapClick: () -> Unit = {},
    onChatClick: () -> Unit = {},
    onGatheringsClick: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onAnnouncementClick: (Int) -> Unit = {},
    onEditClick: (AnnouncementItem) -> Unit = {},
    onAuthorClick: (Int) -> Unit = {},
    viewModel: FeedViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val unreadChatCount by ChatRepository.unreadCount.collectAsState()

    LaunchedEffect(SessionManager.currentUserId) {
        if (SessionManager.isLoggedIn) {
            ChatRepository().ensureConnected(context)
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.loadFeed(reset = true)
        onPauseOrDispose {}
    }

    var isNavDrawerOpen by remember { mutableStateOf(false) }
    var isFilterDrawerOpen by remember { mutableStateOf(false) }
    var draftCategory by remember { mutableStateOf<String?>(null) }
    var draftRadiusKm by remember { mutableStateOf<Int?>(null) }
    var draftOnlyMy by remember { mutableStateOf(false) }
    var pendingSortAfterPermission by remember { mutableStateOf<AnnouncementSortOption?>(null) }
    var pendingFilterApplyAfterPermission by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        pendingSortAfterPermission?.let { sortOpt ->
            pendingSortAfterPermission = null
            viewModel.onSortSelect(context, sortOpt)
        }
        if (pendingFilterApplyAfterPermission) {
            pendingFilterApplyAfterPermission = false
            viewModel.applyDrawerFilters(
                context = context,
                category = draftCategory,
                radiusKm = draftRadiusKm,
                onlyMy = draftOnlyMy
            )
            isFilterDrawerOpen = false
        }
    }

    BackHandler(enabled = isNavDrawerOpen || isFilterDrawerOpen) {
        isNavDrawerOpen = false
        isFilterDrawerOpen = false
    }

    val fallbackMeInitial = stringResource(R.string.common_me_initial)
    val avatarLetters = remember(state.userName, fallbackMeInitial) {
        userInitials(state.userName, fallbackMeInitial)
    }
    val activeAvatarUrl = SessionManager.currentUserAvatarUrl ?: state.userAvatarUrl
    val fullAvatarUrl = remember(activeAvatarUrl) { resolveFullAvatarUrl(activeAvatarUrl) }

    val visibleSortOptions = remember(state.selectedType) {
        if (state.selectedType == AnnouncementType.OFFER) {
            AnnouncementSortOption.entries.filter { it != AnnouncementSortOption.URGENT }
        } else {
            AnnouncementSortOption.entries
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = DesertSand,
            topBar = {
                ScreenTopBar(
                    title = stringResource(R.string.feed_title),
                    unreadChatCount = unreadChatCount,
                    avatarUrl = fullAvatarUrl,
                    fallbackLetter = avatarLetters,
                    onMenuClick = { isNavDrawerOpen = true },
                    onProfileClick = onProfileClick
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onCreateRequestClick,
                    containerColor = RadarOrange,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.feed_create_cd)
                    )
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                FeedSearchField(
                    query = state.searchQuery,
                    placeholder = stringResource(R.string.feed_search_placeholder),
                    onQueryChange = viewModel::onSearchQueryChange
                )
                SegmentedTabsRow(
                    tabs = listOf(
                        stringResource(R.string.feed_tab_all) to (state.selectedType == null),
                        stringResource(R.string.feed_tab_requests) to (state.selectedType == AnnouncementType.REQUEST),
                        stringResource(R.string.feed_tab_offers) to (state.selectedType == AnnouncementType.OFFER)
                    ),
                    onTabSelected = { index ->
                        when (index) {
                            0 -> viewModel.onTypeSelect(null)
                            1 -> viewModel.onTypeSelect(AnnouncementType.REQUEST)
                            2 -> viewModel.onTypeSelect(AnnouncementType.OFFER)
                        }
                    }
                )
                FilterAndSortBar(
                    activeFiltersCount = state.activeFiltersCount,
                    onOpenFilters = {
                        draftCategory = state.selectedCategory
                        draftRadiusKm = state.selectedRadiusKm
                        draftOnlyMy = state.onlyMyAnnouncements
                        isFilterDrawerOpen = true
                    },
                    sortOptions = visibleSortOptions,
                    selectedSort = state.selectedSort,
                    isNonDefaultSort = state.selectedSort != AnnouncementSortOption.NEWEST,
                    sortLabelProvider = { stringResource(it.labelResId) },
                    onSortSelected = { option ->
                        if (option == AnnouncementSortOption.NEAREST && (state.userLat == null || state.userLng == null)) {
                            pendingSortAfterPermission = option
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            viewModel.onSortSelect(context, option)
                        }
                    }
                )
                state.locationStatusNote?.let { note ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, BorderSand),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = RadarOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = note.asString(),
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                color = CharcoalDark,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = viewModel::dismissLocationNote,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.common_close),
                                    tint = DeepSage,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = OliveGreen)
                        }
                    }
                    state.errorMessage != null -> {
                        FeedErrorView(
                            errorMessage = state.errorMessage?.asString() ?: stringResource(R.string.feed_load_error),
                            onRetry = { viewModel.loadFeed(reset = true) }
                        )
                    }
                    state.announcements.isEmpty() -> {
                        FeedEmptyView(
                            message = stringResource(
                                if (state.onlyMyAnnouncements) R.string.feed_empty_mine_title else R.string.feed_empty_title
                            ),
                            subMessage = stringResource(
                                if (state.onlyMyAnnouncements) R.string.feed_empty_mine_subtitle else R.string.feed_empty_subtitle
                            )
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(state.announcements, key = { it.id }) { item ->
                                val isOwn = state.onlyMyAnnouncements ||
                                        (item.authorId != null && item.authorId == SessionManager.currentUserId)
                                AnnouncementCard(
                                    item = item,
                                    isMyAnnouncement = isOwn,
                                    onCloseClick = { viewModel.onCloseAnnouncement(item.id) },
                                    onEditClick = onEditClick,
                                    onCardClick = { onAnnouncementClick(item.id) },
                                    onAuthorClick = onAuthorClick
                                )
                            }
                            if (state.hasMore && !state.onlyMyAnnouncements) {
                                item(key = "load_more_footer") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = pluralStringResource(
                                                R.plurals.feed_pagination_summary,
                                                state.announcements.size,
                                                state.announcements.size,
                                                state.currentPage
                                            ),
                                            fontFamily = Montserrat,
                                            fontSize = 12.sp,
                                            color = DeepSage
                                        )
                                        Button(
                                            onClick = { viewModel.loadMoreAnnouncements() },
                                            enabled = !state.isLoadingMore,
                                            colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                        ) {
                                            if (state.isLoadingMore) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else {
                                                Text(
                                                    text = stringResource(R.string.common_load_more),
                                                    fontFamily = Montserrat,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        AppNavigationDrawer(
            isOpen = isNavDrawerOpen,
            selectedItem = "Announcements",
            avatarUrl = fullAvatarUrl,
            fallbackLetter = avatarLetters,
            unreadChatCount = unreadChatCount,
            onClose = { isNavDrawerOpen = false },
            onMapClick = onMapClick,
            onAnnouncementsClick = {},
            onGatheringsClick = onGatheringsClick,
            onChatClick = onChatClick,
            onProfileClick = onProfileClick,
            onSignOutClick = onSignOutClick
        )
        RightFilterDrawer(
            isOpen = isFilterDrawerOpen,
            ownItemsLabel = stringResource(R.string.feed_my_announcements),
            onlyMine = draftOnlyMy,
            onOnlyMineChange = { draftOnlyMy = it },
            categories = state.categories,
            selectedCategory = draftCategory,
            onCategoryChange = { draftCategory = it },
            onReset = {
                draftCategory = null
                draftRadiusKm = null
                draftOnlyMy = false
                viewModel.resetDrawerFilters()
                isFilterDrawerOpen = false
            },
            onApply = {
                if (draftRadiusKm != null && (state.userLat == null || state.userLng == null)) {
                    pendingFilterApplyAfterPermission = true
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                } else {
                    viewModel.applyDrawerFilters(
                        context = context,
                        category = draftCategory,
                        radiusKm = draftRadiusKm,
                        onlyMy = draftOnlyMy
                    )
                    isFilterDrawerOpen = false
                }
            },
            onDismiss = { isFilterDrawerOpen = false },
            extraContent = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.filter_search_radius),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = CharcoalDark
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FEED_SEARCH_RADII_KM.forEach { radius ->
                            FilterPillChip(
                                text = if (radius == null) stringResource(R.string.filter_any_distance)
                                else stringResource(R.string.filter_radius_km, radius),
                                selected = draftRadiusKm == radius,
                                onClick = { draftRadiusKm = radius }
                            )
                        }
                    }
                }
            }
        )
    }
}

private val cardLocationCache = ConcurrentHashMap<String, String>()

@Composable
fun AnnouncementCard(
    item: AnnouncementItem,
    isMyAnnouncement: Boolean = false,
    onCloseClick: () -> Unit = {},
    onEditClick: (AnnouncementItem) -> Unit = {},
    onCardClick: () -> Unit = {},
    onAuthorClick: (Int) -> Unit = {}
) {
    val isOffer = item.type == AnnouncementType.OFFER
    val context = LocalContext.current
    val cardBgColor = Color(0xFFFDFDF9)
    val cardBorderColor = if (isOffer) OliveGreen.copy(alpha = 0.45f) else RequestCardBorder
    val isClosed = item.status?.equals("Closed", ignoreCase = true) == true
    var showConfirmDialog by remember { mutableStateOf(false) }
    val currentLang by LocaleManager.currentLanguage.collectAsState()

    val coordKey = remember(item.latitude, item.longitude, currentLang) {
        if (item.latitude != null && item.longitude != null && item.latitude != 0.0 && item.longitude != 0.0) {
            String.format(Locale.US, "%s:%.4f,%.4f", currentLang, item.latitude, item.longitude)
        } else null
    }
    var placeName by remember(coordKey) { mutableStateOf(coordKey?.let { cardLocationCache[it] }) }
    var authorRating by remember(item.authorId, item.authorRating) {
        mutableDoubleStateOf(item.authorId?.let { ProfileRepository.getCachedRating(it) } ?: item.authorRating)
    }

    LaunchedEffect(item.authorId) {
        val uid = item.authorId
        if (uid != null && ProfileRepository.getCachedRating(uid) == null) {
            try {
                val resp = ApiClient.profileService.getPublicProfile(uid)
                val r = resp.body()?.rating
                if (resp.isSuccessful && r != null) {
                    ProfileRepository.cacheRating(uid, r)
                    authorRating = r
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(coordKey) {
        val lat = item.latitude
        val lng = item.longitude
        if (coordKey != null && placeName == null && lat != null && lng != null) {
            val resolved = withContext(Dispatchers.IO) {
                try {
                    val geocoder = Geocoder(context, LocaleManager.currentLocale())
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lng, 1)
                    if (!addresses.isNullOrEmpty()) {
                        val addr = addresses[0]
                        val locality = addr.locality ?: addr.subAdminArea ?: addr.adminArea
                        val subLocality = addr.subLocality
                        when {
                            !locality.isNullOrBlank() && !subLocality.isNullOrBlank() -> "$locality, $subLocality"
                            !locality.isNullOrBlank() -> locality
                            else -> addr.getAddressLine(0)
                        }
                    } else null
                } catch (_: Exception) {
                    null
                } ?: try {
                    val response = ApiClient.geocodingService.reverseGeocode(lat, lng)
                    val addrMap = response.body()?.address
                    if (response.isSuccessful && addrMap != null) {
                        val city = (addrMap["city"] ?: addrMap["town"] ?: addrMap["village"] ?: addrMap["state"])?.toString()
                        val suburb = (addrMap["suburb"] ?: addrMap["district"])?.toString()
                        listOfNotNull(city, suburb)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")
                            .ifEmpty { response.body()?.displayName }
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
            if (!resolved.isNullOrBlank()) {
                cardLocationCache[coordKey] = resolved
                placeName = resolved
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = {
                Text(
                    stringResource(R.string.feed_close_dialog_title),
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text(stringResource(R.string.feed_close_dialog_text), fontFamily = Montserrat) },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onCloseClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.feed_close_dialog_confirm), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text(stringResource(R.string.common_cancel), color = CharcoalDark)
                }
            },
            containerColor = DesertSand,
            shape = RoundedCornerShape(14.dp)
        )
    }

    val authorDisplayName = item.authorName.ifBlank {
        stringResource(if (isMyAnnouncement) R.string.common_me else R.string.common_user)
    }
    val authorFallbackInitial = stringResource(R.string.common_me_initial)
    val authorInitials = remember(authorDisplayName, authorFallbackInitial) {
        userInitials(authorDisplayName, authorFallbackInitial)
    }
    val authorFullAvatarUrl = remember(item.authorAvatarUrl) { resolveFullAvatarUrl(item.authorAvatarUrl) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = cardBorderColor, shape = RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (isOffer) {
                    Modifier.drawWithContent {
                        drawContent()
                        drawRect(
                            color = OliveGreen,
                            topLeft = Offset.Zero,
                            size = Size(width = 4.dp.toPx(), height = size.height)
                        )
                    }
                } else Modifier
            )
            .clickable { onCardClick() }
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isOffer) OliveGreen else SegmentedTrackBg
                    ) {
                        Text(
                            text = stringResource(if (isOffer) R.string.type_offer_short else R.string.type_request_short),
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOffer) Color.White else CharcoalDark,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SegmentedTrackBg.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = CategoryLocalization.localize(item.categoryName),
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = DeepSage,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isMyAnnouncement) {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFEEF2E0)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = OliveGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.feed_your_request),
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OliveGreen
                                )
                            }
                        }
                    } else if (item.isUrgent && !isOffer) {
                        Surface(shape = RoundedCornerShape(8.dp), color = RadarOrange.copy(alpha = 0.15f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = RadarOrange,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.common_urgent),
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RadarOrange
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = item.title,
                fontFamily = Montserrat,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.description,
                fontFamily = Montserrat,
                fontSize = 13.sp,
                color = DeepSage,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (item.createdDateFormatted != null || item.expiryDateFormatted != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = DateStripBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item.createdDateFormatted?.let { created ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Event,
                                    contentDescription = null,
                                    tint = DeepSage,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.common_created_date, created),
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    color = DeepSage
                                )
                            }
                        }
                        item.expiryDateFormatted?.let { expiry ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = RadarOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.common_expires_date, expiry),
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RadarOrange
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (isOffer) OliveGreen else DeepSage,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val defaultLocation = stringResource(R.string.common_ukraine)
                    val distanceSuffix = if (item.distanceKm > 0.0) {
                        stringResource(R.string.feed_distance_dot, item.distanceKm)
                    } else ""
                    val locationDisplay = "${placeName ?: defaultLocation}$distanceSuffix"
                    Text(
                        text = locationDisplay,
                        fontFamily = Montserrat,
                        fontSize = 12.sp,
                        color = DeepSage,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .then(if (item.authorId != null) Modifier.clickable { onAuthorClick(item.authorId) } else Modifier)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    UserAvatarBadge(
                        avatarUrl = authorFullAvatarUrl,
                        fallbackLetter = authorInitials,
                        size = 22.dp,
                        fontSize = 9.sp
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = authorDisplayName,
                        fontFamily = Montserrat,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CharcoalDark
                    )
                    if (isOffer) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = RadarOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", authorRating),
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = RadarOrange
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isClosed) {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.feed_announcement_closed),
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            color = DeepSage
                        )
                    }
                } else if (isMyAnnouncement) {
                    OutlinedButton(
                        onClick = { onEditClick(item) },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, OliveGreen),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.common_edit),
                            tint = OliveGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { showConfirmDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.feed_mark_completed),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Button(
                        onClick = { onCardClick() },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isOffer) DeepSage else OliveGreen),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Text(
                            text = stringResource(if (isOffer) R.string.feed_contact_volunteer else R.string.feed_help_action),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = { shareAnnouncement(context, item) },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, BorderSand),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = stringResource(R.string.common_share),
                        tint = DeepSage,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}