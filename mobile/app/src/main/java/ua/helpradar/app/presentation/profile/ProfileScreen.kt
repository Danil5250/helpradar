package ua.helpradar.app.presentation.profile

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import ua.helpradar.app.presentation.feed.AnnouncementItem
import ua.helpradar.app.presentation.feed.AnnouncementType
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import java.util.Locale

private val ProfileAvatarBg = Color(0xFFB7CA7E)
private val ProfileCardBg = Color(0xFFF9F8F3)
private val ProfileAnnouncementItemBg = Color(0xFFEAE6D7).copy(alpha = 0.5f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    onAnnouncementClick: (Int) -> Unit = {},
    onMyGatheringsClick: () -> Unit = {},
    viewModel: ProfileViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val profile = state.profile
    val context = LocalContext.current
    var isNavigatingBack by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        if (state.isEditing) {
            viewModel.cancelEditing()
        } else if (!isNavigatingBack) {
            isNavigatingBack = true
            onNavigateBack()
        }
    }

    BackHandler(enabled = state.isEditing) {
        viewModel.cancelEditing()
    }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.uploadAvatar(context, uri)
        }
    }

    val initialLetter = remember(profile?.firstName, profile?.lastName, profile?.email) {
        val first = profile?.firstName?.trim()?.firstOrNull()?.uppercaseChar()
        val last = profile?.lastName?.trim()?.firstOrNull()?.uppercaseChar()
        when {
            first != null && last != null -> "$first$last"
            first != null -> first.toString()
            else -> profile?.email?.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        }
    }

    val fullAvatarUrl = remember(profile?.avatarUrl) {
        val raw = profile?.avatarUrl?.trim()
        if (!raw.isNullOrBlank() && !raw.contains("default")) {
            if (raw.startsWith("http")) raw else "http://10.0.2.2:3000$raw"
        } else null
    }

    val isVolunteer = profile?.role.equals("Volunteer", ignoreCase = true)

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            Surface(color = DesertSand, shadowElevation = 0.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = handleBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад",
                                tint = CharcoalDark
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.isEditing) "Редагування профілю" else "Особистий кабінет",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            color = CharcoalDark
                        )
                    }
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = OliveGreen)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Круглий аватар профілю
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.size(100.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .background(ProfileAvatarBg)
                            .clickable(enabled = state.isEditing && !state.isUploadingAvatar) {
                                avatarPickerLauncher.launch("image/*")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (fullAvatarUrl != null) {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(fullAvatarUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Аватар користувача",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                error = {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = initialLetter,
                                            fontFamily = Montserrat,
                                            fontWeight = FontWeight.Bold,
                                            color = CharcoalDark,
                                            fontSize = 34.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                },
                                loading = {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            color = OliveGreen,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            )
                        } else {
                            Text(
                                text = initialLetter,
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                color = CharcoalDark,
                                fontSize = 34.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (state.isUploadingAvatar) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    if (state.isEditing) {
                        Surface(
                            shape = CircleShape,
                            color = RadarOrange,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(30.dp)
                                .border(2.dp, DesertSand, CircleShape)
                                .clickable(enabled = !state.isUploadingAvatar) {
                                    avatarPickerLauncher.launch("image/*")
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Змінити аватар",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (state.isEditing) {
                    TextButton(
                        onClick = { avatarPickerLauncher.launch("image/*") },
                        enabled = !state.isUploadingAvatar,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = OliveGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isUploadingAvatar) "Завантаження фото..." else "Змінити фото профілю",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = OliveGreen
                        )
                    }
                }

                // Ім'я користувача та плашка ролі
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${profile?.firstName.orEmpty()} ${profile?.lastName.orEmpty()}".trim().ifEmpty { "Користувач" },
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = CharcoalDark
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isVolunteer) OliveGreen else RadarOrange.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = if (isVolunteer) "Волонтер" else "Потребую допомоги",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isVolunteer) Color.White else RadarOrange,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (state.successMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OliveGreen.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.successMessage!!,
                            color = OliveGreen,
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (state.errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!state.isEditing) {
                    // Картка особистих даних + секція "Про мене"
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = ProfileCardBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderSand, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            InfoRow(icon = Icons.Default.Email, label = "Email", value = profile?.email ?: "—")
                            InfoRow(
                                icon = Icons.Default.Phone,
                                label = "Телефон",
                                value = profile?.phoneNumber?.ifEmpty { "Не вказано" } ?: "Не вказано"
                            )
                            InfoRow(
                                icon = Icons.Default.LocationOn,
                                label = "Місто",
                                value = profile?.city?.ifEmpty { "Не вказано" } ?: "Не вказано"
                            )
                            if (isVolunteer && profile?.rating != null) {
                                val ratingFormatted = String.format(Locale.US, "%.1f", profile.rating)
                                InfoRow(
                                    icon = Icons.Default.Star,
                                    label = "Рейтинг",
                                    value = "$ratingFormatted (${profile.reviewsCount} відгуків)"
                                )
                            }

                            HorizontalDivider(color = BorderSand.copy(alpha = 0.7f))

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Про мене",
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = CharcoalDark
                                )
                                Text(
                                    text = profile?.aboutMe?.takeIf { it.isNotBlank() } ?: "Інформацію ще не додано",
                                    fontFamily = Montserrat,
                                    fontSize = 14.sp,
                                    color = if (profile?.aboutMe.isNullOrBlank()) DeepSage else CharcoalDark
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.startEditing() },
                        colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Редагувати профіль",
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }

                    MyAnnouncementsProfileCard(
                        announcements = state.myAnnouncements,
                        isLoading = state.isLoadingAnnouncements,
                        onAnnouncementClick = onAnnouncementClick
                    )
                    MyGatheringsProfileCard(onClick = onMyGatheringsClick)
                } else {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = ProfileCardBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderSand, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.editFirstName,
                                onValueChange = viewModel::onFirstNameChange,
                                label = { Text("Ім'я", fontFamily = Montserrat) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = state.editLastName,
                                onValueChange = viewModel::onLastNameChange,
                                label = { Text("Прізвище", fontFamily = Montserrat) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = state.editPhone,
                                onValueChange = viewModel::onPhoneChange,
                                label = { Text("Номер телефону", fontFamily = Montserrat) },
                                placeholder = { Text("+380...", fontFamily = Montserrat) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = state.editCity,
                                onValueChange = viewModel::onCityChange,
                                label = { Text("Населений пункт", fontFamily = Montserrat) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = state.editAboutMe,
                                onValueChange = viewModel::onAboutMeChange,
                                label = { Text("Про себе", fontFamily = Montserrat) },
                                minLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.cancelEditing() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderSand),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("Скасувати", fontFamily = Montserrat, color = CharcoalDark)
                        }
                        Button(
                            onClick = { viewModel.saveProfile() },
                            enabled = !state.isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                            } else {
                                Text("Зберегти", fontFamily = Montserrat, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    MyAnnouncementsProfileCard(
                        announcements = state.myAnnouncements,
                        isLoading = state.isLoadingAnnouncements,
                        onAnnouncementClick = onAnnouncementClick
                    )
                    MyGatheringsProfileCard(onClick = onMyGatheringsClick)
                }
            }
        }
    }
}

@Composable
private fun MyGatheringsProfileCard(onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ProfileCardBg),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSand, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Мої збори",
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = CharcoalDark
                )
                Text(
                    text = "Керуй власними кампаніями",
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    color = DeepSage
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = CharcoalDark
            )
        }
    }
}

@Composable
private fun MyAnnouncementsProfileCard(
    announcements: List<AnnouncementItem>,
    isLoading: Boolean,
    onAnnouncementClick: (Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ProfileCardBg),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSand, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Мої оголошення",
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = CharcoalDark
            )
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = OliveGreen, modifier = Modifier.size(24.dp))
                    }
                }
                announcements.isEmpty() -> {
                    Text(
                        text = "У вас поки немає створених оголошень.",
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        color = DeepSage
                    )
                }
                else -> {
                    announcements.forEach { item ->
                        ProfileAnnouncementItemRow(
                            item = item,
                            onClick = { onAnnouncementClick(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileAnnouncementItemRow(
    item: AnnouncementItem,
    onClick: () -> Unit
) {
    val isOffer = item.type == AnnouncementType.OFFER
    val isClosed = item.status.equals("Closed", ignoreCase = true) ||
            item.status.equals("Resolved", ignoreCase = true)
    val statusText = when {
        item.status.equals("Closed", ignoreCase = true) -> "Закрито"
        item.status.equals("Resolved", ignoreCase = true) -> "Вирішено"
        else -> "Активне"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ProfileAnnouncementItemBg,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = item.title,
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CharcoalDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isOffer) OliveGreen.copy(alpha = 0.16f) else RadarOrange.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (isOffer) "Пропозиція" else "Потреба",
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (isOffer) OliveGreen else RadarOrange,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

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
                        color = Color(0xFFD5E0B5).copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = CategoryLocalization.localize(item.categoryName),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = OliveGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isClosed) Color.Gray.copy(alpha = 0.18f) else DeepSage.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = statusText,
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (isClosed) Color.DarkGray else DeepSage,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (!item.createdDateFormatted.isNullOrBlank()) {
                    Text(
                        text = item.createdDateFormatted,
                        fontFamily = Montserrat,
                        fontSize = 11.sp,
                        color = DeepSage
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = OliveGreen,
            modifier = Modifier.size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                fontFamily = Montserrat,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CharcoalDark
            )
            Text(
                text = value,
                fontFamily = Montserrat,
                fontSize = 13.sp,
                color = DeepSage
            )
        }
    }
}