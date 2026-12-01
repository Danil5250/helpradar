package ua.helpradar.app.presentation.feed

import android.location.Geocoder
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
import ua.helpradar.app.data.repository.ProfileRepository
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.ShareUtils.shareAnnouncement
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.util.CategoryLocalization

@OptIn(ExperimentalMaterial3Api::class)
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

    // Підключаємо Stream-сесію при старті головного екрану, щоб отримувати лічильник непрочитаних у реальному часі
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

    // Закриваємо меню системною кнопкою "Назад", якщо воно відкрите
    BackHandler(enabled = isDrawerOpen) {
        isDrawerOpen = false
    }

    val avatarLetter = remember(state.userName) {
        val name = state.userName.trim()
        if (name.isNotEmpty()) {
            name.first().uppercaseChar().toString()
        } else {
            "U"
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
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                IconButton(onClick = { isDrawerOpen = true }) {
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        Icon(
                                            imageVector = Icons.Default.Menu,
                                            contentDescription = "Меню",
                                            tint = CharcoalDark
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

                                Image(
                                    painter = painterResource(id = R.drawable.helpradar_logo),
                                    contentDescription = "HelpRadar Logo",
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }

                            UserAvatarBadge(
                                avatarUrl = fullAvatarUrl,
                                fallbackLetter = avatarLetter,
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
                    placeholder = {
                        Text(
                            text = "Пошук потреб або допомоги...",
                            fontFamily = Montserrat,
                            color = PlaceholderSage,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = DeepSage) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.8f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.8f),
                        focusedBorderColor = OliveGreen,
                        unfocusedBorderColor = BorderSand
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )

                // Фільтри типу + фільтр "Мої оголошення"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedType == null && !state.onlyMyAnnouncements,
                        onClick = {
                            viewModel.onToggleOnlyMy(false)
                            viewModel.onTypeSelect(null)
                        },
                        label = { Text("Усі", fontFamily = Montserrat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OliveGreen,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White.copy(alpha = 0.6f)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.selectedType == null && !state.onlyMyAnnouncements,
                            borderColor = BorderSand,
                            selectedBorderColor = OliveGreen
                        )
                    )

                    FilterChip(
                        selected = state.selectedType == AnnouncementType.REQUEST && !state.onlyMyAnnouncements,
                        onClick = {
                            viewModel.onToggleOnlyMy(false)
                            viewModel.onTypeSelect(AnnouncementType.REQUEST)
                        },
                        label = { Text("Потреби", fontFamily = Montserrat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OliveGreen,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White.copy(alpha = 0.6f)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.selectedType == AnnouncementType.REQUEST && !state.onlyMyAnnouncements,
                            borderColor = BorderSand,
                            selectedBorderColor = OliveGreen
                        )
                    )

                    FilterChip(
                        selected = state.selectedType == AnnouncementType.OFFER && !state.onlyMyAnnouncements,
                        onClick = {
                            viewModel.onToggleOnlyMy(false)
                            viewModel.onTypeSelect(AnnouncementType.OFFER)
                        },
                        label = { Text("Пропозиції", fontFamily = Montserrat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OliveGreen,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White.copy(alpha = 0.6f)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.selectedType == AnnouncementType.OFFER && !state.onlyMyAnnouncements,
                            borderColor = BorderSand,
                            selectedBorderColor = OliveGreen
                        )
                    )

                    FilterChip(
                        selected = state.onlyMyAnnouncements,
                        onClick = { viewModel.onToggleOnlyMy(!state.onlyMyAnnouncements) },
                        label = { Text("Мої оголошення", fontFamily = Montserrat, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (state.onlyMyAnnouncements) Color.White else DeepSage
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RadarOrange,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White.copy(alpha = 0.7f)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.onlyMyAnnouncements,
                            borderColor = BorderSand,
                            selectedBorderColor = RadarOrange
                        )
                    )
                }

                // Динамічні категорії з бекенду
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.categories.forEach { category ->
                        val isSelected = state.selectedCategory == category.name
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.onCategorySelect(category.name) },
                            label = {
                                Text(
                                    text = CategoryLocalization.localize(category.name, category.id),
                                    fontFamily = Montserrat,
                                    fontSize = 13.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OliveGreen,
                                selectedLabelColor = Color.White,
                                containerColor = Color.White.copy(alpha = 0.6f)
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

                // Відображення списку оголошень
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
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(state.announcements, key = { it.id }) { item ->
                                AnnouncementCard(
                                    item = item,
                                    isMyAnnouncement = state.onlyMyAnnouncements || (item.authorId != null && item.authorId == SessionManager.currentUserId),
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
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(46.dp)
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

        // Плавна анімація шторки через offset без конфліктуючих graphicsLayer-шарів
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
                            painter = painterResource(id = R.drawable.helpradar_logo),
                            contentDescription = "HelpRadar Logo",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )

                        UserAvatarBadge(
                            avatarUrl = fullAvatarUrl,
                            fallbackLetter = avatarLetter,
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
            .background(TacticalOlive.copy(alpha = 0.5f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (!isLoaded) {
            Text(
                text = fallbackLetter,
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                color = CharcoalDark,
                fontSize = 15.sp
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

    val cardBgColor = if (isOffer) SelectedRoleBg.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.85f)
    val cardBorderColor = if (isOffer) OliveGreen.copy(alpha = 0.4f) else BorderSand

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
            } catch (_: Exception) { /* ігноруємо мережеві збої для бейджа рейтингу */ }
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

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = cardBorderColor, shape = RoundedCornerShape(14.dp))
            .clickable { onCardClick() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isOffer) OliveGreen else DeepSage.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = if (isOffer) "Пропозиція" else "Потреба",
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOffer) Color.White else CharcoalDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = DeepSage.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = CategoryLocalization.localize(item.categoryName),
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = DeepSage,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (item.isUrgent && !isOffer) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = RadarOrange.copy(alpha = 0.15f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = RadarOrange,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Терміново",
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RadarOrange
                            )
                        }
                    }
                }
            }

            Text(
                text = item.title,
                fontFamily = KharkivTone,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                color = CharcoalDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = item.description,
                fontFamily = Montserrat,
                fontSize = 14.sp,
                color = CharcoalDark.copy(alpha = 0.8f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (item.createdDateFormatted != null || item.expiryDateFormatted != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BorderSand.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                    color = CharcoalDark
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

            HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)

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
                        tint = if (isOffer) OliveGreen else RadarOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = placeName ?: "Україна",
                        fontFamily = Montserrat,
                        fontSize = 12.sp,
                        color = CharcoalDark,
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
                    Text(
                        text = item.authorName,
                        fontFamily = Montserrat,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (item.authorId != null) OliveGreen else CharcoalDark
                    )
                    if (isOffer) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = RadarOrange,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", authorRating),
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CharcoalDark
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
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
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
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, OliveGreen),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.8f)),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Редагувати",
                            tint = OliveGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = { showConfirmDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Позначити як виконане",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Button(
                        onClick = { onCardClick() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOffer) DeepSage else OliveGreen
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = if (isOffer) "Зв'язатися з волонтером" else "Допомогти",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        shareAnnouncement(context, item)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSand),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White.copy(alpha = 0.8f)
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Поділитися",
                        tint = DeepSage,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}