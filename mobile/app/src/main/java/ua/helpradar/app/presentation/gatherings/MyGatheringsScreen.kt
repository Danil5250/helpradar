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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.helpradar.app.R
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization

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

    LaunchedEffect(Unit) {
        viewModel.onToggleOnlyMine(true)
    }

    OnResumeEffect { viewModel.onToggleOnlyMine(true) }
    val fallbackMeInitial = stringResource(R.string.common_me_initial)
    val avatarLetters = remember(state.userName, fallbackMeInitial) { userInitials(state.userName, fallbackMeInitial) }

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
                                    contentDescription = stringResource(R.string.common_back),
                                    tint = OliveGreen
                                )
                            }
                            Text(
                                text = stringResource(R.string.gatherings_my_gatherings),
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
                                text = stringResource(R.string.my_gatherings_kicker),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = DeepSage,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.gatherings_my_gatherings),
                                fontFamily = KharkivTone,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp,
                                color = CharcoalDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.my_gatherings_subtitle),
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
                                text = stringResource(R.string.gatherings_total_collected),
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
                                    text = formatGatheringAmount(state.totalCollectedAmount),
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
                            val activeCampaignsPhrase = pluralStringResource(
                                R.plurals.active_campaigns_count,
                                state.activeCampaignsCount,
                                state.activeCampaignsCount
                            )
                            Text(
                                text = stringResource(R.string.my_gatherings_across_active, activeCampaignsPhrase),
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                color = Color(0xFFC7DDB5)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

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
                            text = stringResource(R.string.my_gatherings_create_new),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.my_gatherings_your_campaigns),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = CharcoalDark
                        )
                        Text(
                            text = pluralStringResource(
                                R.plurals.gatherings_count,
                                state.myGatherings.size,
                                state.myGatherings.size
                            ),
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            color = DeepSage
                        )
                    }
                }
            }

            when {
                state.isLoading -> item(key = "my_gatherings_loading") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = OliveGreen)
                    }
                }
                state.errorMessage != null -> item(key = "my_gatherings_error") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            state.errorMessage?.asString() ?: stringResource(R.string.details_load_error),
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadGatherings(reset = true) }) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                }
                state.myGatherings.isEmpty() -> item(key = "my_gatherings_empty") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.gatherings_empty_mine), color = DeepSage)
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
                            imageVector = when (CategoryLocalization.resIdFor(item.category)) {
                                R.string.category_medicine_healthcare -> Icons.Default.Radio
                                else -> when (item.category.lowercase()) {
                                    "зсу" -> Icons.Default.Shield
                                    "медицина" -> Icons.Default.Radio
                                    else -> Icons.Default.VolunteerActivism
                                }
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
                            text = CategoryLocalization.localize(item.category),
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            color = DeepSage
                        )
                    }
                }

            }

            Spacer(modifier = Modifier.height(10.dp))

            GatheringStatusBadge(item.status, showIndicator = true)

            Spacer(modifier = Modifier.height(12.dp))

            GatheringProgressSection(item = item)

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
                        text = stringResource(R.string.common_open),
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
