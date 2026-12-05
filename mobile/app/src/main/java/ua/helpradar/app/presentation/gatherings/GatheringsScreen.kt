package ua.helpradar.app.presentation.gatherings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.presentation.common.AppNavigationDrawer
import ua.helpradar.app.presentation.common.UserAvatarBadge
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import java.util.Locale
import kotlin.math.roundToInt

private val SegmentedTrackBg = Color(0xFFEDF1EB)
private val SegmentedInactiveText = Color(0xFF849084)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    // Праве бокове меню фільтрів (Мої збори, Категорія)
    var isFilterDrawerOpen by remember { mutableStateOf(false) }
    val filterDrawerProgress by animateFloatAsState(
        targetValue = if (isFilterDrawerOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "gatherings_filter_drawer_progress"
    )
    var draftCategory by remember { mutableStateOf<String?>(null) }
    var draftOnlyMine by remember { mutableStateOf(false) }

    // Стан меню сортування
    var selectedSort by remember { mutableStateOf(viewModel.getSelectedSort()) }
    var isSortMenuExpanded by remember { mutableStateOf(false) }

    val activeFiltersCount = remember(state.selectedCategory, state.onlyMine) {
        listOfNotNull(
            state.selectedCategory,
            if (state.onlyMine) true else null
        ).size
    }

    BackHandler(enabled = isDrawerOpen || isFilterDrawerOpen) {
        isDrawerOpen = false
        isFilterDrawerOpen = false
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

                // 2. Перемикач "Усі / Термінові / Завершені" на всю ширину екрана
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
                        GatheringTypeTab(
                            label = "Усі",
                            isSelected = state.selectedStatusFilter == null,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                viewModel.selectTab(state.onlyMine, null)
                            }
                        )
                        GatheringTypeTab(
                            label = "Термінові",
                            isSelected = state.selectedStatusFilter == GatheringStatus.URGENT,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                viewModel.selectTab(state.onlyMine, GatheringStatus.URGENT)
                            }
                        )
                        GatheringTypeTab(
                            label = "Завершені",
                            isSelected = state.selectedStatusFilter == GatheringStatus.COMPLETED,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                viewModel.selectTab(state.onlyMine, GatheringStatus.COMPLETED)
                            }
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
                    val hasActiveFilters = activeFiltersCount > 0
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
                                draftOnlyMine = state.onlyMine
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
                                        text = activeFiltersCount.toString(),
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
                        val isNonDefaultSort = selectedSort != GatheringSortOption.NEWEST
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
                                    text = if (isNonDefaultSort) selectedSort.label else "Сортування",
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
                            GatheringSortOption.entries.forEach { option ->
                                val selected = selectedSort == option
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
                                        selectedSort = option
                                        viewModel.onSortSelect(option)
                                    }
                                )
                            }
                        }
                    }
                }

                // Підсумковий банер при перегляді "Мої збори"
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

                // 4. Список зборів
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
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 84.dp),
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

        // Ліве навігаційне меню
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

        // Праве бокове меню фільтрів (Мої збори, Категорії)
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

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Секція 1: Мої збори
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
                                color = if (draftOnlyMine) Color(0xFFEEF2E0) else Color.White,
                                border = BorderStroke(1.dp, if (draftOnlyMine) OliveGreen else BorderSand),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { draftOnlyMine = !draftOnlyMine }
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
                                            tint = if (draftOnlyMine) OliveGreen else DeepSage,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Мої збори",
                                            fontFamily = Montserrat,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = CharcoalDark
                                        )
                                    }
                                    Checkbox(
                                        checked = draftOnlyMine,
                                        onCheckedChange = { draftOnlyMine = it },
                                        colors = CheckboxDefaults.colors(checkedColor = OliveGreen)
                                    )
                                }
                            }
                        }

                        // Секція 2: Категорія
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftCategory = null
                                draftOnlyMine = false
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
                                viewModel.applyDrawerFilters(
                                    category = draftCategory,
                                    onlyMine = draftOnlyMine
                                )
                                isFilterDrawerOpen = false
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
private fun GatheringTypeTab(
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
fun GatheringCardItem(
    item: GatheringItem,
    onSupportClick: () -> Unit = {},
    onCloseClick: () -> Unit = {},
    onCardClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val showSupportBtn = item.status != GatheringStatus.COMPLETED && !item.isMine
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

            // Кнопки дій (без кнопки "Детальніше" — деталі відкриваються по кліку на картку)
            if (showSupportBtn || showCloseBtn) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSupportBtn) {
                        Button(
                            onClick = onSupportClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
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
                                text = "Підтримати збір",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    }

                    if (showCloseBtn) {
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
                                text = "Закрити збір",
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