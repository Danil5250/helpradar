package ua.helpradar.app.presentation.gatherings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.repository.AuthRepository
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.presentation.common.AppNavigationDrawer
import ua.helpradar.app.presentation.common.UserAvatarBadge
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import java.util.Locale

private val SegmentedTrackBg = Color(0xFFEDF1EB)
private val SegmentedInactiveText = Color(0xFF849084)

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
    viewModel: GatheringsViewModel = viewModel()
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

    OnResumeEffect { viewModel.loadGatherings(reset = true) }

    var isDrawerOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = isDrawerOpen) {
        isDrawerOpen = false
    }

    val avatarLetters = remember(state.userName) { userInitials(state.userName) }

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
                                    text = "Збори",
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
                    onClick = onCreateGatheringClick,
                    containerColor = RadarOrange,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Створити збір")
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Search Input Box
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
                            text = "Пошук зборів або категорій...",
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

                // Segmented tab track row: Усі / Термінові / Завершені + кнопка "Мої"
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
                            GatheringTypeTab(
                                label = "Усі",
                                isSelected = state.selectedStatusFilter == null && !state.onlyMine,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    viewModel.selectTab(false, null)
                                }
                            )
                            GatheringTypeTab(
                                label = "Термінові",
                                isSelected = state.selectedStatusFilter == GatheringStatus.URGENT && !state.onlyMine,
                                modifier = Modifier.weight(1.2f),
                                onClick = {
                                    viewModel.selectTab(false, GatheringStatus.URGENT)
                                }
                            )
                            GatheringTypeTab(
                                label = "Завершені",
                                isSelected = state.selectedStatusFilter == GatheringStatus.COMPLETED && !state.onlyMine,
                                modifier = Modifier.weight(1.2f),
                                onClick = {
                                    viewModel.selectTab(false, GatheringStatus.COMPLETED)
                                }
                            )
                        }
                    }

                    val mySelected = state.onlyMine
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (mySelected) OliveGreen else Color.White,
                        border = BorderStroke(1.dp, if (mySelected) OliveGreen else BorderSand),
                        modifier = Modifier
                            .height(43.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { viewModel.selectTab(!state.onlyMine, null) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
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

                // Horizontal category chips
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

                    val categoryOptions = listOf(null to "Усі") + state.categories.map {
                        it.name to CategoryLocalization.localize(it.name, it.id)
                    }
                    categoryOptions.forEach { (categoryName, localizedName) ->
                        val isAll = categoryName == null
                        val isSelected = if (isAll) state.selectedCategory == null else
                            state.selectedCategory.equals(categoryName, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.onCategorySelect(categoryName) },
                            label = {
                                Text(
                                    text = localizedName,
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

                // Summary banner if looking at "Мої"
                if (state.onlyMine && state.myGatherings.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF3F4E28),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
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
                                    text = "Зібрано разом",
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
                                text = "${state.activeCampaignsCount} активних",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color(0xFFC7DDB5)
                            )
                        }
                    }
                }

                // List content state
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
                                text = state.errorMessage ?: "Помилка завантаження зборів",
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
                                Text("Спробувати знову", fontFamily = Montserrat, color = Color.White)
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
                                text = if (state.onlyMine) "У вас немає власних зборів" else "Зборів за вибраними критеріями не знайдено",
                                fontFamily = Montserrat,
                                color = DeepSage,
                                fontSize = 14.sp
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(state.gatherings, key = { it.id }) { item ->
                                GatheringCardItem(
                                    item = item,
                                    onSupportClick = {
                                        val url = if (item.jarUrl.startsWith("http")) item.jarUrl else "https://${item.jarUrl}"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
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
                                            Text("Завантажити ще", fontFamily = Montserrat)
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
    }
}

@Composable
private fun GatheringTypeTab(
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        selected = isSelected,
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) Color.White else Color.Transparent,
        modifier = modifier.fillMaxHeight()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = Montserrat,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                color = if (isSelected) OliveGreen else SegmentedInactiveText,
                maxLines = 1
            )
        }
    }
}

@Composable
fun GatheringCardItem(
    item: GatheringItem,
    onSupportClick: () -> Unit = {},
    onCloseClick: () -> Unit = {},
    onCardClick: () -> Unit = {}
) {
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderSand.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Author Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFC4D5B9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.authorInitials,
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = OliveGreen
                        )
                    }

                    Column {
                        Text(
                            text = item.authorName,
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
                                    text = "Рейтинг ${String.format(Locale.US, "%.1f", item.authorRating)}",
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
                                    text = "Користувач",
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

            // Title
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

            // Description
            Text(
                text = item.description,
                fontFamily = Montserrat,
                fontSize = 13.sp,
                color = CharcoalDark.copy(alpha = 0.8f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category Badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFECEFE6)
            ) {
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

            Spacer(modifier = Modifier.height(8.dp))

            // Monobank Jar Link
            Row(
                modifier = Modifier.clickable {
                    val url = if (item.jarUrl.startsWith("http")) item.jarUrl else "https://${item.jarUrl}"
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Відкрити банку Monobank",
                    fontFamily = Montserrat,
                    fontSize = 11.sp,
                    color = DeepSage,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.status != GatheringStatus.COMPLETED && !item.isMine) {
                    Button(
                        onClick = onSupportClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                        modifier = Modifier
                            .weight(1.8f)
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
                            text = "Підтримати збір",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }

                if (item.isMine && item.status != GatheringStatus.COMPLETED) {
                    OutlinedButton(
                        onClick = onCloseClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text(
                            text = "Закрити",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onCardClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CharcoalDark),
                        border = BorderStroke(1.dp, BorderSand),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Label,
                            contentDescription = null,
                            tint = CharcoalDark,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Детальніше",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
