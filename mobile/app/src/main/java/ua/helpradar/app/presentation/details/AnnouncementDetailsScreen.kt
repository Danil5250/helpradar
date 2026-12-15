package ua.helpradar.app.presentation.details

import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.HelpConnectionDto
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.data.repository.ProfileRepository
import ua.helpradar.app.presentation.common.ReportTargetDialog
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import ua.helpradar.app.util.LocaleManager
import ua.helpradar.app.util.MapNavigationUtils
import ua.helpradar.app.util.StatusLocalization
import ua.helpradar.app.util.UiText
import java.util.Locale

private val DetailsPrimaryGreen = Color(0xFF4C6C21)
private val SecondaryPillBg = Color.White.copy(alpha = 0.18f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementDetailsScreen(
    announcementId: Int,
    onNavigateBack: () -> Unit,
    onAuthorClick: (Int) -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    viewModel: AnnouncementDetailsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val chatRepository = remember { ChatRepository() }

    var fullScreenPhotoUrl by remember { mutableStateOf<String?>(null) }
    var isOpeningChat by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var isSubmittingReport by remember { mutableStateOf(false) }

    fun openDialogueWithUser(targetUserId: Int) {
        if (isOpeningChat) return
        coroutineScope.launch {
            isOpeningChat = true
            when (
                val res = chatRepository.openDialogue(
                    announcementId = announcementId,
                    otherUserId = targetUserId
                )
            ) {
                is Resource.Success -> onOpenChat(res.data)
                is Resource.Error -> Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
            }
            isOpeningChat = false
        }
    }

    LaunchedEffect(announcementId) {
        viewModel.loadDetails(announcementId)
    }

    fullScreenPhotoUrl?.let { photoUrl ->
        Dialog(
            onDismissRequest = { fullScreenPhotoUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
            ) {
                SubcomposeAsyncImage(
                    model = photoUrl,
                    contentDescription = stringResource(R.string.details_full_photo_cd),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { fullScreenPhotoUrl = null },
                    modifier = Modifier
                        .statusBarsPadding()
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(40.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.common_close),
                        tint = Color.White
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            Surface(color = DesertSand, shadowElevation = 0.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = CharcoalDark
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.details_title),
                            fontFamily = KharkivTone,
                            fontSize = 18.sp,
                            color = CharcoalDark
                        )
                    }
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = OliveGreen
                    )
                }
                state.errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.errorMessage?.asString() ?: stringResource(R.string.details_load_error),
                            fontFamily = Montserrat,
                            color = CharcoalDark,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.loadDetails(announcementId) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = OliveGreen)
                        ) {
                            Text(stringResource(R.string.common_retry), color = Color.White)
                        }
                    }
                }
                state.announcement != null -> {
                    val item = state.announcement!!
                    val isOffer = item.type.equals("help_offer", ignoreCase = true) ||
                            item.type.equals("HelpOffer", ignoreCase = true) ||
                            item.type.equals("offer", ignoreCase = true)
                    val isCurrentAuthor = item.isOwner ||
                            (SessionManager.currentUserId != null && SessionManager.currentUserId == item.author.id)
                    var authorRating by remember(item.author.id, item.author.rating) {
                        mutableStateOf(
                            item.author.rating ?: ProfileRepository.getCachedRating(item.author.id)
                        )
                    }
                    LaunchedEffect(item.author.id) {
                        if (authorRating == null) {
                            try {
                                val resp = ApiClient.profileService.getPublicProfile(item.author.id)
                                val r = resp.body()?.rating
                                if (resp.isSuccessful && r != null) {
                                    ProfileRepository.cacheRating(item.author.id, r)
                                    authorRating = r
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                    var resolvedAddress by remember(item.id) {
                        mutableStateOf(item.exactLocation?.address)
                    }
                    LaunchedEffect(item.id, item.approxLocation, item.exactLocation) {
                        if (resolvedAddress.isNullOrBlank()) {
                            val targetLat = item.exactLocation?.latitude ?: item.approxLocation?.latitude
                            val targetLng = item.exactLocation?.longitude ?: item.approxLocation?.longitude
                            if (targetLat != null && targetLng != null && targetLat != 0.0 && targetLng != 0.0) {
                                withContext(Dispatchers.IO) {
                                    try {
                                        val geocoder = Geocoder(context, LocaleManager.currentLocale())
                                        @Suppress("DEPRECATION")
                                        val addresses = geocoder.getFromLocation(targetLat, targetLng, 1)
                                        if (!addresses.isNullOrEmpty()) {
                                            val addr = addresses[0]
                                            val locality = addr.locality ?: addr.subAdminArea ?: addr.adminArea
                                            val street = addr.thoroughfare
                                            resolvedAddress = when {
                                                street != null && locality != null -> "$street, $locality"
                                                locality != null -> locality
                                                else -> addr.getAddressLine(0)
                                            }
                                        }
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 1. Pill-теги типу, категорії та терміновості за макетом Figma
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = OliveGreen
                            ) {
                                Text(
                                    text = stringResource(if (isOffer) R.string.type_offer_short else R.string.type_request_short),
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = DeepSage
                            ) {
                                Text(
                                    text = CategoryLocalization.localize(item.category.name, item.category.id),
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                                )
                            }
                            if (item.isUrgent) {
                                Surface(
                                    shape = CircleShape,
                                    color = RadarOrange
                                ) {
                                    Text(
                                        text = stringResource(R.string.common_urgent),
                                        fontFamily = Montserrat,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = item.title,
                            fontFamily = KharkivTone,
                            fontSize = 20.sp,
                            color = CharcoalDark
                        )

                        Text(
                            text = item.description,
                            fontFamily = Montserrat,
                            fontSize = 14.sp,
                            color = CharcoalDark.copy(alpha = 0.85f),
                            lineHeight = 20.sp
                        )

                        if (item.photos.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.details_photos_header),
                                fontFamily = KharkivTone,
                                fontSize = 14.sp,
                                color = CharcoalDark
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item.photos.forEach { photo ->
                                    val fullPhotoUrl = if (photo.url.startsWith("http")) photo.url else "http://10.0.2.2:3000${photo.url}"
                                    SubcomposeAsyncImage(
                                        model = fullPhotoUrl,
                                        contentDescription = stringResource(R.string.details_announcement_photo_cd),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(1.dp, BorderSand, RoundedCornerShape(10.dp))
                                            .clickable {
                                                fullScreenPhotoUrl = fullPhotoUrl
                                            }
                                    )
                                }
                            }
                        }

                        // 4. Клікабельний блок автора
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, OliveGreen.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAuthorClick(item.author.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val authorInitial = item.author.name.trim().take(1).uppercase().ifEmpty { "U" }
                                val rawAvatarUrl = item.author.avatarUrl?.trim()
                                val hasCustomAvatar = !rawAvatarUrl.isNullOrBlank() && !rawAvatarUrl.contains("default")
                                val fullAvatarUrl = if (hasCustomAvatar) {
                                    if (rawAvatarUrl!!.startsWith("http")) rawAvatarUrl else "http://10.0.2.2:3000$rawAvatarUrl"
                                } else null
                                if (fullAvatarUrl != null) {
                                    SubcomposeAsyncImage(
                                        model = fullAvatarUrl,
                                        contentDescription = stringResource(R.string.details_author_avatar_cd),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape),
                                        error = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(TacticalOlive.copy(alpha = 0.5f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = authorInitial,
                                                    fontFamily = Montserrat,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CharcoalDark,
                                                    fontSize = 17.sp
                                                )
                                            }
                                        }
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(TacticalOlive.copy(alpha = 0.5f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = authorInitial,
                                            fontFamily = Montserrat,
                                            fontWeight = FontWeight.Bold,
                                            color = CharcoalDark,
                                            fontSize = 17.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.author.name,
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = CharcoalDark
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isOffer && authorRating != null) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = RadarOrange,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = String.format(Locale.US, "%.1f", authorRating),
                                                    fontFamily = Montserrat,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = CharcoalDark
                                                )
                                            }
                                        }
                                        Text(
                                            text = stringResource(R.string.details_view_profile),
                                            fontFamily = Montserrat,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = OliveGreen
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.details_open_profile_cd),
                                    tint = DeepSage
                                )
                            }
                        }

                        val isExactLocation = item.exactLocation != null
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, OliveGreen.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = RadarOrange,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(
                                            if (isExactLocation) R.string.details_location_exact
                                            else R.string.details_location_approx
                                        ),
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = CharcoalDark
                                    )
                                    Text(
                                        text = resolvedAddress ?: stringResource(R.string.common_ukraine),
                                        fontFamily = Montserrat,
                                        fontSize = 13.sp,
                                        color = CharcoalDark.copy(alpha = 0.85f)
                                    )
                                    if (!isExactLocation) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(R.string.details_location_privacy_note),
                                            fontFamily = Montserrat,
                                            fontSize = 11.sp,
                                            color = DeepSage
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val targetLat = item.exactLocation?.latitude ?: item.approxLocation?.latitude
                            val targetLng = item.exactLocation?.longitude ?: item.approxLocation?.longitude
                            OutlinedButton(
                                onClick = {
                                    if (targetLat != null && targetLng != null) {
                                        MapNavigationUtils.openExternalNavigation(
                                            context = context,
                                            destLat = targetLat,
                                            destLng = targetLng,
                                            label = item.title
                                        )
                                    }
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, OliveGreen),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = SecondaryPillBg),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, tint = OliveGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.common_route), fontFamily = Montserrat, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CharcoalDark)
                            }
                            OutlinedButton(
                                onClick = {
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            resources.getString(
                                                R.string.details_share_text,
                                                item.title,
                                                CategoryLocalization.localize(resources, item.category.name, item.category.id),
                                                resolvedAddress ?: ""
                                            )
                                        )
                                        type = "text/plain"
                                    }
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, resources.getString(R.string.details_share_chooser))
                                    )
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, OliveGreen),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = SecondaryPillBg),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, tint = OliveGreen, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.common_share), fontFamily = Montserrat, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CharcoalDark)
                            }
                        }

                        // 7. Панель взаємодії / відгуків на допомогу
                        if (SessionManager.isLoggedIn) {
                            HelpInteractionSection(
                                isCurrentAuthor = isCurrentAuthor,
                                isOffer = isOffer,
                                state = state,
                                isOpeningChat = isOpeningChat,
                                onSelectRequest = viewModel::onSelectUserRequest,
                                onRespondToRequest = viewModel::respondToRequest,
                                onReceiveOffer = viewModel::receiveOffer,
                                onAction = viewModel::performConnectionAction,
                                onParticipantClick = onAuthorClick,
                                onChatParticipantClick = ::openDialogueWithUser,
                                onReviewRatingChange = viewModel::onReviewRatingChange,
                                onReviewTextChange = viewModel::onReviewTextChange,
                                onSubmitReview = viewModel::submitReview
                            )
                        }

                        // 8. Кнопка скарги на оголошення (для авторизованих не-власників)
                        if (SessionManager.isLoggedIn && !isCurrentAuthor) {
                            TextButton(
                                onClick = { showReportDialog = true },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Flag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.report_button),
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (showReportDialog) {
                            ReportTargetDialog(
                                title = stringResource(R.string.report_announcement_title),
                                isSubmitting = isSubmittingReport,
                                onDismiss = { if (!isSubmittingReport) showReportDialog = false },
                                onSubmit = { reasonCode, comment ->
                                    coroutineScope.launch {
                                        isSubmittingReport = true
                                        when (
                                            val res = chatRepository.submitComplaint(
                                                targetType = "Announcement",
                                                targetId = announcementId,
                                                reason = reasonCode,
                                                comment = comment
                                            )
                                        ) {
                                            is Resource.Success -> {
                                                showReportDialog = false
                                                val toastRes = if (res.data == 409) {
                                                    R.string.report_duplicate_toast
                                                } else {
                                                    R.string.report_sent_toast
                                                }
                                                Toast.makeText(context, resources.getString(toastRes), Toast.LENGTH_SHORT).show()
                                            }
                                            is Resource.Error -> {
                                                Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        isSubmittingReport = false
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpInteractionSection(
    isCurrentAuthor: Boolean,
    isOffer: Boolean,
    state: AnnouncementDetailsUiState,
    isOpeningChat: Boolean,
    onSelectRequest: (Int?) -> Unit,
    onRespondToRequest: () -> Unit,
    onReceiveOffer: () -> Unit,
    onAction: (Int, String) -> Unit,
    onParticipantClick: (Int) -> Unit,
    onChatParticipantClick: (Int) -> Unit,
    onReviewRatingChange: (Int) -> Unit,
    onReviewTextChange: (String) -> Unit,
    onSubmitReview: (Int?) -> Unit
) {
    val overview = state.helpOverview
    val connections = overview?.connections.orEmpty()
    val currentUserId = SessionManager.currentUserId
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SelectedRoleBg.copy(alpha = 0.85f)),
        border = BorderStroke(1.dp, OliveGreen.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(
                    when {
                        isCurrentAuthor -> R.string.details_help_section_author
                        isOffer -> R.string.details_help_section_receive
                        else -> R.string.details_help_section_offer
                    }
                ),
                fontFamily = KharkivTone,
                fontSize = 17.sp,
                color = CharcoalDark
            )
            if (state.helpFeedbackMessage != null) {
                Text(
                    text = state.helpFeedbackMessage.asString(),
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OliveGreen
                )
            }
            if (state.helpErrorMessage != null) {
                Text(
                    text = state.helpErrorMessage.asString(),
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (state.isHelpLoading && overview == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = OliveGreen, modifier = Modifier.size(26.dp))
                }
            } else {
                if (connections.isNotEmpty()) {
                    connections.forEach { connection ->
                        HelpConnectionCard(
                            connection = connection,
                            currentUserId = currentUserId,
                            isActionLoading = state.actionInProgressId == connection.id,
                            isOpeningChat = isOpeningChat,
                            reviewRating = state.reviewRating,
                            reviewText = state.reviewText,
                            isSubmittingReview = state.isSubmittingReview,
                            reviewError = state.reviewError,
                            reviewSuccess = state.reviewSuccess,
                            onReviewRatingChange = onReviewRatingChange,
                            onReviewTextChange = onReviewTextChange,
                            onSubmitReview = { onSubmitReview(connection.volunteer.id) },
                            onAction = { action -> onAction(connection.id, action) },
                            onParticipantClick = onParticipantClick,
                            onChatClick = onChatParticipantClick,
                            onCallClick = { phone ->
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                context.startActivity(dialIntent)
                            }
                        )
                    }
                } else if (isCurrentAuthor) {
                    Text(
                        text = stringResource(R.string.details_no_responses),
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        color = DeepSage
                    )
                }
                if (overview?.canRespond == true) {
                    HelpSubmitButton(
                        text = stringResource(R.string.feed_help_action),
                        containerColor = DetailsPrimaryGreen,
                        isLoading = state.isSubmittingHelp,
                        onClick = onRespondToRequest
                    )
                }
                if (overview?.canReceiveOffer == true) {
                    val userRequests = overview.requests
                    if (userRequests.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.details_attach_request_label),
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                color = DeepSage
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.selectedUserRequestId == null,
                                    onClick = { onSelectRequest(null) },
                                    label = { Text(stringResource(R.string.details_no_request_attached), fontFamily = Montserrat, fontSize = 12.sp) },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepSage,
                                        selectedLabelColor = Color.White
                                    )
                                )
                                userRequests.forEach { req ->
                                    FilterChip(
                                        selected = state.selectedUserRequestId == req.id,
                                        onClick = { onSelectRequest(req.id) },
                                        label = { Text(req.title, fontFamily = Montserrat, fontSize = 12.sp) },
                                        shape = CircleShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepSage,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                    HelpSubmitButton(
                        text = stringResource(R.string.feed_contact_volunteer),
                        containerColor = DetailsPrimaryGreen,
                        isLoading = state.isSubmittingHelp,
                        onClick = onReceiveOffer
                    )
                }
                if (!isCurrentAuthor && overview != null && !overview.canRespond && !overview.canReceiveOffer && connections.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (isOffer) R.string.details_only_person_in_need_hint
                            else R.string.details_only_volunteer_hint
                        ),
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        color = DeepSage
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpConnectionCard(
    connection: HelpConnectionDto,
    currentUserId: Int?,
    isActionLoading: Boolean,
    isOpeningChat: Boolean,
    reviewRating: Int,
    reviewText: String,
    isSubmittingReview: Boolean,
    reviewError: UiText?,
    reviewSuccess: UiText?,
    onReviewRatingChange: (Int) -> Unit,
    onReviewTextChange: (String) -> Unit,
    onSubmitReview: () -> Unit,
    onAction: (String) -> Unit,
    onParticipantClick: (Int) -> Unit,
    onChatClick: (Int) -> Unit,
    onCallClick: (String) -> Unit
) {
    val normalizedStatus = connection.status.lowercase(Locale.US)
    val statusLabel = StatusLocalization.helpConnectionStatus(connection.status)
    val statusColor = when (normalizedStatus) {
        "pending" -> RadarOrange
        "accepted", "in_progress", "inprogress", "completed" -> OliveGreen
        else -> DeepSage
    }
    val otherPerson = if (currentUserId != null && connection.requester.id == currentUserId) {
        connection.volunteer
    } else {
        connection.requester
    }
    val otherRoleLabel = stringResource(
        if (otherPerson.id == connection.volunteer.id) R.string.role_volunteer else R.string.role_recipient
    )
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, BorderSand),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherPerson.name.ifBlank { stringResource(R.string.common_user_numbered, otherPerson.id) },
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = OliveGreen,
                        modifier = Modifier.clickable { onParticipantClick(otherPerson.id) }
                    )
                    Text(
                        text = otherRoleLabel,
                        fontFamily = Montserrat,
                        fontSize = 11.sp,
                        color = DeepSage
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onChatClick(otherPerson.id) },
                        enabled = !isOpeningChat,
                        border = BorderStroke(1.dp, OliveGreen),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = stringResource(R.string.details_open_chat_cd),
                            tint = OliveGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.nav_chat),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = OliveGreen
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = statusLabel,
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            if (connection.request != null && connection.request.title.isNotBlank()) {
                Text(
                    text = stringResource(R.string.details_request_prefix, connection.request.title),
                    fontFamily = Montserrat,
                    fontSize = 12.sp,
                    color = CharcoalDark.copy(alpha = 0.85f)
                )
            }
            if (!connection.contactPhone.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = OliveGreen.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCallClick(connection.contactPhone) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = OliveGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.details_contact_phone, connection.contactPhone),
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalDark
                        )
                    }
                }
            }
            if (connection.canReview && !connection.hasReview && reviewSuccess == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SelectedRoleBg.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .border(1.dp, OliveGreen.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.details_rate_volunteer),
                        fontFamily = KharkivTone,
                        fontSize = 15.sp,
                        color = CharcoalDark
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        (1..5).forEach { star ->
                            IconButton(
                                onClick = { onReviewRatingChange(star) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (star <= reviewRating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = stringResource(R.string.details_rating_star_cd, star),
                                    tint = RadarOrange,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.details_rating_of_five, reviewRating),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = CharcoalDark
                        )
                    }
                    OutlinedTextField(
                        value = reviewText,
                        onValueChange = onReviewTextChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.details_review_placeholder),
                                fontFamily = Montserrat,
                                fontSize = 13.sp,
                                color = PlaceholderSage
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = OliveGreen,
                            unfocusedBorderColor = BorderSand
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (reviewError != null) {
                        Text(
                            text = reviewError.asString(),
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = onSubmitReview,
                        enabled = !isSubmittingReview,
                        colors = ButtonDefaults.buttonColors(containerColor = DetailsPrimaryGreen),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        if (isSubmittingReview) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.details_publish_review),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            } else if (connection.hasReview || reviewSuccess != null) {
                Text(
                    text = reviewSuccess?.asString() ?: stringResource(R.string.details_already_reviewed),
                    fontFamily = Montserrat,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OliveGreen
                )
            }
            if (isActionLoading) {
                CircularProgressIndicator(
                    color = OliveGreen,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            } else if (connection.actions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    connection.actions.forEach { action ->
                        val label = StatusLocalization.helpAction(action)
                        val isPrimary = action == "accept" || action == "complete"
                        val isDestructive = action == "decline" || action == "withdraw" || action == "cancel"
                        ConnectionActionButton(
                            label = label,
                            isPrimary = isPrimary,
                            isDestructive = isDestructive,
                            onClick = { onAction(action) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpSubmitButton(
    text: String,
    containerColor: Color,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor),
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Chat,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun RowScope.ConnectionActionButton(
    label: String,
    isPrimary: Boolean,
    isDestructive: Boolean,
    onClick: () -> Unit
) {
    val btnModifier = Modifier
        .weight(1f)
        .height(42.dp)
    val btnShape = CircleShape
    val padding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    if (isPrimary) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = DetailsPrimaryGreen),
            shape = btnShape,
            contentPadding = padding,
            modifier = btnModifier
        ) {
            ActionButtonLabel(text = label, color = Color.White, isBold = true)
        }
    } else {
        val accentColor = if (isDestructive) MaterialTheme.colorScheme.error else CharcoalDark
        OutlinedButton(
            onClick = onClick,
            border = BorderStroke(1.dp, if (isDestructive) MaterialTheme.colorScheme.error else OliveGreen),
            shape = btnShape,
            contentPadding = padding,
            modifier = btnModifier
        ) {
            ActionButtonLabel(text = label, color = accentColor, isBold = false)
        }
    }
}

@Composable
private fun ActionButtonLabel(text: String, color: Color, isBold: Boolean) {
    Text(
        text = text,
        fontFamily = Montserrat,
        fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 13.sp,
        color = color,
        maxLines = 1,
        softWrap = false
    )
}