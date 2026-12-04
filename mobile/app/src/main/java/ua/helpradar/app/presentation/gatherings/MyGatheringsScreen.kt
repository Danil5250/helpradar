package ua.helpradar.app.presentation.gatherings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.ui.theme.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyGatheringsScreen(
    onNavigateBack: () -> Unit = {},
    onCreateGatheringClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onGatheringClick: (Int) -> Unit = {},
    viewModel: GatheringsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        viewModel.onToggleOnlyMine(true)
    }

    DisposableEffect(lifecycleOwner) {
        var isFirstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (isFirstResume) isFirstResume = false
                else viewModel.onToggleOnlyMine(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val avatarLetters = remember(state.userName) {
        val parts = state.userName.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> "Я"
        }
    }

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
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Назад",
                                    tint = OliveGreen
                                )
                            }
                            Text(
                                text = "Мої збори",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = OliveGreen
                            )
                        }
                    }
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "my_gatherings_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = "ТВОЯ ВОЛОНТЕРСЬКА СИЛА",
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = DeepSage,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Мої збори",
                                fontFamily = KharkivTone,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp,
                                color = CharcoalDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Керуй кампаніями в одному місці",
                                fontFamily = Montserrat,
                                fontSize = 13.sp,
                                color = CharcoalDark.copy(alpha = 0.7f)
                            )
                        }

                        // User Initials Badge
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8DA385))
                                .clickable { onProfileClick() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = avatarLetters,
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Dark Olive Summary Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF3F4E28),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = "Зібрано разом",
                                fontFamily = Montserrat,
                                fontSize = 13.sp,
                                color = Color(0xFFC7DDB5)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = formatAmount(state.totalCollectedAmount),
                                    fontFamily = KharkivTone,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 30.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "₴",
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "за ${state.activeCampaignsCount} ${activeCampaignsWord(state.activeCampaignsCount)}",
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                color = Color(0xFFC7DDB5)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Button + Створити новий збір
                    Button(
                        onClick = onCreateGatheringClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Створити новий збір",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Section Title "Твої кампанії"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Твої кампанії",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = CharcoalDark
                        )
                        Text(
                            text = "${state.myGatherings.size} ${gatheringsWord(state.myGatherings.size)}",
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            color = DeepSage
                        )
                    }
                }
            }

            // My Gatherings items
            when {
                state.isLoading -> item(key = "my_gatherings_loading") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = OliveGreen)
                    }
                }
                state.errorMessage != null -> item(key = "my_gatherings_error") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.errorMessage ?: "Помилка завантаження", color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadGatherings(reset = true) }) {
                            Text("Спробувати знову")
                        }
                    }
                }
                state.myGatherings.isEmpty() -> item(key = "my_gatherings_empty") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("У вас ще немає зборів", color = DeepSage)
                    }
                }
                else -> items(state.myGatherings, key = { it.id }) { item ->
                    MyCampaignCard(item = item, onClick = { onGatheringClick(item.id) })
                }
            }
        }
    }
}

@Composable
fun MyCampaignCard(
    item: GatheringItem,
    onClick: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val iconBg = when (item.status) {
                        GatheringStatus.ACTIVE -> Color(0xFFE2EBD8)
                        GatheringStatus.NEARLY_DONE -> Color(0xFFFFF3E0)
                        GatheringStatus.COMPLETED -> Color(0xFFE8ECE5)
                        GatheringStatus.URGENT -> Color(0xFFFFF0E5)
                    }
                    val iconTint = when (item.status) {
                        GatheringStatus.ACTIVE -> OliveGreen
                        GatheringStatus.NEARLY_DONE -> RadarOrange
                        GatheringStatus.COMPLETED -> DeepSage
                        GatheringStatus.URGENT -> RadarOrange
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (item.category) {
                                "ЗСУ" -> Icons.Default.Shield
                                "Медицина" -> Icons.Default.Radio
                                else -> Icons.Default.VolunteerActivism
                            },
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Text(
                            text = item.title,
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = CharcoalDark
                        )
                        Text(
                            text = item.category,
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            color = DeepSage
                        )
                    }
                }

            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status chip
            val (statusText, statusBg, statusTextColor) = when (item.status) {
                GatheringStatus.ACTIVE -> Triple("Активний", Color(0xFFEAF3E4), OliveGreen)
                GatheringStatus.NEARLY_DONE -> Triple("Майже готово", Color(0xFFFFF4E5), RadarOrange)
                GatheringStatus.COMPLETED -> Triple("Завершено", Color(0xFFEEEEEE), CharcoalDark)
                GatheringStatus.URGENT -> Triple("Терміновий", Color(0xFFFFF0E5), RadarOrange)
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = statusBg,
                modifier = Modifier.wrapContentWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusTextColor)
                    )
                    Text(
                        text = statusText,
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = statusTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Amount row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${formatAmount(item.currentAmount)} ₴ ",
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = CharcoalDark
                    )
                    Text(
                        text = "з ${formatAmount(item.targetAmount)} ₴",
                        fontFamily = Montserrat,
                        fontSize = 12.sp,
                        color = DeepSage
                    )
                }

                Text(
                    text = "${item.progressPercentage}%",
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = statusTextColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Progress bar
            LinearProgressIndicator(
                progress = { item.progressPercentage / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (item.status == GatheringStatus.NEARLY_DONE) RadarOrange else OliveGreen,
                trackColor = Color(0xFFE5E7EB)
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Footer row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.clickable { onClick() }
                ) {
                    Text(
                        text = "Відкрити",
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = CharcoalDark
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = CharcoalDark,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

private fun formatAmount(amount: Int): String {
    return String.format(Locale.getDefault(), "%,d", amount).replace(',', ' ')
}

private fun activeCampaignsWord(count: Int): String =
    if (count == 1) "активна кампанія"
    else if (count in 2..4) "активні кампанії"
    else "активних кампаній"

private fun gatheringsWord(count: Int): String =
    if (count == 1) "збір"
    else if (count in 2..4) "збори"
    else "зборів"
