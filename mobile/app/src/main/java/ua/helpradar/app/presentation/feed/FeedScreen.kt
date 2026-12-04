package ua.helpradar.app.presentation.feed

import android.location.Geocoder
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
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

@OptIn(ExperimentalMaterial3Api::class)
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
    val badgeBlue = Color(0xFF2563EB)

    LaunchedEffect(SessionManager.currentUserId) {
        if (SessionManager.isLoggedIn) {
            ChatRepository().ensureConnected(context)
        }
    }

    var isDrawerOpen by remember { mutableStateOf(false) }
    val drawerProgress by animateFloatAsState(
        targetValue = if (isDrawerOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "drawer_progress"
    )
    var selectedDrawerItem by remember { mutableStateOf("Announcements") }

    BackHandler(enabled = isDrawerOpen) {
        isDrawerOpen = false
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
                                IconButton(onClick = { isDrawerOpen = true }) {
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
                // Пошук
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

                // Сегментований табліст "Усі / Потреби / Пропозиції" + кнопка "Мої оголошення"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = SegmentedTrackBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(43.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FeedTypeTab(
                                label = "Усі",
                                isSelected = state.selectedType == null && !state.onlyMyAnnouncements,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.onToggleOnlyMy(false)
                                    viewModel.onTypeSelect(null)
                                }
                            )
                            FeedTypeTab(
                                label = "Потреби",
                                isSelected = state.selectedType == AnnouncementType.REQUEST && !state.onlyMyAnnouncements,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.onToggleOnlyMy(false)
                                    viewModel.onTypeSelect(AnnouncementType.REQUEST)
                                }
                            )
                            FeedTypeTab(
                                label = "Пропозиції",
                                isSelected = state.selectedType == AnnouncementType.OFFER && !state.onlyMyAnnouncements,
                                modifier = Modifier.weight(1.15f),
                                onClick = {
                                    viewModel.onToggleOnlyMy(false)
                                    viewModel.onTypeSelect(AnnouncementType.OFFER)
                                }
                            )
                        }
                    }

                    val mySelected = state.onlyMyAnnouncements
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (mySelected) OliveGreen else Color.White,
                        border = BorderStroke(1.dp, if (mySelected) OliveGreen else BorderSand),
                        modifier = Modifier
                            .height(43.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { viewModel.onToggleOnlyMy(!state.onlyMyAnnouncements) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = if (mySelected) Color.White else CharcoalDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Мої",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = if (mySelected) Color.White else CharcoalDark,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Рядок "Категорії" + горизонтальний список чипсів
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Label,
                            contentDescription = null,
                            tint = SegmentedInactiveText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Категорії",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = DeepSage
                        )
                    }

                    state.categories.forEach { category ->
                        val isSelected = state.selectedCategory == category.name
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.onCategorySelect(category.name) },
                            label = {
                                Text(
                                    text = CategoryLocalization.localize(category.name, category.id),
                                    fontFamily = Montserrat,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFEEF2E0),
                                selectedLabelColor = OliveGreen,
                                containerColor = Color.White,
                                labelColor = SegmentedInactiveText
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = BorderSand,
                                selectedBorderColor = OliveGreen
                            )
                        )
                    }
                }

                // Список оголошень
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
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp),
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

        // Бокове меню (Navigation Drawer)
        if (drawerProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f * drawerProgress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isDrawerOpen = false
                    }
            )
            Box(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .offset {
                        val drawerWidthPx = 300.dp.toPx()
                        IntOffset(
                            x = (-drawerWidthPx * (1f - drawerProgress)).roundToInt(),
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
                    ) { /* Блокуємо проклікування крізь меню */ }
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
                        IconButton(onClick = { isDrawerOpen = false }) {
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
                                isDrawerOpen = false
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
                                isDrawerOpen = false
                                onMapClick()
                            }
                        )
                        DrawerItem(
                            icon = Icons.Default.Search,
                            title = "Оголошення",
                            isSelected = selectedDrawerItem == "Announcements",
                            onClick = {
                                selectedDrawerItem = "Announcements"
                                isDrawerOpen = false
                            }
                        )
                        DrawerItem(
                            icon = Icons.Default.Event,
                            title = "Збори",
                            isSelected = selectedDrawerItem == "Gatherings",
                            onClick = {
                                selectedDrawerItem = "Gatherings"
                                isDrawerOpen = false
                                onGatheringsClick()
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
                                isDrawerOpen = false
                                onChatClick()
                            }
                        )
                        DrawerItem(
                            icon = Icons.Default.Person,
                            title = "Профіль",
                            isSelected = selectedDrawerItem == "Profile",
                            onClick = {
                                selectedDrawerItem = "Profile"
                                isDrawerOpen = false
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
                                isDrawerOpen = false
                                onSignOutClick()
                            },
                            colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent)
                        )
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
                fontSize = 11.sp,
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

    // Зберігаємо кольорове розрізнення між Пропозиціями (зелений відтінок) та Потребами (світлий фон)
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
            // Верхній рядок: тип, категорія та бейджі ("Ваш запит" / "Терміново")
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
                    Text(
                        text = placeName ?: "Україна",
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