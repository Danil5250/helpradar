package ua.helpradar.app.presentation.gatherings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.presentation.common.AppNavigationDrawer
import ua.helpradar.app.presentation.common.FeedSearchField
import ua.helpradar.app.presentation.common.FilterAndSortBar
import ua.helpradar.app.presentation.common.RightFilterDrawer
import ua.helpradar.app.presentation.common.ScreenTopBar
import ua.helpradar.app.presentation.common.SegmentedTabsRow
import ua.helpradar.app.presentation.common.UserAvatarBadge
import ua.helpradar.app.presentation.common.resolveFullAvatarUrl
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GatheringsScreen(
    onNavigateToFeed: () -> Unit = {},
    onCreateGatheringClick: () -> Unit = {},
    onMapClick: () -> Unit = {},
    onChatClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onGatheringClick: (Int) -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
    viewModel: GatheringsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val chatRepository = remember { ChatRepository() }
    val unreadChatCount by ChatRepository.unreadCount.collectAsState()
    var openingChatGatheringId by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(SessionManager.currentUserId) {
        if (SessionManager.isLoggedIn) {
            chatRepository.ensureConnected(context)
        }
    }

    OnResumeEffect { viewModel.loadGatherings(reset = true) }

    var isDrawerOpen by remember { mutableStateOf(false) }
    var isFilterDrawerOpen by remember { mutableStateOf(false) }
    var draftCategory by remember { mutableStateOf<String?>(null) }
    var draftOnlyMine by remember { mutableStateOf(false) }
    var selectedSort by remember { mutableStateOf(viewModel.getSelectedSort()) }

    val activeFiltersCount = remember(state.selectedCategory, state.onlyMine) {
        listOfNotNull(state.selectedCategory, if (state.onlyMine) true else null).size
    }

    BackHandler(enabled = isDrawerOpen || isFilterDrawerOpen) {
        isDrawerOpen = false
        isFilterDrawerOpen = false
    }

    val fallbackMeInitial = stringResource(R.string.common_me_initial)
    val avatarLetters = remember(state.userName, fallbackMeInitial) {
        userInitials(state.userName, fallbackMeInitial)
    }
    val fullAvatarUrl = remember(state.userAvatarUrl) {
        resolveFullAvatarUrl(state.userAvatarUrl)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = DesertSand,
            topBar = {
                ScreenTopBar(
                    title = stringResource(R.string.gatherings_title),
                    unreadChatCount = unreadChatCount,
                    avatarUrl = fullAvatarUrl,
                    fallbackLetter = avatarLetters,
                    onMenuClick = { isDrawerOpen = true },
                    onProfileClick = onProfileClick
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onCreateGatheringClick,
                    containerColor = RadarOrange,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.gatherings_create_cd)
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
                    placeholder = stringResource(R.string.gatherings_search_placeholder),
                    onQueryChange = viewModel::onSearchQueryChange
                )

                SegmentedTabsRow(
                    tabs = listOf(
                        stringResource(R.string.gatherings_tab_all) to (state.selectedStatusFilter == null),
                        stringResource(R.string.gatherings_tab_urgent) to (state.selectedStatusFilter == GatheringStatus.URGENT),
                        stringResource(R.string.gatherings_tab_completed) to (state.selectedStatusFilter == GatheringStatus.COMPLETED)
                    ),
                    onTabSelected = { index ->
                        val nextStatus = when (index) {
                            1 -> GatheringStatus.URGENT
                            2 -> GatheringStatus.COMPLETED
                            else -> null
                        }
                        viewModel.selectTab(state.onlyMine, nextStatus)
                    }
                )

                FilterAndSortBar(
                    activeFiltersCount = activeFiltersCount,
                    onOpenFilters = {
                        draftCategory = state.selectedCategory
                        draftOnlyMine = state.onlyMine
                        isFilterDrawerOpen = true
                    },
                    sortOptions = GatheringSortOption.entries,
                    selectedSort = selectedSort,
                    isNonDefaultSort = selectedSort != GatheringSortOption.NEWEST,
                    sortLabelProvider = { stringResource(it.labelResId) },
                    onSortSelected = { option ->
                        selectedSort = option
                        viewModel.onSortSelect(option)
                    }
                )

                if (state.onlyMine && state.myGatherings.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF3F4E28),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.gatherings_total_collected),
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    color = Color(0xFFC7DDB5)
                                )
                                Text(
                                    text = "${formatGatheringAmount(state.totalCollectedAmount)} ₴",
                                    fontFamily = KharkivTone,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = pluralStringResource(
                                    R.plurals.gatherings_active_count_short,
                                    state.activeCampaignsCount,
                                    state.activeCampaignsCount
                                ),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color(0xFFC7DDB5)
                            )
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
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = state.errorMessage?.asString() ?: stringResource(R.string.gatherings_load_error),
                                fontFamily = Montserrat,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.loadGatherings() },
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(stringResource(R.string.common_retry), fontFamily = Montserrat, color = Color.White)
                            }
                        }
                    }
                    state.gatherings.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(
                                    if (state.onlyMine) R.string.gatherings_empty_mine else R.string.gatherings_empty_filtered
                                ),
                                fontFamily = Montserrat,
                                color = DeepSage,
                                fontSize = 14.sp
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(state.gatherings, key = { it.id }) { item ->
                                GatheringCardItem(
                                    item = item,
                                    isOpeningChat = openingChatGatheringId == item.id,
                                    onSupportClick = {
                                        val url = if (item.jarUrl.startsWith("http")) item.jarUrl else "https://${item.jarUrl}"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    },
                                    onAskClick = {
                                        val authorId = item.authorId ?: return@GatheringCardItem
                                        if (openingChatGatheringId != null || authorId <= 0) return@GatheringCardItem
                                        coroutineScope.launch {
                                            openingChatGatheringId = item.id
                                            when (
                                                val res = chatRepository.openDialogue(
                                                    gatheringId = item.id,
                                                    otherUserId = authorId
                                                )
                                            ) {
                                                is Resource.Success -> onOpenChat(res.data)
                                                is Resource.Error -> Toast.makeText(
                                                    context,
                                                    res.uiText.asString(context),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            openingChatGatheringId = null
                                        }
                                    },
                                    onCloseClick = { viewModel.closeGathering(item.id) },
                                    onCardClick = { onGatheringClick(item.id) }
                                )
                            }
                            if (state.hasMore && !state.onlyMine) {
                                item(key = "gatherings_load_more") {
                                    Button(
                                        onClick = { viewModel.loadMoreGatherings() },
                                        enabled = !state.isLoadingMore,
                                        colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (state.isLoadingMore) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(stringResource(R.string.common_load_more), fontFamily = Montserrat)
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
            isOpen = isDrawerOpen,
            selectedItem = "Gatherings",
            avatarUrl = fullAvatarUrl,
            fallbackLetter = avatarLetters,
            unreadChatCount = unreadChatCount,
            onClose = { isDrawerOpen = false },
            onMapClick = onMapClick,
            onAnnouncementsClick = onNavigateToFeed,
            onGatheringsClick = {},
            onChatClick = onChatClick,
            onProfileClick = onProfileClick,
            onSignOutClick = onSignOutClick
        )

        RightFilterDrawer(
            isOpen = isFilterDrawerOpen,
            ownItemsLabel = stringResource(R.string.gatherings_my_gatherings),
            onlyMine = draftOnlyMine,
            onOnlyMineChange = { draftOnlyMine = it },
            categories = state.categories,
            selectedCategory = draftCategory,
            onCategoryChange = { draftCategory = it },
            onReset = {
                draftCategory = null
                draftOnlyMine = false
                viewModel.resetDrawerFilters()
                isFilterDrawerOpen = false
            },
            onApply = {
                viewModel.applyDrawerFilters(
                    category = draftCategory,
                    onlyMine = draftOnlyMine
                )
                isFilterDrawerOpen = false
            },
            onDismiss = { isFilterDrawerOpen = false }
        )
    }
}

@Composable
fun GatheringCardItem(
    item: GatheringItem,
    isOpeningChat: Boolean = false,
    onSupportClick: () -> Unit = {},
    onAskClick: () -> Unit = {},
    onCloseClick: () -> Unit = {},
    onCardClick: () -> Unit = {}
) {
    val authorId = item.authorId
    val showSupportBtn = item.status != GatheringStatus.COMPLETED && !item.isMine
    val showAskBtn = !item.isMine && SessionManager.isLoggedIn && authorId != null && authorId > 0
    val showCloseBtn = item.isMine && item.status != GatheringStatus.COMPLETED

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderSand.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCardClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UserAvatarBadge(
                        avatarUrl = resolveFullAvatarUrl(item.authorAvatarUrl),
                        fallbackLetter = item.authorInitials,
                        size = 38.dp,
                        fontSize = 13.sp
                    )
                    Column {
                        Text(
                            text = item.authorName.ifBlank { stringResource(R.string.common_user) },
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = CharcoalDark
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (item.authorRating > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.common_rating_value,
                                        String.format(Locale.US, "%.1f", item.authorRating)
                                    ),
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    color = DeepSage
                                )
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFFB300),
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.common_user),
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    color = DeepSage
                                )
                            }
                        }
                    }
                }
                GatheringStatusBadge(item.status)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = item.title,
                fontFamily = KharkivTone,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = CharcoalDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = item.description,
                fontFamily = Montserrat,
                fontSize = 13.sp,
                color = CharcoalDark.copy(alpha = 0.8f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFECEFE6)) {
                Text(
                    text = CategoryLocalization.localize(item.category),
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = DeepSage,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            GatheringProgressSection(item = item)

            if (item.jarUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                GatheringJarLinkRow(jarUrl = item.jarUrl)
            }

            if (showSupportBtn || showAskBtn || showCloseBtn) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSupportBtn) {
                        Button(
                            onClick = onSupportClick,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.gatherings_support),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (showAskBtn) {
                        OutlinedButton(
                            onClick = onAskClick,
                            enabled = !isOpeningChat,
                            shape = CircleShape,
                            border = BorderStroke(1.2.dp, OliveGreen),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = OliveGreen),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            if (isOpeningChat) {
                                CircularProgressIndicator(
                                    color = OliveGreen,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.gatherings_ask),
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = OliveGreen,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    if (showCloseBtn) {
                        OutlinedButton(
                            onClick = onCloseClick,
                            shape = CircleShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.gatherings_close),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}