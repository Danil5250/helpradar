package ua.helpradar.app.presentation.gatherings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.presentation.common.ReportTargetDialog
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import ua.helpradar.app.util.StatusLocalization
import ua.helpradar.app.util.UiText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GatheringDetailsScreen(
    gatheringId: Int,
    onNavigateBack: () -> Unit,
    onDeleted: () -> Unit = {},
    onEdit: (GatheringItem) -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    viewModel: GatheringDetailsViewModel = viewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val chatRepository = remember { ChatRepository() }
    val state by viewModel.uiState.collectAsState()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var isSubmittingReport by remember { mutableStateOf(false) }
    var isOpeningChat by remember { mutableStateOf(false) }

    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.addPhoto(context, gatheringId, it, report = true) }
    }

    LaunchedEffect(gatheringId) {
        viewModel.load(gatheringId)
    }

    OnResumeEffect {
        if (state.pendingInvoiceId != null) viewModel.checkPendingPayment(gatheringId)
        else viewModel.load(gatheringId)
    }

    LaunchedEffect(state.pendingPaymentUrl) {
        val url = state.pendingPaymentUrl ?: return@LaunchedEffect
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
            viewModel.onPaymentLaunchError(
                if (detail != null) UiText.DynamicString(detail)
                else UiText.StringResource(R.string.gathering_payment_launch_error)
            )
        } finally {
            viewModel.consumePendingPaymentUrl()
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
                            text = stringResource(R.string.gathering_details_title),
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
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = OliveGreen)
                state.errorMessage != null -> Text(
                    state.errorMessage?.asString().orEmpty(),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
                state.gathering != null -> {
                    val gathering = state.gathering!!
                    val isCompleted = gathering.status == GatheringStatus.COMPLETED
                    val isUrgent = gathering.status == GatheringStatus.URGENT
                    val authorId = gathering.authorId

                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isCompleted) CharcoalDark else OliveGreen
                            ) {
                                val badgeStatus = if (gathering.status == GatheringStatus.URGENT) {
                                    GatheringStatus.ACTIVE
                                } else {
                                    gathering.status
                                }
                                Text(
                                    text = StatusLocalization.gatheringStatus(badgeStatus),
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
                                    text = CategoryLocalization.localize(gathering.category),
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                                )
                            }
                            if (isUrgent) {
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
                            text = gathering.title,
                            fontFamily = KharkivTone,
                            fontSize = 24.sp,
                            color = CharcoalDark
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, BorderSand),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(gathering.description, fontFamily = Montserrat, fontSize = 15.sp, color = CharcoalDark)
                                if (gathering.whoNeedsHelp.isNotBlank()) {
                                    Text(stringResource(R.string.gathering_field_who), fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                                    Text(gathering.whoNeedsHelp, fontFamily = Montserrat)
                                }
                                if (gathering.whereSpent.isNotBlank()) {
                                    Text(stringResource(R.string.gathering_field_where), fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                                    Text(gathering.whereSpent, fontFamily = Montserrat)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, BorderSand),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                GatheringProgressSection(
                                    item = gathering,
                                    showPercentage = false,
                                    amountFontSize = 18.sp
                                )
                            }
                        }

                        if (gathering.photos.isNotEmpty()) {
                            Text(stringResource(R.string.common_photo), fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                            gathering.photos.forEach { photo ->
                                AsyncImage(
                                    model = photo.url,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                )
                            }
                        }

                        if ((gathering.cardPaymentsEnabled && !gathering.isMine &&
                                    gathering.status != GatheringStatus.COMPLETED) ||
                            state.paymentStatus != null
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, BorderSand),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    state.paymentStatus?.let { status ->
                                        val message = stringResource(StatusLocalization.paymentStatusMessageResId(status))
                                        val canRetry = status in setOf("created", "processing", "hold") ||
                                                status !in setOf("checking", "success", "failure", "expired", "reversed")
                                        Text(
                                            text = message,
                                            fontFamily = Montserrat,
                                            color = if (status == "success") OliveGreen else CharcoalDark,
                                            fontWeight = if (status == "success") {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            }
                                        )
                                        if (canRetry) {
                                            OutlinedButton(
                                                onClick = { viewModel.checkPendingPayment(gatheringId) },
                                                enabled = state.pendingInvoiceId != null,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, BorderSand),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                            ) {
                                                Text(stringResource(R.string.gathering_payment_check_status))
                                            }
                                        }
                                    }
                                    if (gathering.cardPaymentsEnabled && !gathering.isMine &&
                                        gathering.status != GatheringStatus.COMPLETED
                                    ) {
                                        Text(
                                            stringResource(R.string.gathering_donation_amount_label),
                                            fontFamily = Montserrat,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CharcoalDark
                                        )
                                        OutlinedTextField(
                                            value = state.donationAmount,
                                            onValueChange = viewModel::onDonationAmountChange,
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true,
                                            isError = state.donationAmountError != null,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = OliveGreen,
                                                unfocusedBorderColor = BorderSand
                                            )
                                        )
                                        state.donationAmountError?.let {
                                            Text(it.asString(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(50, 100, 200, 500).forEach { amount ->
                                                FilterChip(
                                                    selected = state.donationAmount == amount.toString(),
                                                    onClick = { viewModel.onDonationAmountChange(amount.toString()) },
                                                    label = { Text("$amount ₴") },
                                                    modifier = Modifier.weight(1f),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        containerColor = Color.White,
                                                        labelColor = CharcoalDark,
                                                        selectedContainerColor = Color(0xFFEEF2E0),
                                                        selectedLabelColor = OliveGreen
                                                    ),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (state.donationAmount == amount.toString()) OliveGreen else BorderSand
                                                    )
                                                )
                                            }
                                        }
                                        state.paymentError?.let {
                                            Text(it.asString(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = { viewModel.submitCardDonation(gatheringId) },
                                            enabled = !state.isStartingPayment &&
                                                    (state.pendingInvoiceId == null || state.paymentStatus == "unknown"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            if (state.isStartingPayment) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(
                                                stringResource(
                                                    if (state.isStartingPayment) R.string.gathering_opening_checkout
                                                    else R.string.gathering_donate_card
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (gathering.status != GatheringStatus.COMPLETED && !gathering.isMine) {
                            OutlinedButton(
                                onClick = {
                                    val url = if (gathering.jarUrl.startsWith("http")) gathering.jarUrl
                                    else "https://${gathering.jarUrl}"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderSand),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OliveGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Favorite, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.gathering_donate_jar))
                            }
                        }

                        if (!gathering.isMine && SessionManager.isLoggedIn && authorId != null && authorId > 0) {
                            OutlinedButton(
                                onClick = {
                                    if (isOpeningChat) return@OutlinedButton
                                    coroutineScope.launch {
                                        isOpeningChat = true
                                        when (
                                            val res = chatRepository.openDialogue(
                                                gatheringId = gatheringId,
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
                                        isOpeningChat = false
                                    }
                                },
                                enabled = !isOpeningChat,
                                shape = CircleShape,
                                border = BorderStroke(1.2.dp, OliveGreen),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OliveGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                if (isOpeningChat) {
                                    CircularProgressIndicator(
                                        color = OliveGreen,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.gatherings_ask),
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (gathering.isMine && gathering.jarUrl.isNotBlank()) {
                            GatheringJarLinkRow(
                                jarUrl = gathering.jarUrl,
                                fontSize = 13.sp,
                                iconButtonSize = 36.dp,
                                iconSize = 18.dp
                            )
                        }

                        if (gathering.isMine && gathering.status != GatheringStatus.COMPLETED) {
                            OutlinedButton(
                                onClick = { viewModel.close(gatheringId) },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, OliveGreen),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OliveGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) { Text(stringResource(R.string.gatherings_close)) }
                        }

                        if (gathering.isMine) {
                            Button(
                                onClick = { onEdit(gathering) },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) { Text(stringResource(R.string.gathering_edit_button)) }
                            OutlinedButton(
                                onClick = { showDeleteDialog = true },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) { Text(stringResource(R.string.gathering_delete_button)) }
                        }

                        if (gathering.status == GatheringStatus.COMPLETED && gathering.isMine) {
                            Text(stringResource(R.string.gathering_report_title), fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = state.reportText,
                                onValueChange = viewModel::onReportTextChange,
                                minLines = 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { viewModel.saveReport(gatheringId) },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) { Text(stringResource(R.string.gathering_save_report)) }
                            OutlinedButton(
                                onClick = { photoLauncher.launch("image/*") },
                                enabled = !state.isSaving,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderSand),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) { Text(stringResource(R.string.gathering_add_report_photo)) }
                        }

                        if (!gathering.report.isNullOrBlank() && !gathering.isMine) {
                            Text(stringResource(R.string.gathering_report_title), fontFamily = Montserrat, fontWeight = FontWeight.Bold)
                            Text(gathering.report ?: "", fontFamily = Montserrat)
                        }

                        if (gathering.reportPhotos.isNotEmpty()) {
                            gathering.reportPhotos.forEach { photo ->
                                AsyncImage(
                                    model = photo.url,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                )
                            }
                        }

                        if (!gathering.isMine && SessionManager.isLoggedIn) {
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
                                title = stringResource(R.string.report_gathering_title),
                                isSubmitting = isSubmittingReport,
                                onDismiss = { if (!isSubmittingReport) showReportDialog = false },
                                onSubmit = { reasonCode, comment ->
                                    coroutineScope.launch {
                                        isSubmittingReport = true
                                        when (
                                            val res = chatRepository.submitComplaint(
                                                targetType = "Gathering",
                                                targetId = gatheringId,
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

                        if (showDeleteDialog) {
                            AlertDialog(
                                onDismissRequest = { showDeleteDialog = false },
                                title = {
                                    Text(
                                        stringResource(R.string.gathering_delete_dialog_title),
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                text = {
                                    Text(
                                        stringResource(R.string.gathering_delete_dialog_text),
                                        fontFamily = Montserrat
                                    )
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            showDeleteDialog = false
                                            viewModel.delete(gatheringId, onDeleted)
                                        },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text(
                                            stringResource(R.string.common_delete),
                                            fontFamily = Montserrat,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDeleteDialog = false }) {
                                        Text(stringResource(R.string.common_cancel), fontFamily = Montserrat)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}