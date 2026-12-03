package ua.helpradar.app.presentation.feed

import android.Manifest
import android.location.Geocoder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.data.repository.ProfileRepository
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import ua.helpradar.app.util.ShareUtils.shareAnnouncement
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

private val SegmentedTrackBg = Color(0xFFEDF1EB)
private val SegmentedInactiveText = Color(0xFF849084)
private val RequestCardBorder = Color(0xFFCDDBBD)
private val DateStripBg = Color(0xFFF3F2EC)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FeedScreen(
    onCreateRequestClick: () -> Unit,
    onProfileClick: () -> Unit,
    onMapClick: () -> Unit = {},
    onChatClick: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onAnnouncementClick: (Int) -> Unit = {},
    onEditClick: (AnnouncementItem) -> Unit = {},
    onAuthorClick: (Int) -> Unit = {},
    viewModel: FeedViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val unreadChatCount by ChatRepository.unreadCount.collectAsState()
    val badgeBlue = Color(0xFF2563EB)

    LaunchedEffect(SessionManager.currentUserId) {
        if (SessionManager.isLoggedIn) {
            ChatRepository().ensureConnected(context)
        }
    }

    // Ліве меню навігації
    var isNavDrawerOpen by remember { mutableStateOf(false) }
    val navDrawerProgress by animateFloatAsState(
        targetValue = if (isNavDrawerOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "nav_drawer_progress"
    )
    var selectedDrawerItem by remember { mutableStateOf("Announcements") }

    // Праве бокове меню фільтрів (Категорія, Радіус, Мої оголошення)
    var isFilterDrawerOpen by remember { mutableStateOf(false) }
    val filterDrawerProgress by animateFloatAsState(
        targetValue = if (isFilterDrawerOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "filter_drawer_progress"
    )

    // Локальний чернетковий стан правої шторки фільтрів
    var draftCategory by remember { mutableStateOf<String?>(null) }
    var draftRadiusKm by remember { mutableStateOf<Int?>(null) }
    var draftOnlyMy by remember { mutableStateOf(false) }

    // Меню сортування
    var isSortMenuExpanded by remember { mutableStateOf(false) }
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

    val avatarLetters = remember(state.userName) {
        val parts = state.userName.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> "U"
        }
    }

    val fullAvatarUrl = remember(state.userAvatarUrl) {
        val raw = state.userAvatarUrl?.trim()
        if (!raw.isNullOrBlank() && !raw.contains("default")) {
            if (raw.startsWith("http")) raw else "http://10.0.2.2:3000$raw"
        } else null
    }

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
                Surface(
                    color = DesertSand,
                    shadowElevation = 0.dp
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(onClick = { isNavDrawerOpen = true }) {
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        Icon(
                                            imageVector = Icons.Default.Menu,
                                            contentDescription = "Меню",
                                            tint = OliveGreen
                                        )
                                        if (unreadChatCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = 2.dp, y = (-2).dp)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(badgeBlue)
                                                    .border(1.5.dp, DesertSand, CircleShape)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Запити про допомогу",
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = OliveGreen
                                )
                            }

                            UserAvatarBadge(
                                avatarUrl = fullAvatarUrl,
                                fallbackLetter = avatarLetters,
                                onClick = onProfileClick
                            )
                        }
                        HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onCreateRequestClick,
                    containerColor = RadarOrange,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Створити запит")
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // 1. Пошук
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    textStyle = TextStyle(
                        fontFamily = Montserrat,
                        fontSize = 14.sp,
                        color = CharcoalDark
                    ),
                    placeholder = {
                        Text(
                            text = "Пошук потреб або допомоги...",
                            fontFamily = Montserrat,
                            color = PlaceholderSage,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = SegmentedInactiveText
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = OliveGreen,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )

                // 2. Перемикач "Усі / Потреби / Пропозиції" на всю ширину екрана
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = SegmentedTrackBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(43.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FeedTypeTab(
                            label = "Усі",
                            isSelected = state.selectedType == null,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.onTypeSelect(null) }
                        )
                        FeedTypeTab(
                            label = "Потреби",
                            isSelected = state.selectedType == AnnouncementType.REQUEST,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.onTypeSelect(AnnouncementType.REQUEST) }
                        )
                        FeedTypeTab(
                            label = "Пропозиції",
                            isSelected = state.selectedType == AnnouncementType.OFFER,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.onTypeSelect(AnnouncementType.OFFER) }
                        )
                    }
                }

                // 3. Дві кнопки на всю ширину: "Фільтри" та "Сортування"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasActiveFilters = state.activeFiltersCount > 0
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (hasActiveFilters) Color(0xFFEEF2E0) else Color.White,
                        border = BorderStroke(1.dp, if (hasActiveFilters) OliveGreen else BorderSand),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable {
                                draftCategory = state.selectedCategory
                                draftRadiusKm = state.selectedRadiusKm
                                draftOnlyMy = state.onlyMyAnnouncements
                                isFilterDrawerOpen = true
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = if (hasActiveFilters) OliveGreen else CharcoalDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Фільтри",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = if (hasActiveFilters) OliveGreen else CharcoalDark
                            )
                            if (hasActiveFilters) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = OliveGreen
                                ) {
                                    Text(
                                        text = state.activeFiltersCount.toString(),
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        val isNonDefaultSort = state.selectedSort != AnnouncementSortOption.NEWEST
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (isNonDefaultSort) Color(0xFFEEF2E0) else Color.White,
                            border = BorderStroke(1.dp, if (isNonDefaultSort) OliveGreen else BorderSand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable { isSortMenuExpanded = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = null,
                                    tint = if (isNonDefaultSort) OliveGreen else CharcoalDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isNonDefaultSort) state.selectedSort.label else "Сортування",
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (isNonDefaultSort) OliveGreen else CharcoalDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (isNonDefaultSort) OliveGreen else DeepSage,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = isSortMenuExpanded,
                            onDismissRequest = { isSortMenuExpanded = false }
                        ) {
                            visibleSortOptions.forEach { option ->
                                val selected = state.selectedSort == option
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            fontFamily = Montserrat,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = if (selected) OliveGreen else CharcoalDark
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = OliveGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        isSortMenuExpanded = false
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
                            }
                        }
                    }
                }

                // Підказка щодо геолокації (якщо користувач обрав радіус/найближчі без GPS)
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
                                text = note,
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
                                    contentDescription = "Закрити",
                                    tint = DeepSage,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                // 4. Список оголошень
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
                            errorMessage = state.errorMessage ?: "Не вдалося завантажити оголошення",
                            onRetry = { viewModel.loadFeed(reset = true) }
                        )
                    }
                    state.announcements.isEmpty() -> {
                        FeedEmptyView(
                            message = if (state.onlyMyAnnouncements) "У вас немає власних оголошень" else "Оголошень не знайдено",
                            subMessage = if (state.onlyMyAnnouncements)
                                "Ви ще не публікували оголошень. Натисніть кнопку «+» нижче, щоб створити перше."
                            else
                                "За вибраними критеріями немає оголошень. Спробуйте змінити фільтри або створіть власне"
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
                                            text = "Показано ${state.announcements.size} оголошень (сторінка ${state.currentPage})",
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
                                                    text = "Завантажити ще",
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

        // Ліве навігаційне меню
        if (navDrawerProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f * navDrawerProgress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isNavDrawerOpen = false
                    }
            )
            Box(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .offset {
                        val drawerWidthPx = 300.dp.toPx()
                        IntOffset(
                            x = (-drawerWidthPx * (1f - navDrawerProgress)).roundToInt(),
                            y = 0
                        )
                    }
                    .clip(RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
                    .background(DesertSand)
                    .border(
                        width = 1.dp,
                        color = BorderSand,
                        shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { isNavDrawerOpen = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрити меню",
                                tint = CharcoalDark
                            )
                        }
                        Image(
                            painter = painterResource(id = R.drawable.logo_radar),
                            contentDescription = "HelpRadar Logo",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        UserAvatarBadge(
                            avatarUrl = fullAvatarUrl,
                            fallbackLetter = avatarLetters,
                            onClick = {
                                isNavDrawerOpen = false
                                onProfileClick()
                            }
                        )
                    }
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.5f), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DrawerItem(
                            icon = Icons.Default.LocationOn,
                            title = "Мапа",
                            isSelected = selectedDrawerItem == "Map",
                            onClick = {
                                selectedDrawerItem = "Map"
                                isNavDrawerOpen = false
                                onMapClick()
                            }
                        )
                        DrawerItem(
                            icon = Icons.Default.Search,
                            title = "Оголошення",
                            isSelected = selectedDrawerItem == "Announcements",
                            onClick = {
                                selectedDrawerItem = "Announcements"
                                isNavDrawerOpen = false
                            }
                        )
                        DrawerItem(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            title = "Чат",
                            isSelected = selectedDrawerItem == "Chat",
                            badgeCount = unreadChatCount,
                            badgeColor = badgeBlue,
                            onClick = {
                                selectedDrawerItem = "Chat"
                                isNavDrawerOpen = false
                                onChatClick()
                            }
                        )
                        DrawerItem(
                            icon = Icons.Default.Person,
                            title = "Профіль",
                            isSelected = selectedDrawerItem == "Profile",
                            onClick = {
                                selectedDrawerItem = "Profile"
                                isNavDrawerOpen = false
                                onProfileClick()
                            }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        NavigationDrawerItem(
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            label = {
                                Text(
                                    text = "Вийти з акаунта",
                                    fontFamily = Montserrat,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            selected = false,
                            onClick = {
                                isNavDrawerOpen = false
                                onSignOutClick()
                            },
                            colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent)
                        )
                    }
                }
            }
        }

        // Праве бокове меню фільтрів (Категорія, Радіус, Мої оголошення)
        if (filterDrawerProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f * filterDrawerProgress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isFilterDrawerOpen = false
                    }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(315.dp)
                    .fillMaxHeight()
                    .offset {
                        val drawerWidthPx = 315.dp.toPx()
                        IntOffset(
                            x = (drawerWidthPx * (1f - filterDrawerProgress)).roundToInt(),
                            y = 0
                        )
                    }
                    .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                    .background(DesertSand)
                    .border(
                        width = 1.dp,
                        color = BorderSand,
                        shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Шапка бокового меню фільтрів
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = OliveGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Фільтри",
                                fontFamily = KharkivTone,
                                fontSize = 19.sp,
                                color = CharcoalDark
                            )
                        }
                        IconButton(onClick = { isFilterDrawerOpen = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрити фільтри",
                                tint = CharcoalDark
                            )
                        }
                    }

                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)

                    // Контент фільтрів із прокруткою
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Секція 1: Мої оголошення
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Авторство",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = CharcoalDark
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (draftOnlyMy) Color(0xFFEEF2E0) else Color.White,
                                border = BorderStroke(1.dp, if (draftOnlyMy) OliveGreen else BorderSand),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { draftOnlyMy = !draftOnlyMy }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = if (draftOnlyMy) OliveGreen else DeepSage,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Мої оголошення",
                                            fontFamily = Montserrat,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = CharcoalDark
                                        )
                                    }
                                    Checkbox(
                                        checked = draftOnlyMy,
                                        onCheckedChange = { draftOnlyMy = it },
                                        colors = CheckboxDefaults.colors(checkedColor = OliveGreen)
                                    )
                                }
                            }
                        }

                        // Секція 2: Радіус пошуку
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Радіус пошуку",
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
                                    val selected = draftRadiusKm == radius
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) OliveGreen else Color.White,
                                        border = BorderStroke(1.dp, if (selected) OliveGreen else BorderSand),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .clickable { draftRadiusKm = radius }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Text(
                                                text = if (radius == null) "Будь-яка відстань" else "$radius км",
                                                fontFamily = Montserrat,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.sp,
                                                color = if (selected) Color.White else CharcoalDark
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Секція 3: Категорії
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Категорія",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = CharcoalDark
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val allCatSelected = draftCategory == null
                                Surface(
                                    shape = CircleShape,
                                    color = if (allCatSelected) OliveGreen else Color.White,
                                    border = BorderStroke(1.dp, if (allCatSelected) OliveGreen else BorderSand),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .clickable { draftCategory = null }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = "Усі категорії",
                                            fontFamily = Montserrat,
                                            fontWeight = if (allCatSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (allCatSelected) Color.White else CharcoalDark
                                        )
                                    }
                                }

                                state.categories.forEach { category ->
                                    val isSelected = draftCategory == category.name
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) OliveGreen else Color.White,
                                        border = BorderStroke(1.dp, if (isSelected) OliveGreen else BorderSand),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                draftCategory = if (isSelected) null else category.name
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Text(
                                                text = CategoryLocalization.localize(category.name, category.id),
                                                fontFamily = Montserrat,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.sp,
                                                color = if (isSelected) Color.White else CharcoalDark
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)

                    // Нижні кнопки дії: "Скинути" та "Застосувати"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftCategory = null
                                draftRadiusKm = null
                                draftOnlyMy = false
                                viewModel.resetDrawerFilters()
                                isFilterDrawerOpen = false
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, BorderSand),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text(
                                text = "Скинути",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = CharcoalDark
                            )
                        }

                        Button(
                            onClick = {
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
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(44.dp)
                        ) {
                            Text(
                                text = "Застосувати",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedTypeTab(
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) OliveGreen else Color.Transparent,
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Text(
                text = label,
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (isSelected) Color.White else SegmentedInactiveText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UserAvatarBadge(
    avatarUrl: String?,
    fallbackLetter: String,
    onClick: () -> Unit
) {
    var isLoaded by remember(avatarUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFFD5E0B5))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (!isLoaded) {
            Text(
                text = fallbackLetter,
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                color = OliveGreen,
                fontSize = 13.sp
            )
        }
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Аватар",
                contentScale = ContentScale.Crop,
                onSuccess = { isLoaded = true },
                onError = { isLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun DrawerItem(
    icon: ImageVector,
    title: String,
    isSelected: Boolean,
    badgeCount: Int = 0,
    badgeColor: Color = Color(0xFF2563EB),
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) Color.White else CharcoalDark
            )
        },
        label = {
            Text(
                text = title,
                fontFamily = Montserrat,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) Color.White else CharcoalDark
            )
        },
        badge = if (badgeCount > 0) {
            {
                Surface(
                    shape = CircleShape,
                    color = badgeColor
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        } else null,
        selected = isSelected,
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = OliveGreen,
            unselectedContainerColor = Color.Transparent
        ),
        modifier = Modifier.height(48.dp)
    )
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

    val cardBgColor = if (isOffer) SelectedRoleBg.copy(alpha = 0.92f) else Color(0xFFFDFDF9)
    val cardBorderColor = if (isOffer) OliveGreen.copy(alpha = 0.45f) else RequestCardBorder
    val isClosed = item.status?.equals("Closed", ignoreCase = true) == true
    var showConfirmDialog by remember { mutableStateOf(false) }

    val coordKey = remember(item.latitude, item.longitude) {
        if (item.latitude != null && item.longitude != null && item.latitude != 0.0 && item.longitude != 0.0) {
            String.format(Locale.US, "%.4f,%.4f", item.latitude, item.longitude)
        } else null
    }
    var placeName by remember(coordKey) {
        mutableStateOf(coordKey?.let { cardLocationCache[it] })
    }
    var authorRating by remember(item.authorId, item.authorRating) {
        mutableDoubleStateOf(
            item.authorId?.let { ProfileRepository.getCachedRating(it) } ?: item.authorRating
        )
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
                    val geocoder = Geocoder(context, Locale.Builder().setLanguage("uk").setRegion("UA").build())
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
                Text("Закрити оголошення?", fontFamily = Montserrat, fontWeight = FontWeight.Bold)
            },
            text = {
                Text("Оголошення отримає статус «Закрито» та зникне з активного пошуку.", fontFamily = Montserrat)
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onCloseClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Так, закрити", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Скасувати", color = CharcoalDark)
                }
            },
            containerColor = DesertSand,
            shape = RoundedCornerShape(14.dp)
        )
    }

    val authorInitials = remember(item.authorName) {
        val parts = item.authorName.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> "?"
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = cardBorderColor, shape = RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (isMyAnnouncement) {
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
                            text = if (isOffer) "Пропозиція" else "Потреба",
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
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFEEF2E0)
                        ) {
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
                                    text = "Ваш запит",
                                    fontFamily = Montserrat,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OliveGreen
                                )
                            }
                        }
                    } else if (item.isUrgent && !isOffer) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = RadarOrange.copy(alpha = 0.15f)
                        ) {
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
                                    text = "Терміново",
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
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DateStripBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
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
                                    text = "Створено: $created",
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
                                    text = "Діє до: $expiry",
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
                    val locationDisplay = buildString {
                        append(placeName ?: "Україна")
                        if (item.distanceKm > 0.0) {
                            append(String.format(Locale.US, " • %.1f км", item.distanceKm))
                        }
                    }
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
                        .then(
                            if (item.authorId != null) {
                                Modifier.clickable { onAuthorClick(item.authorId) }
                            } else Modifier
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD5E0B5)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = authorInitials,
                            fontFamily = Montserrat,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = OliveGreen
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = item.authorName,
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
                        onClick = { },
                        enabled = false,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Text(
                            text = "Оголошення завершено",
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
                            contentDescription = "Редагувати",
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
                            text = "Позначити як виконане",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Button(
                        onClick = { onCardClick() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOffer) DeepSage else OliveGreen
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Text(
                            text = if (isOffer) "Зв'язатися з волонтером" else "Допомогти",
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
                        contentDescription = "Поділитися",
                        tint = DeepSage,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}